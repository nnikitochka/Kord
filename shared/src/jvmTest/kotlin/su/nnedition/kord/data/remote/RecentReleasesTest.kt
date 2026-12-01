package su.nnedition.kord.data.remote

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RecentReleasesTest {
    @Test
    fun requestsNinetyDaysAndMapsReleaseDatesWithoutLosingPrecision() = runBlocking {
        val requests = CopyOnWriteArrayList<Pair<String, String?>>()
        val body = AtomicReference(
            """{"items":[
                {"id":"a1","name":"Full date","artist":"Artist","year":2026,"releaseDate":"2026-11-20","trackCount":12},
                {"id":"a2","name":"Month","releaseDate":"2026-11"},
                {"id":"a3","name":"Year","releaseDate":"2026"},
                {"id":"a4","name":"Unknown"}
            ],"total":4}""",
        )
        val status = AtomicInteger(200)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1/albums") { exchange ->
            requests.add(exchange.requestURI.toString() to exchange.requestHeaders.getFirst("Authorization"))
            exchange.requestBody.close()
            val bytes = body.get().toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(status.get(), bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        val client = KordClient()
        val base = "http://127.0.0.1:${server.address.port}"
        client.setSession(base, "alice", "test-token")
        try {
            val albums = client.getRecentReleases(days = 90, size = 10, offset = 20).getOrThrow()
            assertEquals(4, albums.size)
            assertEquals("Full date", albums.first().title)
            assertEquals(12, albums.first().songCount)
            assertEquals(listOf("2026-11-20", "2026-11", "2026", null), albums.map { it.releaseDate })
            assertEquals("$base/api/v1/albums/a1/artwork", albums.first().coverArtUrl)
            assertEquals(
                "/api/v1/albums?releasedWithinDays=90&limit=10&offset=20" to "Bearer test-token",
                requests.single(),
            )

            body.set("""{"items":[],"total":0}""")
            assertTrue(client.getRecentReleases().getOrThrow().isEmpty())
            assertTrue(requests.last().first.contains("releasedWithinDays=90"))

            status.set(400)
            body.set("""{"code":"invalid_request","message":"Unsupported filter"}""")
            assertTrue(client.getRecentReleases().isFailure)
            assertTrue(client.getRecentReleases(days = 0).isFailure)
            assertEquals(3, requests.size)
        } finally {
            client.close()
            server.stop(0)
        }
    }
}
