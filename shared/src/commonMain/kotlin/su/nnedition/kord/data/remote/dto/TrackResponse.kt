package su.nnedition.kord.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
internal data class TrackResponse(
    val id: Long,
    val title: String? = null,
    val artist: String? = null,
    val artists: List<String?> = emptyList(),
    val artistIds: List<String?> = emptyList(),
    val album: String? = null,
    val albumId: String? = null,
    val albumArtistId: String? = null,
    val durationSeconds: Long = 0,
    val trackNumber: Int? = null,
    val discNumber: Int? = null,
    val year: Int? = null,
    val genre: String? = null,
    val accentColor: String? = null,
)
