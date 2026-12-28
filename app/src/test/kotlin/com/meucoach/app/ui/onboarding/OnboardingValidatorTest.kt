package com.meucoach.app.ui.onboarding

import com.meucoach.app.ui.common.TargetTimeParts
import com.meucoach.app.ui.common.TargetTimeUnit
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.Experience
import com.meucoach.core.model.GoalType
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sex
import com.meucoach.core.model.TrainingGoal
import com.meucoach.core.model.VdotSource
import com.meucoach.core.model.WeeklyAvailability
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.within
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class OnboardingValidatorTest {
    private val today = LocalDate.of(2026, 10, 30)

    @Test
    fun `builds a complete profile from a valid form`() {
        val profile = OnboardingValidator.toProfile(form(), id = "athlete-1", today = today)

        assertThat(profile.id).isEqualTo("athlete-1")
        assertThat(profile.birthDate).isEqualTo(LocalDate.of(1988, 1, 1))
        assertThat(profile.heightCm).isEqualTo(174.0)
        assertThat(profile.weightKg).isEqualTo(97.0)
        assertThat(profile.restingHeartRate).isEqualTo(58)
        assertThat(profile.maxHeartRateObserved).isEqualTo(187)
        assertThat(profile.weeklyAvailability.totalMinutes).isEqualTo(180)
        assertThat(profile.city).isEqualTo("Natal")
        assertThat(profile.latitude).isEqualTo(-5.79)
        assertThat(profile.longitude).isEqualTo(-35.21)
        assertThat(profile.goal).isEqualTo(
            TrainingGoal(
                type = GoalType.FIVE_K,
                targetDate = LocalDate.of(2027, 3, 14),
                targetDistanceM = 5_000.0,
                targetTimeSec = 1_800,
            ),
        )
    }

    @Test
    fun `fills coordinates from the selected city and clears them with the city`() {
        val recife = OnboardingValidator.toProfile(
            form().copy(city = "Recife"),
            id = "athlete-1",
            today = today,
        )
        val cleared = OnboardingValidator.toProfile(
            form().copy(city = ""),
            id = "athlete-1",
            today = today,
        )

        assertThat(recife.latitude).isEqualTo(-8.05)
        assertThat(recife.longitude).isEqualTo(-34.88)
        assertThat(cleared.city).isNull()
        assertThat(cleared.latitude).isNull()
        assertThat(cleared.longitude).isNull()
    }

    @Test
    fun `keeps legacy coordinates when an unknown city is not changed`() {
        val existing = AthleteProfile(
            id = "athlete-1",
            name = "Rafael",
            birthDate = LocalDate.of(1988, 1, 1),
            sex = Sex.MALE,
            timezone = "America/Sao_Paulo",
            city = "Atlantis",
            latitude = -5.80,
            longitude = -35.20,
        )

        val rebuilt = OnboardingValidator.toProfile(
            form = OnboardingValidator.fromProfile(existing),
            id = existing.id,
            existing = existing,
            today = today,
        )

        assertThat(rebuilt.city).isEqualTo("Atlantis")
        assertThat(rebuilt.latitude).isEqualTo(-5.80)
        assertThat(rebuilt.longitude).isEqualTo(-35.20)
    }

    @Test
    fun `accepts a manual lactate threshold heart rate`() {
        val profile = OnboardingValidator.toProfile(
            form().copy(lactateThresholdHeartRate = "178"),
            id = "athlete-1",
            today = today,
        )

        assertThat(profile.lactateThresholdHeartRate).isEqualTo(178)
        assertThat(OnboardingValidator.fromProfile(profile).lactateThresholdHeartRate).isEqualTo("178")
    }

    @Test
    fun `rejects a lactate threshold outside the heart rate range or inconsistent with the profile`() {
        assertInvalid(
            2,
            form().copy(lactateThresholdHeartRate = "90"),
            OnboardingField.LACTATE_THRESHOLD_HEART_RATE,
        )
        assertInvalid(
            2,
            form().copy(lactateThresholdHeartRate = "231"),
            OnboardingField.LACTATE_THRESHOLD_HEART_RATE,
        )
        assertInvalid(
            2,
            form().copy(restingHeartRate = "100", lactateThresholdHeartRate = "100"),
            OnboardingField.LACTATE_THRESHOLD_HEART_RATE,
        )
        assertInvalid(
            2,
            form().copy(maxHeartRateObserved = "170", lactateThresholdHeartRate = "180"),
            OnboardingField.LACTATE_THRESHOLD_HEART_RATE,
        )
    }

    @Test
    fun `round-trips editing without losing calibration or location`() {
        val existing = AthleteProfile(
            id = "athlete-1",
            name = "Rafael",
            birthDate = LocalDate.of(1988, 1, 1),
            sex = Sex.MALE,
            heightCm = 174.0,
            weightKg = 97.0,
            restingHeartRate = 58,
            maxHeartRateObserved = 187,
            lactateThresholdHeartRate = 180,
            thresholdPace = Pace.fromSecondsPerKm(364),
            vdot = 31.0,
            experience = Experience.BEGINNER,
            timezone = "America/Sao_Paulo",
            weeklyAvailability = WeeklyAvailability(mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.SATURDAY to 90)),
            goal = TrainingGoal(
                type = GoalType.HALF_MARATHON,
                targetDate = LocalDate.of(2027, 8, 15),
                targetDistanceM = 21_097.5,
                targetTimeSec = 7_200,
            ),
            city = "Natal",
            latitude = -5.79,
            longitude = -35.21,
        )

        val rebuilt = OnboardingValidator.toProfile(
            form = OnboardingValidator.fromProfile(existing),
            id = existing.id,
            existing = existing,
            today = today,
        )

        assertThat(rebuilt).isEqualTo(existing)
    }

    @Test
    fun `round-trip preserves calibration provenance`() {
        val existing = AthleteProfile(
            id = "athlete-1",
            name = "Rafael",
            birthDate = LocalDate.of(1988, 1, 1),
            sex = Sex.MALE,
            heightCm = 174.0,
            weightKg = 97.0,
            restingHeartRate = 58,
            maxHeartRateObserved = 187,
            lactateThresholdHeartRate = 180,
            thresholdPace = Pace.fromSecondsPerKm(364),
            vdot = 31.0,
            vdotSource = VdotSource.PERFORMANCE,
            vdotCalibratedAt = LocalDate.of(2026, 10, 24),
            vdotReferenceDistanceM = 5_000.0,
            vdotReferenceDurationSec = 1_859,
            experience = Experience.BEGINNER,
            timezone = "America/Sao_Paulo",
            weeklyAvailability = WeeklyAvailability(mapOf(DayOfWeek.MONDAY to 40)),
            goal = TrainingGoal(type = GoalType.GENERAL_FITNESS),
            city = "Natal",
        )

        val rebuilt = OnboardingValidator.toProfile(
            form = OnboardingValidator.fromProfile(existing).copy(city = "Recife"),
            id = existing.id,
            existing = existing,
            today = today,
        )

        assertThat(rebuilt.vdotSource).isEqualTo(VdotSource.PERFORMANCE)
        assertThat(rebuilt.vdotCalibratedAt).isEqualTo(LocalDate.of(2026, 10, 24))
        assertThat(rebuilt.vdotReferenceDistanceM).isEqualTo(5_000.0)
        assertThat(rebuilt.vdotReferenceDurationSec).isEqualTo(1_859)
        assertThat(rebuilt.vdot).isEqualTo(31.0)
    }

    @Test
    fun `manual lthr edit records manual provenance and derives vdot from the pair pace`() {
        val existing = AthleteProfile(
            id = "athlete-1",
            name = "Rafael",
            birthDate = LocalDate.of(1988, 1, 1),
            sex = Sex.MALE,
            heightCm = 174.0,
            weightKg = 97.0,
            restingHeartRate = 58,
            maxHeartRateObserved = 187,
            lactateThresholdHeartRate = 164,
            thresholdPace = Pace.fromSecondsPerKm(376),
            vdot = 30.8318,
            vdotSource = VdotSource.TRAINING_ESTIMATE,
            vdotCalibratedAt = LocalDate.of(2026, 10, 20),
            experience = Experience.INTERMEDIATE,
            timezone = "America/Sao_Paulo",
            weeklyAvailability = WeeklyAvailability(mapOf(DayOfWeek.MONDAY to 40)),
            goal = TrainingGoal(type = GoalType.GENERAL_FITNESS),
        )

        val rebuilt = OnboardingValidator.toProfile(
            form = OnboardingValidator.fromProfile(existing).copy(lactateThresholdHeartRate = "185"),
            id = existing.id,
            existing = existing,
            today = today,
        )

        assertThat(rebuilt.lactateThresholdHeartRate).isEqualTo(185)
        assertThat(rebuilt.thresholdPace).isEqualTo(Pace.fromSecondsPerKm(376))
        assertThat(rebuilt.vdotSource).isEqualTo(VdotSource.MANUAL)
        assertThat(rebuilt.vdotCalibratedAt).isEqualTo(today)
        assertThat(rebuilt.vdotReferenceDistanceM).isNull()
        assertThat(rebuilt.vdotReferenceDurationSec).isNull()
        assertThat(rebuilt.vdot).isCloseTo(30.8318, within(0.001))
    }

    @Test
    fun `manual threshold pace edit derives vdot and records manual provenance`() {
        val existing = AthleteProfile(
            id = "athlete-1",
            name = "Rafael",
            birthDate = LocalDate.of(1988, 1, 1),
            sex = Sex.MALE,
            heightCm = 174.0,
            weightKg = 97.0,
            restingHeartRate = 58,
            maxHeartRateObserved = 187,
            lactateThresholdHeartRate = 180,
            thresholdPace = Pace.fromSecondsPerKm(364),
            vdot = 31.0,
            vdotSource = VdotSource.TRAINING_ESTIMATE,
            vdotCalibratedAt = LocalDate.of(2026, 10, 20),
            experience = Experience.INTERMEDIATE,
            timezone = "America/Sao_Paulo",
            weeklyAvailability = WeeklyAvailability(mapOf(DayOfWeek.MONDAY to 40)),
            goal = TrainingGoal(type = GoalType.GENERAL_FITNESS),
        )

        val rebuilt = OnboardingValidator.toProfile(
            form = OnboardingValidator.fromProfile(existing).copy(thresholdPace = "0610"),
            id = existing.id,
            existing = existing,
            today = today,
        )

        assertThat(rebuilt.thresholdPace).isEqualTo(Pace.fromSecondsPerKm(370))
        assertThat(rebuilt.vdot).isCloseTo(31.466, within(0.01))
        assertThat(rebuilt.vdotSource).isEqualTo(VdotSource.MANUAL)
        assertThat(rebuilt.vdotCalibratedAt).isEqualTo(today)
    }

    @Test
    fun `parses and rejects manual threshold pace values`() {
        assertThat(OnboardingValidator.parseThresholdPace("0616")).isEqualTo(Pace.fromSecondsPerKm(376))
        assertThat(OnboardingValidator.parseThresholdPace("6:16")).isEqualTo(Pace.fromSecondsPerKm(376))
        assertThat(OnboardingValidator.parseThresholdPace("")).isNull()
        assertInvalid(2, form().copy(thresholdPace = "9999"), OnboardingField.THRESHOLD_PACE)
        assertInvalid(2, form().copy(thresholdPace = "0100"), OnboardingField.THRESHOLD_PACE)
        assertInvalid(2, form().copy(thresholdPace = "1600"), OnboardingField.THRESHOLD_PACE)
        assertThat(
            OnboardingValidator.fromProfile(
                AthleteProfile(
                    id = "athlete-1",
                    birthDate = LocalDate.of(1988, 1, 1),
                    sex = Sex.MALE,
                    thresholdPace = Pace.fromSecondsPerKm(376),
                ),
            ).thresholdPace,
        ).isEqualTo("0616")
    }

    @Test
    fun `round-trips treadmill access through the form`() {
        val profile = OnboardingValidator.toProfile(
            form = form().copy(treadmillAccess = true),
            id = "athlete-1",
            today = today,
        )

        assertThat(profile.treadmillAccess).isTrue()
        assertThat(OnboardingValidator.fromProfile(profile).treadmillAccess).isTrue()
    }

    @Test
    fun `round-trips the usual training time`() {
        val profile = OnboardingValidator.toProfile(
            form = form().copy(preferredTrainingTime = "04:00"),
            id = "athlete-1",
            today = today,
        )

        assertThat(profile.preferredTrainingTimeMinutes).isEqualTo(240)
        assertThat(OnboardingValidator.fromProfile(profile).preferredTrainingTime).isEqualTo("0400")
    }

    @Test
    fun `accepts four-digit training time and rejects invalid values`() {
        val profile = OnboardingValidator.toProfile(
            form = form().copy(preferredTrainingTime = "0400"),
            id = "athlete-1",
            today = today,
        )

        assertThat(profile.preferredTrainingTimeMinutes).isEqualTo(240)
        assertInvalid(2, form().copy(preferredTrainingTime = "24:00"), OnboardingField.TRAINING_TIME)
        assertInvalid(2, form().copy(preferredTrainingTime = "04:60"), OnboardingField.TRAINING_TIME)
        assertInvalid(2, form().copy(preferredTrainingTime = "amanhã"), OnboardingField.TRAINING_TIME)
    }

    @Test
    fun `rejects invalid personal data`() {
        assertInvalid(0, form().copy(birthDate = "30/10/2026"), OnboardingField.BIRTH_DATE)
        assertInvalid(0, form().copy(birthDate = "31/02/1990"), OnboardingField.BIRTH_DATE)
        assertInvalid(0, form().copy(birthDate = "01/01/1900"), OnboardingField.BIRTH_DATE)
        assertInvalid(0, form().copy(heightCm = "70"), OnboardingField.HEIGHT)
        assertInvalid(0, form().copy(heightCm = "alto"), OnboardingField.HEIGHT)
        assertInvalid(0, form().copy(weightKg = "500"), OnboardingField.WEIGHT)
        assertInvalid(0, form().copy(weightKg = "pesado"), OnboardingField.WEIGHT)
    }

    @Test
    fun `requires a future race date and valid target time`() {
        assertInvalid(1, form().copy(targetDate = "01/01/2020"), OnboardingField.TARGET_DATE)
        assertInvalid(1, form().copy(targetDate = "31/02/2027"), OnboardingField.TARGET_DATE)
        assertInvalid(
            1,
            form().copy(targetTimeParts = TargetTimeParts(minutes = "trinta", seconds = "00")),
            OnboardingField.TARGET_TIME,
        )
        assertInvalid(
            1,
            form().copy(targetTimeParts = TargetTimeParts(minutes = "10", seconds = "99")),
            OnboardingField.TARGET_TIME,
        )
        assertInvalid(
            1,
            form().copy(
                targetTimeParts = TargetTimeParts(hours = "1", minutes = "75", seconds = "00"),
                targetTimeUnit = TargetTimeUnit.HOURS,
            ),
            OnboardingField.TARGET_TIME,
        )
        assertInvalid(
            1,
            form().copy(targetTimeParts = TargetTimeParts(minutes = "0", seconds = "00")),
            OnboardingField.TARGET_TIME,
        )
        assertInvalid(
            1,
            form().copy(availabilityMinutes = mapOf(DayOfWeek.MONDAY to "0")),
            OnboardingField.AVAILABILITY,
        )
        assertInvalid(
            1,
            form().copy(availabilityMinutes = mapOf(DayOfWeek.MONDAY to "2000")),
            OnboardingField.AVAILABILITY,
        )
    }

    @Test
    fun `accepts general fitness without a target date`() {
        val validation = OnboardingValidator.validateStep(
            1,
            form().copy(goalType = GoalType.GENERAL_FITNESS, targetDate = "", targetTimeParts = TargetTimeParts()),
            today,
        )

        assertThat(validation.isValid).isTrue()
    }

    @Test
    fun `parses short and long target times`() {
        assertThat(
            OnboardingValidator.toProfile(
                form().copy(targetTimeParts = TargetTimeParts(minutes = "29", seconds = "30")),
                "a",
                today = today,
            )
                .goal?.targetTimeSec,
        ).isEqualTo(1_770)
        assertThat(
            OnboardingValidator.toProfile(
                form().copy(
                    targetTimeParts = TargetTimeParts(hours = "1", minutes = "30", seconds = "00"),
                    targetTimeUnit = TargetTimeUnit.HOURS,
                ),
                "a",
                today = today,
            )
                .goal?.targetTimeSec,
        ).isEqualTo(5_400)
    }

    @Test
    fun `rejects invalid heart rates and routine fields`() {
        assertInvalid(2, form().copy(restingHeartRate = "20"), OnboardingField.RESTING_HEART_RATE)
        assertInvalid(2, form().copy(maxHeartRateObserved = "90"), OnboardingField.MAX_HEART_RATE)
        assertInvalid(2, form().copy(maxHeartRateObserved = "58"), OnboardingField.MAX_HEART_RATE)
        assertInvalid(2, form().copy(timezone = "Natal/RN"), OnboardingField.TIMEZONE)
        assertInvalid(2, form().copy(city = "A"), OnboardingField.CITY)
    }

    @Test
    fun `accepts a race goal without a target date`() {
        // Without a date there is no taper, but the plan still works (conservative default).
        val profile = OnboardingValidator.toProfile(
            form().copy(targetDate = ""),
            id = "athlete-1",
            today = today,
        )

        assertThat(profile.goal?.type).isEqualTo(GoalType.FIVE_K)
        assertThat(profile.goal?.targetDate).isNull()
    }

    @Test
    fun `accepts a valid day preference`() {
        val profile = OnboardingValidator.toProfile(
            form().copy(
                preferredLongRunDay = DayOfWeek.SATURDAY,
                preferredQualityDays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
            ),
            id = "athlete-1",
            today = today,
        )

        assertThat(profile.dayPreferences.longRunDay).isEqualTo(DayOfWeek.SATURDAY)
        assertThat(profile.dayPreferences.qualityDays)
            .containsExactlyInAnyOrder(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)
    }

    @Test
    fun `rejects a day preference outside availability`() {
        assertInvalid(
            1,
            form().copy(preferredLongRunDay = DayOfWeek.TUESDAY),
            OnboardingField.DAY_PREFERENCES,
        )
        assertInvalid(
            1,
            form().copy(preferredQualityDays = setOf(DayOfWeek.TUESDAY)),
            OnboardingField.DAY_PREFERENCES,
        )
    }

    @Test
    fun `rejects a long run below the minimum`() {
        val form = form().copy(
            availabilityMinutes = mapOf(DayOfWeek.MONDAY to "20", DayOfWeek.SATURDAY to "90"),
            preferredLongRunDay = DayOfWeek.MONDAY,
        )

        assertInvalid(1, form, OnboardingField.DAY_PREFERENCES)
    }

    @Test
    fun `rejects a quality day below the minimum`() {
        val form = form().copy(
            availabilityMinutes = mapOf(DayOfWeek.MONDAY to "20", DayOfWeek.SATURDAY to "90"),
            preferredQualityDays = setOf(DayOfWeek.MONDAY),
        )

        assertInvalid(1, form, OnboardingField.DAY_PREFERENCES)
    }

    @Test
    fun `rejects more than two quality days`() {
        val form = form().copy(
            availabilityMinutes = mapOf(
                DayOfWeek.MONDAY to "40",
                DayOfWeek.TUESDAY to "40",
                DayOfWeek.WEDNESDAY to "40",
            ),
            preferredQualityDays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY),
        )

        assertInvalid(1, form, OnboardingField.DAY_PREFERENCES)
    }

    @Test
    fun `rejects a quality day on the long run day`() {
        assertInvalid(
            1,
            form().copy(
                preferredLongRunDay = DayOfWeek.MONDAY,
                preferredQualityDays = setOf(DayOfWeek.MONDAY),
            ),
            OnboardingField.DAY_PREFERENCES,
        )
    }

    @Test
    fun `rejects a quality day next to the long run`() {
        assertInvalid(
            1,
            form().copy(
                availabilityMinutes = mapOf(
                    DayOfWeek.MONDAY to "40",
                    DayOfWeek.TUESDAY to "40",
                    DayOfWeek.SATURDAY to "90",
                ),
                preferredLongRunDay = DayOfWeek.MONDAY,
                preferredQualityDays = setOf(DayOfWeek.TUESDAY),
            ),
            OnboardingField.DAY_PREFERENCES,
        )
        assertInvalid(
            1,
            form().copy(
                availabilityMinutes = mapOf(
                    DayOfWeek.MONDAY to "40",
                    DayOfWeek.SUNDAY to "40",
                    DayOfWeek.SATURDAY to "90",
                ),
                preferredLongRunDay = DayOfWeek.MONDAY,
                preferredQualityDays = setOf(DayOfWeek.SUNDAY),
            ),
            OnboardingField.DAY_PREFERENCES,
        )
    }

    @Test
    fun `round-trips day preferences and sanitizes days outside availability`() {
        val profile = OnboardingValidator.toProfile(
            form().copy(
                preferredLongRunDay = DayOfWeek.SATURDAY,
                preferredQualityDays = setOf(DayOfWeek.MONDAY),
            ),
            id = "athlete-1",
            today = today,
        )
        val roundTripped = OnboardingValidator.toProfile(
            form = OnboardingValidator.fromProfile(profile),
            id = profile.id,
            existing = profile,
            today = today,
        )

        assertThat(roundTripped.dayPreferences).isEqualTo(profile.dayPreferences)
        assertThat(OnboardingValidator.fromProfile(profile).preferredLongRunDay)
            .isEqualTo(DayOfWeek.SATURDAY)

        val withoutMonday = profile.copy(
            weeklyAvailability = WeeklyAvailability(mapOf(DayOfWeek.SATURDAY to 90)),
        )
        val sanitized = OnboardingValidator.fromProfile(withoutMonday)

        assertThat(sanitized.preferredLongRunDay).isEqualTo(DayOfWeek.SATURDAY)
        assertThat(sanitized.preferredQualityDays).isEmpty()
    }

    @Test
    fun `aggregates errors from every step`() {
        val validation = OnboardingValidator.validateAll(
            form().copy(
                birthDate = "data",
                targetDate = "32/13/2026",
                restingHeartRate = "10",
            ),
            today,
        )

        assertThat(validation.errors.keys).contains(
            OnboardingField.BIRTH_DATE,
            OnboardingField.TARGET_DATE,
            OnboardingField.RESTING_HEART_RATE,
        )
    }

    @Test
    fun `refuses to build a profile from an invalid form`() {
        assertThatThrownBy {
            OnboardingValidator.toProfile(form().copy(birthDate = ""), "a", today = today)
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `start opt-in requires all four triage answers`() {
        val incomplete = form().copy(startToRunOptIn = true, triageAnswers = TriageAnswers(cardiac = false))

        assertThat(OnboardingValidator.validateStep(0, incomplete, today).errors)
            .containsKey(OnboardingField.TRIAGE)
    }

    @Test
    fun `a positive triage is informative and does not invalidate the start opt-in`() {
        val positive = form().copy(
            runAnswer = RunAnswer.CANNOT_RUN_20,
            startToRunOptIn = true,
            triageAnswers = TriageAnswers(
                cardiac = true,
                symptoms = false,
                musculoskeletal = false,
                other = false,
            ),
        )

        val validation = OnboardingValidator.validateAll(positive, today)

        assertThat(validation.isValid).isTrue()
    }

    // ADR 0103 fatia 2 (Via A): branch "já corro regularmente" (step 0).

    @Test
    fun `already running branch accepts a complete current routine`() {
        val validation = OnboardingValidator.validateStep(0, regularForm(), today)

        assertThat(validation.isValid).isTrue()
    }

    @Test
    fun `already running branch requires days minutes and long run`() {
        val incomplete = form().copy(alreadyRunning = true)

        assertInvalid(0, incomplete, OnboardingField.CURRENT_DAYS_PER_WEEK)
        assertInvalid(0, incomplete, OnboardingField.CURRENT_MINUTES_PER_WEEK)
        assertInvalid(0, incomplete, OnboardingField.CURRENT_LONG_RUN_MINUTES)
    }

    @Test
    fun `already running branch rejects implausible routine values`() {
        assertInvalid(
            0,
            regularForm().copy(currentDaysPerWeek = "8"),
            OnboardingField.CURRENT_DAYS_PER_WEEK,
        )
        assertInvalid(
            0,
            regularForm().copy(currentMinutesPerWeek = "20"),
            OnboardingField.CURRENT_MINUTES_PER_WEEK,
        )
        assertInvalid(
            0,
            regularForm().copy(currentLongRunMinutes = "500"),
            OnboardingField.CURRENT_LONG_RUN_MINUTES,
        )
        assertInvalid(
            0,
            regularForm().copy(currentLongRunMinutes = "250"),
            OnboardingField.CURRENT_LONG_RUN_MINUTES,
        )
    }

    @Test
    fun `last race trio is all or nothing`() {
        assertInvalid(
            0,
            regularForm().copy(lastRaceDate = ""),
            OnboardingField.LAST_RACE_DATE,
        )
        assertInvalid(
            0,
            regularForm().copy(lastRaceTimeParts = TargetTimeParts()),
            OnboardingField.LAST_RACE_TIME,
        )
        assertInvalid(
            0,
            regularForm().copy(lastRaceDistanceKm = ""),
            OnboardingField.LAST_RACE_DISTANCE,
        )
    }

    @Test
    fun `last race rejects a future date and out of range values`() {
        assertInvalid(
            0,
            regularForm().copy(lastRaceDate = "31/10/2026"),
            OnboardingField.LAST_RACE_DATE,
        )
        assertInvalid(
            0,
            regularForm().copy(lastRaceDistanceKm = "0,5"),
            OnboardingField.LAST_RACE_DISTANCE,
        )
        assertInvalid(
            0,
            regularForm().copy(lastRaceTimeParts = TargetTimeParts(minutes = "4", seconds = "00")),
            OnboardingField.LAST_RACE_TIME,
        )
    }

    @Test
    fun `recent last race calibrates as tier A and wins over the manual pace`() {
        val form = regularForm().copy(
            lactateThresholdHeartRate = "180",
            thresholdPace = "0610",
        )

        val profile = OnboardingValidator.toProfile(form, id = "athlete-1", today = today)

        val expectedVdot = com.meucoach.core.domain.calibration.CalibrationCalculator.vdot(5_000.0, 1_799)
        assertThat(expectedVdot).isNotNull()
        assertThat(profile.vdotSource).isEqualTo(VdotSource.PERFORMANCE)
        assertThat(profile.vdot).isEqualTo(expectedVdot)
        assertThat(profile.thresholdPace).isEqualTo(
            com.meucoach.core.domain.calibration.CalibrationCalculator.thresholdPaceForVdot(expectedVdot!!),
        )
        assertThat(profile.thresholdPace).isNotEqualTo(Pace.fromSecondsPerKm(370))
        assertThat(profile.vdotReferenceDistanceM).isEqualTo(5_000.0)
        assertThat(profile.vdotReferenceDurationSec).isEqualTo(1_799)
        assertThat(profile.vdotCalibratedAt).isEqualTo(today)
        // No average HR was collected: the manual LTHR stays as the fallback pair.
        assertThat(profile.lactateThresholdHeartRate).isEqualTo(180)
    }

    @Test
    fun `stale last race does not calibrate and the manual pace path stays`() {
        val form = regularForm().copy(
            thresholdPace = "0610",
            lastRaceDate = "01/08/2026",
        )

        val profile = OnboardingValidator.toProfile(form, id = "athlete-1", today = today)

        assertThat(profile.vdotSource).isEqualTo(VdotSource.MANUAL)
        assertThat(profile.thresholdPace).isEqualTo(Pace.fromSecondsPerKm(370))
        assertThat(profile.vdotReferenceDistanceM).isNull()
    }

    @Test
    fun `last race tier A only applies on the first save`() {
        val existing = AthleteProfile(
            id = "athlete-1",
            name = "Rafael",
            birthDate = LocalDate.of(1988, 1, 1),
            sex = Sex.MALE,
            lactateThresholdHeartRate = 180,
            thresholdPace = Pace.fromSecondsPerKm(364),
            vdot = 31.0,
            vdotSource = VdotSource.PERFORMANCE,
            vdotCalibratedAt = LocalDate.of(2026, 10, 20),
            vdotReferenceDistanceM = 5_000.0,
            vdotReferenceDurationSec = 1_859,
            timezone = "America/Sao_Paulo",
            weeklyAvailability = WeeklyAvailability(mapOf(DayOfWeek.MONDAY to 40)),
        )
        val form = OnboardingValidator.fromProfile(existing).copy(
            alreadyRunning = true,
            currentDaysPerWeek = "4",
            currentMinutesPerWeek = "240",
            currentLongRunMinutes = "90",
            lastRaceDistanceKm = "10",
            lastRaceDate = "20/10/2026",
            lastRaceTimeParts = TargetTimeParts(minutes = "49", seconds = "00"),
        )

        val rebuilt = OnboardingValidator.toProfile(form, id = existing.id, existing = existing, today = today)

        assertThat(rebuilt.vdot).isEqualTo(31.0)
        assertThat(rebuilt.vdotReferenceDurationSec).isEqualTo(1_859)
        assertThat(rebuilt.vdotCalibratedAt).isEqualTo(LocalDate.of(2026, 10, 20))
    }

    private fun regularForm() = form().copy(
        alreadyRunning = true,
        currentDaysPerWeek = "4",
        currentMinutesPerWeek = "240",
        currentLongRunMinutes = "90",
        lastRaceDistanceKm = "5",
        lastRaceDate = "20/10/2026",
        lastRaceTimeParts = TargetTimeParts(minutes = "29", seconds = "59"),
    )

    private fun assertInvalid(step: Int, form: OnboardingForm, field: OnboardingField) {
        assertThat(OnboardingValidator.validateStep(step, form, today).errors)
            .containsKey(field)
    }

    private fun form() = OnboardingForm(
        name = "Rafael",
        birthDate = "01/01/1988",
        sex = Sex.MALE,
        heightCm = "174",
        weightKg = "97",
        experience = Experience.BEGINNER,
        goalType = GoalType.FIVE_K,
        targetDate = "14/03/2027",
        targetTimeParts = TargetTimeParts(minutes = "30", seconds = "00"),
        availabilityMinutes = mapOf(
            DayOfWeek.MONDAY to "40",
            DayOfWeek.WEDNESDAY to "50",
            DayOfWeek.SATURDAY to "90",
        ),
        restingHeartRate = "58",
        maxHeartRateObserved = "187",
        timezone = "America/Sao_Paulo",
        city = "Natal",
    )
}
