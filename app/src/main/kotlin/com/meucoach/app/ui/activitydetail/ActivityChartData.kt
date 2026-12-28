package com.meucoach.app.ui.activitydetail

import com.meucoach.core.model.ActivitySample
import kotlin.math.roundToInt

/**
 * One point on the timeline. [paceSecPerKm] is null when the sample has no
 * plausible speed (missing, zero or outside [MIN_PACE_SEC]..[MAX_PACE_SEC]):
 * draw a gap instead of connecting across it. [heartRate] is preserved even
 * when pace is missing.
 */
data class ActivityChartPoint(val offsetSec: Int, val paceSecPerKm: Int?, val heartRate: Int?) {
    val hasPace: Boolean get() = paceSecPerKm != null

    val hasHeartRate: Boolean get() = heartRate != null
}

/** Whole kilometre reached at [offsetSec] on the timeline. */
data class ActivityKmMarker(val km: Int, val offsetSec: Int)

/**
 * Chart series plus the ranges of the values that actually exist.
 * [paceRange] is null when no sample had a plausible pace;
 * [heartRateRange] is null when fewer than two heart-rate values exist.
 * [durationSec] is the real activity duration (never shorter than the last
 * sample offset), so a tail without speed does not shorten the X axis.
 * [kmMarkers] only lists kilometres actually reached by integrating plausible
 * speed over the samples (empty when speed coverage is unreliable).
 */
data class ActivityChartData(
    val points: List<ActivityChartPoint>,
    val paceRange: IntRange?,
    val heartRateRange: IntRange?,
    val durationSec: Int,
    val kmMarkers: List<ActivityKmMarker> = emptyList(),
)

/**
 * Builds the pace/heart-rate timeline from samples.
 *
 * Pace is derived from speed because samples do not carry cumulative distance.
 * Implausible paces become null gaps rather than being clamped silently; heart
 * rate remains plottable without speed. [durationSec] is the activity duration
 * for the X axis (falls back to the last sample offset when null or non-positive,
 * and never truncates the last sample). Sampling keeps at most [maxPoints]
 * points while preserving gap boundaries and the last sample.
 */
fun chartData(samples: List<ActivitySample>, durationSec: Int? = null, maxPoints: Int = 240): ActivityChartData? {
    require(maxPoints > 1) { "maxPoints must be greater than one" }
    if (samples.isEmpty()) return null
    val ordered = samples.sortedBy { it.offsetSec }
    val points = ordered.map { sample ->
        ActivityChartPoint(
            offsetSec = sample.offsetSec,
            paceSecPerKm = paceFromSpeed(sample.speedMps),
            heartRate = sample.heartRate,
        )
    }
    val informativeCount = points.count { it.paceSecPerKm != null || it.heartRate != null }
    if (informativeCount < 2) return null

    val lastOffset = ordered.last().offsetSec
    val requestedDuration = durationSec?.takeIf { it > 0 } ?: lastOffset
    val axisDuration = maxOf(requestedDuration, lastOffset)
    val paces = points.mapNotNull { it.paceSecPerKm }
    val paceRange = if (paces.isEmpty()) null else paces.min()..paces.max()
    val heartRates = points.mapNotNull { it.heartRate }
    val heartRateRange = if (heartRates.size >= 2) heartRates.min()..heartRates.max() else null
    return ActivityChartData(
        points = downsample(points, maxPoints),
        paceRange = paceRange,
        heartRateRange = heartRateRange,
        durationSec = axisDuration,
        kmMarkers = kmMarkers(ordered, axisDuration),
    )
}

/**
 * Kilometre marks derived from cumulative distance over consecutive samples.
 *
 * Each interval integrates the trapezoidal mean speed of its two endpoints
 * (clamped to [durationSec]); an interval with a missing or implausible speed
 * on either side contributes no distance, so a gap never invents a kilometre.
 * Markers exist only for whole kilometres actually reached. As a coverage
 * guard, fewer than [MIN_KM_COVERAGE_RATIO] (50%) of [durationSec] covered by
 * valid speed intervals returns an empty list instead of extrapolating.
 */
