package com.meucoach.app.application

import com.meucoach.app.health.HealthSyncGate
import com.meucoach.app.ui.activities.formatDistance
import com.meucoach.app.ui.activities.formatDuration
import com.meucoach.app.ui.activities.paceLabel
import com.meucoach.app.ui.today.DayLoadUi
import com.meucoach.app.ui.today.ReadinessSignalUi
import com.meucoach.app.ui.today.RecoveryUi
import com.meucoach.app.ui.today.SignalTone
import com.meucoach.app.ui.today.TodayExecutionUi
import com.meucoach.app.ui.today.TodayUiState
import com.meucoach.app.ui.today.TodayWeatherContext
import com.meucoach.app.ui.today.WorkoutUi
import com.meucoach.app.ui.today.buildExplanation
import com.meucoach.app.ui.today.buildReadinessExplanation
import com.meucoach.app.ui.today.formatSleepDuration
import com.meucoach.app.ui.today.loadingTodayUiState
import com.meucoach.app.ui.today.neutralWorkoutPlaceholder
import com.meucoach.core.data.db.entity.plannedSessionId
import com.meucoach.core.data.repository.DailyPrescriptionRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.domain.briefing.SessionBriefingEngine
import com.meucoach.core.domain.cycle.CycleOverview
import com.meucoach.core.domain.cycle.CycleOverviewCalculator
import com.meucoach.core.domain.cycle.CycleOverviewInput
import com.meucoach.core.domain.feedback.WorkoutFeedback
import com.meucoach.core.domain.load.LoadSnapshot
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.HeatPolicy
import com.meucoach.core.domain.prescription.HeatSignal
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.RacePlan
import com.meucoach.core.domain.prescription.RecoveryWindow
import com.meucoach.core.domain.prescription.SessionMatcher
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.prescription.hasRestoredQuality
import com.meucoach.core.domain.readiness.DailyMetricsReadinessBuilder
import com.meucoach.core.domain.readiness.ReadinessCalculator
import com.meucoach.core.domain.readiness.ReadinessFlag
import com.meucoach.core.domain.readiness.ReadinessResult
import com.meucoach.core.domain.readiness.toSubjectiveCheckIn
import com.meucoach.core.domain.today.TodayDecision
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DailyCheckIn
import com.meucoach.core.model.DailyMetrics
import com.meucoach.core.model.RaceStatus
import com.meucoach.core.model.SessionExecution
import com.meucoach.core.model.WeatherHeat
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Inputs for [TodayDayAssembler.resolveEffects] (God-VM phase 4b, stage 1):
 * only what the effectful stage needs — the resolved day, the weather (heat
 * signal), the day-override dates (treadmill feeds the heat resolve,
 * low-impact acceptance feeds the decision) and the effective plan already
 * persisted by the caller. No clock, no zones: the assembler owns no clock
 * and the cycle race is derived inside from the resolved events.
 */
internal data class TodayEffectsInput(
    val resolved: ResolvedDay,
    val weather: TodayWeatherContext,
    val treadmillDate: LocalDate?,
    val lowImpactDate: LocalDate?,
    val effectivePlan: WeeklyPlan?,
)

/**
 * Output of the effectful stage: everything already computed or persisted,
 * carried so the UI stage never recomputes readiness/heat and never re-runs
 * a write. [cycleRace] rides along because the decision consumed it and the
 * cycle overview reuses the same derivation instead of recomputing it.
 */
internal data class DayEffects(
    val readiness: ReadinessResult,
    val heatSignal: HeatSignal,
    val decision: TodayDecision?,
    val prescription: DailyPrescription?,
    val competition: Boolean,
    val treadmillOverrideApplicable: Boolean,
    val treadmillHeatOverrideAvailable: Boolean,
    val cycleRace: RacePlan?,
)

/**
 * Inputs for [TodayDayAssembler.assembleUiState] (God-VM phase 4b, stage 2):
 * the day snapshot the effects stage ran on — captured atomically with
 * [effects] by the caller — plus the session-declined race offers snapshot
 * and the zone/now computed by the caller (the assembler owns no clock).
 *
 * [zoneId] is the profile-derived zone used by the cycle/volume projection
 * and the race offer; [deviceZoneId] is the device zone the activity
 * suggestions have always been matched in.
 */
