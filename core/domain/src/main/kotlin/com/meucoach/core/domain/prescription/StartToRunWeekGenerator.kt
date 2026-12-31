package com.meucoach.core.domain.prescription

import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DataConfidence
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs

/**
 * Dedicated weekly generator for the Start phase (ADR 0087 §2.2/§2.7).
 *
 * It never calls the standard catalog: no quality, no long run, no strides, no
 * intro fartlek and no pace/HR target. Three walk-run sessions are placed on
 * available days, each fitted to that day's minutes. A day below the
 * 15-minute floor is skipped instead of stretching the session.
 */
object StartToRunWeekGenerator {
    const val ENGINE_VERSION = WeeklyPlanGenerator.ENGINE_VERSION
    const val MAX_SESSIONS_PER_WEEK = 3

    private val EVIDENCE = listOf(
        "EV-ACSM-2018",
        "EV-RELPH-2023",
        "EV-OOMS-2013",
        "EV-BOK-2022",
    )

    fun generate(
        profile: AthleteProfile,
        week: Int,
        weekStart: LocalDate,
        today: LocalDate,
        dataIncomplete: Boolean = false,
    ): WeeklyPlan {
        require(week in 0..StartToRunLadder.WEEKS) { "Start week must be between 0 and 12" }
        require(weekStart.dayOfWeek == DayOfWeek.MONDAY) { "Week must start on Monday" }
        val days = selectDays(profile, weekStart, today)
        val sessions = days.mapNotNull { day ->
            val date = weekStart.plusDays((day.value - 1).toLong())
            val structure = StartToRunLadder.structure(week, profile.weeklyAvailability.minutesOn(day))
                ?: return@mapNotNull null
            PlannedSession(
                date = date,
                type = WorkoutType.EASY,
                title = title(week),
                durationMin = structure.totalMin,
                rationale = rationale(
                    week,
                    structure,
                    limitedByAvailability = structure.totalMin <
                        StartToRunLadder.step(week).totalMin,
                ),
                ruleIds = rules(dataIncomplete),
                evidenceIds = EVIDENCE,
                targets = PrescriptionTargets(
                    rpe = StartToRunLadder.TARGET_RPE,
                    primary = TargetKind.RPE,
                ),
                structure = structure,
            )
        }
        val weeklyMinutes = sessions.sumOf { it.durationMin ?: 0 }
        return WeeklyPlan(
            weekStart = weekStart,
            sessions = sessions,
            weeklyMinutes = weeklyMinutes,
            longRunMinutes = null,
            qualityCount = 0,
            rationale = if (sessions.isEmpty()) {
                "Começo: nenhum dia desta semana tem pelo menos " +
                    "${StartToRunLadder.MIN_MINUTES} min disponíveis. Ajuste a agenda no Perfil."
            } else {
                "Começo · semana $week de ${StartToRunLadder.WEEKS}: " +
                    "${sessions.size} sessões de caminhada-corrida, " +
                    "$weeklyMinutes min no total. Sem treino forte, sem longão e sem acelerações."
            },
            confidence = DataConfidence.LOW,
            ruleIds = rules(dataIncomplete),
            evidenceIds = EVIDENCE,
            createdOn = today,
        )
    }

    fun title(week: Int): String = "Começo · semana $week de ${StartToRunLadder.WEEKS}"

    private fun rules(dataIncomplete: Boolean): List<String> = buildList {
        add("R-START-01")
        add("R-START-03")
        add("R-START-04")
        add("R-PER-02")
        add("R-CAL-04")
        add("R-SAFE-01")
        if (dataIncomplete) add("R-DATA-01")
    }

    private fun rationale(week: Int, structure: WorkoutStructure, limitedByAvailability: Boolean): String {
        val fit = if (limitedByAvailability) {
            " A disponibilidade do dia limitou a dose; a sessão ficou no tempo que cabe, sem minutos a mais."
        } else {
            ""
        }
        return "Começo · semana $week de ${StartToRunLadder.WEEKS}. " +
            structure.steps().joinToString(" ") +
            " Esforço conversável: se não conseguir falar em frases completas, caminhe mais." + fit
    }

    /**
     * At most three non-consecutive days, preferred in the athlete's
     * availability. When the agenda only has consecutive days the hard
     * availability wins and the session is still placed.
     */
    internal fun selectDays(profile: AthleteProfile, weekStart: LocalDate, today: LocalDate): List<DayOfWeek> {
        val eligible = profile.weeklyAvailability.minutesByDay
            .filterValues { it >= StartToRunLadder.MIN_MINUTES }
            .keys
            .filter { day -> !weekStart.plusDays((day.value - 1).toLong()).isBefore(today) }
            .sortedBy { it.value }
        val selected = mutableListOf<DayOfWeek>()
        for (day in eligible) {
            if (selected.size == MAX_SESSIONS_PER_WEEK) break
            if (selected.none { abs(it.value - day.value) < 2 }) selected += day
        }
        for (day in eligible) {
            if (selected.size == MAX_SESSIONS_PER_WEEK) break
            if (day !in selected) selected += day
        }
        return selected.sortedBy { it.value }
    }

    /** First Monday of the current local week. */
    fun currentWeekStart(today: LocalDate): LocalDate = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
}
