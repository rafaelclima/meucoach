package com.meucoach.app.ui.today

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.DataConfidence
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * UX-HOJE-11: resumo separado com `McDivider` + overline "RESUMO DA SEMANA", preview
 * truncado em fim de frase/palavra (nunca "sema…") e "Ver resumo completo"/"Ver menos" que
 * expande sem perder o contexto.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayPlanRationaleTest {
    @get:Rule
    val compose = createComposeRule()

    private val longRationale =
        "Semana com 3 treinos e progressão leve de volume. A sessão longa consolida a base " +
            "aeróbica da semana anterior. Sem treino forte até a prontidão voltar a subir."

    private fun planWithRationale(date: LocalDate, rationale: String) = WeeklyPlan(
        weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
        sessions = listOf(
            PlannedSession(
                date = date,
                type = WorkoutType.EASY,
                title = "Fácil e conversável",
                durationMin = 40,
                rationale = "Base.",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
            ),
        ),
        weeklyMinutes = 40,
        longRunMinutes = null,
        qualityCount = 0,
        rationale = rationale,
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
    )

    @Test
    fun `resumo tem divisoria e rotulo RESUMO DA SEMANA`() {
        val today = LocalDate.of(2026, 11, 4)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithRationale(today, longRationale)),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("plan-rationale-divider"))
        compose.onNodeWithTag("plan-rationale-divider").assertIsDisplayed()
        list.performScrollToNode(hasText("RESUMO DA SEMANA"))
        compose.onNodeWithText("RESUMO DA SEMANA").assertIsDisplayed()
    }

    @Test
    fun `preview colapsado termina em palavra ou frase completa`() {
        val today = LocalDate.of(2026, 11, 4)
        val expected = truncatePlanRationalePreview(longRationale)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithRationale(today, longRationale)),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("plan-rationale"))
        compose.onNodeWithTag("plan-rationale").assertTextEquals(expected)
        // O preview é prefixo do original cortado em fronteira: nunca "sema…".
        assertThatWordBoundary(longRationale, expected)
        compose.onAllNodesWithText(longRationale).assertCountEquals(0)
    }

    @Test
    fun `ver mais expande sem perder contexto e ver menos volta`() {
        val today = LocalDate.of(2026, 11, 4)
        val expected = truncatePlanRationalePreview(longRationale)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithRationale(today, longRationale)),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Ver resumo completo"))
        compose.onNodeWithText("Ver resumo completo").performClick()
        list.performScrollToNode(hasTestTag("plan-rationale"))
        compose.onNodeWithTag("plan-rationale").assertTextEquals(longRationale)
        compose.onNodeWithText("Ver menos").assertIsDisplayed()
        // Contexto preservado: a linha de treino continua na tela.
        list.performScrollToNode(hasText("Fácil e conversável"))
        compose.onNodeWithText("Fácil e conversável").assertIsDisplayed()

        list.performScrollToNode(hasText("Ver menos"))
        compose.onNodeWithText("Ver menos").performClick()
        list.performScrollToNode(hasTestTag("plan-rationale"))
        compose.onNodeWithTag("plan-rationale").assertTextEquals(expected)
        compose.onNodeWithText("Ver resumo completo").assertIsDisplayed()
    }

    @Test
    fun `resumo curto mostra tudo sem toggle mas com separacao`() {
        val today = LocalDate.of(2026, 11, 4)
        val short = "Semana leve."
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithRationale(today, short)),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("plan-rationale"))
        compose.onNodeWithTag("plan-rationale").assertTextEquals(short)
        compose.onNodeWithText("RESUMO DA SEMANA").assertIsDisplayed()
        compose.onNodeWithTag("plan-rationale-divider").assertExists()
        compose.onAllNodesWithText("Ver resumo completo").let {
            org.assertj.core.api.Assertions.assertThat(it.fetchSemanticsNodes().size).isEqualTo(0)
        }
        compose.onAllNodesWithText("Ver menos").let {
            org.assertj.core.api.Assertions.assertThat(it.fetchSemanticsNodes().size).isEqualTo(0)
        }
    }

    private fun assertThatWordBoundary(full: String, preview: String) {
        if (preview == full.trim()) return
        org.assertj.core.api.Assertions.assertThat(full.startsWith(preview)).isTrue()
        val next = full[preview.length]
        org.assertj.core.api.Assertions.assertThat(
            next == ' ' || next == '.' || next == '!' || next == '?' || next == '…',
        ).isTrue()
    }
}
