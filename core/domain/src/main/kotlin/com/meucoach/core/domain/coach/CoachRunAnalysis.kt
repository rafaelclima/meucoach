package com.meucoach.core.domain.coach

import com.meucoach.core.domain.feedback.SessionComparison
import com.meucoach.core.domain.insights.ActivityInsight
import com.meucoach.core.domain.insights.ActivityInsightTone
import com.meucoach.core.domain.insights.ActivityInsightsCalculator
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.readiness.ReadinessResult
import com.meucoach.core.model.ActivityLap
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySample
import com.meucoach.core.model.DailyCheckIn
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import java.time.LocalDate
import kotlin.math.roundToInt

/** Facts the run analysis tried to cover but the source did not have. */
enum class CoachMissingFact {
    DISTANCE,
    AVERAGE_PACE,
    SPLITS,
    HALVES,
    HEART_RATE,
    CADENCE,
    ELEVATION,
    MOVING_TIME,
    COMPARISON,
    READINESS,
    CHECK_IN,
    NEXT_SESSION,
}

/**
 * Read-only data the source hands to the pure analysis calculator (F1b loads
 * it from Room). It deliberately has no name, GPS or raw samples beyond what
 * the split calculator needs on-device.
 */
data class CoachRunInput(
    val activityId: String,
    val date: LocalDate,
    val sport: Sport,
    val durationSec: Int,
    val movingTimeSec: Int? = null,
    /** Null when the source file had no distance (ADR 0101); never a fake zero. */
    val distanceM: Double? = null,
    val averagePace: Pace? = null,
    val averageHeartRate: Int? = null,
    val maxHeartRate: Int? = null,
    val averageCadenceSpm: Int? = null,
    val elevationGainM: Double? = null,
    val laps: List<ActivityLap> = emptyList(),
    val samples: List<ActivitySample> = emptyList(),
    val comparison: SessionComparison? = null,
    val readiness: ReadinessResult? = null,
    val checkIn: DailyCheckIn? = null,
    val nextSession: PlannedSession? = null,
    /** Where the run happened (ADR 0085); UNKNOWN when unstated. Shapes insight copy only. */
    val modality: ActivityModality = ActivityModality.UNKNOWN,
    /** Stage context (ADR 0087); Start suppresses pace/FC framing. */
    val stage: CoachStageContext = CoachStageContext.STANDARD,
) {
    init {
        require(activityId.isNotBlank()) { "Activity id must not be blank" }
        require(durationSec > 0) { "Duration must be positive" }
        require(distanceM == null || (distanceM.isFinite() && distanceM >= 0.0)) {
            "Distance must be null or finite and non-negative"
        }
        require(movingTimeSec == null || movingTimeSec > 0) { "Moving time must be positive when present" }
        require(averageHeartRate == null || averageHeartRate in 30..250) { "Average heart rate out of range" }
        require(maxHeartRate == null || maxHeartRate in 30..250) { "Max heart rate out of range" }
        require(averageCadenceSpm == null || averageCadenceSpm > 0) { "Cadence must be positive when present" }
        require(elevationGainM == null || elevationGainM >= 0.0) { "Elevation gain must not be negative" }
    }
}

/**
 * Descriptive first/second half comparison. A positive pace change means the
 * second half was slower; a positive heart-rate change means it was higher.
 * Nothing here judges quality or creates a physiological rule.
 */
data class CoachRunHalves(
    val firstPace: Pace,
    val secondPace: Pace,
    val paceChangePercent: Int,
    val firstAverageHeartRate: Int?,
    val secondAverageHeartRate: Int?,
    val heartRateChangePercent: Int?,
    val firstDistanceKm: Double,
    val secondDistanceKm: Double,
    val firstDurationSec: Int,
    val secondDurationSec: Int,
)

/**
 * Deterministic reading of one finished run (ADR 0078 §2.4).
 *
 * The card is the source of truth; the narrative only interprets it. Every
 * field either exists in the activity/prescription or is explicitly listed in
 * [missing]. Pace/FC are executed values; targets stay in [comparison].
 */
