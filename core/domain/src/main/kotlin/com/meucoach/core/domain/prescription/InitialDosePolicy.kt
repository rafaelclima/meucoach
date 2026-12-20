package com.meucoach.core.domain.prescription

import com.meucoach.core.model.Experience
import com.meucoach.core.model.SessionDayRules

/**
 * Initial weekly dose for weeks without a usable strong reference
 * (`NO_HISTORY`, ADR 0090/T-37, `R-PLAN-15`). The ceilings are a LIMITED
 * product convention, calibratable in the pilot: they derive only from the
 * declared experience and the agenda, never from body measures. Availability
 * stays a hard ceiling; floors stay executable, with the structured easy
 * session (strides/intro fartlek) protected at [MICRO_DOSE_MIN] so its
 * structure is never promised beyond the fitted duration.
 */
object InitialDosePolicy {
    fun ceilingMinutes(experience: Experience): Int = when (experience) {
        Experience.BEGINNER -> 110
        Experience.INTERMEDIATE -> 160
        Experience.ADVANCED -> 200
    }

    /** The initial target never exceeds what the agenda can hold. */
    fun targetMinutes(experience: Experience, availabilityCeilingMinutes: Int): Int =
        minOf(ceilingMinutes(experience), availabilityCeilingMinutes)

    /**
     * Applies only when the volume decision has no usable reference and the
     * target week is not special (deload/taper/race/recovery/peak keep their
     * own precedence, ADR 0090 §2.2).
     */
    fun appliesTo(block: VolumeGrowthBlock, targetWeekBlock: VolumeGrowthBlock): Boolean =
        block == VolumeGrowthBlock.NO_HISTORY && targetWeekBlock == VolumeGrowthBlock.NONE

    /**
     * Executable floor of a session under the initial fit, capped at its
     * current duration so the fit never stretches a session past the agenda.
     */
    fun initialFloorMinutes(session: PlannedSession, longFloorMinutes: Int): Int {
        val minutes = session.durationMin ?: return 0
        val floor = when (session.type) {
            WorkoutType.LONG -> longFloorMinutes

            WorkoutType.QUALITY -> SessionDayRules.MIN_QUALITY_MINUTES

            WorkoutType.EASY -> if (session.structure != null) {
                MICRO_DOSE_MIN
            } else {
                SessionDayRules.MIN_EASY_MINUTES
            }

            else -> SessionDayRules.MIN_EASY_MINUTES
        }
        return minOf(floor, minutes)
    }

    fun floorsSumMinutes(sessions: List<PlannedSession>, longFloorMinutes: Int): Int =
        sessions.sumOf { initialFloorMinutes(it, longFloorMinutes) }
}
