package su.nnedition.kord.ui.screen.main.page.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import su.nnedition.kord.data.model.Album
import su.nnedition.kord.data.remote.KordClient

@Composable
fun NewestReleasesSection(
    onAlbumClick: (Album) -> Unit,
    modifier: Modifier = Modifier,
) {
    val preview = LocalInspectionMode.current
    val client = remember { KordClient.default }
    var releases by remember { mutableStateOf<List<Album>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(client, reload, preview) {
        if (preview) return@LaunchedEffect
        loading = true
        failed = false
        val result = client.getRecentReleases(days = 90)
        currentCoroutineContext().ensureActive()
        result.onSuccess { releases = it }.onFailure { failed = true }
        loading = false
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Новые релизы",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        when {
            preview -> NewestReleasesRow(releases = demoNewestReleases)
            loading -> Row(
                modifier = Modifier.padding(vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Text(
                    text = "Загружаем релизы…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            failed -> Column {
                Text(
                    text = "Не удалось загрузить новые релизы",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                TextButton(onClick = { reload++ }) {
                    Text("Повторить")
                }
            }
            releases.isEmpty() -> Text(
                text = "За последние 90 дней в библиотеке нет новых релизов",
                modifier = Modifier.padding(vertical = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> NewestReleasesRow(releases = releases, onAlbumClick = onAlbumClick)
        }
    }
}

// Temporary local content for the home page layout; these IDs are not server catalog IDs.
internal val demoNewestReleases = listOf(
    Album(
        id = "demo-release-1",
        title = "После полуночи",
        artist = "Тихий город",
        songCount = 12,
        year = 2026,
        genre = "Инди",
        accentColor = "#386A80",
    ),
    Album(
        id = "demo-release-2",
        title = "Тёплый свет",
        artist = "Солнечная сторона",
        songCount = 8,
        year = 2026,
        genre = "Поп",
        accentColor = "#AB6738",
    ),
    Album(
        id = "demo-release-3",
        title = "На другой волне",
        artist = "Сигнал",
        songCount = 4,
        year = 2026,
        genre = "Электроника",
        accentColor = "#527968",
    ),
    Album(
        id = "demo-release-4",
        title = "Громче тишины",
        artist = "Встречный ветер",
        songCount = 1,
        year = 2026,
        genre = "Рок",
        accentColor = "#9E4D58",
    ),
)