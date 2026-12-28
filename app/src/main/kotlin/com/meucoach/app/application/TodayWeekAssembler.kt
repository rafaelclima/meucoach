package com.meucoach.app.application

import com.meucoach.app.health.HealthSyncGate
import com.meucoach.app.time.weekStart
import com.meucoach.core.data.db.entity.plannedSessionId
import com.meucoach.core.data.repository.CheckInRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.prescription.CompletedRace
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PainToleranceEvaluator
import com.meucoach.core.domain.prescription.RacePlan
import com.meucoach.core.domain.prescription.RecoveryWindow
import com.meucoach.core.domain.prescription.SessionClosureReason
import com.meucoach.core.domain.prescription.SessionCompletionRules
import com.meucoach.core.domain.prescription.SessionRelocator
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.SessionTitleUpgrades
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WeeklyPlanGenerator
import com.meucoach.core.domain.prescription.WeeklyPlanInput
import com.meucoach.core.domain.prescription.isStartToRun
import com.meucoach.core.domain.replan.DATA_INCOMPLETE_RULE_ID
import com.meucoach.core.domain.replan.ReplanTrigger
import com.meucoach.core.model.RaceEvent
import com.meucoach.core.model.RaceStatus
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import kotlin.reflect.KClass

/**
 * Raw inputs for assembling the visible week and the Sunday preview.
 *
 * [historyReady] and [gateSettled] are computed by the caller from the same
 * reactive state the assembler used to read inline; [fallbackZoneId] is the
 * device zone used only when the profile timezone cannot be parsed.
 */
internal data class TodayWeekInput(
    val context: TodayContext,
    val storedPlan: WeeklyPlan?,
    val previousWeek: WeeklyPlan?,
    val recentWeeks: List<WeeklyPlan>,
    val weekNumberInBlock: Int,
    val historyReady: Boolean,
    val events: List<RaceEvent>,
    val gateSettled: Boolean,
    val dataIncomplete: Boolean,
    val fallbackZoneId: ZoneId,
    val startToRunWeek: Int? = null,
    val graduatedOn: LocalDate? = null,
)

/**
 * The assembled week exactly as the day pipeline produced it before the
 * extraction: the visible plan, the Sunday preview for next week and the
 * volume projection behind a freshly generated plan (`null` when the stored
 * plan is reused or no plan could be generated).
 */
internal data class TodayWeekResult(
    val weeklyPlan: WeeklyPlan?,
    val planIsStored: Boolean,
    val nextWeekPreview: WeeklyPlan?,
    val nextWeekIsStored: Boolean,
    val volumeProjection: VolumeProjection?,
    val recovery: RecoveryWindow?,
    val raceUpdatedOn: LocalDate?,
)

internal data class ResolvedDay(
    val context: TodayContext,
    val plan: WeeklyPlan?,
    /** True when [plan] is the persisted week rather than a fresh generation. */
    val planIsStored: Boolean,
    /** Provisional plan for next week, generated on Sunday; null otherwise. */
    val nextWeekPlan: WeeklyPlan? = null,
    val nextWeekIsStored: Boolean = false,
    val events: List<RaceEvent>,
    val recentWeeks: List<WeeklyPlan>,
    /** Local date of the last edit of the planned race, when there is one. */
    val raceUpdatedOn: LocalDate?,
    val recovery: RecoveryWindow?,
    val dataGate: HealthSyncGate,
    /** Start-phase week from DataStore (ADR 0087); null outside the Começo. */
    val startToRunWeek: Int? = null,
)

/**
 * Minimal slice of the day pipeline's resolved day that [TodayWeekAssembler.persistAndUpgrade]
 * needs: the assembled visible plan (and whether it came from storage), the
 * Sunday preview of next week and the sync gate outcome.
 */
internal data class ResolvedWeek(
    val plan: WeeklyPlan?,
    val planIsStored: Boolean,
    val nextWeekPlan: WeeklyPlan?,
    val nextWeekIsStored: Boolean,
    val dataGate: HealthSyncGate,
)

