package su.nnedition.kord.player

import kotlinx.serialization.Serializable

@Serializable
data class ListeningSessionRegistration(
    val baseUrl: String,
    val username: String,
    val sessionId: String,
    val trackId: Long,
    val blockedReason: String? = null,
)
