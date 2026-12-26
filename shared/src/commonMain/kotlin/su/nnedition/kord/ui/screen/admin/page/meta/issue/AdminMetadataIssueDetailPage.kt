package su.nnedition.kord.ui.screen.admin.page.meta.issue

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import su.nnedition.kord.data.model.MetadataIssue
import su.nnedition.kord.ui.component.scroll.bar.HoverScrollbar
import su.nnedition.kord.ui.component.scroll.smoothVerticalScroll

@Composable
internal fun AdminMetadataIssueDetailPage(
    issue: MetadataIssue,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var statusMessage by remember(issue.trackId) { mutableStateOf<String?>(null) }
    var statusIsError by remember(issue.trackId) { mutableStateOf(false) }
    var resolvedTypes by remember(issue.trackId) { mutableStateOf<Set<String>>(emptySet()) }
    val scrollState = rememberScrollState()

    Box(
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .smoothVerticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Назад",
                    )
                }
                Column {
                    Text(
                        text = issue.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${issue.artist} · ${issue.album}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            MetadataIssueDetail(
                issue = issue.copy(issueTypes = issue.issueTypes.filterNot { it in resolvedTypes }),
                onResolved = { type, message ->
                    resolvedTypes = resolvedTypes + type
                    statusMessage = message
                    statusIsError = false
                },
                onFailure = { message ->
                    statusMessage = message
                    statusIsError = true
                },
            )
            statusMessage?.let { message ->
                Text(
                    text = message,
                    color = if (statusIsError) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary,
                )
            }
        }
        HoverScrollbar(
            scrollState = scrollState,
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
}
