package app.followthesun.controls

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import app.followthesun.ui.theme.FtsColors

/**
 * The time/date slider look from the design: 2px track, accent progress fill,
 * 1px minor ticks, a 4×28dp handle, and an optional fixed centre marker (the
 * date slider's "today" line). Custom-drawn rather than Material3's Slider —
 * the design's exact track/tick/handle geometry doesn't map onto it.
 *
 * Updates immediately on press (not just after a drag), matching the
 * prototype's onPointerDown behaviour.
 */
@Composable
fun DesignSlider(
    progressFraction: Float,
    tickFractions: List<Float>,
    onDrag: (Float) -> Unit,
    modifier: Modifier = Modifier,
    showCenterMarker: Boolean = false
) {
    val trackColor = FtsColors.Ground.copy(alpha = 0.3f)
    val tickColor = FtsColors.Ground.copy(alpha = 0.4f)
    val centerMarkerColor = FtsColors.Ground.copy(alpha = 0.55f)

    Canvas(
        modifier
            .fillMaxWidth()
            .height(38.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    onDrag((down.position.x / size.width).coerceIn(0f, 1f))
                    drag(down.id) { change ->
                        onDrag((change.position.x / size.width).coerceIn(0f, 1f))
                        change.consume()
                    }
                }
            }
    ) {
        val width = size.width
        val handleX = progressFraction * width

        drawRect(color = trackColor, topLeft = Offset(0f, 18.dp.toPx()), size = Size(width, 2.dp.toPx()))
        drawRect(color = FtsColors.Accent, topLeft = Offset(0f, 18.dp.toPx()), size = Size(handleX, 2.dp.toPx()))

        tickFractions.forEach { fraction ->
            val x = fraction * width
            drawRect(
                color = tickColor,
                topLeft = Offset(x - 0.5.dp.toPx(), 11.dp.toPx()),
                size = Size(1.dp.toPx(), 7.dp.toPx())
            )
        }

        if (showCenterMarker) {
            val x = width / 2f
            drawRect(
                color = centerMarkerColor,
                topLeft = Offset(x - 1.dp.toPx(), 8.dp.toPx()),
                size = Size(2.dp.toPx(), 22.dp.toPx())
            )
        }

        drawRect(
            color = FtsColors.Accent,
            topLeft = Offset(handleX - 2.dp.toPx(), 5.dp.toPx()),
            size = Size(4.dp.toPx(), 28.dp.toPx())
        )
    }
}
