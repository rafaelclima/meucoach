package com.meucoach.core.domain.feedback

import com.meucoach.core.domain.insights.ActivityInsight
import com.meucoach.core.domain.insights.ActivityInsightRules
import com.meucoach.core.domain.insights.ActivityInsightTone
import com.meucoach.core.domain.prescription.QualityKind
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.ExecutionSource
import com.meucoach.core.model.Pace
import com.meucoach.core.model.SessionExecution
import kotlin.math.roundToInt

/** Adherence stars of one planned session (ADR 0111), never a performance judgement. */
@JvmInline
value class WorkoutStars(val value: Int) {
    init {
        require(value in MIN_STARS..MAX_STARS) { "Workout stars must be between 1 and 5" }
    }

    companion object {
        const val MIN_STARS = 1
        const val MAX_STARS = 5
    }
}

/** The four adherence readings of `R-FEEDBACK-02`. */
enum class WorkoutDimension {
    VOLUME,
    TARGET_INTENSITY,
    PERCEIVED_EFFORT,
    PACING_STABILITY,
}

/** Whether a dimension could be measured; absence is never scored as zero. */
enum class DimensionStatus {
    MEASURED,
    NOT_MEASURED,
}

/** Why a session received no stars. Exactly one holds whenever `stars` is null. */
enum class NotGradedReason {
    FREE_RUN_NO_TARGET,
    INSUFFICIENT_DIMENSIONS,
    MANUAL_EVIDENCE_V1,
    NOT_A_COMPLETED_SESSION,
}

/**
 * Structured motives behind a grade or its absence. The domain stays free of
 * pt-BR copy: the UI maps each motive to its wording (ADR 0111).
 */
enum class WorkoutFeedbackReason {
    VOLUME_WITHIN_PLAN,
    VOLUME_NEAR_PLAN,
    VOLUME_OUTSIDE_PLAN,
    TARGET_INTENSITY_WITHIN,
    TARGET_INTENSITY_OFF_TARGET,
    PERCEIVED_EFFORT_WITHIN,
    PERCEIVED_EFFORT_OFF_TARGET,
    PACING_STABLE,
    PACING_NEUTRAL,
    PACING_FADE,
    UNMEASURED_TARGET_LIMITS_STARS,
    INTERVAL_AGGREGATE_LIMITS_STARS,
    EASY_LONG_INTENSITY_ABOVE_LIMITS_STARS,
    VOLUME_AND_INTENSITY_ABOVE_LIMITS_STARS,
    NOT_GRADED_FREE_RUN,
    NOT_GRADED_INSUFFICIENT_DIMENSIONS,
    NOT_GRADED_MANUAL_EVIDENCE,
    NOT_GRADED_NOT_COMPLETED,
}

/** Score of one dimension: 0–2 points when measured, `null` points when not. */
data class WorkoutDimensionScore(
    val dimension: WorkoutDimension,
    val status: DimensionStatus,
    val points: Int?,
    val weight: Int,
) {
    init {
        require(weight > 0) { "Dimension weight must be positive" }
        require((status == DimensionStatus.NOT_MEASURED) == (points == null)) {
            "Unmeasured dimensions carry no points and measured ones must carry them"
        }
        require(points == null || points in MIN_POINTS..MAX_POINTS) { "Dimension points must be between 0 and 2" }
    }

    companion object {
        const val MIN_POINTS = 0
        const val MAX_POINTS = 2
    }
}

/**
 * What was actually executed, reduced to what the comparison and the grade
 * measure. Built from an imported activity or a session execution; the
 * [qualityKind] is not carried by `ComparisonPlan` (ADR 0111 §2.3), so callers
 * that know the planned session pass it explicitly.
 */
