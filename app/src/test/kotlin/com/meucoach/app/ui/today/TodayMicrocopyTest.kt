package com.meucoach.app.ui.today

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.meucoach.app.ui.replan.ReplanSuggestionUi
import com.meucoach.app.ui.replan.ReplanUiState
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
import com.meucoach.core.domain.replan.ReplanCause
import com.meucoach.core.domain.replan.ReplanTrigger
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DataConfidence
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * UX-HOJE-19: microcopy sem jargão interno na aba Hoje.
 *
 * Regressão: "motor do plano", "Ajustado de …", "Confiança média na
 * sugestão" (órfã), "Não sugerir hoje" e "Check-in feito hoje" nunca
 * aparecem; no lugar valem "O plano foi atualizado", "Era …", badge com
 * dono ("Ajuste · …"), "Não mostrar este ajuste hoje" e "Check-in de hoje".
 * Passa no HEAD sem mudança de produção (não reproduzido, PRD §1.1).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayMicrocopyTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 11, 4)
    private val monday = today.minusDays(today.dayOfWeek.value - 1L)
    private val tuesday = monday.plusDays(1)

    @Test
    fun `legacy jargon never appears on the today tab`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        readiness = demoTodayUiState(today).readiness.copy(
                            hasCheckedIn = true,
                        ),
                        plan = demoTodayUiState(today).plan.copy(
                            plan = planWithDoneAdjusted(),
                            weekPrescriptions = mapOf(tuesday to adjustedPrescription(tuesday)),
                        ),
                        workout = demoTodayUiState(today).workout.copy(
                            prescription = adjustedPrescription(tuesday),
                        ),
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
                            changes = emptyList(),
                            confidence = DataConfidence.MEDIUM,
                        ),
                    ),
                    onReplanAccept = {},
                    onReplanDecline = {},
                    onReplanSuppress = {},
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("AJUSTE DA SEMANA"))
        compose.onNodeWithText("Ajuste · confiança média").assertExists()
        list.performScrollToNode(hasText("PLANO DA SEMANA"))
        list.performScrollToNode(hasTestTag("plan-week-toggle"))
        compose.onNodeWithTag("plan-week-toggle").performClick()
        compose.onNodeWithTag("plan-session-adjusted-$tuesday", useUnmergedTree = true)
            .assertTextEquals("Era Intervalado · 40 min")
        list.performScrollToNode(hasText("Sono, fadiga, dor e estresse registrados."))
        compose.onNodeWithText("Check-in de hoje").assertExists()
        // …e o jargão interno ausente.
        compose.onNodeWithText("motor", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Ajustado de", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Feito · ajustado").assertDoesNotExist()
        compose.onNodeWithText("Não sugerir hoje").assertDoesNotExist()
        compose.onNodeWithText("Confiança média na sugestão").assertDoesNotExist()
        compose.onNodeWithText("Replanejar minha semana").assertDoesNotExist()
        compose.onNodeWithText("Check-in feito hoje").assertDoesNotExist()
    }

    @Test
    fun `confidence carries an owner instead of an orphan caption`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithDoneAdjusted()),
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
                            changes = emptyList(),
                            confidence = DataConfidence.MEDIUM,
                        ),
                    ),
                    onReplanAccept = {},
                    onReplanDecline = {},
                    onReplanSuppress = {},
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Ajuste · confiança média"))
        compose.onNodeWithText("Ajuste · confiança média").assertExists()
        compose.onNodeWithText("Confiança média na sugestão").assertDoesNotExist()
    }

    private fun adjustedPrescription(date: LocalDate) = DailyPrescription(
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

    private fun planWithDoneAdjusted() = WeeklyPlan(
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
        ),
        weeklyMinutes = 40,
        longRunMinutes = null,
        qualityCount = 0,
        rationale = "Semana original.",
        confidence = DataConfidence.LOW,
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-SEILER-2010"),
    )
}
