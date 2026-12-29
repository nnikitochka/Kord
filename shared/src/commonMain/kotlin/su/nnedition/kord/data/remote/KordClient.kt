package su.nnedition.kord.data.remote

import co.touchlab.kermit.Logger
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.request
import io.ktor.client.request.post
import io.ktor.http.encodeURLPathPart
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.contentOrNull
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.request.bearerAuth
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import su.nnedition.kord.data.remote.dto.TrackResponse
import su.nnedition.kord.data.remote.queue.QueueResponse
import su.nnedition.kord.data.remote.queue.SaveQueueRequest
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import su.nnedition.kord.data.model.Album
import su.nnedition.kord.data.model.AlbumListType
import su.nnedition.kord.data.model.Artist
import su.nnedition.kord.data.model.MusicFolder
import su.nnedition.kord.data.model.MetadataIssue
import su.nnedition.kord.data.model.MetadataIssuePage
import su.nnedition.kord.data.model.NowPlayingItem
import su.nnedition.kord.data.model.PlayQueue
import su.nnedition.kord.data.model.Playlist
import su.nnedition.kord.data.model.ScanStatus
import su.nnedition.kord.data.model.SearchResult
import su.nnedition.kord.data.model.ServerHealthInfo
import su.nnedition.kord.data.model.ServerHealthComponent
import su.nnedition.kord.data.model.StarredCollection
import su.nnedition.kord.data.model.Track
import su.nnedition.kord.data.model.EventJournalEntry
import su.nnedition.kord.data.model.EventJournalPage
import su.nnedition.kord.data.model.EventJournalSettings
import su.nnedition.kord.data.model.User
import su.nnedition.kord.data.remote.mapper.KordinatorMapper
import su.nnedition.kord.util.KermitKtorLogger
import kotlin.concurrent.Volatile

