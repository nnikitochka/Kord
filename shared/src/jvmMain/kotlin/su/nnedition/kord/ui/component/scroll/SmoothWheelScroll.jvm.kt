package su.nnedition.kord.ui.component.scroll

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.awtEventOrNull
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import java.awt.event.MouseWheelEvent
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

actual fun Modifier.smoothWheelScroll(state: ScrollableState): Modifier =
    pointerInput(state) {
        coroutineScope {
            val animationScope = this
            var animation: Job? = null
            var remaining = 0f
            var velocity = 0f
            var generation = 0
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type == PointerEventType.Press) {
                        generation++
                        animation?.cancel()
                        remaining = 0f
                        velocity = 0f
                        continue
                    }
                    if (event.type != PointerEventType.Scroll ||
                        event.changes.any { it.isConsumed }
                    ) continue
                    val wheel = event.awtEventOrNull as? MouseWheelEvent ?: continue
                    // Keep high resolution trackpad/free wheel input on the native path.
                    if (abs(wheel.preciseWheelRotation - wheel.wheelRotation) > 0.001 ||
                        wheel.isShiftDown
                    ) continue
                    val delta = event.changes.sumOf { it.scrollDelta.y.toDouble() }.toFloat()
                    val horizontal = event.changes.sumOf { it.scrollDelta.x.toDouble() }.toFloat()
                    if (delta == 0f || abs(horizontal) > abs(delta)) continue
                    if (delta > 0f && !state.canScrollForward ||
                        delta < 0f && !state.canScrollBackward
                    ) continue
                    val step = if (wheel.scrollType == MouseWheelEvent.WHEEL_BLOCK_SCROLL) {
                        size.height.toFloat()
                    } else {
                        48.dp.toPx() * wheel.scrollAmount / 3f
                    }
                    if (remaining * delta < 0f) {
                        remaining = 0f
                        velocity = 0f
                    }
                    remaining += delta * step
                    generation++
                    val currentGeneration = generation
                    animation?.cancel()
                    event.changes.forEach { it.consume() }
                    animation = animationScope.launch {
                        try {
                            state.scroll(MutatePriority.UserInput) {
                                var previous = 0f
                                AnimationState(
                                    initialValue = 0f,
                                    initialVelocity = velocity,
                                ).animateTo(
                                    targetValue = remaining,
                                    animationSpec = spring(
                                        dampingRatio = 1f,
                                        stiffness = 700f,
                                        visibilityThreshold = 0.5f,
                                    ),
                                ) {
                                    val requested = value - previous
                                    val consumed = scrollBy(requested)
                                    remaining -= consumed
                                    previous = value
                                    velocity = this.velocity
                                    if (abs(requested - consumed) > 0.5f) cancelAnimation()
                                }
                            }
                        } finally {
                            if (currentGeneration == generation) {
                                remaining = 0f
                                velocity = 0f
                            }
                        }
                    }
                }
            }
        }
    }
