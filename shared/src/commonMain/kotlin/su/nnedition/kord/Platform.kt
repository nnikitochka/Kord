package su.nnedition.kord

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

interface Platform {
    val name: String
    val device: String? get() = null
    val version: String get() = "1.0.0"
}

expect fun getPlatform(): Platform

@Composable
expect fun Modifier.onHover(onEnter: () -> Unit, onExit: () -> Unit): Modifier

data class SelectedArtworkFile(val bytes: ByteArray, val contentType: String, val name: String)

@Composable
expect fun rememberArtworkFilePicker(
    onSelected: (SelectedArtworkFile) -> Unit,
    onError: (String) -> Unit,
): () -> Unit
