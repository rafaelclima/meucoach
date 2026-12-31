package com.meucoach.core.domain.prescription

// Quality-day selection, taper strides, race-pace attachment and quality rationale
// for the weekly plan, extracted from WeeklyPlanGenerator (T-17 slice 4).
// Same package; no behavior change.

import com.meucoach.core.domain.load.LoadDataState
import com.meucoach.core.domain.load.LoadSnapshot
import com.meucoach.core.domain.readiness.ReadinessFlag
import com.meucoach.core.domain.readiness.ReadinessResult
import com.meucoach.core.domain.zones.PaceZoneCalculator
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Experience
import com.meucoach.core.model.Pace
import com.meucoach.core.model.PaceZone
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.RaceDistanceClass
import com.meucoach.core.model.ReadinessLevel
import com.meucoach.core.model.SessionDayRules
import com.meucoach.core.model.isRace
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

internal fun selectQualityDays(
    days: List<DayOfWeek>,
    longDay: DayOfWeek?,
    maxQualities: Int,
    previousSundayLong: PlannedSession?,
    preferredDays: Set<DayOfWeek> = emptySet(),
): Set<DayOfWeek> {
    // R-PLAN-12: the preferred days go first, in chronological order; the
    // same safety filters apply to every candidate, preferred or not.
    val ordered = (preferredDays.sorted() + days).distinct().filter { it in days }
    val selected = mutableListOf<DayOfWeek>()
    ordered.forEach { day ->
        if (selected.size >= maxQualities) return@forEach
        // ADR 0068: Monday follows Sunday, even when Sunday belongs to the
        // previous civil week. A missing previous week blocks nothing.
        if (day == DayOfWeek.MONDAY && previousSundayLong != null) return@forEach
        if (day == longDay || (longDay != null && adjacentDays(day, longDay))) return@forEach
        if (selected.any { adjacentDays(it, day) }) return@forEach
        selected += day
    }
    return selected.toSet()
}

/**
 * ADR 0069 §2.2: a safe day for the beginner's taper strides. The day needs
 * 20–25 min, no long/quality on the day or the day before, no race eve/day
 * and no recovery. Preference is the 7–10 (5K/10K) or 10–14 (half/marathon)
 * window, closest to its end; the race week accepts any remaining safe day.
 */
internal data class TaperStridesContext(
    val race: RacePlan,
    val weekStart: LocalDate,
    val days: List<DayOfWeek>,
    val availability: Map<DayOfWeek, Int>,
    val longDay: DayOfWeek?,
    val qualityDays: Set<DayOfWeek>,
    val microDoseDays: Set<DayOfWeek>,
    val previousSundayLong: PlannedSession?,
    val recovery: RecoveryWindow?,
)

internal fun selectTaperStridesDay(context: TaperStridesContext): DayOfWeek? = with(context) {
    val window = race.stridesWindowDays()
    val raceWeek = race.targetDate in weekStart..weekStart.plusDays(6)
    val candidates = days.filter { day ->
        val date = weekStart.plusDays((day.value - 1).toLong())
        val previousDate = date.minusDays(1)
        val previousDay = previousDate.dayOfWeek
        val previousStrong = if (previousDate < weekStart) {
            previousSundayLong != null
        } else {
            previousDay == longDay ||
                previousDay in qualityDays ||
                previousDay in microDoseDays
        }
        day != longDay &&
            day !in qualityDays &&
            day !in microDoseDays &&
            availability.getValue(day) >= MIN_TAPER_STRIDES_MIN &&
            race.daysTo(date) >= FINAL_48H_MIN_DAYS &&
            recovery?.isActive(date) != true &&
            !previousStrong
    }
    val preferred = candidates.filter { day ->
        race.daysTo(weekStart.plusDays((day.value - 1).toLong())) in window
    }
    when {
        preferred.isNotEmpty() -> preferred.minWith(
            compareBy({ day ->
                race.daysTo(weekStart.plusDays((day.value - 1).toLong()))
            }, { it.value }),
        )

        raceWeek -> candidates.minWithOrNull(
            compareBy({ day ->
                race.daysTo(weekStart.plusDays((day.value - 1).toLong()))
            }, { it.value }),
        )

        else -> null
    }
}

/** 5K/10K keep the last intense session 7–10 days out; half/marathon 10–14. */
internal fun RacePlan.stridesWindowDays(): IntRange = when (distance.ruleClass) {
    RaceDistanceClass.FIVE_K, RaceDistanceClass.TEN_K -> 7..10
    RaceDistanceClass.HALF_MARATHON, RaceDistanceClass.MARATHON -> 10..14
}

