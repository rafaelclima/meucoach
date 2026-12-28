package com.meucoach.app.ui.today

import androidx.compose.ui.test.assertIsDisplayed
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
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.replan.ReplanCause
import com.meucoach.core.domain.replan.ReplanTrigger
import com.meucoach.core.model.DataConfidence
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * UX-HOJE-08 (D5 = A + C): versões internas (v1, v1 → v2) saem do scroll
 * principal; a auditoria (versão + rule IDs/evidence IDs) fica no sheet.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayPlanVersionAuditTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 11, 4)
    private val future = today.plusDays(2)

    @Test
    fun `main content exposes no internal plan versions`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
                    replan = ReplanUiState(
                        planVersion = 2,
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
        list.performScrollToNode(hasText("PLANO DA SEMANA"))
        compose.onNodeWithTag("plan-version").assertDoesNotExist()
        compose.onNodeWithTag("replan-version").assertDoesNotExist()
        list.performScrollToNode(hasText("AJUSTE DA SEMANA"))
        compose.onNodeWithText("v1 → v2").assertDoesNotExist()
        compose.onNodeWithText("Plano v1 → v2").assertDoesNotExist()
        compose.onNodeWithText("v2").assertDoesNotExist()
    }

    @Test
    fun `plan details sheet carries the version with rule and evidence ids`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
                    replan = ReplanUiState(planVersion = 2),
                    onReplanRequest = {},
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Por que este plano?"))
        compose.onNodeWithTag("plan-explanation-link").performClick()
        compose.onNodeWithTag("plan-details-version").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Plano atual · versão 2").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("R-PLAN-02", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("EV-DANIELS-2014", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `revision sheet shows Nova versao with audit versions instead of a version title`() {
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
