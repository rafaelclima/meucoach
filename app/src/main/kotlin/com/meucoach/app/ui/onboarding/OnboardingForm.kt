package com.meucoach.app.ui.onboarding

import com.meucoach.app.ui.common.DateMask
import com.meucoach.app.ui.common.TargetTimeParts
import com.meucoach.app.ui.common.TargetTimeUnit
import com.meucoach.app.ui.common.TimeMask
import com.meucoach.app.ui.common.targetTimeParts
import com.meucoach.app.ui.common.targetTimeUnitFor
import com.meucoach.app.ui.common.totalSeconds
import com.meucoach.core.domain.calibration.CalibrationCalculator
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.CityCatalog
import com.meucoach.core.model.Experience
import com.meucoach.core.model.GoalType
import com.meucoach.core.model.Pace
import com.meucoach.core.model.SessionDayPreferences
import com.meucoach.core.model.SessionDayRules
import com.meucoach.core.model.Sex
import com.meucoach.core.model.TrainingGoal
import com.meucoach.core.model.Units
import com.meucoach.core.model.VdotSource
import com.meucoach.core.model.WeeklyAvailability
import com.meucoach.core.model.isRace
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class OnboardingField {
    NAME,
    BIRTH_DATE,
    HEIGHT,
    WEIGHT,
    TARGET_DATE,
    TARGET_TIME,
    AVAILABILITY,
    DAY_PREFERENCES,
    RESTING_HEART_RATE,
    MAX_HEART_RATE,
    LACTATE_THRESHOLD_HEART_RATE,
    THRESHOLD_PACE,
    TIMEZONE,
    CITY,
    TRAINING_TIME,
    TRIAGE,
    ALREADY_RUNNING,
    CURRENT_DAYS_PER_WEEK,
    CURRENT_MINUTES_PER_WEEK,
    CURRENT_LONG_RUN_MINUTES,
    LAST_RACE_DISTANCE,
    LAST_RACE_TIME,
    LAST_RACE_DATE,
}

/** Functional answer to “can you run 20 continuous minutes while talking?”. */
enum class RunAnswer {
    CANNOT_RUN_20,
    RUNS_WITH_WALKS,
    RUNS_20,
}

/**
 * Four approved PAR-Q+-adapted triage answers. `null` means unanswered.
 * `true` is a positive answer; the result is informative and never blocks the
 * Start opt-in (O-8, user decision of 14/12/2026).
 */
data class TriageAnswers(
    val cardiac: Boolean? = null,
    val symptoms: Boolean? = null,
    val musculoskeletal: Boolean? = null,
    val other: Boolean? = null,
) {
    val values: List<Boolean?> get() = listOf(cardiac, symptoms, musculoskeletal, other)
    val isComplete: Boolean get() = values.all { it != null }
    val isPositive: Boolean get() = values.any { it == true }

    fun answer(index: Int, value: Boolean): TriageAnswers = when (index) {
        0 -> copy(cardiac = value)
        1 -> copy(symptoms = value)
        2 -> copy(musculoskeletal = value)
        3 -> copy(other = value)
        else -> this
    }

    companion object {
        const val QUESTIONS = 4
        val EMPTY = TriageAnswers()
    }
}

