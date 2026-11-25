package su.nnedition.kord.data.remote

import co.touchlab.kermit.Logger
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.request.bearerAuth
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.encodeToString
import su.nnedition.kord.data.remote.queue.QueueResponse
import su.nnedition.kord.data.remote.queue.SaveQueueRequest
import io.ktor.client.statement.bodyAsText
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import su.nnedition.kord.data.model.Album
import su.nnedition.kord.data.model.AlbumListType
import su.nnedition.kord.data.model.Artist
import su.nnedition.kord.data.model.MusicFolder
import su.nnedition.kord.data.model.NowPlayingItem
import su.nnedition.kord.data.model.PlayQueue
import su.nnedition.kord.data.model.Playlist
import su.nnedition.kord.data.model.ScanStatus
import su.nnedition.kord.data.model.SearchResult
import su.nnedition.kord.data.model.ServerHealthInfo
import su.nnedition.kord.data.model.StarredCollection
import su.nnedition.kord.data.model.Track
import su.nnedition.kord.data.model.User
import su.nnedition.kord.data.remote.dto.KordinatorResponseDto
import su.nnedition.kord.data.remote.dto.KordinatorRootResponseDto
import su.nnedition.kord.data.remote.dto.Starred2Dto
import su.nnedition.kord.data.remote.mapper.KordinatorMapper
import su.nnedition.kord.util.KermitKtorLogger
import kotlin.time.Duration.Companion.milliseconds

