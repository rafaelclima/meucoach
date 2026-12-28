package com.meucoach.core.data.health

import androidx.health.connect.client.records.ExerciseSessionRecord
import com.meucoach.core.model.ActivityLap
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import com.meucoach.core.model.deriveModality
import com.meucoach.core.model.modalitySourceForParser
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** One heart-rate sample carried from the adapter (already origin-filtered). */
data class HealthExerciseHrSample(val time: Instant, val bpm: Int)

/**
 * One Health Connect session plus its aggregates, all filtered to the
 * session's own data origin by the adapter (ADR 0105).
 */
data class HealthExerciseCandidate(
    val session: ExerciseSessionRecord,
    val distanceM: Double?,
    val averageHeartRate: Int?,
    val maxHeartRate: Int?,
    val calories: Int?,
    val heartRateSamples: List<HealthExerciseHrSample> = emptyList(),
)

enum class HealthExerciseSkip {
    NON_RUNNING,
    INVALID_DURATION,
    FUTURE,
    NO_DISTANCE,
}

sealed interface HealthExerciseMapping {
    data class Mapped(val activity: ImportedActivity) : HealthExerciseMapping

    data class Skipped(val reason: HealthExerciseSkip) : HealthExerciseMapping
}

/**
 * Pure mapper (ADR 0105): sport filter, window/duration sanity, distance
 * evidence (aggregate, else lap lengths), heart-rate plausibility and the
 * stable `(origin, id)` identity. A session with no distance evidence is
 * skipped — recording 0.0 would assert a measured zero and break the semantic
 * dedup against the FIT file of the same run.
 */
object HealthConnectExerciseMapper {
    const val PARSER_VERSION = "health-connect-1.1.0"

    fun map(candidate: HealthExerciseCandidate, now: Instant): HealthExerciseMapping {
        val session = candidate.session
        val sport = when (session.exerciseType) {
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING -> Sport.RUNNING
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> Sport.TREADMILL
            else -> null
        }
        val durationSec = ChronoUnit.SECONDS.between(session.startTime, session.endTime)
        val laps = validLaps(session)
        val distanceM = candidate.distanceM?.takeIf { it > 0.0 }
            ?: laps.sumOf { it.distanceM }.takeIf { it > 0.0 }
        val skipReason = when {
            sport == null -> HealthExerciseSkip.NON_RUNNING

            session.startTime.isAfter(now) -> HealthExerciseSkip.FUTURE

            durationSec < MIN_DURATION_SEC || durationSec > Int.MAX_VALUE ->
                HealthExerciseSkip.INVALID_DURATION

            distanceM == null -> HealthExerciseSkip.NO_DISTANCE

            else -> null
        }
        if (skipReason != null || sport == null || distanceM == null) {
            return HealthExerciseMapping.Skipped(skipReason ?: HealthExerciseSkip.INVALID_DURATION)
        }

        val validSamples = candidate.heartRateSamples.filter { it.bpm in MIN_BPM..MAX_BPM }
        val modality = deriveModality(sport, subSport = null, hasRealRoute = false)
        return HealthExerciseMapping.Mapped(
            ImportedActivity(
                source = ActivitySource.HEALTH_CONNECT,
                sport = sport,
                startTime = session.startTime,
                durationSec = durationSec.toInt(),
                distanceM = distanceM,
                sourceId = sourceId(session),
                movingTimeSec = null,
                averageHeartRate = candidate.averageHeartRate?.takeIf { it in MIN_BPM..MAX_BPM },
                maxHeartRate = candidate.maxHeartRate?.takeIf { it in MIN_BPM..MAX_BPM },
                averagePace = paceFor(durationSec.toInt(), distanceM),
                calories = candidate.calories?.takeIf { it >= 0 },
                laps = laps.mapIndexed { index, lap -> lap.toCanonical(index, validSamples) },
                samples = emptyList(),
                parserVersion = PARSER_VERSION,
                modality = modality,
                modalitySource = modalitySourceForParser(modality),
            ),
        )
    }

    private data class RawLap(val startTime: Instant, val endTime: Instant, val distanceM: Double)

    private fun validLaps(session: ExerciseSessionRecord): List<RawLap> {
        val laps = session.laps
        if (laps.isEmpty() || laps.any { it.length == null }) return emptyList()
        return laps
            .sortedBy { it.startTime }
            .map { lap ->
                RawLap(
                    startTime = lap.startTime,
                    endTime = lap.endTime,
                    distanceM = lap.length?.inMeters ?: 0.0,
                )
            }
            .filter { it.distanceM > 0.0 }
    }

    private fun RawLap.toCanonical(index: Int, samples: List<HealthExerciseHrSample>): ActivityLap {
        val durationSec = ChronoUnit.SECONDS.between(startTime, endTime).toInt().coerceAtLeast(0)
        val inside = samples.filter { sample -> !sample.time.isBefore(startTime) && !sample.time.isAfter(endTime) }
        return ActivityLap(
            index = index,
            durationSec = durationSec,
            distanceM = distanceM,
            startTime = startTime,
            averageHeartRate = inside.map { it.bpm }.takeIf { it.isNotEmpty() }
                ?.average()?.roundToInt(),
            maxHeartRate = inside.maxOfOrNull { it.bpm },
            averagePace = paceFor(durationSec, distanceM),
        )
    }

    private fun paceFor(durationSec: Int, distanceM: Double): Pace? {
        if (durationSec <= 0 || distanceM <= 0.0) return null
        val secondsPerKm = (durationSec / (distanceM / 1_000.0)).roundToInt()
        return secondsPerKm.takeIf { it > 0 }?.let(Pace::fromSecondsPerKm)
    }

    private fun sourceId(session: ExerciseSessionRecord): String {
        // Real records always carry the writer package; blank only happens in
        // factory-built test fixtures, where a stable segment beats an empty one.
        val origin = session.metadata.dataOrigin.packageName.takeIf { it.isNotBlank() } ?: "health-connect"
        val id = session.metadata.id
        return if (id.isNotBlank()) {
            "$origin:$id"
        } else {
            "$origin:${session.startTime.epochSecond}:${session.endTime.epochSecond}"
        }
    }

    private const val MIN_BPM = 30
    private const val MAX_BPM = 250

    /** Sub-minute sessions are auto-detect fragments, never runs (device evidence). */
    private const val MIN_DURATION_SEC = 60L
}
