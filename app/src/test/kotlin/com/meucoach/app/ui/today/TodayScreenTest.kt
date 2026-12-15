package com.meucoach.app.ui.today

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.meucoach.app.ui.replan.ReplanUiState
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.SessionDayPreferences
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 11, 4)
    private val availability = mapOf(
        DayOfWeek.MONDAY to 40,
        DayOfWeek.TUESDAY to 40,
        DayOfWeek.WEDNESDAY to 40,
        DayOfWeek.THURSDAY to 40,
        DayOfWeek.FRIDAY to 40,
        DayOfWeek.SATURDAY to 90,
        DayOfWeek.SUNDAY to 60,
    )

    @Test
    fun `adjust days opens the week sheet from the current plan card`() {
        val submitted = mutableListOf<SessionDayPreferences>()
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onDemoAction = {},
                    state = demoTodayUiState(today).copy(plan = planWithFuture()),
                    availabilityMinutes = availability,
                    onDayPreferences = { submitted += it },
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Ajustar dias"))
        compose.onNodeWithTag("plan-adjust-days").performClick()

        compose.onNodeWithTag("week-day-pref-sheet").assertIsDisplayed()
        compose.onNodeWithTag("week-day-pref-preview").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("week-day-pref-apply").assertIsDisplayed()
    }

    @Test
    fun `adjust days stays hidden without future days`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onDemoAction = {},
                    state = demoTodayUiState(today).copy(plan = planWithoutFuture()),
                    availabilityMinutes = availability,
                    onDayPreferences = {},
                )
            }
        }

        compose.onNodeWithTag("plan-adjust-days").assertDoesNotExist()
    }

    @Test
    fun `submitting the sheet forwards the preference and keeps the sheet loading`() {
        val submitted = mutableListOf<SessionDayPreferences>()
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onDemoAction = {},
                    state = demoTodayUiState(today).copy(plan = planWithFuture()),
                    availabilityMinutes = availability,
                    onDayPreferences = { submitted += it },
                )
            }
        }

        compose.onNodeWithTag("today-list").performScrollToNode(hasText("Ajustar dias"))
        compose.onNodeWithTag("plan-adjust-days").performClick()
        compose.onNodeWithTag("day-pref-long-SUNDAY").performScrollTo().performClick()
        compose.onNodeWithTag("week-day-pref-apply").performClick()

        assertThat(submitted).containsExactly(
            SessionDayPreferences(
                longRunDay = DayOfWeek.SUNDAY,
                qualityDays = setOf(DayOfWeek.THURSDAY),
            ),
        )
        compose.onNodeWithTag("week-day-pref-sheet").assertIsDisplayed()
        compose.onNodeWithTag("week-day-pref-loading-status").assertIsDisplayed()
        compose.onNodeWithTag("week-day-pref-apply").assertIsNotEnabled()
    }

    @Test
    fun `cancel closes the sheet without submitting`() {
        val submitted = mutableListOf<SessionDayPreferences>()
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onDemoAction = {},
                    state = demoTodayUiState(today).copy(plan = planWithFuture()),
                    availabilityMinutes = availability,
                    onDayPreferences = { submitted += it },
                )
            }
        }

        compose.onNodeWithTag("today-list").performScrollToNode(hasText("Ajustar dias"))
        compose.onNodeWithTag("plan-adjust-days").performClick()
        compose.onNodeWithText("Cancelar").performClick()

        assertThat(submitted).isEmpty()
        compose.onNodeWithTag("week-day-pref-sheet").assertDoesNotExist()
    }

    @Test
    fun `changing the default closes the sheet and opens the profile editor`() {
        var opened = false
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onDemoAction = {},
                    state = demoTodayUiState(today).copy(plan = planWithFuture()),
                    availabilityMinutes = availability,
                    onOpenProfileDayPreferences = { opened = true },
                )
            }
        }

        compose.onNodeWithTag("today-list").performScrollToNode(hasText("Ajustar dias"))
        compose.onNodeWithTag("plan-adjust-days").performClick()
        compose.onNodeWithTag("week-day-pref-default").performClick()

        assertThat(opened).isTrue()
        compose.onNodeWithTag("week-day-pref-sheet").assertDoesNotExist()
    }

    @Test
    fun `the plan explanation offers the week adjustment`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onDemoAction = {},
                    state = demoTodayUiState(today).copy(plan = planWithFuture()),
                    availabilityMinutes = availability,
                    onDayPreferences = {},
                )
            }
        }

        compose.onNodeWithTag("today-list").performScrollToNode(hasText("Por que este plano?"))
        compose.onNodeWithTag("plan-explanation-link").performClick()
        compose.onNodeWithTag("explanation-adjust-days").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("explanation-adjust-days").performClick()

        compose.onNodeWithTag("week-day-pref-sheet").assertIsDisplayed()
    }

    @Test
    fun `the plan explanation hides the adjustment without future days`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onDemoAction = {},
                    state = demoTodayUiState(today).copy(plan = planWithoutFuture()),
                    availabilityMinutes = availability,
                    onDayPreferences = {},
                )
            }
        }

        compose.onNodeWithTag("today-list").performScrollToNode(hasText("Por que este plano?"))
        compose.onNodeWithTag("plan-explanation-link").performClick()
        compose.onNodeWithTag("explanation-adjust-days").assertDoesNotExist()
    }

    @Test
    fun `replan state still renders next to the new action`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onDemoAction = {},
                    state = demoTodayUiState(today).copy(plan = planWithFuture()),
                    replan = ReplanUiState(planVersion = 2, message = "Semana ajustada."),
                    availabilityMinutes = availability,
                    onReplanRequest = {},
                    onDayPreferences = {},
                )
            }
        }

        compose.onNodeWithTag("today-list").performScrollToNode(hasText("Ajustar dias"))
        compose.onNodeWithTag("plan-adjust-days").assertIsDisplayed()
        compose.onNodeWithTag("plan-replan").assertIsDisplayed()
    }

    @Test
    fun `future sessions offer moving the training to another day`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onDemoAction = {},
                    state = demoTodayUiState(today).copy(plan = planWithFuture()),
                    availabilityMinutes = availability,
                    onDayPreferences = {},
                    onMoveSession = { _, _, _ -> },
                )
            }
        }

        val thursday = today.plusDays(1)
        compose.onNodeWithTag("today-list").performScrollToNode(hasText("Mudar de dia"))
        compose.onNodeWithTag("plan-move-$thursday").assertIsDisplayed()
        compose.onNodeWithTag("plan-move-$today").assertDoesNotExist()
    }

    @Test
    fun `submitting the move sheet forwards the exact duration and keeps the sheet loading`() {
        val submitted = mutableListOf<Triple<LocalDate, LocalDate, Int?>>()
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onDemoAction = {},
                    state = demoTodayUiState(today).copy(plan = planWithFuture()),
                    availabilityMinutes = availability,
                    onDayPreferences = {},
                    onMoveSession = { from, to, target -> submitted += Triple(from, to, target) },
                )
            }
        }

        val thursday = today.plusDays(1)
        val friday = today.plusDays(2)
        compose.onNodeWithTag("today-list").performScrollToNode(hasText("Mudar de dia"))
        compose.onNodeWithTag("plan-move-$thursday").performClick()

        compose.onNodeWithTag("move-session-sheet").assertIsDisplayed()
        compose.onNodeWithTag("move-session-dest-$friday").performScrollTo().performClick()
        compose.onNodeWithTag("move-session-apply").performScrollTo().performClick()

        assertThat(submitted).hasSize(1)
        assertThat(submitted.single().first).isEqualTo(thursday)
        assertThat(submitted.single().second).isEqualTo(friday)
        compose.onNodeWithTag("move-session-sheet").assertIsDisplayed()
        compose.onNodeWithTag("move-session-loading-status").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("move-session-apply").assertIsNotEnabled()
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
                    date = weekStart.plusDays(3),
                    type = WorkoutType.QUALITY,
                    title = "Tempo",
                    durationMin = 30,
                    rationale = "Forte.",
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
            weeklyMinutes = 160,
            longRunMinutes = 90,
            qualityCount = 1,
            rationale = "Semana original.",
            confidence = DataConfidence.MEDIUM,
            ruleIds = listOf("R-PLAN-02"),
            evidenceIds = listOf("EV-DANIELS-2014"),
        )
    }

    private fun planWithoutFuture(): WeeklyPlan {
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
                    evidenceIds = listOf("EV-SEILER-2010"),
                    status = SessionStatus.DONE,
                    completionEvidence = com.meucoach.core.model.CompletionEvidence.MANUAL,
                ),
            ),
            weeklyMinutes = 40,
            longRunMinutes = null,
            qualityCount = 0,
            rationale = "Semana original.",
            confidence = DataConfidence.MEDIUM,
            ruleIds = listOf("R-PLAN-02"),
            evidenceIds = listOf("EV-DANIELS-2014"),
        )
    }
}
