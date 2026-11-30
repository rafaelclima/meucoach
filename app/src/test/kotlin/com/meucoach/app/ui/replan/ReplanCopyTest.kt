package com.meucoach.app.ui.replan

import com.meucoach.core.domain.replan.PlanningProfileSnapshot
import com.meucoach.core.domain.replan.ReplanCause
import com.meucoach.core.domain.replan.ReplanSuggestion
import com.meucoach.core.domain.replan.ReplanTrigger
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Experience
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.LocalDate

/**
 * UX-HOJE-09: a cópia do replanejamento nomeia o plano, nunca o motor.
 */
class ReplanCopyTest {
    @Test
    fun `engine upgrade names the updated plan not the motor`() {
        val ui = suggestion(
            trigger = ReplanTrigger.ENGINE_UPGRADE,
            causes = listOf(ReplanCause.ENGINE_UPGRADE),
        ).toUi(emptyList())

        assertThat(ui.headline).isEqualTo("Nova versão do treino disponível")
        assertThat(ui.body).startsWith("O plano foi atualizado")
        assertThat(ui.body).doesNotContain("motor")
    }

    @Test
    fun `combined causes name the new plan version not the motor`() {
        val ui = suggestion(
            trigger = ReplanTrigger.USER_REQUEST,
            causes = listOf(ReplanCause.ENGINE_UPGRADE, ReplanCause.PROFILE_CHANGED),
        ).toUi(emptyList())

        assertThat(ui.body).contains("nova versão do plano")
        assertThat(ui.body).doesNotContain("motor")
    }

    private fun suggestion(trigger: ReplanTrigger, causes: List<ReplanCause>) = ReplanSuggestion(
        weekStart = LocalDate.of(2026, 11, 2),
        trigger = trigger,
        causes = causes,
        missedTrainableCount = 0,
        expectedVersion = 1,
        expectedInputsHash = "inputs",
        expectedAvailabilityHash = null,
        availabilityHash = "availability",
        expectedFingerprintVersion = "planning-v1",
        expectedFingerprint = "fingerprint",
        profileSnapshot = PlanningProfileSnapshot(
            experience = Experience.BEGINNER,
            thresholdPaceSecondsPerKm = null,
            lactateThresholdHeartRate = null,
            treadmillAccess = false,
            goal = null,
        ),
        expectedTemporalContextHash = "temporal",
        rationale = "Revisão.",
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-DANIELS-2014"),
        confidence = DataConfidence.MEDIUM,
    )
}