internal data class TodayUiInput(
    val resolved: ResolvedDay,
    val weather: TodayWeatherContext,
    val treadmillDate: LocalDate?,
    val lowImpactDate: LocalDate?,
    val effectivePlan: WeeklyPlan?,
    val declinedRaceOffers: Set<String>,
    val zoneId: ZoneId,
    val deviceZoneId: ZoneId,
    val now: LocalTime,
    val effects: DayEffects,
)

/**
 * Assembles today's [TodayUiState] from the resolved day in two stages
 * (God-VM phase 4b), preserving the exact order the former single transform
 * computed everything (phase 4):
 *
 * 1. [resolveEffects] — everything with a write or depending on one:
 *    readiness, the heat signal, the day decision (whose use case persists
 *    today's prescription) and the blocked-session closure. The caller owns
 *    the week persistence/upgrade/retitle that precedes it and the clock.
 * 2. [assembleUiState] — read-only assembly from the [DayEffects] bundle:
 *    cycle overview, low-impact offer/active, activity suggestions,
 *    execution summary, restored-quality/week prescription history and the
 *    race confirmation offer over the [todayState] shell.
 */
internal class TodayDayAssembler(
    private val getTodayDecision: GetTodayDecision,
    private val prescriptionRepository: DailyPrescriptionRepository,
    private val undoRaceAutoCompletion: UndoRaceAutoCompletion,
    private val executionRepository: SessionExecutionRepository,
    private val weekAssembler: TodayWeekAssembler,
    private val gradeWorkout: GradeWorkoutUseCase? = null,
) {
    private val matcher = SessionMatcher()

    private data class CycleSection(
        val cycleRace: RacePlan?,
        val cycleOverview: CycleOverview?,
        val cycleOverviewError: Boolean,
    )

    private data class LowImpactSection(val lowImpactOfferDate: LocalDate?, val lowImpactActive: Boolean)

    private data class ExecutionSection(
        val suggestions: List<ActivitySuggestionUi>,
        val todayExecution: TodayExecutionUi?,
        val qualityRestored: Boolean,
        val weekPrescriptions: Map<LocalDate, DailyPrescription>,
        val weekGrades: Map<LocalDate, WorkoutFeedback>,
        val raceOffer: RaceConfirmationOfferUi?,
    )

    /**
     * Stage 1 (God-VM phase 4b): everything with a write or depending on one,
     * in the former transform's order — the cycle race derivation (pure, but
     * the decision consumes it), readiness, the heat signal, the day decision
     * (its use case persists today's prescription) and finally the
     * blocked-session closure, which used to head the execution section and
     * still runs before any UI read below. Returns the [DayEffects] bundle
     * so the UI stage recomputes neither readiness nor heat.
     */
    suspend fun resolveEffects(input: TodayEffectsInput): DayEffects {
        val resolved = input.resolved
        val context = resolved.context
        val weather = input.weather
        val treadmill = input.treadmillDate == context.today
        val lowImpactAcceptedToday = input.lowImpactDate == context.today
        val effectivePlan = input.effectivePlan
        val cycleRace = cycleRaceFor(resolved, context)
        val readiness = readinessResult(context.checkIn, context.metrics, context.today)
        // ADR 0079 §2.3/B4: the check-in always wins; without it, a trusted
        // forecast fills the day. The treadmill override only suppresses the
        // outdoor forecast and stays a preference for the local date.
        val treadmillOverrideApplicable = context.checkIn == null &&
            context.profile?.treadmillAccess == true &&
            weather.forecastHeat?.level == WeatherHeat.HOT
        val heatSignal = HeatPolicy.resolve(
            selfReport = context.checkIn?.heatLevel,
            forecast = weather.forecastHeat,
            treadmill = treadmill && treadmillOverrideApplicable,
        )
        // Competition wins and prevents any prescription calculation/persist
        // for the race day; the resolver owns the single branch.
        val decision = getTodayDecision(
            TodayDecisionRequest(
                date = context.today,
                profile = context.profile,
                readiness = readiness,
                load = context.load,
                heatSignal = heatSignal,
                plan = effectivePlan,
                recovery = resolved.recovery,
                race = cycleRace,
                startToRunWeek = resolved.startToRunWeek,
                checkIn = context.checkIn,
                lowImpactWalk = lowImpactAcceptedToday,
            ),
        )
        val prescription = (decision as? TodayDecision.Training)?.prescription
        val competition = decision is TodayDecision.Competition
        val treadmillHeatOverrideAvailable = treadmillOverrideApplicable && prescription?.isRest == false
        weekAssembler.closeBlockedSessionIfNeeded(
            plan = effectivePlan,
            prescription = prescription,
            today = context.today,
            illnessOrInjury = context.checkIn?.illnessOrInjury == true ||
                ReadinessFlag.ILLNESS_OR_INJURY in readiness.flags,
        )
        return DayEffects(
            readiness = readiness,
            heatSignal = heatSignal,
            decision = decision,
            prescription = prescription,
            competition = competition,
            treadmillOverrideApplicable = treadmillOverrideApplicable,
            treadmillHeatOverrideAvailable = treadmillHeatOverrideAvailable,
            cycleRace = cycleRace,
        )
    }

    /**
     * Stage 2 (God-VM phase 4b): read-only assembly of [TodayUiState] from
     * the [DayEffects] bundle — cycle overview, low-impact offer/active,
     * activity suggestions, execution summary, restored-quality/week
     * prescription history and the race confirmation offer over the
     * [todayState] shell, in the former transform's order. This stage is
     * suspend only because the remaining reads (prescription versions and
     * latest-for-week, execution lookup) are suspend queries; it performs
     * no writes and reuses the bundle instead of recomputing readiness,
     * heat or the day decision.
     */
    suspend fun assembleUiState(input: TodayUiInput): TodayUiState {
        val resolved = input.resolved
        val context = resolved.context
        val treadmill = input.treadmillDate == context.today
        val lowImpactAcceptedToday = input.lowImpactDate == context.today
        val effectivePlan = input.effectivePlan
        val zone = input.zoneId
        val effects = input.effects
        val cycle = cycleSection(
            resolved = resolved,
            context = context,
            effectivePlan = effectivePlan,
            zone = zone,
            cycleRace = effects.cycleRace,
        )
        val lowImpact = lowImpactSection(
            resolved = resolved,
            context = context,
            effectivePlan = effectivePlan,
            prescription = effects.prescription,
            competition = effects.competition,
            lowImpactAcceptedToday = lowImpactAcceptedToday,
        )
        val execution = executionSection(
            resolved = resolved,
            context = context,
            effectivePlan = effectivePlan,
            deviceZone = input.deviceZoneId,
            zone = zone,
            effects = effects,
            declinedRaceOffers = input.declinedRaceOffers,
        )
        val assembled = todayState(
            checkIn = context.checkIn,
            metrics = context.metrics,
            profile = context.profile,
            load = context.load,
            today = context.today,
            now = input.now,
            plan = effectivePlan,
            prescription = effects.prescription,
            decision = effects.decision,
            eventDates = resolved.events.map { event -> event.targetDate }.toSet(),
            recovery = resolved.recovery,
            isSyncingData = resolved.dataGate is HealthSyncGate.Idle ||
                resolved.dataGate is HealthSyncGate.Syncing,
            dataIncomplete = resolved.dataGate is HealthSyncGate.Failed,
            kmByDay = context.kmByDay,
            weeklyLoadKm = context.weeklyLoadKm,
            recentActivity = context.recentActivity,
            activitySuggestions = execution.suggestions,
            todayExecution = execution.todayExecution,
            completionMessage = null,
            raceOffer = execution.raceOffer,
        )
        return assembled.copy(
            plan = assembled.plan.copy(
                weekPrescriptions = execution.weekPrescriptions,
                weekGrades = execution.weekGrades,
                nextWeekPlan = resolved.nextWeekPlan,
                cycleOverview = cycle.cycleOverview,
                cycleOverviewError = cycle.cycleOverviewError,
            ),
            workout = assembled.workout.copy(
                qualityRestored = execution.qualityRestored,
                treadmillHeatOverride = treadmill && effects.treadmillOverrideApplicable,
                treadmillHeatOverrideAvailable = effects.treadmillHeatOverrideAvailable,
                lowImpactOfferDate = lowImpact.lowImpactOfferDate,
                lowImpactAccepted = lowImpact.lowImpactActive,
            ),
        )
    }

    /**
     * The race that frames the cycle and the day decision: the most recently
     * updated planned event, or the profile goal when there are no events.
     * Pure derivation, shared by both stages (stage 1 feeds it to the
     * decision; stage 2 reuses it through [DayEffects.cycleRace]).
     */
    private fun cycleRaceFor(resolved: ResolvedDay, context: TodayContext): RacePlan? = resolved.events
        .filter { it.status == RaceStatus.PLANNED }
        .maxByOrNull { it.updatedAt }
        ?.let(RacePlan::from)
        ?: RacePlan.from(context.profile?.goal)?.takeIf { resolved.events.isEmpty() }

    private fun cycleSection(
        resolved: ResolvedDay,
        context: TodayContext,
        effectivePlan: WeeklyPlan?,
        zone: ZoneId,
        cycleRace: RacePlan?,
    ): CycleSection {
        val cycleReferences = if (cycleRace == null) {
            emptyList()
        } else {
            context.profile?.let {
                VolumeReferenceProjection.build(
                    plans = resolved.recentWeeks + listOfNotNull(effectivePlan),
                    activities = context.activities,
                    zoneId = zone,
                    executions = context.executions,
                    anchorWeekStart = context.today.with(
                        java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY),
                    ),
                ).references
            }.orEmpty()
        }
        val cycleResult = context.profile?.let { profile ->
            runCatching {
                CycleOverviewCalculator.calculate(
                    CycleOverviewInput(
                        today = context.today,
                        experience = profile.experience,
                        race = cycleRace,
                        raceUpdatedOn = resolved.raceUpdatedOn,
                        currentPlan = effectivePlan,
                        nextWeekPlan = resolved.nextWeekPlan,
                        references = cycleReferences,
                        recovery = resolved.recovery,
                        startToRunWeek = resolved.startToRunWeek,
                    ),
                )
            }
        }
        val cycleOverview = cycleResult?.getOrNull()
        val cycleOverviewError = cycleResult?.isFailure == true
        return CycleSection(
            cycleRace = cycleRace,
            cycleOverview = cycleOverview,
            cycleOverviewError = cycleOverviewError,
        )
    }

    private fun lowImpactSection(
        resolved: ResolvedDay,
        context: TodayContext,
        effectivePlan: WeeklyPlan?,
        prescription: DailyPrescription?,
        competition: Boolean,
        lowImpactAcceptedToday: Boolean,
    ): LowImpactSection {
        // ADR 0092: the offer only exists while today's planner still lets the
        // athlete choose; the engine re-checks every guard before swapping.
        val lowImpactSession = effectivePlan?.sessions?.firstOrNull { it.date == context.today }
        val eligible = lowImpactOfferEligible(
            prescription = prescription,
            competition = competition,
            lowImpactAcceptedToday = lowImpactAcceptedToday,
            lowImpactSession = lowImpactSession,
            startToRunWeek = resolved.startToRunWeek,
        )
        val lowImpactOfferDate = context.today.takeIf { eligible }
        val lowImpactActive = prescription?.structure?.lowImpact == true &&
            lowImpactSession?.status == SessionStatus.PLANNED
        return LowImpactSection(
            lowImpactOfferDate = lowImpactOfferDate,
            lowImpactActive = lowImpactActive,
        )
    }

    private fun lowImpactOfferEligible(
        prescription: DailyPrescription?,
        competition: Boolean,
        lowImpactAcceptedToday: Boolean,
        lowImpactSession: PlannedSession?,
        startToRunWeek: Int?,
    ): Boolean = !competition &&
        !lowImpactAcceptedToday &&
        prescription?.structure?.lowImpact != true &&
        (
            prescription?.prescribedType == WorkoutType.EASY ||
                prescription?.prescribedType == WorkoutType.LONG
            ) &&
        (
            prescription?.plannedType == WorkoutType.EASY ||
                prescription?.plannedType == WorkoutType.LONG
            ) &&
        lowImpactSession?.status == SessionStatus.PLANNED &&
        lowImpactSession?.structure?.isStartToRun != true &&
        startToRunWeek == null

    private suspend fun executionSection(
        resolved: ResolvedDay,
        context: TodayContext,
        effectivePlan: WeeklyPlan?,
        deviceZone: ZoneId,
        zone: ZoneId,
        effects: DayEffects,
        declinedRaceOffers: Set<String>,
    ): ExecutionSection {
        val prescription = effects.prescription
        val competition = effects.competition
        val suggestions = suggestionsFor(
            plan = effectivePlan,
            prescription = prescription,
            context = context,
            zone = deviceZone,
            competition = competition,
            matcher = matcher,
        )
        val todaySession = effectivePlan?.sessions?.firstOrNull { it.date == context.today }
        // NO_PLAN concluído manualmente (Onda 4b): sem sessão no plano hoje, a
        // conclusão é a execução órfã `noplan-<today>` já carregada no contexto;
        // a chave é a data, então a órfã de outro dia nunca marca hoje.
        val todayExecution = when {
            competition -> null

            todaySession != null && effectivePlan != null ->
                executionUi(effectivePlan, todaySession, context)

            else -> noPlanExecutionUi(context.executions, context.today)
        }
        // C4-31 (ADR 0044 §2.5): a planned quality that the day downgraded
        // and later restored before it was done. History is read only when
        // the current decision already keeps a planned quality.
        val qualityRestored = prescription?.prescribedType == WorkoutType.QUALITY &&
            prescription.adjustment == PrescriptionAdjustment.KEEP &&
            todaySession?.status == SessionStatus.PLANNED &&
            prescriptionRepository.getVersions(context.today).hasRestoredQuality()
        val weekPrescriptions = effectivePlan
            ?.let { prescriptionRepository.getLatestForWeek(it.weekStart) }
            .orEmpty()
        // ADR 0110: the whole week in one batch (forWeek never reads samples);
        // any failure degrades to an empty map and the plan renders chip-free.
        val weekGrades = effectivePlan?.weekStart?.let { weekStart ->
            gradeWorkout?.let { grader ->
                runCatching { grader.forWeek(weekStart) }.getOrDefault(emptyMap())
            }
        }.orEmpty()
        val raceOffer = raceOfferForToday(
            decision = effects.decision,
            context = context,
            zone = zone,
            raceLinkedActivityIds = resolved.events.mapNotNull { it.activityId }.toSet(),
            declinedActivityIds = undoRaceAutoCompletion.declinedActivityIds() + declinedRaceOffers,
        )
        return ExecutionSection(
            suggestions = suggestions,
            todayExecution = todayExecution,
            qualityRestored = qualityRestored,
            weekPrescriptions = weekPrescriptions,
            weekGrades = weekGrades,
            raceOffer = raceOffer,
        )
    }

    private suspend fun executionUi(
        plan: WeeklyPlan,
        session: com.meucoach.core.domain.prescription.PlannedSession,
        context: TodayContext,
    ): TodayExecutionUi? {
        if (session.status != SessionStatus.DONE) return null
        val execution = session.executionId?.let { executionRepository.getExecution(it) }
            ?: executionRepository.getForSession(plannedSessionId(plan.weekStart, session.date))
        val activity = session.activityId?.let { id -> context.activities.firstOrNull { it.id == id } }
        return TodayExecutionUi(
            duration = (execution?.durationSec ?: activity?.durationSec)?.let(::formatDuration),
            distance = activity?.distance?.let { "${formatDistance(it)} km" },
            pace = activity?.averagePace?.let { "${paceLabel(it)} /km" },
            rpe = execution?.rpe,
            activityId = session.activityId,
            withoutRunData = session.completionEvidence == CompletionEvidence.MANUAL,
        )
    }
}

