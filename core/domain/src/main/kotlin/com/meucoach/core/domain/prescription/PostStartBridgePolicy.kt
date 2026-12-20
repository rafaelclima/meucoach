package com.meucoach.core.domain.prescription

import com.meucoach.core.model.Experience
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * Post-Start bridge (ADR 0090/T-38, `R-PLAN-03 v3`): after graduation the
 * long run grows 25 -> 30 -> 35 -> 40 -> 45 by 5 min/week for four weeks.
 *
 * The bridge derives only from the persisted graduation date and the planned
 * week start, never from body measures. The anchor is the Monday
 * `nextOrSame(MONDAY)` of the graduation: the civil week of a midweek
 * graduation keeps the 25 min base (week 0) until the anchor, then weeks
 * 1..4 target 30/35/40/45. A legacy graduation without a date (`null`)
 * never invents a bridge.
 */
object PostStartBridgePolicy {
    data class Bridge(
        /** 0 for the graduation civil week (base 25), 1..4 for the bridge weeks. */
        val week: Int,
        val longRunTargetMin: Int,
    ) {
        init {
            require(week in 0..WEEKS) { "Bridge week must be between 0 and $WEEKS" }
            require(longRunTargetMin > 0) { "Bridge target must be positive" }
        }

        val isBaseWeek: Boolean get() = week == 0
    }

    fun resolve(graduatedOn: LocalDate?, weekStart: LocalDate): Bridge? {
        if (graduatedOn == null) return null
        require(weekStart.dayOfWeek == DayOfWeek.MONDAY) { "Week must start on Monday" }
        val anchor = graduatedOn.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY))
        val graduationWeekStart = graduatedOn.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        if (weekStart == graduationWeekStart && weekStart.isBefore(anchor)) {
            return Bridge(week = 0, longRunTargetMin = BASE_MINUTES)
        }
        val offset = ChronoUnit.WEEKS.between(anchor, weekStart)
        if (offset !in 0..(WEEKS - 1L)) return null
        return Bridge(
            week = offset.toInt() + 1,
            longRunTargetMin = BASE_MINUTES + STEP_MINUTES * (offset.toInt() + 1),
        )
    }

    /**
     * The bridge replaces the normal long-run floor only for a freshly
     * graduated beginner without a usable strong reference in a normal
     * (non-special) week. With imported strong history the demonstrated
     * reference rules and no bridge is imposed.
     */
    fun appliesTo(
        experience: Experience,
        bridge: Bridge?,
        hasUsableStrongReference: Boolean,
        targetWeekBlock: VolumeGrowthBlock,
    ): Boolean = experience == Experience.BEGINNER &&
        bridge != null &&
        !hasUsableStrongReference &&
        targetWeekBlock == VolumeGrowthBlock.NONE

    const val WEEKS = 4
    const val BASE_MINUTES = 25
    const val STEP_MINUTES = 5
}
