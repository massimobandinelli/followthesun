package app.followthesun.sunpath

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import app.followthesun.solar.daylight
import app.followthesun.solar.solarPosition
import app.followthesun.solar.wrap180
import app.followthesun.time.formatMinutesOfDay
import app.followthesun.ui.theme.Archivo
import app.followthesun.ui.theme.FtsColors
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

// The block's top edge sits at 47% of the view height (README screen 2).
private const val VERTICAL_ANCHOR_FRACTION = 0.47f

/**
 * The edge arrow (sun above the horizon but outside the frame) and the
 * below-horizon block (sun not up at all) — README screen 2, "Off-frame
 * indicator" / "Below-horizon state". Mutually exclusive with the sun marker
 * SunPathOverlay draws: same elevation/azimuth check, just expressed
 * angularly here since this banner never needs actual screen pixels.
 */
@Composable
fun SunStateBanner(
    lat: Double,
    lon: Double,
    date: LocalDate,
    minutesOfDay: Int,
    headingDeg: Float,
    fovDeg: Float,
    modifier: Modifier = Modifier
) {
    val zone = remember { ZoneId.systemDefault() }
    val curPosition = remember(date, minutesOfDay, lat, lon) {
        val instant = date.atStartOfDay(zone).plusMinutes(minutesOfDay.toLong()).toInstant()
        solarPosition(instant.toEpochMilli(), lat, lon)
    }
    val dl = remember(date, lat, lon) { daylight(date, zone, lat, lon) }

    val angularOffset = wrap180((curPosition.azimuthDeg - headingDeg).toFloat())
    val halfFov = fovDeg / 2f
    val aboveHorizon = curPosition.elevationDeg >= 0
    val offLeft = aboveHorizon && angularOffset <= -halfFov
    val offRight = aboveHorizon && angularOffset >= halfFov
    val below = !aboveHorizon

    if (!offLeft && !offRight && !below) return

    BoxWithConstraints(modifier.fillMaxSize()) {
        val topOffset = maxHeight * VERTICAL_ANCHOR_FRACTION
        when {
            below -> {
                val note = if (minutesOfDay <= dl.riseMinutes) {
                    val riseInstant = date.atStartOfDay(zone).plusMinutes(dl.riseMinutes.roundToInt().toLong()).toInstant()
                    val riseAz = solarPosition(riseInstant.toEpochMilli(), lat, lon).azimuthDeg
                    "Sunrise at ${formatMinutesOfDay(dl.riseMinutes.roundToInt())}, bearing ${riseAz.roundToInt()}°"
                } else {
                    val nextRise = daylight(date.plusDays(1), zone, lat, lon).riseMinutes
                    "Set at ${formatMinutesOfDay(dl.setMinutes.roundToInt())} · next sunrise ${formatMinutesOfDay(nextRise.roundToInt())}"
                }
                BelowHorizonBlock(
                    note = note,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(y = topOffset)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                )
            }
            offLeft || offRight -> {
                val turnText = "TURN ${abs(angularOffset).roundToInt()}° ${if (angularOffset < 0) "LEFT" else "RIGHT"}"
                val sunText = "SUN ${formatMinutesOfDay(minutesOfDay)}"
                EdgeArrow(
                    pointLeft = offLeft,
                    turnText = turnText,
                    sunText = sunText,
                    modifier = Modifier
                        .align(if (offLeft) Alignment.TopStart else Alignment.TopEnd)
                        .offset(y = topOffset)
                )
            }
        }
    }
}

@Composable
private fun EdgeArrow(pointLeft: Boolean, turnText: String, sunText: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .background(FtsColors.Accent)
            .padding(
                start = if (pointLeft) 10.dp else 12.dp,
                end = if (pointLeft) 12.dp else 10.dp,
                top = 10.dp,
                bottom = 10.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (pointLeft) ArrowGlyph("←")
        Column(horizontalAlignment = if (pointLeft) Alignment.Start else Alignment.End) {
            EdgeArrowLine(turnText, if (pointLeft) TextAlign.Left else TextAlign.Right)
            EdgeArrowLine(sunText, if (pointLeft) TextAlign.Left else TextAlign.Right)
        }
        if (!pointLeft) ArrowGlyph("→")
    }
}

@Composable
private fun ArrowGlyph(glyph: String) {
    Text(
        text = glyph,
        color = FtsColors.Ground,
        fontFamily = Archivo,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 18.sp
    )
}

@Composable
private fun EdgeArrowLine(text: String, textAlign: TextAlign) {
    Text(
        text = text,
        color = FtsColors.Ground,
        fontFamily = Archivo,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 11.sp,
        letterSpacing = 0.66.sp,
        lineHeight = 14.85.sp,
        textAlign = textAlign
    )
}

@Composable
private fun BelowHorizonBlock(note: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .background(FtsColors.Ink)
            .drawBehind {
                drawRect(color = FtsColors.Accent, size = Size(4.dp.toPx(), size.height))
            }
            .padding(start = 18.dp, end = 14.dp, top = 12.dp, bottom = 12.dp)
    ) {
        Text(
            text = "SUN IS BELOW THE HORIZON",
            color = FtsColors.Accent,
            fontFamily = Archivo,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 12.sp,
            letterSpacing = 0.96.sp
        )
        Text(
            text = note,
            color = FtsColors.Ground.copy(alpha = 0.75f),
            fontFamily = Archivo,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.8.sp,
            modifier = Modifier.padding(top = 5.dp)
        )
    }
}
