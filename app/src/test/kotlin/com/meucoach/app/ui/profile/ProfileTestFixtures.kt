package com.meucoach.app.ui.profile

import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.GoalType
import com.meucoach.core.model.Sex
import com.meucoach.core.model.TrainingGoal
import com.meucoach.core.model.WeeklyAvailability
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

/**
 * Single fictitious persona for profile/onboarding fixtures and goldens.
 *
 * Every value deliberately differs from the documented user 0 (docs/PRODUCT.md
 * section 2): never replace these with real health data. Changing a value here
 * changes the `profile-*.png` and `onboarding-*.png` goldens, which must be
 * re-recorded afterwards.
 */
internal object ProfileTestFixtures {
    const val NAME = "Pessoa de Teste"
    val birthDate: LocalDate = LocalDate.of(1993, 4, 12)
    const val BIRTH_DATE_TEXT = "12/04/1993"
    const val BIRTH_DATE_COMPACT = "12041993"
    val sex: Sex = Sex.OTHER
    const val HEIGHT_CM = 168.0
    const val HEIGHT_TEXT = "168"
    const val WEIGHT_KG = 71.4
    const val WEIGHT_TEXT = "71.4"
    const val RESTING_HEART_RATE = 62
    const val RESTING_HEART_RATE_TEXT = "62"
    const val MAX_HEART_RATE_OBSERVED = 184
    const val MAX_HEART_RATE_TEXT = "184"
    const val TIMEZONE = "America/Sao_Paulo"
    const val CITY = "Cidade Fictícia"
    val targetDate: LocalDate = LocalDate.of(2027, 3, 14)
    const val TARGET_TIME_SEC = 2_200
    const val TARGET_TIME_MINUTES_TEXT = "36"
    const val TARGET_TIME_SECONDS_TEXT = "40"

    /** Fixed instant coherent with the 2026-11-06 "today" used by the profile fixtures. */
    val FIXED_NOW: Instant = Instant.parse("2026-11-06T12:00:00Z")

    fun profile(): AthleteProfile = AthleteProfile(
        id = "athlete-1",
        name = NAME,
        birthDate = birthDate,
        sex = sex,
        heightCm = HEIGHT_CM,
        weightKg = WEIGHT_KG,
        restingHeartRate = RESTING_HEART_RATE,
        maxHeartRateObserved = MAX_HEART_RATE_OBSERVED,
        timezone = TIMEZONE,
        weeklyAvailability = WeeklyAvailability(
            mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 50, DayOfWeek.SATURDAY to 90),
        ),
        goal = TrainingGoal(
            type = GoalType.FIVE_K,
            targetDate = targetDate,
            targetDistanceM = 5_000.0,
            targetTimeSec = TARGET_TIME_SEC,
        ),
        city = CITY,
    )
}
