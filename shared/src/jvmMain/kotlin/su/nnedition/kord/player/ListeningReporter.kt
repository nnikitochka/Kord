package su.nnedition.kord.player

import co.touchlab.kermit.Logger
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import su.nnedition.kord.data.model.Track
import su.nnedition.kord.data.remote.KordClient
import su.nnedition.kord.data.remote.PlaybackUpdate
import su.nnedition.kord.data.remote.ServerConfig
import su.nnedition.kord.data.remote.ListeningApiException
import su.nnedition.kord.data.remote.ListeningSegmentEvent

/** Records only ranges observed during continuous VLC playback and keeps a durable retry outbox. */
internal object ListeningReporter {
    private const val SAMPLE_MS = ListeningPositionContinuity.SAMPLE_MS
    private const val MAX_SEGMENT_MS = 15_000L
    private val logger = Logger.withTag("ListeningReporter")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val json = Json { ignoreUnknownKeys = true }
    private val outboxPath: Path = Path.of(System.getProperty("user.home"), ".kord", "listening-outbox.json")

    private val outbox = loadOutbox()
    private var selectedTrack: Track? = null
    private var forceNewSession = false
    private var activeSessionId: String? = null
    private var activeIdentity: ListeningSessionIdentity? = null
    private var lastPositionMs: Long? = null
    private var lastSampleNanos: Long? = null
    private var segmentStartMs: Long? = null
    private var segmentDurationMs = 0L
    private var draftEventId: String? = null

    private val changes = Channel<Pair<ServerConfig, PlaybackUpdate>>(Channel.CONFLATED)
    private var lastReportNanos = 0L
    private var lastState: PlaybackUpdate? = null
    private var lastAccount: ServerConfig? = null

    init {
        scope.launch {
            for ((account, update) in changes) {
                try {
                    if (account == KordClient.default.getConfig()) KordClient.default.players.report(account, update)
                } catch (_: Exception) {
                    synchronized(lock) { lastState = null }
                    delay(4_000)
                }
            }
        }
        scope.launch {
            while (isActive) {
                drainOutbox()
                delay(4_000L)
            }
        }
    }

    private fun report(state: PlayerState, track: Track?, position: Long) {
        val account = KordClient.default.getConfig()
        val trackId = track?.id?.toLongOrNull()
        val update = if (trackId == null || state == PlayerState.IDLE || state == PlayerState.ERROR) {
            PlaybackUpdate("IDLE")
        } else PlaybackUpdate(state.name, activeSessionId, trackId)
        // Restore live playback after a server restart, even without a state transition.
        val now = System.nanoTime()
        if (lastState == update && lastAccount == account &&
            (trackId == null || now - lastReportNanos < 30_000_000_000L)) return
        lastReportNanos = now
        lastState = update
        lastAccount = account
        if (account.token != null) {
            changes.trySend(account to update.copy(positionMs = update.trackId?.let { position.coerceAtLeast(0) }))
        }
    }

    fun offline() = synchronized(lock) {
        lastState = null
        changes.trySend(KordClient.default.getConfig() to PlaybackUpdate("OFFLINE"))
    }

    /** Called before the VLC load/play operation; a later PLAYING state creates the session. */
    fun newTrack(track: Track) = synchronized(lock) {
        closeInterval(lastPositionMs)
        selectedTrack = track
        forceNewSession = true
        activeSessionId = null
        activeIdentity = null
        clearSample()
    }

    /** Close an interval before explicit position changes, so a seek is never counted. */
    fun beforeSeek() = synchronized(lock) {
        lastState = null
        closeInterval(lastPositionMs)
        clearSample()
    }

    fun stopped() = synchronized(lock) {
        closeInterval(lastPositionMs)
        selectedTrack = null
        activeSessionId = null
        activeIdentity = null
        forceNewSession = false
        clearSample()
    }

    /** Called before finished() resets VLC position and advances the queue. */
    fun finished() = synchronized(lock) {
        closeInterval(lastPositionMs)
        selectedTrack = null
        activeSessionId = null
        activeIdentity = null
        forceNewSession = false
        clearSample()
    }

