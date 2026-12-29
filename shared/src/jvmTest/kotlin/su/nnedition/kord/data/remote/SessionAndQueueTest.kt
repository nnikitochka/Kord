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
import su.nnedition.kord.player.DesktopAudioPlayer
import su.nnedition.kord.ui.artworkAuthorization
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import java.net.HttpURLConnection
import java.net.URI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SessionAndQueueTest {
    @Test
    fun creatingFirstAdminSignsInWithServerRole() = runBlocking {
        val calls = mutableListOf<String>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1") { exchange ->
            calls.add(exchange.requestURI.path)
            val response = when (exchange.requestURI.path) {
                "/api/v1/auth/setup" -> "{}"
                "/api/v1/auth/login" -> """{"accessToken":"token","expiresAt":"2030-01-01T00:00:00Z"}"""
                "/api/v1/me" -> """{"id":1,"username":"owner","role":"ADMIN"}"""
                else -> error("Unexpected request")
            }
            exchange.requestBody.close()
            exchange.respond(response)
        }
        server.start()
        val repository = MemoryAuthRepository()
        val client = KordClient()
        val service = AuthService(client, repository)
        try {
            val base = "http://127.0.0.1:${server.address.port}"
            val session = service.createInitialAdmin(base, "owner", "test-password-123").getOrThrow()
            assertTrue(session.isAdmin)
            assertEquals(session, repository.getSession())
            assertEquals(listOf("/api/v1/auth/setup", "/api/v1/auth/login", "/api/v1/me"), calls.take(3))
        } finally {
            client.close()
            server.stop(0)
        }
    }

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
                "/api/v1/me/play-queue" -> """{"trackIds":[7],"currentTrackId":7,"positionMillis":123,"updatedAt":null,"tracks":[{"id":7,"title":"Song","artist":"Artist","artists":["Artist","Guest"],"artistIds":["0","8"],"album":"Mix","albumId":"12","albumArtistId":"3","durationSeconds":42}]}"""
                "/api/v1/favorites/tracks" -> """{"items":[],"total":0}"""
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
            val queued = queue.tracks.single()
            assertEquals("12", queued.albumId)
            assertEquals("3", queued.albumArtistId)
            assertEquals(listOf("0", "8"), queued.artistIds)
            assertEquals("Artist, Guest", queued.displayArtist)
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

    @Test
    fun catalogUsesKordinatorApi() = runBlocking {
        val requests = mutableListOf<Pair<String, String?>>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1") { exchange ->
            requests.add(exchange.requestURI.path to exchange.requestHeaders.getFirst("Authorization"))
            val track = """{"id":7,"libraryId":4,"title":"Song","artist":"Primary","artists":["Primary","Guest"],"artistIds":["0","8"],"albumArtist":"Album Owner","albumArtistId":"31","album":"Album","albumId":"15","durationSeconds":42}"""
            val response = when (exchange.requestURI.path) {
                "/api/v1/artists" -> """{"items":[{"id":"31","name":"Artist","albumCount":1}],"total":1}"""
                "/api/v1/artists/31" -> """{"id":"31","name":"Artist","albumCount":0,"albums":[]}"""
                "/api/v1/albums" -> """{"items":[{"id":"15","name":"Album","artist":"Artist","artistId":"31","trackCount":1,"durationSeconds":42}],"total":1}"""
                "/api/v1/albums/16" -> """{"id":"16","name":"Album","artist":"Other Artist","artistId":"32"}"""
                "/api/v1/albums/15" -> """{"id":"15","name":"Album","artist":"Artist","artistId":"31","trackCount":1,"durationSeconds":42,"tracks":[$track]}"""
                "/api/v1/tracks/7" -> track
                "/api/v1/tracks/9" -> """{"id":9,"artists":[" Primary "," ",null,"Primary","Guest"],"artistIds":["0","1","2","3","8"]}"""
                "/api/v1/tracks/8" -> """{"id":8,"libraryId":4,"title":"Legacy Song","artist":"Legacy Artist","album":"Album"}"""
                "/api/v1/search" -> """{"tracks":[$track,$track,{"id":9,"album":"Album","albumId":"16"},{"id":10,"album":"Album"}]}"""
                "/api/v1/playlists" -> """[{"id":3,"name":"Mix","trackCount":1,"visibility":"PRIVATE"}]"""
                "/api/v1/playlists/3" -> """{"id":3,"name":"Mix","visibility":"PRIVATE","tracks":[$track]}"""
                "/api/v1/favorites/tracks" -> """{"items":[$track],"total":1}"""
                "/api/v1/favorites/albums", "/api/v1/favorites/artists" -> """{"items":[],"total":0}"""
                "/api/v1/tracks/7/lyrics" -> """{"offsetMillis":250,"lines":[{"startMs":1200,"text":"first line"},{"startMs":2300,"text":""},{"startMs":3400,"text":"last line"}]}"""
                "/api/v1/tracks/7/favorite" -> "{}"
                else -> error("Unexpected path: ${exchange.requestURI}")
            }
            exchange.respond(response)
        }
        server.start()
        val client = KordClient()
        client.setSession("http://127.0.0.1:${server.address.port}", "alice", "token")
        try {
            assertEquals("Artist", client.getArtists().getOrThrow().single().name)
            assertEquals("Artist", client.getArtist("31").getOrThrow().name)
            assertEquals("Album", client.getAlbumList().getOrThrow().single().title)
            assertEquals("Song", client.getAlbum("15").getOrThrow().tracks.single().title)
            val track = client.getTrack("7").getOrThrow()
            assertEquals("Song", track.title)
            assertEquals(listOf("Primary", "Guest"), track.artists)
            assertEquals("Primary, Guest", track.displayArtist)
            assertEquals("0", track.artistId)
            assertEquals(listOf("0", "8"), track.artistIds)
            assertEquals("31", track.albumArtistId)
            assertEquals("15", track.albumId)
            val result = client.search("Album").getOrThrow()
            assertEquals(listOf("15", "16"), result.albums.map { it.id })
            assertEquals(listOf("31", "32"), result.albums.map { it.artistId })
            val duplicateTags = client.getTrack("9").getOrThrow()
            assertEquals(track.artists, duplicateTags.artists)
            assertEquals(track.artistIds, duplicateTags.artistIds)
            val legacyTrack = client.getTrack("8").getOrThrow()
            assertEquals("Legacy Artist", legacyTrack.displayArtist)
            assertTrue(legacyTrack.artists.isEmpty())
            assertEquals(null, legacyTrack.albumId)
            assertEquals(null, legacyTrack.artistId)
            assertEquals("Song", client.search("Song").getOrThrow().tracks.first().title)
            assertEquals("Mix", client.getPlaylists().getOrThrow().single().name)
            val playlistTrack = client.getPlaylist("3").getOrThrow().tracks.single()
            assertEquals("Song", playlistTrack.title)
            assertEquals(track.artistIds, playlistTrack.artistIds)
            assertEquals(track.albumId, playlistTrack.albumId)
            assertTrue(client.getStarred().getOrThrow().tracks.single().isStarred)
            client.star(trackIds = listOf("7")).getOrThrow()
            client.unstar(trackIds = listOf("7")).getOrThrow()
            assertEquals("first line\n\nlast line", client.getLyrics("7").getOrThrow())
            assertTrue(requests.all { it.second == "Bearer token" })
        } finally {
            client.close()
            server.stop(0)
        }
    }

    @Test
    fun lyricsDistinguishMissingFromServerFailure() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1/tracks") { exchange ->
            val status = if (exchange.requestURI.path == "/api/v1/tracks/7/lyrics") 404 else 503
            exchange.sendResponseHeaders(status, -1)
            exchange.close()
        }
        server.start()
        val client = KordClient()
        client.setSession("http://127.0.0.1:${server.address.port}", "alice", "token")
        try {
            assertEquals(null, client.getLyrics("7").getOrThrow())
            assertTrue(client.getLyrics("8").isFailure)
        } finally {
            client.close()
            server.stop(0)
        }
    }

    @Test
    fun desktopStreamUsesAuthorizationAndForwardsRange() {
        var receivedToken: String? = null
        var receivedRange: String? = null
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        var receivedPlayer: String? = null
        server.createContext("/api/v1/players") { exchange ->
            exchange.respond("""{"id":"82cf9411-d6fa-4597-9710-dc6b174a5519"}""")
        }
        server.createContext("/api/v1/tracks/7/stream") { exchange ->
            receivedPlayer = exchange.requestHeaders.getFirst("X-Player-Id")
            receivedToken = exchange.requestHeaders.getFirst("Authorization")
            receivedRange = exchange.requestHeaders.getFirst("Range")
            val data = "cde".toByteArray()
            exchange.responseHeaders.set("Content-Range", "bytes 2-4/5")
            exchange.sendResponseHeaders(206, data.size.toLong())
            exchange.responseBody.use { it.write(data) }
        }
        server.start()
        KordClient.default.setSession("http://127.0.0.1:${server.address.port}", "alice", "secret-token")
        val player = DesktopAudioPlayer()
        try {
            val url = player.streamUrl("7")
            assertFalse(url.contains("secret-token"))
            val connection = URI(url).toURL().openConnection() as HttpURLConnection
            connection.setRequestProperty("Range", "bytes=2-4")
            assertEquals(206, connection.responseCode)
            assertEquals("bytes 2-4/5", connection.getHeaderField("Content-Range"))
            assertEquals("cde", connection.inputStream.bufferedReader().readText())
            connection.disconnect()
            assertEquals("Bearer secret-token", receivedToken)
            assertEquals("bytes=2-4", receivedRange)
            assertEquals("82cf9411-d6fa-4597-9710-dc6b174a5519", receivedPlayer)
        } finally {
            player.stopStreamProxy()
            KordClient.default.clearSession()
            server.stop(0)
        }
    }

    @Test
    fun artworkAuthorizationIsRestrictedToConfiguredServer() = runBlocking {
        val received = mutableListOf<String?>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            received.add(exchange.requestHeaders.getFirst("Authorization"))
            exchange.respond("ok")
        }
        val other = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        other.createContext("/") { exchange ->
            received.add(exchange.requestHeaders.getFirst("Authorization"))
            exchange.respond("ok")
        }
        server.start()
        other.start()
        val base = "http://127.0.0.1:${server.address.port}"
        KordClient.default.setSession(base, "alice", "secret-token")
        val client = HttpClient { install(artworkAuthorization); followRedirects = false }
        try {
            client.get("$base/api/v1/tracks/7/artwork").bodyAsText()
            client.get("$base/unrelated").bodyAsText()
            client.get("http://127.0.0.1:${other.address.port}/api/v1/tracks/7/artwork").bodyAsText()
            assertEquals(listOf("Bearer secret-token", null, null), received)
        } finally {
            client.close()
            KordClient.default.clearSession()
            server.stop(0)
            other.stop(0)
        }
    }

    @Test
    fun administrationUsesServerIdsAndRoles() = runBlocking {
        val requests = mutableListOf<Triple<String, String, String>>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1") { exchange ->
            val body = exchange.requestBody.bufferedReader().use { it.readText() }
            requests.add(Triple(exchange.requestMethod, exchange.requestURI.path, body))
            val response = when (exchange.requestURI.path) {
                "/api/v1/admin/users" -> """[{"id":8,"username":"alice","role":"ADMIN","enabled":true,"email":null}]"""
                "/api/v1/admin/users/8", "/api/v1/admin/users/8/password" -> "{}"
                "/api/v1/admin/libraries" -> """[{"id":4,"name":"Music","path":"/music","enabled":true}]"""
                "/api/v1/admin/libraries/4/scan" -> """{"state":"RUNNING","tracksScanned":10}"""
                "/api/v1/admin/now-playing" -> """[{"trackId":7,"username":"alice","artist":"Artist","title":"Song","minutesAgo":1}]"""
                "/api/v1/admin/health" -> """{"status":"UP","components":[{"name":"db","status":"UP"}]}"""
                else -> error("Unexpected path: ${exchange.requestURI}")
            }
            exchange.respond(response)
        }
        server.start()
        val client = KordClient()
        client.setSession("http://127.0.0.1:${server.address.port}", "admin", "token")
        try {
            assertTrue(client.getUsers().getOrThrow().single().isAdmin)
            client.createUser("bob", "long-password", "", adminRole = true).getOrThrow()
            client.changePassword("alice", "long-password").getOrThrow()
            client.deleteUser("alice").getOrThrow()
            assertEquals("Music", client.getMusicFolders().getOrThrow().single().name)
            assertTrue(client.startScan().getOrThrow().isScanning)
            assertEquals(10L, client.getScanStatus().getOrThrow().scannedCount)
            assertEquals("Song", client.getNowPlaying().getOrThrow().single().title)
            assertTrue(client.getServerHealth().getOrThrow().components.single().isUp)
            assertTrue(requests.any { it.first == "PUT" && it.second.endsWith("/8/password") })
            assertTrue(requests.any { it.first == "DELETE" && it.second.endsWith("/8") })
            assertTrue(requests.any { it.first == "POST" && it.third.contains("\"role\":\"ADMIN\"") })
        } finally {
            client.close()
            server.stop(0)
        }
    }

    @Test
    fun playerRegistrationSurvivesReloginAndAuthorizesListening() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val requests = java.util.concurrent.CopyOnWriteArrayList<String>()
        val id = "28f03165-fca3-496b-b521-797da044e6d9"
        server.createContext("/api/v1/players") { exchange ->
            requests.add(exchange.requestBody.bufferedReader().readText())
            exchange.respond("""{"id":"$id"}""")
        }
        server.createContext("/api/v1/listening/sessions") { exchange ->
            requests.add(exchange.requestHeaders.getFirst("X-Player-Id"))
            exchange.sendResponseHeaders(204, -1)
            exchange.close()
        }
        server.createContext("/api/v1/public/shares/guest/players") { exchange ->
            requests.add(exchange.requestHeaders.getFirst("Authorization") ?: "guest")
            exchange.respond("""{"id":"$id"}""")
        }
        server.start()
        val base = "http://127.0.0.1:${server.address.port}"
        val client = KordClient()
        try {
            client.setSession(base, "owner", "first")
            val config = client.getConfig()
            assertEquals(id, client.players.id(config))
            client.registerListeningSession(id, 17, config)
            client.setSession(base, "owner", "second")
            assertEquals(id, client.players.id(client.getConfig()))
            assertTrue(requests.first().contains("\"platform\""))
            assertTrue(requests.first().contains("\"device\""))
            assertEquals(id, requests[1])
            assertTrue(requests[2].contains(id))
            assertEquals("$base/api/v1/public/shares/guest/tracks/7/stream?playerId=$id",
                client.publicStreamUrl(base, "guest", 7))
            assertEquals("guest", requests.last())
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
