package com.meucoach.app.ui.profile

import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.Experience
import com.meucoach.core.model.GoalType
import com.meucoach.core.model.Sex
import com.meucoach.core.model.VdotSource
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val PT_BR = Locale.forLanguageTag("pt-BR")
private val DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu")

fun sexLabel(sex: Sex): String = when (sex) {
    Sex.FEMALE -> "Feminino"
    Sex.MALE -> "Masculino"
    Sex.OTHER -> "Outro"
    Sex.UNSPECIFIED -> "Prefiro não dizer"
}

fun experienceLabel(experience: Experience): String = when (experience) {
    Experience.BEGINNER -> "Iniciante"
    Experience.INTERMEDIATE -> "Intermediário"
    Experience.ADVANCED -> "Avançado"
}

fun goalLabel(goal: GoalType): String = when (goal) {
    GoalType.GENERAL_FITNESS -> "Saúde geral"
    GoalType.FIVE_K -> "5 km"
    GoalType.TEN_K -> "10 km"
    GoalType.HALF_MARATHON -> "21,1 km"
    GoalType.MARATHON -> "42,2 km"
    GoalType.CUSTOM -> "Outro"
}

fun ageLabel(profile: AthleteProfile, today: LocalDate): String {
    val years = Period.between(profile.birthDate, today).years
    return "$years anos"
}

fun targetDateLabel(profile: AthleteProfile): String = profile.goal?.targetDate?.format(DATE) ?: "Sem data"

fun targetTimeLabel(seconds: Int?): String {
    if (seconds == null) return "Sem tempo alvo"
    val hours = seconds / 3_600
    val minutes = (seconds % 3_600) / 60
    val rest = seconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, rest)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, rest)
    }
}

fun preferredTrainingTimeLabel(profile: AthleteProfile): String = profile.preferredTrainingTimeMinutes?.let {
    String.format(Locale.US, "%02d:%02d", it / 60, it % 60)
} ?: "Não informado"

fun calibrationDateLabel(date: LocalDate): String = date.format(DATE)

fun calibrationSourceLabel(source: VdotSource): String = when (source) {
    VdotSource.PERFORMANCE -> "Prova ou esforço recente"
    VdotSource.TRAINING_ESTIMATE -> "Estimativa de treino"
    VdotSource.MANUAL -> "Ajuste manual"
}

fun availabilityLabel(profile: AthleteProfile): String {
    val availability = profile.weeklyAvailability
    if (availability.minutesByDay.isEmpty()) return "Não informada"
    val days = availability.minutesByDay.keys
        .sortedBy { it.value }
        .joinToString(", ") { day -> day.getDisplayName(TextStyle.SHORT, PT_BR).trimEnd('.') }
    val hours = availability.totalMinutes / 60.0
    val duration = if (hours % 1.0 == 0.0) "${hours.toInt()} h" else String.format(PT_BR, "%.1f h", hours)
    return "$days · $duration por semana"
}

fun goalLabel(profile: AthleteProfile): String = profile.goal?.type?.let(::goalLabel) ?: "Saúde geral"

fun recentRunningProblemLabel(profile: AthleteProfile): String? = when (profile.recentRunningProblem) {
    true -> "Relatado nos últimos 3 meses"
    false -> "Não relatado nos últimos 3 meses"
    null -> null
}

fun availabilityDayLabel(day: DayOfWeek): String =
    day.getDisplayName(TextStyle.FULL, PT_BR).replaceFirstChar { it.uppercaseChar() }

fun longRunPreferenceLabel(profile: AthleteProfile): String =
    profile.dayPreferences.longRunDay?.let(::availabilityDayLabel) ?: "O app escolhe"

fun qualityPreferenceLabel(profile: AthleteProfile): String {
    val days = profile.dayPreferences.qualityDays.sortedBy { it.value }
    if (days.isEmpty()) return "O app escolhe"
    return days.joinToString(" e ") { availabilityDayLabel(it) }
}