/**
 * Outcome of [TodayWeekAssembler.persistAndUpgrade]: the plan the day state
 * must use (the stored week after a successful opening upgrade, otherwise the
 * assembled one) and the user-facing upgrade copy, when an upgrade applied.
 * The caller only surfaces [upgradeMessage]; it never decides the upgrade.
 */
internal data class PersistResult(val effectivePlan: WeeklyPlan?, val upgradeMessage: String?)

/**
 * Assembles the current civil week and the Sunday preview of the next one.
 *
 * Extracted from `TodayViewModel.resolvedDay` (phase 1): generation,
 * the Sunday preview lookup/generation and the volume projection moved
 * here unchanged. Phase 2a also moved the writes that used to sit in the
 * day-state transform — persisting the fresh plan, the Sunday preview and
 * the automatic opening upgrade — into [persistAndUpgrade], deduplicated
 * per assembler lifetime. Phase 3 moved the remaining day-transform writes
 * (the legacy-title repair and closing a rest-blocked session) into
 * [retitleLegacySessionsIfNeeded] and [closeBlockedSessionIfNeeded], under
 * the same lock and dedup discipline; the ViewModel no longer writes here.
 * Repository reads (`getWeek`, history window, all check-ins) stay in this
 * class because the preview needs them at the same point of the transform.
 */
