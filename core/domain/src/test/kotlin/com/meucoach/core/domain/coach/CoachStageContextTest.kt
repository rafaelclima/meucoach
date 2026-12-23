package com.meucoach.core.domain.coach

import com.meucoach.core.domain.prescription.StartToRunState
import com.meucoach.core.model.TrainingStage
import com.meucoach.core.model.TriageResult
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.LocalDate

class CoachStageContextTest {
    @Test
    fun `standard stage has no prompt line`() {
        assertThat(CoachStageContext.STANDARD.promptLine()).isEmpty()
    }

    @Test
    fun `start stage carries week and never the triage answer`() {
        val state = StartToRunState(
            stage = TrainingStage.START_TO_RUN,
            week = 3,
            weekStartedOn = LocalDate.of(2026, 12, 14),
            triageResult = TriageResult.POSITIVE,
            triageAnsweredOn = LocalDate.of(2026, 12, 14),
            triageVersion = 1,
        )

        val stage = CoachStageContext.from(state)

        assertThat(stage.isStartToRun).isTrue()
        assertThat(stage.startToRunWeek).isEqualTo(3)
        assertThat(stage.promptLine()).contains("Começo", "semana 3 de 12", "caminhada-corrida")
    }

    @Test
    fun `graduated athlete is standard`() {
        val state = StartToRunState(
            stage = TrainingStage.STANDARD,
            graduated = true,
            week = 12,
        )

        val stage = CoachStageContext.from(state)

        assertThat(stage.isStartToRun).isFalse()
        assertThat(stage.startToRunWeek).isNull()
    }
}
