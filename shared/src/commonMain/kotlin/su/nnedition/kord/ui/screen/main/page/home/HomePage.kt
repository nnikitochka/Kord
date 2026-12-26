package su.nnedition.kord.ui.screen.main.page.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import su.nnedition.kord.ui.component.scroll.bar.HoverScrollbar
import su.nnedition.kord.ui.component.scroll.smoothVerticalScroll
import su.nnedition.kord.ui.navigation.AlbumDetailRoute
import su.nnedition.kord.ui.navigation.LocalNavController
import su.nnedition.kord.ui.screen.common.Page
import su.nnedition.kord.ui.screen.main.page.detail.AlbumDetailsPage
import su.nnedition.kord.ui.screen.main.MainViewScreen
import su.nnedition.kord.ui.theme.KordAppTheme

object HomePage : Page {
    override val title: String = "Главная"
    override val icon: ImageVector = Icons.Default.Home

    @Composable
    override fun Content(modifier: Modifier) {
        val navController = LocalNavController.current
        var selectedAlbumId by remember { mutableStateOf<String?>(null) }
        selectedAlbumId?.let { albumId ->
            AlbumDetailsPage(
                albumId = albumId,
                onBack = { selectedAlbumId = null },
                modifier = modifier,
            )
            return
        }

        val scrollState = rememberScrollState()

        Box(
            modifier = modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .smoothVerticalScroll(scrollState)
                    .padding(10.dp)
            ) {
                HomeHeroCard()

                Spacer(modifier = Modifier.height(10.dp))

                NewestReleasesSection(
                    onAlbumClick = { album ->
                        if (navController != null) {
                            navController.navigate(AlbumDetailRoute(album.id))
                        } else {
                            selectedAlbumId = album.id
                        }
                    },
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Активность за год",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Spacer(Modifier.height(5.dp))

                ActivityHeatmap(
                    modifier = Modifier.padding(8.dp),
                )

                Spacer(Modifier.height(5.dp))

                StatisticsCard()
            }
            HoverScrollbar(
                scrollState = scrollState,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
    }
}

@Composable
private fun HomeHeroCard() {
    val accent = Color(0xFFFAEE00)
    val accentEnd = Color(0xFFFFD43B)
    val foreground = Color(0xFF171717)
    val shape = RoundedCornerShape(24.dp)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = accent),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accent,
                            accent.copy(alpha = 0.92f),
                            accentEnd,
                        ),
                    ),
                )
                .padding(horizontal = 24.dp, vertical = 22.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Включай своё",
                        style = MaterialTheme.typography.headlineMedium,
                        color = foreground,
                    )
                    Text(
                        text = "Перемешай библиотеку и найди трек под настроение",
                        style = MaterialTheme.typography.bodyMedium,
                        color = foreground.copy(alpha = 0.78f),
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = {},
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = foreground,
                            contentColor = accent,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shuffle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Перемешать")
                    }
                }

                Spacer(Modifier.width(16.dp))

                Box(
                    modifier = Modifier
                        .size(112.dp)
                        .clip(CircleShape)
                        .background(foreground.copy(alpha = 0.08f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(foreground.copy(alpha = 0.08f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = foreground,
                            modifier = Modifier.size(44.dp),
                        )
                    }
                }
            }
        }
    }
}

@Preview(widthDp = 800, heightDp = 720)
@Composable
private fun HomePagePreview() {
    HomePage.Content(modifier = Modifier.fillMaxSize())
}

@Composable
@Preview(widthDp = 1280, heightDp = 720)
private fun FullPreview() {
    KordAppTheme {
        MainViewScreen {}
    }
}
