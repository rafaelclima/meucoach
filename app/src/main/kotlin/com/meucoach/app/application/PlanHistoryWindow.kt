package com.meucoach.app.application

import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.prescription.MesoCycle
import com.meucoach.core.domain.prescription.WeeklyPlan
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Loads the persisted weeks before [anchorWeekStart] inside the history cap
 * shared with the mesocycle (ADR 0041). The taper baseline walks back over
 * these references until it gathers three eligible weeks (ADR 0066 §2.1), so
 * a fixed four-week query could drop the third eligible week by its moving
 * anchor.
 */
internal object PlanHistoryWindow {
    val weeks: Int = MesoCycle.MAX_HISTORY_WEEKS

    suspend fun load(plans: TrainingPlanRepository, anchorWeekStart: LocalDate): List<WeeklyPlan> {
        require(anchorWeekStart.dayOfWeek == DayOfWeek.MONDAY) {
            "History anchor must start on Monday"
        }
        return plans.getWeeks((1L..weeks.toLong()).map { anchorWeekStart.minusWeeks(it) })
    }
}
