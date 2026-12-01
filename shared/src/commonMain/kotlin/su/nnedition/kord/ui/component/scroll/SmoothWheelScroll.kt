package su.nnedition.kord.ui.component.scroll

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.ui.Modifier

/** Smooths discrete desktop wheel input while retaining native touch and trackpad scrolling. */
expect fun Modifier.smoothWheelScroll(state: ScrollableState): Modifier
