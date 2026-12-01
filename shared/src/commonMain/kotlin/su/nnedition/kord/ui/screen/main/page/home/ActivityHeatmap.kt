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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ActivityHeatmap(modifier: Modifier = Modifier) {
    val weeks = 52
    val days = 7
    val cellSize = 10.dp
    val cellSpacing = 3.dp
    val months = listOf("Дек", "Янв", "Фев", "Мар", "Апр", "Май", "Июн", "Июл", "Авг", "Сен", "Окт", "Ноя")

    Card(
        colors = CardDefaults.cardColors().copy(
            containerColor = Color(0xFF252525)
        ),
    ) {
        Column(modifier = modifier.horizontalScroll(rememberScrollState())) {
            Row(
                modifier = Modifier
                    .width((cellSize + cellSpacing) * weeks + 34.dp)
                    .padding(start = 34.dp),
            ) {
                months.forEach { month ->
                    Box(modifier = Modifier.weight(1f)) {
                        Text(
                            text = month,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Column(
                    modifier = Modifier.width(30.dp),
                ) {
                    listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach { day ->
                        Box(
                            modifier = Modifier.height(cellSize + cellSpacing),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (day.isNotEmpty()) {
                                Text(
                                    text = day,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(cellSpacing)) {
                    repeat(weeks) { week ->
                        Column(verticalArrangement = Arrangement.spacedBy(cellSpacing)) {
                            repeat(days) { day ->
                                val sample = (week * 17 + day * 31 + week * day * 7) % 19
                                val level = if (sample < 8) 0 else (sample - 8) % 4 + 1
                                val color = if (level == 0) {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.2f + level * 0.2f)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(cellSize)
                                        .background(color, RoundedCornerShape(2.dp)),
                                )
                            }
                        }
                    }
                }
            }
        }

    }
}