data class OnboardingForm(
    val name: String = "",
    val avatarPath: String = "",
    val birthDate: String = "",
    val sex: Sex = Sex.UNSPECIFIED,
    val heightCm: String = "",
    val weightKg: String = "",
    val experience: Experience = Experience.BEGINNER,
    val goalType: GoalType = GoalType.GENERAL_FITNESS,
    val targetDate: String = "",
    val targetTimeParts: TargetTimeParts = TargetTimeParts(),
    val targetTimeUnit: TargetTimeUnit = TargetTimeUnit.MINUTES,
    val availabilityMinutes: Map<DayOfWeek, String> = emptyMap(),
    /** Preferred long-run day for future weeks (R-PLAN-12). */
    val preferredLongRunDay: DayOfWeek? = null,
    /** At most [SessionDayPreferences.MAX_QUALITY_DAYS] preferred quality days. */
    val preferredQualityDays: Set<DayOfWeek> = emptySet(),
    val restingHeartRate: String = "",
    val maxHeartRateObserved: String = "",
    val lactateThresholdHeartRate: String = "",
    /** Threshold pace as four digits (`0616` = 6:16/km), displayed as `mm:ss`. */
    val thresholdPace: String = "",
    val timezone: String = ZoneId.systemDefault().id,
    val city: String = "",
    val preferredTrainingTime: String = "",
    val treadmillAccess: Boolean = false,
    /** Optional recent running problem (ADR 0093); `null` = not answered. */
    val recentRunningProblem: Boolean? = null,
    val runAnswer: RunAnswer = RunAnswer.RUNS_20,
    val startToRunOptIn: Boolean = false,
    val triageAnswers: TriageAnswers = TriageAnswers.EMPTY,
    /** ADR 0103 fatia 2: the athlete already trains regularly (creation only). */
    val alreadyRunning: Boolean = false,
    val currentDaysPerWeek: String = "",
    val currentMinutesPerWeek: String = "",
    val currentLongRunMinutes: String = "",
    val lastRaceDistanceKm: String = "",
    val lastRaceTimeParts: TargetTimeParts = TargetTimeParts(),
    val lastRaceTimeUnit: TargetTimeUnit = TargetTimeUnit.MINUTES,
    val lastRaceDate: String = "",
    /** True once the user picked an experience chip; blocks the suggestion. */
    val experienceTouched: Boolean = false,
) {
    val isRaceGoal: Boolean
        get() = goalType.isRace
}

data class OnboardingValidation(val errors: Map<OnboardingField, String> = emptyMap()) {
    val isValid: Boolean get() = errors.isEmpty()
}

object OnboardingValidator {
    fun validateStep(step: Int, form: OnboardingForm, today: LocalDate): OnboardingValidation = when (step) {
        0 -> OnboardingValidation(
            validateAbout(form, today).errors + validateStart(form).errors + validateRegular(form, today).errors,
        )

        1 -> validateGoal(form, today)

        else -> validateRoutine(form)
    }

    fun validateAll(form: OnboardingForm, today: LocalDate): OnboardingValidation = OnboardingValidation(
        validateStep(0, form, today).errors +
            validateStep(1, form, today).errors +
            validateStep(2, form, today).errors +
            validateStart(form).errors,
    )

    private fun validateStart(form: OnboardingForm): OnboardingValidation {
        val errors = mutableMapOf<OnboardingField, String>()
        if (form.startToRunOptIn && !form.triageAnswers.isComplete) {
            errors[OnboardingField.TRIAGE] = "Responda as 4 perguntas da triagem para continuar."
        }
        return OnboardingValidation(errors)
    }

    /**
     * ADR 0103 fatia 2: the "already running" branch. Ignored entirely while
     * the toggle is off, so a legacy form stays valid untouched. The last
     * race trio is all-or-nothing; a race older than the Tier A window is
     * not an error — it simply does not calibrate (see [lastRaceCalibration]).
     */
    private fun validateRegular(form: OnboardingForm, today: LocalDate): OnboardingValidation {
        if (!form.alreadyRunning) return OnboardingValidation()
        val errors = mutableMapOf<OnboardingField, String>()
        if (form.startToRunOptIn) {
            errors[OnboardingField.ALREADY_RUNNING] =
                "Já corro regularmente e o Começo não combinam: desligue um dos dois."
        }
        val days = form.currentDaysPerWeek.toIntOrNull()
        if (days == null || days !in 1..7) {
            errors[OnboardingField.CURRENT_DAYS_PER_WEEK] = "Informe de 1 a 7 dias por semana."
        }
        val minutes = form.currentMinutesPerWeek.toIntOrNull()
        if (minutes == null || minutes !in MIN_CURRENT_MINUTES..MAX_CURRENT_MINUTES) {
            errors[OnboardingField.CURRENT_MINUTES_PER_WEEK] =
                "Informe entre $MIN_CURRENT_MINUTES e $MAX_CURRENT_MINUTES minutos por semana."
        }
        val longRun = form.currentLongRunMinutes.toIntOrNull()
        when {
            longRun == null || longRun !in MIN_CURRENT_LONG_MINUTES..MAX_CURRENT_LONG_MINUTES ->
                errors[OnboardingField.CURRENT_LONG_RUN_MINUTES] =
                    "Informe um longão entre $MIN_CURRENT_LONG_MINUTES e $MAX_CURRENT_LONG_MINUTES minutos."

            minutes != null && minutes in MIN_CURRENT_MINUTES..MAX_CURRENT_MINUTES && longRun > minutes ->
                errors[OnboardingField.CURRENT_LONG_RUN_MINUTES] =
                    "O longão não pode passar dos minutos da semana."
        }
        validateLastRace(form, today, errors)
        return OnboardingValidation(errors)
    }

