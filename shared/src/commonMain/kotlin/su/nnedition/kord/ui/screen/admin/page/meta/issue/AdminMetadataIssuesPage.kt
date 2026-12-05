package su.nnedition.kord.ui.screen.admin.page.meta.issue

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import su.nnedition.kord.data.model.MetadataIssue
import su.nnedition.kord.data.remote.KordClient
import su.nnedition.kord.ui.component.scroll.bar.HoverScrollbar
import su.nnedition.kord.ui.navigation.AdminMetadataIssueDetailRoute
import su.nnedition.kord.ui.navigation.AdminMetadataIssuesRoute
import su.nnedition.kord.ui.navigation.LocalNavController
import su.nnedition.kord.ui.component.scroll.smoothWheelScroll
import su.nnedition.kord.ui.screen.common.Page

object AdminMetadataIssuesPage : Page {
    override val title = "Проблемы тегов"
    override val icon: ImageVector = Icons.Default.Tune

    @Composable
    override fun Content(modifier: Modifier) {
        val scope = rememberCoroutineScope()
        val navController = LocalNavController.current
        val currentBackStackEntry = navController?.currentBackStackEntryAsState()?.value
        var issues by remember { mutableStateOf<List<MetadataIssue>>(emptyList()) }
        var filter by remember { mutableStateOf<String?>(null) }
        var libraryId by remember { mutableStateOf("") }
        var offset by remember { mutableStateOf(0) }
        var hasMore by remember { mutableStateOf(false) }
        var loading by remember { mutableStateOf(false) }
        var message by remember { mutableStateOf<String?>(null) }
        var error by remember { mutableStateOf(false) }

        fun load(reset: Boolean = true, automatic: Boolean = false) {
            if (loading || (automatic && error)) return

            scope.launch {
                loading = true
                message = null
                error = false
                val nextOffset = if (reset) 0 else offset

                KordClient.default.getMetadataIssues(libraryId.takeIf { it.isNotBlank() }, filter, nextOffset)
                    .onSuccess { page ->
                        issues = if (reset) page.items else issues + page.items
                        offset = nextOffset + page.items.size
                        hasMore = page.hasMore
                    }
                    .onFailure {
                        message = it.message ?: "Не удалось загрузить список проблем"
                        error = true
                    }

                loading = false
            }
        }

        LaunchedEffect(Unit) {
            load()
        }

        LaunchedEffect(currentBackStackEntry) {
            val returnedToIssueList = currentBackStackEntry
                ?.destination
                ?.hasRoute<AdminMetadataIssuesRoute>() == true
            if (returnedToIssueList && issues.isNotEmpty()) {
                load()
            }
        }

        val listState = rememberLazyListState()

        LaunchedEffect(listState, hasMore, loading, error) {
            snapshotFlow {
                val layout = listState.layoutInfo
                val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: -1
                lastVisible >= layout.totalItemsCount - 5
            }
                .distinctUntilChanged()
                .collect { nearEnd ->
                    if (nearEnd && hasMore && !loading && !error) {
                        load(reset = false, automatic = true)
                    }
                }
        }

        Box(
            modifier = modifier.fillMaxSize()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .smoothWheelScroll(listState)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "Проверка библиотеки",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Дата и исполнитель записываются в музыкальные файлы. Выбранная обложка встраивается в файл трека.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = { load() },
                            enabled = !loading,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Обновить",
                            )
                        }
                    }
                }
                item(key = "filters") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        issueFilters.forEach { (value, label) ->
                            FilterChip(
                                selected = filter == value,
                                onClick = { filter = value; load() },
                                label = { Text(label) },
                            )
                        }
                    }
                }
                item(key = "library-filter") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = libraryId,
                            onValueChange = { libraryId = it },
                            modifier = Modifier.weight(1f),
                            label = { Text("ID библиотеки (необязательно)") },
                            leadingIcon = { Icon(Icons.Default.LibraryMusic, null) },
                            singleLine = true,
                        )
                        Button(
                            onClick = { load() },
                            enabled = !loading,
                        ) {
                            Text("Применить")
                        }
                    }
                }
                message?.let { text ->
                    item(key = "message") {
                        Text(
                            text = text,
                            color = if (error) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                if (loading && issues.isEmpty()) {
                    item(key = "initial-loading") {
                        CircularProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
                if (!loading && issues.isEmpty() && message == null) {
                    item(key = "empty-state") {
                        Text(
                            text = "Проблем не найдено. Попробуйте другое условие фильтра.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(
                    count = (issues.size + 1) / 2,
                    key = { index -> "issue-row-${issues[index * 2].trackId}" },
                ) { index ->
                    val first = issues[index * 2]
                    val second = issues.getOrNull(index * 2 + 1)
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MetadataIssueListCard(
                            issue = first,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            onClick = {
                                navController?.navigate(
                                    AdminMetadataIssueDetailRoute(Json.encodeToString(first)),
                                )
                            },
                        )
                        if (second != null) {
                            MetadataIssueListCard(
                                issue = second,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                onClick = {
                                    navController?.navigate(
                                        AdminMetadataIssueDetailRoute(Json.encodeToString(second)),
                                    )
                                },
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
                if (hasMore && loading) {
                    item(key = "loading-more") {
                        CircularProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            HoverScrollbar(
                listState,
                Modifier.align(Alignment.CenterEnd)
            )
        }
    }
}

internal fun issueTypeLabel(type: String): String = when (type) {
    "INCOMPLETE_RELEASE_DATE" -> "Неполная дата выпуска"
    "MISSING_COVER" -> "Отсутствует обложка"
    "MISSING_ALBUM_ARTIST" -> "Нет исполнителя альбома"
    else -> type
}

internal val issueFilters = listOf(
    null to "Все проблемы",
    "INCOMPLETE_RELEASE_DATE" to "Неполная дата",
    "MISSING_COVER" to "Нет обложки",
    "MISSING_ALBUM_ARTIST" to "Нет исполнителя альбома",
)
