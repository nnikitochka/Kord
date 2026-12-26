package su.nnedition.kord.ui.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import su.nnedition.kord.data.model.Track

internal fun artistLinks(track: Track?, navigate: ((String) -> Unit)?): AnnotatedString = buildAnnotatedString {
    if (track == null || navigate == null || track.displayArtists.isEmpty()) {
        append(track?.displayArtist ?: "Выберите трек")
        return@buildAnnotatedString
    }
    track.displayArtists.forEachIndexed { index, name ->
        if (index > 0) append(", ")
        val id = track.artistIds.getOrNull(index) ?: track.artistId?.takeIf { index == 0 }
        if (id.isNullOrBlank()) {
            append(name)
        } else {
            val link = LinkAnnotation.Clickable(
                tag = id,
                styles = TextLinkStyles(hoveredStyle = SpanStyle(color = Color.White)),
                linkInteractionListener = { navigate(id) },
            )
            withLink(link) { append(name) }
        }
    }
}
