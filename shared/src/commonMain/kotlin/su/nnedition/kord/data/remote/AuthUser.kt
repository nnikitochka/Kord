package su.nnedition.kord.data.remote

import kotlinx.serialization.Serializable

@Serializable
internal data class AuthUser(
    val id: Long,
    val username: String,
    val role: String,
)
