package com.meucoach.core.domain.feedback

import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Pace
import kotlin.math.roundToInt

/** What this activity meant for the plan: evidence of a session or a run of its own. */
enum class SessionComparisonKind {
    /** The run is the evidence of the day's plan; targets exist. */
    LINKED,

    /** No planned session was fulfilled by this run. No target is invented. */
    FREE_RUN,
}

/** Direction of the difference against the plan, not a judgement of quality. */
enum class ComparisonVerdict {
    WITHIN,
    ABOVE,
    BELOW,
}

/** Prescribed targets that can be measured against an activity. */
enum class ComparisonTarget {
    DURATION,
    DISTANCE,
    PACE,
    HEART_RATE,
    RPE,
}

/**
 * The session this activity fulfilled, reduced to what the comparison needs.
 * A rest day never produces a comparison: there is nothing to run against.
 */
data class ComparisonPlan(
    val title: String,
    val type: WorkoutType,
    val durationMin: Int?,
    val targets: PrescriptionTargets = PrescriptionTargets(primary = TargetKind.RPE),
) {
    init {
        require(title.isNotBlank()) { "Comparison plan title must not be blank" }
        require(type != WorkoutType.REST) { "A rest day cannot be compared with a run" }
        require(durationMin == null || durationMin > 0) { "Comparison duration must be positive" }
    }

    companion object {
        /** The prescription is the day's authority: what the athlete was told to do. */
        fun from(prescription: DailyPrescription): ComparisonPlan? {
            if (prescription.prescribedType == WorkoutType.REST) return null
            return ComparisonPlan(
                title = prescription.title,
                type = prescription.prescribedType,
                durationMin = prescription.prescribedDurationMin,
                targets = prescription.targets,
            )
        }

        /** Fallback for a linked day whose prescription was never persisted. */
        fun from(session: PlannedSession): ComparisonPlan? {
            if (session.type == WorkoutType.REST) return null
            return ComparisonPlan(
                title = session.title,
                type = session.type,
                durationMin = session.durationMin,
                targets = session.targets,
            )
        }
    }
}

/**
 * Deterministic planned × executed reading of one activity (FR-010).
 *
 * Every metric is compared only when both sides exist; a missing value stays
 * `null` and the UI shows "—". The calculator never judges quality, never
 * prescribes and never turns a gap into a neutral claim.
 */
data class SessionComparison(
    val kind: SessionComparisonKind,
    val plan: ComparisonPlan?,
    val actualDurationSec: Int,
    /** Null when the activity file had no distance (ADR 0101), never a fake zero. */
    val actualDistanceM: Double?,
    val actualAveragePace: Pace?,
    val actualAverageHeartRate: Int?,
    val actualRpe: Int?,
    val durationPercentOfPlan: Int?,
    val durationVerdict: ComparisonVerdict?,
    val distancePercentOfPlan: Int?,
    val distanceVerdict: ComparisonVerdict?,
    val paceVerdict: ComparisonVerdict?,
    val heartRateVerdict: ComparisonVerdict?,
    val rpeVerdict: ComparisonVerdict?,
    val ruleIds: List<String>,
    val evidenceIds: List<String>,
    val confidence: DataConfidence,
) {
    init {
        require(actualDurationSec > 0) { "Actual duration must be positive" }
        require(actualDistanceM == null || (actualDistanceM.isFinite() && actualDistanceM >= 0.0)) {
            "Actual distance must be null or finite and non-negative"
        }
        require(actualRpe == null || actualRpe in 1..10) { "RPE must be between 1 and 10" }
        require(kind != SessionComparisonKind.LINKED || plan != null) {
            "A linked comparison requires the plan it fulfilled"
        }
        require(kind != SessionComparisonKind.LINKED || ruleIds.isNotEmpty()) {
            "A linked comparison must cite a rule"
        }
        require(kind != SessionComparisonKind.LINKED || evidenceIds.isNotEmpty()) {
            "A linked comparison must cite evidence"
        }
        require(durationPercentOfPlan == null || durationPercentOfPlan > 0) {
            "Duration adherence must be positive when present"
        }
        require(distancePercentOfPlan == null || distancePercentOfPlan > 0) {
            "Distance adherence must be positive when present"
        }
        require((durationVerdict == null) == (durationPercentOfPlan == null)) {
            "Duration verdict and adherence must be present together"
        }
        require((distanceVerdict == null) == (distancePercentOfPlan == null)) {
            "Distance verdict and adherence must be present together"
        }
    }

    /** True when there is at least one metric compared against the plan. */
    val hasComparableTarget: Boolean
        get() = durationVerdict != null ||
            distanceVerdict != null ||
            paceVerdict != null ||
            heartRateVerdict != null ||
            rpeVerdict != null

    /**
     * Prescribed targets that have no verdict for this activity (for example
     * heart rate missing from the file). Empty for a free run or when every
     * prescribed target was measured.
     */
    val unmeasuredTargets: List<ComparisonTarget>
        get() {
            val linkedPlan = plan ?: return emptyList()
            return buildList {
                if (linkedPlan.durationMin != null && durationVerdict == null) {
                    add(ComparisonTarget.DURATION)
                }
                if (
                    linkedPlan.targets.distanceKm != null &&
                    linkedPlan.targets.distanceKm > 0.0 &&
                    distanceVerdict == null
                ) {
                    add(ComparisonTarget.DISTANCE)
                }
                if (linkedPlan.targets.pace != null && paceVerdict == null) {
                    add(ComparisonTarget.PACE)
                }
                if (linkedPlan.targets.heartRate != null && heartRateVerdict == null) {
                    add(ComparisonTarget.HEART_RATE)
                }
                if (linkedPlan.targets.rpe != null && rpeVerdict == null) {
                    add(ComparisonTarget.RPE)
                }
            }
        }
}

