package su.nnedition.kord.data.remote

import kotlinx.serialization.Serializable

@Serializable
data class ListeningSegmentEvent(
    val eventId: String,
    val sessionId: String,
    val trackId: Long,
    val startMs: Long,
    val endMs: Long,
)
