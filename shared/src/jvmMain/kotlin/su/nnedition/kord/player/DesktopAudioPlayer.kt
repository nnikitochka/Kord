package su.nnedition.kord.player

import co.touchlab.kermit.Logger
import kotlinx.coroutines.runBlocking
import com.sun.net.httpserver.HttpServer
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.URI
import java.util.UUID
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import su.nnedition.kord.data.remote.KordClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import su.nnedition.kord.data.model.Track
import uk.co.caprica.vlcj.factory.discovery.NativeDiscovery
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter
import uk.co.caprica.vlcj.player.base.State
import uk.co.caprica.vlcj.player.component.AudioPlayerComponent
import kotlin.time.Duration.Companion.milliseconds

class DesktopAudioPlayer : AudioPlayer {
    private val logger = Logger.withTag("DesktopAudioPlayer")
    private val playerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _currentTrack = MutableStateFlow<Track?>(null)
    override val currentTrack: StateFlow<Track?> = _currentTrack.asStateFlow()

    private val _queue = MutableStateFlow<List<Track>>(emptyList())
    override val queue: StateFlow<List<Track>> = _queue.asStateFlow()

    private val _state = MutableStateFlow(PlayerState.IDLE)
    override val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    override val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    override val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _volume = MutableStateFlow(1.0f)
    override val volume: StateFlow<Float> = _volume.asStateFlow()

    private var loadedMediaTrackId: String? = null
    private var streamServer: HttpServer? = null
    private var streamExecutor: ExecutorService? = null
    private var streamPath: String = ""
    private val lastVlcTimeChangeNanos = AtomicLong(System.nanoTime())
    private val positionStallLogged = AtomicBoolean(false)

    init {
        playerScope.launch {
            while (true) {
                ListeningReporter.sample(_currentTrack.value, _state.value, _positionMs.value)
                if (_state.value == PlayerState.PLAYING &&
                    System.nanoTime() - lastVlcTimeChangeNanos.get() > 10_000_000_000L &&
                    positionStallLogged.compareAndSet(false, true)
                ) {
                    val vlcState = runCatching { playerComponent?.mediaPlayer()?.status()?.state() }.getOrNull()
                    logger.w {
                        "VLC position stopped changing: playerState=${_state.value}, vlcState=$vlcState, " +
                            "trackId=${_currentTrack.value?.id}, positionMs=${_positionMs.value}, durationMs=${_durationMs.value}"
                    }
                }
                delay(500.milliseconds)
            }
        }
    }

    private val playerComponent: AudioPlayerComponent? by lazy {
        try {
            val discovered = NativeDiscovery().discover()
            logger.i { "VLC NativeDiscovery результат: $discovered" }
            val component = AudioPlayerComponent()
            val mp = component.mediaPlayer()

            mp.events().addMediaPlayerEventListener(object : MediaPlayerEventAdapter() {
                override fun playing(mediaPlayer: MediaPlayer?) {
                    logger.i { "VLC playing: trackId=${_currentTrack.value?.id}" }
                    lastVlcTimeChangeNanos.set(System.nanoTime())
                    positionStallLogged.set(false)
                    _state.value = PlayerState.PLAYING
                }

                override fun paused(mediaPlayer: MediaPlayer?) {
                    logger.i { "VLC paused: trackId=${_currentTrack.value?.id}" }
                    _state.value = PlayerState.PAUSED
                }

                override fun stopped(mediaPlayer: MediaPlayer?) {
                    logger.i { "VLC stopped: trackId=${_currentTrack.value?.id}" }
                    _state.value = PlayerState.IDLE
                }

                override fun finished(mediaPlayer: MediaPlayer?) {
                    // Finalize before VLC position is reset, so the last interval is retained.
                    ListeningReporter.sample(_currentTrack.value, PlayerState.IDLE, _positionMs.value)
                    ListeningReporter.finished()
                    _state.value = PlayerState.IDLE
                    // Асинхронно переключаем на следующий трек в фоне, чтобы не блокировать LibVLC
                    playerScope.launch {
                        _positionMs.value = 0L
                        next()
                        if (_state.value != PlayerState.PLAYING && _state.value != PlayerState.BUFFERING) {
                            _state.value = PlayerState.IDLE
                        }
                    }
                }

                override fun error(mediaPlayer: MediaPlayer?) {
                    logger.e {
                        "VLC playback error: trackId=${_currentTrack.value?.id}, " +
                            "positionMs=${_positionMs.value}, durationMs=${_durationMs.value}"
                    }
                    _state.value = PlayerState.ERROR
                }

                override fun timeChanged(mediaPlayer: MediaPlayer?, newTime: Long) {
                    _positionMs.value = newTime
                    lastVlcTimeChangeNanos.set(System.nanoTime())
                    positionStallLogged.set(false)
                }

                override fun lengthChanged(mediaPlayer: MediaPlayer?, newLength: Long) {
                    if (newLength > 0) {
                        _durationMs.value = newLength
                    }
                }

                override fun buffering(mediaPlayer: MediaPlayer?, newCache: Float) {
                    logger.d { "VLC buffering: cache=${newCache}%, trackId=${_currentTrack.value?.id}" }
                    if (newCache < 100f && _state.value == PlayerState.PLAYING) {
                        _state.value = PlayerState.BUFFERING
                    } else if (newCache >= 100f && _state.value == PlayerState.BUFFERING) {
                        _state.value = PlayerState.PLAYING
                    }
                }
            })

            component
        } catch (e: Throwable) {
            logger.e(e) { "Не удалось инициализировать AudioPlayerComponent VLC: ${e.message}" }
            null
        }
    }

