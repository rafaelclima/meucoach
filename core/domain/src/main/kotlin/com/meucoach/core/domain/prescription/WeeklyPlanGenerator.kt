package com.meucoach.core.domain.prescription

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

enum class SessionStatus {
    PLANNED,
    DONE,
    CLOSED,
}

data class PlannedSession(
    val date: LocalDate,
    val type: WorkoutType,
    val title: String,
    val durationMin: Int?,
    val rationale: String,
    val ruleIds: List<String>,
    val evidenceIds: List<String>,
    /** Objective/subjective targets of the session; empty when not applicable. */
    val targets: PrescriptionTargets = PrescriptionTargets(primary = TargetKind.RPE),
    val status: SessionStatus = SessionStatus.PLANNED,
    val skipReason: String? = null,
    /** Present only on [SessionStatus.DONE]; see ADR 0024. */
    val completionEvidence: CompletionEvidence? = null,
    /** Persisted execution that proves the completion. */
    val executionId: String? = null,
    /** Imported activity linked to this session, when the evidence is ACTIVITY. */
    val activityId: String? = null,
    /** Present only on [SessionStatus.CLOSED]. */
    val closureReason: SessionClosureReason? = null,
    val closedAt: Instant? = null,
    /**
     * Nature of the strong stimulus (ADR 0044 §2.2). Legacy rows have `null`
     * until the catalog fills it (C4-15); only a `QUALITY` session may carry
     * one.
     */
    val qualityKind: QualityKind? = null,
    /** Why the plan created or withheld the opportunity (ADR 0044 §3.1). */
    val planDecision: PlanDecision? = null,
    /**
     * Executable structure when the catalog provides one (ADR 0047 §2.1).
     * Legacy rows and sessions without a prescription keep `null`; persistence
     * arrives with schema v18 (C4-45).
     */
    val structure: WorkoutStructure? = null,
) {
    init {
        require(title.isNotBlank()) { "Session title must not be blank" }
        require(ruleIds.isNotEmpty()) { "Session must cite at least one rule" }
        require(evidenceIds.isNotEmpty()) { "Session must cite at least one evidence" }
        require(qualityKind == null || type == WorkoutType.QUALITY) {
            "Only a quality session carries a quality kind"
        }
        require(status != SessionStatus.DONE || completionEvidence != null) {
            "A done session requires completion evidence"
        }
        require(status != SessionStatus.CLOSED || closureReason != null) {
            "A closed session requires a closure reason"
        }
        require(completionEvidence == null || status == SessionStatus.DONE) {
            "Only a done session carries completion evidence"
        }
        require(closureReason == null || status == SessionStatus.CLOSED) {
            "Only a closed session carries a closure reason"
        }
        require(
            activityId == null ||
                completionEvidence == CompletionEvidence.ACTIVITY ||
                completionEvidence == CompletionEvidence.LEGACY_UNVERIFIED,
        ) {
            "An activity link requires ACTIVITY or suspended LEGACY_UNVERIFIED evidence"
        }
        require(completionEvidence != CompletionEvidence.ACTIVITY || activityId != null) {
            "ACTIVITY evidence requires a linked activity"
        }
    }
}

data class WeeklyPlan(
    val weekStart: LocalDate,
    val sessions: List<PlannedSession>,
    val weeklyMinutes: Int,
    val longRunMinutes: Int?,
    /**
     * Number of planned quality **opportunities**, not confirmed sessions
     * (ADR 0044 §2.2). The day may keep or downgrade each one; the UI and the
     * weekly review distinguish planned/kept/downgraded/not done.
     */
    val qualityCount: Int,
    val rationale: String,
    val confidence: DataConfidence,
    val ruleIds: List<String>,
    val evidenceIds: List<String>,
    /**
     * Local date when this version was created. Adherence never counts days
     * before it, so a plan created midweek does not punish the past (N-02).
     */
    val createdOn: LocalDate = weekStart,
    /**
     * Engine version that generated this plan (ADR 0048 §2.3). Legacy callers
     * read the last v6 default; the upgrade path (C4-47) compares the stored
     * version against the current engine to decide a regeneration.
     */
    val engineVersion: String = WeeklyPlanGenerator.ENGINE_VERSION,
) {
    init {
        require(weekStart.dayOfWeek == DayOfWeek.MONDAY) { "Week must start on Monday" }
        require(rationale.isNotBlank()) { "Plan must have a rationale" }
    }
}

data class WeeklyPlanInput(
    val profile: AthleteProfile,
    val readiness: ReadinessResult,
    val load: LoadSnapshot? = null,
    val weekStart: LocalDate,
    /** Local date of generation; only days from here to Sunday enter the plan. */
    val today: LocalDate,
    val previousWeek: WeeklyPlan? = null,
    /**
     * Legacy 1-based position in the block. Deprecated: the deload now derives
     * from [recentWeeks] (ADR 0041); kept for one release as a fallback only
     * when the history is empty.
     */
    @Deprecated("Derivado de recentWeeks (ADR 0041); fallback só sem histórico")
    val weekNumberInBlock: Int = 1,
    /** Active race for taper/cutoff; falls back to the legacy profile goal when absent. */
    val race: RacePlan? = null,
    /**
     * Declared goal time for the active race (FR-411). It is a reference used
     * only to explain the gap against the current prediction; the prescribed
     * pace always comes from the prediction, never from this value.
     */
    val raceTargetTimeSec: Int? = null,
    /** Every event date that must not receive an ordinary training session. */
    val eventDates: Set<LocalDate> = emptySet(),
    /** Post-race recovery window (ADR 0037); caps sessions and blocks quality/long run. */
    val recovery: RecoveryWindow? = null,
    /**
     * Previous persisted weeks, most recent first or any order (ADR 0038/0041,
     * up to 12 weeks). The volume base uses the last 4 usable weeks; the
     * mesocycle (phase + deload) uses up to 12 weeks of real strong runs.
     */
    val recentWeeks: List<WeeklyPlan> = emptyList(),
    /**
     * Real weekly execution projection (ADR 0050). The volume base and the
     * mesocycle read [VolumeReference.strongMinutes]/[VolumeReference.strongSessions];
     * adherence keeps coming from [previousWeek]'s plan. `null` means a legacy
     * caller without activities: the generator derives a conservative reference
     * from planned strong completions only. Production always passes the
     * projection (an empty list means "no real reference" and never falls back).
     */
    val volumeReferences: List<VolumeReference>? = null,
    /**
     * Health sync had not settled when the week was generated (ADR 0048 §2.1).
     * The plan is generated with the available data and says so explicitly;
     * the upgrade path re-evaluates it when the data arrives.
     */
    val dataIncomplete: Boolean = false,
    /**
     * A long run was already completed this week (ADR 0028 addendum 19/11/2026).
     * The week keeps a single longão: no new long day is scheduled and the
     * remaining days stay easy (or keep their quality opportunity).
     */
    val longAlreadyDone: Boolean = false,
) {
    init {
        require(weekNumberInBlock >= 1) { "Week number in block must be >= 1" }
        require(raceTargetTimeSec == null || raceTargetTimeSec > 0) {
            "Race target time must be positive"
        }
    }
}

/**
 * Builds a conservative week from the profile availability.
 *
 * The availability is a hard ceiling. Volume grows at most 6% over the highest
 * recently completed week and only with a green, evidenced, known-load week
 * (ADR 0038); otherwise it is maintained. The plan allows at most two quality
 * **opportunities**: the first is structural (level, days, phase and a safe day),
 * the second additionally requires proven progression, and the day gate decides
 * whether each one is kept or downgraded (ADR 0044). They are kept away from the
 * long run. The deload derives from 3 consecutive load weeks in `recentWeeks`
 * (R-PLAN-04 v2, ADR 0041). A taper or recovery always takes precedence over the
 * deload, and a race week is never a deload.
 */
