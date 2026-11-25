package su.nnedition.kord.data.remote.queue

import kotlinx.serialization.Serializable

@Serializable
internal data class QueueTrack(
    val id: Long,
    val title: String,
    val artist: String?,
    val album: String?,
    val durationSeconds: Long,
)