class KordClient(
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

    private val expiredSessionEvents = MutableSharedFlow<String>(extraBufferCapacity = 1)
    internal val expiredSessions = expiredSessionEvents.asSharedFlow()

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
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (t: Throwable) {
            false
        }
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

    private suspend fun executeKordinatorRequest(
        endpoint: String,
        queryParams: List<Pair<String, String>>
    ): Result<KordinatorResponseDto> = runCatching {
        error("Этот раздел ещё не перенесён на новое API")
    }

    private suspend fun executeKordinatorRequest(
        endpoint: String,
        queryParams: Map<String, String> = emptyMap()
    ): Result<KordinatorResponseDto> = executeKordinatorRequest(endpoint, queryParams.toList())

    suspend fun getArtists(): Result<List<Artist>> = runCatching {
        val response = executeKordinatorRequest("getArtists").getOrThrow()
        response.artists?.index?.flatMap { it.artist }?.map { mapper.toArtist(it) } ?: emptyList()
    }.onFailure { error ->
        logger.e(error) { "Ошибка при получении артистов: ${error.message}" }
    }

    suspend fun getArtist(id: String): Result<Artist> = runCatching {
        val response = executeKordinatorRequest("getArtist", mapOf("id" to id)).getOrThrow()
        response.artist?.let { mapper.toArtist(it) } ?: error("Артист с id=$id не найден")
    }.onFailure { error ->
        logger.e(error) { "Ошибка при получении артиста id=$id: ${error.message}" }
    }

    suspend fun getAlbumList(
        type: AlbumListType = AlbumListType.RECENT,
        size: Int = 20,
        offset: Int = 0
    ): Result<List<Album>> = runCatching {
        val params = mapOf(
            "type" to type.value,
            "size" to size.toString(),
            "offset" to offset.toString()
        )
        val response = executeKordinatorRequest("getAlbumList2", params).getOrThrow()
        response.albumList2?.album?.map { mapper.toAlbum(it) } ?: emptyList()
    }.onFailure { error ->
        logger.e(error) { "Ошибка при получении списка альбомов (тип ${type.value}): ${error.message}" }
    }

    suspend fun getAlbum(id: String): Result<Album> = runCatching {
        val response = executeKordinatorRequest("getAlbum", mapOf("id" to id)).getOrThrow()
        response.album?.let { mapper.toAlbum(it) } ?: error("Альбом с id=$id не найден")
    }.onFailure { error ->
        logger.e(error) { "Ошибка при получении альбома id=$id: ${error.message}" }
    }

    suspend fun getTrack(id: String): Result<Track> = runCatching {
        val response = executeKordinatorRequest("getSong", mapOf("id" to id)).getOrThrow()
        response.song?.let { mapper.toTrack(it) } ?: error("Трек с id=$id не найден")
    }.onFailure { error ->
        logger.e(error) { "Ошибка при получении трека id=$id: ${error.message}" }
    }

    suspend fun search(
        query: String,
        artistCount: Int = 20,
        albumCount: Int = 20,
        songCount: Int = 20
    ): Result<SearchResult> = runCatching {
        val params = mapOf(
            "query" to query,
            "artistCount" to artistCount.toString(),
            "albumCount" to albumCount.toString(),
            "songCount" to songCount.toString()
        )
        val response = executeKordinatorRequest("search3", params).getOrThrow()
        response.searchResult3?.let { mapper.toSearchResult(it) } ?: SearchResult()
    }.onFailure { error ->
        logger.e(error) { "Ошибка при поиске '$query': ${error.message}" }
    }

    suspend fun getPlaylists(): Result<List<Playlist>> = runCatching {
        val response = executeKordinatorRequest("getPlaylists").getOrThrow()
        response.playlists?.playlist?.map { mapper.toPlaylist(it) } ?: emptyList()
    }.onFailure { error ->
        logger.e(error) { "Ошибка при получении плейлистов: ${error.message}" }
    }

    suspend fun getPlaylist(id: String): Result<Playlist> = runCatching {
        val response = executeKordinatorRequest("getPlaylist", mapOf("id" to id)).getOrThrow()
        response.playlist?.let { mapper.toPlaylist(it) } ?: error("Плейлист с id=$id не найден")
    }.onFailure { error ->
        logger.e(error) { "Ошибка при получении плейлиста id=$id: ${error.message}" }
    }

    suspend fun createPlaylist(name: String): Result<Unit> = runCatching {
        executeKordinatorRequest("createPlaylist", mapOf("name" to name)).getOrThrow()
        Unit
    }.onFailure { error ->
        logger.e(error) { "Ошибка при создании плейлиста '$name': ${error.message}" }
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
        PlayQueue(
            currentTrackId = queue.currentTrackId?.toString(),
            positionMs = queue.positionMillis,
            changed = queue.updatedAt,
            tracks = queue.tracks.map { track ->
                Track(
                    id = track.id.toString(),
                    title = track.title,
                    artist = track.artist ?: "Неизвестный исполнитель",
                    album = track.album.orEmpty(),
                    durationSeconds = track.durationSeconds,
                    streamUrl = "${config.baseUrl}/api/v1/tracks/${track.id}/stream",
                )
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
    }

    suspend fun getUser(username: String): Result<User> = runCatching {
        val token = requireNotNull(config.token) { "Нет активной сессии" }
        val user = authClient.currentUser(config.baseUrl, token)
        check(user.username == username) { "Сессия принадлежит другому пользователю" }
        User(username = user.username, isAdmin = user.role == "ADMIN")
    }

    suspend fun getUsers(): Result<List<User>> = runCatching {
        val response = executeKordinatorRequest(
            endpoint = "getUsers",
            queryParams = emptyList()
        ).getOrThrow()
        response.users?.user?.map { mapper.toUser(it) } ?: emptyList()
    }.onFailure { error ->
        logger.w { "Ошибка получения списка пользователей: ${error.message}" }
    }

    suspend fun createUser(
        username: String,
        password: String,
        email: String,
        adminRole: Boolean = false,
        streamRole: Boolean = true,
        downloadRole: Boolean = false,
        uploadRole: Boolean = false,
        maxBitRate: Int? = null
    ): Result<Unit> = runCatching {
        val params = mutableListOf(
            "username" to username,
            "password" to password,
            "email" to email,
            "adminRole" to adminRole.toString(),
            "streamRole" to streamRole.toString(),
            "downloadRole" to downloadRole.toString(),
            "uploadRole" to uploadRole.toString()
        )
        if (maxBitRate != null && maxBitRate > 0) {
            params.add("maxBitRate" to maxBitRate.toString())
        }
        executeKordinatorRequest("createUser", params).getOrThrow()
        Unit
    }.onFailure { error ->
        logger.e(error) { "Ошибка создания пользователя '$username': ${error.message}" }
    }

    suspend fun changePassword(username: String, newPassword: String): Result<Unit> = runCatching {
        val params = listOf(
            "username" to username,
            "password" to newPassword
        )
        executeKordinatorRequest("changePassword", params).getOrThrow()
        Unit
    }.onFailure { error ->
        logger.e(error) { "Ошибка смены пароля для '$username': ${error.message}" }
    }

    suspend fun deleteUser(username: String): Result<Unit> = runCatching {
        executeKordinatorRequest("deleteUser", listOf("username" to username)).getOrThrow()
        Unit
    }.onFailure { error ->
        logger.e(error) { "Ошибка удаления пользователя '$username': ${error.message}" }
    }

    suspend fun getMusicFolders(): Result<List<MusicFolder>> = runCatching {
        val response = executeKordinatorRequest("getMusicFolders", emptyList()).getOrThrow()
        response.musicFolders?.musicFolder?.map { mapper.toMusicFolder(it) } ?: emptyList()
    }.onFailure { error ->
        logger.w { "Ошибка получения музыкальных папок: ${error.message}" }
    }

    suspend fun startScan(): Result<ScanStatus> = runCatching {
        val response = executeKordinatorRequest("startScan", emptyList()).getOrThrow()
        val dto = response.scanStatus ?: error("Отсутствует scanStatus в ответе")
        mapper.toScanStatus(dto)
    }.onFailure { error ->
        logger.e(error) { "Ошибка запуска сканирования: ${error.message}" }
    }

    suspend fun getScanStatus(): Result<ScanStatus> = runCatching {
        val response = executeKordinatorRequest("getScanStatus", emptyList()).getOrThrow()
        val dto = response.scanStatus ?: error("Отсутствует scanStatus в ответе")
        mapper.toScanStatus(dto)
    }.onFailure { error ->
        logger.w { "Ошибка проверки статуса сканирования: ${error.message}" }
    }

    suspend fun getNowPlaying(): Result<List<NowPlayingItem>> = runCatching {
        val response = executeKordinatorRequest("getNowPlaying", emptyList()).getOrThrow()
        response.nowPlaying?.entry?.map { mapper.toNowPlayingItem(it) } ?: emptyList()
    }.onFailure { error ->
        logger.w { "Ошибка получения списка 'Сейчас слушают': ${error.message}" }
    }

    suspend fun getServerHealth(): Result<ServerHealthInfo> = runCatching {
        val response = executeKordinatorRequest("getServerHealth", emptyList()).getOrThrow()
        val dto = response.serverHealth ?: error("Отсутствует serverHealth в ответе")
        mapper.toServerHealthInfo(dto)
    }.onFailure { error ->
        logger.w { "Ошибка получения состояния здоровья сервера: ${error.message}" }
    }

    suspend fun getStarred(): Result<StarredCollection> = runCatching {
        val response = executeKordinatorRequest("getStarred2", emptyList()).getOrThrow()
        val dto = response.starred2 ?: Starred2Dto()
        mapper.toStarredCollection(dto)
    }.onFailure { error ->
        logger.w { "Ошибка получения избранного: ${error.message}" }
    }

    suspend fun star(
        trackIds: List<String> = emptyList(),
        albumIds: List<String> = emptyList(),
        artistIds: List<String> = emptyList()
    ): Result<Unit> = runCatching {
        val params = buildList {
            trackIds.forEach { add("id" to it) }
            albumIds.forEach { add("albumId" to it) }
            artistIds.forEach { add("artistId" to it) }
        }
        executeKordinatorRequest("star", params).getOrThrow()
        Unit
    }.onFailure { error ->
        logger.w { "Ошибка добавления в избранное: ${error.message}" }
    }

    suspend fun unstar(
        trackIds: List<String> = emptyList(),
        albumIds: List<String> = emptyList(),
        artistIds: List<String> = emptyList()
    ): Result<Unit> = runCatching {
        val params = buildList {
            trackIds.forEach { add("id" to it) }
            albumIds.forEach { add("albumId" to it) }
            artistIds.forEach { add("artistId" to it) }
        }
        executeKordinatorRequest("unstar", params).getOrThrow()
        Unit
    }.onFailure { error ->
        logger.w { "Ошибка удаления из избранного: ${error.message}" }
    }

    suspend fun getLyrics(artist: String, title: String): Result<String> = runCatching {
        val params = mapOf("artist" to artist, "title" to title)
        val response = executeKordinatorRequest("getLyrics", params).getOrThrow()
        response.lyrics?.content ?: ""
    }.onFailure { error ->
        logger.w { "Ошибка получения текста песни: ${error.message}" }
    }

    private fun extractErrorMessage(body: String): String? {
        val match = """"message"\s*:\s*"([^"]+)"""".toRegex().find(body)
        val rawMessage = match?.groupValues?.getOrNull(1) ?: return null
        return when {
            rawMessage.contains("Wrong username or password", ignoreCase = true) -> "Неверный логин или пароль"
            rawMessage.contains("missing parameter", ignoreCase = true) -> "Отсутствует обязательный параметр"
            else -> rawMessage
        }
    }

    fun close() {
        httpClient.close()
    }

    companion object {
        val default: KordClient by lazy { KordClient() }
    }
}