data class ExecutedWorkout(
    val durationSec: Int,
    val distanceM: Double?,
    val averagePace: Pace?,
    val averageHeartRate: Int?,
    val rpe: Int?,
    val source: ExecutionSource,
    val modality: ActivityModality,
    val qualityKind: QualityKind? = null,
    /** False only for an explicitly unfinished execution; persisted records are completed. */
    val completed: Boolean = true,
) {
    init {
        require(durationSec > 0) { "Executed duration must be positive" }
        require(distanceM == null || (distanceM.isFinite() && distanceM >= 0.0)) {
            "Executed distance must be null or finite and non-negative"
        }
        require(averageHeartRate == null || averageHeartRate in 30..250) { "Executed heart rate out of range" }
        require(rpe == null || rpe in 1..10) { "RPE must be between 1 and 10" }
    }

    companion object {
        /** Mirrors [SessionComparisonCalculator.compare] over an activity summary. */
        fun from(activity: ActivitySummary, rpe: Int? = null, qualityKind: QualityKind? = null): ExecutedWorkout =
            ExecutedWorkout(
                durationSec = activity.durationSec,
                distanceM = if (activity.hasDistance) activity.distance.meters else null,
                averagePace = activity.averagePace ?: activity.calculatedPace,
                averageHeartRate = activity.averageHeartRate,
                rpe = rpe,
                source = if (activity.source == ActivitySource.MANUAL) {
                    ExecutionSource.MANUAL
                } else {
                    ExecutionSource.ACTIVITY
                },
                modality = activity.modality,
                qualityKind = qualityKind,
            )

        /** Mirrors a session execution; executions carry no heart rate, so it stays absent. */
        fun from(execution: SessionExecution, qualityKind: QualityKind? = null): ExecutedWorkout = ExecutedWorkout(
            durationSec = execution.durationSec,
            distanceM = execution.distanceM,
            averagePace = execution.distanceM
                ?.takeIf { it > 0.0 }
                ?.let { meters -> Pace.fromSecondsPerKm((execution.durationSec / (meters / 1_000.0)).roundToInt()) },
            averageHeartRate = null,
            rpe = execution.rpe,
            source = execution.source,
            modality = execution.modality,
            qualityKind = qualityKind,
        )
    }
}

/**
 * Adherence grade of one session (ADR 0111, `R-FEEDBACK-02`).
 *
 * Exactly one of [stars] and [notGradedReason] is set. [confidence] is derived
 * from the underlying comparison; missing signals renormalize the grade and
 * never subtract points.
 */
data class WorkoutFeedback(
    val stars: WorkoutStars?,
    val notGradedReason: NotGradedReason?,
    val dimensions: List<WorkoutDimensionScore>,
    val reasons: List<WorkoutFeedbackReason>,
    val confidence: DataConfidence,
    val evidenceIds: List<String> = EVIDENCE_IDS,
    val ruleId: String = RULE_ID,
    val engineVersion: String = ENGINE_VERSION,
) {
    init {
        require((stars == null) != (notGradedReason == null)) {
            "Exactly one of stars and not-graded reason must be set"
        }
        require(dimensions.map { it.dimension }.distinct().size == dimensions.size) {
            "A dimension must appear at most once"
        }
        require(evidenceIds.isNotEmpty() && evidenceIds.none { it.isBlank() }) { "Evidence ids must not be blank" }
        require(ruleId.isNotBlank()) { "Rule id must not be blank" }
        require(engineVersion.isNotBlank()) { "Engine version must not be blank" }
    }

    companion object {
        const val RULE_ID = "R-FEEDBACK-02"
        const val ENGINE_VERSION = "workout-feedback-v1"
        val EVIDENCE_IDS = listOf("EV-DANIELS-2014", "EV-FRIEL-2018")
    }
}

/**
 * Deterministic adherence grade over the ADR 0033 comparison (ADR 0111).
 *
 * Volume is read from duration (distance only when no duration was prescribed),
 * target intensity from the primary target's verdict, perceived effort from the
 * RPE verdict when RPE does not lead, and pacing stability from the `R-ACT-01`
 * insight on continuous sessions. Unmeasured dimensions renormalize out; the
 * honesty ceilings of ADR 0111 §2.3 then cap the raw stars.
 */
object WorkoutFeedbackCalculator {
    const val WEIGHT_VOLUME = 2
    const val WEIGHT_TARGET_INTENSITY = 2
    const val WEIGHT_PERCEIVED_EFFORT = 1
    const val WEIGHT_PACING_STABILITY = 1

