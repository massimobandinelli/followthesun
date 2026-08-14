package app.followthesun.sunpath

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.followthesun.solar.ScreenPoint
import app.followthesun.solar.SolarPosition
import app.followthesun.solar.daylight
import app.followthesun.solar.project
import app.followthesun.solar.solarPosition
import app.followthesun.solar.verticalFovDeg
import app.followthesun.time.formatMinutesOfDay
import app.followthesun.ui.theme.Archivo
import app.followthesun.ui.theme.FtsColors
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

private const val SAMPLE_STEP_MIN = 4
private const val SAMPLE_PAD_BEFORE_MIN = 10
private const val SAMPLE_PAD_AFTER_MIN = 6

private data class TimedPosition(val minute: Int, val position: SolarPosition)
private data class ProjectedSample(val minute: Int, val point: ScreenPoint)

/**
 * The sun's track across the sky: polyline, hour ticks, the selected-time
 * marker, and the sunset mark. See README screen 2 ("AR view").
 *
 * [date]/[minutesOfDay] are the selected date and minutes-past-midnight —
 * either the live clock or wherever the time/date sliders are sitting; the
 * caller (CameraScreen) owns that live-vs-manual decision.
 *
 * The astronomy (which only depends on date/lat/lon) is memoized separately
 * from the projection (which depends on the live heading/tilt/fov and must
 * re-run on every compass update), so the compass's ~50Hz cadence doesn't
 * re-run the solar maths on every frame — only the cheap screen projection.
 */
@Composable
fun SunPathOverlay(
    lat: Double,
    lon: Double,
    date: LocalDate,
    minutesOfDay: Int,
    headingDeg: Float,
    tiltDeg: Float,
    fovDeg: Float,
    modifier: Modifier = Modifier
) {
    val zone = remember { ZoneId.systemDefault() }
    val nowMinutes = minutesOfDay

    val dl = remember(date, lat, lon) { daylight(date, zone, lat, lon) }

    fun positionAtMinute(minute: Int): SolarPosition {
        val instant = date.atStartOfDay(zone).plusMinutes(minute.toLong()).toInstant()
        return solarPosition(instant.toEpochMilli(), lat, lon)
    }

    val trackSamples = remember(date, lat, lon) {
        val from = (dl.riseMinutes - SAMPLE_PAD_BEFORE_MIN).toInt()
        val to = (dl.setMinutes + SAMPLE_PAD_AFTER_MIN).toInt()
        buildList {
            var t = from
            while (t <= to) {
                add(TimedPosition(t, positionAtMinute(t)))
                t += SAMPLE_STEP_MIN
            }
        }
    }

    val hourlyPositions = remember(date, lat, lon) {
        val firstHour = ceil(dl.riseMinutes / 60.0).toInt()
        val lastHour = floor(dl.setMinutes / 60.0).toInt()
        (firstHour..lastHour).map { h -> TimedPosition(h * 60, positionAtMinute(h * 60)) }
    }

    val setPosition = remember(date, lat, lon) { positionAtMinute(dl.setMinutes.toInt()) }
    val curPosition = remember(date, minutesOfDay, lat, lon) { positionAtMinute(minutesOfDay) }

    val textMeasurer = rememberTextMeasurer()
    val tickLabelStyle = TextStyle(
        color = FtsColors.Ground,
        fontFamily = Archivo,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp
    )
    val sunsetLabelStyle = TextStyle(
        color = FtsColors.Accent,
        fontFamily = Archivo,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 10.sp,
        letterSpacing = 1.sp
    )
    val sunTimeLabelStyle = TextStyle(
        color = FtsColors.Accent,
        fontFamily = Archivo,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 15.sp,
        letterSpacing = 0.5.sp
    )

    Canvas(modifier.fillMaxSize()) {
        val widthPx = size.width
        val heightPx = size.height
        val kHorizontal = widthPx / fovDeg
        // The screen's vertical FOV is considerably wider than the horizontal
        // one on a portrait phone — reusing kHorizontal here under-scaled
        // vertical movement (see verticalFovDeg's doc).
        val kVertical = heightPx / verticalFovDeg(fovDeg, widthPx, heightPx)
        // Device held level (tilt 0°) puts the horizon at screen centre; tilting
        // the camera up/down slides it down/up, exactly like looking through it.
        val horizonYPx = heightPx / 2f + tiltDeg * kVertical

        fun proj(position: SolarPosition): ScreenPoint =
            project(position, widthPx, kHorizontal, kVertical, headingDeg, horizonYPx)

        val overflowPx = 90.dp.toPx()
        val projectedTrack = trackSamples.mapNotNull { (minute, position) ->
            val point = proj(position)
            if (point.x < -overflowPx || point.x > widthPx + overflowPx) null
            else ProjectedSample(minute, point)
        }

        val sunPoint = proj(curPosition)
        val sunVisible = curPosition.elevationDeg >= 0 && sunPoint.x > 0f && sunPoint.x < widthPx

        drawTrack(projectedTrack, nowMinutes)
        drawHourTicks(
            hourlyPositions, ::proj, textMeasurer, tickLabelStyle,
            horizonYPx, sunVisible, sunPoint, widthPx
        )
        drawSunsetMark(proj(setPosition), horizonYPx, dl.setMinutes.toInt(), widthPx, textMeasurer, sunsetLabelStyle)
        if (sunVisible) drawSunMarker(sunPoint, nowMinutes, textMeasurer, sunTimeLabelStyle)
    }
}

