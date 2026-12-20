package com.meucoach.app.application

import com.meucoach.app.time.weekStart
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.data.start.StartToRunStore
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.StartToRunProgress
import com.meucoach.core.domain.prescription.StartToRunState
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
 */
@Singleton
class StartToRunCoordinator @Inject constructor(
    private val store: StartToRunStore,
    private val plans: TrainingPlanRepository,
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
        val advance = StartToRunProgress.evaluate(state.week, planned, completed)
        if (advance.graduated) {
            store.graduate(today)
        } else {
            store.advanceWeek(advance.week, currentWeekStart)
        }
        return store.state.first()
    }

    /** Early graduation after 25 continuous conversational minutes. */
    suspend fun graduateByContinuousRun(today: LocalDate): StartToRunState {
        store.graduate(today)
        return store.state.first()
    }

    suspend fun leaveStart(): StartToRunState {
        store.stopStart()
        return store.state.first()
    }
}
