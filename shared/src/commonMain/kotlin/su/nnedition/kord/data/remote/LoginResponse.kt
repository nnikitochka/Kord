package su.nnedition.kord.data.remote

import kotlinx.serialization.Serializable

@Serializable
internal data class LoginResponse(
    val accessToken: String,
    val expiresAt: String,
)
