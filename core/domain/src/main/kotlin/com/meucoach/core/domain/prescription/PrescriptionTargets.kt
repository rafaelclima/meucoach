package com.meucoach.core.domain.prescription

import com.meucoach.core.model.HeatLevel
import com.meucoach.core.model.Pace
import com.meucoach.core.model.PaceZone
import kotlin.math.roundToInt

/**
 * Which target leads the session (FR-410, ADR 0047 §2.8).
 *
 * Easy/long sessions are led by heart rate (or RPE without calibration) with
 * pace as reference; quality sessions are led by the block pace with heart
 * rate as guardrail ([MIXED] covers heart rate without pace).
 */
enum class TargetKind {
    HEART_RATE,
    PACE,
    RPE,
    MIXED,
}

/**
 * Objective and subjective targets of a prescription.
 *
 * Pace and heart rate are only present when the profile is calibrated. Without
 * calibration the app prescribes by perceived effort ([rpe]) and leaves the
 * objective targets `null` instead of inventing numbers.
 */
data class PrescriptionTargets(
    val pace: PaceTarget? = null,
    val heartRate: HeartRateTarget? = null,
    val zone: String? = null,
    val distanceKm: Double? = null,
    /** Perceived effort on the 1–10 scale; null when pace/HR are available. */
    val rpe: Int? = null,
    /**
     * Which target leads the session. Set by [PrescriptionPolicy] from the
     * workout type and the available targets; never derived in the UI.
     */
    val primary: TargetKind,
    /**
     * Pace per structure block, aligned by index (ADR 0113); empty when the
     * session was resolved without a structure, entries null without
     * calibration or for effort-led blocks.
     */
    val blockPaces: List<PaceTarget?> = emptyList(),
    /** Easy-zone pace of the warm-up, when calibrated and structured (ADR 0113). */
    val warmupPace: PaceTarget? = null,
    /** Easy-zone pace of the cool-down, when calibrated and structured (ADR 0113). */
    val cooldownPace: PaceTarget? = null,
) {
    init {
        require(rpe == null || rpe in 1..10) { "RPE must be between 1 and 10" }
        require(distanceKm == null || (distanceKm.isFinite() && distanceKm >= 0.0)) {
            "Distance must be finite and not negative"
        }
    }

    val isEmpty: Boolean
        get() = pace == null && heartRate == null && zone == null && distanceKm == null && rpe == null &&
            warmupPace == null && cooldownPace == null && blockPaces.all { it == null }

    /** Keeps the intensity but recomputes the expected distance for a shorter/longer duration. */
    fun forDuration(durationMin: Int?): PrescriptionTargets {
        if (durationMin == null || durationMin <= 0) return copy(distanceKm = null)
        val target = pace ?: return copy(distanceKm = null)
        val averageSecondsPerKm = averageSecondsPerKm(target)
        val distance = durationMin * 60.0 / averageSecondsPerKm
        return copy(distanceKm = roundDistance(distance))
    }

    fun withHeat(heat: HeatLevel): PrescriptionTargets {
        if (heat != HeatLevel.HOT) return this
        val target = pace
        val slowed = target?.let(::slowedByHeat)
        return copy(
            pace = slowed,
            warmupPace = warmupPace?.let(::slowedByHeat),
            cooldownPace = cooldownPace?.let(::slowedByHeat),
            blockPaces = blockPaces.map { blockPace -> blockPace?.let(::slowedByHeat) },
            distanceKm = if (target != null && slowed != null) {
                distanceKm?.let { current ->
                    roundDistance(current * averageSecondsPerKm(target) / averageSecondsPerKm(slowed))
                }
            } else {
                distanceKm
            },
            rpe = if (target == null && rpe != null) {
                (rpe + PrescriptionPolicy.HEAT_RPE_STEP).coerceAtMost(10)
            } else {
                rpe
            },
        )
    }

    private fun slowedByHeat(target: PaceTarget): PaceTarget = PaceTarget(
        fast = Pace.fromSecondsPerKm((target.fast.secondsPerKm * PrescriptionPolicy.HEAT_PACE_FACTOR).toInt()),
        slow = Pace.fromSecondsPerKm((target.slow.secondsPerKm * PrescriptionPolicy.HEAT_PACE_FACTOR).toInt()),
    )

    private fun averageSecondsPerKm(target: PaceTarget): Double =
        (target.fast.secondsPerKm + target.slow.secondsPerKm) / 2.0

    private fun roundDistance(distanceKm: Double): Double = (distanceKm * 10).roundToInt() / 10.0
}