    override fun play(track: Track) {
        playTrackInternal(track, startPositionMs = 0L)
    }

    private fun playTrackInternal(track: Track, startPositionMs: Long) {
        ListeningReporter.newTrack(track)
        _state.value = PlayerState.BUFFERING
        _currentTrack.value = track
        _durationMs.value = track.durationSeconds * 1000L
        _positionMs.value = startPositionMs
        loadedMediaTrackId = track.id
        _state.value = PlayerState.BUFFERING

        if (_queue.value.isEmpty()) {
            _queue.value = listOf(track)
        } else if (_queue.value.none { it.id == track.id }) {
            _queue.value = _queue.value + track
        }

        playerScope.launch {
            val component = playerComponent
            if (component == null) {
                logger.e { "Плеер VLC не инициализирован" }
                _state.value = PlayerState.ERROR
                return@launch
            }

            logger.i { "Запуск воспроизведения '${track.title}' (смещение ${startPositionMs}мс)" }
            val mediaOptions = if (startPositionMs > 0L) {
                arrayOf(":start-time=${startPositionMs / 1000.0}")
            } else {
                emptyArray()
            }

            val localUrl = try {
                streamUrl(track.id)
            } catch (error: Exception) {
                logger.e(error) { "Не удалось открыть поток: ${error.message}" }
                _state.value = PlayerState.ERROR
                return@launch
            }
            val ok = component.mediaPlayer().media().play(localUrl, *mediaOptions)
            if (!ok) {
                logger.e { "Не удалось начать воспроизведение потока VLC" }
                _state.value = PlayerState.ERROR
            }
        }
    }