    fun sample(track: Track?, state: PlayerState, positionMs: Long) {
        val now = System.nanoTime()
        synchronized(lock) {
            if (track == null || state != PlayerState.PLAYING) {
                report(state, track, positionMs)
                val previous = lastPositionMs
                val previousTime = lastSampleNanos
                val elapsed = previousTime?.let { ((now - it) / 1_000_000L).coerceAtLeast(0L) }
                val endPosition = if (track != null && previous != null && elapsed != null) {
                    ListeningPositionContinuity.stopPosition(previous, positionMs, elapsed)
                } else previous
                closeInterval(endPosition)
                if (track == null) {
                    selectedTrack = null
                    activeSessionId = null
                    activeIdentity = null
                    forceNewSession = false
                }
                clearSample()
                return
            }

            if (selectedTrack?.id != track.id) {
                closeInterval(lastPositionMs)
                selectedTrack = track
                forceNewSession = true
                activeSessionId = null
                activeIdentity = null
                clearSample()
            }

            val previousPosition = lastPositionMs
            val previousNanos = lastSampleNanos
            if (activeSessionId == null || forceNewSession) {
                val trackId = track.id.toLongOrNull() ?: return
                val config = KordClient.default.getConfig()
                val baseUrl = config.baseUrl.trimEnd('/')
                val username = config.username
                if (baseUrl.isBlank() || username.isBlank() || config.token.isNullOrBlank()) {
                    lastPositionMs = null
                    lastSampleNanos = null
                    segmentStartMs = null
                    return
                }

                val sessionId = UUID.randomUUID().toString()
                activeSessionId = sessionId
                activeIdentity = ListeningSessionIdentity(baseUrl, username)
                forceNewSession = false
                synchronized(outbox) {
                    outbox.sessions += ListeningSessionRegistration(
                        baseUrl = baseUrl,
                        username = username,
                        sessionId = sessionId,
                        trackId = trackId,
                    )
                    persistOutbox()
                }
            }
            report(state, track, positionMs)
            if (previousPosition == null || previousNanos == null) {
                lastPositionMs = positionMs.coerceAtLeast(0L)
                lastSampleNanos = now
                segmentStartMs = lastPositionMs
                segmentDurationMs = 0L
                return
            }

            val elapsedMs = ((now - previousNanos) / 1_000_000L).coerceAtLeast(0L)
            val deltaMs = positionMs - previousPosition
            val validAdvance = ListeningPositionContinuity.isContinuous(previousPosition, positionMs, elapsedMs)
            if (!validAdvance) {
                // A position jump, a backwards move, or a stale sample is a discontinuity.
                closeInterval(previousPosition)
                segmentStartMs = positionMs.coerceAtLeast(0L)
                segmentDurationMs = 0L
            } else {
                if (segmentStartMs == null) segmentStartMs = previousPosition
                segmentDurationMs += deltaMs
                persistDraft(segmentStartMs!!, positionMs)
                if (segmentDurationMs >= MAX_SEGMENT_MS) {
                    completeDraft(segmentStartMs!!, positionMs)
                    segmentStartMs = positionMs
                    segmentDurationMs = 0L
                }
            }
            lastPositionMs = positionMs.coerceAtLeast(0L)
            lastSampleNanos = now
        }
    }

    private fun closeInterval(endPosition: Long?) {
        val start = segmentStartMs
        val end = endPosition
        if (start != null && end != null && end > start) completeDraft(start, end)
        segmentStartMs = null
        segmentDurationMs = 0L
        draftEventId = null
    }

    private fun persistDraft(startMs: Long, endMs: Long) {
        if (endMs <= startMs) return
        val track = selectedTrack ?: return
        val sessionId = activeSessionId ?: return
        val trackId = track.id.toLongOrNull() ?: return
        val identity = activeIdentity ?: return
        synchronized(outbox) {
            val eventId = draftEventId ?: UUID.randomUUID().toString().also { draftEventId = it }
            val saved = ListeningQueuedSegment(
                baseUrl = identity.baseUrl,
                username = identity.username,
                event = ListeningSegmentEvent(
                    eventId = eventId,
                    sessionId = sessionId,
                    trackId = trackId,
                    startMs = startMs.coerceAtLeast(0L),
                    endMs = endMs,
                ),
                completed = false,
            )
            val existing = outbox.events.indexOfFirst { it.event.eventId == eventId }
            if (existing >= 0) outbox.events[existing] = saved else outbox.events += saved
            persistOutbox()
        }
    }

    private fun completeDraft(startMs: Long, endMs: Long) {
        val track = selectedTrack ?: return
        val sessionId = activeSessionId ?: return
        val trackId = track.id.toLongOrNull() ?: return
        val identity = activeIdentity ?: return
        synchronized(outbox) {
            val existingId = draftEventId
            val saved = ListeningQueuedSegment(
                baseUrl = identity.baseUrl,
                username = identity.username,
                event = ListeningSegmentEvent(
                    eventId = existingId ?: UUID.randomUUID().toString(),
                    sessionId = sessionId,
                    trackId = trackId,
                    startMs = startMs.coerceAtLeast(0L),
                    endMs = endMs.coerceAtLeast(0L),
                ),
                completed = true,
            )
            val existing = existingId?.let { id -> outbox.events.indexOfFirst { it.event.eventId == id } } ?: -1
            if (existing >= 0) outbox.events[existing] = saved else outbox.events += saved
            persistOutbox()
        }
        draftEventId = null
    }

