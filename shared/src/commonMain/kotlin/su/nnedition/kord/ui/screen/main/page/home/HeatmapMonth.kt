package su.nnedition.kord.ui.screen.main.page.home

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus

internal data class HeatmapMonth(val year: Int, val month: Int) {
    val firstDay = LocalDate(year, month, 1)
    val firstWeekday = firstDay.dayOfWeek.ordinal
    val dayCount = firstDay.daysUntil(firstDay.plus(1, DateTimeUnit.MONTH))
    val weekCount = (firstWeekday + dayCount + 6) / 7

    fun dayAt(week: Int, weekday: Int): Int? =
        (week * 7 + weekday - firstWeekday + 1).takeIf { it in 1..dayCount }
}

internal fun heatmapMonths(year: Int): List<HeatmapMonth> =
    (1..12).map { month -> HeatmapMonth(year, month) }
