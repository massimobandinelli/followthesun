package app.followthesun.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.os.Build
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

enum class GpsStatus { IDLE, LOCATING, LIVE, DENIED }

data class LocationState(
    val lat: Double? = null,
    val lon: Double? = null,
    val accuracyMeters: Int? = null,
    val status: GpsStatus = GpsStatus.IDLE,
    val place: String? = null
)

// README: "continuous watchPosition equivalent (FusedLocationProvider, balanced
// accuracy, ~30 s interval)".
private const val UPDATE_INTERVAL_MS = 30_000L

/**
 * Continuous location, gated on [hasPermission]. No INTERNET permission is
 * requested anywhere in this app (see README/manifest), so this stays on
 * GPS-derived fixes rather than the network-assisted provider.
 */
@SuppressLint("MissingPermission") // requestLocationUpdates only runs once hasPermission is true
@Composable
fun rememberLocation(hasPermission: Boolean): State<LocationState> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val state = remember { mutableStateOf(LocationState()) }

    DisposableEffect(lifecycleOwner, hasPermission) {
        if (!hasPermission) {
            state.value = state.value.copy(status = GpsStatus.DENIED)
            return@DisposableEffect onDispose {}
        }

        val fusedClient = LocationServices.getFusedLocationProviderClient(context)
        // PRIORITY_BALANCED_POWER_ACCURACY targets city-block accuracy (~100m,
        // mostly Wi-Fi/cell) and can't meet the ~20m outdoor target from the
        // build plan; PRIORITY_HIGH_ACCURACY is what actually drives the GPS chip.
        val locationRequest =
            LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, UPDATE_INTERVAL_MS).build()

        var lastGeocodeKey: String? = null
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val location = result.lastLocation ?: return
                state.value = state.value.copy(
                    lat = location.latitude,
                    lon = location.longitude,
                    accuracyMeters = location.accuracy.toInt(),
                    status = GpsStatus.LIVE
                )

                // Re-geocode only once the fix has moved to a new ~1km cell — matches
                // the prototype's dedup key, avoids hammering the geocoder every 30s.
                val key = String.format(Locale.US, "%.2f,%.2f", location.latitude, location.longitude)
                if (key != lastGeocodeKey) {
                    lastGeocodeKey = key
                    scope.launch {
                        val city = reverseGeocodeCity(context, location.latitude, location.longitude)
                        if (city != null) state.value = state.value.copy(place = city)
                    }
                }
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    if (state.value.lat == null) state.value = state.value.copy(status = GpsStatus.LOCATING)
                    fusedClient.requestLocationUpdates(locationRequest, callback, Looper.getMainLooper())
                }
                Lifecycle.Event.ON_PAUSE -> fusedClient.removeLocationUpdates(callback)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        state.value = state.value.copy(status = GpsStatus.LOCATING)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            fusedClient.removeLocationUpdates(callback)
        }
    }

    return state
}

private suspend fun reverseGeocodeCity(context: Context, lat: Double, lon: Double): String? {
    return if (Build.VERSION.SDK_INT >= 33) {
        suspendCancellableCoroutine { continuation ->
            Geocoder(context, Locale.getDefault()).getFromLocation(lat, lon, 1) { addresses ->
                continuation.resume(addresses.firstOrNull()?.bestLocalityName())
            }
        }
    } else {
        withContext(Dispatchers.IO) {
            @Suppress("DEPRECATION")
            runCatching {
                Geocoder(context, Locale.getDefault())
                    .getFromLocation(lat, lon, 1)
                    ?.firstOrNull()
                    ?.bestLocalityName()
            }.getOrNull()
        }
    }
}

private fun android.location.Address.bestLocalityName(): String? =
    locality ?: subAdminArea ?: adminArea
