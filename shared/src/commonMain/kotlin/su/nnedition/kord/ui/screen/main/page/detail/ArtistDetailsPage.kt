package su.nnedition.kord.ui.screen.main.page.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.ceil
import su.nnedition.kord.data.model.Album
import su.nnedition.kord.data.model.Artist
import su.nnedition.kord.data.model.Track
import su.nnedition.kord.data.model.sortedByReleaseDateDescending
import su.nnedition.kord.data.remote.KordClient
import su.nnedition.kord.ui.component.image.CoverImage
import su.nnedition.kord.ui.component.scroll.smoothWheelScroll
import su.nnedition.kord.ui.component.AlbumCard
import su.nnedition.kord.player.PlayerManager
import su.nnedition.kord.player.PlayerState
import su.nnedition.kord.ui.screen.main.page.search.section.TracksSection

private val MaxAlbumCardWidth = 200.dp
private val AlbumCardSpacing = 8.dp

@Composable
fun ArtistDetailsPage(
    artistId: String,
    onBack: () -> Unit,
    onAlbumClick: (Album) -> Unit,
    modifier: Modifier = Modifier
) {
    val client = remember { KordClient.default }
    val player = remember { PlayerManager.instance }
    val currentTrack by player.currentTrack.collectAsState()
    val playerState by player.state.collectAsState()
    val coroutineScope = rememberCoroutineScope()

    var artist by remember(artistId) { mutableStateOf<Artist?>(null) }
    var isLoading by remember(artistId) { mutableStateOf(true) }
    var errorMessage by remember(artistId) { mutableStateOf<String?>(null) }
    var popularTracks by remember(artistId) { mutableStateOf<List<Track>?>(null) }
    var popularTracksError by remember(artistId) { mutableStateOf<String?>(null) }
    var popularTracksLoading by remember(artistId) { mutableStateOf(true) }
    var popularTracksPage by remember(artistId) { mutableStateOf(0) }

    fun loadPopularTracks() {
        popularTracksLoading = true
        popularTracksError = null
        coroutineScope.launch {
            client.getArtistPopularTracks(artistId)
                .onSuccess { tracks ->
                    popularTracks = tracks
                    popularTracksLoading = false
                }
                .onFailure { error ->
                    popularTracksError = error.message ?: "Не удалось загрузить популярные треки"
                    popularTracksLoading = false
                }
        }
    }

    fun loadArtist() {
        isLoading = true
        errorMessage = null
        coroutineScope.launch {
            client.getArtist(artistId)
                .onSuccess { detailed ->
                    artist = detailed
                    isLoading = false
                }
                .onFailure { ex ->
                    errorMessage = ex.message ?: "Не удалось загрузить данные исполнителя"
                    isLoading = false
                }
        }
    }

    fun toggleArtistFavorite() {
        val current = artist ?: return
        val newStarred = !current.isStarred
        artist = current.copy(isStarred = newStarred)
        coroutineScope.launch {
            val result = if (newStarred) client.star(artistIds = listOf(current.id)) else client.unstar(artistIds = listOf(current.id))
            if (result.isFailure) {
                artist = current
            }
        }
    }

    LaunchedEffect(artistId) {
        loadArtist()
        loadPopularTracks()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 16.dp, top = 16.dp, end = 16.dp)
    ) {
        // Back Button
        IconButton(
            onClick = onBack,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Назад",
                tint = MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        when {
            isLoading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            errorMessage != null -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = errorMessage ?: "Ошибка",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = { loadArtist() }) {
                            Text("Повторить")
                        }
                    }
                }
            }

            artist != null -> {
                val currentArtist = artist!!
                val listScrollState = rememberLazyListState()
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val columnCount = ceil(
                        (maxWidth + AlbumCardSpacing) / (MaxAlbumCardWidth + AlbumCardSpacing)
                    ).toInt().coerceAtLeast(1)
                    val albumCardWidth = (
                        maxWidth - AlbumCardSpacing * (columnCount - 1).toFloat()
                    ) / columnCount.toFloat()
                    val albumRows = remember(currentArtist.albums, columnCount) {
                        currentArtist.albums.sortedByReleaseDateDescending().chunked(columnCount)
                    }

                    LazyColumn(
                        state = listScrollState,
                        verticalArrangement = Arrangement.spacedBy(AlbumCardSpacing),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .smoothWheelScroll(listScrollState)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                CoverImage(
                                    url = currentArtist.coverArtUrl,
                                    contentDescription = currentArtist.name,
                                    modifier = Modifier.size(140.dp),
                                    shape = CircleShape,
                                    fallbackIcon = Icons.Default.Person,
                                    iconSize = 64.dp
                                )

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "ИСПОЛНИТЕЛЬ",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = currentArtist.name,
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "${currentArtist.albumCount} альбомов",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))

                                    IconButton(
                                        onClick = { toggleArtistFavorite() },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (currentArtist.isStarred) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                            contentDescription = if (currentArtist.isStarred) "Удалить из избранного" else "В избранное",
                                            tint = if (currentArtist.isStarred) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                when {
                                    popularTracksLoading -> {
                                        Text(
                                            text = "Популярные треки",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
                                        )
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                    }
                                    popularTracksError != null -> {
                                        Text(
                                            text = "Популярные треки",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
                                        )
                                        Column {
                                            Text(
                                                text = popularTracksError ?: "Ошибка загрузки",
                                                color = MaterialTheme.colorScheme.error,
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            Button(onClick = { loadPopularTracks() }) { Text("Повторить") }
                                        }
                                    }
                                    popularTracks.isNullOrEmpty() -> {
                                        Text(
                                            text = "Популярные треки",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
                                        )
                                        Text(
                                            text = "Пока нет популярных треков",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    else -> {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        TracksSection(
                                            tracks = popularTracks.orEmpty(),
                                            currentTrack = currentTrack,
                                            playerState = playerState,
                                            page = popularTracksPage,
                                            onPageChange = { popularTracksPage = it },
                                            onTrackClick = { track ->
                                                player.setQueue(
                                                    tracks = popularTracks.orEmpty(),
                                                    currentTrack = track,
                                                    autoPlay = true
                                                )
                                            },
                                            title = "Популярные треки"
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                text = "Дискография",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(top = 16.dp)
                            )
                        }

                        items(
                            items = albumRows,
                            key = { albums -> albums.first().id }
                        ) { albums ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(AlbumCardSpacing)
                            ) {
                                albums.forEach { album ->
                                    AlbumCard(
                                        album = album,
                                        showReleaseDetails = true,
                                        onClick = { onAlbumClick(album) },
                                        cardWidth = albumCardWidth,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
