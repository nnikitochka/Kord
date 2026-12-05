package su.nnedition.kord

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
actual fun rememberArtworkFilePicker(
    onSelected: (SelectedArtworkFile) -> Unit,
    onError: (String) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            runCatching {
                val type = context.contentResolver.getType(uri) ?: error("Не удалось определить формат изображения")
                require(type in setOf("image/jpeg", "image/png", "image/gif")) { "Выберите файл JPEG, PNG или GIF" }
                val bytes = requireNotNull(context.contentResolver.openInputStream(uri)).use { it.readBytes() }
                SelectedArtworkFile(bytes, type, uri.lastPathSegment ?: "cover")
            }.onSuccess(onSelected).onFailure { onError(it.message ?: "Не удалось прочитать файл") }
        }
    }
    return remember(launcher) { { launcher.launch("image/*") } }
}