/**
 * Single source of target derivation for the weekly plan and the daily
 * prescription, so the plan intent and the day decision cannot disagree.
 */
internal object PrescriptionPolicy {
    const val ENGINE_VERSION = "daily-prescription-v15"
    const val MIN_EASY_MINUTES = 20
    const val REDUCE_FACTOR = 0.8
    const val DOWNGRADE_FACTOR = 0.7
    const val HEAT_PACE_FACTOR = 1.03
    const val HEAT_RPE_STEP = 1
    const val EASY_RPE = 4
    const val QUALITY_RPE = 7
    const val HARD_QUALITY_RPE = 8

    fun targets(
        type: WorkoutType,
        profile: com.meucoach.core.model.AthleteProfile,
        durationMin: Int?,
        heat: HeatLevel = HeatLevel.NONE,
        /** Current race pace for a `RACE_PACE` quality session (FR-411). */
        racePace: RacePacePlan? = null,
        /**
         * Quality stimulus selected by the catalog. The block target decides
         * the pace zone: continuous = T, intervals = I, fartlek/hills/strides
         * = RPE. Null keeps the legacy threshold target.
         */
        qualityKind: QualityKind? = null,
        /**
         * Executable shape of the session, when the caller has it (ADR 0113):
         * resolves the per-block paces aligned with its blocks. Null keeps
         * the legacy session-level pace only.
         */
        structure: WorkoutStructure? = null,
    ): PrescriptionTargets {
        if (type == WorkoutType.REST) return PrescriptionTargets(primary = TargetKind.RPE)
        val base = when {
            type == WorkoutType.QUALITY && racePace != null -> racePaceTargets(racePace)
            type == WorkoutType.QUALITY -> qualityTargets(profile, qualityKind)
            type == WorkoutType.LONG || type == WorkoutType.EASY -> easyTargets(type, profile)
            else -> PrescriptionTargets(primary = TargetKind.RPE)
        }
        val resolved = if (structure == null) {
            base
        } else {
            val easyPace = zonePaceFor(profile.thresholdPace, PaceZone.E)
            base.copy(
                blockPaces = blockPacesFor(profile, structure, racePace),
                warmupPace = easyPace,
                cooldownPace = easyPace,
            )
        }
        return resolved.withHeat(heat).forDuration(durationMin)
    }

    private fun zonePaceFor(threshold: Pace?, zone: PaceZone): PaceTarget? = threshold?.let {
        val range = com.meucoach.core.domain.zones.PaceZoneCalculator.ranges(it).first { candidate ->
            candidate.zone == zone
        }
        PaceTarget(
            fast = Pace.fromSecondsPerKm(range.minSecPerKm),
            slow = Pace.fromSecondsPerKm(range.maxSecPerKm),
        )
    }

    private fun blockPacesFor(
        profile: com.meucoach.core.model.AthleteProfile,
        structure: WorkoutStructure,
        racePace: RacePacePlan?,
    ): List<PaceTarget?> = structure.blocks.map { block ->
        when (block.kind) {
            BlockKind.RACE_PACE -> racePace?.paceTarget
            BlockKind.WORK -> zonePaceForTarget(profile.thresholdPace, block.target)
            BlockKind.RECOVERY -> zonePaceFor(profile.thresholdPace, PaceZone.E)
            BlockKind.STRIDES, BlockKind.WALK -> null
        }
    }

    private fun zonePaceForTarget(threshold: Pace?, target: String?): PaceTarget? {
        val zone = when (target) {
            "E" -> PaceZone.E
            "T" -> PaceZone.T
            "I" -> PaceZone.I
            else -> return null
        }
        return zonePaceFor(threshold, zone)
    }

    /**
     * Race pace is led by the predicted pace with no invented heart-rate
     * ceiling; without a prediction the session falls back to RPE 8. The goal
     * is never used here (FR-411).
     */
    private fun racePaceTargets(plan: RacePacePlan): PrescriptionTargets = if (plan.paceTarget != null) {
        PrescriptionTargets(pace = plan.paceTarget, primary = TargetKind.PACE)
    } else {
        PrescriptionTargets(
            rpe = requireNotNull(plan.rpe) { "A race-pace fallback must carry an RPE" },
            primary = TargetKind.RPE,
        )
    }

    /**
     * Single precedence rule (FR-410): easy/long is led by HR (RPE without
     * LTHR, with pace as reference); quality is led by the block pace
     * ([MIXED] covers HR without pace).
     */
    internal fun primaryFor(type: WorkoutType, pace: PaceTarget?, heartRate: HeartRateTarget?): TargetKind =
        when (type) {
            WorkoutType.EASY, WorkoutType.LONG ->
                if (heartRate != null) TargetKind.HEART_RATE else TargetKind.RPE

            WorkoutType.QUALITY -> when {
                pace != null -> TargetKind.PACE
                heartRate != null -> TargetKind.MIXED
                else -> TargetKind.RPE
            }

            WorkoutType.REST -> TargetKind.RPE
        }