    @Synchronized
    internal fun streamUrl(trackId: String): String {
        require(trackId.toLongOrNull()?.let { it >= 0 } == true) { "Некорректный идентификатор трека" }
        if (streamServer == null) {
            val path = "/${UUID.randomUUID()}/"
            val server = HttpServer.create(
                InetSocketAddress("127.0.0.1", 0),
                0,
            )
            val executor = Executors.newCachedThreadPool { task ->
                Thread(task, "kord-stream").apply { isDaemon = true }
            }
            server.executor = executor
            server.createContext(path) { exchange ->
                var connection: HttpURLConnection? = null
                try {
                    val id = exchange.requestURI.path.removePrefix(path)
                    if (exchange.requestMethod !in setOf("GET", "HEAD") ||
                        id.toLongOrNull()?.let { it >= 0 } != true
                    ) {
                        exchange.sendResponseHeaders(400, -1)
                    } else {
                        val config = KordClient.default.getConfig()
                        val token = config.token
                        if (token == null) {
                            exchange.sendResponseHeaders(401, -1)
                        } else {
                            val url = URI("${config.baseUrl}/api/v1/tracks/$id/stream").toURL()
                            val upstream = url.openConnection() as HttpURLConnection
                            connection = upstream
                            upstream.instanceFollowRedirects = false
                            upstream.connectTimeout = 5000
                            upstream.readTimeout = 30000
                            upstream.requestMethod = exchange.requestMethod
                            upstream.setRequestProperty("Authorization", "Bearer $token")
                            val playerId = runBlocking { KordClient.default.players.id(config) }
                            upstream.setRequestProperty("X-Player-Id", playerId)
                            listOf("Range", "If-Range").forEach { header ->
                                exchange.requestHeaders.getFirst(header)?.let { upstream.setRequestProperty(header, it) }
                            }
                            val status = upstream.responseCode
                            val requestedRange = exchange.requestHeaders.getFirst("Range")
                            val requestStartedNanos = System.nanoTime()
                            var bytesCopied = 0L
                            if (status == 401) {
                                KordClient.default.notifyUnauthorized(token)
                            }
                            listOf("Content-Type", "Content-Range", "Accept-Ranges", "ETag", "Last-Modified").forEach { header ->
                                upstream.getHeaderField(header)?.let { exchange.responseHeaders.set(header, it) }
                            }
                            if (exchange.requestMethod == "HEAD") {
                                upstream.getHeaderField("Content-Length")?.let { exchange.responseHeaders.set("Content-Length", it) }
                                exchange.sendResponseHeaders(status, -1)
                            } else {
                                val length = upstream.getHeaderFieldLong("Content-Length", -1)
                                exchange.sendResponseHeaders(status, if (length > 0) length else 0)
                                val body = if (status >= 400) upstream.errorStream else upstream.inputStream
                                if (body != null) {
                                    body.use { input ->
                                        val output = exchange.responseBody
                                        try {
                                            output.use {
                                                bytesCopied = StreamBodyCopier.copy(input, output, length)
                                            }
                                        } catch (error: UpstreamTruncatedException) {
                                            bytesCopied = error.bytesCopied
                                            logger.w(error) {
                                                "Stream upstream truncated: trackId=$id, status=$status, range=$requestedRange, " +
                                                    "bytes=$bytesCopied, expectedBytes=${error.expectedBytes}, " +
                                                    "elapsedMs=${(System.nanoTime() - requestStartedNanos) / 1_000_000}"
                                            }
                                            throw error
                                        } catch (error: DownstreamClosedException) {
                                            bytesCopied = error.bytesCopied
                                            logger.i {
                                                "Stream downstream closed: trackId=$id, status=$status, range=$requestedRange, " +
                                                    "bytes=$bytesCopied, expectedBytes=$length, " +
                                                    "elapsedMs=${(System.nanoTime() - requestStartedNanos) / 1_000_000}"
                                            }
                                            throw error
                                        } catch (error: IOException) {
                                            if (length >= 0 && bytesCopied >= length) {
                                                logger.i {
                                                    "Stream downstream closed: trackId=$id, status=$status, range=$requestedRange, " +
                                                        "bytes=$bytesCopied, expectedBytes=$length, phase=close, " +
                                                        "elapsedMs=${(System.nanoTime() - requestStartedNanos) / 1_000_000}"
                                                }
                                                throw DownstreamClosedException(bytesCopied, error)
                                            }
                                            logger.w(error) {
                                                "Stream upstream read failed: trackId=$id, status=$status, range=$requestedRange, " +
                                                    "bytes=$bytesCopied, expectedBytes=$length, " +
                                                    "elapsedMs=${(System.nanoTime() - requestStartedNanos) / 1_000_000}"
                                            }
                                            throw error
                                        }
                                    }
                                }
                            }
                        }
                    }
                } catch (error: DownstreamClosedException) {
                    // VLC closed or replaced its local HTTP request; this is not an upstream media failure.
                } catch (error: UpstreamTruncatedException) {
                    // The upstream ended before its declared Content-Length; the local response is incomplete too.
                } catch (error: Exception) {
                    logger.w(error) {
                        "Stream proxy failed: method=${exchange.requestMethod}, range=${exchange.requestHeaders.getFirst("Range")}, " +
                            "reason=${error.javaClass.simpleName}: ${error.message}"
                    }
                    try {
                        exchange.sendResponseHeaders(502, -1)
                    } catch (_: Exception) {
                        // A response may already have been sent before the connection failed.
                    }
                } finally {
                    connection?.disconnect()
                    exchange.close()
                }
            }
            server.start()
            streamServer = server
            streamExecutor = executor
            streamPath = path
        }
        return "http://127.0.0.1:${requireNotNull(streamServer).address.port}$streamPath$trackId"
    }

    @Synchronized
    internal fun stopStreamProxy() {
        streamServer?.stop(0)
        streamServer = null
        streamExecutor?.shutdownNow()
        streamExecutor = null
        streamPath = ""
    }