data class CoachRunAnalysis(
    val activityId: String,
    val date: LocalDate,
    val sport: Sport,
    val durationSec: Int,
    val movingTimeSec: Int?,
    /** Null when the file had no distance (ADR 0101); never a fake zero. */
    val distanceKm: Double?,
    val averagePace: Pace?,
    val bestPace: Pace?,
    val averageHeartRate: Int?,
    val maxHeartRate: Int?,
    val averageCadenceSpm: Int?,
    val elevationGainM: Double?,
    val splits: List<CoachRunSplit>,
    val halves: CoachRunHalves?,
    val comparison: SessionComparison?,
    val insights: List<ActivityInsight>,
    val readiness: ReadinessResult?,
    val checkIn: DailyCheckIn?,
    val nextSession: PlannedSession?,
    val missing: Set<CoachMissingFact>,
    val stage: CoachStageContext = CoachStageContext.STANDARD,
) {
    /** Short deterministic fallback lines built from existing insights. */
    val wentWell: List<String>
        get() = insights.filter { it.tone == ActivityInsightTone.POSITIVE }.map { it.message }

    /** Short deterministic fallback lines built from existing warnings. */
    val watch: List<String>
        get() = insights.filter { it.tone == ActivityInsightTone.WARNING }.map { it.message }

    /** Repeats the existing next session; it never prescribes a new one. */
    val applyNext: List<String>
        get() = nextSession?.let { session ->
            listOf("${session.title}${session.durationMin?.let { ", $it min" } ?: ""}.")
        } ?: emptyList()
}

object CoachRunAnalysisCalculator {
    private const val METERS_PER_KM = 1_000.0

    fun calculate(input: CoachRunInput): CoachRunAnalysis {
        val distanceKm = input.distanceM?.let { it / METERS_PER_KM }
        val splitResult = RunSplitCalculator.calculate(
            laps = input.laps,
            samples = input.samples,
            totalDurationSec = input.durationSec,
            totalDistanceM = input.distanceM,
        )
        val averagePace = input.averagePace ?: distanceKm?.let { paceOf(input.durationSec, it) }
        val completePaces = splitResult.splits.filterNot { it.isPartial }.mapNotNull { it.pace }
        val bestPace = (completePaces.ifEmpty { splitResult.splits.mapNotNull { it.pace } })
            .minByOrNull { it.secondsPerKm }
        val halves = halves(splitResult.splits)
        val insights = ActivityInsightsCalculator().calculate(
            laps = splitResult.splits.map { it.toLap() },
            modality = input.modality,
        )
        val missing = buildSet {
            addAll(splitResult.missing)
            if (input.distanceM == null || input.distanceM <= 0.0) add(CoachMissingFact.DISTANCE)
            if (averagePace == null) add(CoachMissingFact.AVERAGE_PACE)
            if (splitResult.splits.isEmpty()) add(CoachMissingFact.SPLITS)
            if (halves == null) add(CoachMissingFact.HALVES)
            if (input.averageHeartRate == null && input.maxHeartRate == null) {
                add(CoachMissingFact.HEART_RATE)
            }
            if (input.averageCadenceSpm == null) add(CoachMissingFact.CADENCE)
            if (input.elevationGainM == null) add(CoachMissingFact.ELEVATION)
            if (input.movingTimeSec == null) add(CoachMissingFact.MOVING_TIME)
            if (input.comparison == null) add(CoachMissingFact.COMPARISON)
            if (input.readiness == null) add(CoachMissingFact.READINESS)
            if (input.checkIn == null) add(CoachMissingFact.CHECK_IN)
            if (input.nextSession == null) add(CoachMissingFact.NEXT_SESSION)
        }
        return CoachRunAnalysis(
            activityId = input.activityId,
            date = input.date,
            sport = input.sport,
            durationSec = input.durationSec,
            movingTimeSec = input.movingTimeSec,
            distanceKm = distanceKm,
            averagePace = averagePace,
            bestPace = bestPace,
            averageHeartRate = input.averageHeartRate,
            maxHeartRate = input.maxHeartRate,
            averageCadenceSpm = input.averageCadenceSpm,
            elevationGainM = input.elevationGainM,
            splits = splitResult.splits,
            halves = halves,
            comparison = input.comparison,
            insights = insights,
            readiness = input.readiness,
            checkIn = input.checkIn,
            nextSession = input.nextSession,
            missing = missing,
            stage = input.stage,
        )
    }

