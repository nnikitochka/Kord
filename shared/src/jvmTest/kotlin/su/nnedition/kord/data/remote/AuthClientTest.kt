package su.nnedition.kord.data.remote

import com.sun.net.httpserver.HttpServer
import io.ktor.client.HttpClient
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertFailsWith

class AuthClientTest {
    @Test
    fun loginErrorsExplainWhatTheUserCanDo() = runBlocking {
        val status = AtomicInteger(401)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1/auth/login") { exchange ->
            exchange.requestBody.close()
            exchange.sendResponseHeaders(status.get(), -1)
            exchange.close()
        }
        server.start()
        val http = HttpClient()
        try {
            val client = AuthClient(http)
            val base = "http://127.0.0.1:${server.address.port}"
            val denied = assertFailsWith<AuthenticationException> {
                client.login(base, "alice", "test-password")
            }
            assertTrue(denied.message.orEmpty().contains("имя пользователя или пароль"))
            assertFalse(denied.message.orEmpty().contains("test-password"))
            status.set(429)
            val limited = assertFailsWith<IllegalStateException> {
                client.login(base, "alice", "test-password")
            }
            assertTrue(limited.message.orEmpty().contains("Слишком много попыток"))
            status.set(503)
            val unavailable = assertFailsWith<IllegalStateException> {
                client.login(base, "alice", "test-password")
            }
            assertTrue(unavailable.message.orEmpty().contains("Ошибка на стороне сервера"))
        } finally {
            http.close()
            server.stop(0)
        }
    }

    @Test
    fun loginAndCurrentUserUseApiContract() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1/health") { exchange ->
            val response = "{\"status\":\"UP\"}".toByteArray()
            exchange.sendResponseHeaders(200, response.size.toLong())
            exchange.responseBody.use { it.write(response) }
        }
        server.createContext("/api/v1/auth/login") { exchange ->
            assertEquals("POST", exchange.requestMethod)
            assertFalse(exchange.requestURI.toString().contains("secret"))
            assertTrue(exchange.requestBody.bufferedReader().readText().contains("secret"))
            val response = "{\"accessToken\":\"session-token\",\"expiresAt\":\"2030-01-01T00:00:00Z\"}".toByteArray()
            exchange.sendResponseHeaders(200, response.size.toLong())
            exchange.responseBody.use { it.write(response) }
        }
        server.createContext("/api/v1/me") { exchange ->
            assertEquals("Bearer session-token", exchange.requestHeaders.getFirst("Authorization"))
            val response = "{\"id\":42,\"username\":\"alice\",\"role\":\"ADMIN\"}".toByteArray()
            exchange.sendResponseHeaders(200, response.size.toLong())
            exchange.responseBody.use { it.write(response) }
        }
        server.start()
        val http = HttpClient()
        try {
            val client = AuthClient(http)
            val base = "http://127.0.0.1:${server.address.port}"
            assertTrue(client.health(base))
            val session = client.login(base, "alice", "secret")
            assertEquals("session-token", session.accessToken)
            assertEquals("2030-01-01T00:00:00Z", session.expiresAt)
            assertEquals("ADMIN", client.currentUser(base, session.accessToken).role)
        } finally {
            http.close()
            server.stop(0)
        }
    }
}
