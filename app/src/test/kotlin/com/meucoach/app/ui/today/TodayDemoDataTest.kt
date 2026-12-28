package com.meucoach.app.ui.today

import com.meucoach.core.model.ReadinessLevel
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class TodayDemoDataTest {
    @Test
    fun `demo state has a complete week and a single today marker`() {
        val state = demoTodayUiState(LocalDate.of(2026, 10, 27), LocalTime.of(9, 0))

        assertThat(state.load.days).hasSize(7)
        assertThat(state.load.days.count { it.isToday }).isEqualTo(1)
        assertThat(state.load.days[1].isToday).isTrue()
        assertThat(state.load.weeklyLoadKm).isEqualTo(17.9)
        assertThat(state.readiness.level).isEqualTo(ReadinessLevel.GREEN)
        assertThat(state.workout.workout.zone).isEqualTo("Z2 · leve")
    }

    @Test
    fun `date line is localized for brazilian portuguese`() {
        val state = demoTodayUiState(LocalDate.of(2026, 10, 27), LocalTime.of(9, 0))

        assertThat(state.header.dateLine).isEqualTo("Ter, 27 de outubro")
    }

    @Test
    fun `greeting follows local time`() {
        val date = LocalDate.of(2026, 10, 27)

        assertThat(demoTodayUiState(date, LocalTime.of(8, 0)).header.greeting).isEqualTo("Bom dia")
        assertThat(demoTodayUiState(date, LocalTime.of(14, 0)).header.greeting).isEqualTo("Boa tarde")
        assertThat(demoTodayUiState(date, LocalTime.of(20, 0)).header.greeting).isEqualTo("Boa noite")
    }
}
