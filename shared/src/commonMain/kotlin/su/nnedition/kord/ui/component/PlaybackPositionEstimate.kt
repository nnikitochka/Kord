package su.nnedition.kord.ui.component

/** Bounds UI-only clock extrapolation when VLC stops reporting position updates. */
internal object PlaybackPositionEstimate {
    const val MAX_SILENCE_MS = 2_500L

    fun targetMs(anchorMs: Long, elapsedMs: Long, durationMs: Long): Long {
        val extrapolated = anchorMs.coerceAtLeast(0L) + elapsedMs.coerceIn(0L, MAX_SILENCE_MS)
        return extrapolated.coerceIn(0L, durationMs.coerceAtLeast(1L))
    }
}