    private const val MAX_POINTS = WorkoutDimensionScore.MAX_POINTS
    private const val VOLUME_WITHIN_MIN_PERCENT = 90
    private const val VOLUME_WITHIN_MAX_PERCENT = 110
    private const val VOLUME_NEAR_MIN_PERCENT = 75
    private const val VOLUME_NEAR_MAX_PERCENT = 120
    private const val FIVE_STARS_PERCENT = 90
    private const val FOUR_STARS_PERCENT = 75
    private const val THREE_STARS_PERCENT = 55
    private const val TWO_STARS_PERCENT = 35
    private const val CAP_UNMEASURED = 4
    private const val CAP_INTERVAL_AGGREGATE = 4
    private const val CAP_EASY_LONG_ABOVE = 3
    private const val CAP_VOLUME_AND_INTENSITY_ABOVE = 2
    private const val EXCESS_VOLUME_PERCENT = 120
    private const val MIN_MEASURED_DIMENSIONS = 2
    private const val PACING_EVIDENCE_ID = "EV-ABBISS-2008"

    fun grade(
        plan: ComparisonPlan?,
        executed: ExecutedWorkout,
        insights: List<ActivityInsight> = emptyList(),
    ): WorkoutFeedback {
        val comparison = SessionComparisonCalculator.compare(plan, executed)
        val dimResults = if (plan == null) {
            WorkoutDimension.entries.map { dimension ->
                ScoredDimension(notMeasured(dimension), reason = null)
            }
        } else {
            listOf(
                volumeDimension(plan, comparison),
                targetIntensityDimension(plan, comparison),
                perceivedEffortDimension(plan, comparison),
                pacingStabilityDimension(plan, executed, insights),
            )
        }
        val dimensions = dimResults.map { it.score }
        val measuredCount = dimensions.count { it.status == DimensionStatus.MEASURED }
        // GUIDED is eligible since the 29/12/2026 amendment to ADR 0111: the app
        // timed the net duration (pauses recorded) and RPE is mandatory, so volume
        // and effort are measured; unmeasured prescribed targets still cap the grade.
        // Only declared MANUAL evidence ("did it without a record") stays ungraded.
        val notGraded = when {
            plan == null -> NotGradedReason.FREE_RUN_NO_TARGET
            !executed.completed -> NotGradedReason.NOT_A_COMPLETED_SESSION
            executed.source == ExecutionSource.MANUAL -> NotGradedReason.MANUAL_EVIDENCE_V1
            measuredCount < MIN_MEASURED_DIMENSIONS -> NotGradedReason.INSUFFICIENT_DIMENSIONS
            else -> null
        }
        val caps = if (plan == null || notGraded != null) {
            emptyList()
        } else {
            ceilings(plan, executed, comparison)
        }
        val rawStars = if (notGraded == null) starsFor(dimensions) else null
        val cap = caps.minOfOrNull { it.first }
        val stars = when {
            rawStars == null -> null
            cap == null -> rawStars
            else -> WorkoutStars(minOf(rawStars.value, cap))
        }
        val dimensionReasons = dimResults.mapNotNull { it.reason }
        val reasons = if (notGraded != null) {
            dimensionReasons + notGradedReason(notGraded)
        } else {
            dimensionReasons + caps.filter { rawStars != null && it.first < rawStars.value }.map { it.second }
        }
        val pacingMeasured = dimensions.any {
            it.dimension == WorkoutDimension.PACING_STABILITY && it.status == DimensionStatus.MEASURED
        }
        val evidenceIds = buildList {
            addAll(comparison.evidenceIds.ifEmpty { WorkoutFeedback.EVIDENCE_IDS })
            if (pacingMeasured && PACING_EVIDENCE_ID !in this) add(PACING_EVIDENCE_ID)
        }
        return WorkoutFeedback(
            stars = stars,
            notGradedReason = notGraded,
            dimensions = dimensions,
            reasons = reasons,
            confidence = comparison.confidence,
            evidenceIds = evidenceIds.distinct(),
        )
    }

    private data class ScoredDimension(val score: WorkoutDimensionScore, val reason: WorkoutFeedbackReason?)

    private fun notMeasured(dimension: WorkoutDimension) = WorkoutDimensionScore(
        dimension = dimension,
        status = DimensionStatus.NOT_MEASURED,
        points = null,
        weight = weightOf(dimension),
    )

    private fun measured(dimension: WorkoutDimension, points: Int) = WorkoutDimensionScore(
        dimension = dimension,
        status = DimensionStatus.MEASURED,
        points = points,
        weight = weightOf(dimension),
    )

    private fun weightOf(dimension: WorkoutDimension): Int = when (dimension) {
        WorkoutDimension.VOLUME -> WEIGHT_VOLUME
        WorkoutDimension.TARGET_INTENSITY -> WEIGHT_TARGET_INTENSITY
        WorkoutDimension.PERCEIVED_EFFORT -> WEIGHT_PERCEIVED_EFFORT
        WorkoutDimension.PACING_STABILITY -> WEIGHT_PACING_STABILITY
    }