    private fun halves(splits: List<CoachRunSplit>): CoachRunHalves? {
        if (splits.size < 2) return null
        val midpoint = (splits.size + 1) / 2
        val first = aggregate(splits.take(midpoint))
        val second = aggregate(splits.drop(midpoint))
        return if (first == null || second == null) null else combineHalves(first, second)
    }

    private fun combineHalves(first: HalfAggregate, second: HalfAggregate): CoachRunHalves? {
        val firstPace = first.pace ?: return null
        val secondPace = second.pace ?: return null
        val paceChangePercent = (
            (secondPace.secondsPerKm - firstPace.secondsPerKm) * 100.0 /
                firstPace.secondsPerKm
            ).roundToInt()
        val heartRateChangePercent =
            if (first.averageHeartRate != null && second.averageHeartRate != null) {
                (
                    (second.averageHeartRate - first.averageHeartRate) * 100.0 /
                        first.averageHeartRate
                    ).roundToInt()
            } else {
                null
            }
        return CoachRunHalves(
            firstPace = firstPace,
            secondPace = secondPace,
            paceChangePercent = paceChangePercent,
            firstAverageHeartRate = first.averageHeartRate,
            secondAverageHeartRate = second.averageHeartRate,
            heartRateChangePercent = heartRateChangePercent,
            firstDistanceKm = first.distanceKm,
            secondDistanceKm = second.distanceKm,
            firstDurationSec = first.durationSec,
            secondDurationSec = second.durationSec,
        )
    }

    private fun aggregate(splits: List<CoachRunSplit>): HalfAggregate? {
        if (splits.isEmpty()) return null
        val durationSec = splits.sumOf { it.durationSec }
        val distanceKm = splits.sumOf { it.distanceKm }
        if (durationSec <= 0 || distanceKm <= 0.0) return null
        var heartRateWeighted = 0.0
        var heartRateDuration = 0
        splits.forEach { split ->
            val heartRate = split.averageHeartRate
            if (heartRate != null && split.durationSec > 0) {
                heartRateWeighted += heartRate * split.durationSec
                heartRateDuration += split.durationSec
            }
        }
        return HalfAggregate(
            pace = Pace.fromSecondsPerKm((durationSec / distanceKm).roundToInt()),
            averageHeartRate = if (heartRateDuration > 0) {
                (heartRateWeighted / heartRateDuration).roundToInt()
            } else {
                null
            },
            distanceKm = distanceKm,
            durationSec = durationSec,
        )
    }

    private fun CoachRunSplit.toLap(): ActivityLap = ActivityLap(
        index = (index - 1).coerceAtLeast(0),
        durationSec = durationSec,
        distanceM = distanceKm * METERS_PER_KM,
        averageHeartRate = averageHeartRate,
        maxHeartRate = maxHeartRate,
        elevationGainM = elevationGainM,
    )

    private fun paceOf(durationSec: Int, distanceKm: Double): Pace? {
        if (durationSec <= 0 || distanceKm <= 0.0) return null
        val secondsPerKm = (durationSec / distanceKm).roundToInt()
        return secondsPerKm.takeIf { it > 0 }?.let(Pace::fromSecondsPerKm)
    }

    private data class HalfAggregate(
        val pace: Pace?,
        val averageHeartRate: Int?,
        val distanceKm: Double,
        val durationSec: Int,
    )
}