class KordClient(
    @Volatile
    private var config: ServerConfig = ServerConfig()
) {
    val logger = Logger.withTag("KordClient")

    val httpClient = HttpClient {
        install(HttpTimeout) {
            requestTimeoutMillis = 15000
            connectTimeoutMillis = 3000
            socketTimeoutMillis = 15000
        }
        install(Logging) {
            logger = KermitKtorLogger("KordHttpClient")
            level = LogLevel.NONE
            filter { request ->
                val urlStr = request.url.toString()
                !urlStr.contains("getCoverArt", ignoreCase = true) &&
                !urlStr.contains("stream", ignoreCase = true)
            }
        }
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    internal val players = PlayerConnection(httpClient) { config }

    suspend fun publicStreamUrl(baseUrl: String, token: String, trackId: Long): String {
        val player = players.guest(baseUrl, token)
        return "${baseUrl.trimEnd('/')}/api/v1/public/shares/${token.encodeURLPathPart()}/tracks/$trackId/stream?playerId=$player"
    }

    private val expiredSessionEvents = MutableSharedFlow<String>(extraBufferCapacity = 1)
    internal val expiredSessions = expiredSessionEvents.asSharedFlow()

    internal fun notifyUnauthorized(token: String) {
        expiredSessionEvents.tryEmit(token)
    }

    private val authClient = AuthClient(httpClient)

    val mapper = KordinatorMapper { config }

    fun setSession(baseUrl: String, username: String, token: String) {
        config = ServerConfig(
            baseUrl = baseUrl.trim().trimEnd('/'),
            username = username,
            token = token
        )
    }

    fun clearSession() {
        players.stop()
        config = ServerConfig()
    }

    fun updateConfig(newConfig: ServerConfig) {
        config = newConfig
    }

    fun getConfig(): ServerConfig = config

    fun getStreamUrl(trackId: String): String = mapper.getStreamUrl(trackId)

    fun getCoverArtUrl(coverArtId: String, size: Int? = null): String = mapper.getCoverArtUrl(coverArtId, size)

    suspend fun ping(baseUrl: String? = null): Boolean {
        val targetBase = (baseUrl ?: config.baseUrl).trim().trimEnd('/')
        if (targetBase.isEmpty()) return false

        val pingUrl = "$targetBase/api/v1/health"
        return try {
            val resp = httpClient.get(pingUrl) {
                timeout {
                    connectTimeoutMillis = 1500
                    requestTimeoutMillis = 2000
                    socketTimeoutMillis = 2000
                }
            }
            val body = resp.bodyAsText()
            resp.status.value in 200..299 &&
                json.parseToJsonElement(body).jsonObject["status"]?.jsonPrimitive?.content == "UP"
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            false
        }
    }

    suspend fun requiresInitialAdmin(baseUrl: String): Result<Boolean> = runCatching {
        authClient.requiresInitialAdmin(baseUrl)
    }

    suspend fun createInitialAdmin(
        baseUrl: String,
        username: String,
        password: String,
    ): Result<Unit> = runCatching {
        authClient.createInitialAdmin(baseUrl, username, password)
    }

    suspend fun login(
        baseUrl: String,
        username: String,
        password: String,
    ): Result<String> = runCatching {
        authClient.login(baseUrl, username, password).accessToken
    }

    suspend fun logout(): Result<Unit> = runCatching {
        val token = requireNotNull(config.token)
        authClient.logout(config.baseUrl, token)
    }

    private suspend fun apiGet(
        path: String,
        parameters: Map<String, String> = emptyMap(),
        allowNotFound: Boolean = false,
    ): JsonElement {
        val token = requireNotNull(config.token) { "Нет активной сессии" }
        val response = httpClient.get("${config.baseUrl}/api/v1/$path") {
            bearerAuth(token)
            parameters.forEach { (key, value) -> url.parameters.append(key, value) }
        }
        if (response.status.value == 401) {
            expiredSessionEvents.tryEmit(token)
            throw AuthenticationException("Сессия истекла или была отозвана")
        }
        if (response.status.value == 404 && allowNotFound) return JsonNull
        check(response.status.value in 200..299) { "Ошибка сервера: HTTP ${response.status.value}" }
        return json.parseToJsonElement(response.bodyAsText())
    }

    private fun JsonObject.string(key: String): String? =
        this[key]?.let { if (it is JsonNull) null else it.jsonPrimitive.content }

    private fun JsonObject.array(key: String): JsonArray =
        this[key]?.let { it as? JsonArray } ?: JsonArray(emptyList())

    private fun mapTrack(data: JsonObject): Track =
        mapTrack(json.decodeFromJsonElement<TrackResponse>(data))

    private fun mapTrack(data: TrackResponse): Track {
        val id = data.id.toString()
        // Сопоставляем до очистки имён, чтобы пустой тег не сдвинул ID следующего участника.
        val performers = data.artists.mapIndexedNotNull { index, name ->
            name?.trim()?.takeIf(String::isNotEmpty)?.let { it to data.artistIds.getOrNull(index) }
        }.distinctBy { it.first }
        return Track(
            id = id,
            title = data.title ?: "Без названия",
            artist = data.artist ?: "Неизвестный исполнитель",
            artists = performers.map { it.first },
            artistIds = performers.map { it.second },
            albumArtistId = data.albumArtistId,
            album = data.album.orEmpty(),
            albumId = data.albumId,
            durationSeconds = data.durationSeconds,
            trackNumber = data.trackNumber,
            discNumber = data.discNumber,
            year = data.year,
            genre = data.genre,
            accentColor = data.accentColor,
            coverArtUrl = getCoverArtUrl(id),
            streamUrl = getStreamUrl(id),
        )
    }

    private fun mapAlbum(data: JsonObject): Album {
        val id = requireNotNull(data.string("id"))
        return Album(
            id = id,
            title = data.string("name") ?: "Без названия",
            artist = data.string("artist") ?: "Неизвестный исполнитель",
            artistId = data.string("artistId"),
            coverArtUrl = "${config.baseUrl}/api/v1/albums/${id.encodeURLPathPart()}/artwork",
            songCount = data.string("trackCount")?.toIntOrNull() ?: 0,
            durationSeconds = data.string("durationSeconds")?.toLongOrNull() ?: 0,
            year = data.string("year")?.toIntOrNull(),
            genre = data.string("genre"),
            tracks = data.array("tracks").map { mapTrack(it.jsonObject) },
            releaseDate = data.string("releaseDate"),
        )
    }

    private fun mapArtist(data: JsonObject): Artist {
        val id = requireNotNull(data.string("id"))
        return Artist(
            id = id,
            name = data.string("name") ?: "Неизвестный исполнитель",
            albumCount = data.string("albumCount")?.toIntOrNull() ?: 0,
            coverArtUrl = "${config.baseUrl}/api/v1/artists/${id.encodeURLPathPart()}/artwork",
            albums = data.array("albums").map { mapAlbum(it.jsonObject) },
        )
    }

    private fun mapPlaylist(data: JsonObject): Playlist {
        val id = requireNotNull(data.string("id"))
        val tracks = data.array("tracks").map { mapTrack(it.jsonObject) }
        return Playlist(
            id = id,
            name = data.string("name") ?: "Без названия",
            comment = data.string("description"),
            isPublic = data.string("visibility") == "PUBLIC",
            songCount = data.string("trackCount")?.toIntOrNull() ?: tracks.size,
            durationSeconds = tracks.sumOf { it.durationSeconds },
            created = data.string("createdAt"),
            changed = data.string("updatedAt"),
            coverArtUrl = "${config.baseUrl}/api/v1/playlists/${id.encodeURLPathPart()}/artwork",
            tracks = tracks,
        )
    }

    suspend fun getArtists(): Result<List<Artist>> = runCatching {
        val artists = mutableListOf<Artist>()
        var offset = 0
        do {
            val page = apiGet("artists", mapOf("limit" to "100", "offset" to offset.toString())).jsonObject
            val items = page.array("items")
            artists.addAll(items.map { mapArtist(it.jsonObject) })
            offset += items.size
            val total = page.string("total")?.toLongOrNull() ?: offset.toLong()
        } while (items.isNotEmpty() && offset < total)
        val favorites = favoriteIds("favorites/artists")
        artists.map { it.copy(isStarred = it.id in favorites) }
    }

    suspend fun getArtist(id: String): Result<Artist> = runCatching {
        val artist = mapArtist(apiGet("artists/${id.encodeURLPathPart()}").jsonObject)
        val artists = favoriteIds("favorites/artists")
        val albums = favoriteIds("favorites/albums")
        artist.copy(isStarred = id in artists, albums = artist.albums.map { it.copy(isStarred = it.id in albums) })
    }

    suspend fun getAlbumList(
        type: AlbumListType = AlbumListType.RECENT,
        size: Int = 20,
        offset: Int = 0,
    ): Result<List<Album>> = runCatching {
        if (type == AlbumListType.STARRED) {
            apiGet("favorites/albums", mapOf("limit" to size.coerceIn(1, 100).toString(), "offset" to offset.toString()))
                .jsonObject.array("items").map { mapAlbum(it.jsonObject).copy(isStarred = true) }
        } else {
            val sort = when (type) {
                AlbumListType.RECENT -> "recently-played"
                AlbumListType.FREQUENT -> "most-played"
                AlbumListType.RANDOM -> "random"
                AlbumListType.NEWEST -> "newest"
                AlbumListType.HIGHEST -> "highest-rated"
                AlbumListType.ALPHABETICAL_BY_ARTIST -> "artist"
                else -> "name"
            }
            val favorites = favoriteIds("favorites/albums")
            apiGet("albums", mapOf("sort" to sort, "limit" to size.coerceIn(1, 100).toString(), "offset" to offset.toString()))
                .jsonObject.array("items").map { mapAlbum(it.jsonObject).let { album -> album.copy(isStarred = album.id in favorites) } }
        }
    }

    suspend fun getRecentReleases(
        days: Int = 90,
        size: Int = 20,
        offset: Int = 0,
    ): Result<List<Album>> = runCatching {
        require(days > 0) { "Количество дней должно быть положительным" }
        require(offset >= 0) { "Смещение не может быть отрицательным" }
        apiGet(
            "albums",
            mapOf(
                "releasedWithinDays" to days.toString(),
                "limit" to size.coerceIn(1, 100).toString(),
                "offset" to offset.toString(),
            ),
        ).jsonObject.array("items").map { mapAlbum(it.jsonObject) }
    }

    suspend fun getAlbum(id: String): Result<Album> = runCatching {
        val album = mapAlbum(apiGet("albums/${id.encodeURLPathPart()}").jsonObject)
        val albums = favoriteIds("favorites/albums")
        val tracks = favoriteIds("favorites/tracks")
        album.copy(isStarred = id in albums, tracks = album.tracks.map { it.copy(isStarred = it.id in tracks) })
    }

    suspend fun getTrack(id: String): Result<Track> = runCatching {
        val track = mapTrack(apiGet("tracks/${id.encodeURLPathPart()}").jsonObject)
        track.copy(isStarred = id in favoriteIds("favorites/tracks"))
    }

    suspend fun getArtistPopularTracks(artistId: String): Result<List<Track>> = runCatching {
        val trackIds = apiGet("artists/${artistId.encodeURLPathPart()}/popular-tracks")
            .jsonObject.array("tracks")
            .map { it.jsonObject.string("trackId") ?: error("У популярного трека отсутствует trackId") }
        if (trackIds.isEmpty()) return@runCatching emptyList()
        val favorites = favoriteIds("favorites/tracks")
        trackIds.map { trackId ->
            mapTrack(apiGet("tracks/${trackId.encodeURLPathPart()}").jsonObject)
                .copy(isStarred = trackId in favorites)
        }
    }

    suspend fun search(
        query: String,
        artistCount: Int = 20,
        albumCount: Int = 20,
        songCount: Int = 20,
    ): Result<SearchResult> = runCatching {
        val response = apiGet("search", mapOf("query" to query, "limit" to "100")).jsonObject
        val matches = response.array("tracks").map { it.jsonObject }
        val artists = if (artistCount > 0) {
            apiGet("artists", mapOf("prefix" to query, "limit" to artistCount.coerceAtMost(100).toString()))
                .jsonObject.array("items").map { mapArtist(it.jsonObject) }
        } else {
            emptyList()
        }
        val albumIds = matches.mapNotNull { track ->
            val name = track.string("album")
            if (name?.contains(query, ignoreCase = true) != true) null
            else track.string("albumId")
        }.distinct().take(albumCount.coerceAtLeast(0))
        val albums = albumIds.map { id -> mapAlbum(apiGet("albums/${id.encodeURLPathPart()}").jsonObject) }
        val favoriteArtists = favoriteIds("favorites/artists")
        val favoriteAlbums = favoriteIds("favorites/albums")
        val favoriteTracks = favoriteIds("favorites/tracks")
        SearchResult(
            artists = artists.map { it.copy(isStarred = it.id in favoriteArtists) },
            albums = albums.map { it.copy(isStarred = it.id in favoriteAlbums) },
            tracks = matches.take(songCount.coerceAtLeast(0)).map { mapTrack(it).let { track -> track.copy(isStarred = track.id in favoriteTracks) } },
        )
    }

    suspend fun getPlaylists(): Result<List<Playlist>> = runCatching {
        apiGet("playlists").jsonArray.map { mapPlaylist(it.jsonObject) }
    }

    suspend fun getPlaylist(id: String): Result<Playlist> = runCatching {
        val playlist = mapPlaylist(apiGet("playlists/${id.encodeURLPathPart()}").jsonObject)
        val favorites = favoriteIds("favorites/tracks")
        playlist.copy(tracks = playlist.tracks.map { it.copy(isStarred = it.id in favorites) })
    }

    suspend fun createPlaylist(name: String): Result<Unit> = runCatching {
        val token = requireNotNull(config.token) { "Нет активной сессии" }
        val response = httpClient.post("${config.baseUrl}/api/v1/playlists") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("name", JsonPrimitive(name)) }.toString())
        }
        if (response.status.value == 401) {
            expiredSessionEvents.tryEmit(token)
            throw AuthenticationException("Сессия истекла или была отозвана")
        }
        check(response.status.value in 200..299) { "Ошибка создания плейлиста: HTTP ${response.status.value}" }
        response.bodyAsText()
    }

    suspend fun getPlayQueue(): Result<PlayQueue> = runCatching {
        val token = requireNotNull(config.token) { "Нет активной сессии" }
        val response = httpClient.get("${config.baseUrl}/api/v1/me/play-queue") {
            bearerAuth(token)
        }
        if (response.status.value == 401) {
            expiredSessionEvents.tryEmit(token)
            throw AuthenticationException("Сессия истекла или была отозвана")
        }
        check(response.status.value in 200..299) { "Ошибка получения очереди: HTTP ${response.status.value}" }
        val queue = json.decodeFromString<QueueResponse>(response.bodyAsText())
        val favoriteTracks = favoriteIds("favorites/tracks")
        PlayQueue(
            currentTrackId = queue.currentTrackId?.toString(),
            positionMs = queue.positionMillis,
            changed = queue.updatedAt,
            tracks = queue.tracks.map { track ->
                mapTrack(track).copy(isStarred = track.id.toString() in favoriteTracks)
            },
        )
    }

    suspend fun savePlayQueue(
        trackIds: List<String>,
        currentTrackId: String,
        positionMs: Long,
    ): Result<Unit> = runCatching {
        val token = requireNotNull(config.token) { "Нет активной сессии" }
        val request = SaveQueueRequest(
            trackIds = trackIds.map { it.toLong() },
            currentTrackId = currentTrackId.toLong(),
            positionMillis = positionMs,
        )
        val response = httpClient.put("${config.baseUrl}/api/v1/me/play-queue") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(request))
        }
        if (response.status.value == 401) {
            expiredSessionEvents.tryEmit(token)
            throw AuthenticationException("Сессия истекла или была отозвана")
        }
        check(response.status.value in 200..299) { "Ошибка сохранения очереди: HTTP ${response.status.value}" }
        response.bodyAsText()
    }

    suspend fun registerListeningSession(
        sessionId: String,
        trackId: Long,
        configSnapshot: ServerConfig,
    ) {
        val baseUrl = configSnapshot.baseUrl
        val token = requireNotNull(configSnapshot.token) { "Нет активной сессии" }
        val body = buildJsonObject {
            put("sessionId", JsonPrimitive(sessionId))
            put("trackId", JsonPrimitive(trackId))
        }
        val playerId = players.id(configSnapshot)
        val response = httpClient.post("$baseUrl/api/v1/listening/sessions") {
            headers.append("X-Player-Id", playerId)
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(body.toString())
        }
        if (response.status.value == 401) {
            expiredSessionEvents.tryEmit(token)
            throw AuthenticationException("Сессия истекла или была отозвана")
        }
        if (response.status.value !in 200..299) {
            throw ListeningApiException(
                statusCode = response.status.value,
                message = "Ошибка сервера: HTTP ${response.status.value}",
            )
        }
    }

    suspend fun sendListeningSegments(
        events: List<ListeningSegmentEvent>,
        configSnapshot: ServerConfig,
    ): Set<String> {
        require(events.isNotEmpty())
        val baseUrl = configSnapshot.baseUrl
        val token = requireNotNull(configSnapshot.token) { "Нет активной сессии" }
        val body = buildJsonObject {
            put("events", JsonArray(events.map { event ->
                buildJsonObject {
                    put("eventId", JsonPrimitive(event.eventId))
                    put("sessionId", JsonPrimitive(event.sessionId))
                    put("trackId", JsonPrimitive(event.trackId))
                    put("startMs", JsonPrimitive(event.startMs))
                    put("endMs", JsonPrimitive(event.endMs))
                }
            }))
        }
        val playerId = players.id(configSnapshot)
        val response = httpClient.post("$baseUrl/api/v1/listening/segments") {
            headers.append("X-Player-Id", playerId)
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(body.toString())
        }
        if (response.status.value == 401) {
            expiredSessionEvents.tryEmit(token)
            throw AuthenticationException("Сессия истекла или была отозвана")
        }
        if (response.status.value !in 200..299) {
            throw ListeningApiException(
                statusCode = response.status.value,
                message = "Ошибка сервера: HTTP ${response.status.value}",
            )
        }
        return json.parseToJsonElement(response.bodyAsText()).jsonObject["acceptedEventIds"]
            ?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }?.toSet().orEmpty()
    }

    suspend fun getUser(username: String): Result<User> = runCatching {
        val token = requireNotNull(config.token) { "Нет активной сессии" }
        val user = authClient.currentUser(config.baseUrl, token)
        check(user.username == username) { "Сессия принадлежит другому пользователю" }
        User(username = user.username, isAdmin = user.role == "ADMIN")
    }

    suspend fun getUsers(): Result<List<User>> = runCatching {
        apiGet("admin/users").jsonArray.map { entry ->
            val user = entry.jsonObject
            User(
                username = requireNotNull(user.string("username")),
                email = user.string("email"),
                isAdmin = user.string("role") == "ADMIN",
            )
        }
    }

    private suspend fun userId(username: String): String = apiGet("admin/users").jsonArray
        .map { it.jsonObject }
        .firstOrNull { it.string("username") == username }
        ?.string("id") ?: error("Пользователь не найден")

    suspend fun createUser(
        username: String,
        password: String,
        email: String,
        adminRole: Boolean = false,
    ): Result<Unit> = runCatching {
        val body = buildJsonObject {
            put("username", JsonPrimitive(username))
            put("password", JsonPrimitive(password))
            put("email", JsonPrimitive(email))
            put("role", JsonPrimitive(if (adminRole) "ADMIN" else "USER"))
        }
        apiMutate("admin/users", HttpMethod.Post, body)
    }

    suspend fun changePassword(username: String, newPassword: String): Result<Unit> = runCatching {
        val id = userId(username)
        val body = buildJsonObject {
            put("password", JsonPrimitive(newPassword))
        }
        apiMutate("admin/users/${id.encodeURLPathPart()}/password", HttpMethod.Put, body)
    }

    suspend fun deleteUser(username: String): Result<Unit> = runCatching {
        apiMutate("admin/users/${userId(username).encodeURLPathPart()}", HttpMethod.Delete)
    }

    suspend fun createMusicFolder(name: String, path: String): Result<Unit> = runCatching {
        require(name.isNotBlank()) { "Укажите название библиотеки" }
        require(path.isNotBlank()) { "Укажите путь к папке на сервере" }
        val body = buildJsonObject {
            put("name", JsonPrimitive(name.trim()))
            put("path", JsonPrimitive(path.trim()))
        }
        apiMutate("admin/libraries", HttpMethod.Post, body)
    }

    suspend fun deleteMusicFolder(id: Int): Result<Unit> = runCatching {
        apiMutate("admin/libraries/${id.toString().encodeURLPathPart()}", HttpMethod.Delete)
    }

    suspend fun getMusicFolders(): Result<List<MusicFolder>> = runCatching {
        apiGet("admin/libraries").jsonArray.map { entry ->
            val folder = entry.jsonObject
            MusicFolder(
                id = requireNotNull(folder.string("id")).toInt(),
                name = requireNotNull(folder.string("name")),
                path = folder.string("path"),
                trackCount = folder.string("trackCount")?.toIntOrNull(),
            )
        }.sortedBy { it.id }
    }

    suspend fun getMetadataIssues(libraryId: String?, type: String?, offset: Int): Result<MetadataIssuePage> = runCatching {
        val params = buildMap {
            if (!libraryId.isNullOrBlank()) put("libraryId", libraryId)
            if (!type.isNullOrBlank()) put("type", type)
            put("limit", "50")
            put("offset", offset.toString())
        }
        val page = apiGet("admin/metadata-issues", params).jsonObject
        MetadataIssuePage(
            items = page.array("items").map { entry ->
                val item = entry.jsonObject
                MetadataIssue(
                    trackId = requireNotNull(item.string("trackId")),
                    directoryId = requireNotNull(item.string("directoryId")),
                    libraryId = requireNotNull(item.string("libraryId")),
                    relativePath = item.string("relativePath") ?: "",
                    title = item.string("title") ?: "Без названия",
                    artist = item.string("artist") ?: "Неизвестный исполнитель",
                    album = item.string("album") ?: "Без альбома",
                    albumArtist = item.string("albumArtist"),
                    releaseDate = item.string("releaseDate"),
                    issueTypes = item.array("issueTypes").map { it.jsonPrimitive.content },
                    coverArtUrl = "${config.baseUrl}/api/v1/tracks/${requireNotNull(item.string("trackId")).encodeURLPathPart()}/artwork",
                )
            },
            hasMore = page["hasMore"]?.jsonPrimitive?.content == "true",
        )
    }

    suspend fun getEventJournal(
        cursor: String? = null, limit: Int = 50, from: String? = null, to: String? = null,
        category: String? = null, initiator: String? = null, initiatorType: String? = null,
        target: String? = null, result: String? = null,
    ): Result<EventJournalPage> = runCatching {
        val params = buildMap {
            put("limit", limit.coerceIn(1, 100).toString())
            listOf("cursor" to cursor, "from" to from, "to" to to, "category" to category,
                "initiator" to initiator, "initiatorType" to initiatorType, "target" to target,
                "result" to result).forEach { (key, value) -> if (!value.isNullOrBlank()) put(key, value) }
        }
        val page = apiGet("admin/event-journal", params).jsonObject
        EventJournalPage(
            events = page.array("events").map { raw ->
                val e = raw.jsonObject
                EventJournalEntry(
                    id = e.string("id").orEmpty(), occurredAt = e.string("occurredAt").orEmpty(),
                    category = e.string("category").orEmpty(), action = e.string("action").orEmpty(),
                    initiatorType = e.string("initiatorType").orEmpty(), initiatorId = e.string("initiatorId"),
                    initiatorName = e.string("initiatorName"), targetType = e.string("targetType"),
                    targetId = e.string("targetId"), targetName = e.string("targetName"),
                    result = e.string("result").orEmpty(), summary = e.string("summary"),
                    details = e["details"]?.let { obj -> if (obj is JsonObject) obj.mapValues { it.value.jsonPrimitive.content } else emptyMap() } ?: emptyMap(),
                    operationId = e.string("operationId"),
                )
            },
            nextCursor = page.string("nextCursor"),
            unavailableArchives = page.array("unavailableArchives").map { it.jsonObject.let { a -> "${a.string("from").orEmpty()} — ${a.string("to").orEmpty()}" } },
        )
    }

    suspend fun getEventJournalSettings(): Result<EventJournalSettings> = runCatching {
        mapEventJournalSettings(apiGet("admin/event-journal/settings").jsonObject)
    }

    suspend fun updateEventJournalSettings(archivePath: String, hotDays: Int): Result<EventJournalSettings> = runCatching {
        val body = buildJsonObject {
            put("archivePath", JsonPrimitive(archivePath))
            put("hotDays", JsonPrimitive(hotDays))
        }
        mapEventJournalSettings(apiMutateForJson("admin/event-journal/settings", HttpMethod.Put, body).jsonObject)
    }

    suspend fun archiveEventJournal(): Result<Unit> = runCatching {
        apiMutate("admin/event-journal/archive", HttpMethod.Post)
    }

    private fun mapEventJournalSettings(value: JsonObject) = EventJournalSettings(
        archivePath = value.string("archivePath").orEmpty(), defaultArchivePath = value.string("defaultArchivePath").orEmpty(),
        hotDays = value.string("hotDays")?.toIntOrNull() ?: 30, lastRunAt = value.string("lastRunAt"),
        lastRunResult = value.string("lastRunResult"), lastRunMessage = value.string("lastRunMessage"),
        running = value.string("running") == "true",
    )

    suspend fun updateTrackTags(trackId: String, releaseDate: String?, albumArtist: String?): Result<Boolean> = runCatching {
        val body = buildJsonObject {
            if (releaseDate != null) put("releaseDate", JsonPrimitive(releaseDate))
            if (albumArtist != null) put("albumArtist", JsonPrimitive(albumArtist))
        }
        val result = apiMutateForJson("tracks/${trackId.encodeURLPathPart()}/tags", HttpMethod.Put, body).jsonObject
        result.string("result") == "UPDATED"
    }

    suspend fun embedTrackArtwork(trackId: String, bytes: ByteArray, contentType: String): Result<Unit> = runCatching {
        require(contentType in setOf("image/jpeg", "image/png", "image/gif")) { "Поддерживаются JPEG, PNG и GIF" }
        apiPutBytes(
            "tracks/${trackId.encodeURLPathPart()}/artwork/embed",
            bytes,
            contentType,
        )
    }

    suspend fun startScan(): Result<ScanStatus> = runCatching {
        val folders = apiGet("admin/libraries").jsonArray.map { it.jsonObject }
        folders.filter { it.string("enabled") == "true" }.forEach { folder ->
            apiMutate("admin/libraries/${requireNotNull(folder.string("id")).encodeURLPathPart()}/scan", HttpMethod.Post)
        }
        getScanStatus().getOrThrow()
    }

    suspend fun getScanStatus(): Result<ScanStatus> = runCatching {
        val folders = apiGet("admin/libraries").jsonArray.map { it.jsonObject }
        val scans = folders.mapNotNull { folder ->
            val id = requireNotNull(folder.string("id"))
            val scan = apiGet("admin/libraries/${id.encodeURLPathPart()}/scan", allowNotFound = true)
            if (scan is JsonNull) null else scan.jsonObject
        }
        ScanStatus(
            isScanning = scans.any { it.string("state") in setOf("QUEUED", "RUNNING") },
            scannedCount = scans.sumOf { it.string("tracksScanned")?.toLongOrNull() ?: 0 },
        )
    }

    suspend fun getPlayers(): Result<List<PlayerDevice>> = runCatching {
        json.decodeFromJsonElement<List<PlayerDevice>>(apiGet("me/players"))
    }

    suspend fun getNowPlaying(): Result<List<NowPlayingItem>> = runCatching {
        apiGet("admin/now-playing").jsonArray.map { entry ->
            val item = entry.jsonObject
            NowPlayingItem(
                username = item.string("username") ?: "Неизвестный",
                title = item.string("title") ?: "Без названия",
                artist = item.string("artist") ?: "Неизвестный исполнитель",
                album = "",
                playerName = listOfNotNull(item.string("device"), item.string("client"), item.string("platform"))
                    .joinToString(" · ").ifBlank { "Клиент" },
                minutesAgo = item.string("minutesAgo")?.toIntOrNull() ?: 0,
                coverArtUrl = item.string("trackId")?.let { "${config.baseUrl}/api/v1/tracks/${it.encodeURLPathPart()}/artwork" },
            )
        }
    }

    suspend fun getServerHealth(): Result<ServerHealthInfo> = runCatching {
        val health = apiGet("admin/health").jsonObject
        val status = health.string("status") ?: "UNKNOWN"
        ServerHealthInfo(
            status = status,
            isUp = status == "UP",
            components = health.array("components").map { entry ->
                val component = entry.jsonObject
                val state = component.string("status") ?: "UNKNOWN"
                ServerHealthComponent(
                    name = component.string("name").orEmpty(),
                    status = state,
                    isUp = state == "UP",
                )
            },
        )
    }

    private suspend fun apiMutate(
        path: String,
        method: HttpMethod,
        body: JsonObject? = null,
    ) {
        apiMutateForJson(path, method, body)
    }

    private suspend fun apiMutateForJson(
        path: String,
        method: HttpMethod,
        body: JsonObject? = null,
    ): JsonElement {
        val token = requireNotNull(config.token) { "Нет активной сессии" }
        val response = httpClient.request("${config.baseUrl}/api/v1/$path") {
            this.method = method
            bearerAuth(token)
            if (body != null) {
                contentType(ContentType.Application.Json)
                setBody(body.toString())
            }
        }
        if (response.status.value == 401) {
            expiredSessionEvents.tryEmit(token)
            throw AuthenticationException("Сессия истекла или была отозвана")
        }
        val responseBody = response.bodyAsText()
        if (response.status.value !in 200..299) {
            val serverMessage = runCatching {
                json.parseToJsonElement(responseBody).jsonObject.string("message")
            }.getOrNull()
            throw IllegalStateException(
                serverMessage?.let { "Ошибка сервера: HTTP ${response.status.value}: $it" }
                    ?: "Ошибка сервера: HTTP ${response.status.value}"
            )
        }
        return if (responseBody.isBlank()) JsonNull else json.parseToJsonElement(responseBody)
    }

    private suspend fun apiPutBytes(path: String, bytes: ByteArray, contentType: String) {
        val token = requireNotNull(config.token) { "Нет активной сессии" }
        val response = httpClient.request("${config.baseUrl}/api/v1/$path") {
            method = HttpMethod.Put
            bearerAuth(token)
            contentType(ContentType.parse(contentType))
            setBody(bytes)
        }
        if (response.status.value == 401) {
            expiredSessionEvents.tryEmit(token)
            throw AuthenticationException("Сессия истекла или была отозвана")
        }
        val body = response.bodyAsText()
        if (response.status.value !in 200..299) {
            val serverMessage = runCatching { json.parseToJsonElement(body).jsonObject.string("message") }.getOrNull()
            throw IllegalStateException(serverMessage ?: "Ошибка сервера: HTTP ${response.status.value}")
        }
    }

    private suspend fun favoriteItems(path: String): List<JsonElement> {
        val result = mutableListOf<JsonElement>()
        var offset = 0
        do {
            val page = apiGet(path, mapOf("limit" to "100", "offset" to offset.toString())).jsonObject
            val items = page.array("items")
            result.addAll(items)
            offset += items.size
            val total = page.string("total")?.toLongOrNull() ?: offset.toLong()
        } while (items.isNotEmpty() && offset < total)
        return result
    }

    private suspend fun favoriteIds(path: String): Set<String> = try {
        favoriteItems(path).mapNotNull { it.jsonObject.string("id") }.toSet()
    } catch (error: CancellationException) {
        throw error
    } catch (error: AuthenticationException) {
        throw error
    } catch (_: Exception) {
        emptySet()
    }

    suspend fun getStarred(): Result<StarredCollection> = runCatching {
        StarredCollection(
            tracks = favoriteItems("favorites/tracks").map { mapTrack(it.jsonObject).copy(isStarred = true) },
            albums = favoriteItems("favorites/albums").map { mapAlbum(it.jsonObject).copy(isStarred = true) },
            artists = favoriteItems("favorites/artists").map { mapArtist(it.jsonObject).copy(isStarred = true) },
        )
    }

    suspend fun star(
        trackIds: List<String> = emptyList(),
        albumIds: List<String> = emptyList(),
        artistIds: List<String> = emptyList(),
    ): Result<Unit> = runCatching {
        trackIds.forEach { apiMutate("tracks/${it.encodeURLPathPart()}/favorite", HttpMethod.Put) }
        albumIds.forEach { apiMutate("albums/${it.encodeURLPathPart()}/favorite", HttpMethod.Put) }
        artistIds.forEach { apiMutate("artists/${it.encodeURLPathPart()}/favorite", HttpMethod.Put) }
    }

    suspend fun unstar(
        trackIds: List<String> = emptyList(),
        albumIds: List<String> = emptyList(),
        artistIds: List<String> = emptyList(),
    ): Result<Unit> = runCatching {
        trackIds.forEach { apiMutate("tracks/${it.encodeURLPathPart()}/favorite", HttpMethod.Delete) }
        albumIds.forEach { apiMutate("albums/${it.encodeURLPathPart()}/favorite", HttpMethod.Delete) }
        artistIds.forEach { apiMutate("artists/${it.encodeURLPathPart()}/favorite", HttpMethod.Delete) }
    }

    suspend fun getLyrics(trackId: String): Result<String?> = try {
        val response = apiGet("tracks/${trackId.encodeURLPathPart()}/lyrics", allowNotFound = true)
        val text = if (response is JsonNull) null else response.jsonObject
            .getValue("lines").jsonArray
            .joinToString("\n") { it.jsonObject.getValue("text").jsonPrimitive.content }
            .takeIf { it.isNotBlank() }
        Result.success(text)
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Result.failure(error)
    }

    fun close() {
        players.stop()
        httpClient.close()
    }

    companion object {
        val default: KordClient by lazy { KordClient() }
    }
}
