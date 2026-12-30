package com.meucoach.app.ui.replan

import com.meucoach.core.domain.replan.PlanningProfileSnapshot
import com.meucoach.core.domain.replan.ReplanCause
import com.meucoach.core.domain.replan.ReplanIntent
import com.meucoach.core.domain.replan.ReplanSuggestion
import com.meucoach.core.domain.replan.ReplanTrigger
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Experience
import com.meucoach.core.model.SessionDayPreferences
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.DayOfWeek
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

    @Test
    fun `day preference cause has its own headline and week-scoped body`() {
        val ui = suggestion(
            trigger = ReplanTrigger.USER_REQUEST,
            causes = listOf(ReplanCause.DAY_PREFERENCE_CHANGED),
            intent = ReplanIntent(
                dayPreferences = SessionDayPreferences(longRunDay = DayOfWeek.SATURDAY),
            ),
        ).toUi(emptyList())

        assertThat(ui.headline).isEqualTo("Ajustar os dias desta semana?")
        assertThat(ui.body)
            .contains("próximas semanas")
            .contains("só os próximos dias desta")
            .doesNotContain("motor")
    }

    @Test
    fun `clearing the day preference says the app chooses this week`() {
        val ui = suggestion(
            trigger = ReplanTrigger.USER_REQUEST,
            causes = listOf(ReplanCause.DAY_PREFERENCE_CHANGED),
            intent = ReplanIntent(dayPreferences = SessionDayPreferences()),
        ).toUi(emptyList())

        assertThat(ui.headline).isEqualTo("Deixar o app escolher esta semana?")
        assertThat(ui.body).contains("devolveu a escolha").contains("nesta semana")
    }

    @Test
    fun `multiple causes include the day preference label`() {
        val ui = suggestion(
            trigger = ReplanTrigger.USER_REQUEST,
            causes = listOf(ReplanCause.DAY_PREFERENCE_CHANGED, ReplanCause.AVAILABILITY_CHANGED),
            intent = ReplanIntent(
                dayPreferences = SessionDayPreferences(qualityDays = setOf(DayOfWeek.TUESDAY)),
            ),
        ).toUi(emptyList())

        assertThat(ui.body).contains("dias preferidos").contains("disponibilidade")
    }

    @Test
    fun `race changed cause names the race and does not promise volume increase`() {
        val ui = suggestion(
            trigger = ReplanTrigger.RACE_CHANGED,
            causes = listOf(ReplanCause.RACE_CHANGED),
        ).toUi(emptyList())

        assertThat(ui.headline).isEqualTo("A prova mudou")
        assertThat(ui.body)
            .contains("A prova mudou")
            .contains("sem repor carga")
            .doesNotContain("motor")
    }

    @Test
    fun `day moved cause has its own headline and same-time body`() {
        val ui = suggestion(
            trigger = ReplanTrigger.USER_REQUEST,
            causes = listOf(ReplanCause.DAY_MOVED),
            intent = ReplanIntent(
                sessionMove = com.meucoach.core.domain.replan.SessionMove(
                    fromDate = LocalDate.of(2026, 11, 4),
                    toDate = LocalDate.of(2026, 11, 3),
                    targetMinutes = 40,
                ),
            ),
        ).toUi(emptyList())

        assertThat(ui.headline).isEqualTo("Mover o treino de dia?")
        assertThat(ui.body).contains("mesmo tempo").contains("sem mexer no que já passou")
        assertThat(ui.requestNote).contains("mover o treino").contains("mesmo tempo")
        assertThat(ui.body).doesNotContain("motor")
    }

    @Test
    fun `anticipation to today has its own headline and consequence`() {
        val today = LocalDate.of(2026, 11, 4)
        val ui = suggestion(
            trigger = ReplanTrigger.USER_REQUEST,
            causes = listOf(ReplanCause.DAY_MOVED),
            intent = ReplanIntent(
                sessionMove = com.meucoach.core.domain.replan.SessionMove(
                    fromDate = LocalDate.of(2026, 11, 7),
                    toDate = today,
                ),
            ),
        ).toUi(emptyList(), today)

        assertThat(ui.headline).isEqualTo("Antecipar o treino para hoje?")
        assertThat(ui.body)
            .contains("dia de origem vira descanso")
            .contains("treino não realizado")
            .doesNotContain("motor")
        assertThat(ui.requestNote).contains("antecipar").contains("hoje").contains("mesmo tempo")
        assertThat(ui.anticipatesToday).isTrue()
    }

    @Test
    fun `future moves do not flag anticipation`() {
        val ui = suggestion(
            trigger = ReplanTrigger.USER_REQUEST,
            causes = listOf(ReplanCause.DAY_MOVED),
            intent = ReplanIntent(
                sessionMove = com.meucoach.core.domain.replan.SessionMove(
                    fromDate = LocalDate.of(2026, 11, 4),
                    toDate = LocalDate.of(2026, 11, 3),
                    targetMinutes = 40,
                ),
            ),
        ).toUi(emptyList(), LocalDate.of(2026, 11, 4))

        assertThat(ui.anticipatesToday).isFalse()
    }

    private fun suggestion(trigger: ReplanTrigger, causes: List<ReplanCause>, intent: ReplanIntent = ReplanIntent()) =
        ReplanSuggestion(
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
            intent = intent,
        )
}
