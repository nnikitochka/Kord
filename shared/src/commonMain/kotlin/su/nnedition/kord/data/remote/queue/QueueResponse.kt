package su.nnedition.kord.data.remote.queue

import kotlinx.serialization.Serializable
import su.nnedition.kord.data.remote.dto.TrackResponse

@Serializable
internal data class QueueResponse(
    val trackIds: List<Long>,
    val currentTrackId: Long?,
    val positionMillis: Long,
    val updatedAt: String?,
    val tracks: List<TrackResponse>,
)
