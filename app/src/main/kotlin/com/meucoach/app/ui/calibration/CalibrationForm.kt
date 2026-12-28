package com.meucoach.app.ui.calibration

import com.meucoach.app.ui.common.DateMask
import com.meucoach.app.ui.common.TargetTimeParts
import com.meucoach.app.ui.common.TargetTimeUnit
import com.meucoach.app.ui.common.totalSeconds
import com.meucoach.core.domain.calibration.CalibrationPerformance
import com.meucoach.core.domain.calibration.CalibrationSessionLink
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.QualityKind
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivitySummary
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

data class CalibrationForm(
    val distanceKm: String = "5",
    val timeParts: TargetTimeParts = TargetTimeParts(),
    val timeUnit: TargetTimeUnit = TargetTimeUnit.MINUTES,
    val date: String = "",
    val averageHeartRate: String = "",
)

data class CalibrationFormErrors(
    val distance: String? = null,
    val time: String? = null,
    val date: String? = null,
    val heartRate: String? = null,
) {
    val isValid: Boolean
        get() = distance == null && time == null && date == null && heartRate == null
}

object CalibrationFormValidator {
    fun validate(form: CalibrationForm, today: LocalDate): CalibrationFormErrors {
        val distance = form.distanceKm.trim().replace(',', '.').toDoubleOrNull()
        val distanceError = when {
            distance == null -> "Informe a distância em km."
            distance !in 1.0..100.0 -> "Distância entre 1 e 100 km."
            else -> null
        }

        val duration = form.timeParts.totalSeconds(form.timeUnit)
        val timeError = when {
            form.timeParts.isBlank -> missingTimeMessage(form.timeUnit)
            duration == null -> missingTimeMessage(form.timeUnit)
            duration <= 0 -> "O tempo precisa ser maior que zero."
            duration !in MIN_EFFORT_SEC..MAX_EFFORT_SEC -> "Tempo entre 8 e 180 minutos."
            else -> null
        }

        val date = DateMask.parse(form.date)
        val dateError = when {
            date == null -> "Use dd/mm/aaaa."
            date.isAfter(today) -> "A data não pode estar no futuro."
            else -> null
        }

        val heartRate = form.averageHeartRate.trim().toIntOrNull()
        val heartRateError = when {
            form.averageHeartRate.isBlank() -> null
            heartRate == null || heartRate !in 30..250 -> "FC média entre 30 e 250 bpm."
            else -> null
        }

        return CalibrationFormErrors(
            distance = distanceError,
            time = timeError,
            date = dateError,
            heartRate = heartRateError,
        )
    }

    fun toPerformance(form: CalibrationForm, today: LocalDate): CalibrationPerformance {
        require(validate(form, today).isValid) { "Calibration form has invalid fields" }
        val distanceKm = requireNotNull(form.distanceKm.trim().replace(',', '.').toDoubleOrNull())
        return CalibrationPerformance(
            distanceM = distanceKm * 1_000.0,
            durationSec = requireNotNull(form.timeParts.totalSeconds(form.timeUnit)),
            date = requireNotNull(DateMask.parse(form.date)),
            averageHeartRate = form.averageHeartRate.trim().toIntOrNull(),
        )
    }

    fun formatTime(seconds: Int): String {
        val hours = seconds / 3_600
        val minutes = (seconds % 3_600) / 60
        val rest = seconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, rest)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, rest)
        }
    }

    private fun missingTimeMessage(unit: TargetTimeUnit): String = when (unit) {
        TargetTimeUnit.MINUTES -> "Informe minutos e segundos (0 a 59)."
        TargetTimeUnit.HOURS -> "Informe horas, minutos e segundos (0 a 59)."
    }

    private const val MIN_EFFORT_SEC = 8 * 60
    private const val MAX_EFFORT_SEC = 180 * 60
}

/**
 * Activities within the last 8 weeks that have both heart rate and pace. The
 * count shown on screen and the calibration efforts come from this same list,
 * so the two never diverge.
 */
fun recentEffortActivities(
    activities: List<ActivitySummary>,
    zoneId: ZoneId,
    today: LocalDate,
): List<ActivitySummary> = activities.filter { activity ->
    if (activity.averageHeartRate == null || activity.averagePace == null) return@filter false
    val date = activity.startTime.atZone(zoneId).toLocalDate()
    val days = ChronoUnit.DAYS.between(date, today)
    days in 0..RECENT_DAYS
}