    private fun validateLastRace(form: OnboardingForm, today: LocalDate, errors: MutableMap<OnboardingField, String>) {
        val distanceFilled = form.lastRaceDistanceKm.isNotBlank()
        val dateFilled = form.lastRaceDate.isNotBlank()
        val timeFilled = !form.lastRaceTimeParts.isBlank
        if (!distanceFilled && !dateFilled && !timeFilled) return
        if (!distanceFilled) {
            errors[OnboardingField.LAST_RACE_DISTANCE] = "Informe a distância da prova."
        } else {
            val distanceM = form.lastRaceDistanceKm.trim().replace(',', '.').toDoubleOrNull()?.times(1_000.0)
            if (distanceM == null || distanceM !in MIN_LAST_RACE_M..MAX_LAST_RACE_M) {
                errors[OnboardingField.LAST_RACE_DISTANCE] = "Distância entre 1 e 100 km."
            }
        }
        if (!dateFilled) {
            errors[OnboardingField.LAST_RACE_DATE] = "Informe a data da prova."
        } else {
            val date = DateMask.parse(form.lastRaceDate)
            when {
                date == null -> errors[OnboardingField.LAST_RACE_DATE] = "Use dd/mm/aaaa."

                date.isAfter(today) ->
                    errors[OnboardingField.LAST_RACE_DATE] = "A data da prova precisa estar no passado."
            }
        }
        if (!timeFilled) {
            errors[OnboardingField.LAST_RACE_TIME] = "Informe o tempo da prova."
        } else {
            val seconds = form.lastRaceTimeParts.totalSeconds(form.lastRaceTimeUnit)
            when {
                seconds == null ->
                    errors[OnboardingField.LAST_RACE_TIME] = invalidTargetTimeMessage(form.lastRaceTimeUnit)

                seconds !in MIN_LAST_RACE_SEC..MAX_LAST_RACE_SEC ->
                    errors[OnboardingField.LAST_RACE_TIME] = "Tempo de prova entre 8 min e 3 h."
            }
        }
    }

    private data class ResolvedCalibration(
        val vdot: Double?,
        val vdotSource: VdotSource?,
        val vdotCalibratedAt: LocalDate?,
        val thresholdPace: Pace?,
        val referenceDistanceM: Double?,
        val referenceDurationSec: Int?,
    )

    /**
     * Calibration provenance cascade (ADR 0103 fatia 2 over ADR 0089): a
     * recent declared race calibrates as Tier A on the first save and wins
     * over the manual pair (mirrors the calibration screen save:
     * PERFORMANCE, reference kept, calibratedAt = today); the manual LTHR
     * stays as fallback because no average HR is collected. Otherwise a
     * manual threshold edit is its own provenance: the old calibration no
     * longer describes the pair, and VDOT follows the 88% equation when the
     * pace changed.
     */
    private fun resolvedCalibration(
        form: OnboardingForm,
        existing: AthleteProfile?,
        today: LocalDate,
        parsedLthr: Int?,
        parsedPace: Pace?,
    ): ResolvedCalibration {
        val lastRace = if (existing == null) lastRaceCalibration(form, today) else null
        if (lastRace != null) {
            return ResolvedCalibration(
                vdot = lastRace.vdot,
                vdotSource = VdotSource.PERFORMANCE,
                vdotCalibratedAt = today,
                thresholdPace = lastRace.thresholdPace,
                referenceDistanceM = lastRace.distanceM,
                referenceDurationSec = lastRace.durationSec,
            )
        }
        return manualCalibration(existing, today, parsedLthr, parsedPace)
    }

