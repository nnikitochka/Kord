package su.nnedition.kord.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import su.nnedition.kord.onHover

class HoverUnderlineState {
    internal var textLayout by mutableStateOf<TextLayoutResult?>(null)

    fun onTextLayout(layout: TextLayoutResult) {
        textLayout = layout
    }
}

@Composable
fun rememberHoverUnderlineState(): HoverUnderlineState = remember { HoverUnderlineState() }

/** Underlines a single-line Text, leaving a gap around its glyphs. */
fun Modifier.hoverUnderline(
    state: HoverUnderlineState,
    enabled: Boolean = true,
    color: Color = Color.White,
): Modifier = composed {
    var hovered by remember { mutableStateOf(false) }
    val underlineAlpha by animateFloatAsState(
        targetValue = if (hovered && enabled) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
    )

    this.onHover(
        onEnter = { hovered = true },
        onExit = { hovered = false },
    ).drawWithContent {
        state.textLayout?.let { layout ->
            if (underlineAlpha > 0f && layout.lineCount > 0) {
                // Isolate the underline so clearing glyphs never affects the background.
                drawContext.canvas.saveLayer(Rect(Offset.Zero, size), Paint())
                val y = layout.getLineBaseline(0) + 2.dp.toPx()
                drawLine(
                    color = color.copy(alpha = color.alpha * underlineAlpha),
                    start = Offset(layout.getLineLeft(0), y),
                    end = Offset(layout.getLineRight(0), y),
                    strokeWidth = 1.dp.toPx(),
                )
                // Clear both the glyphs and a small margin around their contours.
                drawText(layout, color = Color.White, blendMode = BlendMode.Clear)
                drawText(
                    layout,
                    color = Color.White,
                    drawStyle = Stroke(width = 2.dp.toPx()),
                    blendMode = BlendMode.Clear,
                )
                drawContext.canvas.restore()
            }
        }
        drawContent()
    }
}
