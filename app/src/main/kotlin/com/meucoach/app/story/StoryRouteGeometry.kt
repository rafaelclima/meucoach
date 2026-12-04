package com.meucoach.app.story

import com.meucoach.core.domain.story.StoryGeoPoint
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Cumulative-distance view of the geographic route used by the live chase
 * camera. Pure and immutable: the frame's target, look-ahead and bearing are
 * deterministic functions of the story progress, never of wall-clock time.
 *
 * The normalized [com.meucoach.core.domain.story.RouteData] is enough for the
 * 2D animation, but a real camera needs meters and bearings; this class keeps
 * both derivable from the sampled WGS-84 points.
 */
internal class StoryRouteGeometry private constructor(
    private val points: List<StoryGeoPoint>,
    private val cumulativeMeters: DoubleArray,
) {
    val totalMeters: Double get() = cumulativeMeters.last()

    /** Geographic fraction of the vertex at [index], used to keep pinned overlays in sync. */
    fun progressAt(index: Int): Float {
        require(index in points.indices) { "Índice de rota fora da faixa: $index." }
        if (totalMeters <= EPSILON) return 0f
        return (cumulativeMeters[index] / totalMeters).toFloat().coerceIn(0f, 1f)
    }

    fun pointAt(progress: Float): StoryGeoPoint {
        if (points.size == 1 || totalMeters <= EPSILON) return points.first()
        val target = totalMeters * progress.toDouble().coerceIn(0.0, 1.0)
        val upper = upperBound(target)
        if (upper <= 0) return points.first()
        if (upper >= points.size) return points.last()
        val previous = cumulativeMeters[upper - 1]
        val segment = cumulativeMeters[upper] - previous
        val fraction = if (segment <= EPSILON) 0.0 else (target - previous) / segment
        val start = points[upper - 1]
        val end = points[upper]
        return StoryGeoPoint(
            latitude = start.latitude + (end.latitude - start.latitude) * fraction,
            longitude = start.longitude + (end.longitude - start.longitude) * fraction,
        )
    }

    /**
     * Bearings from a chord around [progress]. A plain point-to-point bearing
     * jitters on noisy GPS; the chord keeps the camera stable and still turns
     * on real corners.
     */
    fun bearingAt(progress: Float, windowMeters: Double = BEARING_WINDOW_METERS): Double {
        if (points.size < 2 || totalMeters <= EPSILON) return 0.0
        val window = (windowMeters / totalMeters).toFloat().coerceIn(0.001f, 0.2f)
        val from = pointAt((progress - window).coerceIn(0f, 1f))
        val to = pointAt((progress + window).coerceIn(0f, 1f))
        if (distanceMeters(from, to) <= EPSILON) {
            // Flat at the start/end: use the nearest pair with real distance.
            val fallback = pointAt((progress + window * 2f).coerceIn(0f, 1f))
            return initialBearing(from, fallback)
        }
        return initialBearing(from, to)
    }

    fun pointAhead(progress: Float, meters: Double): StoryGeoPoint =
        pointAt((progress + meters / totalMeters).toFloat().coerceIn(0f, 1f))

    private fun upperBound(distance: Double): Int {
        var low = 0
        var high = cumulativeMeters.size - 1
        while (low < high) {
            val middle = (low + high) / 2
            if (cumulativeMeters[middle] < distance) low = middle + 1 else high = middle
        }
        return low
    }

    companion object {
        private const val EPSILON = 1e-6
        private const val BEARING_WINDOW_METERS = 50.0

        fun from(geoPoints: List<StoryGeoPoint>): StoryRouteGeometry? {
            if (geoPoints.size < 2) return null
            val cumulative = DoubleArray(geoPoints.size)
            for (index in 1 until geoPoints.size) {
                cumulative[index] = cumulative[index - 1] + distanceMeters(geoPoints[index - 1], geoPoints[index])
            }
            if (cumulative.last() <= EPSILON) return null
            return StoryRouteGeometry(geoPoints.toList(), cumulative)
        }

        /** Great-circle distance; the routes are short, but meters stay exact. */
        private fun distanceMeters(a: StoryGeoPoint, b: StoryGeoPoint): Double {
            val lat1 = Math.toRadians(a.latitude)
            val lat2 = Math.toRadians(b.latitude)
            val dLat = lat2 - lat1
            val dLon = Math.toRadians(b.longitude - a.longitude)
            val h = sin(dLat / 2) * sin(dLat / 2) +
                cos(lat1) * cos(lat2) * sin(dLon / 2) * sin(dLon / 2)
            return 2.0 * EARTH_RADIUS_METERS * atan2(sqrt(h), sqrt((1.0 - h).coerceAtLeast(0.0)))
        }

        private fun initialBearing(a: StoryGeoPoint, b: StoryGeoPoint): Double {
            if (distanceMeters(a, b) <= EPSILON) return 0.0
            val lat1 = Math.toRadians(a.latitude)
            val lat2 = Math.toRadians(b.latitude)
            val dLon = Math.toRadians(b.longitude - a.longitude)
            val y = sin(dLon) * cos(lat2)
            val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
            return normalizeDegrees(Math.toDegrees(atan2(y, x)))
        }

        private fun normalizeDegrees(value: Double): Double {
            var normalized = value % 360.0
            if (normalized < 0.0) normalized += 360.0
            return normalized
        }

        private const val EARTH_RADIUS_METERS = 6_371_000.0
    }
}

/** Shortest signed distance between two bearings, in (-180, 180]. */
internal fun bearingDelta(fromDegrees: Double, toDegrees: Double): Double {
    var delta = (toDegrees - fromDegrees) % 360.0
    if (delta > 180.0) delta -= 360.0
    if (delta <= -180.0) delta += 360.0
    return delta
}

internal fun blendBearing(fromDegrees: Double, toDegrees: Double, fraction: Double): Double {
    val blended = fromDegrees + bearingDelta(fromDegrees, toDegrees) * fraction.coerceIn(0.0, 1.0)
    var normalized = blended % 360.0
    if (normalized < 0.0) normalized += 360.0
    return normalized
}

/** Linear interpolation that keeps the result finite even for huge inputs. */
internal fun lerp(from: Double, to: Double, fraction: Double): Double = from + (to - from) * fraction.coerceIn(0.0, 1.0)

internal fun lerp(from: Float, to: Float, fraction: Float): Float = from + (to - from) * fraction.coerceIn(0f, 1f)

internal fun normalizeBearing(degrees: Double): Double {
    var normalized = degrees % 360.0
    if (normalized < 0.0) normalized += 360.0
    return normalized
}
