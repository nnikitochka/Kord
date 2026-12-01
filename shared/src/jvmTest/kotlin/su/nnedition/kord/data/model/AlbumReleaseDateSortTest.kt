package su.nnedition.kord.data.model

import kotlin.test.Test
import kotlin.test.assertEquals

class AlbumReleaseDateSortTest {
    @Test
    fun sortsFullAndPartialReleaseDatesNewestFirstWithUnknownDatesLast() {
        val albums = listOf(
            album("unknown", "Unknown"),
            album("year", "Year", releaseDate = "2024"),
            album("full-old", "Full old", releaseDate = "2024-02-01"),
            album("new", "New", releaseDate = "2025-01-03"),
            album("month", "Month", releaseDate = "2024-02"),
            album("full-new", "Full new", releaseDate = "2024-02-18"),
            album("year-fallback", "Year fallback", year = 2023),
        )

        assertEquals(
            listOf("new", "full-new", "full-old", "month", "year", "year-fallback", "unknown"),
            albums.sortedByReleaseDateDescending().map { it.id },
        )
    }

    @Test
    fun breaksEqualDateTiesDeterministicallyAndPlacesInvalidDatesLast() {
        val albums = listOf(
            album("z", "Zulu", releaseDate = "2024-01-01"),
            album("b", "Beta", releaseDate = "2024-13-40"),
            album("a", "Alpha", releaseDate = "2024-01-01"),
            album("a-invalid", "Aardvark", releaseDate = "bad"),
        )

        assertEquals(listOf("a", "z", "a-invalid", "b"), albums.sortedByReleaseDateDescending().map { it.id })
    }

    private fun album(id: String, title: String, releaseDate: String? = null, year: Int? = null) =
        Album(id = id, title = title, artist = "Artist", year = year, releaseDate = releaseDate)
}
