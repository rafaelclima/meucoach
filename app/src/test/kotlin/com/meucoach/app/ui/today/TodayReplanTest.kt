package com.meucoach.app.ui.today

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.meucoach.app.application.ReplanChangeKind
import com.meucoach.app.ui.replan.ReplanChangeUi
import com.meucoach.app.ui.replan.ReplanSuggestionUi
import com.meucoach.app.ui.replan.ReplanUiState
import com.meucoach.app.ui.replan.ReplanVersionChangeUi
import com.meucoach.app.ui.replan.shortLabel
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.HeartRateTarget
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.replan.ReplanCause
import com.meucoach.core.domain.replan.ReplanTrigger
import com.meucoach.core.model.DataConfidence
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayReplanTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 11, 4)
    private val future = today.plusDays(2)

    @Test
    fun `asks to replan the week without exposing internal versions`() {
        var requested = false
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
                    replan = ReplanUiState(planVersion = 2),
                    onReplanRequest = { requested = true },
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("PLANO DA SEMANA"))
        compose.onNodeWithTag("plan-version").assertDoesNotExist()
        compose.onNodeWithText("v2").assertDoesNotExist()
        list.performScrollToNode(hasTestTag("plan-more-actions"))
        compose.onNodeWithTag("plan-more-actions").performClick()
        list.performScrollToNode(hasText("Replanejar semana"))
        compose.onNodeWithTag("plan-replan").performClick()

        assertThat(requested).isTrue()
    }

    @Test
    fun `replan link states that nothing changes without confirmation`() {
        var requested = false
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
                    onReplanRequest = { requested = true },
                )
            }
        }

        // UX-HOJE-15: gerar (Replanejar) × aplicar (Ajustar) com descrição clara.
        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("plan-more-actions"))
        compose.onNodeWithTag("plan-more-actions").performClick()
        list.performScrollToNode(hasText("Replanejar semana"))
        compose.onNodeWithTag("plan-replan-note")
            .assertTextEquals("Gera uma sugestão; aplicar é opcional.")
        compose.onNodeWithTag("plan-replan").performClick()

        assertThat(requested).isTrue()
    }

    @Test
    fun `shows what changed in the latest revision`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
                    replan = ReplanUiState(
                        planVersion = 2,
                        lastChange = ReplanVersionChangeUi(
                            fromVersion = 1,
                            toVersion = 2,
                            reason = "Revisão pedida por você.",
                            changes = listOf(modifiedChange()),
                        ),
                    ),
                    onReplanRequest = {},
                    onReplanAccept = {},
                    onReplanDecline = {},
                    onReplanSuppress = {},
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("plan-more-actions"))
        compose.onNodeWithTag("plan-more-actions").performClick()
        list.performScrollToNode(hasText("Ver o que mudou"))
        compose.onNodeWithTag("plan-changes").performClick()

        compose.onNodeWithTag("replan-changes-sheet").assertIsDisplayed()
        compose.onNodeWithText("Plano v1 → v2").assertDoesNotExist()
        compose.onNodeWithText("Nova versão").assertIsDisplayed()
        compose.onNodeWithTag("replan-changes-version").assertIsDisplayed()
        compose.onNodeWithText("Versão 1 → 2").assertIsDisplayed()
        compose.onNodeWithText("Tempo · 30 min → Fácil e conversável · 30 min").assertIsDisplayed()
    }

    @Test
    fun `shows the target change when session labels are identical`() {
        val targetChange = ReplanChangeUi(
            date = future,
            kind = ReplanChangeKind.MODIFIED,
            kindLabel = "Muda",
            previousLabel = "Fácil e conversável · 40 min",
            nextLabel = "Fácil e conversável · 40 min",
            previousTargetLabel = "FC 140–154 bpm",
            nextTargetLabel = "FC 137–151 bpm",
        )
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
                    replan = ReplanUiState(
                        planVersion = 3,
                        lastChange = ReplanVersionChangeUi(
                            fromVersion = 2,
                            toVersion = 3,
                            reason = "Seu perfil de planejamento mudou.",
                            changes = listOf(targetChange),
                        ),
                    ),
                    onReplanRequest = {},
                    onReplanAccept = {},
                    onReplanDecline = {},
                    onReplanSuppress = {},
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("plan-more-actions"))
        compose.onNodeWithTag("plan-more-actions").performClick()
        list.performScrollToNode(hasText("Ver o que mudou"))
        compose.onNodeWithTag("plan-changes").performClick()

        compose.onNodeWithTag("replan-changes-sheet").assertIsDisplayed()
        compose.onNodeWithText("Fácil e conversável · 40 min").assertIsDisplayed()
        compose.onNodeWithText("Fácil e conversável · 40 min → Fácil e conversável · 40 min")
            .assertDoesNotExist()
        compose.onNodeWithText("FC 140–154 bpm → FC 137–151 bpm").assertIsDisplayed()
    }

    @Test
    fun `formats the leading heart-rate target for the diff`() {
        val targets = PrescriptionTargets(
            heartRate = HeartRateTarget(minBpm = 140, maxBpm = 154),
            zone = "Z2",
            primary = TargetKind.HEART_RATE,
        )

        assertThat(targets.shortLabel()).isEqualTo("FC 140–154 bpm")
    }

    @Test
    fun `suppressing requires the overflow menu and a confirmation`() {
        var suppressed = false
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
                    replan = ReplanUiState(
                        planVersion = 1,
                        suggestion = ReplanSuggestionUi(
                            versionFrom = 1,
                            versionTo = 2,
                            trigger = ReplanTrigger.MISSED_SESSIONS,
                            causes = listOf(ReplanCause.MISSED_SESSIONS),
                            headline = "Dá para ajustar o resto da semana",
                            body = "2 treinos desta semana não aconteceram.",
                            changes = listOf(modifiedChange()),
                            confidence = DataConfidence.MEDIUM,
                        ),
                    ),
                    onReplanAccept = {},
                    onReplanDecline = {},
                    onReplanSuppress = { suppressed = true },
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("AJUSTE DA SEMANA"))
        // Uma primária + uma secundária visíveis; a supressão saiu do card.
        compose.onNodeWithText("Não sugerir hoje").assertDoesNotExist()
        list.performScrollToNode(hasText("Ajuste · confiança média"))
        compose.onNodeWithText("Ajuste · confiança média", substring = false).assertIsDisplayed()
        compose.onNodeWithTag("replan-suppress").performScrollTo().performClick()
        compose.onNodeWithText("Não mostrar este ajuste hoje").performClick()

        compose.onNodeWithTag("replan-suppress-dialog").assertIsDisplayed()
        compose.onNodeWithTag("replan-suppress-confirm").performClick()

        assertThat(suppressed).isTrue()
        compose.onNodeWithTag("replan-suppress-dialog").assertDoesNotExist()
    }

    @Test
    fun `plan card exposes a persistent cancel for an anticipation`() {
        var cancelled = false
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
                    replan = ReplanUiState(
                        planVersion = 2,
                        canCancelAnticipation = true,
                    ),
                    onReplanCancelAnticipation = { cancelled = true },
                )
            }
        }

        compose.onNodeWithTag("today-list")
            .performScrollToNode(hasText("Cancelar antecipação"))
        compose.onNodeWithTag("plan-cancel-anticipation").performClick()

        assertThat(cancelled).isTrue()
    }

    @Test
    fun `cancels an anticipation from the message card`() {
        var cancelled = false
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
                    replan = ReplanUiState(
                        planVersion = 2,
                        message = "Treino antecipado para hoje. O dia de origem virou descanso.",
                        canCancelAnticipation = true,
                    ),
                    onReplanConsumeMessage = {},
                    onReplanCancelAnticipation = { cancelled = true },
                )
            }
        }

        compose.onNodeWithTag("today-list")
            .performScrollToNode(hasText("Treino antecipado para hoje. O dia de origem virou descanso."))
        compose.onNodeWithTag("replan-message-card").assertIsDisplayed()
        compose.onNodeWithTag("replan-cancel-anticipation").performScrollTo().performClick()

        assertThat(cancelled).isTrue()
    }

    @Test
    fun `suppressing can be cancelled without side effects`() {
        var suppressed = false
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
                    replan = ReplanUiState(
                        planVersion = 1,
                        suggestion = ReplanSuggestionUi(
                            versionFrom = 1,
                            versionTo = 2,
                            trigger = ReplanTrigger.MISSED_SESSIONS,
                            causes = listOf(ReplanCause.MISSED_SESSIONS),
                            headline = "Dá para ajustar o resto da semana",
                            body = "2 treinos desta semana não aconteceram.",
                            changes = listOf(modifiedChange()),
                            confidence = DataConfidence.MEDIUM,
                        ),
                    ),
                    onReplanAccept = {},
                    onReplanDecline = {},
                    onReplanSuppress = { suppressed = true },
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("AJUSTE DA SEMANA"))
        compose.onNodeWithTag("replan-suppress").performScrollTo().performClick()
        compose.onNodeWithText("Não mostrar este ajuste hoje").performClick()
        compose.onNodeWithTag("replan-suppress-dialog").assertIsDisplayed()
        compose.onNodeWithTag("replan-suppress-cancel").performClick()

        assertThat(suppressed).isFalse()
        compose.onNodeWithTag("replan-suppress-dialog").assertDoesNotExist()
    }

    @Test
    fun `anticipation copy does not claim today is unchanged`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
                    replan = ReplanUiState(
                        planVersion = 1,
                        suggestion = ReplanSuggestionUi(
                            versionFrom = 1,
                            versionTo = 2,
                            trigger = ReplanTrigger.USER_REQUEST,
                            causes = listOf(ReplanCause.DAY_MOVED),
                            headline = "Antecipar o treino para hoje?",
                            body = "O treino vai para hoje com o mesmo tempo. O dia de origem vira descanso; " +
                                "se você não fizer hoje, hoje conta como treino não realizado.",
                            changes = listOf(modifiedChange()),
                            confidence = DataConfidence.MEDIUM,
                            anticipatesToday = true,
                        ),
                    ),
                )
            }
        }

        compose.onNodeWithTag("today-list").performScrollToNode(hasText("AJUSTE DA SEMANA"))
        compose.onNodeWithTag("today-list")
            .performScrollToNode(hasText("O dia de origem vira descanso. Sessões já feitas ficam intactas."))
        compose.onNodeWithText("O dia de origem vira descanso. Sessões já feitas ficam intactas.")
            .assertIsDisplayed()
        compose.onNodeWithText(
            "O treino de hoje não muda. Sessões já feitas também ficam intactas.",
        ).assertDoesNotExist()
    }

    @Test
    fun `offers accept decline and suppress for a suggestion`() {
        var accepted = false
        var declined = false
        var suppressed = false
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
                    replan = ReplanUiState(
                        planVersion = 1,
                        suggestion = ReplanSuggestionUi(
                            versionFrom = 1,
                            versionTo = 2,
                            trigger = ReplanTrigger.MISSED_SESSIONS,
                            causes = listOf(ReplanCause.MISSED_SESSIONS),
                            headline = "Dá para ajustar o resto da semana",
                            body = "2 treinos desta semana não aconteceram.",
                            changes = listOf(modifiedChange()),
                            confidence = DataConfidence.MEDIUM,
                        ),
                    ),
                    onReplanAccept = { accepted = true },
                    onReplanDecline = { declined = true },
                    onReplanSuppress = { suppressed = true },
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("AJUSTE DA SEMANA"))
        compose.onNodeWithTag("replan-card").assertIsDisplayed()
        compose.onNodeWithTag("replan-accept").performScrollTo().performClick()
        compose.onNodeWithTag("replan-decline").performScrollTo().performClick()
        compose.onNodeWithTag("replan-suppress").performScrollTo().performClick()
        compose.onNodeWithText("Não mostrar este ajuste hoje").performClick()
        compose.onNodeWithTag("replan-suppress-confirm").performClick()

        assertThat(accepted).isTrue()
        assertThat(declined).isTrue()
        assertThat(suppressed).isTrue()
    }

    private fun modifiedChange() = ReplanChangeUi(
        date = future,
        kind = ReplanChangeKind.MODIFIED,
        kindLabel = "Muda",
        previousLabel = "Tempo · 30 min",
        nextLabel = "Fácil e conversável · 30 min",
    )

    private fun planWithFuture() = WeeklyPlan(
        weekStart = today.minusDays(today.dayOfWeek.value - 1L),
        sessions = listOf(
            PlannedSession(
                date = today,
                type = WorkoutType.EASY,
                title = "Fácil e conversável",
                durationMin = 40,
                rationale = "Base.",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
            ),
            PlannedSession(
                date = future,
                type = WorkoutType.QUALITY,
                title = "Tempo",
                durationMin = 30,
                rationale = "Qualidade.",
                ruleIds = listOf("R-PLAN-02"),
                evidenceIds = listOf("EV-DANIELS-2014"),
            ),
        ),
        weeklyMinutes = 70,
        longRunMinutes = null,
        qualityCount = 1,
        rationale = "Semana original.",
        confidence = DataConfidence.LOW,
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-DANIELS-2014"),
    )
}