/** Counts activities within the last 8 weeks that have both heart rate and pace. */
fun recentEffortCount(activities: List<ActivitySummary>, zoneId: ZoneId, today: LocalDate): Int =
    recentEffortActivities(activities, zoneId, today).size

/**
 * Maps recent effort summaries to the calibration input. A summary without a
 * positive distance cannot estimate a pace, so it is dropped instead of being
 * defaulted to zero. The declared modality travels with each effort: the
 * domain calculator keeps non-outdoor efforts out of Tier B (R-MOD-01) and
 * reports how many were excluded, so the counts never diverge from the list.
 * The linked planned session also travels (when the caller loaded it) so the
 * calculator excludes structured `QUALITY`/`LONG` sessions from Tier B and the
 * screen can explain the exclusions.
 */
fun List<ActivitySummary>.toCalibrationEfforts(
    zoneId: ZoneId,
    linkedSessions: Map<String, PlannedSession> = emptyMap(),
): List<CalibrationPerformance> = mapNotNull { activity ->
    val distanceM = activity.distance.meters.takeIf { activity.hasDistance } ?: 0.0
    if (distanceM <= 0.0) {
        null
    } else {
        CalibrationPerformance(
            distanceM = distanceM,
            durationSec = activity.durationSec,
            date = activity.startTime.atZone(zoneId).toLocalDate(),
            averageHeartRate = activity.averageHeartRate,
            modality = activity.modality,
            linkedSession = linkedSessions[activity.id]?.toCalibrationLink(),
        )
    }
}

/** Plan identity of a linked session; only type and quality kind matter to calibration. */
fun PlannedSession.toCalibrationLink(): CalibrationSessionLink =
    CalibrationSessionLink(type = type, qualityKind = qualityKind)

/**
 * Sentence warning that a pre-filled candidate came from a structured planned
 * session (`QUALITY`/`LONG`); null for unlinked or easy runs. The screen keeps
 * the explicit continuous time-trial confirmation next to it either way.
 */
fun structuredPrefillWarning(link: CalibrationSessionLink?): String? {
    if (link == null || !link.isStructured) return null
    val planned = when (link.type) {
        WorkoutType.QUALITY -> when (link.qualityKind) {
            QualityKind.STRIDES_ONLY -> "treino planejado de qualidade (acelerações)"
            QualityKind.CONTINUOUS -> "treino planejado de qualidade (ritmo contínuo)"
            QualityKind.INTERVALS -> "treino planejado de qualidade (intervalado)"
            QualityKind.FARTLEK -> "treino planejado de qualidade (fartlek)"
            QualityKind.HILLS -> "treino planejado de qualidade (subidas)"
            QualityKind.RACE_PACE -> "treino planejado de qualidade (ritmo de prova)"
            null -> "treino planejado de qualidade"
        }

        WorkoutType.LONG -> "longão planejado"

        else -> return null
    }
    return "Esta corrida está ligada a um $planned — não é um teste contínuo. " +
        "Só use se foi um esforço máximo e contínuo de 25 a 35 min."
}

/** Sentence telling how many recent efforts stayed out of the estimate for being a linked structured session. */
fun structuredExclusionText(structured: Int): String? {
    require(structured >= 0) { "Excluded structured effort count must not be negative" }
    if (structured == 0) return null
    return if (structured == 1) {
        "1 treino recente ligado a uma sessão planejada de qualidade ou longão ficou fora da estimativa."
    } else {
        "$structured treinos recentes ligados a sessões planejadas de qualidade ou longão " +
            "ficaram fora da estimativa."
    }
}

/** Sentence telling how many recent efforts stayed out of the estimate by modality, or null when none did. */
fun modalityExclusionText(treadmill: Int, unknown: Int): String? {
    require(treadmill >= 0 && unknown >= 0) { "Excluded effort counts must not be negative" }
    val total = treadmill + unknown
    if (total == 0) return null
    val parts = buildList {
        if (treadmill > 0) add("$treadmill de esteira")
        if (unknown > 0) add("$unknown sem modalidade declarada")
    }
    val heading = if (total == 1) "1 treino recente ficou" else "$total treinos recentes ficaram"
    return "$heading fora da estimativa: ${parts.joinToString(" e ")}."
}

private const val RECENT_DAYS = 56L
