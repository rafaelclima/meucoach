package com.meucoach.app.ui.tutorial

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.meucoach.app.ui.today.TodayScreen
import com.meucoach.app.ui.today.demoTodayUiState
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.PlannedSession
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
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TourSpotlightTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 11, 4)

    @Test
    fun `host shows the current stop callout and reports primary and skip`() {
        val anchors = TourSpotlightAnchors().apply {
            set(TourSpotlightStep.READINESS, Rect(40f, 300f, 1050f, 700f))
        }
        var advanced = 0
        setHost(
            anchors,
            TutorialUiState(seen = true, spotlightState = TourSpotlightState.RUNNING, spotlightStep = 0),
            onAdvance = { advanced++ },
        )

        compose.onNodeWithTag("tour-spotlight-title").assertIsDisplayed()
        compose.onNodeWithText("Prontidão de hoje").assertIsDisplayed()
        compose.onNodeWithText("Sua prontidão de hoje, com o que faltou. Dado ausente não é recuperação ruim.")
            .assertIsDisplayed()

        compose.onNodeWithTag("tour-spotlight-primary").performClick()

        assertThat(advanced).isEqualTo(1)
    }

    @Test
    fun `skip all reports the tap`() {
        val anchors = TourSpotlightAnchors().apply {
            set(TourSpotlightStep.READINESS, Rect(40f, 300f, 1050f, 700f))
        }
        var skipped = 0
        compose.setContent {
            McTheme(darkTheme = true) {
                Box(modifier = Modifier.size(393.dp, 852.dp)) {
                    TourSpotlightHost(
                        uiState = TutorialUiState(
                            seen = true,
                            spotlightState = TourSpotlightState.RUNNING,
                            spotlightStep = 0,
                        ),
                        anchors = anchors,
                        onAdvance = {},
                        onSkipAll = { skipped++ },
                        onAnchorMissing = {},
                    )
                }
            }
        }

        compose.onNodeWithTag("tour-spotlight-skip").performClick()

        assertThat(skipped).isEqualTo(1)
    }

    @Test
    fun `tapping outside the callout does not advance`() {
        val anchors = TourSpotlightAnchors().apply {
            set(TourSpotlightStep.READINESS, Rect(40f, 300f, 1050f, 700f))
        }
        var advanced = 0
        setHost(
            anchors,
            TutorialUiState(seen = true, spotlightState = TourSpotlightState.RUNNING, spotlightStep = 0),
            onAdvance = { advanced++ },
        )

        compose.onNodeWithTag("tour-spotlight-overlay").performTouchInput {
            down(androidx.compose.ui.geometry.Offset(24f, 24f))
            up()
        }

        assertThat(advanced).isEqualTo(0)
    }

    @Test
    fun `a missing anchor advances the spotlight by itself`() {
        val anchors = TourSpotlightAnchors()
        val missing = mutableListOf<Int>()
        setHost(
            anchors,
            TutorialUiState(seen = true, spotlightState = TourSpotlightState.RUNNING, spotlightStep = 1),
            onMissing = { missing += it },
        )

        compose.waitUntil(timeoutMillis = 5_000) { missing.isNotEmpty() }

        assertThat(missing).containsExactly(1)
    }

    @Test
    fun `start-to-run stops speak of walk-run and total time, never pace`() {
        val anchors = TourSpotlightAnchors().apply {
            set(TourSpotlightStep.WORKOUT, Rect(40f, 300f, 1050f, 700f))
        }
        setHost(
            anchors,
            TutorialUiState(
                seen = true,
                spotlightState = TourSpotlightState.RUNNING,
                spotlightStep = 1,
                isStartToRun = true,
            ),
        )

        compose.onNodeWithText(
            "Caminhada e corrida leves, no tempo total do treino. Toque em Por quê para ver o porquê.",
        )
            .assertIsDisplayed()
        compose.onAllNodesWithText("pace", substring = true, ignoreCase = true).assertCountEquals(0)
        compose.onAllNodesWithText("sono", substring = true, ignoreCase = true).assertCountEquals(0)
    }

    @Test
    fun `today registers readiness workout and plan anchors`() {
        val anchors = TourSpotlightAnchors()
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
                    tourAnchors = anchors,
                )
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("tour-anchor-readiness").assertExists()
        compose.onNodeWithTag("tour-anchor-workout").assertExists()
        assertThat(anchors.rectFor(TourSpotlightStep.READINESS)).isNotNull()
        assertThat(anchors.rectFor(TourSpotlightStep.WORKOUT)).isNotNull()
    }

    private fun setHost(
        anchors: TourSpotlightAnchors,
        uiState: TutorialUiState,
        onAdvance: () -> Unit = {},
        onMissing: (Int) -> Unit = {},
    ) {
        compose.setContent {
            McTheme(darkTheme = true) {
                Box(modifier = Modifier.size(393.dp, 852.dp)) {
                    TourSpotlightHost(
                        uiState = uiState,
                        anchors = anchors,
                        onAdvance = onAdvance,
                        onSkipAll = {},
                        onAnchorMissing = onMissing,
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    private fun planWithFuture(): WeeklyPlan {
        val weekStart = today.minusDays(today.dayOfWeek.value - 1L)
        return WeeklyPlan(
            weekStart = weekStart,
            sessions = listOf(
                PlannedSession(
                    date = today,
                    type = WorkoutType.EASY,
                    title = "Fácil e conversável",
                    durationMin = 40,
                    rationale = "Base.",
                    ruleIds = listOf("R-PLAN-02"),
                    evidenceIds = listOf("EV-DANIELS-2014"),
                ),
                PlannedSession(
                    date = weekStart.plusDays(5),
                    type = WorkoutType.LONG,
                    title = "Longão",
                    durationMin = 90,
                    rationale = "Longa.",
                    ruleIds = listOf("R-PLAN-03"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                ),
            ),
            weeklyMinutes = 130,
            longRunMinutes = 90,
            qualityCount = 0,
            rationale = "Semana original.",
            confidence = DataConfidence.MEDIUM,
            ruleIds = listOf("R-PLAN-02"),
            evidenceIds = listOf("EV-DANIELS-2014"),
        )
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TourSpotlightBackTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `system back dismisses the guided layer`() {
        val anchors = TourSpotlightAnchors().apply {
            set(TourSpotlightStep.READINESS, Rect(40f, 300f, 1050f, 700f))
        }
        var skipped = 0
        compose.setContent {
            McTheme(darkTheme = true) {
                Box(modifier = Modifier.size(393.dp, 852.dp)) {
                    TourSpotlightHost(
                        uiState = TutorialUiState(
                            seen = true,
                            spotlightState = TourSpotlightState.RUNNING,
                            spotlightStep = 0,
                        ),
                        anchors = anchors,
                        onAdvance = {},
                        onSkipAll = { skipped++ },
                        onAnchorMissing = {},
                    )
                }
            }
        }
        compose.waitForIdle()

        compose.activity.onBackPressedDispatcher.onBackPressed()

        assertThat(skipped).isEqualTo(1)
    }
}