class WeeklyPlanGenerator {
    fun generate(input: WeeklyPlanInput): WeeklyPlan {
        val weekStart = input.weekStart.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val availability = input.profile.weeklyAvailability.minutesByDay
            .filterKeys { it in DayOfWeek.entries }
            .toSortedMap()
        val recovery = input.recovery
        val base = WeeklyPlan(
            weekStart = weekStart,
            sessions = emptyList(),
            weeklyMinutes = 0,
            longRunMinutes = null,
            qualityCount = 0,
            rationale = "Sem dados suficientes para montar a semana.",
            confidence = DataConfidence.LOW,
            ruleIds = listOf("R-DATA-01"),
            evidenceIds = listOf("EV-SEILER-2010"),
            createdOn = input.today,
        )
        if (availability.isEmpty()) {
            return base.copy(
                rationale = "Configure sua disponibilidade semanal para gerar um plano. " +
                    "Sem isso, o app não inventa dias de treino.",
            )
        }

        val allDays = availability.keys.toList()
        // N-02: a plan created midweek only contains today and the remaining days.
        val daysAfterToday = allDays.filter { day ->
            !weekStart.plusDays((day.value - 1).toLong()).isBefore(input.today)
        }
        // A persisted event (even a terminal one) means the legacy goal no longer
        // plans; only the event projection can define a race from now on.
        val race = input.race ?: RacePlan.from(input.profile.goal)
            .takeIf { input.eventDates.isEmpty() }
        // ADR 0069: the beginner taper window (or the race week fallback).
        val taperStridesWindowPresent = race != null &&
            input.profile.experience == Experience.BEGINNER &&
            (
                race.targetDate in weekStart..weekStart.plusDays(6) ||
                    daysAfterToday.any { day ->
                        race.daysTo(weekStart.plusDays((day.value - 1).toLong())) in race.stridesWindowDays()
                    }
                )
        // FR-411: the PEAK pace is always the current prediction. The goal time
        // is a reference only and may explain the gap in the copy.
        val racePacePlan = race?.let { activeRace ->
            RacePaceResolver.resolve(input.profile, activeRace, input.raceTargetTimeSec, input.today)
        }
        val eventDates = input.eventDates + listOfNotNull(race?.targetDate)
        // BUG-08: a race goal without a date cannot schedule the volume reduction.
        // The plan says it out loud instead of silently skipping the taper.
        val raceGoalWithoutDate = race == null &&
            input.eventDates.isEmpty() &&
            input.profile.goal?.targetDate == null &&
            input.profile.goal?.type?.isRace == true
        // A race day never receives an ordinary session. The rest of the race
        // week stays free too: recovery is out of scope, so the app does not
        // invent post-race training (ADR 0030).
        // A prova nunca recebe sessão comum; dias após a prova na mesma semana
        // recebem só EASY curto regenerativo (decisão do usuário 0, ADR 0043
        // §3.3) — sem qualidade/longão, que continuam vetados abaixo.
        val raceEligibleDays = daysAfterToday.filter { day ->
            val date = weekStart.plusDays((day.value - 1).toLong())
            date !in eventDates && (race == null || !race.isRaceDayOrLater(date))
        }
        val raceEligiblePostRaceDays = daysAfterToday.filter { day ->
            val date = weekStart.plusDays((day.value - 1).toLong())
            date !in eventDates && race != null && race.isRaceDayOrLater(date)
        }
        // D1: a slot below the executable minimum removes the day; the plan
        // never inflates a session to fit its floor.
        val slotDaysSkipped = raceEligibleDays.any { availability.getValue(it) < SessionDayRules.MIN_EASY_MINUTES } ||
            raceEligiblePostRaceDays.any { availability.getValue(it) < SessionDayRules.MIN_EASY_MINUTES }
        val days = raceEligibleDays.filter { availability.getValue(it) >= SessionDayRules.MIN_EASY_MINUTES }
        val postRaceDays = raceEligiblePostRaceDays.filter {
            availability.getValue(it) >=
                SessionDayRules.MIN_EASY_MINUTES
        }
        if (days.isEmpty() && postRaceDays.isEmpty()) {
            val message = when {
                slotDaysSkipped ->
                    "Sua disponibilidade restante é menor que o mínimo executável de " +
                        "${SessionDayRules.MIN_EASY_MINUTES} min. O app não estica a sessão; " +
                        "registre mais tempo em um dia para voltar a treinar."

                daysAfterToday.isNotEmpty() && race != null ->
                    "Não há dias de treino antes da prova nesta semana. O próximo plano " +
                        "começa depois do evento."

                else ->
                    "Não há dias de treino restantes nesta semana. O próximo plano começa " +
                        "na segunda-feira."
            }
            val rationale = if (taperStridesWindowPresent) {
                "$message $TAPER_STRIDES_OMITTED"
            } else {
                message
            }
            return base.copy(rationale = rationale)
        }
        val dayTrimmed = daysAfterToday.size < allDays.size
        val eventDaysSkipped = raceEligibleDays.size < daysAfterToday.size
        // A recovery day is active but never receives a long run (ADR 0037).
        // ADR 0045 §2.1: highest availability, then weekend, then later day.
        // A completed long run suppresses a second one: the week keeps a
        // single longão (ADR 0028 addendum 19/11/2026). A slot below the long
        // minimum is not a long run: the day stays easy instead.
        // A race day never receives a long run; neither does the day before it
        // (ADR 0030 §3.4: no session 24–48 h before). Earlier race-week days
        // keep the reduced plan (ADR 0043 §3.3: "antes da prova, nada muda").
        val longCandidateDays = days.filter { day ->
            val date = weekStart.plusDays((day.value - 1).toLong())
            availability.getValue(day) >= SessionDayRules.MIN_LONG_MINUTES &&
                (race == null || date < race.targetDate.minusDays(1))
        }
        val longDay = if (input.longAlreadyDone) {
            null
        } else {
            selectLongDay(
                longCandidateDays,
                availability,
                recovery,
                weekStart,
                preferredDay = input.profile.dayPreferences.longRunDay,
            )
        }
        val recoveryDays = days.map { weekStart.plusDays((it.value - 1).toLong()) }
            .filter { recovery?.isActive(it) == true }
        val recoveryActive = recoveryDays.isNotEmpty()
        val fullyRecovering = days.isNotEmpty() && recoveryDays.size == days.size
        val loadState = input.load?.dataState ?: LoadDataState.INSUFFICIENT
        // D5 (ADR 0039) + R-LOAD-03 v3 (ADR 0046): quality needs objective load,
        // low monotony, no reliable strain spike and no reliable ACWR > 1.5.
        // Volume progression additionally needs a reliable ACWR in 0.8–1.3.
        val loadTrusted = input.load?.objectiveDataState == LoadDataState.KNOWN
        val permitsQuality = input.load?.permitsQuality ?: false
        val permitsProgression = input.load?.permitsProgression ?: false
        val monotonyOk = input.load?.monotonyOk ?: false
        val strainOk = input.load?.let { !it.strainSpike || !it.strainReliable } ?: false
        val acwr = input.load?.acwr
        val acwrReliable = input.load?.acwrReliable == true
        val acwrHigh = input.load?.acwrHigh ?: false
        val acwrInRange = acwr != null &&
            acwr in LoadSnapshot.ACWR_PROGRESSION_MIN..LoadSnapshot.ACWR_PROGRESSION_MAX
        // ADR 0041: mesociclo e descarga derivam de `recentWeeks` reais (até 12
        // semanas). O contador `weekNumberInBlock` só vale sem histórico.
        val combinedReferences =
            (input.recentWeeks + listOfNotNull(input.previousWeek)).distinctBy { it.weekStart }
        val volumeReferences = input.volumeReferences
            ?: VolumeReferenceBuilder.fromPlans(combinedReferences)
        // ADR 0067: only a beginner's long run follows the +10 min/week ramp.
        val lastNormalLongRun = if (input.profile.experience == Experience.BEGINNER) {
            LongRunReferenceResolver.resolve(combinedReferences, weekStart)
        } else {
            null
        }
        // ADR 0068: Sunday's long run belongs to the previous civil week but is
        // still the day before Monday. A non-trainable closure is not a dose.
        val previousSundayLong = combinedReferences
            .firstOrNull { it.weekStart == weekStart.minusWeeks(1) }
            ?.trainableSessions()
            ?.firstOrNull { it.date == weekStart.minusDays(1) && it.type == WorkoutType.LONG }
        val isRaceWeek = race != null && race.targetDate in weekStart..weekStart.plusDays(6)
        val isTaperWeek = race != null && (0L..6L).any { race.isInTaperWindow(weekStart.plusDays(it)) }
        val mesoRecoveryActive = recovery != null &&
            recovery.intersects(weekStart, weekStart.plusDays(6))
        // ADR 0043: com prova dentro do horizonte, a fase da semana vem da
        // preparação macro (tabela por distância); sem prova, além do horizonte
        // ou passada, o mesociclo segue como antes. A recuperação continua suprema.
        val macroPlan = MacroPlanResolver.resolve(race, input.today)
        val macroIntent = macroPlan.weeks.singleOrNull { it.weekStart == weekStart }
        // FR-411: a race beyond the macro horizon must not freeze the general
        // phase in BASE (MesoCycle.raceState). Passing `null` lets the ADR 0041
        // BASE/BUILD rotation keep the structural quality opportunity alive
        // until the longer 5K table starts; recovery/taper/race still win above.
        val mesoRace = race.takeUnless { macroPlan.isGeneral }
        val meso = MesoCycle.resolve(
            targetWeekStart = weekStart,
            race = mesoRace,
            recoveryActive = mesoRecoveryActive,
            isRaceWeek = isRaceWeek,
            isTaperWeek = isTaperWeek,
            references = volumeReferences,
            fallbackWeekNumberInBlock = input.weekNumberInBlock,
            phaseOverride = macroIntent?.phase,
            overrideWeekInPhase = macroIntent?.weekInPhase ?: 0,
            overridePhaseWeeks = macroIntent?.phaseWeeks,
        )
        val postRecoveryForDeload = isPostRecoveryWeek(combinedReferences, weekStart)
        // Taper, recovery, pós-recovery e semana de prova nunca são descarga;
        // PEAK já sai sem descarga do resolvedor para manter volume estável.
        val deload = meso.isDeload && !postRecoveryForDeload
        // R-PLAN-05/10 v2 (proposto): taper mantém intensidade em micro-dose.
        val taperLimitsQuality = race != null && days.any { day ->
            race.isInTaperWindow(weekStart.plusDays((day.value - 1).toLong()))
        }
        // ADR 0066: the weekly taper target applies to a week fully inside the
        // window. A week with only its last day in the taper keeps the normal
        // macro dose and the taper starts on the following Monday.
        val taperWeekActive = race != null && days.isNotEmpty() && days.all { day ->
            race.isInTaperWindow(weekStart.plusDays((day.value - 1).toLong()))
        }
        // The taper has its own reference: the three eligible weeks before the
        // first taper week, never the current progression base.
        val taperBaseline = race?.takeIf { taperWeekActive }?.let { activeRace ->
            TaperBaselineResolver.resolve(volumeReferences, firstTaperWeekStart(activeRace))
        }
        val taperFactor = race?.takeIf { taperWeekActive }?.let { activeRace ->
            taperWeeklyFactor(activeRace, weekStart, days)
        }
        val qualityCandidateDays = days.filter { day ->
            val date = weekStart.plusDays((day.value - 1).toLong())
            availability.getValue(day) >= SessionDayRules.MIN_QUALITY_MINUTES &&
                (race?.allowsQuality(date) ?: true) && (recovery?.allowsQuality(date) ?: true)
        }
        val microDoseCandidateDays = days.filter { day ->
            val date = weekStart.plusDays((day.value - 1).toLong())
            availability.getValue(day) >= MICRO_DOSE_MIN &&
                (recovery?.allowsQuality(date) ?: true) &&
                race != null &&
                race.isInTaperWindow(date) &&
                !race.allowsQuality(date) &&
                !race.isRaceDayOrLater(date)
        }
        // ADR 0044 §2.1–2.3: the first opportunity is structural. Level, days,
        // phase, race week and a safe day decide it; readiness and load of the
        // week's first day belong to the day gate (C4-04), never to generation.
        val structuralQualityEligible = input.profile.experience != Experience.BEGINNER &&
            days.size >= 3 &&
            meso.phase != MesoPhase.TAPER &&
            meso.phase != MesoPhase.RECOVERY &&
            !isRaceWeek &&
            qualityCandidateDays.isNotEmpty()
        val completionRatio = input.previousWeek?.strongCompletionRatio() ?: 0.0
        // ADR 0047 §2.2 (C4-18): the intro fartlek needs four consistent weeks
        // (≥80% strong completion). Illness has no weekly signal in the plan
        // history; it surfaces as missed sessions, and the day gate still
        // applies to every session when the athlete is ill.
        val consistentWeeks = combinedReferences.count { (it.strongCompletionRatio() ?: 0.0) >= PROGRESSION_COMPLETION }
        val introFartlekEligible = input.profile.experience == Experience.BEGINNER &&
            consistentWeeks >= INTRO_FARTLEK_CONSISTENT_WEEKS
        // The second opportunity still requires proven progression: completed
        // week, reliable ACWR in 0.8–1.3 and no taper/race/recovery week.
        val secondQualityAllowed = structuralQualityEligible &&
            permitsProgression &&
            completionRatio >= PROGRESSION_COMPLETION &&
            days.size >= 4 &&
            !taperLimitsQuality
        // A taper/race week keeps its structural micro-dose even without a
        // check-in or load: the plan never starts with zero stimulus (ADR 0044
        // §2.3). Recovery weeks stay empty.
        val structuralMicroDoseEligible = input.profile.experience != Experience.BEGINNER &&
            meso.phase != MesoPhase.RECOVERY &&
            microDoseCandidateDays.isNotEmpty()
        // ADR 0043 §3.2/ADR 0047: papéis da semana pela biblioteca (fase, nível).
        // Títulos das sessões fáceis vêm de `easyTemplates`; a qualidade é
        // escolhida pela rotação determinística do catálogo, que também decide
        // se a semana tem estímulo (BASE só na segunda metade, taper em
        // micro-dose, recovery sem qualidade).
        val easyTemplates = SessionLibrary.easyTemplates(
            meso.phase,
            input.profile.experience,
            includeIntroFartlek = introFartlekEligible,
        )
        fun easyTemplate(role: SessionRole): SessionTemplate? = easyTemplates.singleOrNull { it.role == role }
        val qualitySelection = if (structuralQualityEligible) {
            SessionLibrary.qualityRotation(
                phase = meso.phase,
                level = input.profile.experience,
                distance = race?.distance,
                weekInPhase = meso.weekInPhase,
                maxQualities = if (secondQualityAllowed) 2 else 1,
                phaseWeeks = meso.phaseWeeks,
            ).map { template -> template.withRacePace(racePacePlan) }
        } else {
            emptyList()
        }
        val qualityDays = if (qualitySelection.isEmpty()) {
            emptySet()
        } else {
            selectQualityDays(
                days = qualityCandidateDays,
                longDay = longDay,
                maxQualities = qualitySelection.size,
                previousSundayLong = previousSundayLong,
                preferredDays = input.profile.dayPreferences.qualityDays,
            )
        }
        val qualityByDay = qualityDays.sortedBy { it.value }.zip(qualitySelection).toMap()
        val microDoseTemplate = if (structuralMicroDoseEligible && qualityDays.isEmpty()) {
            SessionLibrary.qualityRotation(
                phase = MesoPhase.TAPER,
                level = input.profile.experience,
                distance = race?.distance,
                weekInPhase = meso.weekInPhase,
                maxQualities = 1,
                phaseWeeks = meso.phaseWeeks,
            ).singleOrNull()
        } else {
            null
        }
        val microDoseDays = if (microDoseTemplate != null) {
            selectQualityDays(
                days = microDoseCandidateDays,
                longDay = longDay,
                maxQualities = 1,
                previousSundayLong = previousSundayLong,
            )
        } else {
            emptySet()
        }
        // C4-18 (ADR 0047 §2.2): strides are an EASY stimulus for every level
        // in BASE/BUILD/PEAK, on the shortest non-long day with room to spare.
        // Quality and micro-dose days are excluded: the stimulus must not pile
        // onto a hard day, and the branch order below keeps them winning any
        // leftover collision. Recovery days stay out; without 2+ easy days
        // beyond the long run there are no strides. The beginner swaps strides
        // for the intro fartlek after four consistent weeks (still EASY, never
        // a quality opportunity).
        val stridesDay = if (
            meso.phase == MesoPhase.BASE ||
            meso.phase == MesoPhase.BUILD ||
            meso.phase == MesoPhase.PEAK
        ) {
            days.filter { day ->
                val date = weekStart.plusDays((day.value - 1).toLong())
                day != longDay &&
                    day !in qualityDays &&
                    day !in microDoseDays &&
                    recovery?.isActive(date) != true
            }
                .sortedWith(compareBy({ availability.getValue(it) }, { it.value }))
                .takeIf { it.size >= 2 }
                ?.first()
        } else {
            null
        }
        // ADR 0069: at most one EASY strides session in the beginner taper,
        // placed on a safe day inside the 7–10 (5K/10K) or 10–14 (half/marathon)
        // window. If the window already passed, the race week may still keep a
        // short dose; without a safe 20–25 min day the session is omitted.
        val taperStridesTemplate = easyTemplate(SessionRole.STRIDES)
        val beginnerTaperStrides = input.profile.experience == Experience.BEGINNER &&
            race != null &&
            (taperLimitsQuality || isRaceWeek)
        val taperStridesDay = if (
            beginnerTaperStrides &&
            taperStridesTemplate != null &&
            taperStridesWindowPresent
        ) {
            selectTaperStridesDay(
                TaperStridesContext(
                    race = requireNotNull(race),
                    weekStart = weekStart,
                    days = days,
                    availability = availability,
                    longDay = longDay,
                    qualityDays = qualityDays,
                    microDoseDays = microDoseDays,
                    previousSundayLong = previousSundayLong,
                    recovery = recovery,
                ),
            )
        } else {
            null
        }

        // ADR 0045 §2.2: the long run is sized before the sessions exist. The
        // other sessions' durations define the share target and the "longest
        // other" preference; the availability of the long day is a hard ceiling.
        val reducedByPeriodization = deload || taperLimitsQuality
        val longFloor = if (reducedByPeriodization) {
            SessionDayRules.MIN_LONG_MINUTES
        } else {
            longRunFloor(
                input.profile.experience,
            )
        }
        val otherDurations = (days + postRaceDays)
            .filter { it != longDay }
            .associateWith { day ->
                val date = weekStart.plusDays((day.value - 1).toLong())
                plannedDuration(
                    day = day,
                    date = date,
                    available = availability.getValue(day),
                    plan = DurationPlan(
                        qualityDays = qualityDays,
                        microDoseDays = microDoseDays,
                        stridesDay = stridesDay,
                        taperStridesDay = taperStridesDay,
                        postRaceDays = postRaceDays,
                        recovery = recovery,
                    ),
                )
            }
        val longRamp = if (input.profile.experience == Experience.BEGINNER && longDay != null) {
            longRunRamp(
                floor = longFloor,
                otherDurations = otherDurations.values,
                reference = lastNormalLongRun,
                cap = longRunCap(input.profile.experience),
            )
        } else {
            null
        }
        val longTarget = longDay?.let { day ->
            longRunTarget(
                maxAvailable = availability.getValue(day),
                experience = input.profile.experience,
                otherDurations = otherDurations.values,
                reducedByPeriodization = reducedByPeriodization,
                ramp = longRamp,
            )
        }
        val durationByDay = otherDurations.toMutableMap().apply {
            if (longDay != null && longTarget != null) put(longDay, longTarget)
        }

        val sessions = (days + postRaceDays).sorted().map { day ->
            val date = weekStart.plusDays((day.value - 1).toLong())
            when {
                day in postRaceDays -> {
                    val duration = durationByDay.getValue(day)
                    PlannedSession(
                        date = date,
                        type = WorkoutType.EASY,
                        title = "Rodagem",
                        durationMin = duration,
                        rationale = "Após a prova: sessão curta e leve, sem esforço.",
                        ruleIds = listOf("R-ZONE-01", "R-PLAN-06"),
                        evidenceIds = listOf("EV-SEILER-2010", "EV-DANIELS-2014"),
                        targets = PrescriptionPolicy.targets(
                            type = WorkoutType.EASY,
                            profile = input.profile,
                            durationMin = duration,
                        ),
                    )
                }

                day in qualityDays -> {
                    val duration = durationByDay.getValue(day)
                    val template = qualityByDay.getValue(day)
                    val structure = requireNotNull(template.structure) {
                        "Quality template ${template.title} must carry a structure"
                    }.fittedTo(duration)
                    val rationale = if (template.durationPolicy == DurationPolicy.MICRO_DOSE_25) {
                        "Semana de prova: dose pequena para manter o estímulo, sem fadiga. " +
                            describeStructure(structure)
                    } else {
                        qualityRationale(
                            profile = input.profile,
                            durationMin = duration,
                            structure = structure,
                            reduction = null,
                            extraNote = racePacePlan?.note.takeIf {
                                template.qualityKind == QualityKind.RACE_PACE
                            },
                        )
                    }
                    PlannedSession(
                        date = date,
                        type = WorkoutType.QUALITY,
                        title = template.title,
                        durationMin = duration,
                        rationale = rationale,
                        ruleIds = buildList {
                            addAll(template.ruleIds)
                            add("R-PLAN-06")
                            if (input.profile.treadmillAccess) add("R-PLAN-08")
                        },
                        evidenceIds = buildList {
                            addAll(template.evidenceIds)
                            if (input.profile.treadmillAccess) add("EV-ELY-2007")
                        },
                        targets = PrescriptionPolicy.targets(
                            type = WorkoutType.QUALITY,
                            profile = input.profile,
                            durationMin = duration,
                            racePace = racePacePlan.takeIf {
                                template.qualityKind == QualityKind.RACE_PACE
                            },
                            qualityKind = template.qualityKind,
                        ),
                        qualityKind = requireNotNull(template.qualityKind) {
                            "Quality session ${template.title} must carry a kind"
                        },
                        planDecision = qualityPlanDecision(template),
                        structure = structure,
                    )
                }

                day in microDoseDays -> {
                    val duration = durationByDay.getValue(day)
                    val template = requireNotNull(microDoseTemplate) {
                        "A micro-dose day requires a taper template"
                    }
                    PlannedSession(
                        date = date,
                        type = WorkoutType.QUALITY,
                        title = template.title,
                        durationMin = duration,
                        rationale = "Semana de prova: dose pequena para manter o estímulo, sem fadiga. " +
                            describeStructure(requireNotNull(template.structure).fittedTo(duration)),
                        ruleIds = buildList {
                            addAll(template.ruleIds)
                            add("R-PLAN-06")
                        },
                        evidenceIds = template.evidenceIds,
                        targets = PrescriptionPolicy.targets(
                            type = WorkoutType.QUALITY,
                            profile = input.profile,
                            durationMin = duration,
                            qualityKind = template.qualityKind,
                        ),
                        qualityKind = requireNotNull(template.qualityKind) {
                            "Micro-dose ${template.title} must carry a kind"
                        },
                        planDecision = qualityPlanDecision(template),
                        structure = requireNotNull(template.structure).fittedTo(duration),
                    )
                }

                day == taperStridesDay -> {
                    val duration = durationByDay.getValue(day)
                    val template = requireNotNull(taperStridesTemplate) {
                        "A beginner taper stride day requires its easy template"
                    }
                    val structure = requireNotNull(template.structure).fittedTo(duration)
                    val raceWeek = race?.targetDate in weekStart..weekStart.plusDays(6)
                    PlannedSession(
                        date = date,
                        type = WorkoutType.EASY,
                        title = template.title,
                        durationMin = duration,
                        rationale = if (raceWeek) {
                            "Dose curta de acelerações na semana da prova, em ritmo fácil; " +
                                "sem treino forte."
                        } else {
                            "Semana de prova: 1 sessão curta de acelerações em ritmo fácil, 20–25 min, " +
                                "para manter o estímulo sem fadiga, sem treino forte."
                        },
                        ruleIds = (template.ruleIds + listOf("R-PLAN-06", "R-PLAN-10")).distinct(),
                        evidenceIds = template.evidenceIds,
                        targets = PrescriptionPolicy.targets(
                            type = WorkoutType.EASY,
                            profile = input.profile,
                            durationMin = duration,
                        ),
                        structure = structure,
                    )
                }

                day == longDay -> {
                    val duration = durationByDay.getValue(day)
                    PlannedSession(
                        date = date,
                        type = WorkoutType.LONG,
                        title = LONG_RUN_TITLE,
                        durationMin = duration,
                        rationale = "Longão em ritmo fácil; a duração vem do piso e da disponibilidade.",
                        ruleIds = listOf("R-PLAN-03"),
                        evidenceIds = listOf("EV-PFITZINGER-2008", "EV-DANIELS-2014"),
                        targets = PrescriptionPolicy.targets(
                            type = WorkoutType.LONG,
                            profile = input.profile,
                            durationMin = duration,
                        ),
                    )
                }

                else -> {
                    val recoveryCap = recovery?.maxSessionMinutes(date)
                    val isRecoveryDay = recoveryCap != null
                    if (day == stridesDay) {
                        val duration = durationByDay.getValue(day)
                        val template = if (introFartlekEligible) {
                            easyTemplate(SessionRole.INTRO_FARTLEK)
                        } else {
                            null
                        } ?: easyTemplate(SessionRole.STRIDES)
                        val structure = template?.structure?.let { source ->
                            runCatching { source.fittedTo(duration) }.getOrNull()
                        }
                        // ALG-07/D1: a stimulus title without an executable
                        // structure is not a stride session — the day becomes
                        // a plain easy run (or is removed before reaching here).
                        val title = if (structure != null) {
                            template.title
                        } else if (isRecoveryDay) {
                            RECOVERY_TITLE
                        } else {
                            easyTemplate(SessionRole.EASY_RUN)?.title ?: "Rodagem"
                        }
                        val rationale = when {
                            structure != null -> template.blurb

                            isRecoveryDay ->
                                "Recuperação após a prova: sessão curta e leve, sem treino forte."

                            else -> "Base aeróbica conversável; sem treino forte neste dia."
                        }
                        PlannedSession(
                            date = date,
                            type = WorkoutType.EASY,
                            title = title,
                            durationMin = duration,
                            rationale = rationale,
                            ruleIds = buildList {
                                add("R-ZONE-01")
                                add("R-PLAN-06")
                                if (structure != null) add("R-PER-02")
                                if (isRecoveryDay) add("R-RACE-04")
                            },
                            evidenceIds = listOf("EV-SEILER-2010", "EV-DANIELS-2014"),
                            targets = PrescriptionPolicy.targets(
                                type = WorkoutType.EASY,
                                profile = input.profile,
                                durationMin = duration,
                            ),
                            structure = structure,
                        )
                    } else {
                        val duration = durationByDay.getValue(day)
                        PlannedSession(
                            date = date,
                            type = WorkoutType.EASY,
                            title = if (isRecoveryDay) {
                                RECOVERY_TITLE
                            } else {
                                easyTemplate(SessionRole.EASY_RUN)?.title ?: "Rodagem"
                            },
                            durationMin = duration,
                            rationale = if (isRecoveryDay) {
                                "Recuperação após a prova: sessão curta e leve, sem treino forte."
                            } else {
                                "Base aeróbica conversável; sem treino forte neste dia."
                            },
                            ruleIds = buildList {
                                add("R-ZONE-01")
                                add("R-PLAN-06")
                                if (isRecoveryDay) add("R-RACE-04")
                            },
                            evidenceIds = listOf("EV-SEILER-2010", "EV-DANIELS-2014"),
                            targets = PrescriptionPolicy.targets(
                                type = WorkoutType.EASY,
                                profile = input.profile,
                                durationMin = duration,
                            ),
                        )
                    }
                }
            }
        }

        val taperActive = race?.isInTaperWindow(input.today) == true
        val availabilityCeiling = sessions.sumOf { it.durationMin ?: 0 }
        val postRecovery = isPostRecoveryWeek(combinedReferences, weekStart)
        val volumeDecision = VolumeProgression().decide(
            targetWeekStart = weekStart,
            availabilityCeilingMinutes = availabilityCeiling,
            references = volumeReferences,
            previousWeek = input.previousWeek,
            gates = VolumeGates(
                targetWeekBlock = volumeWeekBlock(
                    race,
                    recoveryActive,
                    deload,
                    weekStart,
                    days,
                    postRecovery = postRecovery,
                    mesoPhase = meso.phase,
                ),
                readinessGreen = input.readiness.level == ReadinessLevel.GREEN &&
                    input.readiness.flags.none {
                        it == ReadinessFlag.ILLNESS_OR_INJURY ||
                            it == ReadinessFlag.SHORT_SLEEP ||
                            it == ReadinessFlag.NO_QUALITY
                    },
                loadKnown = loadTrusted,
                acwrReliable = acwrReliable,
                acwrInRange = acwrInRange,
                monotonyOk = monotonyOk,
                strainOk = strainOk,
            ),
        )
        // ADR 0066: the taper target is weekly, applied before the final
        // distribution. Scaling each session again would cut the volume twice.
        val taperTarget = taperBaseline?.minutes?.let { baseline ->
            (baseline * requireNotNull(taperFactor)).roundToInt()
        }
        val taperWithoutHistory = taperBaseline?.source == TaperBaselineSource.NO_HISTORY
        val volumeTarget = when {
            taperTarget != null -> taperTarget
            taperWithoutHistory -> availabilityCeiling
            else -> volumeDecision.minutes
        }
        val volumeAdjusted = fitToVolume(sessions, volumeTarget, longFloor)
        val originalDurations = volumeAdjusted.sessions.associate { it.date to it.durationMin }
        val scaled = volumeAdjusted.sessions.map { session ->
            when {
                // A full taper week already received the weekly target above;
                // scaling again would cut the volume twice. A partial week (one
                // or two days in the window) keeps the day-level taper factor.
                !taperWeekActive &&
                    race != null &&
                    race.isInTaperWindow(session.date) &&
                    session.durationMin != null ->
                    session.copy(durationMin = scaledMinutes(session, race.taperFactor(session.date)))

                deload && session.durationMin != null ->
                    session.copy(durationMin = scaledMinutes(session, DELOAD_FACTOR))

                else -> session
            }
        }
        val adjusted = applyLongRunHonesty(
            sessions = scaled,
            profile = input.profile,
            availability = availability,
            reducedByPeriodization = reducedByPeriodization,
            ramp = longRamp,
        ).map { session ->
            session
                .withQualityCopy(input.profile, race, deload, originalDurations[session.date], racePacePlan)
                .withFittedEasyStructure()
                .withTargetsForDuration(input.profile, racePacePlan)
        }
        val weeklyMinutes = adjusted.sumOf { it.durationMin ?: 0 }
        val longMinutes = adjusted.firstOrNull { it.type == WorkoutType.LONG }?.durationMin
        val qualityCount = adjusted.count { it.type == WorkoutType.QUALITY }
        val baseConfidence = cappedConfidence(input.readiness.confidence, DataConfidence.MEDIUM)
        val confidence = when {
            // Without a volume base the week still comes from availability; the
            // rationale says so, and confidence must not claim otherwise.
            !volumeDecision.hasHistory -> DataConfidence.LOW

            !loadTrusted -> downgrade(baseConfidence)

            else -> baseConfidence
        }
        val previousLongBlocksMonday = previousSundayLong != null &&
            DayOfWeek.MONDAY in qualityCandidateDays &&
            longDay != DayOfWeek.MONDAY
        val qualityMoveNote = if (
            previousLongBlocksMonday &&
            qualityDays.isNotEmpty() &&
            DayOfWeek.MONDAY !in qualityDays
        ) {
            val movedTo = qualityDays.minBy { it.value }
            "O treino forte foi de segunda para ${dayLabel(movedTo)}: o longão de domingo " +
                "(${previousSundayLong?.durationMin} min) ainda pesa na segunda. "
        } else {
            null
        }
        val qualityNoSafeNote = if (
            previousLongBlocksMonday &&
            qualitySelection.isNotEmpty() &&
            qualityDays.isEmpty()
        ) {
            "Sem dia seguro para o treino forte nesta semana: o longão de domingo " +
                "(${previousSundayLong?.durationMin} min) ainda pesa na segunda; a semana fica " +
                "sem treino forte. "
        } else {
            null
        }
        // R-PLAN-12: with quality preferences the copy below owns the day
        // explanation (including the Sunday-long reason); the move/no-safe
        // notes above would contradict or duplicate it.
        val hasQualityPreferences = input.profile.dayPreferences.qualityDays.isNotEmpty()
        val shownMoveNote = if (hasQualityPreferences) null else qualityMoveNote
        val shownNoSafeNote = if (hasQualityPreferences) null else qualityNoSafeNote
        val longTitle = adjusted.firstOrNull { it.type == WorkoutType.LONG }?.title
        // R-PLAN-12: the preference only chooses the date, never the dose or
        // the guards. The notes below name the chosen day and the reason the
        // preferred one did not fit.
        val preferenceContext = PreferenceNoteContext(
            availability = input.profile.weeklyAvailability.minutesByDay,
            race = race,
            eventDates = input.eventDates + listOfNotNull(race?.targetDate),
            recovery = input.recovery,
            previousSundayLong = previousSundayLong,
            longDay = longDay,
            weekStart = weekStart,
            today = input.today,
        )
        val preferredLongDay = input.profile.dayPreferences.longRunDay
        val preferenceLongNote = if (preferredLongDay == null || input.longAlreadyDone || longDay == null) {
            null
        } else {
            longPreferenceNote(preferredLongDay, longDay, longTitle, preferenceContext)
        }
        val preferenceQualityNote = if (
            input.profile.dayPreferences.qualityDays.isEmpty() ||
            input.profile.experience == Experience.BEGINNER ||
            microDoseDays.isNotEmpty()
        ) {
            null
        } else {
            qualityPreferenceNote(input.profile.dayPreferences.qualityDays, qualityDays, preferenceContext)
        }
        val preferenceNotes = PreferenceNotes(preferenceLongNote, preferenceQualityNote)
        val taperStridesOmitted = taperStridesWindowPresent && taperStridesDay == null
        val rationale = buildString {
            append("Etapa: ${MesoPhaseLabels.of(meso.phase)}. ")
            if (meso.fallbackUsed) {
                append("Ainda não há histórico para posicionar esta semana; o app usa a sequência padrão. ")
            }
            if (macroIntent != null) {
                val totalBlocks = macroPlan.weeks.maxOf { it.blockIndex }
                append("Etapa ${macroIntent.blockIndex} de $totalBlocks para a prova. ")
                if (macroIntent.weeksToRace == 0) {
                    append("É a semana da prova. ")
                } else if (macroIntent.weeksToRace == 1) {
                    append("Falta 1 semana para a prova. ")
                } else {
                    append("Faltam ${macroIntent.weeksToRace} semanas para a prova. ")
                }
            }
            if (recoveryActive) {
                append(
                    if (fullyRecovering) {
                        "Recuperação após a prova: sessões curtas, sem treino forte e sem longão. "
                    } else {
                        "Recuperação após a prova em parte da semana: sem treino forte e sem " +
                            "longão nesses dias. "
                    },
                )
            } else if (taperActive) {
                val days = race?.daysTo(input.today) ?: 0
                if (days == 0L) {
                    append("Prova hoje: volume reduzido. ")
                } else {
                    append("Semana de prova em $days dias: volume reduzido. ")
                }
            } else if (deload) {
                append(
                    "Semana de descarga após ${meso.strongStreak} semanas de carga demonstrada: " +
                        "volume −${((1.0 - DELOAD_FACTOR) * 100).roundToInt()}%, " +
                        "intensidade mantida. ",
                )
            }
            if (postRaceDays.isNotEmpty()) {
                append("Após a prova: só sessões leves e curtas. ")
            }
            append(
                volumeRationale(
                    volumeDecision,
                    weeklyMinutes,
                    weeklyMinutes > volumeDecision.minutes,
                    extraTrainingNote(volumeDecision, volumeReferences, combinedReferences),
                ),
            )
            append(" ")
            if (taperBaseline != null) {
                append(
                    taperRationale(
                        baseline = taperBaseline,
                        target = taperTarget,
                        availabilityCeiling = availabilityCeiling,
                        deliveredMinutes = weeklyMinutes,
                    ),
                )
                append(" ")
            }
            if (raceGoalWithoutDate) {
                append(
                    "Sua meta é uma prova, mas está sem data: o plano não reduz o volume antes " +
                        "dela. Com a data, o app ajusta as semanas anteriores. ",
                )
            }
            if (eventDaysSkipped) {
                append("Dias de prova não recebem sessão de treino. ")
            }
            if (slotDaysSkipped) {
                append(
                    "Dias com menos de ${SessionDayRules.MIN_EASY_MINUTES} min ficam de fora: " +
                        "o app não estica a sessão para caber. ",
                )
            }
            if (dayTrimmed) {
                append("Plano criado hoje: dias anteriores não entram nesta semana. ")
            }
            append("${adjusted.size} dias, $weeklyMinutes min no total. ")
            if (qualityCount > 0) {
                val qualityDaysLabel = adjusted
                    .filter { it.type == WorkoutType.QUALITY }
                    .joinToString(" e ") { dayLabel(it.date.dayOfWeek) }
                append("Treino forte planejado para $qualityDaysLabel; o dia confirma com prontidão e carga. ")
            } else {
                append("Sem treino forte: ")
                append(
                    when {
                        input.profile.experience == Experience.BEGINNER -> "iniciante prioriza base."

                        days.size < 3 -> "menos de 3 dias disponíveis."

                        meso.phase == MesoPhase.RECOVERY ->
                            "semana de recuperação: sem treino forte."

                        meso.phase == MesoPhase.TAPER || isRaceWeek ->
                            "semana de prova: sem dia elegível para a dose pequena."

                        meso.phase == MesoPhase.BASE && qualitySelection.isEmpty() ->
                            "a primeira metade da base é só corrida leve, longão e Fartlek leve; " +
                                "o Fartlek entra na segunda metade."

                        input.longAlreadyDone ->
                            "longão já concluído nesta semana."

                        else -> "sem dia seguro separado do longão."
                    },
                )
                append(" ")
            }
            if (shownMoveNote != null) {
                append(shownMoveNote)
            }
            if (shownNoSafeNote != null) {
                append(shownNoSafeNote)
            }
            if (preferenceNotes.longNote != null) {
                append(preferenceNotes.longNote)
            }
            if (preferenceNotes.qualityNote != null) {
                append(preferenceNotes.qualityNote)
            }
            if (taperStridesOmitted) {
                append(TAPER_STRIDES_OMITTED)
                append(" ")
            }
            if (structuralQualityEligible && qualityCount > 0) {
                when {
                    !secondQualityAllowed -> append(
                        progressionBlockedRationale(
                            days = days.size,
                            hasPreviousWeek = input.previousWeek != null,
                            completionRatio = completionRatio,
                            taperLimitsQuality = taperLimitsQuality,
                            load = input.load,
                        ),
                    )

                    qualityCount >= 2 ->
                        append("Progressão liberada: você concluiu pelo menos 80% da semana anterior. ")

                    // C4-59/FR-412: the gate is open, but the plan may still
                    // hold one opportunity. Name the real limit instead of
                    // implying a second quality that does not exist.
                    qualitySelection.size < 2 -> append(
                        "Progressão liberada, mas o catálogo desta fase tem 1 estímulo; " +
                            "a semana tem 1 oportunidade. ",
                    )

                    else -> append(
                        "Progressão liberada, mas a agenda não tem outro dia seguro separado do longão; " +
                            "a semana tem 1 oportunidade. ",
                    )
                }
            }
            if (input.dataIncomplete) {
                append(
                    "Dados de sincronização incompletos: o plano será reavaliado " +
                        "quando chegarem. ",
                )
            }
        }
        return WeeklyPlan(
            weekStart = weekStart,
            sessions = adjusted,
            weeklyMinutes = weeklyMinutes,
            longRunMinutes = longMinutes,
            qualityCount = qualityCount,
            rationale = rationale,
            confidence = confidence,
            ruleIds = buildList {
                add("R-PLAN-02")
                add("R-PLAN-03")
                add("R-PLAN-06")
                if (qualityCount > 0) add("R-PER-03")
                if (volumeDecision.hasHistory) add("R-PLAN-01")
                if (!loadTrusted) add("R-DATA-01")
                if (loadState == LoadDataState.KNOWN && !loadTrusted) add("R-LOAD-04")
                if (loadTrusted && !permitsQuality) add("R-LOAD-03")
                if (recoveryActive) add("R-RACE-04")
                if (raceGoalWithoutDate) add("R-PLAN-11")
                // R-PLAN-12 is a product rule with no physiological claim: the
                // athlete's preferred days only choose which date holds a
                // session, never the dose or the guards.
                if (!input.profile.dayPreferences.isEmpty) add("R-PLAN-12")
                if (taperActive) add("R-PLAN-05")
                if (taperActive) add("R-PLAN-10")
                if (deload) add("R-PLAN-04")
                if (macroIntent != null) add("R-PER-01")
                if (macroIntent != null) add("R-PER-02")
                if (input.dataIncomplete) add("R-DATA-01")
            }.distinct(),
            evidenceIds = buildList {
                add("EV-SEILER-2010")
                add("EV-DANIELS-2014")
                add("EV-PFITZINGER-2008")
                if (volumeDecision.hasHistory) add("EV-GABBETT-2016")
                if (!loadTrusted || (loadTrusted && !permitsQuality)) {
                    add("EV-IMPELLIZZERI-2020")
                }
                if (loadTrusted && !permitsQuality) add("EV-FOSTER-2001")
                if (loadState == LoadDataState.KNOWN && !loadTrusted) add("EV-FOSTER-2001")
                if (taperActive) {
                    add("EV-BOSQUET-2007")
                    add("EV-MUJIKA-2003")
                }
                if (deload) add("EV-ISSURIN-2010")
                if (macroIntent != null && !deload) add("EV-ISSURIN-2010")
                if (macroIntent != null && qualityCount > 0 && !(loadTrusted && !permitsQuality)) {
                    add("EV-FOSTER-2001")
                }
                if (input.dataIncomplete) add("EV-IMPELLIZZERI-2020")
            }.distinct(),
            createdOn = input.today,
            engineVersion = ENGINE_VERSION,
        )
    }

