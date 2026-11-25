package su.nnedition.kord.ui.screen.common.page

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Text
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import su.nnedition.kord.ui.screen.common.Page

object SettingsPage : Page {
    override val title: String = "Настройки"
    override val icon: ImageVector = Icons.Default.Settings

    @Composable
    override fun Content(modifier: Modifier) {
        val scope = rememberCoroutineScope()
        var loggingOut by remember { mutableStateOf(false) }
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(8.dp)
        ) {
            Text("Настройки")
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

