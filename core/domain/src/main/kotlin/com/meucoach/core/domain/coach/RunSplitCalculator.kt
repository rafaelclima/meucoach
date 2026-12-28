package com.meucoach.core.domain.coach

import com.meucoach.core.model.ActivityLap
import com.meucoach.core.model.ActivitySample
import com.meucoach.core.model.Pace
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class CoachRunSplitSource {
    LAP,
    SAMPLE,
}

/**
 * One partial of a run: a recorded lap or a kilometre derived from samples.
 *
 * Absent heart rate, cadence or elevation stay `null`; the final partial is
 * flagged instead of being presented as a full kilometre.
 */
data class CoachRunSplit(
    val index: Int,
    val distanceKm: Double,
    val durationSec: Int,
    val pace: Pace?,
    val averageHeartRate: Int? = null,
    val maxHeartRate: Int? = null,
    val elevationGainM: Double? = null,
    val isPartial: Boolean = false,
    val source: CoachRunSplitSource,
) {
    init {
        require(index > 0) { "Split index must be positive" }
        require(distanceKm.isFinite() && distanceKm >= 0.0) { "Split distance must be non-negative" }
        require(durationSec >= 0) { "Split duration must not be negative" }
        require(averageHeartRate == null || averageHeartRate in 30..250) {
            "Split average heart rate out of range"
        }
        require(maxHeartRate == null || maxHeartRate in 30..250) { "Split max heart rate out of range" }
        require(elevationGainM == null || elevationGainM >= 0.0) { "Split elevation must not be negative" }
    }
}

data class RunSplitResult(val splits: List<CoachRunSplit>, val missing: Set<CoachMissingFact>)

/**
 * Pure split calculator for the run analysis (ADR 0078, F1).
 *
 * Laps are the athlete's own segmentation and win when they cover the recorded
 * distance. Otherwise samples are integrated by speed or GPS; no GPS is
 * required (a treadmill only needs speed). When neither source yields a
 * positive distance, the result is empty and declares `SPLITS` missing.
 */
object RunSplitCalculator {
    private const val METERS_PER_KM = 1_000.0
    private const val LAP_PARTIAL_METERS = 950.0
    private const val MIN_SPLIT_DISTANCE_METERS = 1.0
    private const val LAP_COVERAGE_RATIO = 0.98
    private const val MAX_DISTANCE_SCALE_DRIFT = 0.25
    private const val EARTH_RADIUS_M = 6_371_000.0

    fun calculate(
        laps: List<ActivityLap>,
        samples: List<ActivitySample>,
        totalDurationSec: Int,
        totalDistanceM: Double?,
    ): RunSplitResult {
        val lapSplits = fromLaps(laps)
        if (lapSplits.isNotEmpty() && coversDistance(lapSplits, totalDistanceM)) {
            return RunSplitResult(lapSplits, emptySet())
        }
        val sampleSplits = fromSamples(samples, totalDurationSec, totalDistanceM)
        if (sampleSplits.isNotEmpty()) {
            return RunSplitResult(sampleSplits, emptySet())
        }
        if (lapSplits.isNotEmpty()) {
            return RunSplitResult(lapSplits, emptySet())
        }
        return RunSplitResult(emptyList(), setOf(CoachMissingFact.SPLITS))
    }

    private fun coversDistance(lapSplits: List<CoachRunSplit>, totalDistanceM: Double?): Boolean {
        if (totalDistanceM == null || totalDistanceM <= 0.0) return true
        val coveredM = lapSplits.sumOf { it.distanceKm } * METERS_PER_KM
        return coveredM >= totalDistanceM * LAP_COVERAGE_RATIO
    }

    private fun fromLaps(laps: List<ActivityLap>): List<CoachRunSplit> {
        val usable = laps.sortedBy { it.index }
            .filter { (it.distanceM ?: 0.0) > 0.0 && it.durationSec > 0 }
        if (usable.isEmpty()) return emptyList()
        return usable.mapIndexed { position, lap ->
            val distanceM = lap.distanceM ?: 0.0
            CoachRunSplit(
                index = position + 1,
                distanceKm = distanceM / METERS_PER_KM,
                durationSec = lap.durationSec,
                pace = lap.averagePace ?: paceOf(lap.durationSec, distanceM / METERS_PER_KM),
                averageHeartRate = lap.averageHeartRate,
                maxHeartRate = lap.maxHeartRate,
                elevationGainM = lap.elevationGainM,
                isPartial = position == usable.lastIndex && distanceM < LAP_PARTIAL_METERS,
                source = CoachRunSplitSource.LAP,
            )
        }
    }

