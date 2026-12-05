package su.nnedition.kord

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import web.dom.document
import web.html.HtmlTagName

private external class FileReader {
    var onload: ((dynamic) -> Unit)?
    var onerror: ((dynamic) -> Unit)?
    val result: dynamic
    fun readAsArrayBuffer(blob: dynamic)
}

private external class Uint8Array(buffer: dynamic) {
    val length: Int
    operator fun get(index: Int): Int
}

@Composable
actual fun rememberArtworkFilePicker(
    onSelected: (SelectedArtworkFile) -> Unit,
    onError: (String) -> Unit,
): () -> Unit = remember(onSelected, onError) {
    {
        val input = document.createElement(HtmlTagName.input)
        input.asDynamic().type = "file"
        input.accept = "image/jpeg,image/png,image/gif"
        input.asDynamic().onchange = { _: dynamic ->
            val file = input.files?.item(0)
            if (file != null) {
                val type = file.type
                if (type !in setOf("image/jpeg", "image/png", "image/gif")) {
                    onError("Выберите файл JPEG, PNG или GIF")
                } else {
                    val reader = FileReader()
                    reader.onload = {
                        runCatching {
                            val data = Uint8Array(reader.result)
                            val bytes = ByteArray(data.length) { index -> data[index].toByte() }
                            onSelected(SelectedArtworkFile(bytes, type, file.name))
                        }.onFailure { onError(it.message ?: "Не удалось прочитать файл") }
                    }
                    reader.onerror = { onError("Не удалось прочитать выбранный файл") }
                    reader.readAsArrayBuffer(file)
                }
            }
        }
        input.click()
    }
}
