package com.meucoach.app.ui.today

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.meucoach.app.application.todayState
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.SessionClosureReason
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.CompletionEvidence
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
 * UX-HOJE-21: the day-level treadmill override lives in the workout card as an
 * explicit switch with context, state and consequence next to the targets it
 * changes — never as a loose text button under the weather card.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayTreadmillHeatToggleTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 10, 27)

    @Test
    fun `hot forecast toggle sits in the workout card after the why block and starts off`() {
        var toggled: Boolean? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        header = demoTodayUiState(today).header.copy(
                            cityLabel = "Natal",
                        ),
                        weather = forecast(),
                        workout = demoTodayUiState(today).workout.copy(
                            treadmillHeatOverrideAvailable = true,
                        ),
                    ),
                    onTreadmillHeatOverride = { toggled = it },
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("today-treadmill-toggle"))

        compose.onNodeWithTag("today-treadmill-toggle")
            .assertIsDisplayed()
            .assertIsOff()
            .assert(hasAnyAncestor(hasTestTag("today-workout-card")))
        compose.onNodeWithText("Correr na esteira hoje").assertIsDisplayed()
        compose.onNodeWithText(
            "Calor previsto às 18h: o ajuste de calor será aplicado ao treino de hoje. " +
                "Ative se for correr na esteira.",
        ).assertIsDisplayed()

        val whyBottom = compose.onNodeWithTag("today-why-open", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.bottom
        val toggleTop = compose.onNodeWithTag("today-treadmill-toggle", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.top
        assertThat(toggleTop).isGreaterThanOrEqualTo(whyBottom)

        compose.onNodeWithTag("today-treadmill-toggle").performClick()
        assertThat(toggled).isTrue()
    }

    @Test
    fun `active treadmill override is on and explains the forecast adjustment was not applied`() {
        var toggled: Boolean? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        header = demoTodayUiState(today).header.copy(
                            cityLabel = "Natal",
                        ),
                        weather = forecast(),
                        workout = demoTodayUiState(today).workout.copy(
                            treadmillHeatOverride = true,
                            treadmillHeatOverrideAvailable = true,
                        ),
                    ),
                    onTreadmillHeatOverride = { toggled = it },
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("today-treadmill-toggle"))

        compose.onNodeWithTag("today-treadmill-toggle")
            .assertIsDisplayed()
            .assertIsOn()
        compose.onNodeWithText(
            "Ajuste de calor da previsão não aplicado ao treino de hoje. " +
                "Seu check-in continua valendo.",
        ).assertIsDisplayed()

        compose.onNodeWithTag("today-treadmill-toggle").performClick()
        assertThat(toggled).isFalse()
    }

    @Test
    fun `toggle meets the 48dp touch target`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        weather = forecast(),
                        workout = demoTodayUiState(today).workout.copy(
                            treadmillHeatOverrideAvailable = true,
                        ),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("today-treadmill-toggle"))
        val node = compose.onNodeWithTag("today-treadmill-toggle").fetchSemanticsNode()
        val heightDp = with(compose.density) { node.size.height.toDp() }
        assertThat(heightDp).isGreaterThanOrEqualTo(48.dp)
    }

    @Test
    fun `done session hides the treadmill toggle`() {
        val assembled = todayState(
            checkIn = null,
            plan = plan(SessionStatus.DONE, completionEvidence = CompletionEvidence.MANUAL),
            today = today,
        )
        val state = assembled.copy(
            weather = forecast(),
            workout = assembled.workout.copy(treadmillHeatOverrideAvailable = true),
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        compose.onNodeWithTag("today-treadmill-toggle").assertDoesNotExist()
    }

    @Test
    fun `closed session hides the treadmill toggle`() {
        val assembled = todayState(
            checkIn = null,
            plan = plan(SessionStatus.CLOSED, closure = SessionClosureReason.USER_SKIPPED),
            today = today,
        )
        val state = assembled.copy(
            weather = forecast(),
            workout = assembled.workout.copy(treadmillHeatOverrideAvailable = true),
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        compose.onNodeWithTag("today-treadmill-toggle").assertDoesNotExist()
    }

    @Test
    fun `helper copy falls back cleanly without a forecast hour`() {
        assertThat(treadmillHeatHelperCopy(checked = false, forecastHourLabel = "  ")).isEqualTo(
            "Calor previsto: o ajuste de calor será aplicado ao treino de hoje. " +
                "Ative se for correr na esteira.",
        )
        assertThat(treadmillHeatHelperCopy(checked = true, forecastHourLabel = "18h")).isEqualTo(
            "Ajuste de calor da previsão não aplicado ao treino de hoje. " +
                "Seu check-in continua valendo.",
        )
    }

    private fun forecast() = TodayWeatherUi.Forecast(
        targetHourLabel = "18h",
        temperatureC = 31,
        apparentTemperatureC = 35,
        collectedAtLabel = "15:20",
        stale = false,
    )

    private fun plan(
        status: SessionStatus,
        closure: SessionClosureReason? = null,
        completionEvidence: CompletionEvidence? = null,
    ) = WeeklyPlan(
        weekStart = today.minusDays(1),
        sessions = listOf(
            PlannedSession(
                date = today,
                type = WorkoutType.EASY,
                title = "Rodagem",
                durationMin = 30,
                rationale = "Base aeróbica.",
                ruleIds = listOf("R-PLAN-02"),
                evidenceIds = listOf("EV-SEILER-2010"),
                status = status,
                closureReason = closure,
                completionEvidence = completionEvidence,
            ),
        ),
        weeklyMinutes = 30,
        longRunMinutes = null,
        qualityCount = 0,
        rationale = "Semana base.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-SEILER-2010"),
    )
}
