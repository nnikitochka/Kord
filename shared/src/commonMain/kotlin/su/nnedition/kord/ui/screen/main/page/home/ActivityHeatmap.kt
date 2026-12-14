package su.nnedition.kord.ui.screen.main.page.home

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

private val monthNames = listOf(
    "Янв", "Фев", "Мар", "Апр", "Май", "Июн",
    "Июл", "Авг", "Сен", "Окт", "Ноя", "Дек",
)

@Composable
fun ActivityHeatmap(modifier: Modifier = Modifier) {
    val year = Clock.System.now()
        .toLocalDateTime(TimeZone.currentSystemDefault())
        .year
    val months = heatmapMonths(year)
    val yearFirstWeekday = LocalDate(year, 1, 1).dayOfWeek.ordinal
    val cellSize = 15.dp
    val cellSpacing = 4.dp
    val labelWidth = 34.dp
    val accent = Color(0xFFFAEE00)

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Color(0xFF252525)),
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            WeekdayLabels(cellSize, cellSpacing, labelWidth)
            Spacer(Modifier.width(8.dp))
            Column {
                MonthHeaders(months, cellSize, cellSpacing)
                Spacer(Modifier.height(8.dp))
                MonthColumns(months, yearFirstWeekday, cellSize, cellSpacing, accent)
            }
        }
    }
}

@Composable
private fun WeekdayLabels(cellSize: Dp, cellSpacing: Dp, labelWidth: Dp) {
    Column(
        modifier = Modifier.padding(top = 24.dp).width(labelWidth),
        verticalArrangement = Arrangement.spacedBy(cellSpacing),
    ) {
        listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach { day ->
            Box(
                modifier = Modifier.size(width = labelWidth, height = cellSize),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = day,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun MonthHeaders(months: List<HeatmapMonth>, cellSize: Dp, cellSpacing: Dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(cellSpacing)) {
        months.forEach { month ->
            Box(modifier = Modifier.width(monthWidth(month.weekCount, cellSize, cellSpacing))) {
                Text(
                    text = monthNames[month.month - 1],
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun MonthColumns(
    months: List<HeatmapMonth>,
    yearFirstWeekday: Int,
    cellSize: Dp,
    cellSpacing: Dp,
    accent: Color,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(cellSpacing)) {
        months.forEach { month ->
            MonthGrid(month, yearFirstWeekday, cellSize, cellSpacing, accent)
        }
    }
}

@Composable
private fun MonthGrid(
    month: HeatmapMonth,
    yearFirstWeekday: Int,
    cellSize: Dp,
    cellSpacing: Dp,
    accent: Color,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(cellSpacing)) {
        repeat(month.weekCount) { monthWeek ->
            Column(verticalArrangement = Arrangement.spacedBy(cellSpacing)) {
                repeat(7) { weekday ->
                    val dayOfMonth = month.dayAt(monthWeek, weekday)
                    if (dayOfMonth != null) {
                        val date = month.firstDay.plus(dayOfMonth - 1, DateTimeUnit.DAY)
                        val day = date.dayOfWeek.ordinal
                        val week = (yearFirstWeekday + date.dayOfYear - 1) / 7
                        ActivityCell(week, day, cellSize, accent)
                    } else {
                        Spacer(Modifier.size(cellSize))
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityCell(week: Int, day: Int, cellSize: Dp, accent: Color) {
    val sample = (week * 17 + day * 31 + week * day * 7) % 19
    val level = if (sample < 8) 0 else (sample - 8) % 4 + 1
    val color = if (level == 0) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    } else {
        accent.copy(alpha = 0.22f + level * 0.19f)
    }
    Box(
        modifier = Modifier
            .size(cellSize)
            .background(color, RoundedCornerShape(4.dp)),
    )
}

private fun monthWidth(weeks: Int, cellSize: Dp, cellSpacing: Dp): Dp =
    cellSize * weeks + cellSpacing * (weeks - 1)
