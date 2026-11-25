package su.nnedition.kord.data.remote

internal data class AuthSession(
    val accessToken: String,
    val expiresAt: String,
)
