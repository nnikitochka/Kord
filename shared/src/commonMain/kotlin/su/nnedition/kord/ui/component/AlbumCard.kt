package su.nnedition.kord.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import su.nnedition.kord.data.model.Album
import su.nnedition.kord.ui.component.image.CoverImage

@Composable
fun AlbumCard(
    album: Album,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    showReleaseDetails: Boolean = false,
    cardWidth: Dp = if (showReleaseDetails) 164.dp else 140.dp,
) {
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val pressed by interactions.collectIsPressedAsState()
    val background by animateColorAsState(
        targetValue = when {
            showReleaseDetails && pressed -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
            showReleaseDetails && hovered -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
            !showReleaseDetails && hovered -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            else -> Color.Transparent
        },
        animationSpec = tween(
            durationMillis = if (showReleaseDetails) 250 else 150,
            easing = FastOutSlowInEasing,
        ),
    )
    val compact = !showReleaseDetails

    Column(
        modifier = modifier
            .then(if (showReleaseDetails) Modifier.wrapContentWidth(Alignment.Start, unbounded = true) else Modifier)
            .width(cardWidth)
            .clip(RoundedCornerShape(if (showReleaseDetails) 16.dp else 12.dp))
            .background(background)
            .clickable(
                interactionSource = interactions,
                indication = null,
                enabled = onClick != null,
                onClick = { onClick?.invoke() },
            )
            .then(if (compact) Modifier.padding(8.dp) else Modifier)
            .then(if (showReleaseDetails) Modifier.padding(start = 4.dp, top = 4.dp, end = 4.dp, bottom = 6.dp) else Modifier),
        horizontalAlignment = if (showReleaseDetails) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Box(
            modifier = if (showReleaseDetails) Modifier.fillMaxWidth().aspectRatio(1f) else Modifier.size(124.dp),
            contentAlignment = Alignment.Center,
        ) {
            CoverImage(
                url = album.coverArtUrl,
                contentDescription = album.title,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(if (showReleaseDetails) 12.dp else 8.dp),
                accentColor = album.accentColor,
                fallbackIcon = Icons.Default.Album,
                iconSize = 48.dp,
            )
            if (compact && hovered) {
                Box(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).size(36.dp)
                        .shadow(4.dp, CircleShape).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Воспроизвести альбом",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(if (showReleaseDetails) 4.dp else 8.dp))
        if (showReleaseDetails) {
            val trackLabel = when {
                album.songCount % 100 in 11..14 -> "треков"
                album.songCount % 10 == 1 -> "трек"
                album.songCount % 10 in 2..4 -> "трека"
                else -> "треков"
            }
            Text(
                text = listOfNotNull(album.releaseDate ?: album.year?.toString(), "${album.songCount} $trackLabel").joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
        }
        Text(
            text = album.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (showReleaseDetails) FontWeight.Medium else FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (showReleaseDetails) TextAlign.Center else TextAlign.Start,
            modifier = if (showReleaseDetails) Modifier.fillMaxWidth() else Modifier,
        )
        if (!showReleaseDetails) {
            Text(
                text = buildString {
                    append(album.artist)
                    album.year?.let { append(" • "); append(it) }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            Spacer(Modifier.height(2.dp))
            Text(
                text = album.artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
