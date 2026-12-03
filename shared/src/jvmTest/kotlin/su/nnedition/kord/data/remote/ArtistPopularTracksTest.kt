package su.nnedition.kord.data.remote

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ArtistPopularTracksTest {
    @Test
    fun loadsFullTracksInPopularityOrderAndHandlesEmptyResult() = runBlocking {
        val requests = CopyOnWriteArrayList<String>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1/artists/library.artist/popular-tracks") { exchange ->
            requests.add(exchange.requestURI.toString())
            val response = "{\"tracks\":[{\"trackId\":\"library.second\",\"title\":\"Second\",\"artist\":\"Artist\",\"album\":\"Album\",\"completedListens\":8},{\"trackId\":\"library.first\",\"title\":\"First\",\"artist\":\"Artist\",\"album\":\"Album\",\"completedListens\":4}]}"
            exchange.responseHeaders.set("Content-Type", "application/json")
            val bytes = response.toByteArray()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.createContext("/api/v1/artists/library.empty/popular-tracks") { exchange ->
            requests.add(exchange.requestURI.toString())
            val bytes = "{\"tracks\":[]}".toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.createContext("/api/v1/tracks") { exchange ->
            requests.add(exchange.requestURI.toString())
            val id = exchange.requestURI.path.substringAfterLast('/')
            val response = "{\"id\":\"$id\",\"title\":\"${id.substringAfter('.')}\",\"artist\":\"Artist\",\"album\":\"Album\",\"durationSeconds\":123}"
            exchange.responseHeaders.set("Content-Type", "application/json")
            val bytes = response.toByteArray()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.createContext("/api/v1/favorites/tracks") { exchange ->
            requests.add(exchange.requestURI.toString())
            val bytes = "{\"items\":[],\"total\":0}".toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        val client = KordClient()
        client.setSession("http://127.0.0.1:${server.address.port}", "alice", "test-token")
        try {
            val tracks = client.getArtistPopularTracks("library.artist").getOrThrow()
            assertEquals(listOf("library.second", "library.first"), tracks.map { it.id })
            assertEquals(listOf("second", "first"), tracks.map { it.title })
            assertEquals(listOf(123L, 123L), tracks.map { it.durationSeconds })
            assertTrue(client.getArtistPopularTracks("library.empty").getOrThrow().isEmpty())
            assertTrue(requests.contains("/api/v1/artists/library.artist/popular-tracks"))
            assertEquals(1, requests.count { it.startsWith("/api/v1/favorites/tracks?") })
            assertEquals(2, requests.count { it.startsWith("/api/v1/tracks/") })
        } finally {
            client.close()
            server.stop(0)
        }
    }
}
