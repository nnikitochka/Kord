package su.nnedition.kord.data.remote

import kotlinx.serialization.Serializable

@Serializable
data class PlayerDevice(
    val id: String,
    val client: String,
    val platform: String,
    val device: String? = null,
    val enabled: Boolean,
    val state: String,
    val title: String? = null,
    val artist: String? = null,
)
