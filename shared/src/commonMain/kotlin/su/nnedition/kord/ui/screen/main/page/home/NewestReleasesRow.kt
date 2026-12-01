package su.nnedition.kord.ui.screen.main.page.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import su.nnedition.kord.data.model.Album
import su.nnedition.kord.ui.theme.KordAppTheme

@Composable
fun NewestReleasesRow(
    releases: List<Album>,
    onAlbumClick: ((Album) -> Unit)? = null,
) {
    if (releases.isEmpty()) return

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors().copy(
            containerColor = Color(0xFF252525)
        ),
    ) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth(),
            contentPadding = PaddingValues(8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(releases, key = { it.id }) { album ->
                NewestReleaseCard(
                    album = album,
                    onClick = onAlbumClick?.let { callback -> { callback(album) } },
                )
            }
        }
    }
}

@Composable
@Preview
private fun NewestReleasesRowPreview() {
    KordAppTheme {
        NewestReleasesRow(releases = demoNewestReleases)
    }
}
