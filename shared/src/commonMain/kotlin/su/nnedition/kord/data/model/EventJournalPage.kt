package su.nnedition.kord.data.model

data class EventJournalPage(
    val events: List<EventJournalEntry>,
    val nextCursor: String?,
    val unavailableArchives: List<String>,
)
