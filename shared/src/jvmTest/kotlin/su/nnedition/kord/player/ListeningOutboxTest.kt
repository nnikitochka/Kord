package su.nnedition.kord.player

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import su.nnedition.kord.data.remote.ListeningSegmentEvent

class ListeningOutboxTest {
    @Test
    fun identityAllowsNormalizedServerUrlButNeverAnotherAccountOrServer() {
        val identity = ListeningSessionIdentity("https://music.example", "alice")

        assertTrue(identity.matches("https://music.example/", "alice"))
        assertFalse(identity.matches("https://music.example", "bob"))
        assertFalse(identity.matches("https://other.example", "alice"))
    }

    @Test
    fun offlineOutboxRoundTripsRegistrationsAndCompletedSegments() {
        val outbox = ListeningOutbox(
            sessions = mutableListOf(
                ListeningSessionRegistration("https://music.example", "alice", "session-1", 42),
            ),
            events = mutableListOf(
                ListeningQueuedSegment(
                    "https://music.example",
                    "alice",
                    ListeningSegmentEvent("event-1", "session-1", 42, 1_000, 6_000),
                ),
            ),
        )

        val restored = Json.decodeFromString<ListeningOutbox>(Json.encodeToString(outbox))

        assertEquals(outbox, restored)
    }
}
