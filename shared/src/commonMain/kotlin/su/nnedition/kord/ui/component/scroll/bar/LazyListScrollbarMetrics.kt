package su.nnedition.kord.ui.component.scroll.bar

import androidx.compose.foundation.lazy.LazyListState

fun LazyListState.scrollbarMetrics(viewportHeight: Float): ScrollbarMetrics {
    val layout = layoutInfo
    val visibleItems = layout.visibleItemsInfo
    val averageItemHeight = visibleItems
        .map { it.size.toFloat() }
        .average()
        .toFloat()
        .takeIf { it.isFinite() && it > 0f }
        ?: viewportHeight.coerceAtLeast(1f)
    val contentHeight = (averageItemHeight * layout.totalItemsCount).coerceAtLeast(viewportHeight)
    val maxScroll = (contentHeight - viewportHeight).coerceAtLeast(0f)
    val scrollOffset = (firstVisibleItemIndex * averageItemHeight + firstVisibleItemScrollOffset)
        .coerceIn(0f, maxScroll)
    return ScrollbarMetrics(
        itemCount = layout.totalItemsCount,
        averageItemHeight = averageItemHeight,
        contentHeight = contentHeight,
        maxScroll = maxScroll,
        scrollOffset = scrollOffset,
    )
}