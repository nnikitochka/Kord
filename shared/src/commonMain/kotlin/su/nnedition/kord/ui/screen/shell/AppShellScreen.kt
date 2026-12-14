package su.nnedition.kord.ui.screen.shell

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.serialization.json.Json
import androidx.navigation.toRoute
import kord.shared.generated.resources.Res
import kord.shared.generated.resources.app_shell_background
import kord.shared.generated.resources.app_shell_background_blurred
import org.jetbrains.compose.resources.painterResource
import su.nnedition.kord.player.PlayerManager
import su.nnedition.kord.service.AuthService
import su.nnedition.kord.ui.component.MiniPlayer
import su.nnedition.kord.ui.navigation.AdminFoldersRoute
import su.nnedition.kord.ui.navigation.AdminMetadataIssuesRoute
import su.nnedition.kord.ui.navigation.AdminMetadataIssueDetailRoute
import su.nnedition.kord.ui.navigation.AdminServerRoute
import su.nnedition.kord.ui.navigation.AdminEventJournalRoute
import su.nnedition.kord.ui.navigation.AdminUsersRoute
import su.nnedition.kord.ui.navigation.AlbumDetailRoute
import su.nnedition.kord.ui.navigation.ArtistDetailRoute
import su.nnedition.kord.ui.navigation.CollectionsRoute
import su.nnedition.kord.ui.navigation.HomeRoute
import su.nnedition.kord.ui.navigation.LocalNavController
import su.nnedition.kord.ui.navigation.PlatformRouter
import su.nnedition.kord.ui.navigation.PlaylistDetailRoute
import su.nnedition.kord.ui.navigation.PlaylistsRoute
import su.nnedition.kord.ui.navigation.SearchRoute
import su.nnedition.kord.ui.navigation.SettingsRoute
import su.nnedition.kord.ui.screen.admin.page.folder.AdminFoldersPage
import su.nnedition.kord.ui.screen.admin.page.meta.issue.AdminMetadataIssuesPage
import su.nnedition.kord.ui.screen.admin.page.meta.issue.AdminMetadataIssueDetailPage
import su.nnedition.kord.ui.screen.admin.page.AdminServerPage
import su.nnedition.kord.ui.screen.admin.page.AdminEventJournalPage
import su.nnedition.kord.ui.screen.admin.page.AdminUsersPage
import su.nnedition.kord.ui.screen.common.NavIconButton
import su.nnedition.kord.ui.screen.common.settings.SettingsPage
import su.nnedition.kord.ui.screen.main.page.CollectionsPage
import su.nnedition.kord.ui.screen.main.page.home.HomePage
import su.nnedition.kord.ui.screen.main.page.detail.AlbumDetailsPage
import su.nnedition.kord.ui.screen.main.page.detail.ArtistDetailsPage
import su.nnedition.kord.ui.screen.main.page.detail.playlist.PlaylistDetailPage
import su.nnedition.kord.ui.screen.main.page.playlist.PlaylistsPage
import su.nnedition.kord.ui.screen.main.page.search.SearchPage

