package su.nnedition.kord.data.model

import kotlinx.serialization.Serializable

@Serializable
data class MetadataIssue(
    val trackId: String,
    val directoryId: String,
    val libraryId: String,
    val relativePath: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumArtist: String?,
    val releaseDate: String?,
    val issueTypes: List<String>,
    val coverArtUrl: String? = null,
)
