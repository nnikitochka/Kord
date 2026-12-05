package su.nnedition.kord.ui.component.scroll.bar

data class ScrollbarMetrics(
    val itemCount: Int,
    val averageItemHeight: Float,
    val contentHeight: Float,
    val maxScroll: Float,
    val scrollOffset: Float,
)