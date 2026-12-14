package com.meucoach.app.coach

import com.meucoach.app.application.PersistedTrainingSignals
import com.meucoach.app.time.TimeProvider
import com.meucoach.app.time.weekStart
import com.meucoach.core.data.db.entity.plannedSessionId
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.briefing.SessionBriefing
import com.meucoach.core.domain.briefing.SessionBriefingEngine
import com.meucoach.core.domain.coach.CoachApplyReference
import com.meucoach.core.domain.coach.CoachStageContext
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.Sport
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject

/**
 * Read-only snapshot of today's prescription for the `APPLY` answer
 * (ADR 0081 §5). The source never computes a prescription, never changes the
 * plan and never reads GPS, names or raw files: the pack only needs the
 * persisted briefing plus one executed reference.
 */
interface CoachTodayWorkoutSource {
    suspend fun load(): CoachTodayWorkoutData?
}

data class CoachTodayWorkoutData(
    val today: LocalDate,
    val prescription: DailyPrescription,
    val briefing: SessionBriefing,
    val reference: CoachApplyReference?,
    val sessionStatus: SessionStatus?,
    val stage: CoachStageContext = CoachStageContext.STANDARD,
)

/**
 * Resolves today's briefing from `CoachNextSource` and looks for the last
 * linked run of the prescribed workout type inside the reference window.
 */
class RoomCoachTodayWorkoutSource @Inject constructor(
    private val next: CoachNextSource,
    private val plans: TrainingPlanRepository,
    private val signals: CoachSignalsSource,
    private val time: TimeProvider,
) : CoachTodayWorkoutSource {
    private val briefings = SessionBriefingEngine()

    override suspend fun load(): CoachTodayWorkoutData? {
        val today = time.currentDate()
        val context = next.observeNext().first()
        val prescription = context.todayPrescription ?: return null
        val session = context.todaySession
        val briefing = briefings.brief(prescription, session?.status) ?: return null
        val reference = if (prescription.isRest || context.stage.isStartToRun) {
            null
        } else {
            findReference(
                today = today,
                type = prescription.prescribedType,
                signals = signals.observeSignals().first(),
            )
        }
        return CoachTodayWorkoutData(
            today = today,
            prescription = prescription,
            briefing = briefing,
            reference = reference,
            sessionStatus = session?.status,
            stage = context.stage,
        )
    }

    private suspend fun findReference(
        today: LocalDate,
        type: WorkoutType,
        signals: PersistedTrainingSignals,
    ): CoachApplyReference? {
        val cutoff = today.minusDays(REFERENCE_DAYS)
        val weeks = (0..REFERENCE_WEEKS).map { today.minusWeeks(it.toLong()).weekStart() }.distinct()
        val candidates = buildList {
            weeks.forEach { week -> plans.getWeek(week)?.sessions?.let(::addAll) }
        }
            .filter { it.type == type && !it.date.isBefore(cutoff) && !it.date.isAfter(today) }
            .filter { it.status == SessionStatus.DONE || it.status == SessionStatus.CLOSED }
            .sortedByDescending { it.date }
        return candidates.firstNotNullOfOrNull { session -> referenceOf(session, signals) }
    }

    private fun referenceOf(session: PlannedSession, signals: PersistedTrainingSignals): CoachApplyReference? {
        val execution = signals.executions.firstOrNull {
            it.plannedSessionId == plannedSessionId(session.date.weekStart(), session.date)
        }
        val activityId = execution?.activityId ?: session.activityId ?: return null
        val summary = signals.activities.firstOrNull { it.id == activityId } ?: return null
        if (summary.sport != Sport.RUNNING && summary.sport != Sport.TREADMILL) return null
        return CoachApplyReference(
            date = session.date,
            workoutType = session.type,
            distanceKm = summary.distance.kilometers,
            durationSec = summary.durationSec,
            averagePace = summary.averagePace,
            averageHeartRate = summary.averageHeartRate,
            rpe = execution?.rpe,
        )
    }

    private companion object {
        const val REFERENCE_DAYS = 28L
        const val REFERENCE_WEEKS = 4
    }
}
