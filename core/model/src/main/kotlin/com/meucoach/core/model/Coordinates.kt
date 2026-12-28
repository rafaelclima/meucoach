package com.meucoach.core.model

import java.time.Duration
import java.time.Instant
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A GPS coordinate with optional time metadata. [timestamp] is preferred for
 * the glitch filter; [offsetSec] is the stored time base used when absolute
 * timestamps are not available.
 */
data class GeoPointFix(
    val latitude: Double,
    val longitude: Double,
    val timestamp: Instant? = null,
    val offsetSec: Long? = null,
)

/**
 * A coordinate pair known to be valid, or `null` for missing, out-of-range
 * values and the `(0.0, 0.0)` dropout pair.
 */
fun validGeoPoint(
    latitude: Double?,
    longitude: Double?,
    timestamp: Instant? = null,
    offsetSec: Long? = null,
): GeoPointFix? {
    if (!isValidCoordinate(latitude, longitude)) return null
    return GeoPointFix(
        latitude = latitude ?: return null,
        longitude = longitude ?: return null,
        timestamp = timestamp,
        offsetSec = offsetSec,
    )
}

/** True for a finite latitude/longitude within range and not the `(0, 0)` dropout. */
fun isValidCoordinate(latitude: Double?, longitude: Double?): Boolean {
    if (latitude == null || longitude == null) return false
    if (!latitude.isFinite() || !longitude.isFinite()) return false
    if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return false
    return latitude != 0.0 || longitude != 0.0
}

/**
 * Conservative GPS glitch filter for time-ordered fixes.
 *
 * Invalid fixes and `(0, 0)` dropouts become `null`. A valid fix whose implied
 * speed from the last accepted fix exceeds [maxSpeedMps] (default 30 m/s =
 * 108 km/h) is treated as a one-off glitch and also becomes `null`; it never
 * becomes the reference, so the next legitimate fix is still accepted. The
 * jump check only runs when both fixes carry a usable time gap (absolute
 * timestamps when both exist, otherwise relative offsets).
 */
fun sanitizeGeoPoints(
    points: List<GeoPointFix?>,
    maxSpeedMps: Double = MAX_PLAUSIBLE_COORDINATE_SPEED_MPS,
): List<GeoPointFix?> {
    require(maxSpeedMps.isFinite() && maxSpeedMps > 0.0) { "Max speed must be positive and finite" }
    var lastAccepted: GeoPointFix? = null
    return points.map { point ->
        if (point == null || !isValidCoordinate(point.latitude, point.longitude)) {
            return@map null
        }
        val reference = lastAccepted
        if (reference != null && isImplausibleJump(reference, point, maxSpeedMps)) {
            return@map null
        }
        lastAccepted = point
        point
    }
}

/** Same coordinate filters as [sanitizeGeoPoints], preserving every sample field. */
fun sanitizeSampleCoordinates(
    samples: List<ActivitySample>,
    maxSpeedMps: Double = MAX_PLAUSIBLE_COORDINATE_SPEED_MPS,
): List<ActivitySample> {
    if (samples.isEmpty()) return emptyList()
    val fixes = samples.map { sample ->
        validGeoPoint(
            latitude = sample.latitude,
            longitude = sample.longitude,
            timestamp = sample.timestamp,
            offsetSec = sample.offsetSec.toLong(),
        )
    }
    val sanitized = sanitizeGeoPoints(fixes, maxSpeedMps)
    return samples.mapIndexed { index, sample ->
        if (sanitized[index] != null) {
            sample
        } else if (sample.latitude == null && sample.longitude == null) {
            sample
        } else {
            sample.copy(latitude = null, longitude = null)
        }
    }
}

fun haversineMeters(latitude1: Double, longitude1: Double, latitude2: Double, longitude2: Double): Double {
    val deltaLatitude = Math.toRadians(latitude2 - latitude1)
    val deltaLongitude = Math.toRadians(longitude2 - longitude1)
    val latitude1Radians = Math.toRadians(latitude1)
    val latitude2Radians = Math.toRadians(latitude2)
    val a = sin(deltaLatitude / 2) * sin(deltaLatitude / 2) +
        cos(latitude1Radians) * cos(latitude2Radians) *
        sin(deltaLongitude / 2) * sin(deltaLongitude / 2)
    return EARTH_RADIUS_M * 2 * asin(sqrt(a.coerceIn(0.0, 1.0)))
}

private fun isImplausibleJump(from: GeoPointFix, to: GeoPointFix, maxSpeedMps: Double): Boolean {
    val seconds = elapsedSeconds(from, to) ?: return false
    val meters = haversineMeters(from.latitude, from.longitude, to.latitude, to.longitude)
    return meters / seconds > maxSpeedMps
}

private fun elapsedSeconds(from: GeoPointFix, to: GeoPointFix): Double? {
    val fromTimestamp = from.timestamp
    val toTimestamp = to.timestamp
    if (fromTimestamp != null && toTimestamp != null) {
        val millis = Duration.between(fromTimestamp, toTimestamp).toMillis()
        return if (millis > 0) millis / 1_000.0 else null
    }
    val fromOffset = from.offsetSec
    val toOffset = to.offsetSec
    if (fromOffset != null && toOffset != null && toOffset > fromOffset) {
        return (toOffset - fromOffset).toDouble()
    }
    return null
}

const val MAX_PLAUSIBLE_COORDINATE_SPEED_MPS = 30.0
private const val EARTH_RADIUS_M = 6_371_000.0
