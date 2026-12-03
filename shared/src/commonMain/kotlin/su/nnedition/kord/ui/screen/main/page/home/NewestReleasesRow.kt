package su.nnedition.kord.ui.screen.main.page.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import su.nnedition.kord.data.model.Album
import su.nnedition.kord.ui.component.AlbumCard
import su.nnedition.kord.ui.theme.KordAppTheme

@Composable
fun NewestReleasesRow(
    releases: List<Album>,
    onAlbumClick: ((Album) -> Unit)? = null,
) {
    if (releases.isEmpty()) return

    LazyRow(
        modifier = Modifier
            .fillMaxWidth(),
//        contentPadding = PaddingValues(8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(releases, key = { it.id }) { album ->
            AlbumCard(
                album = album,
                showReleaseDetails = true,
                onClick = onAlbumClick?.let { callback -> { callback(album) } },
            )
        }
    }
}

@Composable
@Preview(widthDp = 2000)
private fun NewestReleasesRowPreview() {
    KordAppTheme {
        NewestReleasesRow(releases = demoNewestReleases)
    }
}
