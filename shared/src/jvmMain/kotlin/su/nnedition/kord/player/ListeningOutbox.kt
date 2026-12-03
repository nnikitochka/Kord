package su.nnedition.kord.player

import kotlinx.serialization.Serializable

@Serializable
data class ListeningOutbox(
    val sessions: MutableList<ListeningSessionRegistration> = mutableListOf(),
    val events: MutableList<ListeningQueuedSegment> = mutableListOf(),
)
