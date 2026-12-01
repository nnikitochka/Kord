package su.nnedition.kord.ui.screen.main.page.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import su.nnedition.kord.data.model.Album
import su.nnedition.kord.ui.component.image.CoverImage
import su.nnedition.kord.ui.theme.KordAppTheme

@Composable
fun NewestReleaseCard(
    album: Album,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val background by animateColorAsState(
        targetValue = if (hovered) {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(150),
    )

    Column(
        modifier = modifier
            .width(172.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .hoverable(interactions)
            .clickable(
                interactionSource = interactions,
                indication = null,
                enabled = onClick != null,
                onClick = { onClick?.invoke() },
            )
            .padding(8.dp),
    ) {
        Box {
            CoverImage(
                url = album.coverArtUrl,
                contentDescription = album.title,
                modifier = Modifier.size(156.dp),
                shape = RoundedCornerShape(8.dp),
                accentColor = album.accentColor,
                fallbackIcon = Icons.Default.Album,
                iconSize = 64.dp,
            )
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = album.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = album.artist,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = listOfNotNull(
                album.releaseDate ?: album.year?.toString(),
                album.songCount.toString() + " " + when {
                    album.songCount % 100 in 11..14 -> "треков"
                    album.songCount % 10 == 1 -> "трек"
                    album.songCount % 10 in 2..4 -> "трека"
                    else -> "треков"
                },
            ).joinToString(" · "),
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Preview
@Composable
private fun NewestReleaseCardPreview() {
    KordAppTheme {
        NewestReleaseCard(album = demoNewestReleases.first())
    }
}
