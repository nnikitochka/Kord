package su.nnedition.kord.data.repository

import com.russhwolf.settings.Settings
import java.util.concurrent.TimeUnit
import su.nnedition.kord.data.model.UserSession

/** Stores the token in the desktop Secret Service; only non-secret metadata is kept in settings. */
internal class SecureAuthRepository(
    private val settings: Settings = Settings(),
    private val secretTool: String = "secret-tool",
) : AuthRepository {
    @Volatile
    private var memory: UserSession? = null

    init {
        // Earlier versions stored the password under this key; it is not a bearer token.
        settings.remove("auth_token")
        settings.remove("auth_is_admin")
    }

    override fun saveSession(session: UserSession) {
        memory = session
        val stored = command(listOf("store", "--label=Kord session", "application", "kord", "type", "access-token"), session.token) != null
        if (stored) {
            settings.putString("auth_server_url", session.serverUrl)
            settings.putString("auth_username", session.username)
        } else {
            settings.remove("auth_server_url")
            settings.remove("auth_username")
        }
    }

    override fun getSession(): UserSession? {
        memory?.let { return it }
        val url = settings.getStringOrNull("auth_server_url") ?: return null
        val username = settings.getStringOrNull("auth_username") ?: return null
        val token = command(listOf("lookup", "application", "kord", "type", "access-token"))?.trimEnd('\n', '\r')
            ?.takeIf { it.isNotEmpty() } ?: return null
        return UserSession(serverUrl = url, username = username, token = token)
    }

    override fun clear() {
        memory = null
        settings.remove("auth_server_url")
        settings.remove("auth_username")
        settings.remove("auth_token")
        settings.remove("auth_is_admin")
        command(listOf("clear", "application", "kord", "type", "access-token"))
    }

    private fun command(arguments: List<String>, input: String? = null): String? {
        if (!System.getProperty("os.name").startsWith("Linux", ignoreCase = true)) return null
        return try {
            val process = ProcessBuilder(listOf(secretTool) + arguments)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start()
            process.outputStream.bufferedWriter().use { writer ->
                if (input != null) writer.write(input)
            }
            if (!process.waitFor(3, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                null
            } else if (process.exitValue() == 0) {
                process.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }
}
