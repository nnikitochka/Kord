package su.nnedition.kord.data.remote

import com.sun.net.httpserver.HttpServer
import io.ktor.client.HttpClient
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import java.net.InetSocketAddress

class AuthClientTest {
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
