package com.meucoach.core.data.coach.gateway

import com.meucoach.core.domain.coach.CoachRunSplit
import com.meucoach.core.domain.coach.gateway.ActivitySeriesBucketDto
import com.meucoach.core.model.ActivitySample
import kotlin.math.roundToInt

/**
 * Bucket aggregation for `get_activity_series` (CL-02b). Formatting only: no
 * physiological rule lives here. Kilometre pace/HR/elevation come from the
 * pure [com.meucoach.core.domain.coach.RunSplitCalculator] splits; cadence is
 * averaged from the decoded samples inside each split window. Five-minute
 * buckets aggregate the samples directly. Lat/lon are never read into a DTO
 * field (GPS is used by the split calculator only inside the domain, exactly
 * as the deterministic analysis already does on-device).
 */
internal object ActivitySeriesAggregation {

    private const val FIVE_MINUTES_SEC = 300

    fun fromKilometreSplits(
        splits: List<CoachRunSplit>,
        samples: List<ActivitySample>,
    ): List<ActivitySeriesBucketDto> {
        var cumulativeSec = 0
        return splits.mapIndexed { position, split ->
            val startSec = cumulativeSec
            val endSec = startSec + split.durationSec
            val isLast = position == splits.lastIndex
            val window = samples.filter { sample ->
                sample.offsetSec >= startSec && if (isLast) sample.offsetSec <= endSec else sample.offsetSec < endSec
            }
            cumulativeSec = endSec
            ActivitySeriesBucketDto(
                index = split.index,
                startOffsetSec = startSec,
                distanceKm = split.distanceKm,
                distanceM = split.distanceKm * 1_000.0,
                durationSec = split.durationSec,
                paceSecPerKm = split.pace?.secondsPerKm,
                averageHeartRate = split.averageHeartRate,
                averageCadenceSpm = window.mapNotNull { it.cadenceSpm }.averageOrNullInt(),
                elevationGainM = split.elevationGainM,
                sampleCount = window.size,
                isPartial = split.isPartial,
            )
        }
    }

    fun fromFiveMinutes(samples: List<ActivitySample>): List<ActivitySeriesBucketDto> {
        val ordered = samples.sortedBy { it.offsetSec }
        if (ordered.isEmpty()) return emptyList()

        val buckets = linkedMapOf<Int, FiveMinuteBucket>()
        ordered.groupBy { it.offsetSec / FIVE_MINUTES_SEC }.forEach { (key, inBucket) ->
            buckets[key] = FiveMinuteBucket(samples = inBucket)
        }
        ordered.zipWithNext().forEach { (from, to) ->
            val bucket = buckets.getValue(from.offsetSec / FIVE_MINUTES_SEC)
            val deltaSec = (to.offsetSec - from.offsetSec).coerceAtLeast(0)
            bucket.durationSec += deltaSec
            val fromSpeed = from.speedMps
            val toSpeed = to.speedMps
            val speed = when {
                fromSpeed != null && toSpeed != null -> (fromSpeed + toSpeed) / 2.0
                else -> fromSpeed ?: toSpeed
            }
            if (speed != null) {
                bucket.distanceM += speed * deltaSec
                bucket.hasDistance = true
            }
            val fromAltitude = from.altitudeM
            val toAltitude = to.altitudeM
            if (fromAltitude != null && toAltitude != null) {
                bucket.elevationGainM += (toAltitude - fromAltitude).coerceAtLeast(0.0)
                bucket.hasElevation = true
            }
        }
        val lastKey = buckets.keys.max()
        return buckets.entries.sortedBy { it.key }.map { (key, bucket) ->
            val distanceM = bucket.distanceM.takeIf { bucket.hasDistance }
            val pace = if (distanceM != null && distanceM > 0.0 && bucket.durationSec > 0) {
                (bucket.durationSec / (distanceM / 1_000.0)).roundToInt().takeIf { it > 0 }
            } else {
                null
            }
            ActivitySeriesBucketDto(
                index = key + 1,
                startOffsetSec = key * FIVE_MINUTES_SEC,
                distanceM = distanceM,
                durationSec = bucket.durationSec,
                paceSecPerKm = pace,
                averageHeartRate = bucket.samples.mapNotNull { it.heartRate }.averageOrNullInt(),
                averageCadenceSpm = bucket.samples.mapNotNull { it.cadenceSpm }.averageOrNullInt(),
                elevationGainM = bucket.elevationGainM.takeIf { bucket.hasElevation },
                sampleCount = bucket.samples.size,
                isPartial = key == lastKey && bucket.durationSec < FIVE_MINUTES_SEC,
            )
        }
    }

    private class FiveMinuteBucket(val samples: List<ActivitySample>) {
        var durationSec: Int = 0
        var distanceM: Double = 0.0
        var hasDistance: Boolean = false
        var elevationGainM: Double = 0.0
        var hasElevation: Boolean = false
    }

    private fun List<Int>.averageOrNullInt(): Int? = takeIf { it.isNotEmpty() }?.average()?.roundToInt()
}
