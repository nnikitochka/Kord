package su.nnedition.kord.data.model

data class MetadataIssuePage(
    val items: List<MetadataIssue>,
    val hasMore: Boolean,
)
