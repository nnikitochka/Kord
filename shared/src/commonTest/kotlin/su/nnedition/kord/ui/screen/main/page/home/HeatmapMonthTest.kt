package su.nnedition.kord.ui.screen.main.page.home

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class HeatmapMonthTest {
    @Test
    fun leapFebruaryHas29DaysAndFiveWeeks() {
        val february = HeatmapMonth(2024, 2)

        assertEquals(29, february.dayCount)
        assertEquals(5, february.weekCount)
    }

    @Test
    fun sixWeekMonthsIncludeBothCalendarEdges() {
        val september = HeatmapMonth(2024, 9)
        val december = HeatmapMonth(2024, 12)

        assertEquals(6, september.weekCount)
        assertEquals(6, december.weekCount)
    }

    @Test
    fun eachDayAppearsOnceOnItsCalendarWeekday() {
        for (year in 2024..2025) {
            for (monthNumber in 1..12) {
                val month = HeatmapMonth(year, monthNumber)
                val placements = buildList {
                    for (week in 0 until month.weekCount) {
                        for (weekday in 0..6) {
                            month.dayAt(week, weekday)?.let { day ->
                                add(day to weekday)
                            }
                        }
                    }
                }

                assertEquals((1..month.dayCount).toList(), placements.map { it.first })
                placements.forEach { (day, weekday) ->
                    assertEquals(weekday + 1, LocalDate(year, monthNumber, day).dayOfWeek.ordinal + 1)
                }
            }
        }
    }

    @Test
    fun monthRangeCoversCurrentCalendarYear() {
        val months = heatmapMonths(2026)

        assertEquals((1..12).toList(), months.map { it.month })
        assertEquals(setOf(2026), months.map { it.year }.toSet())
    }
}