    private fun manualCalibration(
        existing: AthleteProfile?,
        today: LocalDate,
        parsedLthr: Int?,
        parsedPace: Pace?,
    ): ResolvedCalibration {
        val manualChanged = if (existing == null) {
            parsedLthr != null || parsedPace != null
        } else {
            parsedLthr != existing.lactateThresholdHeartRate || parsedPace != existing.thresholdPace
        }
        val paceChanged = parsedPace != existing?.thresholdPace
        val vdot = if (manualChanged) {
            if (paceChanged) parsedPace?.let(CalibrationCalculator::vdotForThresholdPace) else existing?.vdot
        } else {
            existing?.vdot
        }
        return ResolvedCalibration(
            vdot = vdot,
            vdotSource = when {
                manualChanged -> if (vdot != null) VdotSource.MANUAL else null
                else -> existing?.vdotSource
            },
            vdotCalibratedAt = when {
                manualChanged -> if (vdot != null) today else null
                else -> existing?.vdotCalibratedAt
            },
            thresholdPace = parsedPace,
            referenceDistanceM = if (manualChanged) null else existing?.vdotReferenceDistanceM,
            referenceDurationSec = if (manualChanged) null else existing?.vdotReferenceDurationSec,
        )
    }

    fun toProfile(
        form: OnboardingForm,
        id: String,
        existing: AthleteProfile? = null,
        today: LocalDate,
    ): AthleteProfile {
        val validation = validateAll(form, today)
        require(validation.isValid) { "Profile form has invalid fields: ${validation.errors.keys}" }
        val cityName = form.city.trim().ifBlank { null }
        val selectedCity = CityCatalog.find(cityName)
        val unchangedCoordinates = existing?.takeIf { it.city == cityName }
        val availableDays = form.availabilityMinutes.keys
        val parsedLthr = form.lactateThresholdHeartRate.toIntOrNull()
        val parsedPace = parseThresholdPace(form.thresholdPace)
        val calibration = resolvedCalibration(form, existing, today, parsedLthr, parsedPace)
        return AthleteProfile(
            id = id,
            name = form.name.trim().ifBlank { null },
            avatarPath = form.avatarPath.ifBlank { null },
            birthDate = requireNotNull(DateMask.parse(form.birthDate)) { "Birth date must be valid" },
            sex = form.sex,
            heightCm = form.heightCm.toDoubleOrNull(),
            weightKg = form.weightKg.toDoubleOrNull(),
            restingHeartRate = form.restingHeartRate.toIntOrNull(),
            maxHeartRateObserved = form.maxHeartRateObserved.toIntOrNull(),
            lactateThresholdHeartRate = parsedLthr,
            thresholdPace = calibration.thresholdPace,
            vdot = calibration.vdot,
            vdotSource = calibration.vdotSource,
            vdotCalibratedAt = calibration.vdotCalibratedAt,
            vdotReferenceDistanceM = calibration.referenceDistanceM,
            vdotReferenceDurationSec = calibration.referenceDurationSec,
            experience = form.experience,
            timezone = form.timezone.trim(),
            weeklyAvailability = WeeklyAvailability(
                form.availabilityMinutes.mapValues { (_, minutes) -> requireNotNull(minutes.toIntOrNull()) },
            ),
            dayPreferences = SessionDayPreferences(
                longRunDay = form.preferredLongRunDay?.takeIf { it in availableDays },
                qualityDays = form.preferredQualityDays intersect availableDays,
            ),
            preferredTrainingTimeMinutes = parseTrainingTime(form.preferredTrainingTime),
            goal = goalFor(form, existing),
            city = cityName,
            latitude = cityName?.let { selectedCity?.latitude ?: unchangedCoordinates?.latitude },
            longitude = cityName?.let { selectedCity?.longitude ?: unchangedCoordinates?.longitude },
            units = Units.METRIC,
            treadmillAccess = form.treadmillAccess,
            recentRunningProblem = form.recentRunningProblem,
        )
    }