    private fun volumePercent(plan: ComparisonPlan, comparison: SessionComparison): Int? =
        if (plan.durationMin != null) comparison.durationPercentOfPlan else comparison.distancePercentOfPlan

    private fun volumeDimension(plan: ComparisonPlan, comparison: SessionComparison): ScoredDimension {
        val percent = volumePercent(plan, comparison) ?: return ScoredDimension(
            score = notMeasured(WorkoutDimension.VOLUME),
            reason = null,
        )
        return when (percent) {
            in VOLUME_WITHIN_MIN_PERCENT..VOLUME_WITHIN_MAX_PERCENT ->
                ScoredDimension(measured(WorkoutDimension.VOLUME, MAX_POINTS), WorkoutFeedbackReason.VOLUME_WITHIN_PLAN)

            in VOLUME_NEAR_MIN_PERCENT..VOLUME_WITHIN_MIN_PERCENT - 1,
            in VOLUME_WITHIN_MAX_PERCENT + 1..VOLUME_NEAR_MAX_PERCENT,
            -> ScoredDimension(measured(WorkoutDimension.VOLUME, 1), WorkoutFeedbackReason.VOLUME_NEAR_PLAN)

            else -> ScoredDimension(measured(WorkoutDimension.VOLUME, 0), WorkoutFeedbackReason.VOLUME_OUTSIDE_PLAN)
        }
    }

    private fun primaryVerdict(plan: ComparisonPlan, comparison: SessionComparison): ComparisonVerdict? =
        when (plan.targets.primary) {
            TargetKind.PACE -> comparison.paceVerdict

            TargetKind.HEART_RATE -> comparison.heartRateVerdict

            // MIXED covers heart-rate-led quality without pace (PrescriptionTargets).
            TargetKind.MIXED -> comparison.heartRateVerdict

            TargetKind.RPE -> comparison.rpeVerdict
        }

    private fun verdictDimension(
        dimension: WorkoutDimension,
        verdict: ComparisonVerdict?,
        withinReason: WorkoutFeedbackReason,
        offTargetReason: WorkoutFeedbackReason,
    ): ScoredDimension {
        if (verdict == null) return ScoredDimension(notMeasured(dimension), reason = null)
        return if (verdict == ComparisonVerdict.WITHIN) {
            ScoredDimension(measured(dimension, MAX_POINTS), withinReason)
        } else {
            ScoredDimension(measured(dimension, 1), offTargetReason)
        }
    }

    private fun targetIntensityDimension(plan: ComparisonPlan, comparison: SessionComparison): ScoredDimension =
        verdictDimension(
            dimension = WorkoutDimension.TARGET_INTENSITY,
            verdict = primaryVerdict(plan, comparison),
            withinReason = WorkoutFeedbackReason.TARGET_INTENSITY_WITHIN,
            offTargetReason = WorkoutFeedbackReason.TARGET_INTENSITY_OFF_TARGET,
        )

    private fun perceivedEffortDimension(plan: ComparisonPlan, comparison: SessionComparison): ScoredDimension {
        // When RPE leads, it is already scored as the target intensity.
        if (plan.targets.primary == TargetKind.RPE) {
            return ScoredDimension(notMeasured(WorkoutDimension.PERCEIVED_EFFORT), reason = null)
        }
        return verdictDimension(
            dimension = WorkoutDimension.PERCEIVED_EFFORT,
            verdict = comparison.rpeVerdict,
            withinReason = WorkoutFeedbackReason.PERCEIVED_EFFORT_WITHIN,
            offTargetReason = WorkoutFeedbackReason.PERCEIVED_EFFORT_OFF_TARGET,
        )
    }

