package app.followthesun.plate

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.followthesun.location.GpsStatus
import app.followthesun.location.LocationState
import app.followthesun.ui.theme.Archivo
import app.followthesun.ui.theme.FtsColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Top-left plate: place name, date, GPS status. See README screen 2. */
@Composable
fun PlacePlate(location: LocationState, modifier: Modifier = Modifier) {
    val dateText = remember {
        SimpleDateFormat("EEE d MMM yyyy", Locale.ENGLISH).format(Date()).uppercase(Locale.ENGLISH)
    }

    Column(
        modifier
            .background(FtsColors.Ink)
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(
            text = placeNameText(location),
            color = FtsColors.Ground,
            fontFamily = Archivo,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 11.sp,
            letterSpacing = 1.1.sp,
            lineHeight = 12.sp
        )
        Text(
            text = dateText,
            color = FtsColors.MutedOnDark,
            fontFamily = Archivo,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp,
            letterSpacing = 0.8.sp,
            lineHeight = 14.sp,
            modifier = Modifier.padding(top = 2.dp)
        )
        Text(
            text = gpsStatusText(location),
            color = if (location.status == GpsStatus.LIVE) FtsColors.Accent else FtsColors.MutedOnDark,
            fontFamily = Archivo,
            fontWeight = FontWeight.SemiBold,
            fontSize = 9.sp,
            letterSpacing = 0.9.sp,
            lineHeight = 12.sp,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

private fun placeNameText(location: LocationState): String {
    location.place?.let { return it.uppercase(Locale.getDefault()) }
    val lat = location.lat
    val lon = location.lon
    if (lat != null && lon != null) {
        val latHem = if (lat >= 0) "N" else "S"
        val lonHem = if (lon >= 0) "E" else "W"
        return String.format(Locale.US, "%.3f° %s  %.3f° %s", Math.abs(lat), latHem, Math.abs(lon), lonHem)
    }
    return "LOCATING…"
}

private fun gpsStatusText(location: LocationState): String = when (location.status) {
    GpsStatus.LIVE -> "GPS · ±${location.accuracyMeters ?: 0} M"
    GpsStatus.LOCATING, GpsStatus.IDLE -> "LOCATING…"
    GpsStatus.DENIED -> "GPS OFF · SEEDED SPOT"
}
