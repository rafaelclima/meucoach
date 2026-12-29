package com.meucoach.app.ui.today

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.application.ActivitySuggestionUi
import com.meucoach.app.application.todayState
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.feedback.WorkoutFeedback
import com.meucoach.core.domain.feedback.WorkoutFeedbackReason
import com.meucoach.core.domain.feedback.WorkoutStars
import com.meucoach.core.domain.load.LoadDataState
import com.meucoach.core.domain.load.LoadMetric
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.QualityBlockReason
import com.meucoach.core.domain.prescription.QualityKind
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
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
class TodayPlanTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `shows the weekly plan sessions`() {
        val monday = LocalDate.of(2026, 11, 2)
        val plan = WeeklyPlan(
            weekStart = monday,
            sessions = listOf(
                PlannedSession(
                    date = monday,
                    type = WorkoutType.EASY,
                    title = "Fácil e conversável",
                    durationMin = 40,
                    rationale = "Base.",
                    ruleIds = listOf("R-ZONE-01"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                ),
                PlannedSession(
                    date = monday.plusDays(5),
                    type = WorkoutType.LONG,
                    title = "Longão",
                    durationMin = 51,
                    rationale = "Longo.",
                    ruleIds = listOf("R-PLAN-03"),
                    evidenceIds = listOf("EV-PFITZINGER-2008"),
                ),
            ),
            weeklyMinutes = 91,
            longRunMinutes = 51,
            qualityCount = 0,
            rationale = "Sem progressão até existir histórico.",
            confidence = DataConfidence.MEDIUM,
            ruleIds = listOf("R-PLAN-03"),
            evidenceIds = listOf("EV-PFITZINGER-2008"),
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(monday).copy(plan = demoTodayUiState(monday).plan.copy(plan = plan)),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("PLANO DA SEMANA"))
        compose.onNodeWithText("PLANO DA SEMANA").assertIsDisplayed()
        list.performScrollToNode(hasText("Fácil e conversável"))
        compose.onNodeWithText("Fácil e conversável").assertIsDisplayed()
        list.performScrollToNode(hasText("Longão"))
        compose.onAllNodesWithText("Longão").assertCountEquals(1)
        compose.onAllNodesWithText("Longão")[0].assertIsDisplayed()
        list.performScrollToNode(hasText("Sem progressão até existir histórico."))
        compose.onNodeWithText("Sem progressão até existir histórico.").assertIsDisplayed()
    }