    fun fromProfile(profile: AthleteProfile?): OnboardingForm {
        if (profile == null) return OnboardingForm()
        val targetTimeSec = profile.goal?.targetTimeSec
        val targetUnit = targetTimeUnitFor(targetTimeSec)
        val availableDays = profile.weeklyAvailability.minutesByDay.keys
        return OnboardingForm(
            name = profile.name.orEmpty(),
            avatarPath = profile.avatarPath.orEmpty(),
            birthDate = DateMask.toDigits(profile.birthDate),
            sex = profile.sex,
            heightCm = profile.heightCm?.let { formatDecimal(it) } ?: "",
            weightKg = profile.weightKg?.let { formatDecimal(it) } ?: "",
            experience = profile.experience,
            goalType = profile.goal?.type ?: GoalType.GENERAL_FITNESS,
            targetDate = profile.goal?.targetDate?.let(DateMask::toDigits).orEmpty(),
            targetTimeParts = targetTimeParts(targetTimeSec, targetUnit),
            targetTimeUnit = targetUnit,
            availabilityMinutes = profile.weeklyAvailability.minutesByDay.mapValues { it.value.toString() },
            preferredLongRunDay = profile.dayPreferences.longRunDay?.takeIf { it in availableDays },
            preferredQualityDays = profile.dayPreferences.qualityDays intersect availableDays,
            restingHeartRate = profile.restingHeartRate?.toString() ?: "",
            maxHeartRateObserved = profile.maxHeartRateObserved?.toString() ?: "",
            lactateThresholdHeartRate = profile.lactateThresholdHeartRate?.toString() ?: "",
            thresholdPace = formatThresholdPace(profile.thresholdPace),
            timezone = profile.timezone,
            city = profile.city ?: "",
            preferredTrainingTime = TimeMask.digits(formatTrainingTime(profile.preferredTrainingTimeMinutes)),
            treadmillAccess = profile.treadmillAccess,
            recentRunningProblem = profile.recentRunningProblem,
        )
    }

    private fun validateAbout(form: OnboardingForm, today: LocalDate): OnboardingValidation {
        val errors = mutableMapOf<OnboardingField, String>()
        val name = form.name.trim()
        when {
            name.isBlank() -> errors[OnboardingField.NAME] = "Informe seu nome."
            name.length > MAX_NAME_LENGTH -> errors[OnboardingField.NAME] = "Use até $MAX_NAME_LENGTH caracteres."
        }
        val birthDate = DateMask.parse(form.birthDate)
        when {
            birthDate == null -> errors[OnboardingField.BIRTH_DATE] = "Use dd/mm/aaaa."

            !birthDate.isBefore(today) -> errors[OnboardingField.BIRTH_DATE] = "A data precisa estar no passado."

            birthDate.isBefore(today.minusYears(MAX_AGE.toLong())) ->
                errors[OnboardingField.BIRTH_DATE] = "Confira o ano."
        }
        form.heightCm.toDoubleOrNull()?.let { height ->
            if (height !in MIN_HEIGHT_CM..MAX_HEIGHT_CM) {
                errors[OnboardingField.HEIGHT] = "Altura entre 80 e 250 cm."
            }
        } ?: form.heightCm.takeIf { it.isNotBlank() }?.let {
            errors[OnboardingField.HEIGHT] = "Altura inválida."
        }
        form.weightKg.toDoubleOrNull()?.let { weight ->
            if (weight !in MIN_WEIGHT_KG..MAX_WEIGHT_KG) {
                errors[OnboardingField.WEIGHT] = "Peso entre 30 e 300 kg."
            }
        } ?: form.weightKg.takeIf { it.isNotBlank() }?.let {
            errors[OnboardingField.WEIGHT] = "Peso inválido."
        }
        return OnboardingValidation(errors)
    }

    private fun validateGoal(form: OnboardingForm, today: LocalDate): OnboardingValidation {
        val errors = mutableMapOf<OnboardingField, String>()
        if (form.goalType.isRace && form.targetDate.isNotBlank()) {
            val date = DateMask.parse(form.targetDate)
            when {
                date == null -> errors[OnboardingField.TARGET_DATE] = "Use dd/mm/aaaa."
                !date.isAfter(today) -> errors[OnboardingField.TARGET_DATE] = "A prova precisa estar no futuro."
            }
        } else if (form.targetDate.isNotBlank() && DateMask.parse(form.targetDate) == null) {
            errors[OnboardingField.TARGET_DATE] = "Use dd/mm/aaaa."
        }
        val targetTime = form.targetTimeParts.totalSeconds(form.targetTimeUnit)
        when {
            form.targetTimeParts.isBlank -> Unit

            targetTime == null ->
                errors[OnboardingField.TARGET_TIME] = invalidTargetTimeMessage(form.targetTimeUnit)

            targetTime <= 0 -> errors[OnboardingField.TARGET_TIME] = "O tempo precisa ser maior que zero."
        }
        form.availabilityMinutes.forEach { (_, minutes) ->
            val value = minutes.toIntOrNull()
            if (value == null || value !in 1..MAX_MINUTES_PER_DAY) {
                errors[OnboardingField.AVAILABILITY] = "Minutos por dia entre 1 e 1.440 (24 h)."
            }
        }
        validateDayPreferences(form)?.let { errors[OnboardingField.DAY_PREFERENCES] = it }
        return OnboardingValidation(errors)
    }

