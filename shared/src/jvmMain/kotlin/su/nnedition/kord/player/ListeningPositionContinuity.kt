package su.nnedition.kord.player

/** Rejects position jumps and samples too far apart to prove continuous playback. */
internal object ListeningPositionContinuity {
    const val SAMPLE_MS = 500L
    const val MAX_POSITION_DRIFT_MS = 2_500L

    fun isContinuous(previousMs: Long, nextMs: Long, elapsedMs: Long): Boolean {
        val deltaMs = nextMs - previousMs
        return deltaMs > 0L && deltaMs <= elapsedMs + MAX_POSITION_DRIFT_MS &&
            elapsedMs <= SAMPLE_MS * 8
    }

    fun stopPosition(previousMs: Long, requestedMs: Long, elapsedMs: Long): Long =
        if (isContinuous(previousMs, requestedMs, elapsedMs)) requestedMs else previousMs
}
