package com.meucoach.app.application

import com.meucoach.app.time.weekStart
import com.meucoach.core.data.repository.CheckInRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.data.start.StartToRunStore
import com.meucoach.core.domain.prescription.PainTolerance
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.StartToRunProgress
import com.meucoach.core.domain.prescription.StartToRunState
import com.meucoach.core.domain.prescription.painTolerance
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Advances or repeats the Start week when a new civil week begins (ADR 0087).
 *
 * Only adherence counts: `DONE` sessions of the previous week, never volume or
 * elapsed minutes. Week 12 with ≥2/3 adherence graduates to the standard plan;
 * otherwise the same week repeats. The DataStore anchor moves even when no
 * previous plan exists, so a missing week cannot loop forever.
 *
 * ADR 0091/R-START-02: a pain trigger in the previous civil week repeats it
 * (week 12 does not graduate), and the continuous-run graduation is barred
 * while the current week carries a trigger. No check-ins means no trigger:
 * adherence decides, exactly as before.
 */
@Singleton
class StartToRunCoordinator @Inject constructor(
    private val store: StartToRunStore,
    private val plans: TrainingPlanRepository,
    private val checkIns: CheckInRepository,
) {
    suspend fun refresh(today: LocalDate): StartToRunState {
        val state = store.state.first()
        if (!state.isActive) return state
        val currentWeekStart = today.weekStart()
        val anchor = state.weekStartedOn ?: return state
        if (!currentWeekStart.isAfter(anchor.weekStart())) return state

        val previousWeekStart = currentWeekStart.minusWeeks(1)
        val previous = plans.getWeek(previousWeekStart)
        val planned = previous?.sessions?.size ?: 0
        val completed = previous?.sessions?.count { it.status == SessionStatus.DONE } ?: 0
        val painTriggered = checkIns.getAll().any { checkIn ->
            checkIn.date in previousWeekStart..previousWeekStart.plusDays(6) &&
                checkIn.painTolerance() != PainTolerance.CLEAR
        }
        val advance = StartToRunProgress.evaluate(
            week = state.week,
            plannedSessions = planned,
            completedSessions = completed,
            painToleranceTriggered = painTriggered,
        )
        if (advance.graduated) {
            store.graduate(today)
        } else {
            store.advanceWeek(advance.week, currentWeekStart)
        }
        return store.state.first()
    }

    /**
     * Early graduation after 25 continuous conversational minutes — only with
     * no pain trigger in the current civil week up to today (R-START-04/ADR
     * 0091 "sem dor"). A trigger keeps the athlete in the Start phase.
     */
    suspend fun graduateByContinuousRun(today: LocalDate): StartToRunState {
        val weekStart = today.weekStart()
        val triggered = checkIns.getAll().any { checkIn ->
            checkIn.date in weekStart..today && checkIn.painTolerance() != PainTolerance.CLEAR
        }
        if (triggered) return store.state.first()
        store.graduate(today)
        return store.state.first()
    }

    suspend fun leaveStart(): StartToRunState {
        store.stopStart()
        return store.state.first()
    }
}
