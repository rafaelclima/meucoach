package com.meucoach.app.ui.today

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertAny
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.meucoach.app.application.todayState
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.QualityBlockReason
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.DailyMetrics
import com.meucoach.core.model.DailyMetricsSource
import com.meucoach.core.model.DataConfidence
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * Check-in diário com hierarquia coerente com a prontidão: o card de prontidão
 * abre a tela e o pendente aparece no topo dele; concluído continua secundário,
 * depois da carga semanal e antes da última corrida.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayCheckInEntryTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 11, 2)

    @Test
    fun `pending status and callout stand out in readiness with secondary action`() {
        var checkedIn = false
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        readiness = demoTodayUiState(today).readiness.copy(hasCheckedIn = false),
                    ),
                    onCheckInClick = { checkedIn = true },
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("readiness-checkin-status"))

        compose.onNodeWithTag("readiness-checkin-status").assertIsDisplayed()
        compose.onNodeWithText("Check-in pendente").assertIsDisplayed()
        list.performScrollToNode(hasTestTag("readiness-checkin-pending"))
        compose.onNodeWithTag("readiness-checkin-pending").assertIsDisplayed()
        compose.onNodeWithText("Falta o check-in de hoje").assertIsDisplayed()
        compose.onNodeWithText("Responda 4 perguntas para ajustar o treino.").assertIsDisplayed()
        compose.onNodeWithTag("readiness-checkin-action", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Fazer check-in").assertIsDisplayed()
        val node = compose.onNodeWithTag("readiness-checkin-action", useUnmergedTree = true)
            .fetchSemanticsNode()
        val heightDp = with(compose.density) { node.size.height.toDp() }
        assertThat(heightDp).isGreaterThanOrEqualTo(48.dp)
        // The action is a secondary button, not one of the neutral navigation links.
        compose.onAllNodes(
            hasTestTag("mc-link-arrow") and hasAnyAncestor(hasTestTag("readiness-checkin-action")),
            useUnmergedTree = true,
        ).assertCountEquals(0)

        compose.onNodeWithTag("readiness-checkin-action", useUnmergedTree = true).performClick()
        assertThat(checkedIn).isTrue()

        // O callout de pendência fica no topo do card, antes do gauge/sinais.
        val callout = compose.onNodeWithTag("readiness-checkin-pending").fetchSemanticsNode().boundsInRoot
        val gauge = compose.onNodeWithTag("readiness-gauge").fetchSemanticsNode().boundsInRoot
        assertThat(callout.bottom).isLessThanOrEqualTo(gauge.top)
    }

    @Test
    fun `checked in hides the pending status and readiness callout`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        readiness = demoTodayUiState(today).readiness.copy(hasCheckedIn = true),
                    ),
                )
            }
        }

        compose.onNodeWithTag("readiness-checkin-status").assertDoesNotExist()
        compose.onNodeWithText("Falta o check-in de hoje").assertDoesNotExist()
        compose.onNodeWithTag("readiness-checkin-pending", useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `readiness without data shows no-data callout with secondary action`() {
        var checkedIn = false
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        readiness = demoTodayUiState(today).readiness.copy(hasCheckedIn = false, hasData = false),
                    ),
                    onCheckInClick = { checkedIn = true },
                )
            }
        }

        compose.onNodeWithTag("today-list")
            .performScrollToNode(hasTestTag("readiness-no-data"))
        compose.onNodeWithTag("readiness-checkin-status").assertIsDisplayed()
        compose.onNodeWithTag("readiness-no-data").assertIsDisplayed()
        compose.onNodeWithText("Sem dados").assertIsDisplayed()
        compose.onNodeWithText("Ainda não há check-in ou métricas de recuperação hoje.").assertIsDisplayed()
        compose.onNodeWithTag("readiness-checkin-pending", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("readiness-check-in", useUnmergedTree = true).assertIsDisplayed()
        val node = compose.onNodeWithTag("readiness-check-in", useUnmergedTree = true).fetchSemanticsNode()
        val heightDp = with(compose.density) { node.size.height.toDp() }
        assertThat(heightDp).isGreaterThanOrEqualTo(48.dp)
        compose.onNodeWithTag("readiness-check-in", useUnmergedTree = true).performClick()
        assertThat(checkedIn).isTrue()
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun `pending callout stays reachable and clickable at 200 percent`() {
        var checkedIn = false
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                McTheme(darkTheme = true) {
                    TodayScreen(
                        onMissingProfile = {},
                        state = demoTodayUiState(today).copy(
                            readiness = demoTodayUiState(today).readiness.copy(hasCheckedIn = false),
                        ),
                        onCheckInClick = { checkedIn = true },
                    )
                }
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("readiness-checkin-action"))
        compose.onNodeWithTag("readiness-checkin-action", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("readiness-checkin-action", useUnmergedTree = true).performClick()
        assertThat(checkedIn).isTrue()
    }

    @Test
    fun `readiness explanation offers the pending check-in`() {
        var checkedIn = false
        val state = todayState(
            checkIn = null,
            metrics = listOf(
                DailyMetrics(
                    date = today,
                    sleepDurationMin = 420,
                    source = DailyMetricsSource.MANUAL,
                ),
            ),
            today = today,
        )
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = state,
                    onCheckInClick = { checkedIn = true },
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("readiness-why-link"))
        compose.onNodeWithTag("readiness-why-link").performClick()
        compose.onNodeWithTag("explanation-checkin").performScrollTo().assertIsDisplayed()
        compose.onAllNodes(hasTestTag("mc-link-arrow"), useUnmergedTree = true)
            .assertAny(hasAnyAncestor(hasTestTag("explanation-checkin")))
        val explanationNode = compose.onNodeWithTag("explanation-checkin", useUnmergedTree = true)
            .fetchSemanticsNode()
        val explanationHeightDp = with(compose.density) { explanationNode.size.height.toDp() }
        assertThat(explanationHeightDp).isGreaterThanOrEqualTo(48.dp)
        compose.onNodeWithTag("explanation-checkin").performClick()

        assertThat(checkedIn).isTrue()
        compose.onNodeWithTag("explanation-title").assertDoesNotExist()
    }

    @Test
    fun `workout explanation blocked by missing check-in offers the check-in`() {
        var checkedIn = false
        val state = demoTodayUiState(today).copy(
            readiness = demoTodayUiState(today).readiness.copy(
                hasCheckedIn = false,
            ),
            plan = demoTodayUiState(today).plan.copy(
                plan = planWith(today),
            ),
            workout = demoTodayUiState(today).workout.copy(
                prescription = blockedPrescription(),
                explanation = TodayExplanationUi(
                    rationale = "Planejado: Fartlek leve (40 min). Hoje: fácil.",
                    confidence = DataConfidence.MEDIUM,
                    usedData = emptyList(),
                    missingData = listOf("Check-in de hoje"),
                    rules = emptyList(),
                    evidence = emptyList(),
                    qualityBlock = QualityBlockUi(
                        title = "Treino forte a confirmar",
                        detail = "você ainda não respondeu o check-in de hoje",
                        hint = "Faça o check-in de hoje para liberar o treino forte.",
                    ),
                ),
            ),
        )
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = state,
                    onCheckInClick = { checkedIn = true },
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("today-why-open"))
        compose.onNodeWithTag("today-why-open").performClick()
        compose.onNodeWithTag("explanation-title").assertTextEquals("Por que este treino?")
        compose.onNodeWithTag("explanation-checkin").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("explanation-checkin").performClick()

        assertThat(checkedIn).isTrue()
        compose.onNodeWithTag("explanation-title").assertDoesNotExist()

        list.performScrollToNode(hasTestTag("plan-explanation-link"))
        compose.onNodeWithTag("plan-explanation-link").performClick()
        compose.onNodeWithTag("explanation-title").assertTextEquals("Por que este plano?")
        compose.onNodeWithTag("explanation-checkin").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w393dp-h2000dp-xxhdpi")
    fun `pending check-in callout lives in readiness before the workout and weekly plan`() {
        val state = demoTodayUiState(today).copy(
            readiness = demoTodayUiState(today).readiness.copy(
                hasCheckedIn = false,
            ),
            plan = demoTodayUiState(today).plan.copy(
                plan = planWith(today),
            ),
        )
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        val readiness = compose.onNodeWithTag("readiness-card").fetchSemanticsNode().boundsInRoot
        val checkIn = compose.onNodeWithTag("readiness-checkin-pending").fetchSemanticsNode().boundsInRoot
        val workout = compose.onNodeWithTag("today-workout-card").fetchSemanticsNode().boundsInRoot
        val plan = compose.onNodeWithTag("plan-week-range").fetchSemanticsNode().boundsInRoot

        assertThat(checkIn.top).isGreaterThanOrEqualTo(readiness.top)
        assertThat(checkIn.bottom).isLessThanOrEqualTo(readiness.bottom)
        assertThat(workout.top).isGreaterThanOrEqualTo(readiness.bottom)
        assertThat(workout.bottom).isLessThanOrEqualTo(plan.top)
        // Sem card standalone duplicado: o pendente vive só no callout da prontidão.
        compose.onNodeWithTag("checkin-card-pending").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w393dp-h2000dp-xxhdpi")
    fun `done check-in stays below the weekly load and before recent activity`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        readiness = demoTodayUiState(today).readiness.copy(hasCheckedIn = true),
                    ),
                )
            }
        }

        compose.onNodeWithTag("checkin-card-pending").assertDoesNotExist()
        val load = compose.onNodeWithTag("today-load-card").fetchSemanticsNode().boundsInRoot
        val done = compose.onNodeWithTag("checkin-card-done").fetchSemanticsNode().boundsInRoot
        val recent = compose.onNodeWithText("ÚLTIMA CORRIDA").fetchSemanticsNode().boundsInRoot

        assertThat(done.top).isGreaterThanOrEqualTo(load.bottom)
        assertThat(done.bottom).isLessThanOrEqualTo(recent.top)
    }

    private fun blockedPrescription() = DailyPrescription(
        date = today,
        plannedSessionId = "2026-11-02-2026-11-02",
        plannedType = WorkoutType.QUALITY,
        plannedTitle = "Fartlek leve",
        plannedDurationMin = 40,
        prescribedType = WorkoutType.EASY,
        title = "Fácil, sem pressa",
        prescribedDurationMin = 30,
        targets = PrescriptionTargets(primary = TargetKind.RPE),
        adjustment = PrescriptionAdjustment.DOWNGRADE,
        rationale = "Planejado: Fartlek leve (40 min). Hoje: fácil.",
        ruleIds = listOf("R-PRESC-02", "R-READY-06"),
        evidenceIds = listOf("EV-SAW-2016"),
        confidence = DataConfidence.MEDIUM,
        engineVersion = "test",
        inputsHash = "hash",
        qualityBlockReason = QualityBlockReason.SUBJECTIVE_MISSING,
        decisionDetail = "você ainda não respondeu o check-in de hoje",
        unlockHint = "Faça o check-in de hoje para liberar o treino forte.",
    )

    private fun planWith(date: LocalDate) = WeeklyPlan(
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
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
    )
}