/**
 * Resolves the catalog's `GOAL_*` marker into the current prediction
 * (FR-411). The template stays static and testable; only a `RACE_PACE`
 * template is rewritten, and only its `RACE_PACE` block changes. With a
 * predicted pace the block also converts from the catalog's time-based shape
 * to the real distance with its planning estimate (ADR 0113); without a
 * prediction it keeps the time-based shape and the RPE label.
 */
internal fun SessionTemplate.withRacePace(plan: RacePacePlan?): SessionTemplate {
    if (plan == null || qualityKind != QualityKind.RACE_PACE) return this
    val source = structure ?: return this
    val convertedBlocks = source.blocks.map { block ->
        if (block.kind != BlockKind.RACE_PACE) {
            block
        } else if (plan.paceTarget == null) {
            block.copy(target = plan.blockTarget)
        } else {
            val distanceM = peakDistanceM(plan.distance)
            block.copy(
                target = plan.blockTarget,
                workSec = null,
                workDistanceM = distanceM,
                workEstSec = estimatedSecFor(distanceM, plan.paceTarget),
            )
        }
    }
    // One copy only: the intermediate shape may exceed the template total
    // (45 min) for a slower prediction, and the init invariant would reject
    // it before the total could be raised.
    val plannedSec = (source.warmupMin + source.cooldownMin) * 60L +
        convertedBlocks.sumOf { it.plannedSeconds }
    val totalMin = maxOf(source.totalMin, ((plannedSec + 59) / 60).toInt())
    return copy(
        structure = source.copy(blocks = convertedBlocks, totalMin = totalMin),
        ruleIds = (ruleIds + plan.ruleIds).distinct(),
        evidenceIds = (evidenceIds + plan.evidenceIds).distinct(),
    )
}

private fun peakDistanceM(distance: RaceDistance): Int = when (distance.ruleClass) {
    RaceDistanceClass.FIVE_K -> 1_000
    RaceDistanceClass.TEN_K -> 2_000
    RaceDistanceClass.HALF_MARATHON -> 3_000
    RaceDistanceClass.MARATHON -> 5_000
}

private fun estimatedSecFor(distanceM: Int, paceTarget: PaceTarget): Int {
    val averageSecPerKm = (paceTarget.fast.secondsPerKm + paceTarget.slow.secondsPerKm) / 2.0
    return (distanceM * averageSecPerKm / 1_000.0).roundToInt().coerceAtLeast(1)
}

/**
 * Auditable reason the opportunity exists (ADR 0044 §2.2). The first slot
 * is structural; the second names the progression proof. The micro-dose is
 * structural as well and stays in the taper/race week.
 */
internal fun qualityPlanDecision(template: SessionTemplate): PlanDecision = when {
    template.qualityKind == QualityKind.STRIDES_ONLY -> PlanDecision(
        reason = PlanDecisionReason.QUALITY_OPPORTUNITY,
        detail = "Dose pequena estrutural da semana de prova; o dia confirma por segurança.",
    )

    template.role == SessionRole.QUALITY_SECOND -> PlanDecision(
        reason = PlanDecisionReason.PROGRESSION_COMPLETED,
        detail = "Segunda oportunidade: semana anterior com pelo menos 80% de conclusão com " +
            "evidência e carga confiável em 0,8–1,3.",
    )

    else -> PlanDecision(
        reason = PlanDecisionReason.QUALITY_OPPORTUNITY,
        detail = "Oportunidade estrutural da semana; o dia confirma com prontidão e carga.",
    )
}

/**
 * C4-06/FR-412 (P-12): the "no second quality" copy names the real blocker,
 * never a generic history note when history exists. Priority follows the
 * `secondQualityAllowed` conjuncts; only the first failing gate is named so
 * the rationale cannot contradict the facts.
 */
internal fun progressionBlockedRationale(
    days: Int,
    hasPreviousWeek: Boolean,
    completionRatio: Double,
    taperLimitsQuality: Boolean,
    load: LoadSnapshot?,
): String {
    if (days < 4) {
        return "Sem progressão: para 2 estímulos, o app precisa de 4+ dias; " +
            "com $days dias, a semana tem 1 oportunidade. "
    }
    if (!hasPreviousWeek) {
        return "Sem progressão: ainda não há semana concluída para liberar o 2º estímulo; " +
            "a semana tem 1 oportunidade. "
    }
    if (completionRatio < PROGRESSION_COMPLETION) {
        val percent = (completionRatio * 100).roundToInt()
        return "Sem progressão: a semana anterior ficou em $percent% de conclusão com " +
            "evidência (abaixo de 80%); a semana tem 1 oportunidade. "
    }
    if (taperLimitsQuality) {
        return "Sem progressão: a semana da prova tem 1 estímulo; a semana tem 1 oportunidade. "
    }
    return progressionBlockedByLoad(load)
}

