package su.nnedition.kord.ui

import androidx.compose.animation.Crossfade
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import co.touchlab.kermit.Logger
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.network.ktor3.KtorNetworkFetcherFactory
import io.ktor.client.HttpClient
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.request.bearerAuth
import io.ktor.http.Url
import su.nnedition.kord.data.remote.KordClient
import su.nnedition.kord.player.PlayerManager
import su.nnedition.kord.service.AuthService
import su.nnedition.kord.ui.navigation.AdminPanelRoute
import su.nnedition.kord.ui.navigation.AppNavigator
import su.nnedition.kord.ui.navigation.MainRoute
import su.nnedition.kord.ui.navigation.ServerSelectRoute
import su.nnedition.kord.ui.screen.admin.AdminPanelScreen
import su.nnedition.kord.ui.screen.main.MainViewScreen
import su.nnedition.kord.ui.screen.shell.AppShellScreen
import su.nnedition.kord.ui.screen.start.ServerSelectScreen

internal val artworkAuthorization = createClientPlugin("ArtworkAuthorization") {
    onRequest { request, _ ->
        val config = KordClient.default.getConfig()
        val token = config.token
        if (token != null && config.baseUrl.isNotBlank()) {
            val base = Url(config.baseUrl)
            val target = request.url.build()
            val apiPath = base.encodedPath.trimEnd('/') + "/api/v1/"
            if (target.protocol == base.protocol && target.host == base.host && target.port == base.port &&
                target.encodedPath.startsWith(apiPath) && target.encodedPath.endsWith("/artwork")
            ) {
                request.bearerAuth(token)
            }
        }
    }
}

private val imageHttpClient by lazy {
    HttpClient {
        followRedirects = false
        install(artworkAuthorization)
    }
}

@Composable
fun KordApp(
    navigator: AppNavigator = remember { AppNavigator.default },
    authService: AuthService = remember { AuthService.default }
) {
    setSingletonImageLoaderFactory { context ->
        ImageLoader.Builder(context)
            .memoryCache(null)
            .diskCache(null)
            .components {
                add(KtorNetworkFetcherFactory(httpClient = { imageHttpClient }))
            }
            .build()
    }

    LaunchedEffect(authService) {
        authService.invalidatedSessions.collect {
            PlayerManager.instance.setQueue(emptyList(), autoPlay = false)
            navigator.replace(ServerSelectRoute)
        }
    }

    LaunchedEffect(Unit) {
        val logger = Logger.withTag("KordApp")
        logger.i { "Инициализация приложения, проверка сохранённой сессии..." }
        val session = authService.restoreSession()
        if (session != null) {
            logger.i { "Найдена сохранённая сессия для '${session.username}'. Переход на MainRoute." }
            navigator.replace(MainRoute)
            PlayerManager.restoreQueue()
            authService.refreshUserRole()
        } else {
            logger.i { "Сессия не найдена, открываем экран авторизации (ServerSelectRoute)." }
        }
    }

    val currentScreen by navigator.currentScreen.collectAsState()

    Crossfade(targetState = currentScreen) { screen ->
        when (screen) {
            ServerSelectRoute -> ServerSelectScreen(
                onLoginSuccess = {
                    navigator.replace(MainRoute)
                    PlayerManager.restoreQueue()
                }
            )
            else -> AppShellScreen()
        }
    }
}
