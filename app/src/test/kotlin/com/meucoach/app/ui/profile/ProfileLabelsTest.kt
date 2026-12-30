package com.meucoach.app.ui.profile

import com.meucoach.core.model.GoalType
import com.meucoach.core.model.Sex
import com.meucoach.core.model.VdotSource
import com.meucoach.core.model.WeeklyAvailability
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class ProfileLabelsTest {
    private val today = LocalDate.of(2026, 10, 30)

    @Test
    fun `formats age from the birth date`() {
        assertThat(ageLabel(profile(), today)).isEqualTo("33 anos")
    }

    @Test
    fun `formats target date and time`() {
        assertThat(targetDateLabel(profile())).isEqualTo("14/03/2027")
        assertThat(targetTimeLabel(2_200)).isEqualTo("36:40")
        assertThat(targetTimeLabel(5_400)).isEqualTo("1:30:00")
        assertThat(targetTimeLabel(null)).isEqualTo("Sem tempo alvo")
    }

    @Test
    fun `formats weekly availability`() {
        assertThat(availabilityLabel(profile())).isEqualTo("seg, qua, sáb · 3 h por semana")
    }

    @Test
    fun `formats the usual training time`() {
        assertThat(preferredTrainingTimeLabel(profile())).isEqualTo("Não informado")
        assertThat(
            preferredTrainingTimeLabel(profile().copy(preferredTrainingTimeMinutes = 4 * 60)),
        ).isEqualTo("04:00")
    }

    @Test
    fun `formats the calibration date and provenance`() {
        assertThat(calibrationDateLabel(LocalDate.of(2026, 11, 6))).isEqualTo("06/11/2026")
        assertThat(calibrationSourceLabel(VdotSource.PERFORMANCE)).isEqualTo("Prova ou esforço recente")
        assertThat(calibrationSourceLabel(VdotSource.TRAINING_ESTIMATE)).isEqualTo("Estimativa de treino")
        assertThat(calibrationSourceLabel(VdotSource.MANUAL)).isEqualTo("Ajuste manual")
    }

    @Test
    fun `handles a profile without a goal or availability`() {
        val empty = profile().copy(
            goal = null,
            weeklyAvailability = WeeklyAvailability(),
        )

        assertThat(goalLabel(empty)).isEqualTo("Saúde geral")
        assertThat(targetDateLabel(empty)).isEqualTo("Sem data")
        assertThat(availabilityLabel(empty)).isEqualTo("Não informada")
    }

    @Test
    fun `maps enum labels`() {
        assertThat(sexLabel(Sex.FEMALE)).isEqualTo("Feminino")
        assertThat(sexLabel(Sex.UNSPECIFIED)).isEqualTo("Prefiro não dizer")
        assertThat(goalLabel(GoalType.MARATHON)).isEqualTo("42,2 km")
        assertThat(availabilityDayLabel(DayOfWeek.MONDAY)).isEqualTo("Segunda-feira")
    }

    @Test
    fun `formats the recent running problem only when answered`() {
        assertThat(recentRunningProblemLabel(profile())).isNull()
        assertThat(recentRunningProblemLabel(profile().copy(recentRunningProblem = true)))
            .isEqualTo("Relatado nos últimos 3 meses")
        assertThat(recentRunningProblemLabel(profile().copy(recentRunningProblem = false)))
            .isEqualTo("Não relatado nos últimos 3 meses")
    }

    @Test
    fun `formats empty day preferences as the app choosing`() {
        assertThat(longRunPreferenceLabel(profile())).isEqualTo("O app escolhe")
        assertThat(qualityPreferenceLabel(profile())).isEqualTo("O app escolhe")
    }

    @Test
    fun `formats day preferences with day names`() {
        val withPrefs = profile().copy(
            dayPreferences = com.meucoach.core.model.SessionDayPreferences(
                longRunDay = DayOfWeek.SATURDAY,
                qualityDays = setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY),
            ),
        )

        assertThat(longRunPreferenceLabel(withPrefs)).isEqualTo("Sábado")
        assertThat(qualityPreferenceLabel(withPrefs))
            .isEqualTo("Terça-feira e Quinta-feira")
    }

    private fun profile() = ProfileTestFixtures.profile()
}
