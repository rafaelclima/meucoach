package com.meucoach.core.domain.prescription

import java.time.LocalDate

/**
 * Single definition of which planned sessions count for one week. Adherence
 * ([PlanCompletionCalculator]) and planned volume (`WeeklyReviewAssembler`)
 * share it so race-event dates, non-trainable closures and future days leave
 * both denominators together.
 */
object PlanSessionEligibility {
    fun eligible(
        plan: WeeklyPlan,
        today: LocalDate,
        excludedDates: Set<LocalDate> = emptySet(),
    ): List<PlannedSession> = plan.sessions
        // N-02: a plan created midweek must not count days before its creation.
        .filter { !it.date.isBefore(plan.createdOn) }
        .filter { it.type != WorkoutType.REST && !it.date.isAfter(today) }
        .filterNot { it.date in excludedDates }
        // ADR 0024: a non-trainable closure is not a failure of adherence.
        .filterNot {
            it.status == SessionStatus.CLOSED && it.closureReason?.isNonTrainable == true
        }
}
