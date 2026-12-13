package com.meucoach.app.application

import com.meucoach.core.data.repository.TrainingPlanRepository
import java.time.LocalDate
import javax.inject.Inject

/**
 * Cancels the latest anticipation to today before the day is completed
 * (ADR 0086). The append-only/restore rules live in
 * `TrainingPlanRepository.undoSessionAnticipation`.
 */
class UndoSessionAnticipation @Inject constructor(private val plans: TrainingPlanRepository) {
    suspend operator fun invoke(weekStart: LocalDate, today: LocalDate, expectedVersion: Int): UndoReplanResult =
        plans.undoSessionAnticipation(weekStart, today, expectedVersion).toUndoReplanResult()
}
