package app.followthesun.share

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import app.followthesun.ui.theme.FtsColors

/** Top-right share button — 40×40, ink fill, Lucide "share-2" glyph. Opens the system share sheet. */
@Composable
fun ShareButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(40.dp)
            .background(FtsColors.Ink)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        ShareGlyph(color = FtsColors.Ground)
    }
}

/** Lucide "share-2": three nodes, two connecting lines — coordinates ported from the design's SVG (24×24 viewBox). */
@Composable
private fun ShareGlyph(color: Color) {
    Canvas(Modifier.size(20.dp)) {
        val scale = size.width / 24f
        val strokeWidthPx = 2f * scale
        fun p(x: Float, y: Float) = Offset(x * scale, y * scale)

        drawCircle(color, radius = 3f * scale, center = p(18f, 5f), style = Stroke(strokeWidthPx))
        drawCircle(color, radius = 3f * scale, center = p(6f, 12f), style = Stroke(strokeWidthPx))
        drawCircle(color, radius = 3f * scale, center = p(18f, 19f), style = Stroke(strokeWidthPx))
        drawLine(color, p(8.6f, 10.5f), p(15.4f, 6.5f), strokeWidth = strokeWidthPx, cap = StrokeCap.Square)
        drawLine(color, p(8.6f, 13.5f), p(15.4f, 17.5f), strokeWidth = strokeWidthPx, cap = StrokeCap.Square)
    }
}
