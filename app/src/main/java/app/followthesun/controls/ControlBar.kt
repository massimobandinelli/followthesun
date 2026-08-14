package app.followthesun.controls

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.followthesun.solar.daylight
import app.followthesun.time.formatMinutesOfDay
import app.followthesun.ui.theme.Archivo
import app.followthesun.ui.theme.FtsColors
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

// README: date slider range is today ± 183 days.
private const val DATE_SPAN_DAYS = 183

/**
 * Bottom control bar: time slider (sunrise → sunset for the selected date),
 * date slider (today ±183 days), the day/month/time readout column, and NOW.
 * See README screen 2, "Control bar".
 */
@Composable
fun ControlBar(
    lat: Double,
    lon: Double,
    today: LocalDate,
    selectedDate: LocalDate,
    dayOffset: Int,
    minutesOfDay: Int,
    live: Boolean,
    onTimeChange: (Int) -> Unit,
    onDayOffsetChange: (Int) -> Unit,
    onNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val zone = remember { ZoneId.systemDefault() }
    val dl = remember(selectedDate, lat, lon) { daylight(selectedDate, zone, lat, lon) }
    val riseMin = dl.riseMinutes
    val setMin = dl.setMinutes

    val timeProgress = if (setMin > riseMin) {
        (((minutesOfDay - riseMin) / (setMin - riseMin)).toFloat()).coerceIn(0f, 1f)
    } else 0f

    val hourTicks = remember(dl) {
        val firstHour = ceil(riseMin / 60.0).toInt()
        val lastHour = floor(setMin / 60.0).toInt()
        if (firstHour > lastHour || setMin <= riseMin) emptyList()
        else (firstHour..lastHour).map { h -> (((h * 60) - riseMin) / (setMin - riseMin)).toFloat() }
    }

    val dateProgress = ((dayOffset + DATE_SPAN_DAYS).toFloat() / (DATE_SPAN_DAYS * 2)).coerceIn(0f, 1f)
    val monthTicks = remember(today) {
        (-DATE_SPAN_DAYS..DATE_SPAN_DAYS).mapNotNull { offset ->
            if (today.plusDays(offset.toLong()).dayOfMonth == 1) {
                (offset + DATE_SPAN_DAYS).toFloat() / (DATE_SPAN_DAYS * 2)
            } else null
        }
    }

    val offsetText = when {
        live -> "LIVE"
        dayOffset == 0 -> "TODAY"
        dayOffset > 0 -> "+$dayOffset DAYS"
        else -> "−${-dayOffset} DAYS"
    }
    val monthText = selectedDate.month.getDisplayName(JavaTextStyle.SHORT, Locale.ENGLISH).uppercase(Locale.ENGLISH)

    Column(
        modifier
            .fillMaxWidth()
            .background(FtsColors.Ink)
    ) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(FtsColors.Accent))

        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 10.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    RowLabel("RISE ${formatMinutesOfDay(riseMin.roundToInt())}", FtsColors.MutedOnDark)
                    RowLabel(formatMinutesOfDay(minutesOfDay), FtsColors.Accent)
                    RowLabel("SET ${formatMinutesOfDay(setMin.roundToInt())}", FtsColors.MutedOnDark)
                }
                DesignSlider(
                    progressFraction = timeProgress,
                    tickFractions = hourTicks,
                    onDrag = { fraction ->
                        onTimeChange((riseMin + fraction * (setMin - riseMin)).roundToInt())
                    },
                    modifier = Modifier.padding(top = 4.dp)
                )

                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    RowLabel("−6 MONTHS", FtsColors.MutedOnDark)
                    RowLabel("TODAY", FtsColors.MutedOnDark)
                    RowLabel("+6 MONTHS", FtsColors.MutedOnDark)
                }
                DesignSlider(
                    progressFraction = dateProgress,
                    tickFractions = monthTicks,
                    showCenterMarker = true,
                    onDrag = { fraction ->
                        onDayOffsetChange((-DATE_SPAN_DAYS + fraction * DATE_SPAN_DAYS * 2).roundToInt())
                    },
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Column(
                Modifier
                    .width(104.dp)
                    .fillMaxHeight()
                    .drawBehind {
                        drawRect(
                            color = FtsColors.DividerOnDark,
                            size = Size(2.dp.toPx(), size.height)
                        )
                    }
                    .padding(12.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = selectedDate.dayOfMonth.toString(),
                    color = FtsColors.Ground,
                    fontFamily = Archivo,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 30.sp,
                    letterSpacing = (-0.6).sp
                )
                Text(
                    text = monthText,
                    color = FtsColors.Accent,
                    fontFamily = Archivo,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    letterSpacing = 1.3.sp
                )
                Text(
                    text = formatMinutesOfDay(minutesOfDay),
                    color = FtsColors.Ground,
                    fontFamily = Archivo,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp,
                    letterSpacing = (-0.2).sp,
                    modifier = Modifier.padding(top = 6.dp)
                )
                Text(
                    text = offsetText,
                    color = FtsColors.MutedOnDark,
                    fontFamily = Archivo,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 9.sp,
                    letterSpacing = 0.9.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                NowButton(live = live, onClick = onNow)
            }
        }
    }
}

@Composable
private fun RowLabel(text: String, color: Color) {
    Text(
        text = text,
        color = color,
        fontFamily = Archivo,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        letterSpacing = 1.sp
    )
}

@Composable
private fun NowButton(live: Boolean, onClick: () -> Unit) {
    val borderColor = if (live) FtsColors.Accent else FtsColors.Ground.copy(alpha = 0.35f)
    val backgroundColor = if (live) FtsColors.Accent else Color.Transparent
    Box(
        Modifier
            .border(2.dp, borderColor)
            .background(backgroundColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp)
    ) {
        Text(
            text = "NOW",
            color = FtsColors.Ground,
            fontFamily = Archivo,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 10.sp,
            letterSpacing = 1.sp
        )
    }
}
