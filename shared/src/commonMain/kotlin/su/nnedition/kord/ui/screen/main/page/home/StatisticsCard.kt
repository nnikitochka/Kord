package su.nnedition.kord.ui.screen.main.page.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import su.nnedition.kord.ui.screen.main.MainViewScreen
import su.nnedition.kord.ui.theme.KordAppTheme

@Preview
@Composable
fun StatisticsCard() {
    Column(
        modifier = Modifier.fillMaxWidth(),
    ) {
        // В цифрах
        Column {
            Text(
                text = "Ваша музыка в цифрах",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(Modifier.height(5.dp))

            Row {

                StatisticCard(
                    label = "42 часа",
                    description = "С музыкой",
                )
                Spacer(Modifier.width(6.dp))

                StatisticCard(
                    label = "17 дней",
                    description = "Музыки подряд",
                )

                Spacer(Modifier.width(6.dp))

                StatisticCard(
                    label = "69 треков",
                    description = "Прослушано",
                )

                Spacer(Modifier.width(6.dp))

                StatisticCard(
                    label = "Топ 1%",
                    description = "Слушателей",
                )

                Spacer(Modifier.width(6.dp))

                // Нижняя строка
                StatisticCard(
                    label = "42",
                    description = "В избранном",
                )
            }
        }
    }
}

@Composable
private fun StatisticCard(
    modifier: Modifier = Modifier,
    label: String,
    description: String,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors().copy(
            containerColor = Color(0xFF252525)
        ),
    ) {
        Column(
            modifier = Modifier
                .padding(8.dp)
                .width(100.dp)
        ) {
            Text(
                text = label,
                fontSize = 20.sp,
            )
            Text(
                text = description,
                fontSize = 10.sp,
                style = MaterialTheme.typography.labelSmall.copy(
                    lineHeight = 10.sp
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ActivityHeatmapCard() {

}

class Statistic()

class UserStatistics()





@Composable
@Preview(widthDp = 1280, heightDp = 720)
private fun FullPreview() {
    KordAppTheme {
        MainViewScreen {}
    }
}