internal class TodayWeekAssembler(
    private val planRepository: TrainingPlanRepository,
    private val checkInRepository: CheckInRepository,
    private val upgradeWeekOnOpening: UpgradeWeekOnOpening,
    private val executionRepository: SessionExecutionRepository,
    private val planGenerator: WeeklyPlanGenerator = WeeklyPlanGenerator(),
    private val previewGenerator: TodayPreviewGenerator = TodayPreviewGenerator(),
) {
    private data class UpgradeAttemptKey(val weekStart: LocalDate, val gateType: KClass<out HealthSyncGate>)

    private data class BlockedCloseKey(val plannedSessionId: String, val reason: SessionClosureReason)

    // Phase-2a/3 dedup state, all guarded by persistMutex (never touched
    // outside persistAndUpgrade/savePreviewIfNeeded/retitleLegacySessionsIfNeeded/
    // closeBlockedSessionIfNeeded): the last week this assembler actually
    // persisted per weekStart — fresh plan and Sunday preview tracked
    // separately —, the (weekStart, gate type) pairs for which the opening
    // upgrade already ran once, the weeks whose legacy titles were already
    // repaired and the (plannedSessionId, closureReason) pairs already
    // closed as blocked. An entry is only recorded after its write succeeds,
    // so a failed write retries on the next emission.
    private val persistMutex = Mutex()
    private val lastSavedPlanByWeek = mutableMapOf<LocalDate, WeeklyPlan>()
    private val lastSavedPreviewByWeek = mutableMapOf<LocalDate, WeeklyPlan>()
    private val upgradeAttempts = mutableSetOf<UpgradeAttemptKey>()

    // Upgrade message kept until a PersistResult actually carries it: a
    // mapLatest cancellation during the getWeek below must not lose the
    // "plan upgraded" notice (the dedup key alone would suppress it forever).
    private val pendingUpgradeMessages = mutableMapOf<UpgradeAttemptKey, String>()
    private val retitledWeeks = mutableSetOf<LocalDate>()
    private val closedBlockedSessions = mutableSetOf<BlockedCloseKey>()

    // Verbatim extraction of the former inline VM block (phase 1); splitting
    // the generations is a separate refactor.
    @Suppress("LongMethod", "CyclomaticComplexMethod")
    suspend fun assemble(input: TodayWeekInput): TodayWeekResult {
        val context = input.context
        val weekStart = context.today.weekStart()
        // ADR 0037: only completed races start a recovery window; the latest one
        // applies while it intersects the visible week.
        val recovery = RecoveryWindow.covering(
            races = input.events.mapNotNull(CompletedRace::from),
            start = weekStart,
            end = weekStart.plusDays(6),
        )
        val plannedRaceEvent = input.events
            .filter { event -> event.status == RaceStatus.PLANNED }
            .maxByOrNull { event -> event.updatedAt }
        val zone = context.profile?.timezone
            ?.let { runCatching { ZoneId.of(it) }.getOrNull() }
            ?: input.fallbackZoneId
        // ADR 0087 §2.5: never reuse a standard week while the Começo is
        // active (or a Começo week after graduation).
        val storedPlan = input.storedPlan
        val stageMismatch = storedPlan != null &&
            storedPlan.isStartToRun != (input.startToRunWeek != null)
        val reusablePlan = storedPlan.takeUnless { stageMismatch }
        var volumeProjection: VolumeProjection? = null
        // ADR 0048 §2.1: no plan is generated before the sync settles. An
        // open gate keeps the day without a plan (the UI shows it syncing);
        // a failed gate generates with the available data and says so.
        val planned = reusablePlan ?: if (input.historyReady && input.gateSettled) {
            context.profile?.let { profile ->
                val eventDates = input.events.map { event -> event.targetDate }.toSet()
                val race = plannedRaceEvent?.let(RacePlan::from)
                val raceTargetTimeSec = if (plannedRaceEvent != null) {
                    plannedRaceEvent.targetTimeSec
                } else {
                    profile.goal?.targetTimeSec
                }
                val projection = VolumeReferenceProjection.build(
                    plans = input.recentWeeks,
                    activities = context.activities,
                    zoneId = zone,
                    executions = context.executions,
                    anchorWeekStart = weekStart,
                )
                volumeProjection = projection
                val recentPain = PainToleranceEvaluator
                    .recentlyTriggered(checkInRepository.getAll(), context.today)
                planGenerator.generate(
                    WeeklyPlanInput(
                        profile = profile,
                        readiness = readinessResult(context.checkIn, context.metrics, context.today),
                        load = context.load,
                        weekStart = weekStart,
                        today = context.today,
                        previousWeek = input.previousWeek,
                        recentWeeks = input.recentWeeks,
                        volumeReferences = projection.references,
                        weekNumberInBlock = input.weekNumberInBlock,
                        race = race,
                        raceTargetTimeSec = raceTargetTimeSec,
                        eventDates = eventDates,
                        recovery = recovery,
                        dataIncomplete = input.dataIncomplete,
                        startToRunWeek = input.startToRunWeek,
                        graduatedOn = input.graduatedOn,
                        recentPainToleranceTriggered = recentPain,
                    ),
                )
            }
        } else {
            null
        }
        val nextWeekStart = weekStart.plusWeeks(1)
        val isSunday = context.today.dayOfWeek == DayOfWeek.SUNDAY
        val nextStartWeek = input.startToRunWeek?.takeIf { it < 12 }
        val storedNextPreview = if (isSunday) {
            planRepository.getWeek(nextWeekStart)?.takeIf { it.isStartToRun == (nextStartWeek != null) }
        } else {
            null
        }
        val generatedNextPreview = if (isSunday && storedNextPreview == null) {
            val currentPlan = planned
            if (currentPlan != null && input.historyReady && input.gateSettled) {
                context.profile?.let { profile ->
                    val previewWeeks = PlanHistoryWindow.load(planRepository, nextWeekStart)
                        .filterNot { it.weekStart == currentPlan.weekStart }
                    previewGenerator.generate(
                        TodayPreviewInput(
                            profile = profile,
                            readiness = readinessResult(context.checkIn, context.metrics, context.today),
                            load = context.load,
                            today = context.today,
                            weekStart = nextWeekStart,
                            currentPlan = currentPlan,
                            recentWeeks = previewWeeks,
                            weekNumberInBlock = input.weekNumberInBlock + 1,
                            events = input.events,
                            activities = context.activities,
                            zoneId = runCatching { ZoneId.of(profile.timezone) }
                                .getOrNull() ?: input.fallbackZoneId,
                            dataIncomplete = input.dataIncomplete,
                            startToRunWeek = nextStartWeek,
                            graduatedOn = input.graduatedOn,
                            executions = context.executions,
                            recentPainToleranceTriggered =
                            PainToleranceEvaluator
                                .recentlyTriggered(checkInRepository.getAll(), context.today),
                        ),
                    )
                }
            } else {
                null
            }
        } else {
            null
        }
        return TodayWeekResult(
            weeklyPlan = planned,
            planIsStored = reusablePlan != null,
            nextWeekPreview = storedNextPreview ?: generatedNextPreview,
            nextWeekIsStored = storedNextPreview != null,
            volumeProjection = volumeProjection,
            recovery = recovery,
            raceUpdatedOn = plannedRaceEvent?.updatedAt?.atZone(zone)?.toLocalDate(),
        )
    }

    /**
     * Persists the assembled week and applies the automatic opening upgrade,
     * in the exact order the day-state transform used before phase 2a: a
     * freshly generated plan is saved first, then the Sunday preview, then
     * the upgrade of an existing stored week. Writes are deduplicated for
     * the lifetime of this assembler: the same plan (structural equality)
     * for the same week is not saved again, and the opening upgrade runs at
     * most once per (weekStart, gate type). The whole sequence runs under
     * [persistMutex] so overlapping emissions cannot double-save or
     * double-upgrade; concurrent `mapLatest` transforms serialize here
     * instead of racing the same writes.
     */
    suspend fun persistAndUpgrade(resolved: ResolvedWeek): PersistResult = persistMutex.withLock {
        val existing = if (resolved.planIsStored) resolved.plan else null
        val plan = existing ?: resolved.plan?.also { fresh ->
            if (lastSavedPlanByWeek[fresh.weekStart] != fresh) {
                planRepository.saveWeek(fresh)
                lastSavedPlanByWeek[fresh.weekStart] = fresh
            }
        }
        savePreviewIfNeeded(resolved)
        // ADR 0048 §2.1–§2.2: a stored week that predates the engine or was
        // born with incomplete data upgrades itself on opening once the
        // gate settles. Anything else stays untouched for the user.
        var upgradeMessage: String? = null
        var upgraded: WeeklyPlan? = null
        val gate = resolved.dataGate
        val gateSettled = gate is HealthSyncGate.Ready || gate is HealthSyncGate.Failed
        if (existing != null && gateSettled && openingUpgradeDue(existing, gate)) {
            val attemptKey = UpgradeAttemptKey(existing.weekStart, gate::class)
            if (attemptKey !in upgradeAttempts) {
                val result = upgradeWeekOnOpening(gate)
                // Marked only after the use case returns: if it throws (or
                // this transform is cancelled), the next emission may retry.
                upgradeAttempts += attemptKey
                if (result is OpeningUpgradeResult.Upgraded) {
                    pendingUpgradeMessages[attemptKey] = if (result.trigger == ReplanTrigger.DATA_READY) {
                        "Plano atualizado com os dados da sincronização."
                    } else {
                        "Plano atualizado: nova versão do coach."
                    }
                    upgraded = planRepository.getWeek(existing.weekStart) ?: existing
                    upgradeMessage = pendingUpgradeMessages.remove(attemptKey)
                }
            } else {
                // A previous attempt succeeded but its emission was cancelled
                // before carrying the message: deliver it exactly once now.
                upgradeMessage = pendingUpgradeMessages.remove(attemptKey)
            }
        }
        PersistResult(effectivePlan = upgraded ?: plan, upgradeMessage = upgradeMessage)
    }

    /**
     * One-shot display repair for the runner-talk rename (21/11/2026):
     * stored future sessions keep the title they were generated with, so the
     * first opening rewrites legacy `PLANNED` titles in place. `DONE`/history
     * is never touched and the resolved flow re-emits on the write — the
     * second pass finds nothing to repair, so this terminates.
     *
     * Moved from the ViewModel in phase 3: it used to be a fire-and-forget
     * `launch` there; as a suspend call here it blocks the transform until
     * this small DB write finishes (same Default dispatcher). The outcome is
     * unchanged: failures are swallowed (`runCatching`) so a failed repair
     * never brings the day down, the write is deduplicated per weekStart
     * under [persistMutex], and a failed attempt is not recorded, so the
     * next emission retries.
     */
    suspend fun retitleLegacySessionsIfNeeded(plan: WeeklyPlan?) {
        val weekStart = plan?.weekStart ?: return
        val stale = plan.sessions.any {
            it.status == SessionStatus.PLANNED && SessionTitleUpgrades.isLegacy(it.title)
        }
        if (!stale) return
        persistMutex.withLock {
            if (weekStart in retitledWeeks) return@withLock
            val result = runCatching { planRepository.retitleLegacySessions(weekStart) }
            if (result.isSuccess) {
                retitledWeeks += weekStart
            }
        }
    }

    /**
     * Closes today's planned session when the day is blocked as rest
     * (prescribed rest, or illness/injury via [SessionCompletionRules.closureForRest]).
     * Moved from the ViewModel in phase 3 with its guards unchanged; failures
     * still propagate to the caller exactly as before. Deduplicated per
     * (plannedSessionId, closureReason) under [persistMutex]: overlapping
     * emissions cannot close the same blocked session twice, and a close
     * that reports no updated row is not recorded, so the next emission
     * retries.
     */
    suspend fun closeBlockedSessionIfNeeded(
        plan: WeeklyPlan?,
        prescription: DailyPrescription?,
        today: LocalDate,
        illnessOrInjury: Boolean,
    ) {
        if (plan == null || prescription?.isRest != true) return
        val session = plan.sessions.firstOrNull { it.date == today } ?: return
        if (session.status != SessionStatus.PLANNED) return
        val plannedSessionId = plannedSessionId(plan.weekStart, session.date)
        val reason = SessionCompletionRules.closureForRest(illnessOrInjury)
        persistMutex.withLock {
            val key = BlockedCloseKey(plannedSessionId, reason)
            if (key in closedBlockedSessions) return@withLock
            val closed = executionRepository.closeSession(
                plannedSessionId = plannedSessionId,
                reason = reason,
            )
            if (closed) {
                closedBlockedSessions += key
            }
        }
    }

    /** Caller must hold [persistMutex]. */
    private suspend fun savePreviewIfNeeded(resolved: ResolvedWeek) {
        // A Sunday preview is persisted before Monday so the first workout
        // of the week already finds a plan instead of waiting for a fresh
        // generation at 4 a.m. It is still an intent: the day authority
        // keeps the final say on Monday. A failed save never takes the day
        // down (runCatching) and is not recorded, so the next emission retries.
        val preview = resolved.nextWeekPlan ?: return
        if (resolved.nextWeekIsStored || preview.sessions.isEmpty()) return
        if (lastSavedPreviewByWeek[preview.weekStart] == preview) return
        val saved = runCatching { planRepository.saveWeek(preview) }
        if (saved.isSuccess) {
            lastSavedPreviewByWeek[preview.weekStart] = preview
        }
    }

    /**
     * Cheap opening filter for the automatic upgrade (ADR 0048 §2.1–§2.2).
     * The use case re-checks the same conditions against the rebuilt context;
     * this only avoids waking it on weeks that cannot need it. A week with a
     * manual session move (R-PLAN-13) never auto-upgrades: the user decides.
     * Moved here from the ViewModel in phase 2a together with its only caller.
     */
    private fun openingUpgradeDue(stored: WeeklyPlan, gate: HealthSyncGate): Boolean {
        if (SessionRelocator.MOVE_RULE_ID in stored.ruleIds) return false
        return stored.engineVersion != WeeklyPlanGenerator.ENGINE_VERSION ||
            (DATA_INCOMPLETE_RULE_ID in stored.ruleIds && gate is HealthSyncGate.Ready)
    }
}
