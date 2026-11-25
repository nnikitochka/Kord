package su.nnedition.kord.data.repository

import com.russhwolf.settings.Settings
import java.lang.reflect.Proxy
import java.nio.file.Files
import su.nnedition.kord.data.model.UserSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SecureAuthRepositoryTest {
    @Test
    fun restoresTokenFromSecretServiceWithoutWritingItToSettings() {
        if (!System.getProperty("os.name").startsWith("Linux", ignoreCase = true)) return
        val directory = Files.createTempDirectory("kord-secret-test")
        val store = directory.resolve("secret")
        val executable = directory.resolve("secret-tool")
        val escapedStore = store.toString().replace("'", "'\\''")
        Files.writeString(
            executable,
            """#!/bin/sh
case "${'$'}1" in
  store) cat > '$escapedStore' ;;
  lookup) cat '$escapedStore' ;;
  clear) rm -f '$escapedStore' ;;
esac
""",
        )
        executable.toFile().setExecutable(true)
        val values = mutableMapOf<String, String>()
        val settings = Proxy.newProxyInstance(
            Settings::class.java.classLoader,
            arrayOf(Settings::class.java),
        ) { _, method, args ->
            when (method.name) {
                "remove" -> { values.remove(args[0] as String); Unit }
                "putString" -> { values[args[0] as String] = args[1] as String; Unit }
                "getStringOrNull" -> values[args[0] as String]
                else -> error("Unexpected Settings method: ${method.name}")
            }
        } as Settings
        try {
            val session = UserSession("https://example.test", "alice", "secret-token")
            SecureAuthRepository(settings, executable.toString()).saveSession(session)
            assertFalse(values.values.any { it.contains("secret-token") })
            val restored = SecureAuthRepository(settings, executable.toString()).getSession()
            assertEquals(session, restored)
            SecureAuthRepository(settings, executable.toString()).clear()
            assertFalse(Files.exists(store))
        } finally {
            Files.deleteIfExists(store)
            Files.deleteIfExists(executable)
            Files.deleteIfExists(directory)
        }
    }

    @Test
    fun keepsTokenInMemoryWhenSecretServiceIsUnavailable() {
        val values = mutableMapOf<String, String>("auth_token" to "old-password")
        val settings = Proxy.newProxyInstance(
            Settings::class.java.classLoader,
            arrayOf(Settings::class.java),
        ) { _, method, args ->
            when (method.name) {
                "remove" -> { values.remove(args[0] as String); Unit }
                "putString" -> { values[args[0] as String] = args[1] as String; Unit }
                "getStringOrNull" -> values[args[0] as String]
                else -> error("Unexpected Settings method: ${method.name}")
            }
        } as Settings
        val repository = SecureAuthRepository(settings, "/nonexistent/kord-secret-tool")
        assertFalse(values.containsKey("auth_token"))
        val session = UserSession("https://example.test", "alice", "secret-token")
        repository.saveSession(session)
        assertEquals(session, repository.getSession())
        assertFalse(values.values.any { it.contains("secret-token") })
        val afterRestart = SecureAuthRepository(settings, "/nonexistent/kord-secret-tool")
        assertNull(afterRestart.getSession())
        assertNotNull(repository.getSession())
        repository.clear()
        assertNull(repository.getSession())
    }
}
