package su.nnedition.kord.ui.component.scroll

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.ui.Modifier

actual fun Modifier.smoothWheelScroll(state: ScrollableState): Modifier = this