    private fun clearSample() {
        lastPositionMs = null
        lastSampleNanos = null
        segmentStartMs = null
        segmentDurationMs = 0L
        draftEventId = null
    }

    private suspend fun drainOutbox() {
        val config = KordClient.default.getConfig()
        if (config.baseUrl.isBlank() || config.username.isBlank() || config.token.isNullOrBlank()) return
        val base = config.baseUrl.trimEnd('/')
        val requestConfig = config.copy(baseUrl = base)
        val username = config.username
        val sessions = synchronized(outbox) {
            outbox.sessions.filter {
                ListeningSessionIdentity(it.baseUrl, it.username).matches(base, username) && it.blockedReason == null
            }
        }
        for (session in sessions) {
            try {
                KordClient.default.registerListeningSession(
                    sessionId = session.sessionId,
                    trackId = session.trackId,
                    configSnapshot = requestConfig,
                )
                synchronized(outbox) {
                    outbox.sessions.removeAll { it.sessionId == session.sessionId && it.baseUrl == base && it.username == username }
                    persistOutbox()
                }
            } catch (error: ListeningApiException) {
                if (error.statusCode == 404 || error.statusCode == 409) {
                    synchronized(outbox) {
                        val index = outbox.sessions.indexOfFirst { it.sessionId == session.sessionId }
                        if (index >= 0) {
                            outbox.sessions[index] = outbox.sessions[index].copy(blockedReason = error.message)
                            persistOutbox()
                        }
                    }
                    logger.w(error) { "Сессия прослушивания сохранена в очереди как требующая внимания" }
                    continue
                }
                logger.w(error) { "Не удалось зарегистрировать сессию прослушивания; повторим позже" }
                return
            } catch (error: Throwable) {
                logger.w(error) { "Не удалось зарегистрировать сессию прослушивания; повторим позже" }
                return
            }
        }

        val sessionStates = synchronized(outbox) {
            outbox.sessions.associate { it.sessionId to it.blockedReason }
        }
        val eventsBySession = synchronized(outbox) {
            outbox.events.asSequence()
                .filter {
                    it.completed && it.blockedReason == null &&
                        ListeningSessionIdentity(it.baseUrl, it.username).matches(base, username) &&
                        it.event.sessionId !in sessionStates
                }
                .groupBy { it.event.sessionId }
                .mapValues { (_, queued) -> queued.take(100) }
        }
        for ((sessionId, queuedEvents) in eventsBySession) {
            try {
                val accepted = KordClient.default.sendListeningSegments(
                    events = queuedEvents.map { it.event },
                    configSnapshot = requestConfig,
                )
                if (accepted.isNotEmpty()) synchronized(outbox) {
                    outbox.events.removeAll { queued ->
                        queued.baseUrl == base && queued.username == username && queued.event.eventId in accepted
                    }
                    persistOutbox()
                }
            } catch (error: ListeningApiException) {
                if (error.statusCode == 404 || error.statusCode == 409) {
                    synchronized(outbox) {
                        outbox.events.indices
                            .filter { index -> outbox.events[index].event.sessionId == sessionId }
                            .forEach { index ->
                                outbox.events[index] = outbox.events[index].copy(blockedReason = error.message)
                            }
                        persistOutbox()
                    }
                    logger.w(error) { "Участки сессии сохранены в очереди как требующие внимания" }
                    continue
                }
                logger.w(error) { "Не удалось отправить участки прослушивания; повторим позже" }
                return
            } catch (error: Throwable) {
                logger.w(error) { "Не удалось отправить участки прослушивания; повторим позже" }
                return
            }
        }
    }

    private fun loadOutbox(): ListeningOutbox = runCatching {
        val loaded = if (Files.exists(outboxPath)) {
            json.decodeFromString<ListeningOutbox>(Files.readString(outboxPath))
        } else {
            ListeningOutbox()
        }
        // A crash leaves at most one unfinished draft per active playback. Its persisted end is safe to retry.
        loaded.events.indices.forEach { index ->
            if (!loaded.events[index].completed) loaded.events[index] = loaded.events[index].copy(completed = true)
        }
        loaded
    }.getOrElse { error ->
        logger.w(error) { "Не удалось прочитать очередь прослушивания" }
        ListeningOutbox()
    }

    private fun persistOutbox() {
        runCatching {
            Files.createDirectories(outboxPath.parent)
            val temp = outboxPath.resolveSibling(outboxPath.fileName.toString() + ".tmp")
            Files.writeString(temp, json.encodeToString(outbox))
            try {
                Files.move(temp, outboxPath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: Exception) {
                Files.move(temp, outboxPath, StandardCopyOption.REPLACE_EXISTING)
            }
        }.onFailure { error -> logger.e(error) { "Не удалось сохранить очередь прослушивания" } }
    }

}
