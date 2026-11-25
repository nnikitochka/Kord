package su.nnedition.kord.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Authentication for the Kordinator API. The caller owns the HTTP client. */
internal class AuthClient(
    private val http: HttpClient,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun health(baseUrl: String): Boolean {
        val response = http.get("${baseUrl.trim().trimEnd('/')}/api/v1/health")
        return response.status.value in 200..299 &&
            json.decodeFromString<HealthResponse>(response.bodyAsText()).status == "UP"
    }

    suspend fun login(
        baseUrl: String,
        username: String,
        password: String,
    ): AuthSession {
        val response = http.post("${baseUrl.trim().trimEnd('/')}/api/v1/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(LoginRequest(username, password)))
        }
        check(response.status.value in 200..299) { "Ошибка входа: HTTP ${response.status.value}" }
        val result = json.decodeFromString<LoginResponse>(response.bodyAsText())
        return AuthSession(result.accessToken, result.expiresAt)
    }

    suspend fun currentUser(
        baseUrl: String,
        token: String,
    ): AuthUser {
        val response = http.get("${baseUrl.trim().trimEnd('/')}/api/v1/me") { bearerAuth(token) }
        if (response.status.value == 401) throw AuthenticationException("Сессия истекла или была отозвана")
        check(response.status.value in 200..299) { "Ошибка получения пользователя: HTTP ${response.status.value}" }
        return json.decodeFromString(response.bodyAsText())
    }

    suspend fun logout(
        baseUrl: String,
        token: String,
    ) {
        val response = http.post("${baseUrl.trim().trimEnd('/')}/api/v1/auth/logout") { bearerAuth(token) }
        check(response.status.value in 200..299) { "Ошибка выхода: HTTP ${response.status.value}" }
    }
}
