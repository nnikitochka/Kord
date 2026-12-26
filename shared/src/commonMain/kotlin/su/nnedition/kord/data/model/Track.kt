package su.nnedition.kord.data.model

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    /** Track performers from newer API responses; [artist] remains the legacy single-name field. */
    val artists: List<String> = emptyList(),
    val artistIds: List<String?> = emptyList(),
    val artistId: String? = artistIds.firstOrNull(),
    val albumArtistId: String? = null,
    val album: String = "",
    val albumId: String? = null,
    val durationSeconds: Long = 0L,
    val trackNumber: Int? = null,
    val discNumber: Int? = null,
    val year: Int? = null,
    val genre: String? = null,
    val coverArtUrl: String? = null,
    val streamUrl: String = "",
    val bitRate: Int? = null,
    val contentType: String? = null,
    val accentColor: String? = null,
    val isStarred: Boolean = false
) {
    /** Names suitable for display without inventing performers from a legacy combined string. */
    val displayArtists: List<String>
        get() = artists.map(String::trim).filter(String::isNotEmpty).distinct().ifEmpty {
            artist.trim().takeIf(String::isNotEmpty)?.let(::listOf) ?: emptyList()
        }

    val displayArtist: String
        get() = displayArtists.joinToString(", ").ifEmpty { "Неизвестный исполнитель" }
}
