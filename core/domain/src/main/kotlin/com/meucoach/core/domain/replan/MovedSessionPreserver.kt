package com.meucoach.core.domain.replan

import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionPolicy
import com.meucoach.core.domain.prescription.QualityKind
import com.meucoach.core.domain.prescription.RacePacePlan
import com.meucoach.core.domain.prescription.RacePaceResolver
import com.meucoach.core.domain.prescription.RacePlan
import com.meucoach.core.domain.prescription.SessionRelocator
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.AthleteProfile
import java.time.LocalDate

internal data class MovedSessionCarryover(val sessions: List<PlannedSession>, val vacatedDates: Set<LocalDate>)

/**
 * Carries manually moved future sessions (`R-PLAN-13`, ADR 0083) through any
 * later replan that is not another move.
 *
 * The chosen day is a real need for this week, so the session keeps its date,
 * type, title, duration and structure while targets follow the current profile
 * (e.g. calibration changes LTHR/threshold pace). When the availability itself
 * did not change, days of the routine that have no session in the persisted
 * week are treated as vacated origins and are not repopulated by the generator.
 */
internal object MovedSessionPreserver {
    fun preserve(
        input: ReplanInput,
        effectiveProfile: AthleteProfile,
        raceDates: Set<LocalDate>,
        availabilityTriggered: Boolean,
    ): MovedSessionCarryover {
        val movedFuture = input.currentPlan.sessions.filter {
            it.date.isAfter(input.today) &&
                it.status == SessionStatus.PLANNED &&
                it.type != WorkoutType.REST &&
                SessionRelocator.MOVE_RULE_ID in it.ruleIds
        }
        if (movedFuture.isEmpty()) return MovedSessionCarryover(emptyList(), emptySet())
        val racePacePlan = racePacePlanFor(movedFuture, input, effectiveProfile)
        val refreshed = movedFuture.map { it.withRefreshedTargets(effectiveProfile, racePacePlan) }
        val vacated = if (availabilityTriggered) {
            emptySet()
        } else {
            vacatedFutureDates(input, effectiveProfile, raceDates)
        }
        return MovedSessionCarryover(sessions = refreshed, vacatedDates = vacated)
    }

    private fun racePacePlanFor(
        movedFuture: List<PlannedSession>,
        input: ReplanInput,
        effectiveProfile: AthleteProfile,
    ): RacePacePlan? {
        if (movedFuture.none { it.type == WorkoutType.QUALITY && it.qualityKind == QualityKind.RACE_PACE }) {
            return null
        }
        val raceForPace = input.race ?: RacePlan.from(effectiveProfile.goal)
            .takeIf { input.eventDates.isEmpty() }
        return raceForPace?.let {
            RacePaceResolver.resolve(effectiveProfile, it, input.raceTargetTimeSec, input.today)
        }
    }

    private fun vacatedFutureDates(
        input: ReplanInput,
        effectiveProfile: AthleteProfile,
        raceDates: Set<LocalDate>,
    ): Set<LocalDate> {
        val currentDates = input.currentPlan.sessions.map { it.date }.toSet()
        val availableKeys = effectiveProfile.weeklyAvailability.minutesByDay.keys
        val weekEnd = input.currentPlan.weekStart.plusDays(6)
        return buildSet {
            var date = input.today.plusDays(1)
            while (!date.isAfter(weekEnd)) {
                if (date.dayOfWeek in availableKeys && date !in currentDates && date !in raceDates) {
                    add(date)
                }
                date = date.plusDays(1)
            }
        }
    }

    private fun PlannedSession.withRefreshedTargets(
        profile: AthleteProfile,
        racePacePlan: RacePacePlan?,
    ): PlannedSession = copy(
        targets = PrescriptionPolicy.targets(
            type = type,
            profile = profile,
            durationMin = durationMin,
            racePace = racePacePlan.takeIf {
                type == WorkoutType.QUALITY && qualityKind == QualityKind.RACE_PACE
            },
            qualityKind = qualityKind,
            structure = structure,
        ),
    )
}
