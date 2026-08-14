package app.followthesun.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlin.math.asin
import kotlin.math.atan2

/**
 * Compass heading (0 = north, clockwise) and the camera's tilt from horizontal
 * (0 = level, positive = pointing up towards the sky), both from the same
 * rotation-vector reading. [isLive] is false until the first sensor event arrives.
 */
data class DeviceOrientation(val headingDeg: Float, val tiltDeg: Float, val isLive: Boolean)

// Exponential smoothing factor for the low-pass filter — the raw rotation-vector
// signal is jittery enough to make the compass ticks and horizon vibrate without
// it. Lower = smoother but laggier; this value tracks a slow phone move cleanly
// without visible jumps.
private const val LOW_PASS_ALPHA = 0.15f

/**
 * Heading + tilt from the rotation-vector sensor, registered/unregistered with
 * the lifecycle (paused off-screen). Heading is low-pass filtered in
 * unit-vector space so the 0°/360° wraparound never produces a bad average;
 * tilt doesn't wrap in normal handheld use, so a plain scalar filter is enough.
 */
@Composable
fun rememberDeviceOrientation(): State<DeviceOrientation> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val orientation = remember { mutableStateOf(DeviceOrientation(0f, 0f, false)) }

    DisposableEffect(lifecycleOwner) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

        val rotationMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        var filteredEast = 0f
        var filteredNorth = 1f
        var filteredTilt = 0f
        var initialized = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                val (axisX, axisY) = remapAxesFor(displayRotation(context))
                SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, remappedMatrix)

                // Camera direction (out the back of the phone, device -Z) expressed
                // in world coordinates (X=East, Y=North, Z=Up) — read straight off
                // the rotation matrix rather than through SensorManager.getOrientation()'s
                // Euler angles. Euler azimuth hits a gimbal-lock singularity as pitch
                // approaches ±90° — exactly what happens tilting the phone up to frame
                // a high sun — and can flip by as much as 180° there. This vector form
                // has no such singularity for any camera-pointing direction we'd use.
                val sampleEast = -remappedMatrix[2]
                val sampleNorth = -remappedMatrix[5]
                val sampleUp = -remappedMatrix[8]
                val sampleTilt = Math.toDegrees(asin(sampleUp.toDouble())).toFloat()

                if (!initialized) {
                    filteredEast = sampleEast
                    filteredNorth = sampleNorth
                    filteredTilt = sampleTilt
                    initialized = true
                } else {
                    // East/north are smoothed as a vector, not the derived angle, so
                    // the average across the north seam (e.g. 359° and 1°) is north —
                    // not south.
                    filteredEast += LOW_PASS_ALPHA * (sampleEast - filteredEast)
                    filteredNorth += LOW_PASS_ALPHA * (sampleNorth - filteredNorth)
                    filteredTilt += LOW_PASS_ALPHA * (sampleTilt - filteredTilt)
                }

                val headingDeg = Math.toDegrees(atan2(filteredEast.toDouble(), filteredNorth.toDouble()))
                orientation.value = DeviceOrientation(
                    headingDeg = ((headingDeg + 360.0) % 360.0).toFloat(),
                    tiltDeg = filteredTilt,
                    isLive = true
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> rotationSensor?.let {
                    sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME)
                }
                Lifecycle.Event.ON_PAUSE -> sensorManager.unregisterListener(listener)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            sensorManager.unregisterListener(listener)
        }
    }

    return orientation
}

/** Standard axis remap so heading/tilt stay correct regardless of the panel's natural orientation. */
private fun remapAxesFor(rotation: Int): Pair<Int, Int> = when (rotation) {
    Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
    Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
    Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
    else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
}

@Suppress("DEPRECATION") // Context#display needs API 30; defaultDisplay covers minSdk 26 uniformly.
private fun displayRotation(context: Context): Int {
    val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    return windowManager.defaultDisplay.rotation
}