/**
 * Manual summary of today's orphan NO_PLAN execution (`noplan-<today>`, written
 * by CompleteSession only through the MANUAL path): same shape as a planned
 * MANUAL completion — duration/RPE only, never distance, pace or an activity.
 * Keyed by exact date, so another day's orphan never marks today.
 */
internal fun noPlanExecutionUi(executions: List<SessionExecution>, today: LocalDate): TodayExecutionUi? {
    val orphan = executions.firstOrNull { it.plannedSessionId == "noplan-$today" } ?: return null
    return TodayExecutionUi(
        duration = formatDuration(orphan.durationSec),
        distance = null,
        pace = null,
        rpe = orphan.rpe,
        activityId = null,
        withoutRunData = true,
    )
}

/** Only an explicit prescription (or a Training decision) feeds the workout card. */
private fun dayPrescriptionFor(decision: TodayDecision?, prescription: DailyPrescription?): DailyPrescription? =
    when (decision) {
        is TodayDecision.Competition -> null
        is TodayDecision.Training -> decision.prescription
        null -> prescription
    }

/** Overlays the persisted day decision on the neutral shell when there is no prescription yet. */
internal fun todayState(
    checkIn: DailyCheckIn?,
    metrics: List<DailyMetrics> = emptyList(),
    profile: AthleteProfile? = null,
    activities: List<ActivitySummary> = emptyList(),
    load: LoadSnapshot? = null,
    today: LocalDate,
    now: LocalTime = LocalTime.NOON,
    plan: WeeklyPlan? = null,
    prescription: DailyPrescription? = null,
    decision: TodayDecision? = null,
    eventDates: Set<LocalDate> = emptySet(),
    kmByDay: Map<LocalDate, Double> = emptyMap(),
    weeklyLoadKm: Double? = null,
    recentActivity: RecentActivityUi? = null,
    activitySuggestions: List<ActivitySuggestionUi> = emptyList(),
    todayExecution: TodayExecutionUi? = null,
    completionMessage: String? = null,
    raceOffer: RaceConfirmationOfferUi? = null,
    recovery: RecoveryWindow? = null,
    isSyncingData: Boolean = false,
    dataIncomplete: Boolean = false,
): TodayUiState {
    val inputs = DailyMetricsReadinessBuilder.build(metrics, today)
    val signals = inputs.signals.copy(
        illnessOrInjury = inputs.signals.illnessOrInjury || checkIn?.illnessOrInjury == true,
    )
    val result = ReadinessCalculator.calculate(
        checkIn = checkIn?.toSubjectiveCheckIn(),
        sleep = inputs.sleep,
        hrv = inputs.hrv,
        restingHeartRate = inputs.restingHeartRate,
        signals = signals,
    )
    val warning = result.level != com.meucoach.core.model.ReadinessLevel.GREEN
    val base = loadingTodayUiState(today, now)
    val days = dayLoads(today, kmByDay)
    val competition = decision is TodayDecision.Competition
    val dayPrescription = dayPrescriptionFor(decision, prescription)
    val todaySession = plan?.sessions?.firstOrNull { it.date == today }
    val briefing = if (competition) {
        null
    } else {
        dayPrescription?.let { SessionBriefingEngine().brief(it, todaySession?.status) }
    }
    val explanation = if (!competition && profile != null && dayPrescription != null) {
        buildExplanation(
            checkIn = checkIn,
            inputs = inputs,
            result = result,
            prescription = dayPrescription,
            load = load,
        )
    } else {
        null
    }
    val readinessExplanation = buildReadinessExplanation(
        checkIn = checkIn,
        inputs = inputs,
        result = result,
    )
    val race = raceDerived(decision, profile, activities, today)
    return base.copy(
        header = base.header.copy(
            athleteName = profile?.name.orEmpty(),
            avatarPath = profile?.avatarPath,
            cityLabel = profile?.city.orEmpty(),
        ),
        readiness = base.readiness.copy(
            score = result.score,
            level = result.level,
            confidence = result.confidence,
            hasData = !(ReadinessFlag.INSUFFICIENT_DATA in result.flags && result.components.isEmpty()),
            signals = buildSignals(
                checkIn = checkIn,
                inputs = inputs,
                result = result,
                warning = warning,
                illness = signals.illnessOrInjury,
            ),
            explanation = readinessExplanation,
            hasCheckedIn = checkIn != null,
        ),
        workout = base.workout.copy(
            workout = dayPrescription?.toWorkoutUi() ?: neutralWorkoutPlaceholder(),
            prescription = dayPrescription,
            briefing = briefing,
            decision = decision,
            explanation = explanation,
            todayExecution = if (competition) null else todayExecution,
            activitySuggestions = if (competition) emptyList() else activitySuggestions,
            raceOffer = raceOffer,
            raceProjection = race.projection,
            racePrediction = race.prediction,
            raceActivityAvailable = race.activityAvailable,
            illnessOrInjury = signals.illnessOrInjury,
        ),
        plan = base.plan.copy(
            plan = plan,
            availabilityMinutes = profile?.weeklyAvailability?.minutesByDay.orEmpty(),
            eventDates = eventDates,
            recovery = recovery?.takeIf { it.isActive(today) }?.let {
                RecoveryUi(
                    dayOfWindow = it.dayOfWindow(today),
                    totalDays = it.totalDays,
                    until = it.race.raceDate.plusDays(it.totalDays.toLong()),
                )
            },
        ),
        load = base.load.copy(
            weeklyLoadKm = weeklyLoadKm,
            days = days,
            ctl = load?.ctl?.roundToInt(),
            atl = load?.atl?.roundToInt(),
            tsb = load?.tsb?.roundToInt(),
            acwr = load?.acwr,
            acwrReliable = load?.acwrReliable ?: false,
            loadDataState = load?.dataState,
            loadMetric = load?.daily?.lastOrNull()?.metric,
            recentActivity = recentActivity,
        ),
        completionMessage = completionMessage,
        isSyncingData = isSyncingData,
        dataIncomplete = dataIncomplete,
        habitualTrainingTimeLabel = formatHabitualTrainingTime(profile?.preferredTrainingTimeMinutes),
    )
}