private fun DrawScope.drawTrack(samples: List<ProjectedSample>, nowMinutes: Int) {
    if (samples.size < 2) return
    var run = mutableListOf<ProjectedSample>()
    var runIsFuture: Boolean? = null

    fun flush() {
        if (run.size > 1) {
            val path = Path().apply {
                moveTo(run[0].point.x, run[0].point.y)
                for (i in 1 until run.size) lineTo(run[i].point.x, run[i].point.y)
            }
            if (runIsFuture == true) {
                drawPath(path, color = FtsColors.Accent, style = Stroke(width = 3.dp.toPx()))
            } else {
                drawPath(path, color = FtsColors.Ground.copy(alpha = 0.45f), style = Stroke(width = 2.dp.toPx()))
            }
        }
        run = mutableListOf()
    }

    for (sample in samples) {
        val isFuture = sample.minute > nowMinutes
        if (isFuture != runIsFuture) {
            val last = run.lastOrNull()
            flush()
            if (last != null) run.add(last)
            runIsFuture = isFuture
        }
        run.add(sample)
    }
    flush()
}

private fun DrawScope.drawHourTicks(
    hourlyPositions: List<TimedPosition>,
    proj: (SolarPosition) -> ScreenPoint,
    textMeasurer: TextMeasurer,
    labelStyle: TextStyle,
    horizonYPx: Float,
    sunVisible: Boolean,
    sunPoint: ScreenPoint,
    widthPx: Float
) {
    val leftMargin = 12.dp.toPx()
    val rightMargin = 40.dp.toPx()
    val topMargin = 40.dp.toPx()
    val bottomMargin = 24.dp.toPx()
    val halfTick = 7.dp.toPx()
    val collisionHalfWidth = 62.dp.toPx()
    val collisionHalfHeight = 36.dp.toPx()

    for ((minute, position) in hourlyPositions) {
        val point = proj(position)
        if (point.x < leftMargin || point.x > widthPx - rightMargin) continue
        if (point.y > horizonYPx + bottomMargin || point.y < topMargin) continue
        if (sunVisible && abs(point.x - sunPoint.x) < collisionHalfWidth && abs(point.y - sunPoint.y) < collisionHalfHeight) continue

        drawLine(
            color = FtsColors.Ground,
            start = Offset(point.x, point.y - halfTick),
            end = Offset(point.x, point.y + halfTick),
            strokeWidth = 2.dp.toPx()
        )
        drawText(
            textMeasurer,
            formatMinutesOfDay(minute),
            topLeft = Offset(point.x + 8.dp.toPx(), point.y - 21.dp.toPx()),
            style = labelStyle
        )
    }
}

private fun DrawScope.drawSunsetMark(
    point: ScreenPoint,
    horizonYPx: Float,
    setMinute: Int,
    widthPx: Float,
    textMeasurer: TextMeasurer,
    labelStyle: TextStyle
) {
    if (point.x <= 20.dp.toPx() || point.x >= widthPx - 20.dp.toPx()) return
    drawLine(
        color = FtsColors.Accent,
        start = Offset(point.x, horizonYPx - 16.dp.toPx()),
        end = Offset(point.x, horizonYPx + 16.dp.toPx()),
        strokeWidth = 2.dp.toPx()
    )
    val label = "SUNSET ${formatMinutesOfDay(setMinute)}"
    val measured = textMeasurer.measure(label, labelStyle)
    drawText(
        textMeasurer,
        label,
        topLeft = Offset(point.x - measured.size.width.toFloat(), horizonYPx + 20.dp.toPx()),
        style = labelStyle
    )
}

private fun DrawScope.drawSunMarker(
    point: ScreenPoint,
    nowMinutes: Int,
    textMeasurer: TextMeasurer,
    labelStyle: TextStyle
) {
    val center = Offset(point.x, point.y)
    drawCircle(color = FtsColors.Accent.copy(alpha = 0.28f), radius = 26.dp.toPx(), center = center)
    drawCircle(color = FtsColors.Ground, radius = 13.dp.toPx(), center = center)
    drawCircle(color = FtsColors.Accent, radius = 13.dp.toPx(), center = center, style = Stroke(width = 2.dp.toPx()))
    drawLine(
        color = FtsColors.Accent,
        start = Offset(point.x - 40.dp.toPx(), point.y),
        end = Offset(point.x - 30.dp.toPx(), point.y),
        strokeWidth = 2.dp.toPx()
    )
    drawLine(
        color = FtsColors.Accent,
        start = Offset(point.x + 30.dp.toPx(), point.y),
        end = Offset(point.x + 40.dp.toPx(), point.y),
        strokeWidth = 2.dp.toPx()
    )

    val label = formatMinutesOfDay(nowMinutes)
    val measured = textMeasurer.measure(label, labelStyle)
    drawText(
        textMeasurer,
        label,
        topLeft = Offset(point.x - measured.size.width / 2f, point.y - 46.dp.toPx()),
        style = labelStyle
    )
}