internal fun progressionBlockedByLoad(load: LoadSnapshot?): String {
    val loadState = load?.dataState ?: LoadDataState.INSUFFICIENT
    val loadTrusted = load?.objectiveDataState == LoadDataState.KNOWN
    val monotonyOk = load?.monotonyOk ?: false
    val strainSpikeReliable = load?.let { it.strainSpike && it.strainReliable } ?: false
    return when {
        load == null ->
            "Sem progressão: carga em calibração (sem dados de carga); " +
                "o treino forte continua planejado, o dia decide. "

        loadState == LoadDataState.STALE ->
            "Sem progressão: fonte de carga desatualizada; " +
                "o treino forte continua planejado, o dia decide. "

        loadState == LoadDataState.INSUFFICIENT -> {
            val withLoad = load.coverage.daysWithLoad
            val window = load.coverage.daysInWindow
            "Sem progressão: carga em calibração ($withLoad de $window dias de histórico); " +
                "o treino forte continua planejado, o dia decide. "
        }

        !loadTrusted ->
            "Sem progressão: carga recente vem do esforço percebido; " +
                "o treino forte continua planejado, o dia decide. "

        !monotonyOk -> {
            val monotony = load.monotony
            if (monotony == null) {
                "Sem progressão: não dá para medir a variedade desta semana; " +
                    "o treino forte continua planejado, o dia decide. "
            } else {
                "Sem progressão: a semana variou pouco (todos os dias com esforço parecido); " +
                    "o treino forte continua planejado, o dia decide. "
            }
        }

        strainSpikeReliable ->
            "Sem progressão: a carga concentrou demais nesta semana; " +
                "o treino forte continua planejado, o dia decide. "

        !load.acwrReliable ->
            "Sem progressão: a carga ainda está sendo medida; " +
                "o treino forte continua planejado, o dia decide. "

        load.acwr != null -> {
            "Sem progressão: a carga dos últimos 7 dias está fora da faixa segura (0,8 a 1,3); " +
                "o treino forte continua planejado, o dia decide. "
        }

        else ->
            "Sem progressão: carga recente fora da faixa; " +
                "o treino forte continua planejado, o dia decide. "
    }
}

/**
 * Quality copy comes from the executable structure, never from a fixed
 * block (N-03). The same text describes the real repetitions, recovery and
 * cool-down after volume/taper/deload fitting, so the plan cannot promise
 * more work than the session duration holds.
 *
 * The taper/deload note only appears when the session was actually
 * shortened: a 25-minute quality is already at the floor and must not claim
 * a cut.
 */
internal fun qualityRationale(
    profile: AthleteProfile,
    durationMin: Int,
    structure: WorkoutStructure,
    reduction: QualityReduction?,
    extraNote: String? = null,
    qualityKind: QualityKind,
    racePacePlan: RacePacePlan?,
): String {
    require(durationMin >= SessionDayRules.MIN_QUALITY_MINUTES) {
        "Quality duration must be at least ${SessionDayRules.MIN_QUALITY_MINUTES} minutes"
    }
    val advanced = profile.experience == Experience.ADVANCED
    val note = when (reduction) {
        QualityReduction.TAPER -> "Semana de prova: ${qualityReductionNote(advanced)}"
        QualityReduction.DELOAD -> "Semana de descarga: ${qualityReductionNote(advanced)}"
        null -> null
    }
    return listOfNotNull(
        note,
        describeStructure(structure),
        extraNote,
        TreadmillQualityHint.hint(profile, qualityKind, racePacePlan),
    ).joinToString(" ")
}

internal fun qualityReductionNote(advanced: Boolean): String =
    if (advanced) "menos repetições, mesmo esforço." else "trecho mais curto, mesmo esforço."

internal fun describeStructure(structure: WorkoutStructure): String = structure.steps().joinToString(" ")

/**
 * Rebuilds the plan text after volume, taper or deload scaling. The plan
 * must not keep a block that no longer fits the final duration (N-03).
 */
