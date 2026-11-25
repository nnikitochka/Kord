package su.nnedition.kord.data.remote.queue

import kotlinx.serialization.Serializable

@Serializable
internal data class SaveQueueRequest(
    val trackIds: List<Long>,
    val currentTrackId: Long?,
    val positionMillis: Long,
)