    internal fun validateDayPreferences(form: OnboardingForm): String? {
        val long = form.preferredLongRunDay
        val qualities = form.preferredQualityDays
        if (long == null && qualities.isEmpty()) return null
        val availableKeys = form.availabilityMinutes.keys
        val minutesByDay = form.availabilityMinutes.mapValues { it.value.toIntOrNull() }
        val outside = (long != null && long !in availableKeys) || qualities.any { it !in availableKeys }
        val longTooShort = long != null &&
            ((minutesByDay[long] ?: 0) < SessionDayRules.MIN_LONG_MINUTES)
        val qualityTooShort = qualities.any { (minutesByDay[it] ?: 0) < SessionDayRules.MIN_QUALITY_MINUTES }
        val tooMany = qualities.size > SessionDayPreferences.MAX_QUALITY_DAYS
        val sameDay = long != null && long in qualities
        val adjacent = long != null && qualities.any { isAdjacentDay(long, it) }
        return when {
            outside -> "A preferência precisa estar em dias disponíveis."
            longTooShort -> "O longão precisa de um dia com 30 min ou mais."
            qualityTooShort -> "O treino forte precisa de dias com 25 min ou mais."
            tooMany -> "Escolha até 2 dias para o treino forte."
            sameDay || adjacent -> "O treino forte não pode ficar no dia do longão nem ao lado dele."
            else -> null
        }
    }

    private fun isAdjacentDay(first: DayOfWeek, second: DayOfWeek): Boolean {
        val diff = kotlin.math.abs(first.value - second.value)
        return diff == 1 || diff == 6
    }

    private fun validateRoutine(form: OnboardingForm): OnboardingValidation {
        val errors = mutableMapOf<OnboardingField, String>()
        val resting = form.restingHeartRate.toIntOrNull()
        val max = form.maxHeartRateObserved.toIntOrNull()
        val lthr = form.lactateThresholdHeartRate.toIntOrNull()
        if (form.restingHeartRate.isNotBlank()) {
            if (resting == null || resting !in 30..120) {
                errors[OnboardingField.RESTING_HEART_RATE] = "FC de repouso entre 30 e 120 bpm."
            }
        }
        if (form.maxHeartRateObserved.isNotBlank()) {
            if (max == null || max !in 100..250) {
                errors[OnboardingField.MAX_HEART_RATE] = "FC máxima entre 100 e 250 bpm."
            }
        }
        if (form.lactateThresholdHeartRate.isNotBlank()) {
            when {
                lthr == null || lthr !in 100..230 ->
                    errors[OnboardingField.LACTATE_THRESHOLD_HEART_RATE] =
                        "FC no limite entre 100 e 230 bpm."

                resting != null && lthr <= resting ->
                    errors[OnboardingField.LACTATE_THRESHOLD_HEART_RATE] =
                        "A FC no limite precisa ser maior que a de repouso."

                max != null && lthr > max ->
                    errors[OnboardingField.LACTATE_THRESHOLD_HEART_RATE] =
                        "A FC no limite não pode passar da FC máxima vista."
            }
        }
        if (form.thresholdPace.isNotBlank() && parseThresholdPace(form.thresholdPace) == null) {
            errors[OnboardingField.THRESHOLD_PACE] =
                "Use min:seg por km entre 2:30 e 15:00 (ex.: 6:16)."
        }
        if (resting != null && max != null && max <= resting) {
            errors[OnboardingField.MAX_HEART_RATE] = "A FC máxima precisa ser maior que a de repouso."
        }
        if (runCatching { ZoneId.of(form.timezone.trim()) }.isFailure) {
            errors[OnboardingField.TIMEZONE] = "Fuso horário inválido."
        }
        if (form.city.isNotBlank() && form.city.trim().length < 2) {
            errors[OnboardingField.CITY] = "Informe uma cidade válida."
        }
        if (form.preferredTrainingTime.isNotBlank() && parseTrainingTime(form.preferredTrainingTime) == null) {
            errors[OnboardingField.TRAINING_TIME] = "Use um horário entre 00:00 e 23:59."
        }
        return OnboardingValidation(errors)
    }

