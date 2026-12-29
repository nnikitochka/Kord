package su.nnedition.kord.ui.screen.common.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import su.nnedition.kord.player.PlayerManager
import su.nnedition.kord.service.AuthService
import su.nnedition.kord.ui.navigation.AppNavigator
import su.nnedition.kord.ui.navigation.ServerSelectRoute
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import su.nnedition.kord.ui.screen.common.Page
import su.nnedition.kord.ui.theme.UiScaleSettings
import kotlin.math.roundToInt

object SettingsPage : Page {
    override val title: String = "Настройки"
    override val icon: ImageVector = Icons.Default.Settings

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content(modifier: Modifier) {
        val scope = rememberCoroutineScope()
        var loggingOut by remember { mutableStateOf(false) }
        val scaleSettings = remember { UiScaleSettings.default }
        var pendingScale by remember(scaleSettings.scale) { mutableStateOf(scaleSettings.scale) }
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(8.dp)
        ) {
            Card(
                modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth(),
                colors = CardDefaults.cardColors().copy(
                    containerColor = Color(0xFF252525)
                ),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.ZoomOutMap,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Масштаб интерфейса", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Размер элементов и текста", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("$pendingScale%", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(12.dp))

                    val activeColor = MaterialTheme.colorScheme.primary
                    val inactiveColor = MaterialTheme.colorScheme.surfaceVariant
                    Slider(
                        value = pendingScale.toFloat(),
                        onValueChange = { pendingScale = it.roundToInt() },
                        valueRange = UiScaleSettings.MIN.toFloat()..UiScaleSettings.MAX.toFloat(),
                        steps = 9,
                        modifier = Modifier.fillMaxWidth(),
                        thumb = {
                            Box(
                                Modifier.size(15.dp)
                                    .background(activeColor, CircleShape)
                            )
                        },
                        track = { state ->
                            val fraction = (state.value - UiScaleSettings.MIN) / (UiScaleSettings.MAX - UiScaleSettings.MIN)
                            Canvas(Modifier.fillMaxWidth().height(20.dp)) {
                                val start = 10.dp.toPx()
                                val end = size.width - start
                                val y = size.height / 2
                                val selected = start + (end - start) * fraction
                                drawLine(inactiveColor, Offset(start, y), Offset(end, y), 3.dp.toPx(), StrokeCap.Round)
                                drawLine(activeColor, Offset(start, y), Offset(selected, y), 3.dp.toPx(), StrokeCap.Round)
                                for (step in 0..10) {
                                    val x = start + (end - start) * step / 10f
                                    drawCircle(if (x <= selected) activeColor else inactiveColor, 4.dp.toPx(), Offset(x, y))
                                }
                            }
                        },
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${UiScaleSettings.MIN}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${UiScaleSettings.MAX}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            if (pendingScale == scaleSettings.scale) "Применено" else "Есть изменения",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            enabled = pendingScale != scaleSettings.scale,
                            onClick = { scaleSettings.updateScale(pendingScale) },
                        ) {
                            Text("Применить")
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            PlayerDevices()
            Spacer(Modifier.height(16.dp))
            Button(
                enabled = !loggingOut,
                onClick = {
                    loggingOut = true
                    scope.launch {
                        AuthService.default.logout()
                        PlayerManager.instance.setQueue(emptyList(), autoPlay = false)
                        AppNavigator.default.replace(ServerSelectRoute)
                    }
                },
            ) {
                Text("Выйти из аккаунта")
            }
        }
    }
}

@Preview
@Composable
private fun SettingsPagePreview() {
    SettingsPage.Content(modifier = Modifier.fillMaxSize())
}
