package su.nnedition.kord.ui.screen.admin.page.folder.music

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import su.nnedition.kord.data.remote.KordClient

@Composable
fun AddMusicFolderDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    onCreated: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var folderName by remember { mutableStateOf("") }
    var folderPath by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var isCreating by remember { mutableStateOf(false) }

    LaunchedEffect(visible) {
        if (visible) error = null
    }

    fun createFolder() {
        scope.launch {
            isCreating = true
            try {
                KordClient.default.createMusicFolder(folderName.trim(), folderPath.trim())
                    .onSuccess {
                        folderName = ""
                        folderPath = ""
                        error = null
                        onCreated()
                    }
                    .onFailure {
                        error = it.message ?: "Не удалось добавить библиотеку"
                    }
            } catch (failure: Exception) {
                error = failure.message ?: "Не удалось добавить библиотеку"
            } finally {
                isCreating = false
            }
        }
    }

    if (visible) AlertDialog(
        onDismissRequest = { if (!isCreating) onDismiss() },
        modifier = Modifier.widthIn(max = 520.dp),
        shape = RoundedCornerShape(20.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                ) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(10.dp),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Новая медиатека",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Подключите папку с музыкой",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Путь должен быть доступен серверу Kordinator.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = folderName,
                    onValueChange = {
                        folderName = it
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Название библиотеки") },
                    singleLine = true,
                    enabled = !isCreating,
                )
                OutlinedTextField(
                    value = folderPath,
                    onValueChange = {
                        folderPath = it
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Путь на сервере") },
                    placeholder = { Text("/mnt/music") },
                    singleLine = true,
                    enabled = !isCreating,
                )
                error?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = ::createFolder,
                enabled = !isCreating && folderName.isNotBlank() && folderPath.isNotBlank(),
            ) {
                if (isCreating) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(16.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                }
                Text(if (isCreating) "Добавление…" else "Добавить медиатеку")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isCreating) {
                Text("Отмена")
            }
        },
    )
}
