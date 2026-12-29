package com.meucoach.app.ui.guided

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.meucoach.core.data.guided.GuidedPhase
import com.meucoach.core.data.guided.GuidedSessionState
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.WorkoutStep
import com.meucoach.core.model.ActivityModality
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * ADR 0100 §2: the stateless guided player shows the current step and the
 * net/remaining times, and routes pause/resume/finish/cancel to its
 * callbacks — finish always through the RPE dialog, cancel only after an
 * explicit confirmation.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GuidedPlayerScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `running shows the current step, times and pause calls back`() {
        var paused = false
        compose.setContent {
            McTheme(darkTheme = true) {
                GuidedPlayerScreen(
                    state = activeState(GuidedPhase.RUNNING),
                    onPause = { paused = true },
                    onResume = {},
                    onFinishRequest = {},
                    onCancel = {},
                )
            }
        }

        compose.onNodeWithTag("guided-step-label").assertTextEquals("Aqueça 10 min em ritmo leve.")
        compose.onNodeWithTag("guided-net-time").assertTextEquals("02:00")
        compose.onNodeWithTag("guided-step-remaining").assertExists()
        compose.onNodeWithTag("guided-step-progress").assertExists()
        compose.onNodeWithTag("guided-no-gps").assertExists()
        compose.onNodeWithText("Pausar").assertIsDisplayed()

        compose.onNodeWithTag("guided-pause").performClick()
        assertThat(paused).isTrue()
    }

    @Test
    fun `paused shows resume and calls back`() {
        var resumed = false
        compose.setContent {
            McTheme(darkTheme = true) {
                GuidedPlayerScreen(
                    state = activeState(GuidedPhase.PAUSED),
                    onPause = {},
                    onResume = { resumed = true },
                    onFinishRequest = {},
                    onCancel = {},
                )
            }
        }

        compose.onNodeWithTag("guided-phase").assertTextEquals("Pausado")
        compose.onNodeWithText("Retomar").assertIsDisplayed()

        compose.onNodeWithTag("guided-resume").performClick()
        assertThat(resumed).isTrue()
    }

    @Test
    fun `finish asks for RPE before calling back with the chosen value`() {
        var requestedRpe: Int? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                GuidedPlayerScreen(
                    state = activeState(GuidedPhase.RUNNING),
                    onPause = {},
                    onResume = {},
                    onFinishRequest = { requestedRpe = it },
                    onCancel = {},
                )
            }
        }

        compose.onNodeWithTag("guided-finish").performClick()
        compose.onNodeWithTag("guided-finish-dialog").assertIsDisplayed()
        assertThat(requestedRpe).isNull()

        compose.onNodeWithTag("guided-rpe-6").performClick()
        compose.onNodeWithTag("guided-rpe-confirm").performClick()

        assertThat(requestedRpe).isEqualTo(6)
    }

    @Test
    fun `cancel asks for confirmation before calling back`() {
        var cancelled = false
        compose.setContent {
            McTheme(darkTheme = true) {
                GuidedPlayerScreen(
                    state = activeState(GuidedPhase.RUNNING),
                    onPause = {},
                    onResume = {},
                    onFinishRequest = {},
                    onCancel = { cancelled = true },
                )
            }
        }

        compose.onNodeWithTag("guided-cancel").performClick()
        compose.onNodeWithTag("guided-cancel-dialog").assertIsDisplayed()
        assertThat(cancelled).isFalse()

        compose.onNodeWithTag("guided-cancel-dismiss").performClick()
        assertThat(cancelled).isFalse()

        compose.onNodeWithTag("guided-cancel").performClick()
        compose.onNodeWithTag("guided-cancel-confirm").performClick()
        assertThat(cancelled).isTrue()
    }

    @Test
    fun `cues toggle calls back with the flipped value`() {
        var changedTo: Boolean? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                GuidedPlayerScreen(
                    state = activeState(GuidedPhase.RUNNING),
                    onPause = {},
                    onResume = {},
                    onFinishRequest = {},
                    onCancel = {},
                    cuesEnabled = true,
                    onCuesEnabledChange = { changedTo = it },
                )
            }
        }

        compose.onNodeWithText("Cues táteis ao trocar de passo").assertIsDisplayed()
        compose.onNodeWithTag("guided-cues-toggle").performClick()

        assertThat(changedTo).isFalse()
    }

    @Test
    fun `idle shows the empty message`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                GuidedPlayerScreen(
                    state = GuidedUiState.Idle,
                    onPause = {},
                    onResume = {},
                    onFinishRequest = {},
                    onCancel = {},
                )
            }
        }

        compose.onNodeWithTag("guided-idle")
            .assertTextEquals("Nenhuma sessão guiada em andamento.")
    }

    @Test
    fun `estimated distance step shows the estimated time note`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                GuidedPlayerScreen(
                    state = activeState(
                        GuidedPhase.RUNNING,
                        steps = listOf(
                            WorkoutStep(
                                label = "Faça 5 × 1 km no ritmo atual de 5 km (tempo estimado).",
                                durationSec = 1_800,
                                estimated = true,
                            ),
                        ),
                    ),
                    onPause = {},
                    onResume = {},
                    onFinishRequest = {},
                    onCancel = {},
                )
            }
        }

        compose.onNodeWithTag("guided-step-estimated").assertIsDisplayed()
        compose.onNodeWithText("Tempo estimado", substring = true).assertIsDisplayed()
    }

    @Test
    fun `duration step shows no estimated note`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                GuidedPlayerScreen(
                    state = activeState(GuidedPhase.RUNNING),
                    onPause = {},
                    onResume = {},
                    onFinishRequest = {},
                    onCancel = {},
                )
            }
        }

        compose.onNodeWithTag("guided-step-estimated").assertDoesNotExist()
    }

    @Test
    fun `start args round trip keeps the estimated flag`() {
        val args = GuidedStartArgs(
            plannedSessionId = "plan-2026-11-02",
            date = LocalDate.of(2026, 11, 2),
            steps = listOf(
                WorkoutStep(label = "Faça 5 × 1 km (tempo estimado).", durationSec = 1_800, estimated = true),
                WorkoutStep(label = "Corra 10 min.", durationSec = 600),
            ),
            modality = ActivityModality.OUTDOOR,
            totalDurationMin = 45,
        )

        assertThat(guidedStartArgsFromJson(guidedStartArgsToJson(args))).isEqualTo(args)

        val legacy = """{"plannedSessionId":"plan-2026-11-02","date":"2026-11-02",""" +
            """"modality":"OUTDOOR","totalDurationMin":45,""" +
            """"steps":[{"label":"Corra 10 min.","durationSec":600}]}"""
        assertThat(guidedStartArgsFromJson(legacy)?.steps?.single()?.estimated).isFalse()
    }

    private fun activeState(
        phase: GuidedPhase,
        steps: List<WorkoutStep> = listOf(
            WorkoutStep(label = "Aqueça 10 min em ritmo leve.", durationSec = 600),
            WorkoutStep(label = "Corra 10 min.", durationSec = 600),
        ),
    ): GuidedUiState.Active = GuidedUiState.Active(
        snapshot = GuidedSessionState(
            plannedSessionId = "2026-11-02-2026-11-02",
            date = LocalDate.of(2026, 11, 2),
            startedAtEpochMs = 0,
            pauses = emptyList(),
            phase = phase,
            modality = ActivityModality.UNKNOWN,
            updatedAtEpochMs = 0,
            steps = steps,
            totalDurationMin = 20,
        ),
        steps = steps,
        currentStepIndex = 0,
        netElapsedSec = 120,
        stepElapsedSec = 120,
        stepRemainingSec = 480,
        phase = phase,
    )
}
