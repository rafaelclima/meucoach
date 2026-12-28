package com.meucoach.app.ui.today

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.meucoach.app.ui.replan.ReplanChangeUi
import com.meucoach.app.ui.replan.ReplanSuggestionUi
import com.meucoach.app.ui.replan.ReplanUiState
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.replan.ReplanCause
import com.meucoach.core.domain.replan.ReplanTrigger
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
class TodayReplanFlowTest {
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
    fun `move suggestion is reviewed and accepted inside the same sheet`() {
        var replan by mutableStateOf(ReplanUiState())
        val submissions = mutableListOf<Triple<LocalDate, LocalDate, Int?>>()
        var accepted = false
        val thursday = today.plusDays(1)
        val friday = today.plusDays(2)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
                    availabilityMinutes = availability,
                    replan = replan,
                    onMoveSession = { from, to, target ->
                        submissions += Triple(from, to, target)
                        replan = replan.copy(isLoading = true)
                    },
                    onReplanAccept = {
                        accepted = true
                        replan = replan.copy(isApplying = true)
                    },
                    onReplanDecline = { replan = replan.copy(suggestion = null, message = null) },
                    onReplanDismissSuggestion = { replan = replan.copy(suggestion = null) },
                    onReplanConsumeMessage = { replan = replan.copy(message = null) },
                )
            }
        }

        compose.onNodeWithTag("today-list").performScrollToNode(hasText("Mudar de dia"))
        compose.onNodeWithTag("plan-move-$thursday").performClick()
        compose.onNodeWithTag("move-session-dest-$friday").performScrollTo().performClick()
        compose.onNodeWithTag("move-session-apply").performScrollTo().performClick()

        assertThat(submissions).containsExactly(Triple(thursday, friday, null))
        compose.onNodeWithTag("move-session-sheet").assertIsDisplayed()
        compose.onNodeWithTag("move-session-loading-status").performScrollTo().assertIsDisplayed()

        val suggestion = ReplanUiState(
            isLoading = false,
            explicitResultId = 1,
            suggestion = moveSuggestion(),
        )
        compose.runOnIdle { replan = suggestion }
        compose.waitForIdle()

        compose.onNodeWithTag("move-session-review").assertIsDisplayed()
        compose.onNodeWithText("Sugestão pronta").assertIsDisplayed()
        compose.onNodeWithText("Mover o treino de dia?").assertIsDisplayed()
        compose.onNodeWithTag("replan-suppress").assertDoesNotExist()
        compose.onNodeWithTag("replan-card").assertIsDisplayed()

        compose.onNodeWithTag("replan-accept").performScrollTo().performClick()
        assertThat(accepted).isTrue()
        compose.runOnIdle {
            replan = replan.copy(
                isApplying = false,
                suggestion = null,
                message = "Semana ajustada. O que já passou e o treino de hoje não mudaram.",
            )
        }
        compose.waitForIdle()

        compose.onNodeWithTag("move-session-sheet").assertDoesNotExist()
        assertThat(
            compose.onAllNodesWithText("Semana ajustada", substring = true)
                .fetchSemanticsNodes(),
        ).isNotEmpty()
    }

    @Test
    fun `choosing another day returns to the picker without losing the selection`() {
        var replan by mutableStateOf(ReplanUiState())
        val submissions = mutableListOf<Triple<LocalDate, LocalDate, Int?>>()
        val thursday = today.plusDays(1)
        val friday = today.plusDays(2)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
                    availabilityMinutes = availability,
                    replan = replan,
                    onMoveSession = { from, to, target ->
                        submissions += Triple(from, to, target)
                        replan = replan.copy(isLoading = true)
                    },
                    onReplanDismissSuggestion = { replan = replan.copy(suggestion = null) },
                    onReplanConsumeMessage = { replan = replan.copy(message = null) },
                )
            }
        }

        compose.onNodeWithTag("today-list").performScrollToNode(hasText("Mudar de dia"))
        compose.onNodeWithTag("plan-move-$thursday").performClick()
        compose.onNodeWithTag("move-session-dest-$friday").performScrollTo().performClick()
        compose.onNodeWithTag("move-session-apply").performScrollTo().performClick()
        compose.runOnIdle {
            replan = ReplanUiState(
                explicitResultId = 1,
                suggestion = moveSuggestion(),
            )
        }
        compose.waitForIdle()
        compose.onNodeWithTag("move-session-review").assertIsDisplayed()

        compose.onNodeWithTag("replan-edit-selection").performScrollTo().performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("move-session-sheet").assertIsDisplayed()
        compose.onNodeWithTag("move-session-preview").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("move-session-apply").performScrollTo().assertIsEnabled()

        compose.onNodeWithTag("move-session-apply").performScrollTo().performClick()
        assertThat(submissions).hasSize(2)
        compose.onNodeWithTag("move-session-loading-status").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `failed suggestion stays in the move sheet with the selection intact`() {
        var replan by mutableStateOf(ReplanUiState())
        val thursday = today.plusDays(1)
        val friday = today.plusDays(2)
        val sunday = today.plusDays(4)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
                    availabilityMinutes = availability,
                    replan = replan,
                    onMoveSession = { _, _, _ -> replan = replan.copy(isLoading = true) },
                    onReplanConsumeMessage = { replan = replan.copy(message = null) },
                )
            }
        }

        compose.onNodeWithTag("today-list").performScrollToNode(hasText("Mudar de dia"))
        compose.onNodeWithTag("plan-move-$thursday").performClick()
        compose.onNodeWithTag("move-session-dest-$friday").performScrollTo().performClick()
        compose.onNodeWithTag("move-session-apply").performScrollTo().performClick()

        compose.runOnIdle {
            replan = ReplanUiState(
                explicitResultId = 1,
                message = "Esse dia não pode receber o treino: não cabe na origem.",
            )
        }
        compose.waitForIdle()

        compose.onNodeWithTag("move-session-sheet").assertIsDisplayed()
        compose.onNodeWithTag("move-session-preview").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("move-session-error").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Esse dia não pode receber o treino: não cabe na origem.")
            .assertIsDisplayed()

        compose.onNodeWithTag("move-session-dest-$sunday").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("move-session-error").assertDoesNotExist()
    }

    @Test
    fun `stale acceptance keeps the updated suggestion inside the sheet`() {
        var replan by mutableStateOf(ReplanUiState())
        val thursday = today.plusDays(1)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
                    availabilityMinutes = availability,
                    replan = replan,
                    onMoveSession = { _, _, _ -> },
                    onReplanAccept = { replan = replan.copy(isApplying = true) },
                    onReplanDecline = {},
                    onReplanDismissSuggestion = { replan = replan.copy(suggestion = null) },
                    onReplanConsumeMessage = { replan = replan.copy(message = null) },
                )
            }
        }

        compose.onNodeWithTag("today-list").performScrollToNode(hasText("Mudar de dia"))
        compose.onNodeWithTag("plan-move-$thursday").performClick()
        compose.onNodeWithTag("move-session-dest-${today.plusDays(2)}").performScrollTo().performClick()
        compose.onNodeWithTag("move-session-apply").performScrollTo().performClick()
        compose.runOnIdle {
            replan = ReplanUiState(
                explicitResultId = 1,
                suggestion = moveSuggestion(),
            )
        }
        compose.waitForIdle()
        compose.onNodeWithTag("move-session-review").assertIsDisplayed()

        compose.onNodeWithTag("replan-accept").performScrollTo().performClick()
        compose.runOnIdle {
            replan = replan.copy(
                isApplying = false,
                message = "Os dados mudaram enquanto você decidia. Atualizei a sugestão; confira o que mudou.",
                suggestion = moveSuggestion(headline = "Mover o treino de dia?"),
            )
        }
        compose.waitForIdle()

        compose.onNodeWithTag("move-session-review").assertIsDisplayed()
        compose.onNodeWithTag("replan-message").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Os dados mudaram", substring = true).assertIsDisplayed()
    }

    @Test
    fun `adjust days reviews and declines inside the same sheet`() {
        var replan by mutableStateOf(ReplanUiState())
        val submitted = mutableListOf<SessionDayPreferences>()
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
                    availabilityMinutes = availability,
                    replan = replan,
                    onDayPreferences = {
                        submitted += it
                        replan = replan.copy(isLoading = true)
                    },
                    onReplanDecline = { replan = replan.copy(suggestion = null, message = null) },
                    onReplanDismissSuggestion = { replan = replan.copy(suggestion = null) },
                    onReplanConsumeMessage = { replan = replan.copy(message = null) },
                )
            }
        }

        compose.onNodeWithTag("today-list").performScrollToNode(hasText("Ajustar dias"))
        compose.onNodeWithTag("plan-adjust-days").performClick()
        compose.onNodeWithTag("day-pref-long-SUNDAY").performScrollTo().performClick()
        compose.onNodeWithTag("week-day-pref-apply").performClick()
        assertThat(submitted).hasSize(1)
        compose.onNodeWithTag("week-day-pref-loading-status").assertIsDisplayed()
        compose.onNodeWithTag("week-day-pref-apply").assertIsNotEnabled()

        compose.runOnIdle {
            replan = ReplanUiState(
                explicitResultId = 1,
                suggestion = dayPreferenceSuggestion(),
            )
        }
        compose.waitForIdle()

        compose.onNodeWithTag("week-day-pref-review").assertIsDisplayed()
        compose.onNodeWithText("Ajustar os dias desta semana?").assertIsDisplayed()
        compose.onNodeWithTag("replan-decline").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("week-day-pref-sheet").assertDoesNotExist()
        compose.onNodeWithTag("week-day-pref-review").assertDoesNotExist()
    }

    @Test
    fun `replan week shows loading and result in a request sheet`() {
        var replan by mutableStateOf(ReplanUiState())
        var requested = false
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
                    availabilityMinutes = availability,
                    replan = replan,
                    onReplanRequest = {
                        requested = true
                        replan = replan.copy(isLoading = true)
                    },
                    onReplanDecline = { replan = replan.copy(suggestion = null, message = null) },
                    onReplanDismissSuggestion = { replan = replan.copy(suggestion = null) },
                    onReplanConsumeMessage = { replan = replan.copy(message = null) },
                )
            }
        }

        compose.onNodeWithTag("today-list").performScrollToNode(hasTestTag("plan-more-actions"))
        compose.onNodeWithTag("plan-more-actions").performClick()
        compose.onNodeWithTag("today-list").performScrollToNode(hasText("Replanejar semana"))
        compose.onNodeWithTag("plan-replan").performClick()
        assertThat(requested).isTrue()
        compose.onNodeWithTag("replan-request-sheet").assertIsDisplayed()
        compose.onNodeWithTag("replan-request-loading").assertIsDisplayed()
        compose.onNodeWithTag("replan-request-cancel").assertIsDisplayed()

        compose.runOnIdle {
            replan = ReplanUiState(
                explicitResultId = 1,
                suggestion = ReplanSuggestionUi(
                    versionFrom = 1,
                    versionTo = 2,
                    trigger = ReplanTrigger.USER_REQUEST,
                    causes = listOf(ReplanCause.USER_REQUEST),
                    headline = "Reorganizar o resto da semana?",
                    body = "O que já passou e o treino de hoje ficam como estão.",
                    changes = listOf(change()),
                    confidence = DataConfidence.MEDIUM,
                ),
            )
        }
        compose.waitForIdle()

        compose.onNodeWithTag("replan-request-sheet").assertIsDisplayed()
        compose.onNodeWithText("Sugestão pronta").assertIsDisplayed()
        compose.onNodeWithText("Reorganizar o resto da semana?").assertIsDisplayed()
        compose.onNodeWithTag("replan-decline").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("replan-request-sheet").assertDoesNotExist()
    }

    @Test
    fun `replan week explains a refusal inside the request sheet`() {
        var replan by mutableStateOf(ReplanUiState())
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
                    availabilityMinutes = availability,
                    replan = replan,
                    onReplanRequest = { replan = replan.copy(isLoading = true) },
                    onReplanConsumeMessage = { replan = replan.copy(message = null) },
                )
            }
        }

        compose.onNodeWithTag("today-list").performScrollToNode(hasTestTag("plan-more-actions"))
        compose.onNodeWithTag("plan-more-actions").performClick()
        compose.onNodeWithTag("today-list").performScrollToNode(hasText("Replanejar semana"))
        compose.onNodeWithTag("plan-replan").performClick()
        compose.runOnIdle {
            replan = ReplanUiState(
                explicitResultId = 1,
                message = "Seu plano já está no limite seguro.",
            )
        }
        compose.waitForIdle()

        compose.onNodeWithTag("replan-request-sheet").assertIsDisplayed()
        compose.onNodeWithText("Sem sugestão agora").assertIsDisplayed()
        compose.onNodeWithText("Seu plano já está no limite seguro.").assertIsDisplayed()
        compose.onNodeWithTag("replan-dismiss-message").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("replan-request-sheet").assertDoesNotExist()
    }

    @Test
    fun `dismissing while loading surfaces the result and reopens the review on demand`() {
        var replan by mutableStateOf(ReplanUiState())
        val thursday = today.plusDays(1)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
                    availabilityMinutes = availability,
                    replan = replan,
                    onMoveSession = { _, _, _ -> replan = replan.copy(isLoading = true) },
                    onReplanDismissSuggestion = { replan = replan.copy(suggestion = null) },
                    onReplanConsumeMessage = { replan = replan.copy(message = null) },
                )
            }
        }

        compose.onNodeWithTag("today-list").performScrollToNode(hasText("Mudar de dia"))
        compose.onNodeWithTag("plan-move-$thursday").performClick()
        compose.onNodeWithTag("move-session-dest-${today.plusDays(2)}").performScrollTo().performClick()
        compose.onNodeWithTag("move-session-apply").performScrollTo().performClick()
        compose.onNodeWithText("Cancelar").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("move-session-sheet").assertDoesNotExist()

        compose.runOnIdle {
            replan = ReplanUiState(
                explicitResultId = 1,
                suggestion = moveSuggestion(),
            )
        }
        compose.waitForIdle()

        compose.onNodeWithText("Sugestão pronta.").assertIsDisplayed()
        compose.onNodeWithText("Ver").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("move-session-review").assertIsDisplayed()
        compose.onNodeWithText("Mover o treino de dia?").assertIsDisplayed()
    }

    private fun moveSuggestion(headline: String = "Mover o treino de dia?") = ReplanSuggestionUi(
        versionFrom = 1,
        versionTo = 2,
        trigger = ReplanTrigger.USER_REQUEST,
        causes = listOf(ReplanCause.DAY_MOVED),
        headline = headline,
        body = "O treino vai para o novo dia com o mesmo tempo, sem aumentar a carga.",
        changes = listOf(change()),
        confidence = DataConfidence.MEDIUM,
    )

    private fun dayPreferenceSuggestion() = ReplanSuggestionUi(
        versionFrom = 1,
        versionTo = 2,
        trigger = ReplanTrigger.USER_REQUEST,
        causes = listOf(ReplanCause.DAY_PREFERENCE_CHANGED),
        headline = "Ajustar os dias desta semana?",
        body = "As próximas semanas já usam sua preferência. Posso reorganizar só os próximos dias desta.",
        changes = listOf(change()),
        confidence = DataConfidence.MEDIUM,
    )

    private fun change() = ReplanChangeUi(
        date = today.plusDays(2),
        kind = com.meucoach.app.application.ReplanChangeKind.MODIFIED,
        kindLabel = "Muda",
        previousLabel = "Tempo · 30 min",
        nextLabel = "Fácil e conversável · 30 min",
    )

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
}