    private fun fromSamples(
        samples: List<ActivitySample>,
        totalDurationSec: Int,
        totalDistanceM: Double?,
    ): List<CoachRunSplit> {
        val ordered = samples.sortedBy { it.offsetSec }.distinctBy { it.offsetSec }
        if (ordered.size < 2) return emptyList()

        val cumulative = DoubleArray(ordered.size)
        for (index in 1 until ordered.size) {
            cumulative[index] = cumulative[index - 1] +
                distanceBetween(ordered[index - 1], ordered[index])
        }
        val integratedM = cumulative.last()
        if (integratedM <= 0.0) return emptyList()

        val targetM = when {
            totalDistanceM == null || totalDistanceM <= 0.0 -> integratedM
            abs(integratedM - totalDistanceM) / totalDistanceM > MAX_DISTANCE_SCALE_DRIFT -> return emptyList()
            else -> totalDistanceM
        }
        val factor = targetM / integratedM
        for (index in cumulative.indices) {
            cumulative[index] *= factor
        }

        val fullKilometers = (targetM / METERS_PER_KM + 1e-9).toInt()
        val splits = mutableListOf<CoachRunSplit>()
        var previousTime = 0.0
        var previousIndex = 0
        for (kilometer in 1..fullKilometers) {
            val boundaryM = kilometer * METERS_PER_KM
            val endIndex = cumulative.indexOfFirst { it >= boundaryM - 1e-9 }
            if (endIndex <= 0) break
            val startDistanceM = cumulative[endIndex - 1]
            val endDistanceM = cumulative[endIndex]
            val fraction = if (endDistanceM > startDistanceM) {
                ((boundaryM - startDistanceM) / (endDistanceM - startDistanceM)).coerceIn(0.0, 1.0)
            } else {
                0.0
            }
            val endTime = ordered[endIndex - 1].offsetSec +
                (ordered[endIndex].offsetSec - ordered[endIndex - 1].offsetSec) * fraction
            val durationSec = (endTime - previousTime).roundToInt().coerceAtLeast(1)
            val aggregate = aggregate(ordered, previousIndex, endIndex)
            splits += CoachRunSplit(
                index = kilometer,
                distanceKm = 1.0,
                durationSec = durationSec,
                pace = Pace.fromSecondsPerKm(durationSec),
                averageHeartRate = aggregate.averageHeartRate,
                maxHeartRate = aggregate.maxHeartRate,
                elevationGainM = aggregate.elevationGainM,
                source = CoachRunSplitSource.SAMPLE,
            )
            previousTime = endTime
            previousIndex = endIndex
        }

        val remainderM = targetM - fullKilometers * METERS_PER_KM
        if (remainderM > MIN_SPLIT_DISTANCE_METERS) {
            val lastOffset = ordered.last().offsetSec.toDouble()
            val endTime = maxOf(totalDurationSec.toDouble(), lastOffset)
            val durationSec = (endTime - previousTime).roundToInt().coerceAtLeast(1)
            val distanceKm = remainderM / METERS_PER_KM
            val aggregate = aggregate(ordered, previousIndex, ordered.lastIndex)
            splits += CoachRunSplit(
                index = fullKilometers + 1,
                distanceKm = distanceKm,
                durationSec = durationSec,
                pace = paceOf(durationSec, distanceKm),
                averageHeartRate = aggregate.averageHeartRate,
                maxHeartRate = aggregate.maxHeartRate,
                elevationGainM = aggregate.elevationGainM,
                isPartial = true,
                source = CoachRunSplitSource.SAMPLE,
            )
        }
        return splits
    }

    private fun distanceBetween(from: ActivitySample, to: ActivitySample): Double {
        val deltaSec = (to.offsetSec - from.offsetSec).coerceAtLeast(0)
        val fromSpeed = from.speedMps
        val toSpeed = to.speedMps
        val speed = when {
            fromSpeed != null && toSpeed != null -> (fromSpeed + toSpeed) / 2.0
            fromSpeed != null -> fromSpeed
            toSpeed != null -> toSpeed
            else -> null
        }
        val fromLatitude = from.latitude
        val fromLongitude = from.longitude
        val toLatitude = to.latitude
        val toLongitude = to.longitude
        val gps = listOfNotNull(fromLatitude, fromLongitude, toLatitude, toLongitude)
        val byGps = if (gps.size == 4) haversine(gps[0], gps[1], gps[2], gps[3]) else 0.0
        return when {
            deltaSec <= 0 -> 0.0
            speed != null -> speed * deltaSec
            else -> byGps
        }
    }

    private fun haversine(fromLat: Double, fromLon: Double, toLat: Double, toLon: Double): Double {
        val deltaLat = Math.toRadians(toLat - fromLat)
        val deltaLon = Math.toRadians(toLon - fromLon)
        val firstLat = Math.toRadians(fromLat)
        val secondLat = Math.toRadians(toLat)
        val h = sin(deltaLat / 2) * sin(deltaLat / 2) +
            cos(firstLat) * cos(secondLat) * sin(deltaLon / 2) * sin(deltaLon / 2)
        return 2 * EARTH_RADIUS_M * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    private fun aggregate(samples: List<ActivitySample>, fromIndex: Int, toIndex: Int): SplitAggregate {
        val start = fromIndex.coerceIn(0, samples.lastIndex)
        val end = (toIndex + 1).coerceIn(start + 1, samples.size)
        val slice = samples.subList(start, end)
        val heartRates = slice.mapNotNull { it.heartRate }
        val altitudes = slice.mapNotNull { it.altitudeM }
        val elevationGain = if (altitudes.size >= 2) {
            altitudes.zipWithNext().sumOf { (previous, current) -> (current - previous).coerceAtLeast(0.0) }
        } else {
            null
        }
        return SplitAggregate(
            averageHeartRate = heartRates.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
            maxHeartRate = heartRates.maxOrNull(),
            elevationGainM = elevationGain,
        )
    }

    private fun paceOf(durationSec: Int, distanceKm: Double): Pace? {
        if (durationSec <= 0 || distanceKm <= 0.0) return null
        val secondsPerKm = (durationSec / distanceKm).roundToInt()
        return secondsPerKm.takeIf { it > 0 }?.let(Pace::fromSecondsPerKm)
    }

    private data class SplitAggregate(val averageHeartRate: Int?, val maxHeartRate: Int?, val elevationGainM: Double?)
}