@Composable
fun AppShellScreen(
    navController: NavHostController = rememberNavController()
) {
    LaunchedEffect(navController) {
        PlatformRouter.bindNavController(navController)
        if (PlayerManager.instance.currentTrack.value == null) {
            PlayerManager.restoreQueue()
        }
    }

    val currentSession by AuthService.default.currentSession.collectAsState()
    val isAdmin = currentSession?.isAdmin == true

    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = currentBackStackEntry?.destination

    val isInAdmin = currentDestination?.hasRoute<AdminUsersRoute>() == true ||
            currentDestination?.hasRoute<AdminFoldersRoute>() == true ||
            currentDestination?.hasRoute<AdminMetadataIssuesRoute>() == true ||
            currentDestination?.hasRoute<AdminMetadataIssueDetailRoute>() == true ||
            currentDestination?.hasRoute<AdminServerRoute>() == true
            || currentDestination?.hasRoute<AdminEventJournalRoute>() == true

    var sidebarBounds by remember { mutableStateOf<Rect?>(null) }
    var pageBounds by remember { mutableStateOf<Rect?>(null) }
    var miniPlayerBounds by remember { mutableStateOf<Rect?>(null) }
    var shellOrigin by remember { mutableStateOf(Offset.Zero) }

    CompositionLocalProvider(LocalNavController provides navController) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coordinates ->
                    val origin = coordinates.positionInRoot()
                    if (origin != shellOrigin) shellOrigin = origin
                }
        ) {
            Image(
                painter = painterResource(Res.drawable.app_shell_background),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds
            )
            val blurredPanelBounds = listOfNotNull(
                sidebarBounds?.let { it to 12.dp },
                pageBounds?.let { it to 12.dp },
                miniPlayerBounds?.let { it to 14.dp },
            )
            Image(
                painter = painterResource(Res.drawable.app_shell_background_blurred),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        if (blurredPanelBounds.isNotEmpty()) {
                            val panelPath = Path().apply {
                                blurredPanelBounds.forEach { (bounds, radiusDp) ->
                                    val radius = radiusDp.toPx()
                                    addRoundRect(RoundRect(bounds, CornerRadius(radius, radius)))
                                }
                            }
                            clipPath(panelPath) { this@drawWithContent.drawContent() }
                        }
                    },
                contentScale = ContentScale.FillBounds
            )
            Row(
                modifier = Modifier
                    .fillMaxSize()
//                    .background(
//                        color = Color(0xFF000000)
//                    )
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Sidebar
                Card(
                    modifier = Modifier
                        .fillMaxHeight()
                        .onGloballyPositioned { sidebarBounds = it.boundsInShell(shellOrigin) },
                    colors = CardDefaults.cardColors()
                        .copy(containerColor = Color(0xB3121212)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (isInAdmin) {
                            NavIconButton(
                                icon = Icons.Default.People,
                                contentDescription = "Пользователи",
                                isSelected = currentDestination.hasRoute<AdminUsersRoute>(),
                                onClick = {
                                    navController.navigate(AdminUsersRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                            NavIconButton(
                                icon = Icons.Default.Folder,
                                contentDescription = "Папки",
                                isSelected = currentDestination.hasRoute<AdminFoldersRoute>(),
                                onClick = {
                                    navController.navigate(AdminFoldersRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                            NavIconButton(
                                icon = AdminMetadataIssuesPage.icon,
                                contentDescription = AdminMetadataIssuesPage.title,
                                isSelected = currentDestination.hasRoute<AdminMetadataIssuesRoute>() ||
                                        currentDestination.hasRoute<AdminMetadataIssueDetailRoute>(),
                                onClick = {
                                    navController.navigate(AdminMetadataIssuesRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                            NavIconButton(
                                icon = Icons.Default.Dns,
                                contentDescription = "Сервер",
                                isSelected = currentDestination.hasRoute<AdminServerRoute>(),
                                onClick = {
                                    navController.navigate(AdminServerRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                            NavIconButton(
                                icon = AdminEventJournalPage.icon,
                                contentDescription = AdminEventJournalPage.title,
                                isSelected = currentDestination.hasRoute<AdminEventJournalRoute>(),
                                onClick = {
                                    navController.navigate(AdminEventJournalRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )

                            Spacer(modifier = Modifier.weight(1f))

                            NavIconButton(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Назад в плеер",
                                isSelected = false,
                                onClick = {
                                    navController.navigate(HomeRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                                        launchSingleTop = true
                                    }
                                }
                            )
                        } else {
                            NavIconButton(
                                icon = Icons.Default.Home,
                                contentDescription = "Главная",
                                isSelected = currentDestination?.hasRoute<HomeRoute>() == true,
                                onClick = {
                                    navController.navigate(HomeRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                            NavIconButton(
                                icon = Icons.Default.Search,
                                contentDescription = "Поиск",
                                isSelected = currentDestination?.hasRoute<SearchRoute>() == true,
                                onClick = {
                                    navController.navigate(SearchRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                            NavIconButton(
                                icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                                contentDescription = "Плейлисты",
                                isSelected = currentDestination?.hasRoute<PlaylistsRoute>() == true || currentDestination?.hasRoute<PlaylistDetailRoute>() == true,
                                onClick = {
                                    if (currentDestination?.hasRoute<PlaylistDetailRoute>() == true) {
                                        navController.popBackStack()
                                    } else {
                                        navController.navigate(PlaylistsRoute) {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                }
                            )
                            NavIconButton(
                                icon = Icons.Default.LibraryMusic,
                                contentDescription = "Коллекции",
                                isSelected = currentDestination?.hasRoute<CollectionsRoute>() == true,
                                onClick = {
                                    navController.navigate(CollectionsRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )

                            Spacer(modifier = Modifier.weight(1f))

                            if (isAdmin) {
                                NavIconButton(
                                    icon = Icons.Default.AdminPanelSettings,
                                    contentDescription = "Панель администратора",
                                    isSelected = false,
                                    onClick = {
                                        navController.navigate(AdminUsersRoute) {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }

                            NavIconButton(
                                icon = Icons.Default.Settings,
                                contentDescription = "Настройки",
                                isSelected = currentDestination?.hasRoute<SettingsRoute>() == true,
                                onClick = {
                                    navController.navigate(SettingsRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                        }
                    }
                }

                // Main Content Area & Docked Player
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .onGloballyPositioned { pageBounds = it.boundsInShell(shellOrigin) },
                        colors = CardDefaults.cardColors().copy(containerColor = Color(0xB3121212)),
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = HomeRoute,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable<HomeRoute> {
                                HomePage.Content(modifier = Modifier.fillMaxSize())
                            }
                            composable<SearchRoute> {
                                SearchPage.Content(modifier = Modifier.fillMaxSize())
                            }
                            composable<PlaylistsRoute> {
                                PlaylistsPage.Content(modifier = Modifier.fillMaxSize())
                            }
                            composable<PlaylistDetailRoute> { backStackEntry ->
                                val route = backStackEntry.toRoute<PlaylistDetailRoute>()
                                PlaylistDetailPage(
                                    playlistId = route.playlistId,
                                    onBack = { navController.popBackStack() },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            composable<CollectionsRoute> {
                                CollectionsPage.Content(modifier = Modifier.fillMaxSize())
                            }
                            composable<AlbumDetailRoute> { backStackEntry ->
                                val route = backStackEntry.toRoute<AlbumDetailRoute>()
                                AlbumDetailsPage(
                                    albumId = route.albumId,
                                    onBack = { navController.popBackStack() },
                                    onArtistClick = { artistId ->
                                        navController.navigate(ArtistDetailRoute(artistId))
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            composable<ArtistDetailRoute> { backStackEntry ->
                                val route = backStackEntry.toRoute<ArtistDetailRoute>()
                                ArtistDetailsPage(
                                    artistId = route.artistId,
                                    onBack = { navController.popBackStack() },
                                    onAlbumClick = { album ->
                                        navController.navigate(AlbumDetailRoute(album.id))
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            composable<SettingsRoute> {
                                SettingsPage.Content(modifier = Modifier.fillMaxSize())
                            }
                            composable<AdminUsersRoute> {
                                AdminUsersPage.Content(modifier = Modifier.fillMaxSize())
                            }
                            composable<AdminFoldersRoute> {
                                AdminFoldersPage.Content(modifier = Modifier.fillMaxSize())
                            }
                            composable<AdminMetadataIssuesRoute> {
                                AdminMetadataIssuesPage.Content(modifier = Modifier.fillMaxSize())
                            }
                            composable<AdminMetadataIssueDetailRoute> { backStackEntry ->
                                val route = backStackEntry.toRoute<AdminMetadataIssueDetailRoute>()
                                AdminMetadataIssueDetailPage(
                                    issue = Json.decodeFromString(route.serializedIssue),
                                    onBack = { navController.popBackStack() },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            composable<AdminServerRoute> {
                                AdminServerPage.Content(modifier = Modifier.fillMaxSize())
                            }
                            composable<AdminEventJournalRoute> {
                                AdminEventJournalPage.Content(modifier = Modifier.fillMaxSize())
                            }
                        }
                    }

                    MiniPlayer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { miniPlayerBounds = it.boundsInShell(shellOrigin) }
                    )
                }
            }
        }
    }
}

private fun LayoutCoordinates.boundsInShell(shellOrigin: Offset): Rect {
    val bounds = boundsInRoot()
    return Rect(
        left = bounds.left - shellOrigin.x,
        top = bounds.top - shellOrigin.y,
        right = bounds.right - shellOrigin.x,
        bottom = bounds.bottom - shellOrigin.y,
    )
}
