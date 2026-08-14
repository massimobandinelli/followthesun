package app.followthesun.solar

import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * Solar position and screen projection — ported directly from the design
 * prototype's `solar()` / `project()` (a standard low-precision solar
 * position algorithm; the same one behind suncalc.js). Framework-free on
 * purpose, so it can be checked against a published sun calculator without
 * any Android/Compose scaffolding in the way.
 *
 * Cross-check: for a known place/date/time, azimuth and elevation here
 * should agree with e.g. NOAA's solar calculator to well under a degree —
 * far below the compass sensor's own error.
 */

private const val DAY_MS = 86_400_000.0
private val RAD = PI / 180.0

// Earth's axial tilt.
private val OBLIQUITY = RAD * 23.4397

data class SolarPosition(
    /** Degrees, 0 = north, clockwise (0..360). */
    val azimuthDeg: Double,
    /** Degrees above the horizon; negative when the sun is below it. */
    val elevationDeg: Double
)

/** Sunrise/sunset, in minutes past local midnight. */
data class Daylight(val riseMinutes: Double, val setMinutes: Double)

/** A projected point in the camera-view coordinate space, in pixels. */
data class ScreenPoint(val x: Float, val y: Float)

/** Days since J2000.0 (2000-01-01 12:00 UTC), the epoch this algorithm is defined against. */
private fun daysSinceJ2000(epochMillis: Long): Double =
    epochMillis / DAY_MS - 0.5 + 2440588.0 - 2451545.0

/**
 * Sun azimuth/elevation for an instant and a location.
 * Steps: mean anomaly → equation of centre → ecliptic longitude → (with
 * fixed obliquity) declination and right ascension → hour angle → the
 * equatorial-to-horizontal transform.
 */
fun solarPosition(epochMillis: Long, latDeg: Double, lonDeg: Double): SolarPosition {
    val d = daysSinceJ2000(epochMillis)
    val lw = RAD * -lonDeg
    val phi = RAD * latDeg

    // Mean anomaly of the sun's orbit.
    val meanAnomaly = RAD * (357.5291 + 0.98560028 * d)

    // Equation of centre — corrects the mean anomaly for orbital eccentricity.
    val centre = RAD * (
        1.9148 * sin(meanAnomaly) +
            0.02 * sin(2 * meanAnomaly) +
            0.0003 * sin(3 * meanAnomaly)
        )

    // Ecliptic longitude (perihelion 102.9372°, +π converts from geocentric
    // Earth position to apparent solar position).
    val eclipticLongitude = meanAnomaly + centre + RAD * 102.9372 + PI

    // Declination and right ascension, via the fixed obliquity of the ecliptic.
    val declination = asin(sin(OBLIQUITY) * sin(eclipticLongitude))
    val rightAscension = atan2(sin(eclipticLongitude) * cos(OBLIQUITY), cos(eclipticLongitude))

    // Hour angle: Greenwich sidereal time, minus longitude, minus right ascension.
    val hourAngle = RAD * (280.16 + 360.9856235 * d) - lw - rightAscension

    // Equatorial → horizontal coordinates.
    val elevationRad = asin(
        sin(phi) * sin(declination) + cos(phi) * cos(declination) * cos(hourAngle)
    )
    val azimuthRad = atan2(
        sin(hourAngle),
        cos(hourAngle) * sin(phi) - tan(declination) * cos(phi)
    )

    val azimuthDeg = (azimuthRad / RAD + 180.0 + 360.0) % 360.0
    val elevationDeg = elevationRad / RAD

    return SolarPosition(azimuthDeg, elevationDeg)
}

/**
 * Sunrise/sunset for a calendar date at a location: samples elevation every
 * 4 minutes across the day and linearly interpolates the zero crossings.
 * Falls back to 06:00/20:00 if the day has no crossing (e.g. polar
 * day/night) — a placeholder, not a real polar-latitude answer.
 */
fun daylight(date: LocalDate, zone: ZoneId, latDeg: Double, lonDeg: Double): Daylight {
    fun elevationAtMinute(minute: Int): Double {
        val instant = date.atStartOfDay(zone).plusMinutes(minute.toLong()).toInstant()
        return solarPosition(instant.toEpochMilli(), latDeg, lonDeg).elevationDeg
    }

    var rise: Double? = null
    var set: Double? = null
    var previous = elevationAtMinute(0)
    var minute = 4
    while (minute <= 1440) {
        val elevation = elevationAtMinute(minute)
        if (previous < 0 && elevation >= 0) {
            rise = minute - 4.0 * (elevation / (elevation - previous))
        }
        if (previous >= 0 && elevation < 0) {
            set = minute - 4.0 * (previous / (previous - elevation))
        }
        previous = elevation
        minute += 4
    }
    return Daylight(rise ?: (6 * 60).toDouble(), set ?: (20 * 60).toDouble())
}

/** Folds a angular difference into -180..180. */
fun wrap180(angleDeg: Float): Float {
    var a = (angleDeg + 180f) % 360f
    if (a < 0f) a += 360f
    return a - 180f
}

/**
 * The vertical FOV implied by the horizontal FOV and the view's pixel aspect
 * ratio, assuming the preview fills the view edge-to-edge with no
 * letterboxing (PreviewView's default). A rectilinear lens has tan(fov/2)
 * scale linearly with the image-plane extent in each axis, so this is exact
 * for that assumption — it is *not* generally equal to the horizontal FOV:
 * a portrait phone screen is much taller than it is wide, so the vertical
 * FOV ends up considerably larger. Using the horizontal FOV for both axes
 * (as the design prototype's simplified formula does) under-scales vertical
 * movement — degrees of tilt map to too few pixels.
 */
fun verticalFovDeg(horizontalFovDeg: Float, screenWidthPx: Float, screenHeightPx: Float): Float {
    val halfHorizontalRad = RAD * horizontalFovDeg / 2.0
    val halfVerticalRad = atan((screenHeightPx / screenWidthPx) * tan(halfHorizontalRad))
    return (2.0 * halfVerticalRad / RAD).toFloat()
}

/**
 * Rectilinear camera projection: azimuth/elevation → screen pixels.
 * `kHorizontal`/`kVertical` (pixels per degree) and `horizonYPx` must come
 * from the real camera (focal length + sensor size, via [verticalFovDeg] for
 * the vertical axis) and the device's live pitch respectively — see
 * CameraPreview's FOV callback and the tilt-driven horizon in SunPathOverlay.
 */
fun project(
    position: SolarPosition,
    screenWidthPx: Float,
    kHorizontal: Float,
    kVertical: Float,
    headingDeg: Float,
    horizonYPx: Float
): ScreenPoint {
    val x = screenWidthPx / 2f + wrap180((position.azimuthDeg - headingDeg).toFloat()) * kHorizontal
    val y = horizonYPx - position.elevationDeg.toFloat() * kVertical
    return ScreenPoint(x, y)
}
