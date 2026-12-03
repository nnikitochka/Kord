package su.nnedition.kord.player

import kotlinx.serialization.Serializable
import su.nnedition.kord.data.remote.ListeningSegmentEvent

@Serializable
data class ListeningQueuedSegment(
    val baseUrl: String,
    val username: String,
    val event: ListeningSegmentEvent,
    val completed: Boolean = true,
    val blockedReason: String? = null,
)
