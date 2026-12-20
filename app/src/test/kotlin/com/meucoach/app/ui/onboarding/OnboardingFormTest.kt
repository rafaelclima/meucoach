package com.meucoach.app.ui.onboarding

import com.meucoach.app.ui.common.AVAILABLE_CITIES
import com.meucoach.app.ui.common.AVAILABLE_TIMEZONES
import com.meucoach.app.ui.common.matchesSearch
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.SessionDayPreferences
import com.meucoach.core.model.WeeklyAvailability
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatCode
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

class OnboardingFormTest {
    @Test
    fun `offers only valid IANA timezones`() {
        assertThat(AVAILABLE_TIMEZONES).isNotEmpty()
        AVAILABLE_TIMEZONES.forEach { option ->
            assertThatCode { ZoneId.of(option.zoneId) }.doesNotThrowAnyException()
            assertThat(option.label).isNotBlank()
        }
        assertThat(AVAILABLE_TIMEZONES.map { it.zoneId }).doesNotHaveDuplicates()
    }

    @Test
    fun `offers no duplicate or blank cities`() {
        assertThat(AVAILABLE_CITIES).isNotEmpty()
        assertThat(AVAILABLE_CITIES).doesNotHaveDuplicates()
        assertThat(AVAILABLE_CITIES).allSatisfy { assertThat(it).isNotBlank() }
    }

    @Test
    fun `searches options without accents`() {
        assertThat(matchesSearch("Brasília · Sudeste", "brasilia")).isTrue()
        assertThat(matchesSearch("São Paulo", "sao")).isTrue()
        assertThat(matchesSearch("Recife", "noronha")).isFalse()
    }

    @Test
    fun `copy preserves day preferences`() {
        val form = OnboardingForm(
            preferredLongRunDay = DayOfWeek.SATURDAY,
            preferredQualityDays = setOf(DayOfWeek.TUESDAY),
        )

        val copied = form.copy(name = "Rafael")

        assertThat(copied.preferredLongRunDay).isEqualTo(DayOfWeek.SATURDAY)
        assertThat(copied.preferredQualityDays).containsExactly(DayOfWeek.TUESDAY)
    }

    @Test
    fun `fromProfile and toProfile round-trip day preferences`() {
        val today = LocalDate.of(2026, 10, 30)
        val existing = AthleteProfile(
            id = "athlete-1",
            birthDate = LocalDate.of(1988, 1, 1),
            sex = com.meucoach.core.model.Sex.MALE,
            timezone = "America/Sao_Paulo",
            weeklyAvailability = WeeklyAvailability(
                mapOf(
                    DayOfWeek.MONDAY to 40,
                    DayOfWeek.TUESDAY to 40,
                    DayOfWeek.SATURDAY to 90,
                ),
            ),
            dayPreferences = SessionDayPreferences(
                longRunDay = DayOfWeek.SATURDAY,
                qualityDays = setOf(DayOfWeek.TUESDAY),
            ),
        )

        val form = OnboardingValidator.fromProfile(existing)
        assertThat(form.preferredLongRunDay).isEqualTo(DayOfWeek.SATURDAY)
        assertThat(form.preferredQualityDays).containsExactly(DayOfWeek.TUESDAY)

        val rebuilt = OnboardingValidator.toProfile(
            form.copy(
                name = "Rafael",
                birthDate = "01/01/1988",
                availabilityMinutes = mapOf(
                    DayOfWeek.MONDAY to "40",
                    DayOfWeek.TUESDAY to "40",
                    DayOfWeek.SATURDAY to "90",
                ),
            ),
            id = existing.id,
            existing = existing,
            today = today,
        )

        assertThat(rebuilt.dayPreferences).isEqualTo(existing.dayPreferences)
    }

    @Test
    fun `fromProfile and toProfile round-trip the optional recent running problem`() {
        val today = LocalDate.of(2026, 10, 30)
        val existing = AthleteProfile(
            id = "athlete-1",
            birthDate = LocalDate.of(1988, 1, 1),
            sex = com.meucoach.core.model.Sex.MALE,
            timezone = "America/Sao_Paulo",
            weeklyAvailability = WeeklyAvailability(mapOf(DayOfWeek.MONDAY to 40)),
            recentRunningProblem = true,
        )

        val form = OnboardingValidator.fromProfile(existing)
        assertThat(form.recentRunningProblem).isTrue()

        val rebuilt = OnboardingValidator.toProfile(
            form.copy(
                name = "Rafael",
                birthDate = "01/01/1988",
                availabilityMinutes = mapOf(DayOfWeek.MONDAY to "40"),
            ),
            id = existing.id,
            existing = existing,
            today = today,
        )
        assertThat(rebuilt.recentRunningProblem).isTrue()

        val unanswered = OnboardingValidator.fromProfile(existing.copy(recentRunningProblem = null))
        assertThat(unanswered.recentRunningProblem).isNull()
    }
}
