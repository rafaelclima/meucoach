package com.meucoach.app.application

import com.meucoach.core.data.db.entity.plannedSessionId
import com.meucoach.core.data.repository.DailyPrescriptionRepository
import com.meucoach.core.domain.load.LoadSnapshot
import com.meucoach.core.domain.prescription.ColdStartAllowance
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.DailyPrescriptionEngine
import com.meucoach.core.domain.prescription.DailyPrescriptionInput
import com.meucoach.core.domain.prescription.HeatSignal
import com.meucoach.core.domain.prescription.MesoPhase
import com.meucoach.core.domain.prescription.PainToleranceEvaluator
import com.meucoach.core.domain.prescription.RacePlan
import com.meucoach.core.domain.prescription.RecoveryWindow
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.readiness.ReadinessResult
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DailyCheckIn
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

data class TodayPrescriptionRequest(
    val date: LocalDate,
    val profile: AthleteProfile,
    val readiness: ReadinessResult,
    val load: LoadSnapshot? = null,
    val heatSignal: HeatSignal = HeatSignal.NONE,
    val plan: WeeklyPlan? = null,
    /** Post-race recovery window (ADR 0037). */
    val recovery: RecoveryWindow? = null,
    /** Active race for the taper/race-day context. */
    val race: RacePlan? = null,
    /** Start-phase week (ADR 0087); null outside the Começo. */
    val startToRunWeek: Int? = null,
    /**
     * Today's check-in (ADR 0091/R-START-02). Only its optional pain report
     * is read, through the pure evaluator; `null` keeps the CLEAR legacy path.
     */
    val checkIn: DailyCheckIn? = null,
    /** Explicit same-day low-impact walk acceptance (ADR 0092). */
    val lowImpactWalk: Boolean = false,
)

/**
 * Reads or appends today's single prescription (ADR 0023).
 *
 * The decision is persisted once per (date, engineVersion, inputsHash). A
 * changed check-in/readiness/load produces a new version that supersedes the
 * last one; nothing is overwritten. Before the session is done, new inputs can
 * restore a planned quality that the day had downgraded (ADR 0044 §2.5); a
 * `DONE`/`CLOSED` day is history and is never re-evaluated.
 */
class GetTodayPrescription @Inject constructor(private val repository: DailyPrescriptionRepository) {
    private val engine = DailyPrescriptionEngine()

    suspend operator fun invoke(request: TodayPrescriptionRequest): DailyPrescription {
        val plan = request.plan
        val todaySession = plan?.sessions?.firstOrNull { it.date == request.date }
        val planned = plan
            ?.sessions
            ?.firstOrNull { session ->
                session.date == request.date && when (session.status) {
                    SessionStatus.PLANNED, SessionStatus.DONE -> true

                    // Rest/illness/replaced closures keep the day snapshot; a
                    // user skip means the day no longer has a plan to follow.
                    SessionStatus.CLOSED -> session.closureReason?.isNonTrainable == true
                }
            }
        val latest = repository.getLatest(request.date)
        // A finished day is history: the persisted prescription is authoritative
        // and the day guard is never re-applied with a newer profile/readiness.
        val finished = todaySession != null && todaySession.status != SessionStatus.PLANNED
        if (finished && latest != null) return latest

        // ADR 0044 §2.4: the day gate needs the plan context the request does
        // not carry, so it is derived here with the generator's own windows:
        // a recovery window intersecting this civil week (Mon..Sun) is
        // RECOVERY; a date inside RacePlan's taper window (14/21 days by
        // distance, never re-derived here) is TAPER. The gate already exempts
        // the strides micro-dose, so no intention logic is duplicated.
        val weekStart = weekStartOf(request.date)
        val phase = when {
            request.recovery?.intersects(weekStart, weekStart.plusDays(6)) == true ->
                MesoPhase.RECOVERY

            request.race?.isInTaperWindow(request.date) == true -> MesoPhase.TAPER

            else -> null
        }
        // Race week = the civil week (Mon..Sun) containing the race date,
        // the generator's isRaceWeek definition.
        val raceWeek = request.race?.let { weekStartOf(it.targetDate) } == weekStart

        val input = DailyPrescriptionInput(
            date = request.date,
            profile = request.profile,
            readiness = request.readiness,
            load = request.load,
            heatSignal = request.heatSignal,
            plannedSession = planned,
            plannedSessionId = if (plan != null && planned != null) {
                plannedSessionId(plan.weekStart, planned.date)
            } else {
                null
            },
            sessionStatus = todaySession?.status,
            planConfidence = plan?.confidence,
            recovery = request.recovery,
            race = request.race,
            phase = phase,
            raceWeek = raceWeek,
            coldStart = ColdStartAllowance.fromProfile(request.profile, request.date),
            startToRunWeek = request.startToRunWeek,
            painTolerance = PainToleranceEvaluator.evaluate(request.checkIn),
            painLevel0to10 = request.checkIn?.painLevel0to10,
            gaitAltered = request.checkIn?.gaitAltered,
            painWorseNextDay = request.checkIn?.painWorseNextDay,
            lowImpactWalk = request.lowImpactWalk,
        )
        val fresh = engine.prescribe(input)
        // Never write a retrospective decision for a day that already ended.
        if (finished) return fresh
        if (latest != null &&
            latest.engineVersion == fresh.engineVersion &&
            latest.inputsHash == fresh.inputsHash
        ) {
            return latest
        }
        return repository.append(fresh)
    }

    private fun weekStartOf(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
}
