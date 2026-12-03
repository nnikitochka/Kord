package su.nnedition.kord.ui.component

import kotlin.test.Test
import kotlin.test.assertEquals

class PlaybackPositionEstimateTest {
    @Test
    fun extrapolationStopsAfterVlcPositionUpdatesGoSilent() {
        assertEquals(12_500L, PlaybackPositionEstimate.targetMs(10_000L, 30_000L, 60_000L))
        assertEquals(12_500L, PlaybackPositionEstimate.targetMs(10_000L, 2_500L, 60_000L))
    }

    @Test
    fun extrapolationDoesNotExceedTrackDuration() {
        assertEquals(11_000L, PlaybackPositionEstimate.targetMs(10_000L, 2_500L, 11_000L))
    }
}
