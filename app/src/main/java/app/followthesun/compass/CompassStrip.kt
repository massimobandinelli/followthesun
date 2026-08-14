package app.followthesun.compass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.followthesun.solar.wrap180
import app.followthesun.ui.theme.Archivo
import app.followthesun.ui.theme.FtsColors

private val CARDINALS = mapOf(
    0 to "N", 45 to "NE", 90 to "E", 135 to "SE",
    180 to "S", 225 to "SW", 270 to "W", 315 to "NW"
)

private const val STRIP_HEIGHT_DP = 34
private const val BORDER_HEIGHT_DP = 2

// Until the real camera FOV is known (first frame or two, before CameraX
// reports it) — same fallback the sun-path projection uses.
private const val FALLBACK_FIELD_OF_VIEW_DEG = 70f

/** Top-edge tick strip, driven by the live compass heading. [fovDeg] must match the value SunPathOverlay projects with. */
@Composable
fun CompassStrip(
    headingDeg: Float,
    hasSignal: Boolean,
    fovDeg: Float = FALLBACK_FIELD_OF_VIEW_DEG,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val tickColor = FtsColors.Ground.copy(alpha = 0.7f)
    val backgroundColor = FtsColors.Ink.copy(alpha = 0.72f)

    val labelStyle = TextStyle(
        color = FtsColors.Ground,
        fontFamily = Archivo,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        letterSpacing = 1.sp
    )
    val statusStyle = TextStyle(
        color = FtsColors.MutedOnDark,
        fontFamily = Archivo,
        fontWeight = FontWeight.SemiBold,
        fontSize = 8.sp,
        letterSpacing = 0.8.sp
    )

    Canvas(
        modifier
            .fillMaxWidth()
            .height((STRIP_HEIGHT_DP + BORDER_HEIGHT_DP).dp)
    ) {
        val stripHeightPx = STRIP_HEIGHT_DP.dp.toPx()
        drawRect(color = backgroundColor, size = size.copy(height = stripHeightPx))

        val widthPx = size.width
        val k = widthPx / fovDeg
        var a = 0
        while (a < 360) {
            val dx = wrap180(a - headingDeg) * k + widthPx / 2f
            if (dx in 8f..(widthPx - 8f)) {
                val isCardinal = CARDINALS.containsKey(a)
                val tickHeightPx = (if (isCardinal) 12 else 7).dp.toPx()
                drawLine(
                    color = tickColor,
                    start = Offset(dx, 0f),
                    end = Offset(dx, tickHeightPx),
                    strokeWidth = 1.dp.toPx()
                )

                val label = CARDINALS[a] ?: "$a°"
                val measured = textMeasurer.measure(label, labelStyle)
                drawText(
                    textMeasurer,
                    label,
                    topLeft = Offset(dx - measured.size.width / 2f, 16.dp.toPx()),
                    style = labelStyle
                )
            }
            a += 15
        }

        if (hasSignal) {
            val label = "COMPASS LIVE"
            val measured = textMeasurer.measure(label, statusStyle)
            drawText(
                textMeasurer,
                label,
                topLeft = Offset(widthPx - 6.dp.toPx() - measured.size.width, 3.dp.toPx()),
                style = statusStyle
            )
        }

        // 2px accent rule flush with the bottom edge.
        drawRect(
            color = FtsColors.Accent,
            topLeft = Offset(0f, stripHeightPx),
            size = size.copy(height = BORDER_HEIGHT_DP.dp.toPx())
        )
    }
}