fun kmMarkers(samples: List<ActivitySample>, durationSec: Int): List<ActivityKmMarker> {
    if (samples.size < 2 || durationSec <= 0) return emptyList()
    val ordered = samples.sortedBy { it.offsetSec }
    val markers = mutableListOf<ActivityKmMarker>()
    var coveredSec = 0
    var distanceM = 0.0
    var nextKm = 1
    for (index in 0 until ordered.lastIndex) {
        val current = ordered[index]
        val next = ordered[index + 1]
        val start = current.offsetSec
        if (start >= durationSec || nextKm > MAX_KM_MARKERS) break
        val end = minOf(next.offsetSec, durationSec)
        val dt = end - start
        val currentSpeed = plausibleSpeed(current.speedMps)
        val nextSpeed = plausibleSpeed(next.speedMps)
        if (dt > 0 && currentSpeed != null && nextSpeed != null) {
            coveredSec += dt
            val speed = (currentSpeed + nextSpeed) / 2.0
            nextKm = appendKmMarkers(start, end, dt, speed, distanceM, nextKm, markers)
            distanceM += speed * dt
        }
    }
    if (coveredSec.toDouble() / durationSec < MIN_KM_COVERAGE_RATIO) return emptyList()
    return markers
}

private fun appendKmMarkers(
    start: Int,
    end: Int,
    dt: Int,
    speed: Double,
    distanceM: Double,
    nextKm: Int,
    markers: MutableList<ActivityKmMarker>,
): Int {
    val intervalDistanceM = speed * dt
    var km = nextKm
    while (km <= MAX_KM_MARKERS) {
        val targetM = km * METERS_PER_KM
        if (distanceM + intervalDistanceM < targetM) break
        val fraction = if (intervalDistanceM > 0.0) {
            ((targetM - distanceM) / intervalDistanceM).coerceIn(0.0, 1.0)
        } else {
            0.0
        }
        val offset = (start + dt * fraction).roundToInt().coerceIn(start, end)
        markers += ActivityKmMarker(km = km, offsetSec = offset)
        km++
    }
    return km
}

/** Last whole kilometre reached at or before [offsetSec], when km marks are reliable. */
internal fun approxKmAt(offsetSec: Int, markers: List<ActivityKmMarker>): Int? =
    markers.lastOrNull { it.offsetSec <= offsetSec }?.km

private fun plausibleSpeed(speedMps: Double?): Double? = speedMps?.takeIf { paceFromSpeed(it) != null }

private fun paceFromSpeed(speedMps: Double?): Int? {
    if (speedMps == null || !speedMps.isFinite() || speedMps <= 0.0) return null
    val pace = (1_000.0 / speedMps).roundToInt()
    return pace.takeIf { it in MIN_PACE_SEC..MAX_PACE_SEC }
}

private fun downsample(points: List<ActivityChartPoint>, maxPoints: Int): List<ActivityChartPoint> {
    if (points.size <= maxPoints) return points
    val mandatory = sortedSetOf(0, points.lastIndex)
    for (index in 1 until points.size) {
        val previous = points[index - 1]
        val current = points[index]
        if (
            (previous.paceSecPerKm != null) != (current.paceSecPerKm != null) ||
            (previous.heartRate != null) != (current.heartRate != null)
        ) {
            mandatory += index
        }
    }
    if (mandatory.size >= maxPoints) {
        return evenlySampleMandatory(mandatory.toList(), maxPoints).map { points[it] }
    }
    val selected = mandatory.toMutableSet()
    val optionalSlots = maxPoints - selected.size
    if (optionalSlots > 0) {
        val step = points.size.toDouble() / optionalSlots
        for (slot in 0 until optionalSlots) {
            val index = ((slot + 0.5) * step).toInt().coerceIn(0, points.lastIndex)
            selected += index
        }
    }
    return selected.sorted().map { points[it] }
}

/** Last-resort cap when every point is a signal boundary; endpoints win. */
private fun evenlySampleMandatory(indices: List<Int>, limit: Int): List<Int> {
    if (indices.size <= limit) return indices
    val result = linkedSetOf(indices.first())
    if (limit > 2) {
        val inner = indices.subList(1, indices.size - 1)
        val slots = limit - 2
        val step = inner.size.toDouble() / slots
        for (slot in 0 until slots) {
            val innerIndex = ((slot + 0.5) * step).toInt().coerceIn(0, inner.lastIndex)
            result += inner[innerIndex]
        }
    }
    if (limit > 1) result += indices.last()
    return result.toList()
}

private const val MIN_PACE_SEC = 120
private const val MAX_PACE_SEC = 1_800
private const val METERS_PER_KM = 1_000.0
private const val MIN_KM_COVERAGE_RATIO = 0.5
private const val MAX_KM_MARKERS = 200
