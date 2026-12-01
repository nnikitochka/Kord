package su.nnedition.kord.data.model

/** Sorts newest first; missing month/day fields fall to the end of their known year/month. */
fun List<Album>.sortedByReleaseDateDescending(): List<Album> =
    sortedWith(
        compareByDescending<Album> { it.releaseDate?.releaseDateSortKey() ?: it.year?.toString()?.releaseDateSortKey() }
            .thenBy { it.title.lowercase() }
            .thenBy { it.id },
    )

private fun String.releaseDateSortKey(): String? {
    val match = Regex("^(\\d{4})(?:-(\\d{2})(?:-(\\d{2}))?)?$").matchEntire(this) ?: return null
    val (year, month, day) = match.destructured
    val yearValue = year.toIntOrNull() ?: return null
    if (yearValue == 0) return null
    val monthValue = month.ifEmpty { "00" }.toIntOrNull() ?: return null
    val dayValue = day.ifEmpty { "00" }.toIntOrNull() ?: return null
    if (month.isNotEmpty() && monthValue !in 1..12) return null
    if (day.isNotEmpty()) {
        val daysInMonth = when (monthValue) {
            2 -> if (yearValue % 4 == 0 && (yearValue % 100 != 0 || yearValue % 400 == 0)) 29 else 28
            4, 6, 9, 11 -> 30
            else -> 31
        }
        if (month.isEmpty() || dayValue !in 1..daysInMonth) return null
    }
    return "$year-${month.ifEmpty { "00" }}-${day.ifEmpty { "00" }}"
}
