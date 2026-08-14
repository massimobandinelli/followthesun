package app.followthesun.camera

import android.hardware.camera2.CameraCharacteristics
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlin.math.atan

/**
 * Full-bleed CameraX preview. Bound to the Activity's lifecycle, so CameraX
 * itself handles unbind/rebind across background, foreground and recreation —
 * no manual start/stop plumbing needed here.
 *
 * [onFieldOfViewDeg] reports the bound camera's real horizontal field of view,
 * once known — the sun-path projection needs this instead of a guess.
 */
@Composable
fun CameraPreview(modifier: Modifier = Modifier, onFieldOfViewDeg: (Float) -> Unit = {}) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                // SurfaceView (the default) composites outside the normal view
                // hierarchy, so PixelCopy-based screenshotting for Share
                // (see app.followthesun.share) comes back with a black hole
                // where the preview should be. TextureView is a regular GPU
                // texture — always capturable — and the performance cost
                // doesn't matter for a static AR overlay like this one.
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            }
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener({
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                cameraProvider.unbindAll()
                val camera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview
                )
                horizontalFieldOfViewDeg(camera)?.let(onFieldOfViewDeg)
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        }
    )
}

/**
 * Horizontal FOV from the sensor's physical size and the lens focal length —
 * the standard pinhole-camera formula. Both come straight off the bound
 * camera's CameraCharacteristics, per the build plan (not a hardcoded guess).
 */
@OptIn(ExperimentalCamera2Interop::class)
private fun horizontalFieldOfViewDeg(camera: Camera): Float? {
    val characteristics = Camera2CameraInfo.from(camera.cameraInfo)
    val focalLengthMm = characteristics
        .getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
        ?.firstOrNull() ?: return null
    val sensorSize = characteristics
        .getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE) ?: return null
    val sensorOrientation = characteristics
        .getCameraCharacteristic(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90

    // SENSOR_INFO_PHYSICAL_SIZE is reported in the sensor's native (landscape)
    // frame. On virtually every phone the sensor is mounted rotated 90°/270°
    // relative to the portrait screen, so the dimension that maps to
    // left-right on screen in this portrait-locked app is the sensor's
    // *height*, not its width — using width here was the bug.
    val portraitWidthMm = if (sensorOrientation % 180 == 90) sensorSize.height else sensorSize.width

    val fovRad = 2.0 * atan((portraitWidthMm / (2.0 * focalLengthMm)).toDouble())
    return Math.toDegrees(fovRad).toFloat()
}