    /**
     * Accepts `HH:mm`, `H:mm` or four digits (`0400`). Blank means “not
     * informed” and keeps the legacy reminder times.
     */
    internal fun parseTrainingTime(value: String): Int? {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return null
        val normalized = if (trimmed.contains(':')) trimmed else trimmed.chunked(2).joinToString(":")
        val parts = normalized.split(':')
        val hour = parts.getOrNull(0)?.toIntOrNull()
        val minute = parts.getOrNull(1)?.toIntOrNull()
        val shapeValid = parts.size == 2 && parts[1].length == 2
        val timeValid = hour != null && hour in 0..23 && minute != null && minute in 0..59
        return if (shapeValid && timeValid) {
            requireNotNull(hour) * 60 + requireNotNull(minute)
        } else {
            null
        }
    }

    internal fun formatTrainingTime(minutes: Int?): String {
        if (minutes == null) return ""
        val hour = minutes / 60
        val minute = minutes % 60
        return String.format(Locale.US, "%02d:%02d", hour, minute)
    }

    /** Parses four digits (`0616`) or `m:ss`/`mm:ss` within 2:30–15:00 per km. */
    internal fun parseThresholdPace(value: String): Pace? {
        val trimmed = value.trim()
        val parts = when {
            trimmed.isEmpty() -> null

            trimmed.matches(Regex("\\d{4}")) ->
                trimmed.substring(0, 2).toInt() to trimmed.substring(2, 4).toInt()

            trimmed.matches(Regex("\\d{1,2}:\\d{2}")) ->
                trimmed.split(':').let { it[0].toInt() to it[1].toInt() }

            else -> null
        }
        val total = parts
            ?.takeIf { (_, seconds) -> seconds in 0..59 }
            ?.let { (minutes, seconds) -> minutes * 60 + seconds }
            ?: return null
        return total
            .takeIf { it in MIN_THRESHOLD_PACE_SEC..MAX_THRESHOLD_PACE_SEC }
            ?.let(Pace::fromSecondsPerKm)
    }

    internal fun formatThresholdPace(pace: Pace?): String = if (pace == null) {
        ""
    } else {
        String.format(Locale.US, "%02d%02d", pace.secondsPerKm / 60, pace.secondsPerKm % 60)
    }

    private fun goalFor(form: OnboardingForm, existing: AthleteProfile?): TrainingGoal? {
        if (form.goalType == GoalType.GENERAL_FITNESS) return null
        val sameType = existing?.goal?.type == form.goalType
        return TrainingGoal(
            type = form.goalType,
            targetDate = DateMask.parse(form.targetDate),
            targetDistanceM = if (sameType) existing?.goal?.targetDistanceM else defaultDistance(form.goalType),
            targetTimeSec = form.targetTimeParts.totalSeconds(form.targetTimeUnit),
        )
    }

    private fun defaultDistance(type: GoalType): Double? = when (type) {
        GoalType.FIVE_K -> 5_000.0
        GoalType.TEN_K -> 10_000.0
        GoalType.HALF_MARATHON -> 21_097.5
        GoalType.MARATHON -> 42_195.0
        GoalType.GENERAL_FITNESS, GoalType.CUSTOM -> null
    }

    private fun invalidTargetTimeMessage(unit: TargetTimeUnit): String = when (unit) {
        TargetTimeUnit.MINUTES -> "Informe minutos e segundos (0 a 59)."
        TargetTimeUnit.HOURS -> "Informe horas, minutos e segundos (0 a 59)."
    }

    private fun formatDecimal(value: Double): String =
        if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()

    private const val MIN_HEIGHT_CM = 80.0
    private const val MAX_NAME_LENGTH = 40
    private const val MAX_HEIGHT_CM = 250.0
    private const val MIN_WEIGHT_KG = 30.0
    private const val MAX_WEIGHT_KG = 300.0
    private const val MAX_AGE = 110
    private const val MAX_MINUTES_PER_DAY = 1_440
    private const val MIN_THRESHOLD_PACE_SEC = 150
    private const val MAX_THRESHOLD_PACE_SEC = 900
}

