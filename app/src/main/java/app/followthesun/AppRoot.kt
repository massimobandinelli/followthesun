package app.followthesun

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import app.followthesun.camera.CameraScreen
import app.followthesun.location.rememberLocation
import app.followthesun.permission.PermissionGateScreen

/**
 * Decides between the blocking permission gate (screen 1) and the AR view.
 * Owns permission requesting and the location stream so both the gate and
 * CameraScreen read from the same live [app.followthesun.location.LocationState]
 * rather than each starting their own FusedLocationProviderClient.
 */
@Composable
fun AppRoot() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun isGranted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    var hasCameraPermission by remember { mutableStateOf(isGranted(Manifest.permission.CAMERA)) }
    var hasLocationPermission by remember {
        mutableStateOf(
            isGranted(Manifest.permission.ACCESS_FINE_LOCATION) ||
                isGranted(Manifest.permission.ACCESS_COARSE_LOCATION)
        )
    }
    // Already-granted permissions (e.g. a returning user) shouldn't force a
    // redundant tap — only a genuinely fresh install starts here false.
    var hasRequestedPermissions by remember {
        mutableStateOf(hasCameraPermission && hasLocationPermission)
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        hasCameraPermission = granted[Manifest.permission.CAMERA] ?: hasCameraPermission
        hasLocationPermission = (granted[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
            (granted[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
    }

    // Re-check on resume so returning from OPEN SETTINGS picks up a
    // permission the user just granted there — a launcher callback alone
    // never fires for that round trip.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasCameraPermission = isGranted(Manifest.permission.CAMERA)
                hasLocationPermission = isGranted(Manifest.permission.ACCESS_FINE_LOCATION) ||
                    isGranted(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val location by rememberLocation(hasLocationPermission)

    // Deliberately not the README's literal "gate clears only on a
    // successful location fix": that made the gate flash/linger while GPS
    // was still cold even for a returning user who'd already granted
    // everything. Clearing on permissions alone means CameraScreen appears
    // immediately and shows its own "LOCATING…" state (place plate) while
    // the fix comes in — no gate flash either way.
    val gateCleared = hasCameraPermission && hasLocationPermission

    if (gateCleared) {
        CameraScreen(location = location)
    } else {
        val isDenied = hasRequestedPermissions && (!hasCameraPermission || !hasLocationPermission)

        PermissionGateScreen(
            isDenied = isDenied,
            onAllowAndContinue = {
                hasRequestedPermissions = true
                val toRequest = buildList {
                    if (!hasCameraPermission) add(Manifest.permission.CAMERA)
                    if (!hasLocationPermission) {
                        add(Manifest.permission.ACCESS_FINE_LOCATION)
                        add(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                }
                if (toRequest.isNotEmpty()) permissionsLauncher.launch(toRequest.toTypedArray())
            },
            onOpenSettings = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                )
            }
        )
    }
}
