package su.nnedition.kord.ui.screen.common.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import su.nnedition.kord.data.remote.KordClient
import su.nnedition.kord.data.remote.PlayerDevice

@Composable
internal fun PlayerDevices() {
    var devices by remember { mutableStateOf<List<PlayerDevice>?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            val result = KordClient.default.getPlayers()
            failed = result.isFailure
            devices = result.getOrNull()
            delay(10_000)
        }
    }
    Card(Modifier.widthIn(max = 400.dp).fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Мои устройства", style = MaterialTheme.typography.titleMedium)
            when {
                failed -> Text("Не удалось получить список устройств")
                devices == null -> Text("Загрузка…")
                devices?.isEmpty() == true -> Text("Нет зарегистрированных устройств")
            }
            devices.orEmpty().forEach { player ->
                val state = if (!player.enabled) "Заблокировано" else when (player.state) {
                    "PLAYING" -> "Воспроизводится"
                    "BUFFERING" -> "Буферизация"
                    "PAUSED" -> "Пауза"
                    "IDLE" -> "В сети"
                    else -> "Не в сети"
                }
                Column {
                    Text(listOfNotNull(player.device, player.client, player.platform).joinToString(" · "))
                    Text(listOfNotNull(state, player.artist, player.title).joinToString(" — "),
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