// ADR 0103 fatia 2 ranges: declared routine plausibility (convention).
private const val MIN_CURRENT_MINUTES = 30
private const val MAX_CURRENT_MINUTES = 2_400
private const val MIN_CURRENT_LONG_MINUTES = 10
private const val MAX_CURRENT_LONG_MINUTES = 400
private const val MIN_LAST_RACE_M = 1_000.0
private const val MAX_LAST_RACE_M = 100_000.0
private const val MIN_LAST_RACE_SEC = 8 * 60
private const val MAX_LAST_RACE_SEC = 180 * 60
private const val LAST_RACE_RECENT_DAYS = 56L

/** Tier A calibration derived from the declared last race (ADR 0103 fatia 2). */
internal data class LastRaceCalibration(
    val vdot: Double,
    val thresholdPace: Pace,
    val distanceM: Double,
    val durationSec: Int,
)

/**
 * Mirrors the Tier A gates of `CalibrationCalculator.calibrate` (recent ≤56d,
 * 1–100 km, 8–180 min, Daniels VDOT 10–90) using the same public equations,
 * so the onboarding does not need a provisional profile. Returns null when
 * the trio is incomplete or ineligible — never throws on typed input.
 */
internal fun lastRaceCalibration(form: OnboardingForm, today: LocalDate): LastRaceCalibration? {
    if (!form.alreadyRunning) return null
    val date = DateMask.parse(form.lastRaceDate) ?: return null
    if (date.isAfter(today)) return null
    if (ChronoUnit.DAYS.between(date, today) > LAST_RACE_RECENT_DAYS) return null
    val seconds = form.lastRaceTimeParts.totalSeconds(form.lastRaceTimeUnit) ?: return null
    if (seconds !in MIN_LAST_RACE_SEC..MAX_LAST_RACE_SEC) return null
    val distanceM = form.lastRaceDistanceKm.trim().replace(',', '.').toDoubleOrNull()?.times(1_000.0) ?: return null
    if (distanceM !in MIN_LAST_RACE_M..MAX_LAST_RACE_M) return null
    val vdot = CalibrationCalculator.vdot(distanceM, seconds) ?: return null
    return LastRaceCalibration(
        vdot = vdot,
        thresholdPace = CalibrationCalculator.thresholdPaceForVdot(vdot),
        distanceM = distanceM,
        durationSec = seconds,
    )
}

internal fun lastRacePreviewText(form: OnboardingForm, today: LocalDate): String? {
    val calibration = lastRaceCalibration(form, today) ?: return null
    val pace = calibration.thresholdPace
    val paceText = String.format(Locale.US, "%d:%02d/km", pace.secondsPerKm / 60, pace.secondsPerKm % 60)
    val vdotText = String.format(Locale.US, "%.1f", calibration.vdot)
    return "Com essa prova, o ritmo de limiar estimado é $paceText (VDOT $vdotText) " +
        "e será aplicado ao salvar."
}

/** Per-day minutes prefilled in step 1 from the declared routine: ceil(minutes/days). */
internal fun seededDayMinutes(form: OnboardingForm): Int? {
    if (!form.alreadyRunning) return null
    val days = form.currentDaysPerWeek.toIntOrNull()?.takeIf { it in 1..7 } ?: return null
    val minutes = form.currentMinutesPerWeek.toIntOrNull()
        ?.takeIf { it in MIN_CURRENT_MINUTES..MAX_CURRENT_MINUTES } ?: return null
    return (minutes + days - 1) / days
}

/** Declared-routine experience suggestion (ADR 0103 convention, calibratable). */
internal fun suggestedExperience(form: OnboardingForm): Experience? {
    if (!form.alreadyRunning) return null
    val minutes = form.currentMinutesPerWeek.toIntOrNull() ?: return null
    val longRun = form.currentLongRunMinutes.toIntOrNull()
    val days = form.currentDaysPerWeek.toIntOrNull()
    return when {
        minutes >= 300 || (longRun != null && longRun >= 120) -> Experience.ADVANCED
        minutes >= 120 || (days != null && days >= 3 && minutes >= 90) -> Experience.INTERMEDIATE
        else -> null
    }
}
