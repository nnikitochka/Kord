package su.nnedition.kord

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

@Composable
actual fun rememberArtworkFilePicker(
    onSelected: (SelectedArtworkFile) -> Unit,
    onError: (String) -> Unit,
): () -> Unit = remember(onSelected, onError) {
    {
        runCatching {
            val dialog = FileDialog(null as Frame?, "Выберите изображение обложки", FileDialog.LOAD)
            dialog.isVisible = true
            val fileName = dialog.file ?: return@runCatching
            val file = File(dialog.directory, fileName)
            val contentType = when (file.extension.lowercase()) {
                "jpg", "jpeg" -> "image/jpeg"
                "png" -> "image/png"
                "gif" -> "image/gif"
                else -> error("Выберите файл JPEG, PNG или GIF")
            }
            onSelected(SelectedArtworkFile(file.readBytes(), contentType, file.name))
        }.onFailure { onError(it.message ?: "Не удалось прочитать файл") }
    }
}