object SessionComparisonCalculator {
    /** Product convention for volume and duration adherence (see ADR 0033). */
    const val DURATION_TOLERANCE_PERCENT = 10
    const val DISTANCE_TOLERANCE_PERCENT = 10

    /** Reported effort is subjective; one point of difference is noise. */
    const val RPE_TOLERANCE = 1

    const val RULE_ID = "R-FEEDBACK-01"
    private val EVIDENCE_IDS = listOf("EV-DANIELS-2014", "EV-FRIEL-2018")

    /**
     * Compares one activity with [linkedPlan]. Pass `null` when the activity is
     * not the evidence of a planned session: the result is a free run, with
     * actual values only and no invented target.
     */
    fun compare(linkedPlan: ComparisonPlan?, activity: ActivitySummary, rpe: Int? = null): SessionComparison =
        compare(linkedPlan, ExecutedWorkout.from(activity, rpe))

    /**
     * Same comparison over an already-reduced [ExecutedWorkout] (ADR 0110): the
     * pure core both overloads share, so verdicts cannot diverge by entry point.
     */
    fun compare(linkedPlan: ComparisonPlan?, executed: ExecutedWorkout): SessionComparison {
        val actualPace = executed.averagePace
        val actualDistanceM = executed.distanceM
        if (linkedPlan == null) {
            return SessionComparison(
                kind = SessionComparisonKind.FREE_RUN,
                plan = null,
                actualDurationSec = executed.durationSec,
                actualDistanceM = actualDistanceM,
                actualAveragePace = actualPace,
                actualAverageHeartRate = executed.averageHeartRate,
                actualRpe = executed.rpe,
                durationPercentOfPlan = null,
                durationVerdict = null,
                distancePercentOfPlan = null,
                distanceVerdict = null,
                paceVerdict = null,
                heartRateVerdict = null,
                rpeVerdict = null,
                ruleIds = emptyList(),
                evidenceIds = emptyList(),
                confidence = DataConfidence.LOW,
            )
        }

        val durationPercent = linkedPlan.durationMin?.let { planned ->
            percentOf(actual = executed.durationSec.toDouble(), planned = planned * 60.0)
                .takeIf { it > 0 }
        }
        val plannedDistanceKm = linkedPlan.targets.distanceKm
        val distancePercent = plannedDistanceKm?.let { planned ->
            val meters = actualDistanceM
            if (planned > 0.0 && meters != null && meters > 0.0) {
                percentOf(actual = meters / 1_000.0, planned = planned).takeIf { it > 0 }
            } else {
                null
            }
        }

        val durationVerdict = durationPercent?.let { verdictFor(it, DURATION_TOLERANCE_PERCENT) }
        val distanceVerdict = distancePercent?.let { verdictFor(it, DISTANCE_TOLERANCE_PERCENT) }
        // Belt pace under an effort-led prescription (ADR 0085, R-MOD-01): the
        // plan asked for effort, and inclined belt work runs slower than the
        // outdoor pace reference. Judging that pace would punish the effort
        // the plan asked for, so the pace verdict stays absent and the RPE/HR
        // verdicts carry the reading. Pace-led prescriptions keep judging
        // belt pace, which is exactly the speed regime they prescribed.
        val paceVerdict = if (
            executed.modality == ActivityModality.TREADMILL &&
            linkedPlan.targets.primary == TargetKind.RPE
        ) {
            null
        } else {
            paceVerdict(actualPace, linkedPlan.targets)
        }
        val heartRateVerdict = heartRateVerdict(executed.averageHeartRate, linkedPlan.targets)
        val rpeVerdict = rpeVerdict(executed.rpe, linkedPlan.targets.rpe)

        val signals = listOf(durationVerdict, distanceVerdict, paceVerdict, heartRateVerdict, rpeVerdict)
            .count { it != null }
        return SessionComparison(
            kind = SessionComparisonKind.LINKED,
            plan = linkedPlan,
            actualDurationSec = executed.durationSec,
            actualDistanceM = actualDistanceM,
            actualAveragePace = actualPace,
            actualAverageHeartRate = executed.averageHeartRate,
            actualRpe = executed.rpe,
            durationPercentOfPlan = durationPercent,
            durationVerdict = durationVerdict,
            distancePercentOfPlan = distancePercent,
            distanceVerdict = distanceVerdict,
            paceVerdict = paceVerdict,
            heartRateVerdict = heartRateVerdict,
            rpeVerdict = rpeVerdict,
            ruleIds = listOf(RULE_ID),
            evidenceIds = EVIDENCE_IDS,
            confidence = when {
                signals >= 3 -> DataConfidence.HIGH
                signals == 2 -> DataConfidence.MEDIUM
                else -> DataConfidence.LOW
            },
        )
    }

