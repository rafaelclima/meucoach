package com.meucoach.core.domain.prescription

import com.meucoach.core.model.TrainingStage
import com.meucoach.core.model.TriageResult
import java.time.LocalDate

private const val START_SECONDS_PER_MINUTE = 60

/**
 * One rung of the 12-week Start ladder (analysis v1.2 §8.2, ADR 0087 §2.2).
 *
 * The running time is monotonic; weeks 7 and 9 are deliberate consolidation
 * plateaus, not regressions. Week 0 is the optional walk-only rung and lives
 * outside the 12 counted weeks.
 */
data class StartToRunStep(
    val week: Int,
    val runSec: Int = 0,
    val walkSec: Int = 0,
    val repetitions: Int = 0,
    val continuousRunMin: Int? = null,
    val totalMin: Int,
) {
    init {
        require(week in 0..12) { "Start week must be between 0 and 12" }
        require(totalMin in StartToRunLadder.MIN_MINUTES..StartToRunLadder.MAX_MINUTES) {
            "Start total must be between ${StartToRunLadder.MIN_MINUTES} and " +
                "${StartToRunLadder.MAX_MINUTES} min"
        }
        require(runSec >= 0 && walkSec >= 0) { "Start intervals must not be negative" }
        require(repetitions >= 0) { "Start repetitions must not be negative" }
        require(continuousRunMin == null || continuousRunMin > 0) {
            "Continuous running must be positive"
        }
        require((runSec == 0) == (repetitions == 0)) {
            "Run duration and repetitions must agree"
        }
        require(continuousRunMin == null || repetitions == 0) {
            "A continuous step has no interval repetitions"
        }
    }

    /** Running minutes prescribed by the rung, before availability fitting. */
    val runningMin: Int
        get() = continuousRunMin ?: (runSec * repetitions / START_SECONDS_PER_MINUTE)

    val isWalkOnly: Boolean get() = week == 0
}

/** The Start phase persisted in DataStore during Phase A (ADR 0087 §2.7). */
data class StartToRunState(
    val stage: TrainingStage = TrainingStage.STANDARD,
    val week: Int = 1,
    val weekStartedOn: LocalDate? = null,
    val triageResult: TriageResult = TriageResult.NOT_ANSWERED,
    val triageAnsweredOn: LocalDate? = null,
    val triageVersion: Int = 0,
    val graduated: Boolean = false,
    /**
     * Local date of graduation (ADR 0090/T-38). `null` for a legacy
     * graduation recorded before the date existed: no bridge is invented.
     */
    val graduatedOn: LocalDate? = null,
) {
    init {
        require(week in 1..StartToRunLadder.WEEKS) { "Start week must be between 1 and 12" }
        require(triageVersion >= 0) { "Triage version must not be negative" }
        require(triageResult == TriageResult.NOT_ANSWERED || triageAnsweredOn != null) {
            "An answered triage needs its date"
        }
        require(graduatedOn == null || graduated) {
            "A graduation date requires a graduation"
        }
    }

    val isActive: Boolean get() = stage == TrainingStage.START_TO_RUN

    companion object {
        val STANDARD = StartToRunState()
    }
}

/**
 * Pure adherence rule: a week advances only when at least 2/3 of its planned
 * sessions were completed (manual counts for adherence; elapsed volume never
 * participates). Week 12 graduates when the same threshold is met.
 */
object StartToRunProgress {
    data class Advance(val week: Int, val graduated: Boolean)

    fun evaluate(
        week: Int,
        plannedSessions: Int,
        completedSessions: Int,
        painToleranceTriggered: Boolean = false,
    ): Advance {
        require(week in 1..StartToRunLadder.WEEKS) { "Start week must be between 1 and 12" }
        require(plannedSessions >= 0) { "Planned sessions must not be negative" }
        require(completedSessions in 0..plannedSessions) {
            "Completed sessions must be between 0 and planned"
        }
        // ADR 0091 §2.4: a week with a pain trigger repeats — including week
        // 12, which does not graduate — whatever the adherence was.
        if (painToleranceTriggered) return Advance(week = week, graduated = false)
        if (plannedSessions == 0) return Advance(week = week, graduated = false)
        val advanced = completedSessions * 3 >= plannedSessions * 2
        if (!advanced) return Advance(week = week, graduated = false)
        return if (week >= StartToRunLadder.WEEKS) {
            Advance(week = StartToRunLadder.WEEKS, graduated = true)
        } else {
            Advance(week = week + 1, graduated = false)
        }
    }
}

/**
 * The 12-week walk-run ladder from analysis v1.2 §8.2.
 *
 * The generator never invents a rung: [structure] either uses the table (or a
 * fitted repetition count that still fits the available minutes) or returns
 * `null` when not even one repetition fits the 15-minute floor.
 */
object StartToRunLadder {
    const val WEEKS = 12
    const val MIN_MINUTES = 15
    const val MAX_MINUTES = 35
    const val TARGET_RPE = 4

    private const val SECONDS_PER_MINUTE = START_SECONDS_PER_MINUTE
    private const val WARMUP_MIN = 5
    private const val COOLDOWN_MIN = 5

