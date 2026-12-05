package su.nnedition.kord

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
actual fun rememberArtworkFilePicker(
    onSelected: (SelectedArtworkFile) -> Unit,
    onError: (String) -> Unit,
): () -> Unit = remember(onSelected, onError) {
    { onError("Выбор обложки из локального файла пока доступен в приложениях Android и Desktop") }
}