    override fun setQueue(
        tracks: List<Track>,
        currentTrack: Track?,
        positionMs: Long,
        autoPlay: Boolean
    ) {
        _queue.value = tracks
        if (tracks.isEmpty()) {
            stopStreamProxy()
            stop()
            _currentTrack.value = null
            _durationMs.value = 0L
            return
        }
        val target = currentTrack ?: tracks.first()
        if (autoPlay) {
            playTrackInternal(target, positionMs)
        } else {
            load(target, positionMs)
        }
    }

    override fun load(track: Track, positionMs: Long) {
        _currentTrack.value = track
        _durationMs.value = track.durationSeconds * 1000L
        _positionMs.value = positionMs
        loadedMediaTrackId = null
        _state.value = PlayerState.PAUSED

        if (_queue.value.isEmpty()) {
            _queue.value = listOf(track)
        } else if (_queue.value.none { it.id == track.id }) {
            _queue.value = _queue.value + track
        }
    }

    override fun next() {
        val q = _queue.value
        val cur = _currentTrack.value
        val currentIndex = if (cur != null) q.indexOfFirst { it.id == cur.id } else -1
        if (currentIndex in 0 until q.lastIndex) {
            play(q[currentIndex + 1])
        }
    }

    override fun previous() {
        if (_positionMs.value > 3000L) {
            seekTo(0L)
            return
        }
        val q = _queue.value
        val cur = _currentTrack.value
        val currentIndex = if (cur != null) q.indexOfFirst { it.id == cur.id } else -1
        if (currentIndex > 0) {
            play(q[currentIndex - 1])
        } else {
            seekTo(0L)
        }
    }

    override fun pause() {
        ListeningReporter.sample(_currentTrack.value, PlayerState.PAUSED, _positionMs.value)
        _state.value = PlayerState.PAUSED
        playerScope.launch {
            try {
                playerComponent?.mediaPlayer()?.controls()?.pause()
            } catch (e: Throwable) {
                logger.w(e) { "Ошибка при pause(): ${e.message}" }
            }
        }
    }

    override fun resume() {
        val track = _currentTrack.value ?: return
        playerScope.launch {
            try {
                val component = playerComponent ?: return@launch
                val mp = component.mediaPlayer()
                if (loadedMediaTrackId == track.id && mp.status().state() == State.PAUSED) {
                    _state.value = PlayerState.PLAYING
                    mp.controls().play()
                } else {
                    playTrackInternal(track, _positionMs.value)
                }
            } catch (e: Throwable) {
                logger.w(e) { "Ошибка при resume(): ${e.message}" }
            }
        }
    }

    override fun togglePlayPause() {
        if (_state.value == PlayerState.PLAYING) {
            pause()
        } else if (_currentTrack.value != null) {
            resume()
        }
    }

    override fun stop() {
        ListeningReporter.sample(_currentTrack.value, PlayerState.IDLE, _positionMs.value)
        ListeningReporter.stopped()
        _state.value = PlayerState.IDLE
        _positionMs.value = 0L
        loadedMediaTrackId = null
        playerScope.launch {
            try {
                playerComponent?.mediaPlayer()?.controls()?.stop()
            } catch (e: Throwable) {
                logger.w(e) { "Ошибка при stop(): ${e.message}" }
            }
        }
    }

    override fun seekTo(positionMs: Long) {
        ListeningReporter.beforeSeek()
        _positionMs.value = positionMs
        playerScope.launch {
            try {
                val mp = playerComponent?.mediaPlayer()
                if (mp != null && loadedMediaTrackId == _currentTrack.value?.id) {
                    mp.controls().setTime(positionMs)
                }
            } catch (e: Throwable) {
                logger.w(e) { "Ошибка при seekTo(): ${e.message}" }
            }
        }
    }

    override fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _volume.value = clamped
        playerScope.launch {
            try {
                playerComponent?.mediaPlayer()?.audio()?.setVolume((clamped * 100).toInt())
            } catch (e: Throwable) {
                logger.w(e) { "Ошибка при setVolume(): ${e.message}" }
            }
        }
    }

    override fun release() {
        ListeningReporter.offline()
        stopStreamProxy()
        try {
            playerScope.cancel()
            playerComponent?.release()
        } catch (e: Throwable) {
            logger.w(e) { "Ошибка при освобождении VLC: ${e.message}" }
        }
    }
}