    private fun easyTargets(type: WorkoutType, profile: com.meucoach.core.model.AthleteProfile): PrescriptionTargets {
        val pace = zonePaceFor(profile.thresholdPace, PaceZone.E)
        val heartRate = profile.lactateThresholdHeartRate?.let { lthr ->
            val range = com.meucoach.core.domain.zones.HeartRateZoneCalculator
                .ranges(lthr)
                .first { it.zone == com.meucoach.core.model.HeartRateZone.Z2 }
            HeartRateTarget(minBpm = range.minBpm, maxBpm = range.maxBpm)
        }
        return PrescriptionTargets(
            pace = pace,
            heartRate = heartRate,
            zone = "Fácil (Z2)",
            // FR-410: without LTHR, RPE leads and pace (when present) is reference.
            rpe = if (heartRate == null) EASY_RPE else null,
            primary = primaryFor(type, pace, heartRate),
        )
    }

    private fun qualityTargets(
        profile: com.meucoach.core.model.AthleteProfile,
        kind: QualityKind?,
    ): PrescriptionTargets = when (kind) {
        QualityKind.INTERVALS -> intervalTargets(profile)

        QualityKind.FARTLEK, QualityKind.HILLS, QualityKind.STRIDES_ONLY ->
            rpeQualityTargets(HARD_QUALITY_RPE)

        // No race prediction: the catalog's fallback is effort-led, never an
        // invented race pace (R-PER-04).
        QualityKind.RACE_PACE -> rpeQualityTargets(HARD_QUALITY_RPE)

        QualityKind.CONTINUOUS, null -> thresholdTargets(profile)
    }

    /**
     * Continuous/tempo quality: the canonical T block (ADR 0047 §2.1, §8.4).
     * Null keeps the pre-catalog target for legacy persisted sessions.
     */
    private fun thresholdTargets(profile: com.meucoach.core.model.AthleteProfile): PrescriptionTargets {
        val pace = zonePaceFor(profile.thresholdPace, PaceZone.T)
        val heartRate = profile.lactateThresholdHeartRate?.let { lthr ->
            val ranges = com.meucoach.core.domain.zones.HeartRateZoneCalculator.ranges(lthr)
            val z3 = ranges.first { it.zone == com.meucoach.core.model.HeartRateZone.Z3 }
            val z4 = ranges.first { it.zone == com.meucoach.core.model.HeartRateZone.Z4 }
            HeartRateTarget(minBpm = z3.minBpm, maxBpm = z4.maxBpm)
        }
        return PrescriptionTargets(
            pace = pace,
            heartRate = heartRate,
            zone = "Moderado a forte (Z3–Z4)",
            rpe = if (pace == null && heartRate == null) QUALITY_RPE else null,
            primary = primaryFor(WorkoutType.QUALITY, pace, heartRate),
        )
    }

    /**
     * VO2max intervals: the block target is I, not T (SPORTS_SCIENCE §5.2/§8.4).
     * The I pace is the block pace; Z5 is a lower-bound guardrail because a
     * 3-min repetition does not always reach a stable steady-state HR.
     */
    private fun intervalTargets(profile: com.meucoach.core.model.AthleteProfile): PrescriptionTargets {
        val pace = zonePaceFor(profile.thresholdPace, PaceZone.I)
        val heartRate = profile.lactateThresholdHeartRate?.let { lthr ->
            val z5 = com.meucoach.core.domain.zones.HeartRateZoneCalculator
                .ranges(lthr)
                .first { it.zone == com.meucoach.core.model.HeartRateZone.Z5 }
            HeartRateTarget(minBpm = z5.minBpm, maxBpm = z5.maxBpm)
        }
        return PrescriptionTargets(
            pace = pace,
            heartRate = heartRate,
            zone = if (pace != null || heartRate != null) "Forte (Z5)" else null,
            rpe = if (pace == null && heartRate == null) HARD_QUALITY_RPE else null,
            primary = primaryFor(WorkoutType.QUALITY, pace, heartRate),
        )
    }

    /** Fartlek, hills and the taper strides micro-dose are effort-led. */
    private fun rpeQualityTargets(rpe: Int): PrescriptionTargets = PrescriptionTargets(
        rpe = rpe,
        primary = TargetKind.RPE,
    )
}