internal fun PlannedSession.withQualityCopy(
    profile: AthleteProfile,
    race: RacePlan?,
    deload: Boolean,
    originalDurationMin: Int?,
    racePacePlan: RacePacePlan?,
): PlannedSession {
    if (type != WorkoutType.QUALITY || durationMin == null) return this
    val inTaper = race?.isInTaperWindow(date) == true
    val weekRules = buildList {
        if (inTaper) add("R-PLAN-05")
        if (deload && !inTaper) add("R-PLAN-04")
    }
    val fitted = structure?.fittedTo(durationMin)
    // Micro-dose de taper tem rationale próprio e duração fixa: só agrega
    // regras e reajusta a estrutura (que já nasce em 25 min).
    if (title == MICRO_DOSE_TITLE && durationMin <= MICRO_DOSE_MIN) {
        return copy(
            ruleIds = (ruleIds + weekRules).distinct(),
            structure = fitted,
        )
    }
    val reduction = when {
        originalDurationMin == null || durationMin >= originalDurationMin -> null
        inTaper -> QualityReduction.TAPER
        deload -> QualityReduction.DELOAD
        else -> null
    }
    return copy(
        rationale = fitted?.let {
            qualityRationale(
                profile = profile,
                durationMin = durationMin,
                structure = it,
                reduction = reduction,
                extraNote = racePacePlan?.note.takeIf { qualityKind == QualityKind.RACE_PACE },
                qualityKind = requireNotNull(qualityKind) {
                    "Quality session $title must carry a kind"
                },
                racePacePlan = racePacePlan,
            )
        } ?: rationale,
        ruleIds = (ruleIds + weekRules).distinct(),
        structure = fitted,
    )
}

/**
 * Refits an easy executable shape after volume/taper scaling (C4-19).
 * Quality sessions keep their own copy path; a duration that cannot hold
 * warm-up and cool-down drops the shape instead of promising extra time.
 */
internal fun PlannedSession.withFittedEasyStructure(): PlannedSession {
    val current = structure ?: return this
    val minutes = durationMin ?: return this
    if (type != WorkoutType.EASY) return this
    val fitted = runCatching { current.fittedTo(minutes) }.getOrNull()
    return copy(structure = fitted)
}

internal fun adjacentDays(a: DayOfWeek, b: DayOfWeek): Boolean {
    val diff = kotlin.math.abs(a.value - b.value)
    return diff == 1 || diff == 6
}

internal enum class QualityReduction { TAPER, DELOAD }

/**
 * ADR 0088/R-PLAN-10: the micro-dose is the last intense session, preferring
 * the 7–10 (5K/10K) or 10–14 (half/marathon) window, closest to its end. When
 * no safe day fits the window, a safe day before the final 48 h is the named
 * fallback; D-2, D-1, race day and later are never candidates. Spacing follows
 * [selectQualityDays] so the micro-dose stays away from the long run and the
 * previous Sunday long.
 */
internal data class MicroDoseContext(
    val race: RacePlan,
    val weekStart: LocalDate,
    val candidates: List<DayOfWeek>,
    val longDay: DayOfWeek?,
    val qualityDays: Set<DayOfWeek>,
    val previousSundayLong: PlannedSession?,
)

internal fun selectMicroDoseDay(context: MicroDoseContext): DayOfWeek? = with(context) {
    val safe = candidates.filter { day ->
        val date = weekStart.plusDays((day.value - 1).toLong())
        day != longDay &&
            (longDay == null || !adjacentDays(day, longDay)) &&
            day !in qualityDays &&
            qualityDays.none { adjacentDays(it, day) } &&
            !(day == DayOfWeek.MONDAY && previousSundayLong != null) &&
            race.allowsMicroDose(date)
    }
    val window = race.stridesWindowDays()
    val preferred = safe.filter { day ->
        race.daysTo(weekStart.plusDays((day.value - 1).toLong())) in window
    }
    val pool = preferred.ifEmpty { safe }
    pool.minWithOrNull(
        compareBy(
            { day -> race.daysTo(weekStart.plusDays((day.value - 1).toLong())) },
            { it.value },
        ),
    )
}

internal const val MICRO_DOSE_TITLE = "Acelerações curtas"
internal const val MICRO_DOSE_MIN = 25
internal const val MIN_TAPER_STRIDES_MIN = 20

/** ADR 0088: D-2, D-1, race day and later are inside the final 48 h window. */
internal const val FINAL_48H_MIN_DAYS = RacePlan.MIN_MICRO_DOSE_DAYS
internal const val RACE_EVE_SHAKEOUT_MAX_MIN = 20
internal const val PROGRESSION_COMPLETION = 0.80
