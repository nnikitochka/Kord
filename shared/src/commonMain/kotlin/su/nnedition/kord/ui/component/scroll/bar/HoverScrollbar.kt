package su.nnedition.kord.ui.component.scroll.bar

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
internal fun HoverScrollbar(listState: LazyListState, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    var dragging by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val thumbAlpha by animateFloatAsState(
        targetValue = if ((hovered || dragging || listState.isScrollInProgress) && listState.layoutInfo.totalItemsCount > 0) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "scrollbarAlpha",
    )

    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(16.dp)
            .hoverable(interactionSource)
            .drawWithContent {
                drawContent()
                val metrics = listState.scrollbarMetrics(size.height)
                if (thumbAlpha > 0f && metrics.maxScroll > 0f) {
                    val thumbHeight = (size.height * size.height / metrics.contentHeight)
                        .coerceAtLeast(28.dp.toPx())
                        .coerceAtMost(size.height)
                    val thumbTop = (size.height - thumbHeight) * metrics.scrollOffset / metrics.maxScroll
                    drawRoundRect(
                        color = Color(0x887F8793).copy(alpha = thumbAlpha),
                        topLeft = Offset(size.width - 5.dp.toPx(), thumbTop),
                        size = Size(4.dp.toPx(), thumbHeight),
                        cornerRadius = CornerRadius(2.dp.toPx()),
                    )
                }
            }
            .pointerInput(listState) {
                detectDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                ) { change, dragAmount ->
                    val metrics = listState.scrollbarMetrics(size.height.toFloat())
                    if (metrics.itemCount == 0 || metrics.maxScroll <= 0f) {
                        change.consume()
                        return@detectDragGestures
                    }
                    val thumbHeight = (size.height * size.height / metrics.contentHeight)
                        .coerceAtLeast(28.dp.toPx())
                        .coerceAtMost(size.height.toFloat())
                    val travel = (size.height.toFloat() - thumbHeight).coerceAtLeast(1f)
                    val scrollDelta = dragAmount.y * metrics.maxScroll / travel
                    val targetOffset = (metrics.scrollOffset + scrollDelta).coerceIn(0f, metrics.maxScroll)
                    val itemIndex = (targetOffset / metrics.averageItemHeight)
                        .toInt()
                        .coerceIn(0, (metrics.itemCount - 1).coerceAtLeast(0))
                    val itemOffset = (targetOffset - itemIndex * metrics.averageItemHeight)
                        .toInt()
                        .coerceAtLeast(0)
                    scope.launch { listState.scrollToItem(itemIndex, itemOffset) }
                    change.consume()
                }
            },
    )
}


@Composable
internal fun HoverScrollbar(scrollState: ScrollState, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    var dragging by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val thumbAlpha by animateFloatAsState(
        targetValue = if ((hovered || dragging || scrollState.isScrollInProgress) && scrollState.maxValue > 0) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "scrollbarAlpha",
    )

    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(16.dp)
            .hoverable(interactionSource)
            .drawWithContent {
                drawContent()
                if (thumbAlpha > 0f && scrollState.maxValue > 0) {
                    val thumbHeight = (size.height * size.height / (size.height + scrollState.maxValue))
                        .coerceAtLeast(28.dp.toPx())
                        .coerceAtMost(size.height)
                    val thumbTop = (size.height - thumbHeight) * scrollState.value / scrollState.maxValue
                    drawRoundRect(
                        color = Color(0x887F8793).copy(alpha = thumbAlpha),
                        topLeft = Offset(size.width - 5.dp.toPx(), thumbTop),
                        size = Size(4.dp.toPx(), thumbHeight),
                        cornerRadius = CornerRadius(2.dp.toPx()),
                    )
                }
            }
            .pointerInput(scrollState) {
                detectDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                ) { change, dragAmount ->
                    val viewportHeight = size.height.toFloat()
                    val thumbHeight = (viewportHeight * viewportHeight / (viewportHeight + scrollState.maxValue))
                        .coerceAtLeast(28.dp.toPx())
                        .coerceAtMost(viewportHeight)
                    val travel = (size.height.toFloat() - thumbHeight).coerceAtLeast(1f)
                    val scrollDelta = dragAmount.y * scrollState.maxValue / travel
                    scope.launch {
                        scrollState.scrollTo((scrollState.value + scrollDelta).toInt())
                    }
                    change.consume()
                }
            },
    )
}
