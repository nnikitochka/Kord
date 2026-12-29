package su.nnedition.kord.data.remote

import com.russhwolf.settings.Settings
import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import su.nnedition.kord.getPlatform

@Serializable
private data class Registration(
    val client: String, val version: String, val platform: String, val device: String?, val id: String?,
)

@Serializable
private data class Registered(val id: String)

@Serializable
internal data class PlaybackUpdate(
    val state: String, val sessionId: String? = null, val trackId: Long? = null, val positionMs: Long? = null,
)

internal class PlayerConnection(private val http: HttpClient, private val current: () -> ServerConfig) {
    private val lock = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var heartbeat: Job? = null
    private var binding: Pair<ServerConfig, String>? = null
    private val settings by lazy { Settings() }
    private val json = Json { ignoreUnknownKeys = true }

    fun start() {
        stop()
        val account = current()
        heartbeat = scope.launch {
            while (isActive && current() == account) {
                try {
                    report(account, PlaybackUpdate("HEARTBEAT"))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // A disconnected server must not prevent login or local playback.
                }
                delay(15_000)
            }
        }
    }

    fun stop() {
        heartbeat?.cancel()
        heartbeat = null
    }

    suspend fun id(account: ServerConfig): String = lock.withLock {
        check(account == current())
        val token = requireNotNull(account.token)
        binding?.takeIf { it.first == account }?.let { return it.second }
        val key = "${account.baseUrl.length}:${account.baseUrl}${account.username}"
        val stored = runCatching {
            json.decodeFromString<Map<String, String>>(settings.getString("playerIds", "{}"))
        }.getOrDefault(emptyMap())
        val id = register("${account.baseUrl}/api/v1/players", token, stored[key])
        check(account == current())
        binding = account to id
        if (stored[key] != id) runCatching {
            settings.putString("playerIds", json.encodeToString(stored + (key to id)))
        }
        id
    }

    suspend fun guest(baseUrl: String, share: String): String =
        register("${baseUrl.trimEnd('/')}/api/v1/public/shares/${share.encodeURLPathPart()}/players", null, null)

    private suspend fun register(url: String, token: String?, previous: String?): String {
        val platform = getPlatform()
        val registration = Registration("Kord", platform.version, platform.name.take(128),
            platform.device?.trim()?.takeIf(String::isNotBlank)?.take(255), previous)
        val response = http.post(url) {
            if (token != null) bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(registration))
        }
        val body = response.bodyAsText()
        if (response.status.value == 404 && previous != null) return register(url, token, null)
        check(response.status.value in 200..299) { "Player registration failed: HTTP ${response.status.value}" }
        return json.decodeFromString<Registered>(body).id
    }

    suspend fun report(account: ServerConfig, update: PlaybackUpdate) {
        val token = account.token ?: return
        val playerId = id(account)
        val response = http.put("${account.baseUrl}/api/v1/me/player/playback") {
            bearerAuth(token)
            header("X-Player-Id", playerId)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(update))
        }
        response.bodyAsText()
        check(response.status.value == 204) { "Player update failed: HTTP ${response.status.value}" }
    }
}