    @Test
    fun `marks future quality as conditional and explains a partial first week`() {
        val monday = LocalDate.of(2026, 11, 2)
        val tuesday = monday.plusDays(1)
        val thursday = monday.plusDays(3)
        val plan = WeeklyPlan(
            weekStart = monday,
            sessions = listOf(
                PlannedSession(
                    date = tuesday,
                    type = WorkoutType.EASY,
                    title = "Fácil e conversável",
                    durationMin = 40,
                    rationale = "Base.",
                    ruleIds = listOf("R-ZONE-01"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                ),
                PlannedSession(
                    date = thursday,
                    type = WorkoutType.QUALITY,
                    title = "Ritmo forte",
                    durationMin = 40,
                    rationale = "Estímulo.",
                    ruleIds = listOf("R-PER-04"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                ),
            ),
            weeklyMinutes = 80,
            longRunMinutes = null,
            qualityCount = 1,
            rationale = "Primeira semana.",
            confidence = DataConfidence.MEDIUM,
            ruleIds = listOf("R-ZONE-01"),
            evidenceIds = listOf("EV-SEILER-2010"),
            createdOn = tuesday,
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(tuesday).copy(plan = demoTodayUiState(tuesday).plan.copy(plan = plan)),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Ver semana"))
        compose.onNodeWithTag("plan-week-toggle").performClick()
        list.performScrollToNode(hasText("Sua primeira semana começa hoje; a próxima já vem completa."))
        compose.onNodeWithText("Sua primeira semana começa hoje; a próxima já vem completa.")
            .assertIsDisplayed()
        list.performScrollToNode(hasText("Condicionado ao check-in"))
        compose.onNodeWithText("Condicionado ao check-in").assertIsDisplayed()
    }

    @Test
    fun `shows the next week preview as an intent`() {
        val monday = LocalDate.of(2026, 11, 2)
        val nextMonday = monday.plusWeeks(1)
        val nextPlan = WeeklyPlan(
            weekStart = nextMonday,
            sessions = listOf(
                PlannedSession(
                    date = nextMonday,
                    type = WorkoutType.QUALITY,
                    title = "Ritmo forte",
                    durationMin = 40,
                    rationale = "Estímulo.",
                    ruleIds = listOf("R-PER-04"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                ),
            ),
            weeklyMinutes = 40,
            longRunMinutes = null,
            qualityCount = 1,
            rationale = "Prévia.",
            confidence = DataConfidence.MEDIUM,
            ruleIds = listOf("R-ZONE-01"),
            evidenceIds = listOf("EV-SEILER-2010"),
            createdOn = monday.plusDays(6),
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(monday.plusDays(6)).copy(
                        plan = demoTodayUiState(monday.plusDays(6)).plan.copy(nextWeekPlan = nextPlan),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        // W6-3: recolhida por padrão, só a linha aparece — o card completo não.
        list.performScrollToNode(hasText("Prévia pronta"))
        compose.onNodeWithTag("today-next-week-preview-line").assertIsDisplayed()
        compose.onNodeWithText("Prévia pronta").assertIsDisplayed()
        compose.onNodeWithText("1 dias, 40 min no total.").assertIsDisplayed()
        compose.onNodeWithTag("next-week-preview").assertDoesNotExist()
        compose.onNodeWithTag("next-week-preview-note").assertDoesNotExist()
        compose.onNodeWithText("PRÓXIMA SEMANA").assertDoesNotExist()
        compose.onNodeWithTag("today-next-week-preview-line").performClick()
        compose.onNodeWithTag("today-next-week-preview-line").assertDoesNotExist()
        compose.onNodeWithText("PRÓXIMA SEMANA").assertIsDisplayed()
        compose.onNodeWithText("Prévia").assertIsDisplayed()
        // O card expandido não é clicável: os textos internos ficam na árvore
        // mesclada e quem recolhe é o botão textual explícito.
        compose.onNodeWithTag("next-week-preview-note").assertExists()
        compose.onNodeWithText("Treino forte · condicionado ao check-in").assertExists()
        list.performScrollToNode(hasTestTag("today-next-week-preview-collapse"))
        compose.onNodeWithTag("today-next-week-preview-collapse").performClick()
        compose.onNodeWithTag("today-next-week-preview-line").assertIsDisplayed()
        compose.onNodeWithTag("next-week-preview").assertDoesNotExist()
    }

    @Test
    fun `hides the next week preview line when there is no preview`() {
        val sunday = LocalDate.of(2026, 11, 2).plusDays(6)

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(sunday),
                )
            }
        }

        compose.onNodeWithTag("today-next-week-preview-line").assertDoesNotExist()
        compose.onNodeWithTag("next-week-preview").assertDoesNotExist()
        compose.onNodeWithText("Prévia pronta").assertDoesNotExist()
    }

    @Test
    fun `plan row shows the adjusted prescription instead of the original quality`() {
        val today = LocalDate.of(2026, 11, 4)
        val weekStart = LocalDate.of(2026, 11, 2)
        val tuesday = weekStart.plusDays(1)
        val plan = WeeklyPlan(
            weekStart = weekStart,
            sessions = listOf(
                PlannedSession(
                    date = tuesday,
                    type = WorkoutType.QUALITY,
                    title = "Intervalado",
                    durationMin = 40,
                    rationale = "5 × 3 min em ritmo de intervalado.",
                    ruleIds = listOf("R-PER-04"),
                    evidenceIds = listOf("EV-DANIELS-2014"),
                    status = SessionStatus.DONE,
                    qualityKind = QualityKind.INTERVALS,
                    completionEvidence = com.meucoach.core.model.CompletionEvidence.ACTIVITY,
                    activityId = "activity-1",
                ),
            ),
            weeklyMinutes = 40,
            longRunMinutes = null,
            qualityCount = 1,
            rationale = "Plano da semana.",
            confidence = DataConfidence.MEDIUM,
            ruleIds = listOf("R-PER-04"),
            evidenceIds = listOf("EV-DANIELS-2014"),
        )
        val adjusted = DailyPrescription(
            date = tuesday,
            plannedSessionId = "$weekStart-$tuesday",
            plannedType = WorkoutType.QUALITY,
            plannedTitle = "Intervalado",
            plannedDurationMin = 40,
            prescribedType = WorkoutType.EASY,
            title = "Hoje é fácil",
            prescribedDurationMin = 28,
            targets = PrescriptionTargets(zone = "Z2", rpe = 4, primary = TargetKind.RPE),
            adjustment = PrescriptionAdjustment.DOWNGRADE,
            rationale = "Planejado: Intervalado (40 min). Hoje: fácil, 28 min. Motivo: prontidão moderada.",
            ruleIds = listOf("R-PER-04", "R-READY-03"),
            evidenceIds = listOf("EV-DANIELS-2014"),
            confidence = DataConfidence.MEDIUM,
            engineVersion = "daily-prescription-v6",
            inputsHash = "inputs-hash",
            qualityBlockReason = QualityBlockReason.LOW_READINESS,
            decisionDetail = "prontidão moderada (score 66)",
            unlockHint = "Recupere até a prontidão ficar verde e confirme no check-in.",
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(
                            plan = plan,
                            weekPrescriptions = mapOf(tuesday to adjusted),
                        ),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("PLANO DA SEMANA"))
        list.performScrollToNode(hasText("Ver semana"))
        compose.onNodeWithTag("plan-week-toggle").performClick()
        compose.onNodeWithText("Hoje é fácil").assertIsDisplayed()
        // A11Y-4: a linha expandida sem ações vira nó mesclado — os filhos só
        // existem na árvore não mesclada.
        compose.onNodeWithTag("plan-session-adjusted-$tuesday", useUnmergedTree = true)
            .assertIsDisplayed()
        compose.onNodeWithTag("plan-session-adjusted-$tuesday", useUnmergedTree = true)
            .assertTextEquals("Era Intervalado · 40 min")
        compose.onNodeWithText("Feito").assertIsDisplayed()
    }

    @Test
    fun `move action carries the session day in its description and the plan title is a heading`() {
        val today = LocalDate.of(2026, 11, 4)
        val thursday = today.plusDays(1)
        val plan = planWith(today).copy(
            sessions = planWith(today).sessions + PlannedSession(
                date = thursday,
                type = WorkoutType.EASY,
                title = "Rodagem",
                durationMin = 30,
                rationale = "Base.",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
            ),
            weeklyMinutes = 70,
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(plan = demoTodayUiState(today).plan.copy(plan = plan)),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("plan-week-range"))
        val headingNode = compose.onNodeWithText("PLANO DA SEMANA").fetchSemanticsNode()
        assertThat(headingNode.config.contains(SemanticsProperties.Heading)).isTrue()
        list.performScrollToNode(hasText("Mudar de dia"))
        compose.onNodeWithContentDescription("Mudar de dia, Qui").assertIsDisplayed()
        compose.onNodeWithTag("plan-move-$thursday").assertIsDisplayed()
    }

    @Test
    fun `expanded done day shows the adherence stars chip and planned days never do`() {
        val monday = LocalDate.of(2026, 11, 2)
        val tuesday = monday.plusDays(1)
        val wednesday = monday.plusDays(2)
        val friday = monday.plusDays(4)
        val feedback = WorkoutFeedback(
            stars = WorkoutStars(4),
            notGradedReason = null,
            dimensions = emptyList(),
            reasons = listOf(WorkoutFeedbackReason.VOLUME_WITHIN_PLAN),
            confidence = DataConfidence.HIGH,
        )
        val plan = WeeklyPlan(
            weekStart = monday,
            sessions = listOf(
                PlannedSession(
                    date = tuesday,
                    type = WorkoutType.EASY,
                    title = "Fácil e conversável",
                    durationMin = 40,
                    rationale = "Base.",
                    ruleIds = listOf("R-ZONE-01"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                    status = SessionStatus.DONE,
                    completionEvidence = com.meucoach.core.model.CompletionEvidence.ACTIVITY,
                    activityId = "activity-1",
                ),
                PlannedSession(
                    date = wednesday,
                    type = WorkoutType.EASY,
                    title = "Rodagem leve",
                    durationMin = 40,
                    rationale = "Base.",
                    ruleIds = listOf("R-ZONE-01"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                ),
                PlannedSession(
                    date = friday,
                    type = WorkoutType.LONG,
                    title = "Longão",
                    durationMin = 60,
                    rationale = "Longo.",
                    ruleIds = listOf("R-PLAN-03"),
                    evidenceIds = listOf("EV-PFITZINGER-2008"),
                ),
            ),
            weeklyMinutes = 140,
            longRunMinutes = 60,
            qualityCount = 0,
            rationale = "Sem progressão até existir histórico.",
            confidence = DataConfidence.MEDIUM,
            ruleIds = listOf("R-ZONE-01"),
            evidenceIds = listOf("EV-SEILER-2010"),
        )
        val demo = demoTodayUiState(wednesday)
        val state = demo.copy(
            plan = demo.plan.copy(
                plan = plan,
                weekGrades = mapOf(tuesday to feedback, friday to feedback),
            ),
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = state,
                )
            }
        }

        // Colapsado: a terça DONE é linha compacta e nunca ganha o chip.
        compose.onNodeWithTag("plan-session-rating-$tuesday", useUnmergedTree = true)
            .assertDoesNotExist()
        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Ver semana"))
        compose.onNodeWithTag("plan-week-toggle").performClick()
        list.performScrollToNode(hasText("Fácil e conversável"))

        // Expandido: o chip aparece na terça DONE e o nó mesclado do dia
        // carrega a nota; a sexta PLANNED nunca ganha chip, mesmo com grade.
        compose.onNodeWithTag("plan-session-rating-$tuesday", useUnmergedTree = true)
            .assertExists()
        compose.onNodeWithTag("plan-session-rating-$friday", useUnmergedTree = true)
            .assertDoesNotExist()
        compose.onNodeWithContentDescription(
            "Ter, Fácil e conversável, 40 min, Feito · verificado, " +
                "Nota de aderência: 4 de 5 estrelas",
        ).assertExists()
    }

    @Test
    fun `plan rows keep durations aligned regardless of status width`() {
        val today = LocalDate.of(2026, 11, 4)
        val weekStart = LocalDate.of(2026, 11, 2)
        val tuesday = weekStart.plusDays(1)
        val friday = weekStart.plusDays(4)
        val sunday = weekStart.plusDays(6)
        val plan = WeeklyPlan(
            weekStart = weekStart,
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
                    completionEvidence = com.meucoach.core.model.CompletionEvidence.ACTIVITY,
                    activityId = "activity-1",
                ),
                PlannedSession(
                    date = friday,
                    type = WorkoutType.EASY,
                    title = "Rodagem",
                    durationMin = 40,
                    rationale = "Base.",
                    ruleIds = listOf("R-ZONE-01"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                    status = SessionStatus.DONE,
                    completionEvidence = com.meucoach.core.model.CompletionEvidence.ACTIVITY,
                    activityId = "activity-2",
                ),
                PlannedSession(
                    date = sunday,
                    type = WorkoutType.LONG,
                    title = "Corrida mais longa",
                    durationMin = 40,
                    rationale = "Longo.",
                    ruleIds = listOf("R-PLAN-03"),
                    evidenceIds = listOf("EV-PFITZINGER-2008"),
                ),
            ),
            weeklyMinutes = 120,
            longRunMinutes = 40,
            qualityCount = 1,
            rationale = "Plano da semana.",
            confidence = DataConfidence.MEDIUM,
            ruleIds = listOf("R-PLAN-03"),
            evidenceIds = listOf("EV-PFITZINGER-2008"),
        )
        val adjusted = DailyPrescription(
            date = tuesday,
            plannedSessionId = "$weekStart-$tuesday",
            plannedType = WorkoutType.QUALITY,
            plannedTitle = "Intervalado",
            plannedDurationMin = 40,
            prescribedType = WorkoutType.EASY,
            title = "Hoje é fácil",
            prescribedDurationMin = 28,
            targets = PrescriptionTargets(zone = "Z2", rpe = 4, primary = TargetKind.RPE),
            adjustment = PrescriptionAdjustment.DOWNGRADE,
            rationale = "Planejado: Intervalado (40 min). Hoje: fácil, 28 min.",
            ruleIds = listOf("R-PER-04", "R-READY-03"),
            evidenceIds = listOf("EV-DANIELS-2014"),
            confidence = DataConfidence.MEDIUM,
            engineVersion = "daily-prescription-v6",
            inputsHash = "inputs-hash",
            qualityBlockReason = QualityBlockReason.LOW_READINESS,
            decisionDetail = "prontidão moderada (score 66)",
            unlockHint = "Recupere até a prontidão ficar verde e confirme no check-in.",
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(
                            plan = plan,
                            weekPrescriptions = mapOf(tuesday to adjusted),
                        ),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("PLANO DA SEMANA"))
        list.performScrollToNode(hasText("Ver semana"))
        compose.onNodeWithTag("plan-week-toggle").performClick()
        // A11Y-4: terça/sexta expandidas sem ações são nós mesclados; a duração
        // de domingo (com "Mudar de dia") segue nó próprio — não mesclada.
        val tuesdayDuration = compose
            .onNodeWithTag("plan-session-duration-$tuesday", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val fridayDuration = compose
            .onNodeWithTag("plan-session-duration-$friday", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val sundayDuration = compose
            .onNodeWithTag("plan-session-duration-$sunday", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot

        assertThat(kotlin.math.abs(tuesdayDuration.left - fridayDuration.left)).isLessThan(1f)
        assertThat(kotlin.math.abs(fridayDuration.left - sundayDuration.left)).isLessThan(1f)
        assertThat(kotlin.math.abs(tuesdayDuration.right - sundayDuration.right)).isLessThan(1f)
    }

    @Test
    fun `explains insufficient load data instead of inventing a ratio`() {
        val today = LocalDate.of(2026, 11, 2)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        load = demoTodayUiState(today).load.copy(
                            weeklyLoadKm = null,
                            days = emptyList(),
                            ctl = null,
                            atl = null,
                            tsb = null,
                            acwr = null,
                            loadDataState = LoadDataState.INSUFFICIENT,
                        ),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Dados de carga insuficientes"))
        compose.onNodeWithText("Dados de carga insuficientes").assertIsDisplayed()
        compose.onNodeWithText("8 dias com carga em 28", substring = true).assertExists()
    }

    @Test
    fun `explains stale load data instead of treating it as rest`() {
        val today = LocalDate.of(2026, 11, 2)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        load = demoTodayUiState(today).load.copy(
                            weeklyLoadKm = null,
                            days = emptyList(),
                            ctl = null,
                            atl = null,
                            tsb = null,
                            acwr = null,
                            loadDataState = LoadDataState.STALE,
                        ),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Dados de carga desatualizados"))
        compose.onNodeWithText("Dados de carga desatualizados").assertIsDisplayed()
        compose.onNodeWithText("atividades recentes", substring = true).assertExists()
    }

    @Test
    fun `completes today's session with manual evidence`() {
        val today = LocalDate.now()
        var completed: Triple<LocalDate, Int, Int>? = null
        var completedModality: com.meucoach.core.model.ActivityModality? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWith(today)),
                    ),
                    onCompleteManually = { date, minutes, rpe, modality ->
                        completed = Triple(date, minutes, rpe)
                        completedModality = modality
                    },
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Já corri"))
        compose.onNodeWithTag("complete-today").performClick()

        compose.onNodeWithTag("completion-dialog").assertIsDisplayed()
        compose.onNodeWithTag("manual-save").assertIsNotEnabled()
        compose.onNodeWithTag("manual-duration").performScrollTo().performTextInput("40")
        compose.onNodeWithTag("rpe-6").performScrollTo().performClick()
        compose.onNodeWithTag("manual-modality-treadmill").performScrollTo().performClick()
        compose.onNodeWithTag("manual-save").performScrollTo().assertIsEnabled()
        compose.onNodeWithTag("manual-save").performClick()

        assertThat(completed).isEqualTo(Triple(today, 40, 6))
        assertThat(completedModality).isEqualTo(com.meucoach.core.model.ActivityModality.TREADMILL)
    }

    @Test
    fun `manual completion copy states perceived effort only`() {
        val today = LocalDate.now()
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWith(today)),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Já corri"))
        compose.onNodeWithTag("complete-today").performClick()

        compose.onNodeWithTag("completion-dialog").assertIsDisplayed()
        compose.onNodeWithText(
            "Treino manual entra como esforço percebido (fadiga estimada), sem distância, ritmo ou zonas.",
        ).assertExists()
        compose.onAllNodesWithText("sequência", substring = true).assertCountEquals(0)
    }

    @Test
    fun `links a suggested activity as evidence`() {
        val today = LocalDate.now()
        var linked: Triple<LocalDate, String, Int?>? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(
                            plan = planWith(today),
                        ),
                        workout = demoTodayUiState(today).workout.copy(
                            activitySuggestions = listOf(
                                ActivitySuggestionUi(
                                    id = "activity-1",
                                    title = "Corrida de rua",
                                    subtitle = "hoje · 07:00",
                                    distance = "6,1 km",
                                    duration = "40:00",
                                ),
                            ),
                        ),
                    ),
                    onCompleteWithActivity = { date, activityId, rpe -> linked = Triple(date, activityId, rpe) },
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Já corri"))
        compose.onNodeWithTag("complete-today").performClick()
        compose.onNodeWithTag("suggestion-activity-1").performClick()
        compose.onNodeWithTag("link-activity").performScrollTo().performClick()

        assertThat(linked).isEqualTo(Triple(today, "activity-1", null))
    }

    @Test
    fun `links an activity with the optional perceived effort`() {
        val today = LocalDate.now()
        var linked: Triple<LocalDate, String, Int?>? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(
                            plan = planWith(today),
                        ),
                        workout = demoTodayUiState(today).workout.copy(
                            activitySuggestions = listOf(
                                ActivitySuggestionUi(
                                    id = "activity-1",
                                    title = "Corrida de rua",
                                    subtitle = "hoje · 07:00",
                                    distance = "6,1 km",
                                    duration = "40:00",
                                ),
                            ),
                        ),
                    ),
                    onCompleteWithActivity = { date, activityId, rpe -> linked = Triple(date, activityId, rpe) },
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Já corri"))
        compose.onNodeWithTag("complete-today").performClick()
        compose.onNodeWithTag("suggestion-activity-1").performClick()
        compose.onNodeWithTag("linked-rpe-7").performScrollTo().performClick()
        compose.onNodeWithTag("link-activity").performScrollTo().performClick()

        assertThat(linked).isEqualTo(Triple(today, "activity-1", 7))
    }

