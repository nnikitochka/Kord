package su.nnedition.kord.player

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ListeningPositionContinuityTest {
    @Test
    fun ordinaryPlaybackSamplesAreContinuous() {
        assertTrue(ListeningPositionContinuity.isContinuous(10_000, 10_500, 500))
    }

    @Test
    fun seekForwardAndBackwardStartANewInterval() {
        assertFalse(ListeningPositionContinuity.isContinuous(10_000, 40_000, 500))
        assertFalse(ListeningPositionContinuity.isContinuous(10_000, 2_000, 500))
    }

    @Test
    fun repeatedTrackRestartAtZeroStartsANewInterval() {
        assertFalse(ListeningPositionContinuity.isContinuous(180_000, 0, 500))
    }

    @Test
    fun longSamplingGapDoesNotClaimUnobservedPlayback() {
        assertFalse(ListeningPositionContinuity.isContinuous(10_000, 15_000, 5_000))
    }

    @Test
    fun pauseClosesAtLastObservedPositionWhenPositionWasResetOrJumped() {
        assertEquals(10_000, ListeningPositionContinuity.stopPosition(10_000, 0, 500))
        assertEquals(10_500, ListeningPositionContinuity.stopPosition(10_000, 10_500, 500))
    }
}
