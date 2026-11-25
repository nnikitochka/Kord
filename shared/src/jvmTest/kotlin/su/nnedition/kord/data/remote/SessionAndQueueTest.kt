package su.nnedition.kord.data.remote

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import su.nnedition.kord.data.repository.MemoryAuthRepository
import su.nnedition.kord.data.model.UserSession
import su.nnedition.kord.service.AuthService
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SessionAndQueueTest {
    @Test
    fun sessionAndQueueUseBearerHeader() = runBlocking {
        val requests = mutableListOf<Triple<String, String?, String>>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1") { exchange ->
            val body = exchange.requestBody.bufferedReader().use { it.readText() }
            requests.add(Triple(exchange.requestURI.toString(), exchange.requestHeaders.getFirst("Authorization"), body))
            val response = when (exchange.requestURI.path) {
                "/api/v1/auth/login" -> """{"accessToken":"safe-token","expiresAt":"2030-01-01T00:00:00Z"}"""
                "/api/v1/me" -> """{"id":1,"username":"alice","role":"ADMIN"}"""
                "/api/v1/me/play-queue" -> """{"trackIds":[7],"currentTrackId":7,"positionMillis":123,"updatedAt":null,"tracks":[{"id":7,"title":"Song","artist":"Artist","album":null,"durationSeconds":42}]}"""
                "/api/v1/auth/logout" -> "{}"
                else -> error("Unexpected request")
            }
            exchange.respond(response)
        }
        server.start()
        val base = "http://127.0.0.1:${server.address.port}"
        val client = KordClient()
        val repository = MemoryAuthRepository()
        val service = AuthService(client, repository)
        try {
            val session = service.login(base, "alice", "secret").getOrThrow()
            assertTrue(session.isAdmin)
            assertNotNull(service.restoreSession())
            val queue = client.getPlayQueue().getOrThrow()
            assertEquals("7", queue.currentTrackId)
            assertEquals(123L, queue.positionMs)
            assertEquals("$base/api/v1/tracks/7/stream", queue.tracks.single().streamUrl)
            client.savePlayQueue(listOf("7"), "7", 250).getOrThrow()
            service.logout()
            assertEquals(null, repository.getSession())
            assertTrue(requests.all { !it.first.contains("safe-token") && !it.first.contains("secret") })
            assertTrue(requests.drop(1).all { it.second == "Bearer safe-token" })
            assertTrue(requests.any { it.third.contains("\"positionMillis\":250") })
            assertFalse(requests.any { it.first.startsWith("/rest/") })
        } finally {
            client.close()
            server.stop(0)
        }
    }

    @Test
    fun expiredSessionIsRemovedButServerFailurePreservesIt() = runBlocking {
        var status = 503
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1/me") { exchange ->
            exchange.sendResponseHeaders(status, -1)
            exchange.close()
        }
        server.start()
        val repository = MemoryAuthRepository()
        val client = KordClient()
        val service = AuthService(client, repository)
        try {
            repository.saveSession(UserSession("http://127.0.0.1:${server.address.port}", "alice", "token"))
            assertEquals(null, service.restoreSession())
            assertNotNull(repository.getSession())
            status = 401
            assertEquals(null, service.restoreSession())
            assertEquals(null, repository.getSession())
        } finally {
            client.close()
            server.stop(0)
        }
    }

    @Test
    fun queueUnauthorizedEndsActiveSession() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1") { exchange ->
            when (exchange.requestURI.path) {
                "/api/v1/auth/login" -> exchange.respond("""{"accessToken":"token","expiresAt":"2030-01-01T00:00:00Z"}""")
                "/api/v1/me" -> exchange.respond("""{"id":1,"username":"alice","role":"USER"}""")
                else -> { exchange.sendResponseHeaders(401, -1); exchange.close() }
            }
        }
        server.start()
        val repository = MemoryAuthRepository()
        val client = KordClient()
        val service = AuthService(client, repository)
        try {
            service.login("http://127.0.0.1:${server.address.port}", "alice", "password").getOrThrow()
            assertTrue(client.getPlayQueue().isFailure)
            withTimeout(3000) {
                while (service.currentSession.value != null) delay(10)
            }
            withTimeout(3000) {
                while (repository.getSession() != null) delay(10)
            }
        } finally {
            client.close()
            server.stop(0)
        }
    }

    private fun HttpExchange.respond(body: String) {
        val data = body.toByteArray()
        sendResponseHeaders(200, data.size.toLong())
        responseBody.use { it.write(data) }
    }
}
