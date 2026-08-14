package app.followthesun.camera

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.followthesun.compass.CompassStrip
import app.followthesun.controls.ControlBar
import app.followthesun.location.GpsStatus
import app.followthesun.location.LocationState
import app.followthesun.plate.PlacePlate
import app.followthesun.sensor.rememberDeviceOrientation
import app.followthesun.share.ShareButton
import app.followthesun.share.captureWindowToBitmap
import app.followthesun.share.shareBitmapAsPng
import app.followthesun.sunpath.SunPathOverlay
import app.followthesun.sunpath.SunStateBanner
import app.followthesun.time.rememberLiveNow
import app.followthesun.ui.theme.FtsColors
import kotlinx.coroutines.launch
import java.time.ZoneId

// Same fallback the compass strip uses until CameraCharacteristics reports the real value.
private const val FALLBACK_FIELD_OF_VIEW_DEG = 70f

/**
 * The AR view itself: live preview, compass strip (milestone 2), place plate
 * (milestone 3), sun path (milestone 4), time/date sliders (milestone 5),
 * off-frame/below-horizon states (milestone 6). Horizon tracing (milestone 7)
 * was dropped — not worth the added weight for this app.
 *
 * Only ever composed once AppRoot has confirmed camera permission and a live
 * GPS fix — no permission handling happens here.
 */
@Composable
fun CameraScreen(location: LocationState) {
    val activity = LocalContext.current as Activity
    val coroutineScope = rememberCoroutineScope()
    val orientation by rememberDeviceOrientation()
    val liveNow by rememberLiveNow()
    var fovDeg by remember { mutableFloatStateOf(FALLBACK_FIELD_OF_VIEW_DEG) }

    // Live/manual time state (README "Interactions & behaviour" + state table).
    // `today` is re-derived from the live clock every time, never cached at a
    // fixed base date — otherwise the date slider's ±183-day window would
    // silently drift stale the longer the app stays installed.
    val zone = remember { ZoneId.systemDefault() }
    val today = remember(liveNow) { liveNow.atZone(zone).toLocalDate() }

    var live by remember { mutableStateOf(true) }
    var dayOffset by remember { mutableIntStateOf(0) }
    var minutesOfDay by remember {
        mutableIntStateOf(liveNow.atZone(zone).let { it.hour * 60 + it.minute })
    }

    LaunchedEffect(liveNow, live) {
        if (live) {
            val zonedNow = liveNow.atZone(zone)
            dayOffset = 0
            minutesOfDay = zonedNow.hour * 60 + zonedNow.minute
        }
    }

    val selectedDate = remember(today, dayOffset) { today.plusDays(dayOffset.toLong()) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FtsColors.Ink),
        contentAlignment = Alignment.Center
    ) {
        CameraPreview(
            modifier = Modifier.fillMaxSize(),
            onFieldOfViewDeg = { fovDeg = it }
        )

        val lat = location.lat
        val lon = location.lon
        if (location.status == GpsStatus.LIVE && lat != null && lon != null) {
            SunPathOverlay(
                lat = lat,
                lon = lon,
                date = selectedDate,
                minutesOfDay = minutesOfDay,
                headingDeg = orientation.headingDeg,
                tiltDeg = orientation.tiltDeg,
                fovDeg = fovDeg,
                modifier = Modifier.fillMaxSize()
            )
            SunStateBanner(
                lat = lat,
                lon = lon,
                date = selectedDate,
                minutesOfDay = minutesOfDay,
                headingDeg = orientation.headingDeg,
                fovDeg = fovDeg
            )
        }

        CompassStrip(
            headingDeg = orientation.headingDeg,
            hasSignal = orientation.isLive,
            fovDeg = fovDeg,
            modifier = Modifier.align(Alignment.TopStart)
        )
        PlacePlate(
            location = location,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = 14.dp, y = 46.dp)
        )
        ShareButton(
            onClick = {
                coroutineScope.launch {
                    runCatching { captureWindowToBitmap(activity) }
                        .onSuccess { bitmap -> shareBitmapAsPng(activity, bitmap) }
                }
            },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-14).dp, y = 46.dp)
        )

        if (lat != null && lon != null) {
            ControlBar(
                lat = lat,
                lon = lon,
                today = today,
                selectedDate = selectedDate,
                dayOffset = dayOffset,
                minutesOfDay = minutesOfDay,
                live = live,
                onTimeChange = { minutes ->
                    live = false
                    minutesOfDay = minutes
                },
                onDayOffsetChange = { offset ->
                    live = false
                    dayOffset = offset
                },
                onNow = { live = true },
                modifier = Modifier.align(Alignment.BottomStart)
            )
        }
    }
}