private fun dayLoads(today: LocalDate, kmByDay: Map<LocalDate, Double>): List<DayLoadUi> {
    val weekStart = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
    val dayLabels = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")
    return (0..6).map { offset ->
        val date = weekStart.plusDays(offset.toLong())
        DayLoadUi(
            label = dayLabels[offset],
            loadKm = kmByDay[date] ?: 0.0,
            isToday = date == today,
        )
    }
}

private data class RaceDerived(
    val projection: com.meucoach.core.domain.race.RaceTargetProjection?,
    val prediction: com.meucoach.core.domain.race.RacePredictionResult?,
    val activityAvailable: Boolean,
)

private fun raceDerived(
    decision: TodayDecision?,
    profile: AthleteProfile?,
    activities: List<ActivitySummary>,
    today: LocalDate,
): RaceDerived {
    val event = (decision as? TodayDecision.Competition)?.event
    return RaceDerived(
        projection = event?.let {
            com.meucoach.core.domain.race.RaceTargetProjector.project(it.distance, it.targetTimeSec)
        },
        prediction = event?.let {
            profile?.let { athlete ->
                com.meucoach.core.domain.race.RaceTimePredictor.predict(athlete, it.distance, today)
            }
        },
        activityAvailable = event?.activityId?.let { id -> activities.any { it.id == id } } ?: false,
    )
}

