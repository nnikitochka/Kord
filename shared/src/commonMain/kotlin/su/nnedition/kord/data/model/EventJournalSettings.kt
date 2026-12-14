package su.nnedition.kord.data.model

data class EventJournalSettings(
    val archivePath: String,
    val defaultArchivePath: String,
    val hotDays: Int,
    val lastRunAt: String?,
    val lastRunResult: String?,
    val lastRunMessage: String?,
    val running: Boolean,
)