    private val steps = listOf(
        StartToRunStep(week = 0, totalMin = 20),
        StartToRunStep(week = 1, runSec = 60, walkSec = 120, repetitions = 6, totalMin = 28),
        StartToRunStep(week = 2, runSec = 120, walkSec = 180, repetitions = 4, totalMin = 30),
        StartToRunStep(week = 3, runSec = 120, walkSec = 120, repetitions = 5, totalMin = 30),
        StartToRunStep(week = 4, runSec = 180, walkSec = 120, repetitions = 4, totalMin = 30),
        StartToRunStep(week = 5, runSec = 300, walkSec = 120, repetitions = 3, totalMin = 31),
        StartToRunStep(week = 6, runSec = 240, walkSec = 120, repetitions = 4, totalMin = 34),
        StartToRunStep(week = 7, runSec = 480, walkSec = 240, repetitions = 2, totalMin = 34),
        StartToRunStep(week = 8, runSec = 600, walkSec = 120, repetitions = 2, totalMin = 34),
        StartToRunStep(week = 9, continuousRunMin = 20, totalMin = 30),
        StartToRunStep(week = 10, continuousRunMin = 22, totalMin = 32),
        StartToRunStep(week = 11, continuousRunMin = 24, totalMin = 34),
        StartToRunStep(week = 12, continuousRunMin = 25, totalMin = 35),
    )

    fun step(week: Int): StartToRunStep {
        require(week in 0..WEEKS) { "Start week must be between 0 and $WEEKS" }
        return steps.first { it.week == week }
    }

    /**
     * Fits [week] into [availableMin]. Returns `null` when the day cannot hold
     * the 15-minute floor; the generator then skips the day instead of
     * stretching the session.
     */
    fun structure(week: Int, availableMin: Int): WorkoutStructure? {
        require(week in 0..WEEKS) { "Start week must be between 0 and $WEEKS" }
        if (availableMin < MIN_MINUTES) return null
        if (week == 0) return walkOnly(availableMin)
        return fittedStep(step(week), availableMin)
    }

    private fun walkOnly(availableMin: Int): WorkoutStructure {
        val minutes = availableMin.coerceIn(MIN_MINUTES, 30)
        return WorkoutStructure(
            warmupMin = 0,
            blocks = listOf(
                WorkoutBlock(
                    kind = BlockKind.WALK,
                    workSec = minutes * SECONDS_PER_MINUTE,
                    target = "RPE 2-3",
                ),
            ),
            cooldownMin = 0,
            totalMin = minutes,
            startToRunWeek = 0,
        )
    }

    @Suppress("ReturnCount") // Each early return names a different impossible fit; splitting hides the rule.
    private fun fittedStep(step: StartToRunStep, availableMin: Int): WorkoutStructure? {
        val budgetSec = (availableMin - WARMUP_MIN - COOLDOWN_MIN).toLong() * SECONDS_PER_MINUTE
        if (budgetSec <= 0) return null

        val blocks = mutableListOf<WorkoutBlock>()
        blocks += walk(WARMUP_MIN * SECONDS_PER_MINUTE)
        val plannedSec: Long
        if (step.continuousRunMin != null) {
            val runMin = minOf(step.continuousRunMin, availableMin - WARMUP_MIN - COOLDOWN_MIN)
            if (runMin < 1) return null
            blocks += WorkoutBlock(
                kind = BlockKind.WORK,
                workSec = runMin * SECONDS_PER_MINUTE,
                target = "RPE ${TARGET_RPE - 1}-$TARGET_RPE",
            )
            plannedSec = (WARMUP_MIN + runMin + COOLDOWN_MIN).toLong() * SECONDS_PER_MINUTE
        } else {
            val cycleSec = (step.runSec + step.walkSec).toLong()
            val maxRepetitions = (budgetSec / cycleSec).toInt()
            if (maxRepetitions < 1) return null
            val repetitions = minOf(step.repetitions, maxRepetitions)
            blocks += WorkoutBlock(
                kind = BlockKind.WORK,
                repetitions = repetitions,
                workSec = step.runSec,
                recoverySec = step.walkSec,
                recoveryKind = BlockKind.WALK,
                target = "RPE ${TARGET_RPE - 1}-$TARGET_RPE",
            )
            plannedSec = (WARMUP_MIN + COOLDOWN_MIN).toLong() * SECONDS_PER_MINUTE +
                repetitions * cycleSec
        }
        blocks += walk(COOLDOWN_MIN * SECONDS_PER_MINUTE)

        val plannedMinutes = ((plannedSec + SECONDS_PER_MINUTE - 1) / SECONDS_PER_MINUTE).toInt()
        val totalMin = maxOf(plannedMinutes, MIN_MINUTES)
        if (totalMin > availableMin) return null
        return WorkoutStructure(
            warmupMin = 0,
            blocks = blocks,
            cooldownMin = 0,
            totalMin = totalMin,
            startToRunWeek = step.week,
        )
    }

    /** One continuous walking block; the warm-up/cool-down live in the steps. */
    private fun walk(seconds: Int): WorkoutBlock = WorkoutBlock(
        kind = BlockKind.WALK,
        workSec = seconds,
        target = "RPE 2-3",
    )
}
