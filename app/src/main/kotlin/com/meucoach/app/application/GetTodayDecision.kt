package com.meucoach.app.application

import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.domain.load.LoadSnapshot
import com.meucoach.core.domain.prescription.HeatSignal
import com.meucoach.core.domain.prescription.RacePlan
import com.meucoach.core.domain.prescription.RecoveryWindow
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.readiness.ReadinessResult
import com.meucoach.core.domain.today.TodayDecision
import com.meucoach.core.domain.today.TodayDecisionResolver
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DailyCheckIn
import java.time.LocalDate
import javax.inject.Inject

/**
 * Request for the single decision of the day (ADR 0030/0023).
 *
 * [profile] is null before onboarding; without an event there is no decision.
 */
data class TodayDecisionRequest(
    val date: LocalDate,
    val profile: AthleteProfile?,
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
    /** Today's check-in; only its optional pain report reaches the engine (ADR 0091). */
    val checkIn: DailyCheckIn? = null,
    /** Explicit same-day low-impact walk acceptance (ADR 0092). */
    val lowImpactWalk: Boolean = false,
)

/**
 * Resolves the day before any surface renders it.
 *
 * A race event on [TodayDecisionRequest.date] wins and suppresses the training
 * prescription: no prescription is calculated or persisted for a race day. A
 * legacy prescription stored for the same date is not deleted, only hidden.
 */
class GetTodayDecision @Inject constructor(
    private val raceEvents: RaceEventRepository,
    private val getTodayPrescription: GetTodayPrescription,
) {
    suspend operator fun invoke(request: TodayDecisionRequest): TodayDecision? {
        val event = raceEvents.getForDate(request.date)
        if (event != null) {
            return TodayDecisionResolver.resolve(date = request.date, event = event, prescription = null)
        }
        val profile = request.profile ?: return null
        val prescription = getTodayPrescription(
            TodayPrescriptionRequest(
                date = request.date,
                profile = profile,
                readiness = request.readiness,
                load = request.load,
                heatSignal = request.heatSignal,
                plan = request.plan,
                recovery = request.recovery,
                race = request.race,
                startToRunWeek = request.startToRunWeek,
                checkIn = request.checkIn,
                lowImpactWalk = request.lowImpactWalk,
            ),
        )
        return TodayDecisionResolver.resolve(date = request.date, event = null, prescription = prescription)
    }
}
