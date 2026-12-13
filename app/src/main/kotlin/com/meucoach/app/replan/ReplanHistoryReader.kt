package com.meucoach.app.replan

import com.meucoach.app.application.diffFuturePlannedSessions
import com.meucoach.app.time.weekStart
import com.meucoach.app.ui.replan.ReplanVersionChangeUi
import com.meucoach.app.ui.replan.toUi
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.replan.PlanUpgrade
import com.meucoach.core.domain.replan.ReplanTrigger
import java.time.LocalDate

/**
 * Read-only view of the last accepted revision used by the acceptance machine.
 * Keeping it outside `ReplanController` keeps the controller focused on the
 * user flow (ADR 0028/0086).
 */
internal class ReplanHistoryReader(private val plans: TrainingPlanRepository) {
    suspend fun lastChange(today: LocalDate): ReplanVersionChangeUi? {
        val weekStart = today.weekStart()
        if ((plans.getWeekRecord(weekStart)?.version ?: 1) <= 1) return null
        val revision = plans.getLatestRevision(weekStart) ?: return null
        val current = plans.getWeek(weekStart) ?: return null
        val changes = diffFuturePlannedSessions(
            before = revision.replacedSessions.filter { it.date.isAfter(today) },
            after = current.sessions.filter {
                it.date.isAfter(today) && it.status == SessionStatus.PLANNED
            },
        )
        return changes.takeIf { it.isNotEmpty() }?.let {
            ReplanVersionChangeUi(
                fromVersion = revision.fromVersion,
                toVersion = revision.toVersion,
                reason = revision.reason,
                changes = it.map { change -> change.toUi() },
            )
        }
    }

    /**
     * Only the latest accepted revision is undoable, and a system-applied
     * revision is not: reverting its sessions while the row keeps the new
     * engine/data marker would leave stale content that the opening path no
     * longer revisits.
     */
    suspend fun canUndo(today: LocalDate, version: Int): Boolean {
        val weekStart = today.weekStart()
        val revision = plans.getLatestRevision(weekStart) ?: return false
        return revision.toVersion == version &&
            revision.trigger != TrainingPlanRepository.UNDO_TRIGGER &&
            revision.trigger != TrainingPlanRepository.ANTICIPATION_TRIGGER &&
            revision.trigger != PlanUpgrade.ENGINE_UPGRADE_TRIGGER &&
            revision.trigger != ReplanTrigger.DATA_READY.name
    }

    /**
     * The anticipation has its own cancellation while today's session is still
     * `PLANNED`; after completion the revision is history even though the
     * generic undo is already hidden.
     */
    suspend fun canCancelAnticipation(today: LocalDate, version: Int): Boolean {
        val weekStart = today.weekStart()
        val revision = plans.getLatestRevision(weekStart) ?: return false
        if (revision.toVersion != version ||
            revision.trigger != TrainingPlanRepository.ANTICIPATION_TRIGGER
        ) {
            return false
        }
        return plans.getWeek(weekStart)
            ?.sessions
            ?.firstOrNull { it.date == today }
            ?.status == SessionStatus.PLANNED
    }
}
