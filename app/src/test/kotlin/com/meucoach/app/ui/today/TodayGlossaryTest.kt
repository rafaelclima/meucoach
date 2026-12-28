package com.meucoach.app.ui.today

import androidx.compose.ui.test.assertAny
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.meucoach.app.ui.replan.ReplanUiState
import com.meucoach.app.ui.replan.toUi
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.QualityKind
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.replan.PlanningProfileSnapshot
import com.meucoach.core.domain.replan.ReplanCause
import com.meucoach.core.domain.replan.ReplanSuggestion
import com.meucoach.core.domain.replan.ReplanTrigger
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Experience
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * UX-HOJE-09: glossário único em pt-BR — status “Ajustado”/“Feito”,
 * sublinha “Era …”, ações “Ajustar”/“Replanejar semana”, link
 * “Ver caminho até a prova” e cópia sem jargão interno.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayGlossaryTest {
    @get:Rule
    val compose = createComposeRule()

    private val monday = LocalDate.of(2026, 11, 2)
    private val tuesday = monday.plusDays(1)
    private val today = monday.plusDays(2)
    private val friday = monday.plusDays(4)

    @Test
    fun `done adjusted sessions read Feito with an Era subline`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(
                            plan = plan(),
                            weekPrescriptions = mapOf(tuesday to adjusted(tuesday)),
                        ),
                        workout = demoTodayUiState(today).workout.copy(
                            prescription = adjusted(today),
                        ),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("PLANO DA SEMANA"))
        list.performScrollToNode(hasTestTag("plan-week-toggle"))
        compose.onNodeWithTag("plan-week-toggle").performClick()
        // A11Y-4: a linha expandida sem ações é nó mesclado; "Era …" e o status
        // são filhos na árvore não mesclada.
        compose.onNodeWithTag("plan-session-adjusted-$tuesday", useUnmergedTree = true)
            .assertTextEquals("Era Intervalado · 40 min")
        compose.onNodeWithTag("plan-session-status-$tuesday", useUnmergedTree = true).onChildren()
            .assertAny(hasTextExactly("Feito"))
        compose.onNodeWithText("Ajustado de", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Feito · ajustado").assertDoesNotExist()
    }

    @Test
    fun `adjusted status reads Ajustado without hoje`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(
                            plan = plan(),
                        ),
                        workout = demoTodayUiState(today).workout.copy(
                            prescription = adjusted(today),
                        ),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        // Header pill + workout status, and nothing else, read exactly "Ajustado".
        // (Um de cada vez na viewport: a LazyColumn dispõe o hero fora da tela.)
        list.performScrollToNode(hasTestTag("prescription-adjusted"))
        compose.onNodeWithTag("prescription-adjusted").assertIsDisplayed()
        compose.onNodeWithText("Ajustado").assertIsDisplayed()
        list.performScrollToNode(hasText("PLANO DA SEMANA"))
        compose.onAllNodesWithText("Ajustado", substring = false).assertCountEquals(1)
        compose.onNodeWithText("Ajustado hoje").assertDoesNotExist()
    }

    @Test
    fun `week action and cycle links follow the glossary`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(
                            plan = plan(),
                            cycleOverview = CycleOverviewFixtures.overview(),
                        ),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("plan-more-actions"))
        compose.onNodeWithTag("plan-more-actions").performClick()
        list.performScrollToNode(hasText("Replanejar semana"))
        compose.onNodeWithTag("plan-replan").assertIsDisplayed()
        compose.onNodeWithText("Replanejar minha semana").assertDoesNotExist()
        list.performScrollToNode(hasTestTag("cycle-summary"))
        compose.onNodeWithTag("cycle-summary-open")
            .assertTextEquals("Ver caminho até a prova")
        compose.onNodeWithText("Ver caminho", substring = false).assertDoesNotExist()
        compose.onNodeWithText("BUILD", substring = true).assertDoesNotExist()
        compose.onNodeWithText("motor", substring = true).assertDoesNotExist()
    }

    @Test
    fun `engine upgrade suggestion names the plan not the motor`() {
        val suggestion = ReplanSuggestion(
            weekStart = monday,
            trigger = ReplanTrigger.ENGINE_UPGRADE,
            causes = listOf(ReplanCause.ENGINE_UPGRADE),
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
        ).toUi(emptyList())
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(plan = demoTodayUiState(today).plan.copy(plan = plan())),
                    replan = ReplanUiState(suggestion = suggestion),
                    onReplanAccept = {},
                    onReplanDecline = {},
                    onReplanSuppress = {},
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("AJUSTE DA SEMANA"))
        // UX-HOJE-11: o card do plano cresceu (divisor + "RESUMO DA SEMANA"), então o corpo
        // da sugestão precisa do próprio scroll antes de afirmar visibilidade.
        list.performScrollToNode(hasText("O plano foi atualizado", substring = true))
        compose.onNodeWithText("O plano foi atualizado", substring = true).assertIsDisplayed()
        compose.onNodeWithText("motor", substring = true).assertDoesNotExist()
    }

    private fun plan() = WeeklyPlan(
        weekStart = monday,
        sessions = listOf(
            PlannedSession(
                date = tuesday,
                type = WorkoutType.QUALITY,
                title = "Intervalado",
                durationMin = 40,
                rationale = "Estímulo.",
                ruleIds = listOf("R-PER-04"),
                evidenceIds = listOf("EV-DANIELS-2014"),
                status = SessionStatus.DONE,
                qualityKind = QualityKind.INTERVALS,
                completionEvidence = CompletionEvidence.ACTIVITY,
                activityId = "activity-1",
            ),
            PlannedSession(
                date = friday,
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

    private fun adjusted(date: LocalDate) = DailyPrescription(
        date = date,
        plannedSessionId = "week-$date",
        plannedType = WorkoutType.QUALITY,
        plannedTitle = "Intervalado",
        plannedDurationMin = 40,
        prescribedType = WorkoutType.EASY,
        title = "Fácil e conversável",
        prescribedDurationMin = 28,
        targets = PrescriptionTargets(zone = "Z2", rpe = 4, primary = TargetKind.RPE),
        adjustment = PrescriptionAdjustment.DOWNGRADE,
        rationale = "Planejado: Intervalado (40 min).",
        ruleIds = listOf("R-PER-04"),
        evidenceIds = listOf("EV-DANIELS-2014"),
        confidence = DataConfidence.MEDIUM,
        engineVersion = "daily-prescription-v6",
        inputsHash = "inputs-hash",
    )
}
