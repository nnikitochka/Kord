package su.nnedition.kord.ui.screen.admin.page.meta.issue

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import su.nnedition.kord.SelectedArtworkFile
import su.nnedition.kord.data.model.MetadataIssue
import su.nnedition.kord.data.remote.KordClient
import su.nnedition.kord.rememberArtworkFilePicker

@Composable
internal fun MetadataIssueDetail(
    issue: MetadataIssue,
    onResolved: (String, String) -> Unit,
    onFailure: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        issue.issueTypes.forEach { issueType ->
            key(issueType) {
                MetadataIssueFixCard(issue, issueType, onResolved, onFailure)
            }
        }
    }
}

@Composable
private fun MetadataIssueFixCard(
    issue: MetadataIssue,
    issueType: String,
    onResolved: (String, String) -> Unit,
    onFailure: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var releaseDate by remember(issue.trackId) { mutableStateOf(issue.releaseDate.orEmpty()) }
    var albumArtist by remember(issue.trackId) { mutableStateOf(issue.albumArtist.orEmpty()) }
    var selectedArtwork by remember(issue.trackId) { mutableStateOf<SelectedArtworkFile?>(null) }
    var busy by remember(issue.trackId) { mutableStateOf(false) }
    var note by remember(issue.trackId) { mutableStateOf<String?>(null) }
    val pickArtwork = rememberArtworkFilePicker(
        onSelected = { selectedArtwork = it; note = "Выбрана обложка: ${it.name}" },
        onError = onFailure,
    )

    suspend fun confirmResolved(message: String) {
        var offset = 0
        var stillPresent = false
        var hasMore = true
        while (hasMore && !stillPresent) {
            val result = KordClient.default.getMetadataIssues(issue.libraryId, issueType, offset)
            if (result.isFailure) {
                onFailure("Не удалось подтвердить исправление: ${result.exceptionOrNull()?.message ?: "ошибка сервера"}")
                return
            }
            val page = result.getOrThrow()
            stillPresent = page.items.any { it.trackId == issue.trackId }
            hasMore = page.hasMore
            offset += 50
        }
        if (stillPresent)
            onFailure("Исправление отправлено, но проблема всё ещё обнаруживается")
        else onResolved(issueType, message)
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = issue.relativePath,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = issueTypeLabel(issueType),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            when (issueType) {
                "INCOMPLETE_RELEASE_DATE" -> {
                    OutlinedTextField(
                        value = releaseDate,
                        onValueChange = { releaseDate = it },
                        label = { Text("Дата выпуска (ГГГГ-ММ-ДД)") },
                        placeholder = { Text("2024-05-17") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        isError = releaseDate.isNotEmpty() && !isCompleteReleaseDate(releaseDate),
                        supportingText = {
                            if (releaseDate.isNotEmpty() && !isCompleteReleaseDate(releaseDate)) {
                                Text("Укажите полную дату: год, месяц и день")
                            }
                        },
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                busy = true
                                try {
                                    val result = KordClient.default.updateTrackTags(issue.trackId, releaseDate, null)
                                    if (result.isFailure) onFailure(result.exceptionOrNull()?.message ?: "Не удалось записать дату")
                                    else if (result.getOrThrow()) confirmResolved("Дата выпуска записана")
                                    else onFailure("Дата не была изменена")
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        enabled = !busy && isCompleteReleaseDate(releaseDate) && releaseDate != issue.releaseDate,
                    ) { Text(if (busy) "Сохранение..." else "Записать дату") }
                }
                "MISSING_ALBUM_ARTIST" -> {
                    OutlinedTextField(
                        value = albumArtist,
                        onValueChange = { albumArtist = it },
                        label = { Text("Исполнитель альбома") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                busy = true
                                try {
                                    val result = KordClient.default.updateTrackTags(issue.trackId, null, albumArtist.trim())
                                    if (result.isFailure) onFailure(result.exceptionOrNull()?.message ?: "Не удалось записать исполнителя альбома")
                                    else if (result.getOrThrow()) confirmResolved("Исполнитель альбома записан")
                                    else onFailure("Исполнитель альбома не был изменён")
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        enabled = !busy && albumArtist.isNotBlank() && albumArtist.trim() != issue.albumArtist,
                    ) { Text(if (busy) "Сохранение..." else "Записать исполнителя") }
                }
                "MISSING_COVER" -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = pickArtwork, enabled = !busy) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null)
                            Text("Выбрать файл обложки")
                        }
                        selectedArtwork?.let { artwork ->
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        busy = true
                                        try {
                                            val result = KordClient.default.embedTrackArtwork(issue.trackId, artwork.bytes, artwork.contentType)
                                            if (result.isFailure) onFailure(result.exceptionOrNull()?.message ?: "Не удалось встроить обложку")
                                            else {
                                                selectedArtwork = null
                                                confirmResolved("Обложка встроена в файл трека")
                                            }
                                        } finally {
                                            busy = false
                                        }
                                    }
                                },
                                enabled = !busy,
                            ) { Text("Встроить ${artwork.name}") }
                        }
                    }
                }
                else -> Text("Для этой проблемы пока нет действия исправления", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

private fun isCompleteReleaseDate(value: String): Boolean =
    Regex("\\d{4}-\\d{2}-\\d{2}").matches(value) && runCatching {
        val (year, month, day) = value.split('-').map(String::toInt)
        year >= 1 && month in 1..12 && day in 1..daysInMonth(year, month)
    }.getOrDefault(false)

private fun daysInMonth(year: Int, month: Int): Int = when (month) {
    2 -> if (year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)) 29 else 28
    4, 6, 9, 11 -> 30
    else -> 31
}
