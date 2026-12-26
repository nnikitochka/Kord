package su.nnedition.kord.ui.component

import androidx.compose.ui.text.LinkAnnotation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import su.nnedition.kord.data.model.Track

class ArtistLinksTest {
    @Test
    fun eachNameOpensItsPerformerEvenWhenAlbumOwnerDiffers() {
        val track = Track(
            id = "7", title = "Song", artist = "Lead",
            artists = listOf("Lead", "Guest; A", "No link"),
            artistIds = listOf("0", "8", null), albumArtistId = "31",
        )
        val opened = mutableListOf<String>()
        val text = artistLinks(track) { opened.add(it) }
        assertEquals("Lead, Guest; A, No link", text.text)
        val links = text.getLinkAnnotations(0, text.length)
        assertEquals(listOf("Lead", "Guest; A"), links.map { text.text.substring(it.start, it.end) })
        links.forEach { link ->
            val action = link.item as LinkAnnotation.Clickable
            action.linkInteractionListener!!.onClick(action)
        }
        assertEquals(listOf("0", "8"), opened)
    }

    @Test
    fun missingIdsLeavePlainText() {
        val track = Track(id = "7", title = "Song", artist = "Lead, Guest", albumArtistId = "31")
        val text = artistLinks(track) { error("Unexpected navigation") }
        assertEquals(track.artist, text.text)
        assertTrue(text.getLinkAnnotations(0, text.length).isEmpty())
    }
}