    private fun pacingStabilityDimension(
        plan: ComparisonPlan,
        executed: ExecutedWorkout,
        insights: List<ActivityInsight>,
    ): ScoredDimension {
        val insight = insights.firstOrNull { it.ruleId == ActivityInsightRules.PACING }
        if (insight == null || !isContinuous(plan, executed)) {
            return ScoredDimension(notMeasured(WorkoutDimension.PACING_STABILITY), reason = null)
        }
        return when (insight.tone) {
            ActivityInsightTone.POSITIVE ->
                ScoredDimension(
                    measured(WorkoutDimension.PACING_STABILITY, MAX_POINTS),
                    WorkoutFeedbackReason.PACING_STABLE,
                )

            ActivityInsightTone.NEUTRAL ->
                ScoredDimension(measured(WorkoutDimension.PACING_STABILITY, 1), WorkoutFeedbackReason.PACING_NEUTRAL)

            ActivityInsightTone.WARNING ->
                ScoredDimension(measured(WorkoutDimension.PACING_STABILITY, 0), WorkoutFeedbackReason.PACING_FADE)
        }
    }

    private fun isContinuous(plan: ComparisonPlan, executed: ExecutedWorkout): Boolean = when (plan.type) {
        WorkoutType.EASY, WorkoutType.LONG -> true
        WorkoutType.QUALITY -> executed.qualityKind == QualityKind.CONTINUOUS
        WorkoutType.REST -> false
    }

    private fun starsFor(dimensions: List<WorkoutDimensionScore>): WorkoutStars {
        val measured = dimensions.filter { it.status == DimensionStatus.MEASURED }
        val earned = measured.sumOf { it.weight * (it.points ?: 0) }
        val maximum = measured.sumOf { it.weight * MAX_POINTS }
        // Integer cross-multiplication keeps the band edges exact.
        val percent = earned * 100
        return WorkoutStars(
            when {
                percent >= FIVE_STARS_PERCENT * maximum -> WorkoutStars.MAX_STARS
                percent >= FOUR_STARS_PERCENT * maximum -> 4
                percent >= THREE_STARS_PERCENT * maximum -> 3
                percent >= TWO_STARS_PERCENT * maximum -> 2
                else -> WorkoutStars.MIN_STARS
            },
        )
    }

    private fun ceilings(
        plan: ComparisonPlan,
        executed: ExecutedWorkout,
        comparison: SessionComparison,
    ): List<Pair<Int, WorkoutFeedbackReason>> {
        // R-MOD-01: belt pace under an RPE-led prescription is suppressed on
        // purpose (ADR 0085), so it is not an unmeasured target for the cap.
        val paceSuppressed = executed.modality == ActivityModality.TREADMILL &&
            plan.targets.primary == TargetKind.RPE
        val unmeasured = comparison.unmeasuredTargets.filterNot {
            paceSuppressed && it == ComparisonTarget.PACE
        }
        val primary = primaryVerdict(plan, comparison)
        val volume = volumePercent(plan, comparison)
        return buildList {
            if (unmeasured.isNotEmpty()) {
                add(CAP_UNMEASURED to WorkoutFeedbackReason.UNMEASURED_TARGET_LIMITS_STARS)
            }
            if (executed.qualityKind == QualityKind.INTERVALS) {
                add(CAP_INTERVAL_AGGREGATE to WorkoutFeedbackReason.INTERVAL_AGGREGATE_LIMITS_STARS)
            }
            if (
                (plan.type == WorkoutType.EASY || plan.type == WorkoutType.LONG) &&
                primary == ComparisonVerdict.ABOVE
            ) {
                add(CAP_EASY_LONG_ABOVE to WorkoutFeedbackReason.EASY_LONG_INTENSITY_ABOVE_LIMITS_STARS)
            }
            if (volume != null && volume > EXCESS_VOLUME_PERCENT && primary == ComparisonVerdict.ABOVE) {
                add(CAP_VOLUME_AND_INTENSITY_ABOVE to WorkoutFeedbackReason.VOLUME_AND_INTENSITY_ABOVE_LIMITS_STARS)
            }
        }
    }

    private fun notGradedReason(reason: NotGradedReason): WorkoutFeedbackReason = when (reason) {
        NotGradedReason.FREE_RUN_NO_TARGET -> WorkoutFeedbackReason.NOT_GRADED_FREE_RUN
        NotGradedReason.INSUFFICIENT_DIMENSIONS -> WorkoutFeedbackReason.NOT_GRADED_INSUFFICIENT_DIMENSIONS
        NotGradedReason.MANUAL_EVIDENCE_V1 -> WorkoutFeedbackReason.NOT_GRADED_MANUAL_EVIDENCE
        NotGradedReason.NOT_A_COMPLETED_SESSION -> WorkoutFeedbackReason.NOT_GRADED_NOT_COMPLETED
    }
}