/**
 * Habitual training time in pt-BR ("18h", "18h30"); null stays null — the
 * profile never invents a time. Minutes outside the profile's validated
 * range cannot occur here (AthleteProfile requires 0 until 1440).
 */
private fun formatHabitualTrainingTime(minutes: Int?): String? = minutes?.let { total ->
    val hours = total / 60
    val remainder = total % 60
    if (remainder == 0) {
        "${hours}h"
    } else {
        "${hours}h${remainder.toString().padStart(2, '0')}"
    }
}

private fun DailyPrescription.toWorkoutUi() = WorkoutUi(
    title = title,
    zone = if (structure?.isStartToRun == true) {
        "Começo · conversa"
    } else {
        when (prescribedType) {
            com.meucoach.core.domain.prescription.WorkoutType.EASY,
            com.meucoach.core.domain.prescription.WorkoutType.LONG,
            -> "Z2 · leve"

            com.meucoach.core.domain.prescription.WorkoutType.QUALITY -> targets.zone?.let { "Forte · $it" }
                ?: targets.rpe?.let { "Forte · RPE $it" }
                ?: "Forte"

            com.meucoach.core.domain.prescription.WorkoutType.REST -> "—"
        }
    },
    duration = prescribedDurationMin?.toString() ?: "—",
    distance = targets.distanceKm?.let { String.format(PT_BR, "%.1f", it) } ?: "—",
    pace = targets.pace?.let { "${it.fast.format()}–${it.slow.format()}" } ?: "—",
    heartRate = targets.heartRate?.let { target ->
        target.maxBpm?.let { max -> "${target.minBpm}–$max" } ?: "${target.minBpm}+"
    } ?: "—",
    rationale = rationale,
    rpe = targets.rpe,
    canTrain = !isRest,
)