    private fun percentOf(actual: Double, planned: Double): Int = (actual * 100.0 / planned).roundToInt()

    private fun verdictFor(percent: Int, tolerancePercent: Int): ComparisonVerdict = when {
        percent > 100 + tolerancePercent -> ComparisonVerdict.ABOVE
        percent < 100 - tolerancePercent -> ComparisonVerdict.BELOW
        else -> ComparisonVerdict.WITHIN
    }

    private fun paceVerdict(actual: Pace?, targets: PrescriptionTargets): ComparisonVerdict? {
        val target = targets.pace ?: return null
        val value = actual ?: return null
        return when {
            value.secondsPerKm < target.fast.secondsPerKm -> ComparisonVerdict.ABOVE
            value.secondsPerKm > target.slow.secondsPerKm -> ComparisonVerdict.BELOW
            else -> ComparisonVerdict.WITHIN
        }
    }

    private fun heartRateVerdict(actual: Int?, targets: PrescriptionTargets): ComparisonVerdict? {
        val target = targets.heartRate ?: return null
        val value = actual ?: return null
        val max = target.maxBpm
        return when {
            value < target.minBpm -> ComparisonVerdict.BELOW
            max != null && value > max -> ComparisonVerdict.ABOVE
            else -> ComparisonVerdict.WITHIN
        }
    }

    private fun rpeVerdict(actual: Int?, planned: Int?): ComparisonVerdict? {
        if (actual == null || planned == null) return null
        return when {
            actual - planned > RPE_TOLERANCE -> ComparisonVerdict.ABOVE
            planned - actual > RPE_TOLERANCE -> ComparisonVerdict.BELOW
            else -> ComparisonVerdict.WITHIN
        }
    }
}
