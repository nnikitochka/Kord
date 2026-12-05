package su.nnedition.kord.ui.navigation

import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlin.test.Test
import kotlin.test.assertEquals
import su.nnedition.kord.data.model.MetadataIssue

class AdminMetadataIssueDetailRouteTest {
    @Test
    fun routeUsesSupportedStringArgumentAndRoundTripsAllIssueData() {
        val issue = MetadataIssue(
            trackId = "track/42",
            directoryId = "directory?x=1",
            libraryId = "library",
            relativePath = "albums/Artist/Track #1.flac",
            title = "Track",
            artist = "Artist",
            album = "Album",
            albumArtist = null,
            releaseDate = "2025-03-04",
            issueTypes = listOf("missing_artist", "wrong_album"),
            coverArtUrl = "https://example.test/cover?a=1&b=2",
        )

        val route = AdminMetadataIssueDetailRoute(Json.encodeToString(issue))
        val descriptor = AdminMetadataIssueDetailRoute.serializer().descriptor

        assertEquals(PrimitiveKind.STRING, descriptor.getElementDescriptor(0).kind)
        assertEquals(issue, Json.decodeFromString<MetadataIssue>(route.serializedIssue))
    }
}