private fun buildSignals(
    checkIn: DailyCheckIn?,
    inputs: com.meucoach.core.domain.readiness.ReadinessInputs,
    result: com.meucoach.core.domain.readiness.ReadinessResult,
    warning: Boolean,
    illness: Boolean,
): List<ReadinessSignalUi> = buildList {
    // SPORTS_SCIENCE §7.2: tone/label derive from the domain component bands
    // (Verde >=70, Ambar 40-69, Vermelho <40); the UI only translates them.
    sleepSignal(inputs.sleep, result)?.let { add(it) }
    hrvSignal(inputs.hrv, result)?.let { add(it) }
    restingHeartRateSignal(inputs.restingHeartRate, result)?.let { add(it) }
    if (isEmpty()) {
        add(
            ReadinessSignalUi(
                label = "Check-in",
                value = checkIn?.let { "Recuperação ${it.hooperSum}/20" } ?: "Pendente",
                hint = when {
                    checkIn == null -> "sono, energia e dor"
                    illness -> "sinal de alerta"
                    warning -> "revisar o dia"
                    else -> "menor é melhor"
                },
                tone = if (warning) SignalTone.WARNING else SignalTone.NEUTRAL,
            ),
        )
    } else if (checkIn != null && illness) {
        add(
            ReadinessSignalUi(
                label = "Alerta",
                value = "Doença/lesão",
                hint = "sem treino forte",
                tone = SignalTone.WARNING,
            ),
        )
    }
}