    @Test
    fun `explains the weekly plan and its confidence`() {
        val today = LocalDate.of(2026, 11, 2)
        val plan = planWith(today, confidence = DataConfidence.LOW)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(plan = demoTodayUiState(today).plan.copy(plan = plan)),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Por que este plano?"))
        compose.onNodeWithTag("plan-explanation-link").performClick()

        compose.onNodeWithTag("explanation-title").assertTextEquals("Por que este plano?")
        compose.onNodeWithText("Plano · confiança baixa").assertIsDisplayed()
        compose
            .onNodeWithText("A confiança é calculada quando a semana é montada", substring = true)
            .assertIsDisplayed()
        compose.onNodeWithText("O QUE USEI").performScrollTo().assertIsDisplayed()
        compose
            .onNodeWithText("Sua disponibilidade semanal", substring = true)
            .assertIsDisplayed()
        compose.onNodeWithText("O QUE FALTOU").performScrollTo().assertIsDisplayed()
        compose
            .onNodeWithText("Sem histórico de semanas concluídas", substring = true)
            .assertIsDisplayed()
        compose
            .onNodeWithText("Zonas pelo limite de esforço", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `shows a partial-data note only for a low-confidence plan`() {
        val today = LocalDate.of(2026, 11, 2)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(
                            plan = planWith(today, confidence = DataConfidence.LOW),
                        ),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Sem histórico de semanas concluídas: a semana segue conservadora."))
        compose
            .onNodeWithText("Sem histórico de semanas concluídas: a semana segue conservadora.")
            .assertIsDisplayed()
        compose.onNodeWithTag("plan-low-confidence-note").assertIsDisplayed()
    }

    @Test
    fun `hides the partial-data note for a medium-confidence plan`() {
        val today = LocalDate.of(2026, 11, 2)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(
                            plan = planWith(today, confidence = DataConfidence.MEDIUM),
                        ),
                    ),
                )
            }
        }

        compose.onNodeWithTag("plan-low-confidence-note").assertDoesNotExist()
    }

    @Test
    fun `explains a plan without a race date`() {
        val today = LocalDate.of(2026, 11, 2)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(
                            plan = planWith(today).copy(
                                ruleIds = listOf("R-ZONE-01", "R-PLAN-11"),
                                rationale = "Sua meta é uma prova, mas está sem data: o plano não " +
                                    "reduz o volume antes dela.",
                            ),
                        ),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Sua meta é uma prova sem data", substring = true))
        compose.onNodeWithTag("plan-no-race-date-note").assertIsDisplayed()
    }

    @Test
    fun `hides the race-date note when the plan has a date`() {
        val today = LocalDate.of(2026, 11, 2)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWith(today)),
                    ),
                )
            }
        }

        compose.onNodeWithTag("plan-no-race-date-note").assertDoesNotExist()
    }

    @Test
    fun `shows the strong-session cap note when the plan reaches two strong days`() {
        val today = LocalDate.of(2026, 11, 2)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(
                            plan = planWith(today).copy(qualityCount = 2),
                        ),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Dois treinos fortes", substring = true))
        compose
            .onNodeWithText("Dois treinos fortes é o máximo desta semana.")
            .assertIsDisplayed()
        compose.onNodeWithTag("plan-quality-cap-note").assertIsDisplayed()
    }

    @Test
    fun `hides the strong-session cap note below the cap`() {
        val today = LocalDate.of(2026, 11, 2)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWith(today)),
                    ),
                )
            }
        }

        compose.onNodeWithTag("plan-quality-cap-note").assertDoesNotExist()
    }

    @Test
    fun `collapsed plan shows only the top attention note and secondary actions under more actions`() {
        val monday = LocalDate.of(2026, 11, 2)
        val saturday = monday.plusDays(5)
        val plan = planWith(monday, confidence = DataConfidence.LOW).copy(
            sessions = listOf(
                PlannedSession(
                    date = monday,
                    type = WorkoutType.EASY,
                    title = "Fácil e conversável",
                    durationMin = 40,
                    rationale = "Base.",
                    ruleIds = listOf("R-ZONE-01"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                ),
                PlannedSession(
                    date = saturday,
                    type = WorkoutType.LONG,
                    title = "Longão",
                    durationMin = 51,
                    rationale = "Longo.",
                    ruleIds = listOf("R-PLAN-03"),
                    evidenceIds = listOf("EV-PFITZINGER-2008"),
                ),
            ),
            qualityCount = 2,
            ruleIds = listOf("R-ZONE-01", "R-PLAN-11"),
            createdOn = monday.plusDays(1),
        )
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(monday).copy(plan = demoTodayUiState(monday).plan.copy(plan = plan)),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("PLANO DA SEMANA"))
        // Colapsado: só a atenção de maior precedência (baixa confiança) aparece.
        list.performScrollToNode(hasTestTag("plan-low-confidence-note"))
        compose.onNodeWithTag("plan-low-confidence-note").assertIsDisplayed()
        compose.onNodeWithTag("plan-first-week-note").assertDoesNotExist()
        compose.onNodeWithTag("plan-no-race-date-note").assertDoesNotExist()
        compose.onNodeWithTag("plan-quality-cap-note").assertDoesNotExist()
        // Dia distante fica em linha compacta: título sem duração nem ação.
        list.performScrollToNode(hasText("Longão"))
        compose.onNodeWithTag("plan-session-duration-$saturday").assertDoesNotExist()
        compose.onNodeWithTag("plan-move-$saturday").assertDoesNotExist()
        // Rodapé colapsado: replanejar fica sob "Mais ações".
        compose.onNodeWithTag("plan-replan").assertDoesNotExist()
        list.performScrollToNode(hasTestTag("plan-more-actions"))
        compose.onNodeWithTag("plan-more-actions").performClick()
        list.performScrollToNode(hasTestTag("plan-replan"))
        compose.onNodeWithTag("plan-replan").assertIsDisplayed()

        list.performScrollToNode(hasText("Ver semana"))
        compose.onNodeWithTag("plan-week-toggle").performClick()
        list.performScrollToNode(hasTestTag("plan-first-week-note"))
        compose.onNodeWithTag("plan-first-week-note").assertIsDisplayed()
        list.performScrollToNode(hasTestTag("plan-no-race-date-note"))
        compose.onNodeWithTag("plan-no-race-date-note").assertIsDisplayed()
        list.performScrollToNode(hasTestTag("plan-quality-cap-note"))
        compose.onNodeWithTag("plan-quality-cap-note").assertIsDisplayed()
        list.performScrollToNode(hasTestTag("plan-session-duration-$saturday"))
        compose.onNodeWithTag("plan-session-duration-$saturday").assertIsDisplayed()
    }

    @Test
    fun `opens the workout explanation`() {
        val today = LocalDate.of(2026, 11, 2)
        val explanation = TodayExplanationUi(
            rationale = "Base aeróbica em ritmo fácil, conversável do início ao fim.",
            confidence = DataConfidence.MEDIUM,
            usedData = listOf("Check-in de hoje", "Ritmo no limite calibrado"),
            missingData = listOf("Sono", "Variabilidade cardíaca"),
            rules = listOf(ExplanationRuleUi("R-ZONE-01", "Zonas pelo limite de esforço")),
            evidence = listOf(
                ExplanationEvidenceUi(
                    id = "EV-SEILER-2010",
                    title = "Distribuição de intensidade",
                    source = "Seiler, IJSPP 2010",
                ),
            ),
        )
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        workout = demoTodayUiState(today).workout.copy(explanation = explanation),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("today-why-open"))
        compose.onNodeWithTag("today-why-open").performClick()

        compose.onNodeWithText("Por que este treino?").assertIsDisplayed()
        compose.onNodeWithText("O QUE USEI").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("COMO DECIDI").performScrollTo()
        compose
            .onNodeWithText("Zonas pelo limite de esforço", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText("Seiler, IJSPP 2010", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("R-ZONE-01", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `opens the readiness explanation with its own title`() {
        val today = LocalDate.of(2026, 11, 2)
        val explanation = TodayExplanationUi(
            rationale = "Sua prontidão está alta (74/100): sono de 7h30 e variabilidade acima da média.",
            confidence = DataConfidence.HIGH,
            usedData = listOf("Check-in de hoje", "Sono recente"),
            missingData = listOf("FC de repouso"),
            rules = listOf(ExplanationRuleUi("R-READY-01", "Prontidão combina os sinais")),
            evidence = listOf(
                ExplanationEvidenceUi(
                    id = "EV-SAW-2016",
                    title = "Check-in subjetivo",
                    source = "Saw et al., BJSM 2016",
                ),
            ),
        )
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        readiness = demoTodayUiState(today).readiness.copy(explanation = explanation),
                    ),
                )
            }
        }

        compose.onNodeWithTag("today-list")
            .performScrollToNode(hasText("Por que esta prontidão?"))
        compose.onNodeWithText("Por que esta prontidão?").performClick()

        compose.onNodeWithTag("explanation-title").assertTextEquals("Por que esta prontidão?")
        compose
            .onNodeWithText("Sua prontidão está alta", substring = true)
            .assertIsDisplayed()
        compose.onNodeWithText("O QUE USEI").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `iniciar starts the guided session instead of the preview`() {
        val today = LocalDate.of(2026, 11, 2)
        var guidedStarted = false
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWith(today)),
                    ),
                    onStartGuided = { guidedStarted = true },
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Iniciar"))
        compose.onNodeWithText("Iniciar").performClick()

        org.assertj.core.api.Assertions.assertThat(guidedStarted).isTrue()
        compose.onNodeWithText("Prévia da sessão").assertDoesNotExist()
        compose.onNodeWithTag("completion-dialog").assertDoesNotExist()
    }

    @Test
    fun `swaps today's session with another planned day`() {
        val today = LocalDate.of(2026, 11, 2)
        val tomorrow = today.plusDays(1)
        var swapped: Pair<LocalDate, LocalDate>? = null
        val plan = planWith(today).let { current ->
            current.copy(
                sessions = current.sessions + PlannedSession(
                    date = tomorrow,
                    type = WorkoutType.QUALITY,
                    title = "Tempo",
                    durationMin = 30,
                    rationale = "Qualidade.",
                    ruleIds = listOf("R-PLAN-02"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                ),
                qualityCount = 1,
            )
        }
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(plan = demoTodayUiState(today).plan.copy(plan = plan)),
                    onSwapSession = { first, second -> swapped = first to second },
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Trocar"))
        compose.onNodeWithText("Trocar").performClick()
        compose.onNodeWithText("Trocar treino").assertIsDisplayed()
        compose.onNodeWithTag("swap-candidate-$tomorrow").performClick()

        assertThat(swapped).isEqualTo(today to tomorrow)
    }

    @Test
    fun `expands the weekly plan rationale`() {
        val today = LocalDate.now()
        val plan = planWith(today).copy(
            rationale = "Semana com 3 dias e 114 min no total. Sem treino forte: prontidão não está " +
                "alta. Sem progressão até existir histórico de conclusão.",
        )
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(plan = demoTodayUiState(today).plan.copy(plan = plan)),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Ver resumo completo"))
        compose.onNodeWithText("Ver resumo completo").performClick()
        compose.onNodeWithText("Ver menos").assertIsDisplayed()
    }

    @Test
    fun `hides the expand toggle when rationale fits in two lines`() {
        val today = LocalDate.now()
        val plan = planWith(today).copy(rationale = "Semana leve.")
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(plan = demoTodayUiState(today).plan.copy(plan = plan)),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Semana leve."))
        compose.onNodeWithText("Semana leve.").assertIsDisplayed()
        compose.onAllNodesWithText("Ver resumo completo").assertCountEquals(0)
        compose.onAllNodesWithText("Ver menos").assertCountEquals(0)
    }

    @Test
    fun `shows a completed session`() {
        val today = LocalDate.now()
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(
                            plan = planWith(today).let { plan ->
                                plan.copy(
                                    sessions = plan.sessions.map {
                                        it.copy(
                                            status = SessionStatus.DONE,
                                            completionEvidence =
                                            com.meucoach.core.model.CompletionEvidence.ACTIVITY,
                                            activityId = "activity-1",
                                        )
                                    },
                                )
                            },
                        ),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Feito · verificado"))
        compose.onNodeWithText("Feito · verificado").assertIsDisplayed()
    }

    @Test
    fun `marks today's workout as done and shows the execution summary`() {
        val today = LocalDate.of(2026, 11, 4)
        var openedActivity: String? = null
        val plan = planWith(today).let { plan ->
            plan.copy(
                sessions = plan.sessions.map {
                    it.copy(
                        status = SessionStatus.DONE,
                        completionEvidence = com.meucoach.core.model.CompletionEvidence.ACTIVITY,
                        activityId = "activity-1",
                    )
                },
            )
        }
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(
                            plan = plan,
                        ),
                        workout = demoTodayUiState(today).workout.copy(
                            todayExecution = TodayExecutionUi(
                                duration = "31:02",
                                distance = "5,12 km",
                                pace = "6:04 /km",
                                rpe = null,
                                activityId = "activity-1",
                                withoutRunData = false,
                            ),
                        ),
                    ),
                    onActivityClick = { openedActivity = it },
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("today-done-badge"))
        compose.onNodeWithTag("today-done-badge").assertIsDisplayed()
        list.performScrollToNode(hasText("Você já concluiu este treino com uma corrida vinculada."))
        compose.onNodeWithText("Você já concluiu este treino com uma corrida vinculada.").assertIsDisplayed()
        compose.onNodeWithTag("today-execution-summary").assertExists()
        compose.onNodeWithText("Concluir treino").assertDoesNotExist()
        compose.onNodeWithText("Iniciar").assertDoesNotExist()
        list.performScrollToNode(hasText("Ver corrida"))
        compose.onNodeWithTag("today-open-activity").performClick()

        assertThat(openedActivity).isEqualTo("activity-1")
    }

    @Test
    fun `offers to correct a manual record with a suggested run`() {
        val today = LocalDate.of(2026, 11, 4)
        var replaced: Pair<LocalDate, String>? = null
        val plan = planWith(today).let { plan ->
            plan.copy(
                sessions = plan.sessions.map {
                    it.copy(
                        status = SessionStatus.DONE,
                        completionEvidence = com.meucoach.core.model.CompletionEvidence.MANUAL,
                    )
                },
            )
        }
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(
                            plan = plan,
                        ),
                        workout = demoTodayUiState(today).workout.copy(
                            todayExecution = TodayExecutionUi(
                                duration = "40:00",
                                distance = null,
                                pace = null,
                                rpe = 6,
                                activityId = null,
                                withoutRunData = true,
                            ),
                            activitySuggestions = listOf(
                                ActivitySuggestionUi(
                                    id = "activity-1",
                                    title = "Corrida de rua",
                                    subtitle = "hoje · 07:00",
                                    distance = "6,00 km",
                                    duration = "40:00",
                                ),
                            ),
                        ),
                    ),
                    onReplaceWithActivity = { date, activityId -> replaced = date to activityId },
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Corrigir registro"))
        compose.onNodeWithTag("correct-manual").performClick()
        compose.onNodeWithTag("replace-dialog").assertIsDisplayed()
        compose.onNodeWithTag("replace-suggestion-activity-1").performClick()
        compose.onNodeWithTag("replace-activity").performClick()

        assertThat(replaced).isEqualTo(today to "activity-1")
    }

    @Test
    fun `explains a done session without run data in the card and in the plan`() {
        val today = LocalDate.of(2026, 11, 4)
        val plan = planWith(today).let { plan ->
            plan.copy(
                sessions = plan.sessions.map {
                    it.copy(
                        status = SessionStatus.DONE,
                        completionEvidence = com.meucoach.core.model.CompletionEvidence.MANUAL,
                    )
                },
            )
        }
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(
                            plan = plan,
                        ),
                        workout = demoTodayUiState(today).workout.copy(
                            todayExecution = TodayExecutionUi(
                                duration = "40:00",
                                distance = null,
                                pace = null,
                                rpe = 6,
                                activityId = null,
                                withoutRunData = true,
                            ),
                        ),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("sem vincular uma corrida", substring = true))
        compose
            .onNodeWithText("sem vincular uma corrida", substring = true)
            .assertIsDisplayed()
        list.performScrollToNode(hasText("PLANO DA SEMANA"))
        list.performScrollToNode(hasText("Ver semana"))
        compose.onNodeWithTag("plan-week-toggle").performClick()
        list.performScrollToNode(hasText("“Feito · sem registro”", substring = true))
        compose.onNodeWithTag("plan-manual-note").assertIsDisplayed()
    }

    @Test
    fun `shows evidence and closure labels without calling a click verified`() {
        val today = LocalDate.of(2026, 11, 4)
        val plan = planWith(today).copy(
            sessions = listOf(
                planWith(today).sessions.single().copy(
                    status = SessionStatus.DONE,
                    completionEvidence = com.meucoach.core.model.CompletionEvidence.MANUAL,
                ),
                planWith(today).sessions.single().copy(
                    date = today.minusDays(1),
                    status = SessionStatus.DONE,
                    completionEvidence = com.meucoach.core.model.CompletionEvidence.LEGACY_UNVERIFIED,
                ),
                planWith(today).sessions.single().copy(
                    date = today.plusDays(1),
                    status = SessionStatus.CLOSED,
                    closureReason =
                    com.meucoach.core.domain.prescription.SessionClosureReason.USER_SKIPPED,
                    closedAt = java.time.Instant.EPOCH,
                ),
            ),
        )
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(plan = demoTodayUiState(today).plan.copy(plan = plan)),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Feito · sem registro"))
        compose.onNodeWithText("Feito · sem registro").assertIsDisplayed()
        list.performScrollToNode(hasText("Feito · não verificado"))
        compose.onNodeWithText("Feito · não verificado").assertIsDisplayed()
        list.performScrollToNode(hasText("Pulado"))
        compose.onNodeWithText("Pulado").assertIsDisplayed()
    }

    @Test
    fun `shows the real load ratio`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(LocalDate.of(2026, 11, 2)).copy(
                        load = demoTodayUiState(LocalDate.of(2026, 11, 2)).load.copy(acwr = 1.42),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("1,42× vs. 4 sem"))
        compose.onNodeWithText("1,42× vs. 4 sem").assertIsDisplayed()
        compose
            .onNodeWithContentDescription(
                "Carga dos últimos 7 dias: 1,42 vezes a média das 4 semanas anteriores.",
            )
            .assertIsDisplayed()
    }

    @Test
    fun `shows calibration instead of the ratio when load is unreliable`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(LocalDate.of(2026, 11, 2)).copy(
                        load = demoTodayUiState(LocalDate.of(2026, 11, 2)).load.copy(
                            acwr = 1.6,
                            acwrReliable = false,
                        ),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Carga em calibração"))
        compose.onNodeWithText("Carga em calibração").assertIsDisplayed()
        compose.onAllNodesWithText("Aumento", substring = true).assertCountEquals(0)
    }

    @Test
    fun `shows an empty load card without any data`() {
        val state = todayState(null, today = LocalDate.now())

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Nenhuma corrida nesta semana"))
        compose.onNodeWithText("Nenhuma corrida nesta semana").assertIsDisplayed()
        compose.onNodeWithText("Base", ignoreCase = true).assertDoesNotExist()
        compose.onNodeWithText("Balanço", ignoreCase = true).assertDoesNotExist()
    }

    @Test
    fun `does not invent a load ratio without history`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = demoTodayUiState(LocalDate.of(2026, 11, 2)))
            }
        }

        compose.onAllNodesWithText("Aumento", substring = true).assertCountEquals(0)
    }

    @Test
    fun `notes when today's load comes from perceived effort`() {
        val state = demoTodayUiState(LocalDate.of(2026, 11, 2)).copy(
            load = demoTodayUiState(LocalDate.of(2026, 11, 2)).load.copy(
                loadMetric = LoadMetric.SRPE,
                ctl = 12,
                atl = 10,
                tsb = 2,
                weeklyLoadKm = 5.0,
            ),
        )
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("CARGA DA SEMANA"))
        compose.onNodeWithTag("load-subjective-note").assertIsDisplayed()
        compose.onNodeWithText("esforço que você sentiu", substring = true).assertIsDisplayed()
    }

    @Test
    fun `keeps the done check-in card to one line`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(LocalDate.of(2026, 11, 2)).copy(
                        readiness = demoTodayUiState(LocalDate.of(2026, 11, 2)).readiness.copy(hasCheckedIn = true),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Sono, fadiga, dor e estresse registrados."))
        compose.onNodeWithText("Sono, fadiga, dor e estresse registrados.").assertIsDisplayed()
        compose.onNodeWithText("Você pode revisar", substring = true).assertDoesNotExist()
    }

    @Test
    fun `navigates to trends and to the recent activity`() {
        var trends = false
        var openedActivity: String? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(LocalDate.of(2026, 11, 2)),
                    onTrendsClick = { trends = true },
                    onActivityClick = { openedActivity = it },
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Ver tendências"))
        compose.onNodeWithText("Ver tendências").performClick()
        assertThat(trends).isTrue()

        list.performScrollToNode(hasText("ÚLTIMA CORRIDA"))
        compose.onNodeWithText("Corrida de rua").performClick()
        assertThat(openedActivity).isEqualTo("demo-activity")
    }

    @Test
    fun `shows the first-run checklist above the readiness card`() {
        var imported = false

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(LocalDate.of(2026, 11, 2)),
                    checklistState = FirstRunChecklistState(
                        isLoading = false,
                        started = true,
                        hasCheckedIn = true,
                        hasActivities = false,
                        healthConnected = false,
                    ),
                    onImportClick = { imported = true },
                )
            }
        }

        compose.onNodeWithTag("first-run-checklist").assertIsDisplayed()
        compose.onNodeWithTag("checklist-import").performClick()

        assertThat(imported).isTrue()
    }

    @Test
    fun `opens the health tab from the readiness card`() {
        var health = false

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(LocalDate.of(2026, 11, 2)),
                    onHealthClick = { health = true },
                )
            }
        }

        compose.onNodeWithTag("today-list")
            .performScrollToNode(hasTestTag("readiness-health-link"))
        compose.onNodeWithTag("readiness-health-link").performClick()

        assertThat(health).isTrue()
    }

    @Test
    fun `large font stacks readiness gauge and signals`() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                McTheme(darkTheme = true) {
                    TodayScreen(
                        onMissingProfile = {},
                        state = demoTodayUiState(LocalDate.of(2026, 11, 2)),
                    )
                }
            }
        }

        compose.onNodeWithTag("today-list")
            .performScrollToNode(hasTestTag("readiness-large-text"))
        compose.onNodeWithTag("readiness-large-text", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `readiness without data shows no-data state and check-in CTA`() {
        var checkedIn = false

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(LocalDate.of(2026, 11, 2)).copy(
                        readiness = demoTodayUiState(LocalDate.of(2026, 11, 2)).readiness.copy(hasData = false),
                    ),
                    onCheckInClick = { checkedIn = true },
                )
            }
        }

        compose.onNodeWithTag("today-list")
            .performScrollToNode(hasTestTag("readiness-no-data"))
        compose.onNodeWithTag("readiness-no-data").assertIsDisplayed()
        compose.onNodeWithText("Sem dados").assertIsDisplayed()
        compose.onNodeWithTag("readiness-checkin-pending", useUnmergedTree = true)
            .assertDoesNotExist()
        compose.onNodeWithTag("readiness-check-in").performClick()

        assertThat(checkedIn).isTrue()
    }

    @Test
    fun `opens the profile when tapping the avatar`() {
        var profile = false

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(LocalDate.of(2026, 11, 2)),
                    onProfileClick = { profile = true },
                )
            }
        }

        compose.onNodeWithContentDescription("Abrir perfil").performClick()
        assertThat(profile).isTrue()
    }

    @Test
    fun `opens the readiness explanation from its own entry`() {
        val today = LocalDate.of(2026, 11, 2)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = todayState(
                        checkIn = checkIn(),
                        profile = profile(today),
                        today = today,
                        plan = planWith(today),
                    ),
                )
            }
        }

        // UX-HOJE-15: uma entrada de explicação por contexto — a da prontidão abre
        // o sheet da prontidão, sem perder a navegação das demais entradas.
        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("readiness-why-link"))
        compose.onNodeWithTag("readiness-why-link").performClick()

        compose.onNodeWithTag("explanation-title").assertTextEquals("Por que esta prontidão?")
        compose.onNodeWithTag("explanation-checkin").assertDoesNotExist()
    }

    @Test
    fun `shows one primary card and the plan as context without its own completion`() {
        val today = LocalDate.of(2026, 11, 2)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = todayState(
                        checkIn = checkIn(),
                        profile = profile(today),
                        today = today,
                        plan = planWith(today),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("PLANO DA SEMANA"))
        compose.onAllNodesWithText("Concluir").assertCountEquals(0)
        list.performScrollToNode(hasText("Já corri"))
        compose.onNodeWithTag("complete-today").assertIsDisplayed()
    }

    @Test
    fun `shows the real title first with the planned session as secondary context`() {
        val today = LocalDate.of(2026, 11, 2)
        val tempo = tempoPlan(today)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = todayState(
                        checkIn = checkIn(illnessOrInjury = true),
                        profile = profile(today),
                        today = today,
                        plan = tempo,
                        prescription = tempoPrescription(
                            date = today,
                            prescribedType = WorkoutType.REST,
                            title = "Descanso",
                            durationMin = null,
                            adjustment = PrescriptionAdjustment.REST,
                            rationale = "Planejado: Tempo (40 min). Hoje: descanso por doença relatada.",
                        ),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("planned-intent"))
        compose.onNodeWithTag("today-workout-title").assertIsDisplayed()
        compose.onNodeWithTag("prescription-adjusted").assertIsDisplayed()
        // UX-HOJE-14: título real primeiro; o planejado como contexto secundário, depois.
        compose.onNodeWithTag("planned-intent").assertTextEquals("No lugar de Tempo · 40 min")
        val title = compose.onNodeWithTag("today-workout-title").fetchSemanticsNode().boundsInRoot
        val planned = compose.onNodeWithTag("planned-intent").fetchSemanticsNode().boundsInRoot
        assertThat(title.bottom).isLessThanOrEqualTo(planned.top)
        compose.onNodeWithText("Iniciar").assertIsNotEnabled()
        compose.onNodeWithTag("complete-today").assertIsNotEnabled()
    }

    @Test
    fun `planned context appears once and the POR QUE preview skips it`() {
        val today = LocalDate.of(2026, 11, 2)
        val tempo = tempoPlan(today)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = todayState(
                        checkIn = checkIn(illnessOrInjury = true),
                        profile = profile(today),
                        today = today,
                        plan = tempo,
                        prescription = tempoPrescription(
                            date = today,
                            prescribedType = WorkoutType.REST,
                            title = "Descanso",
                            durationMin = null,
                            adjustment = PrescriptionAdjustment.REST,
                            rationale = "Planejado: Tempo (40 min). Hoje: descanso por doença relatada.",
                        ),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("today-why-open"))
        // UX-HOJE-14: a mesma linha não vive em dois lugares — o contexto ficou no
        // "No lugar de …" e a prévia do POR QUÊ mostra o restante da rationale.
        // (O clickable do POR QUÊ funde semântica: a prévia se lê na árvore unmerged.)
        compose.onAllNodesWithText("Planejado:", substring = true).assertCountEquals(0)
        compose.onNodeWithTag("planned-intent").assertTextEquals("No lugar de Tempo · 40 min")
        compose.onNodeWithTag("today-why-preview", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `rationale preview strips the planned sentence only when the context shows it`() {
        val prescription = DailyPrescription(
            date = LocalDate.of(2026, 11, 2),
            plannedSessionId = "week-2026-11-02",
            plannedType = WorkoutType.QUALITY,
            plannedTitle = "Intervalado",
            plannedDurationMin = 40,
            prescribedType = WorkoutType.EASY,
            title = "Hoje é fácil",
            prescribedDurationMin = 28,
            targets = PrescriptionTargets(zone = "Z2", rpe = 4, primary = TargetKind.RPE),
            adjustment = PrescriptionAdjustment.DOWNGRADE,
            rationale = "Planejado: Intervalado (40 min). Hoje: fácil, 28 min.",
            ruleIds = listOf("R-PER-04", "R-READY-03"),
            evidenceIds = listOf("EV-DANIELS-2014"),
            confidence = com.meucoach.core.model.DataConfidence.MEDIUM,
            engineVersion = "daily-prescription-v6",
            inputsHash = "inputs-hash",
        )

        assertThat(
            rationalePreview(
                rationale = "Planejado: Intervalado (40 min). Hoje: fácil, 28 min.",
                prescription = prescription,
                adjusted = true,
            ),
        ).isEqualTo("Hoje: fácil, 28 min.")
        // Rationale de uma frase só continua íntegra (nada some da prévia).
        assertThat(
            rationalePreview(
                rationale = "Planejado: Intervalado (40 min).",
                prescription = prescription,
                adjusted = true,
            ),
        ).isEqualTo("Planejado: Intervalado (40 min).")
        // Sem ajuste, a prévia é a rationale integral.
        assertThat(
            rationalePreview(
                rationale = "Planejado: Intervalado (40 min). Hoje: fácil, 28 min.",
                prescription = prescription,
                adjusted = false,
            ),
        ).isEqualTo("Planejado: Intervalado (40 min). Hoje: fácil, 28 min.")
        // Formato desconhecido: não inventa corte, mostra tudo.
        assertThat(
            rationalePreview(
                rationale = "Base aeróbica em ritmo fácil.",
                prescription = prescription,
                adjusted = true,
            ),
        ).isEqualTo("Base aeróbica em ritmo fácil.")
    }

    @Test
    fun `shows the restored quality note after the check-in liberates it`() {
        val today = LocalDate.of(2026, 11, 2)
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(today),
            today = today,
            plan = tempoPlan(today),
        )
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = state.copy(
                        workout = state.workout.copy(qualityRestored = true),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("TREINO DE HOJE"))
        list.performScrollToNode(hasText("Atualizado:", substring = true))
        compose.onNodeWithTag("quality-restored-note").assertIsDisplayed()
        compose.onNodeWithText("Atualizado: com o check-in, a qualidade foi liberada.")
            .assertIsDisplayed()
    }

    @Test
    fun `hides the restored quality note without a restoration`() {
        val today = LocalDate.of(2026, 11, 2)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = todayState(
                        checkIn = checkIn(),
                        profile = profile(today),
                        today = today,
                        plan = tempoPlan(today),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("TREINO DE HOJE"))
        compose.onNodeWithTag("quality-restored-note").assertDoesNotExist()
    }

    @Test
    fun `shows the blocking gate with its unlock hint`() {
        val today = LocalDate.of(2026, 11, 2)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = todayState(
                        checkIn = checkIn(),
                        profile = profile(today),
                        today = today,
                        plan = tempoPlan(today),
                        prescription = tempoPrescription(
                            date = today,
                            prescribedType = WorkoutType.EASY,
                            title = "Fácil e conversável",
                            durationMin = 40,
                            adjustment = PrescriptionAdjustment.DOWNGRADE,
                            rationale = "Planejado: Tempo (40 min). Hoje: fácil, 40 min.",
                            qualityBlockReason = QualityBlockReason.LOAD_INSUFFICIENT,
                        ),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("today-why-open"))
        compose.onNodeWithTag("today-why-open").performClick()

        compose.onNodeWithTag("quality-block-title").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("quality-block-detail").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("quality-unlock-hint").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `explains planned versus adjusted in one sentence`() {
        val today = LocalDate.of(2026, 11, 2)
        val tempo = tempoPlan(today)
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(today),
            today = today,
            plan = tempo,
            prescription = tempoPrescription(
                date = today,
                prescribedType = WorkoutType.EASY,
                title = "Fácil e conversável",
                durationMin = 40,
                adjustment = PrescriptionAdjustment.DOWNGRADE,
                rationale = "Planejado: Tempo (40 min). Hoje: fácil, 40 min.",
            ),
        )
        assertThat(state.workout.explanation?.planComparison).isNotNull
        assertThat(state.workout.explanation?.rationale).isNotNull
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("today-why-open"))
        compose.onNodeWithTag("today-why-open").performClick()

        compose.onNodeWithTag("explanation-title").assertTextEquals("Por que este treino?")
        compose.onNodeWithTag("explanation-plan-comparison").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `shows perceived effort instead of inventing pace without calibration`() {
        val today = LocalDate.of(2026, 11, 2)
        val uncalibrated = profile(today).copy(
            thresholdPace = null,
            lactateThresholdHeartRate = null,
        )
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = todayState(
                        checkIn = checkIn(),
                        profile = uncalibrated,
                        today = today,
                        prescription = DailyPrescription(
                            date = today,
                            plannedSessionId = null,
                            plannedType = WorkoutType.EASY,
                            plannedTitle = "Fácil e conversável",
                            plannedDurationMin = 40,
                            prescribedType = WorkoutType.EASY,
                            title = "Fácil e conversável",
                            prescribedDurationMin = 40,
                            targets = PrescriptionTargets(rpe = 4, primary = TargetKind.RPE),
                            adjustment = PrescriptionAdjustment.KEEP,
                            rationale = "Base aeróbica em ritmo fácil.",
                            ruleIds = listOf("R-PRESC-01"),
                            evidenceIds = listOf("EV-SEILER-2010"),
                            confidence = DataConfidence.MEDIUM,
                            engineVersion = "daily-prescription-v6",
                            inputsHash = "inputs-hash",
                        ),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("ESFORÇO"))
        compose.onNodeWithText("ESFORÇO", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("RITMO", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `shows the check-in tip after the checklist is gone`() {
        ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences(FirstRunTipStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        val monday = LocalDate.of(2026, 11, 2)

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(monday),
                    checklistState = FirstRunChecklistState(
                        isLoading = false,
                        hasCheckedIn = true,
                        started = true,
                        completed = true,
                        showCheckInTip = true,
                    ),
                )
            }
        }

        compose.onNodeWithTag("first-run-checklist").assertDoesNotExist()
        compose.onNodeWithTag("today-list")
            .performScrollToNode(hasText("Prontidão atualizada"))
        compose.onNodeWithTag("first-run-tip-first-win-checkin").assertIsDisplayed()
        compose.onNodeWithText("O treino de hoje já considera este check-in.").assertIsDisplayed()
    }

    @Test
    fun `plan card shows the week range and all seven days with discreet rest rows`() {
        val today = LocalDate.of(2026, 11, 4)
        val monday = LocalDate.of(2026, 11, 2)
        val plan = planWith(monday)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(plan = demoTodayUiState(today).plan.copy(plan = plan)),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("plan-week-range"))
        compose.onNodeWithTag("plan-week-range").assertTextEquals("2–8 nov")
        compose.onNodeWithTag("plan-day-$monday").assertExists()
        (1..6).forEach { offset ->
            val date = monday.plusDays(offset.toLong())
            compose.onNodeWithTag("plan-rest-$date").assertExists()
            // A11Y-4: linha de descanso é nó mesclado; o título é filho na
            // árvore não mesclada.
            compose.onNodeWithTag("plan-rest-title-$date", useUnmergedTree = true)
                .assertTextEquals("Descanso")
        }
        compose.onAllNodesWithText("Descanso").assertCountEquals(6)
    }

    @Test
    fun `plan card shows a session on every day without inventing rest rows`() {
        val today = LocalDate.of(2026, 11, 4)
        val monday = LocalDate.of(2026, 11, 2)
        val sessions = (0..6).map { offset ->
            PlannedSession(
                date = monday.plusDays(offset.toLong()),
                type = WorkoutType.EASY,
                title = "Treino ${offset + 1}",
                durationMin = 30,
                rationale = "Base.",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
            )
        }
        val plan = planWith(monday).copy(sessions = sessions, weeklyMinutes = 210)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(plan = demoTodayUiState(today).plan.copy(plan = plan)),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("plan-week-range"))
        (0..6).forEach { offset ->
            val date = monday.plusDays(offset.toLong())
            compose.onNodeWithTag("plan-day-$date").assertExists()
            compose.onNodeWithTag("plan-rest-$date").assertDoesNotExist()
        }
    }

    @Test
    fun `rest session shows the change without repeating Descanso prescrito or a dash duration`() {
        val today = LocalDate.of(2026, 11, 6)
        val monday = LocalDate.of(2026, 11, 2)
        val tuesday = monday.plusDays(1)
        val base = planWith(monday).sessions.single()
        val plan = planWith(monday).copy(
            sessions = listOf(
                base.copy(date = monday),
                base.copy(
                    date = tuesday,
                    type = WorkoutType.EASY,
                    title = "Recuperação: fácil e curto",
                    durationMin = 20,
                    status = SessionStatus.CLOSED,
                    closureReason =
                    com.meucoach.core.domain.prescription.SessionClosureReason.REST_PRESCRIBED,
                    closedAt = java.time.Instant.EPOCH,
                ),
                base.copy(date = monday.plusDays(4)),
            ),
            weeklyMinutes = 100,
        )
        val restPrescription = DailyPrescription(
            date = tuesday,
            plannedSessionId = "week-$tuesday",
            plannedType = WorkoutType.EASY,
            plannedTitle = "Recuperação: fácil e curto",
            plannedDurationMin = 20,
            prescribedType = WorkoutType.REST,
            title = "Descanso",
            prescribedDurationMin = null,
            targets = PrescriptionTargets(primary = TargetKind.RPE),
            adjustment = PrescriptionAdjustment.REST,
            rationale = "Dia de descanso.",
            ruleIds = listOf("R-RACE-04"),
            evidenceIds = listOf("EV-SEILER-2010"),
            confidence = DataConfidence.MEDIUM,
            engineVersion = "daily-prescription-v14",
            inputsHash = "inputs-hash",
        )
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(
                            plan = plan,
                            weekPrescriptions = mapOf(tuesday to restPrescription),
                        ),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Ver semana"))
        compose.onNodeWithTag("plan-week-toggle").performClick()
        list.performScrollToNode(hasTestTag("plan-day-$tuesday"))
        // A11Y-4: linha expandida sem ações é nó mesclado (o plan-day é o nó);
        // título/"Era …" moram na árvore não mesclada.
        compose.onNodeWithTag("plan-session-title-$tuesday", useUnmergedTree = true)
            .assertTextEquals("Descanso")
        compose.onNodeWithTag("plan-session-adjusted-$tuesday", useUnmergedTree = true)
            .assertTextEquals("Era Recuperação: fácil e curto · 20 min")
        compose.onNodeWithTag("plan-session-duration-$tuesday", useUnmergedTree = true)
            .assertDoesNotExist()
        compose.onNodeWithTag("plan-session-status-$tuesday", useUnmergedTree = true)
            .assertDoesNotExist()
        compose.onAllNodesWithText("Descanso prescrito").assertCountEquals(0)
    }

    // Prescrição explícita equivalente à que o motor emite em cada cenário
    // (o fallback de preview em todayState foi removido na Onda 1 da auditoria).
    private fun tempoPrescription(
        date: LocalDate,
        prescribedType: WorkoutType,
        title: String,
        durationMin: Int?,
        adjustment: PrescriptionAdjustment,
        rationale: String,
        qualityBlockReason: QualityBlockReason? = null,
        targets: PrescriptionTargets = PrescriptionTargets(
            zone = "Z2",
            rpe = 4,
            primary = TargetKind.RPE,
        ),
    ) = DailyPrescription(
        date = date,
        plannedSessionId = "week-$date",
        plannedType = WorkoutType.QUALITY,
        plannedTitle = "Tempo",
        plannedDurationMin = 40,
        prescribedType = prescribedType,
        title = title,
        prescribedDurationMin = durationMin,
        targets = targets,
        adjustment = adjustment,
        rationale = rationale,
        ruleIds = listOf("R-PRESC-01", "R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
        confidence = DataConfidence.MEDIUM,
        engineVersion = "daily-prescription-v6",
        inputsHash = "inputs-hash",
        qualityBlockReason = qualityBlockReason,
        decisionDetail = qualityBlockReason?.let { "Qualidade bloqueada hoje." },
        unlockHint = qualityBlockReason?.let { "Libere a qualidade no próximo check-in." },
    )

    private fun tempoPlan(date: LocalDate) = planWith(date).let { plan ->
        plan.copy(
            sessions = plan.sessions.map { session ->
                session.copy(
                    type = WorkoutType.QUALITY,
                    title = "Tempo",
                    durationMin = 40,
                    rationale = "20 min contínuos em esforço moderado a forte.",
                    ruleIds = listOf("R-PLAN-02", "R-PLAN-06"),
                )
            },
            qualityCount = 1,
        )
    }

    private fun checkIn(illnessOrInjury: Boolean = false) = com.meucoach.core.model.DailyCheckIn(
        date = LocalDate.of(2026, 11, 2),
        sleepQuality = 4,
        fatigue = 2,
        soreness = 1,
        stress = 2,
        illnessOrInjury = illnessOrInjury,
    )

    private fun profile(today: LocalDate) = com.meucoach.core.model.AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = com.meucoach.core.model.Sex.MALE,
        restingHeartRate = 58,
        maxHeartRateObserved = 187,
        lactateThresholdHeartRate = 180,
        thresholdPace = com.meucoach.core.model.Pace.fromSecondsPerKm(360),
        timezone = "America/Sao_Paulo",
        weeklyAvailability = com.meucoach.core.model.WeeklyAvailability(
            mapOf(today.dayOfWeek to 45),
        ),
    )

    private fun planWith(date: LocalDate, confidence: DataConfidence = DataConfidence.MEDIUM) = WeeklyPlan(
        weekStart = date.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)),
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
        rationale = "Sem progressão até existir histórico.",
        confidence = confidence,
        ruleIds = listOf("R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
    )
}
