package su.nnedition.kord.ui.component.scroll

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun Modifier.smoothVerticalScroll(state: ScrollState = rememberScrollState()): Modifier =
    smoothWheelScroll(state).verticalScroll(state)