private fun signalTone(level: com.meucoach.core.model.ReadinessLevel?): SignalTone = when (level) {
    com.meucoach.core.model.ReadinessLevel.RED -> SignalTone.WARNING
    com.meucoach.core.model.ReadinessLevel.GREEN -> SignalTone.POSITIVE
    else -> SignalTone.NEUTRAL
}

private fun sleepSignal(
    sleep: com.meucoach.core.domain.readiness.SleepMetrics?,
    result: com.meucoach.core.domain.readiness.ReadinessResult,
): ReadinessSignalUi? {
    val metrics = sleep ?: return null
    val level =
        result.componentLevels[com.meucoach.core.domain.readiness.ReadinessComponent.SLEEP]
    return ReadinessSignalUi(
        label = "Sono",
        value = formatSleepDuration(metrics.durationMin),
        hint = if (metrics.durationMin < 360) "abaixo de 6 h" else null,
        // Sleep exception: adequate stays NEUTRAL (never POSITIVE); short sleep is RED (<40).
        tone = if (level == com.meucoach.core.model.ReadinessLevel.RED) {
            SignalTone.WARNING
        } else {
            SignalTone.NEUTRAL
        },
    )
}

private fun hrvSignal(
    hrv: com.meucoach.core.domain.readiness.HrvMetrics?,
    result: com.meucoach.core.domain.readiness.ReadinessResult,
): ReadinessSignalUi? {
    val metrics = hrv ?: return null
    val level =
        result.componentLevels[com.meucoach.core.domain.readiness.ReadinessComponent.HRV]
    return ReadinessSignalUi(
        label = "Variabilidade",
        value = when (level) {
            com.meucoach.core.model.ReadinessLevel.RED -> "abaixo"
            com.meucoach.core.model.ReadinessLevel.GREEN -> "acima"
            else -> "média"
        },
        hint = "${metrics.validNights} noites",
        tone = signalTone(level),
    )
}

private fun restingHeartRateSignal(
    restingHeartRate: com.meucoach.core.domain.readiness.RestingHeartRateMetrics?,
    result: com.meucoach.core.domain.readiness.ReadinessResult,
): ReadinessSignalUi? {
    val metrics = restingHeartRate ?: return null
    val delta = metrics.average7dBpm - metrics.baseline30dBpm
    val rounded = delta.roundToInt()
    val level =
        result.componentLevels[com.meucoach.core.domain.readiness.ReadinessComponent.RESTING_HEART_RATE]
    return ReadinessSignalUi(
        label = "FC de repouso",
        value = if (rounded == 0) "estável" else String.format(PT_BR, "%+d bpm", rounded),
        hint = if (rounded == 0) null else "média mensal",
        tone = signalTone(level),
    )
}

private val PT_BR = Locale.forLanguageTag("pt-BR")
