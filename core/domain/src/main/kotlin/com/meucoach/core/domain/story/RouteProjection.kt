package com.meucoach.core.domain.story

import com.meucoach.core.model.ActivitySample
import com.meucoach.core.model.haversineMeters
import com.meucoach.core.model.sanitizeSampleCoordinates
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max

/** One normalized route vertex: x and y in [0,1], canvas coordinates. */
data class RoutePoint(val x: Float, val y: Float)

/** Whole-kilometre mark along the route, already projected to canvas coordinates. */
data class RouteKmMark(val km: Int, val x: Float, val y: Float)

data class RouteData(
    val points: List<RoutePoint>,
    val kmMarks: List<RouteKmMark> = emptyList(),
    /** Altitudes sampled along the route, normalized to 0..1; empty without relevant relief. */
    val elevationProfile: List<Float> = emptyList(),
) {
    val start: RoutePoint get() = points.first()
    val end: RoutePoint get() = points.last()
}

/**
 * Projects GPS samples into normalized [0,1] coordinates for an offline drawing.
 *
 * Uses an equirectangular approximation, which is accurate enough for a single
 * run and avoids map tiles, network access or a new map dependency. The pure
 * projection lives in the domain so the story planner, the preview and the
 * detail screen share the exact same geometry.
 *
 * Kilometre marks come from the accumulated haversine distance over the
 * sanitized points (interpolated inside the crossed segment, capped at
 * [MAX_KM_MARKS]). The elevation profile is only derived from real sample
 * altitudes and is discarded when the relief is flat (< [MIN_ELEVATION_RANGE_M]).
 */
fun routeData(samples: List<ActivitySample>, maxPoints: Int = 400): RouteData? {
    require(maxPoints > 1) { "maxPoints must be greater than one" }
    val sanitized = sanitizeSampleCoordinates(samples)
    val geo = sanitized.mapNotNull { sample ->
        val latitude = sample.latitude ?: return@mapNotNull null
        val longitude = sample.longitude ?: return@mapNotNull null
        latitude to longitude
    }
    if (geo.size < 2) return null

    val step = ceil(geo.size.toDouble() / maxPoints).toInt().coerceAtLeast(1)
    val sampled = buildList {
        geo.forEachIndexed { index, point ->
            if (index % step == 0) add(point)
        }
        if (lastOrNull() != geo.last()) add(geo.last())
    }

    val minLat = sampled.minOf { it.first }
    val maxLat = sampled.maxOf { it.first }
    val minLon = sampled.minOf { it.second }
    val maxLon = sampled.maxOf { it.second }
    if (abs(maxLat - minLat) < EPSILON && abs(maxLon - minLon) < EPSILON) return null

    val meanLatRadians = Math.toRadians((minLat + maxLat) / 2.0)
    val lonScale = cos(meanLatRadians).coerceAtLeast(MIN_LON_SCALE)
    val xs = sampled.map { (it.second - minLon) * lonScale }
    val ys = sampled.map { it.first - minLat }
    val spanX = xs.max()
    val spanY = ys.max()
    val scale = max(spanX, spanY).coerceAtLeast(EPSILON)
    val offsetX = (1.0 - spanX / scale) / 2.0
    val offsetY = (1.0 - spanY / scale) / 2.0

    fun normalize(latitude: Double, longitude: Double): RoutePoint = RoutePoint(
        // Canvas y grows down; invert so north points up.
        x = (offsetX + ((longitude - minLon) * lonScale) / scale).toFloat(),
        y = (1.0 - (offsetY + (latitude - minLat) / scale)).toFloat(),
    )

    return RouteData(
        points = sampled.map { (latitude, longitude) -> normalize(latitude, longitude) },
        kmMarks = kmMarksFor(geo) { latitude, longitude -> normalize(latitude, longitude) },
        elevationProfile = elevationProfileFor(sanitized, maxPoints),
    )
}

private fun kmMarksFor(
    points: List<Pair<Double, Double>>,
    normalize: (Double, Double) -> RoutePoint,
): List<RouteKmMark> {
    if (points.size < 2) return emptyList()
    val cumulative = DoubleArray(points.size)
    for (index in 1 until points.size) {
        val (previousLat, previousLon) = points[index - 1]
        val (currentLat, currentLon) = points[index]
        cumulative[index] = cumulative[index - 1] +
            haversineMeters(previousLat, previousLon, currentLat, currentLon)
    }
    val totalMeters = cumulative.last()
    val fullKilometers = floor(totalMeters / 1_000.0 + KM_COUNT_EPSILON).toInt().coerceAtMost(MAX_KM_MARKS)
    if (fullKilometers <= 0) return emptyList()
    var segment = 1
    return (1..fullKilometers).mapNotNull { km ->
        val target = (km * 1_000.0).coerceAtMost(totalMeters)
        while (segment < cumulative.size && cumulative[segment] < target) segment++
        if (segment >= cumulative.size) return@mapNotNull null
        val startDistance = cumulative[segment - 1]
        val endDistance = cumulative[segment]
        val fraction = if (endDistance > startDistance) {
            ((target - startDistance) / (endDistance - startDistance)).coerceIn(0.0, 1.0)
        } else {
            0.0
        }
        val (startLat, startLon) = points[segment - 1]
        val (endLat, endLon) = points[segment]
        val point = normalize(
            startLat + (endLat - startLat) * fraction,
            startLon + (endLon - startLon) * fraction,
        )
        RouteKmMark(
            km = km,
            x = point.x.coerceIn(0f, 1f),
            y = point.y.coerceIn(0f, 1f),
        )
    }
}

private fun elevationProfileFor(samples: List<ActivitySample>, maxPoints: Int): List<Float> {
    val altitudes = samples.mapNotNull { it.altitudeM }
    if (altitudes.size < 2) return emptyList()
    val min = altitudes.min()
    val max = altitudes.max()
    if (max - min < MIN_ELEVATION_RANGE_M) return emptyList()
    val step = ceil(altitudes.size.toDouble() / maxPoints).toInt().coerceAtLeast(1)
    val sampled = buildList {
        altitudes.forEachIndexed { index, altitude ->
            if (index % step == 0) add(altitude)
        }
        if (lastOrNull() != altitudes.last()) add(altitudes.last())
    }
    return sampled.map { altitude ->
        ((altitude - min) / (max - min)).toFloat().coerceIn(0f, 1f)
    }
}

private const val EPSILON = 1e-9
private const val MIN_LON_SCALE = 0.01
private const val KM_COUNT_EPSILON = 1e-3
private const val MAX_KM_MARKS = 100
private const val MIN_ELEVATION_RANGE_M = 1.0
