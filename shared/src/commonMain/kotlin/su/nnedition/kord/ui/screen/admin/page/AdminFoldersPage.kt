package su.nnedition.kord.ui.screen.admin.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import su.nnedition.kord.data.model.MusicFolder
import su.nnedition.kord.data.model.ScanStatus
import su.nnedition.kord.data.remote.KordClient
import su.nnedition.kord.ui.screen.common.Page
import kotlin.time.Duration.Companion.milliseconds

object AdminFoldersPage : Page {
    override val title: String = "Медиатека"
    override val icon: ImageVector = Icons.Default.Folder

    @Composable
    override fun Content(modifier: Modifier) {
        val scope = rememberCoroutineScope()
        var folders by remember { mutableStateOf<List<MusicFolder>>(emptyList()) }
        var scanStatus by remember { mutableStateOf<ScanStatus?>(null) }
        var isScanning by remember { mutableStateOf(false) }
        var isLoading by remember { mutableStateOf(false) }
        var message by remember { mutableStateOf<String?>(null) }
        var messageIsError by remember { mutableStateOf(false) }
        var newFolderName by remember { mutableStateOf("") }
        var newFolderPath by remember { mutableStateOf("") }
        var isCreatingFolder by remember { mutableStateOf(false) }
        var folderToDelete by remember { mutableStateOf<MusicFolder?>(null) }
        var isDeletingFolder by remember { mutableStateOf(false) }

        fun loadData() {
            scope.launch {
                isLoading = true
                KordClient.default.getMusicFolders().onSuccess { folders = it }
                KordClient.default.getScanStatus().onSuccess {
                    scanStatus = it
                    isScanning = it.isScanning
                }
                isLoading = false
            }
        }

        LaunchedEffect(Unit) {
            loadData()
        }

        LaunchedEffect(isScanning) {
            while (isActive && isScanning) {
                delay(2000L.milliseconds)
                KordClient.default.getScanStatus().onSuccess {
                    scanStatus = it
                    isScanning = it.isScanning
                }
            }
        }

        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Медиатека и сканирование",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Управление источниками музыки, путями и переиндексация",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(onClick = { loadData() }) {
                    Icon(imageVector = Icons.Default.Refresh, contentDescription = "Обновить")
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                )
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Добавить папку библиотеки",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Укажите путь, который доступен серверу Kordinator.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = newFolderName,
                            onValueChange = { newFolderName = it },
                            modifier = Modifier.weight(1f),
                            label = { Text("Название") },
                            singleLine = true,
                            enabled = !isCreatingFolder,
                        )
                        OutlinedTextField(
                            value = newFolderPath,
                            onValueChange = { newFolderPath = it },
                            modifier = Modifier.weight(2f),
                            label = { Text("Путь на сервере") },
                            placeholder = { Text("/mnt/music") },
                            singleLine = true,
                            enabled = !isCreatingFolder,
                        )
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                isCreatingFolder = true
                                KordClient.default.createMusicFolder(newFolderName, newFolderPath)
                                    .onSuccess {
                                        newFolderName = ""
                                        newFolderPath = ""
                                        message = "Библиотека добавлена. Запустите сканирование, чтобы загрузить каталог."
                                        messageIsError = false
                                        loadData()
                                    }
                                    .onFailure {
                                        message = it.message ?: "Не удалось добавить библиотеку"
                                        messageIsError = true
                                    }
                                isCreatingFolder = false
                            }
                        },
                        enabled = !isCreatingFolder && newFolderName.isNotBlank() && newFolderPath.isNotBlank(),
                    ) {
                        Text(if (isCreatingFolder) "Добавление..." else "Добавить библиотеку")
                    }
                    message?.let { text ->
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (messageIsError) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Статистика медиатеки
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Папок на сервере",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${folders.size}",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Треков в индексе",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${scanStatus?.scannedCount ?: 0L}",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }

                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Статус сканера",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (isScanning) "Индексация..." else "Готов к работе",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isScanning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Карточка управления сканированием
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isScanning) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isScanning) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (isScanning) "Идёт сканирование медиатеки..." else "Запуск индексации",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            val count = scanStatus?.scannedCount ?: 0L
                            Text(
                                text = if (isScanning) "Обработано файлов: $count"
                                else "Обновление списка треков, альбомов и тегов",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                scope.launch {
                                    isScanning = true
                                    KordClient.default.startScan().onSuccess {
                                        scanStatus = it
                                        isScanning = it.isScanning
                                    }.onFailure {
                                        isScanning = false
                                        message = it.message
                                        messageIsError = true
                                    }
                                }
                            },
                            enabled = !isScanning
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(if (isScanning) "Сканируется..." else "Быстрое сканирование")
                        }

                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isScanning = true
                                    KordClient.default.startScan().onSuccess {
                                        scanStatus = it
                                        isScanning = it.isScanning
                                    }.onFailure {
                                        isScanning = false
                                        message = it.message
                                        messageIsError = true
                                    }
                                }
                            },
                            enabled = !isScanning
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Полное сканирование")
                        }
                    }
                }
            }

            // Список музыкальных папок
            Text(
                text = "Подключённые директории хранения",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            if (isLoading && folders.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (folders.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                    )
                ) {
                    Text(
                        text = "Музыкальные папки не настроены на сервере",
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    folders.forEach { folder ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Folder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = folder.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "ID: ${folder.id}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }

                                    val displayPath = folder.path ?: "Локальная папка библиотеки сервера"
                                    Text(
                                        text = displayPath,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                IconButton(
                                    onClick = { folderToDelete = folder },
                                    enabled = !isScanning && !isDeletingFolder,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Удалить библиотеку ${folder.name}",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            folderToDelete?.let { folder ->
                AlertDialog(
                    onDismissRequest = { if (!isDeletingFolder) folderToDelete = null },
                    title = { Text("Удалить библиотеку?") },
                    text = {
                        Text(
                            "«${folder.name}» будет удалена из списка, а её записи — из каталога. " +
                                "Файлы на диске останутся на месте."
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    isDeletingFolder = true
                                    KordClient.default.deleteMusicFolder(folder.id)
                                        .onSuccess {
                                            folderToDelete = null
                                            message = "Библиотека удалена из списка. Файлы на диске не изменены."
                                            messageIsError = false
                                            loadData()
                                        }
                                        .onFailure {
                                            message = it.message ?: "Не удалось удалить библиотеку"
                                            messageIsError = true
                                        }
                                    isDeletingFolder = false
                                }
                            },
                            enabled = !isDeletingFolder && !isScanning,
                        ) {
                            Text(if (isDeletingFolder) "Удаление..." else "Удалить")
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { folderToDelete = null },
                            enabled = !isDeletingFolder,
                        ) {
                            Text("Отмена")
                        }
                    },
                )
            }
        }
    }
}

@Preview
@Composable
private fun AdminFoldersPagePreview() {
    AdminFoldersPage.Content(modifier = Modifier.fillMaxSize())
}
