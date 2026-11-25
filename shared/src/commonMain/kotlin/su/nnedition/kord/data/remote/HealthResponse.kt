package su.nnedition.kord.data.remote

import kotlinx.serialization.Serializable

@Serializable
internal data class HealthResponse(
    val status: String,
)