    private fun selectQualityDays(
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
    private data class TaperStridesContext(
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

    private fun selectTaperStridesDay(context: TaperStridesContext): DayOfWeek? = with(context) {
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
                race.daysTo(date) >= RACE_EVE_DAYS &&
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
    private fun RacePlan.stridesWindowDays(): IntRange = when (distance) {
        RaceDistance.FIVE_K, RaceDistance.TEN_K -> 7..10
        RaceDistance.HALF_MARATHON, RaceDistance.MARATHON -> 10..14
    }

    /**
     * Resolves the catalog's `GOAL_*` marker into the current prediction
     * (FR-411). The template stays static and testable; only a `RACE_PACE`
     * template is rewritten, and only its `RACE_PACE` block changes.
     */
    private fun SessionTemplate.withRacePace(plan: RacePacePlan?): SessionTemplate {
        if (plan == null || qualityKind != QualityKind.RACE_PACE) return this
        val source = structure ?: return this
        return copy(
            structure = source.copy(
                blocks = source.blocks.map { block ->
                    if (block.kind == BlockKind.RACE_PACE) block.copy(target = plan.blockTarget) else block
                },
            ),
            ruleIds = (ruleIds + plan.ruleIds).distinct(),
            evidenceIds = (evidenceIds + plan.evidenceIds).distinct(),
        )
    }

    /**
     * Auditable reason the opportunity exists (ADR 0044 §2.2). The first slot
     * is structural; the second names the progression proof. The micro-dose is
     * structural as well and stays in the taper/race week.
     */
    private fun qualityPlanDecision(template: SessionTemplate): PlanDecision = when {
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
    private fun progressionBlockedRationale(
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

    private fun progressionBlockedByLoad(load: LoadSnapshot?): String {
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
    private fun qualityRationale(
        profile: AthleteProfile,
        durationMin: Int,
        structure: WorkoutStructure,
        reduction: QualityReduction?,
        extraNote: String? = null,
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
        return listOfNotNull(note, describeStructure(structure), extraNote, treadmillQualityHint(profile))
            .joinToString(" ")
    }

    private fun qualityReductionNote(advanced: Boolean): String =
        if (advanced) "menos repetições, mesmo esforço." else "bloco mais curto, mesmo esforço."

    private fun describeStructure(structure: WorkoutStructure): String = structure.steps().joinToString(" ")

    private fun treadmillQualityHint(profile: AthleteProfile): String? {
        if (!profile.treadmillAccess) return null
        return "Na esteira, se preferir: use inclinação de 5% a 10% em esforço 8 de 10" +
            treadmillSpeedHint(profile.thresholdPace) + "."
    }

    /**
     * Prescribes the treadmill by speed when threshold pace is calibrated
     * (`R-PLAN-08`); incline stays subjective to avoid inventing intensity.
     */
    private fun treadmillSpeedHint(thresholdPace: Pace?): String {
        val pace = thresholdPace ?: return ""
        if (pace.secondsPerKm !in 150..900) return ""
        val threshold = PaceZoneCalculator.ranges(pace).first { it.zone == PaceZone.T }
        val slowKmh = 3_600.0 / threshold.maxSecPerKm
        val fastKmh = 3_600.0 / threshold.minSecPerKm
        return String.format(PT_BR, " ou %.1f–%.1f km/h com inclinação de 1%%", slowKmh, fastKmh)
    }

    /**
     * Rebuilds the plan text after volume, taper or deload scaling. The plan
     * must not keep a block that no longer fits the final duration (N-03).
     */
    private fun PlannedSession.withQualityCopy(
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
    private fun PlannedSession.withFittedEasyStructure(): PlannedSession {
        val current = structure ?: return this
        val minutes = durationMin ?: return this
        if (type != WorkoutType.EASY) return this
        val fitted = runCatching { current.fittedTo(minutes) }.getOrNull()
        return copy(structure = fitted)
    }

    private fun adjacentDays(a: DayOfWeek, b: DayOfWeek): Boolean {
        val diff = kotlin.math.abs(a.value - b.value)
        return diff == 1 || diff == 6
    }

    /**
     * ADR 0045 §2.1: availability is the primary key; ties prefer the weekend
     * and, inside the weekend, the later day. Recovery days never receive the
     * long run (ADR 0037). R-PLAN-12: the preferred day goes first when it is
     * already a candidate; every candidate passed the same safety filters.
     */
    private fun selectLongDay(
        days: List<DayOfWeek>,
        availability: Map<DayOfWeek, Int>,
        recovery: RecoveryWindow?,
        weekStart: LocalDate,
        preferredDay: DayOfWeek? = null,
    ): DayOfWeek? = days
        .filter { day ->
            val date = weekStart.plusDays((day.value - 1).toLong())
            recovery?.allowsLongRun(date) != false
        }
        .maxWithOrNull(
            compareBy(
                { day: DayOfWeek -> if (day == preferredDay) 1 else 0 },
                { day: DayOfWeek -> availability.getValue(day) },
                { day: DayOfWeek -> weekendPriority(day) },
                { day: DayOfWeek -> day.value },
            ),
        )

    /** Saturday/Sunday > Friday > the rest (ADR 0045 §2.1). */
    private fun weekendPriority(day: DayOfWeek): Int = when (day) {
        DayOfWeek.SATURDAY, DayOfWeek.SUNDAY -> 2
        DayOfWeek.FRIDAY -> 1
        else -> 0
    }

    /**
     * Duration of a non-long session; the long day is sized separately from
     * these durations (ADR 0045 §2.2).
     */
    private fun plannedDuration(day: DayOfWeek, date: LocalDate, available: Int, plan: DurationPlan): Int = when {
        day in plan.postRaceDays -> {
            val cap = plan.recovery?.maxSessionMinutes(date)
            minOf(available, POST_RACE_EASY_MAX_MIN).let { if (cap != null) minOf(it, cap) else it }
        }

        day in plan.qualityDays -> minOf(available, MAX_QUALITY_MIN)

        day in plan.microDoseDays -> minOf(available, MICRO_DOSE_MIN)

        day == plan.stridesDay -> minOf(available, MICRO_DOSE_MIN)

        day == plan.taperStridesDay -> minOf(available, TAPER_STRIDES_MAX_MIN)

        else -> {
            val cap = plan.recovery?.maxSessionMinutes(date)
            minOf(available, MAX_EASY_MIN).let { if (cap != null) minOf(it, cap) else it }
        }
    }

    private data class DurationPlan(
        val qualityDays: Set<DayOfWeek>,
        val microDoseDays: Set<DayOfWeek>,
        val stridesDay: DayOfWeek?,
        val taperStridesDay: DayOfWeek?,
        val postRaceDays: List<DayOfWeek>,
        val recovery: RecoveryWindow?,
    )

    /** Product floor: 45 min for beginner/intermediate, 60 for advanced (FR-402). */
    private fun longRunFloor(experience: Experience): Int = longRunFloorMinutes(experience)

    private fun longRunCap(experience: Experience): Int = when (experience) {
        Experience.BEGINNER, Experience.INTERMEDIATE -> 150
        Experience.ADVANCED -> 180
    }

    /**
     * ADR 0045 §2.2. Availability is a hard ceiling; the floor beats the
     * 25–30% share target in small weeks; the long run prefers to be at least
     * five minutes longer than the longest other session. Deload/taper lower
     * the floor to 30 and let the post-scaling title stay honest.
     */
    private fun longRunTarget(
        maxAvailable: Int,
        experience: Experience,
        otherDurations: Collection<Int>,
        reducedByPeriodization: Boolean,
        ramp: LongRunRamp?,
    ): Int {
        val floor = if (reducedByPeriodization) SessionDayRules.MIN_LONG_MINUTES else longRunFloor(experience)
        val candidate = longRunCandidate(floor, otherDurations)
        val bounded = if (ramp != null) {
            maxOf(floor, minOf(candidate, ramp.limit))
        } else {
            candidate
        }
        return minOf(maxAvailable, longRunCap(experience), bounded)
    }

    /**
     * ADR 0067 §2.2: the desired long run before the day's availability. The
     * ramp only limits growth; it never forces a shorter week to grow.
     */
    private fun longRunRamp(
        floor: Int,
        otherDurations: Collection<Int>,
        reference: LongRunReference?,
        cap: Int,
    ): LongRunRamp {
        val candidate = longRunCandidate(floor, otherDurations)
        val limit = reference?.minutes?.plus(LONG_RUN_RAMP_MIN) ?: floor
        val desired = minOf(cap, maxOf(floor, minOf(candidate, limit)))
        return LongRunRamp(reference = reference, floor = floor, limit = limit, desired = desired)
    }

    private fun longRunCandidate(floor: Int, otherDurations: Collection<Int>): Int {
        val otherMinutes = otherDurations.sum()
        val longestOther = otherDurations.maxOrNull() ?: 0
        val shareTarget = (otherMinutes * LONG_TARGET_SHARE / (1.0 - LONG_TARGET_SHARE)).roundToInt()
        return maxOf(floor, longestOther + LONG_LONGER_MARGIN, shareTarget)
    }

    private data class LongRunRamp(val reference: LongRunReference?, val floor: Int, val limit: Int, val desired: Int)

    /**
     * Rebuilds the long-run title and copy from the final duration (ADR 0045
     * §2.3). Below the floor, the plan never claims a long run: it explains the
     * agenda limit and records `LONG_DAY_TOO_SHORT`. A deload/taper cut is not
     * an agenda limit, so it gets the honest title without the agenda hint.
     *
     * The long run is also kept as the longest session or tied with it (§2.7):
     * a per-date taper can shorten it more than an earlier easy day.
     */
    private fun applyLongRunHonesty(
        sessions: List<PlannedSession>,
        profile: AthleteProfile,
        availability: Map<DayOfWeek, Int>,
        reducedByPeriodization: Boolean,
        ramp: LongRunRamp? = null,
    ): List<PlannedSession> {
        val long = sessions.firstOrNull { it.type == WorkoutType.LONG && it.durationMin != null }
            ?: return sessions
        val duration = long.durationMin ?: return sessions
        val longestOther = sessions
            .filter { it.type != WorkoutType.LONG }
            .maxOfOrNull { it.durationMin ?: 0 } ?: 0
        val floor = longRunFloor(profile.experience)
        val dayMax = availability[long.date.dayOfWeek] ?: duration
        val copy = when {
            duration >= floor && duration >= longestOther && ramp != null ->
                longRunRampCopy(duration, floor, dayMax, ramp)

            duration >= floor && duration >= longestOther -> LongRunCopy(
                title = LONG_RUN_TITLE,
                rationale = "Longão em ritmo fácil: entre $floor e ${longRunCap(profile.experience)} min, " +
                    "mirando 25–30% do volume da semana.",
                decision = null,
            )

            duration < floor && reducedByPeriodization -> LongRunCopy(
                title = LONG_RUN_HONEST_TITLE,
                rationale = "Corrida mais longa em ritmo fácil: a semana reduzida encurta a " +
                    "sessão para $duration min; o piso de $floor min volta na semana normal.",
                decision = null,
            )

            duration < longestOther -> LongRunCopy(
                title = LONG_RUN_HONEST_TITLE,
                rationale = "Corrida mais longa em ritmo fácil: $duration min, abaixo de outra " +
                    "sessão de $longestOther min.",
                decision = PlanDecision(
                    reason = PlanDecisionReason.LONG_DAY_TOO_SHORT,
                    detail = "O longão ficou em $duration min, abaixo de outra sessão de $longestOther min.",
                ),
            )

            else -> {
                val day = dayLabel(long.date.dayOfWeek)
                val ceiling = minOf(floor + LONG_FLOOR_HINT_RANGE, longRunCap(profile.experience))
                LongRunCopy(
                    title = LONG_RUN_HONEST_TITLE,
                    rationale = "Corrida mais longa em ritmo fácil: seu dia mais longo tem " +
                        "$dayMax min; o piso para um longão é $floor min. Aumente a " +
                        "disponibilidade de $day para $floor–$ceiling min.",
                    decision = PlanDecision(
                        reason = PlanDecisionReason.LONG_DAY_TOO_SHORT,
                        detail = "Seu dia mais longo tem $dayMax min; o piso para um longão é $floor min.",
                    ),
                )
            }
        }
        return sessions.map { session ->
            if (session.type != WorkoutType.LONG) {
                val minutes = session.durationMin
                if (minutes != null && minutes > duration) {
                    session.copy(durationMin = duration)
                } else {
                    session
                }
            } else {
                session.copy(title = copy.title, rationale = copy.rationale, planDecision = copy.decision)
            }
        }
    }

    /**
     * ADR 0067 §2.4: names the last normal long run and the real limit. The
     * copy never presents a maintenance/reduction as an increase and never
     * promises the +10 when the agenda or the floor decided otherwise.
     */
    private fun longRunRampCopy(duration: Int, floor: Int, dayMax: Int, ramp: LongRunRamp): LongRunCopy {
        val reference = ramp.reference
        val rationale = when {
            reference == null ->
                "Primeiro longão do ciclo: piso de $floor min."

            ramp.limit < floor ->
                "Piso de $floor min para iniciante; o último longão foi ${reference.minutes} min, " +
                    "então o piso vence nesta volta."

            duration < ramp.desired && dayMax < ramp.desired ->
                "Agenda limita o longão a $dayMax min; o aumento de até $LONG_RUN_RAMP_MIN min " +
                    "fica para quando houver mais tempo."

            duration <= reference.minutes ->
                "Longão de $duration min; nesta semana o volume pede ${ramp.desired} min, " +
                    "sem aumento."

            else ->
                "Último longão de ${reference.minutes} min; nesta semana o limite é " +
                    "${ramp.limit} min (+$LONG_RUN_RAMP_MIN min)."
        }
        return LongRunCopy(title = LONG_RUN_TITLE, rationale = rationale, decision = null)
    }

    private fun dayLabel(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "segunda-feira"
        DayOfWeek.TUESDAY -> "terça-feira"
        DayOfWeek.WEDNESDAY -> "quarta-feira"
        DayOfWeek.THURSDAY -> "quinta-feira"
        DayOfWeek.FRIDAY -> "sexta-feira"
        DayOfWeek.SATURDAY -> "sábado"
        DayOfWeek.SUNDAY -> "domingo"
    }

    private data class PreferenceNotes(val longNote: String?, val qualityNote: String?)

    /**
     * Shared inputs for the day-preference explanations (R-PLAN-12). The
     * preference never creates a session or relaxes a guard; these notes only
     * name the day the engine chose and why the preferred one did not fit.
     */
    private data class PreferenceNoteContext(
        val availability: Map<DayOfWeek, Int>,
        val race: RacePlan?,
        val eventDates: Set<LocalDate>,
        val recovery: RecoveryWindow?,
        val previousSundayLong: PlannedSession?,
        val longDay: DayOfWeek?,
        val weekStart: LocalDate,
        val today: LocalDate,
    )

    private fun longPreferenceNote(
        preferred: DayOfWeek,
        longDay: DayOfWeek,
        longTitle: String?,
        context: PreferenceNoteContext,
    ): String? {
        if (preferred == longDay) {
            return "${longTitle ?: LONG_RUN_TITLE} em ${dayLabel(longDay)} como você escolheu. "
        }
        val date = context.weekStart.plusDays((preferred.value - 1).toLong())
        if (date < context.today) {
            return "Seu dia preferido (${dayLabel(preferred)}) já passou nesta semana; " +
                "a preferência vale a partir da próxima. "
        }
        return "Seu dia preferido para a sessão longa (${dayLabel(preferred)}) " +
            "${longPreferenceReason(preferred, date, context)}; ela ficou em ${dayLabel(longDay)}. "
    }

    private fun longPreferenceReason(preferred: DayOfWeek, date: LocalDate, context: PreferenceNoteContext): String =
        when {
            (context.availability[preferred] ?: 0) <= 0 -> "não está na sua agenda"
            (context.availability[preferred] ?: 0) < SessionDayRules.MIN_LONG_MINUTES -> "tem menos de 30 min"
            date in context.eventDates -> "é dia de prova"
            context.race != null && date == context.race.targetDate.minusDays(1) -> "é véspera da prova"
            context.recovery?.isActive(date) == true -> "está em recuperação"
            else -> "não era viável nesta semana"
        }

    private fun qualityPreferenceNote(
        preferredDays: Set<DayOfWeek>,
        qualityDays: Set<DayOfWeek>,
        context: PreferenceNoteContext,
    ): String? {
        val honored = qualityDays.filter { it in preferredDays }.sortedBy { it.value }
        val ordered = preferredDays.sortedBy { it.value }
        if (honored.isNotEmpty() && qualityDays.all { it in preferredDays }) {
            return "Treino forte nos dias que você escolheu. "
        }
        if (honored.isNotEmpty()) {
            val other = qualityDays.filter { it !in preferredDays }.sortedBy { it.value }.first()
            return "Treino forte em ${dayLabel(honored.first())} como você escolheu; " +
                "o outro ficou em ${dayLabel(other)} por segurança. "
        }
        if (ordered.all { context.weekStart.plusDays((it.value - 1).toLong()) < context.today }) {
            val days = ordered.joinToString(" e ") { dayLabel(it) }
            return if (ordered.size == 1) {
                "Seu dia preferido ($days) já passou nesta semana; " +
                    "a preferência vale a partir da próxima. "
            } else {
                "Seus dias preferidos ($days) já passaram nesta semana; " +
                    "a preferência vale a partir da próxima. "
            }
        }
        val first = ordered.firstOrNull { preferred ->
            context.weekStart.plusDays((preferred.value - 1).toLong()) >= context.today
        } ?: ordered.first()
        val date = context.weekStart.plusDays((first.value - 1).toLong())
        val reason = qualityPreferenceReason(first, date, context)
        return if (qualityDays.isEmpty()) {
            "O dia que você escolheu para o treino forte não era seguro; a semana ficou " +
                "sem treino forte. "
        } else {
            val landed = qualityDays.sortedBy { it.value }.joinToString(" e ") { dayLabel(it) }
            "O dia que você escolheu para o treino forte (${dayLabel(first)}) $reason; " +
                "ele ficou em $landed. "
        }
    }

    private fun qualityPreferenceReason(
        preferred: DayOfWeek,
        date: LocalDate,
        context: PreferenceNoteContext,
    ): String = when {
        (context.availability[preferred] ?: 0) <= 0 -> "não está na sua agenda"

        (context.availability[preferred] ?: 0) < SessionDayRules.MIN_QUALITY_MINUTES -> "tem menos de 25 min"

        date in context.eventDates -> "é dia de prova"

        context.race != null && context.race.isInTaperWindow(date) -> "está na semana da prova"

        context.recovery?.isActive(date) == true -> "está em recuperação"

        preferred == context.longDay -> "é o dia do longão"

        context.longDay != null && adjacentDays(preferred, context.longDay) -> "fica ao lado do longão"

        preferred == DayOfWeek.MONDAY && context.previousSundayLong != null ->
            "o longão de domingo ainda pesa na segunda"

        else -> "não era seguro"
    }

    private data class LongRunCopy(val title: String, val rationale: String, val decision: PlanDecision?)

    /**
     * Distance targets are derived from duration; after volume/taper/deload
     * scaling they must be rebuilt so the session never shows a stale distance.
     */
    private fun PlannedSession.withTargetsForDuration(
        profile: AthleteProfile,
        racePacePlan: RacePacePlan?,
    ): PlannedSession = copy(
        targets = PrescriptionPolicy.targets(
            type = type,
            profile = profile,
            durationMin = durationMin,
            racePace = racePacePlan.takeIf { qualityKind == QualityKind.RACE_PACE },
            qualityKind = qualityKind,
        ),
    )

    /** Volume-only reduction; intensity is preserved by keeping the session type. */
    private fun scaledMinutes(session: PlannedSession, factor: Double): Int {
        val current = requireNotNull(session.durationMin) { "Scaled session must have a duration" }
        val floor = when (session.type) {
            WorkoutType.QUALITY -> SessionDayRules.MIN_QUALITY_MINUTES
            WorkoutType.LONG -> SessionDayRules.MIN_LONG_MINUTES
            else -> SessionDayRules.MIN_EASY_MINUTES
        }
        return maxOf(floor, (current * factor).roundToInt())
    }

    /**
     * Scales the availability layout down to the volume target (ADR 0038).
     * The long run is the anchor: it shrinks proportionally but never below
     * its floor (45/60; 30 in deload/taper) and never grows. The other sessions
     * fit what remains of the target. D2: an overshoot is trimmed minute by
     * minute from sessions above their floors, never by dropping a whole
     * session. If the floors prevent reaching the target, the week stays above
     * it and the rationale declares a minimal week (ADR 0045 §2.4).
     */
    internal fun fitToVolume(sessions: List<PlannedSession>, targetMinutes: Int, longFloor: Int): FittedVolume {
        val current = sessions.sumOf { it.durationMin ?: 0 }
        if (current == 0 || targetMinutes >= current) {
            return FittedVolume(sessions)
        }
        val factor = targetMinutes.toDouble() / current
        val long = sessions.firstOrNull { it.type == WorkoutType.LONG && it.durationMin != null }
        val longCurrent = long?.durationMin ?: 0
        val longMinutes = if (long == null) 0 else scaledLongMinutes(longCurrent, longFloor, factor)
        val otherCurrent = current - longCurrent
        val otherTarget = targetMinutes - longMinutes
        val otherFactor = if (otherCurrent == 0) {
            0.0
        } else {
            (otherTarget.toDouble() / otherCurrent).coerceIn(0.0, 1.0)
        }
        val scaled = sessions.map { session -> scaleToVolume(session, longMinutes, otherFactor) }
        val balanced = fillToTarget(scaled, sessions, targetMinutes)
        return FittedVolume(trimToTarget(balanced, targetMinutes, longFloor).sortedBy { it.date })
    }

    /**
     * Rounding can leave the scaled week a few minutes below the target. Add
     * the missing minutes back up to each session's original dose (never above
     * the availability layout), so a target at or above the base is never
     * delivered short.
     */
    private fun fillToTarget(
        scaled: List<PlannedSession>,
        originals: List<PlannedSession>,
        targetMinutes: Int,
    ): List<PlannedSession> {
        val originalMinutes = originals.associate { it.date to (it.durationMin ?: 0) }
        val filled = scaled.toMutableList()
        var total = filled.sumOf { it.durationMin ?: 0 }
        while (total < targetMinutes) {
            val index = filled.indices
                .filter { index ->
                    val session = filled[index]
                    val minutes = session.durationMin ?: return@filter false
                    minutes < originalMinutes.getValue(session.date)
                }
                .maxByOrNull { index ->
                    val session = filled[index]
                    originalMinutes.getValue(session.date) - (session.durationMin ?: 0)
                } ?: break
            val session = filled[index]
            filled[index] = session.copy(durationMin = requireNotNull(session.durationMin) + 1)
            total += 1
        }
        return filled
    }

    /**
     * D2: removes the overshoot from the sessions with the most room above
     * their floor. Quality, the long run and the last easy day are never
     * dropped; when no minute can be removed, the target is declared unreachable.
     */
    private fun trimToTarget(
        sessions: List<PlannedSession>,
        targetMinutes: Int,
        longFloor: Int,
    ): List<PlannedSession> {
        val trimmed = sessions.toMutableList()
        var total = trimmed.sumOf { it.durationMin ?: 0 }
        while (total > targetMinutes) {
            val index = trimmed.indices
                .filter { index ->
                    val session = trimmed[index]
                    val minutes = session.durationMin ?: return@filter false
                    minutes > volumeFloor(session, longFloor)
                }
                .maxByOrNull { index ->
                    val session = trimmed[index]
                    (session.durationMin ?: 0) - volumeFloor(session, longFloor)
                } ?: break
            val session = trimmed[index]
            trimmed[index] = session.copy(durationMin = requireNotNull(session.durationMin) - 1)
            total -= 1
        }
        return trimmed
    }

    private fun volumeFloor(session: PlannedSession, longFloor: Int): Int {
        val minutes = session.durationMin ?: return 0
        return when (session.type) {
            WorkoutType.QUALITY -> SessionDayRules.MIN_QUALITY_MINUTES
            WorkoutType.LONG -> minOf(longFloor, minutes)
            else -> SessionDayRules.MIN_EASY_MINUTES
        }
    }

    /** The long run shrinks proportionally but never below its floor or above its current dose. */
    private fun scaledLongMinutes(longCurrent: Int, longFloor: Int, factor: Double): Int {
        val ownFloor = minOf(longFloor, longCurrent)
        return minOf(longCurrent, maxOf(ownFloor, (longCurrent * factor).roundToInt()))
    }

    private fun scaleToVolume(session: PlannedSession, longMinutes: Int, otherFactor: Double): PlannedSession {
        val minutes = session.durationMin ?: return session
        if (session.type == WorkoutType.LONG) return session.copy(durationMin = longMinutes)
        val floor = if (session.type ==
            WorkoutType.QUALITY
        ) {
            SessionDayRules.MIN_QUALITY_MINUTES
        } else {
            SessionDayRules.MIN_EASY_MINUTES
        }
        return session.copy(durationMin = maxOf(floor, (minutes * otherFactor).roundToInt()))
    }

    internal data class FittedVolume(val sessions: List<PlannedSession>)

    private enum class QualityReduction { TAPER, DELOAD }

    /**
     * A deload, taper, race, peak or recovery week never grows. A race week is
     * labeled first because it is also inside the taper window. The first week
     * after a recovery week also never grows (R-RACE-04): the athlete resumes
     * quality but without progression. PEAK keeps the volume stable
     * (R-PLAN-04 v2 direction, ADR 0041).
     */
    private fun volumeWeekBlock(
        race: RacePlan?,
        recoveryActive: Boolean,
        deload: Boolean,
        weekStart: LocalDate,
        days: List<DayOfWeek>,
        postRecovery: Boolean = false,
        mesoPhase: MesoPhase = MesoPhase.BASE,
    ): VolumeGrowthBlock {
        if (race != null && race.targetDate in weekStart..weekStart.plusDays(6)) {
            return VolumeGrowthBlock.RACE_WEEK
        }
        val dates = days.map { weekStart.plusDays((it.value - 1).toLong()) }
        if (race != null && dates.any { race.isInTaperWindow(it) }) return VolumeGrowthBlock.TAPER
        if (recoveryActive) return VolumeGrowthBlock.RECOVERY
        if (postRecovery) return VolumeGrowthBlock.RECOVERY
        if (mesoPhase == MesoPhase.PEAK) return VolumeGrowthBlock.PEAK
        if (deload) return VolumeGrowthBlock.DELOAD
        return VolumeGrowthBlock.NONE
    }

    /**
     * First week after a recovery week (gap 1–7 days after the end of the most
     * recent week carrying R-RACE-04). Derived from persisted weeks, never from
     * a volatile counter (ADR 0041 direction).
     */
    private fun isPostRecoveryWeek(references: List<WeeklyPlan>, targetWeekStart: LocalDate): Boolean {
        val latestEnd = references
            .filter { "R-RACE-04" in it.ruleIds }
            .maxOfOrNull { it.weekStart.plusDays(6) }
            ?: return false
        val gap = java.time.temporal.ChronoUnit.DAYS.between(latestEnd, targetWeekStart)
        return gap in 1..7
    }

    /** Monday of the week that contains the first day of the taper window. */
    private fun firstTaperWeekStart(race: RacePlan): LocalDate = race.targetDate
        .minusDays(race.taperWindowDays.toLong())
        .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** Deep cut (`0.45`) when any trainable day is inside the last seven days. */
    private fun taperWeeklyFactor(race: RacePlan, weekStart: LocalDate, days: List<DayOfWeek>): Double {
        val deepest = days.minOfOrNull { day ->
            race.daysTo(weekStart.plusDays((day.value - 1).toLong()))
        } ?: race.taperWindowDays.toLong()
        return if (deepest <= RacePlan.DEEP_CUT_DAYS) {
            RacePlan.DEEP_CUT_FACTOR
        } else {
            RacePlan.TAPER_FACTOR
        }
    }

    /**
     * ADR 0066 §2.3: names the real baseline source instead of always claiming
     * an average, and never promises the band when the agenda or the
     * per-session floors prevented it.
     */
    private fun taperRationale(
        baseline: TaperBaseline,
        target: Int?,
        availabilityCeiling: Int,
        deliveredMinutes: Int,
    ): String {
        val source = when (baseline.source) {
            TaperBaselineSource.AVERAGE_3_WEEKS ->
                "Semana de prova: volume 45 a 55% abaixo da média das 3 semanas anteriores " +
                    "(${baseline.minutes} min/semana)."

            TaperBaselineSource.FALLBACK_MAX_RECENT ->
                "Sem 3 semanas completas, o corte usa a maior semana forte recente " +
                    "(${baseline.minutes} min) como referência."

            TaperBaselineSource.NO_HISTORY ->
                "Semana de prova sem histórico de volume: o app não chuta o quanto cortar; " +
                    "o volume segue sua agenda."
        }
        val limit = when {
            target == null -> ""

            target > availabilityCeiling ->
                " A agenda limita esta semana a $availabilityCeiling min."

            deliveredMinutes > target ->
                " Alvo desta semana: $target min. Semana mínima: o piso por sessão " +
                    "impede o corte completo; o estímulo obrigatório foi mantido."

            else -> " Alvo desta semana: $target min."
        }
        return source + limit
    }

    private fun volumeRationale(
        decision: VolumeDecision,
        deliveredMinutes: Int,
        minimalWeek: Boolean,
        extraNote: String?,
    ): String {
        val base = decision.baseMinutes
        val week = decision.baseWeekStart?.format(WEEK_LABEL)
        val realGrowthPercent = if (base != null && base > 0) {
            ((deliveredMinutes - base) * 100.0 / base).roundToInt()
        } else {
            0
        }
        val deliveredHint = " Esta semana: $deliveredMinutes min."
        val minimalHint = if (minimalWeek) {
            " Semana mínima: o volume fica acima do alvo para preservar o piso do longão e a " +
                "dose mínima de cada sessão; isso não é progressão."
        } else {
            ""
        }
        val extraHint = if (extraNote != null) " $extraNote" else ""
        val suffix = "$minimalHint$extraHint"
        return when {
            base == null || week == null ->
                "Volume definido pela sua disponibilidade: ainda não há semana concluída " +
                    "com evidência para ajustar.$deliveredHint$suffix"

            decision.block in SPECIAL_VOLUME_BLOCKS ->
                "Na semana de $week você fez $base min. Esta semana: $deliveredMinutes min, " +
                    "sem aumento${volumeBlockHint(decision.block)}.$suffix"

            decision.cappedByAvailability ->
                "Na semana de $week você fez $base min. Esta semana: $deliveredMinutes min, " +
                    "limitado pela sua disponibilidade em ${decision.minutes} min" +
                    "${volumeBlockHint(decision.block)}.$suffix"

            decision.growthPercent > 0 && realGrowthPercent > 0 ->
                "Na semana de $week você fez $base min. Esta semana: $deliveredMinutes min " +
                    "(+$realGrowthPercent%, alvo de ${decision.minutes} min).$suffix"

            else ->
                "Na semana de $week você fez $base min. Esta semana: $deliveredMinutes min " +
                    "(alvo mantido em ${decision.minutes} min${volumeBlockHint(decision.block)}).$suffix"
        }
    }

    /**
     * FR-408 (ADR 0050 §2.2): credits the unplanned run without inflating
     * adherence. The base already contains every strong minute, so the extra is
     * the base minus the planned strong minutes the athlete actually completed;
     * a LEGACY completion is never strong and cannot appear here.
     */
    private fun extraTrainingNote(
        decision: VolumeDecision,
        volumeReferences: List<VolumeReference>,
        plans: List<WeeklyPlan>,
    ): String? {
        val baseWeekStart = decision.baseWeekStart ?: return null
        val baseReference = volumeReferences.firstOrNull { it.weekStart == baseWeekStart } ?: return null
        val basePlan = plans.firstOrNull { it.weekStart == baseWeekStart } ?: return null
        val doneStrong = basePlan.sessions.filter {
            it.status == SessionStatus.DONE && it.completionEvidence?.isStrong == true
        }
        val extra = baseReference.strongMinutes - doneStrong.sumOf { it.durationMin ?: 0 }
        if (extra <= 0) return null
        val trainable = basePlan.trainableSessions().size
        return "Seu treino extra contou para o volume (+$extra min além do plano), " +
            "mas a adesão considera só o plano (${doneStrong.size}/$trainable)."
    }

    private fun volumeBlockHint(block: VolumeGrowthBlock): String = when (block) {
        VolumeGrowthBlock.NONE,
        VolumeGrowthBlock.NO_HISTORY,
        -> ""

        VolumeGrowthBlock.NO_PREVIOUS_WEEK -> " (sem semana anterior concluída)"

        VolumeGrowthBlock.PREVIOUS_WEEK_BELOW_80 -> " (semana anterior abaixo de 80% de conclusão com evidência)"

        VolumeGrowthBlock.PREVIOUS_WEEK_SPECIAL -> " (semana anterior de descarga ou prova)"

        VolumeGrowthBlock.DELOAD -> " (descarga)"

        VolumeGrowthBlock.PEAK -> " (pico: volume estável)"

        VolumeGrowthBlock.TAPER, VolumeGrowthBlock.RACE_WEEK -> " (prova)"

        VolumeGrowthBlock.RECOVERY -> " (recuperação após a prova)"

        VolumeGrowthBlock.READINESS -> " (prontidão não está alta)"

        VolumeGrowthBlock.LOAD_UNKNOWN -> " (dados de carga insuficientes)"

        VolumeGrowthBlock.ACWR_UNRELIABLE -> " (histórico de carga em calibração)"

        VolumeGrowthBlock.ACWR_OUT_OF_RANGE -> " (carga recente fora da faixa)"

        VolumeGrowthBlock.MONOTONY_HIGH -> " (semana variou pouco)"

        VolumeGrowthBlock.STRAIN_SPIKE -> " (carga concentrou demais)"
    }

    private fun cappedConfidence(confidence: DataConfidence, cap: DataConfidence): DataConfidence {
        val rank = mapOf(DataConfidence.LOW to 0, DataConfidence.MEDIUM to 1, DataConfidence.HIGH to 2)
        return if (rank.getValue(confidence) <= rank.getValue(cap)) confidence else cap
    }

    private fun downgrade(confidence: DataConfidence): DataConfidence = when (confidence) {
        DataConfidence.HIGH -> DataConfidence.MEDIUM
        DataConfidence.MEDIUM, DataConfidence.LOW -> DataConfidence.LOW
    }

    companion object {
        /** Version of the weekly generation rules; persisted with each plan revision. */
        const val ENGINE_VERSION = "weekly-plan-v13"

        private const val RECOVERY_TITLE = "Recuperação: fácil e curto"
        private const val MICRO_DOSE_TITLE = "Acelerações curtas"
        private const val LONG_RUN_TITLE = "Longão"
        private const val LONG_RUN_HONEST_TITLE = "Corrida mais longa"
        private const val MICRO_DOSE_MIN = 25
        private const val TAPER_STRIDES_MAX_MIN = 25
        private const val MIN_TAPER_STRIDES_MIN = 20
        private const val RACE_EVE_DAYS = 2L
        private const val TAPER_STRIDES_OMITTED = "Sem um dia de 20–25 min na semana da prova, " +
            "esta semana fica sem acelerações; nenhum treino forte foi inventado."

        /** EASY curto após a prova na mesma semana (decisão do usuário 0, ADR 0043 §3.3). */
        private const val POST_RACE_EASY_MAX_MIN = 30
        private const val MAX_EASY_MIN = 60
        private const val MAX_QUALITY_MIN = 45

        /** Long-run target: 28% of the final week, so the share is a target, not a ceiling. */
        private const val LONG_TARGET_SHARE = 0.28
        private const val LONG_LONGER_MARGIN = 5

        /** ADR 0067: beginner long-run ramp ceiling per week. */
        private const val LONG_RUN_RAMP_MIN = 10
        private const val LONG_FLOOR_HINT_RANGE = 15
        private const val PROGRESSION_COMPLETION = 0.80

        /** Consistent weeks before the beginner swaps strides for intro fartlek (ADR 0047 §2.2). */
        private const val INTRO_FARTLEK_CONSISTENT_WEEKS = 4
        private const val DELOAD_FACTOR = 0.75
        private val SPECIAL_VOLUME_BLOCKS = setOf(
            VolumeGrowthBlock.DELOAD,
            VolumeGrowthBlock.PEAK,
            VolumeGrowthBlock.TAPER,
            VolumeGrowthBlock.RACE_WEEK,
            VolumeGrowthBlock.RECOVERY,
        )
        private val PT_BR: Locale = Locale.forLanguageTag("pt-BR")
        private val WEEK_LABEL: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM", PT_BR)
    }
}

/**
 * Long-run floor by experience (ADR 0045 §2.2). Kept at package level so the
 * replanner can bound a legacy long-run correction without duplicating the
 * product constant.
 */
internal fun longRunFloorMinutes(experience: Experience): Int = when (experience) {
    Experience.BEGINNER, Experience.INTERMEDIATE -> 45
    Experience.ADVANCED -> 60
}
