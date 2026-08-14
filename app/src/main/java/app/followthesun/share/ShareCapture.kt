package app.followthesun.share

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.core.content.FileProvider
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Captures exactly what's on screen right now. Uses PixelCopy rather than a
 * view-hierarchy draw — CameraX's PreviewView is backed by a SurfaceView,
 * whose content a plain Canvas draw pass can't see (it's composited by the
 * system, not drawn through the normal view tree), so drawToBitmap()-style
 * capture would come back with a black hole where the camera feed is.
 */
suspend fun captureWindowToBitmap(activity: Activity): Bitmap {
    val decorView = activity.window.decorView
    val bitmap = Bitmap.createBitmap(decorView.width, decorView.height, Bitmap.Config.ARGB_8888)
    return suspendCancellableCoroutine { continuation ->
        PixelCopy.request(
            activity.window,
            bitmap,
            { result ->
                if (result == PixelCopy.SUCCESS) {
                    continuation.resume(bitmap)
                } else {
                    continuation.resumeWithException(IllegalStateException("PixelCopy failed: $result"))
                }
            },
            Handler(Looper.getMainLooper())
        )
    }
}

/** Writes the bitmap to the app's cache dir and hands it to the system share sheet as image/png. */
fun shareBitmapAsPng(activity: Activity, bitmap: Bitmap) {
    val imagesDir = File(activity.cacheDir, "images").apply { mkdirs() }
    val file = File(imagesDir, "follow-the-sun-share.png")
    FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }

    val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    activity.startActivity(Intent.createChooser(intent, null))
}
