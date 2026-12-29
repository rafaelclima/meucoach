package com.meucoach.app.ui.today

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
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
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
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
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithoutFuture()),
                    ),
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
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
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
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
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
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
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
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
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
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithoutFuture()),
                    ),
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
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
                    replan = ReplanUiState(planVersion = 2, message = "Semana ajustada."),
                    availabilityMinutes = availability,
                    onReplanRequest = {},
                    onDayPreferences = {},
                )
            }
        }

        compose.onNodeWithTag("today-list").performScrollToNode(hasText("Ajustar dias"))
        compose.onNodeWithTag("plan-adjust-days").assertIsDisplayed()
        compose.onNodeWithTag("today-list").performScrollToNode(hasTestTag("plan-more-actions"))
        compose.onNodeWithTag("plan-more-actions").performClick()
        compose.onNodeWithTag("today-list").performScrollToNode(hasTestTag("plan-replan"))
        compose.onNodeWithTag("plan-replan").assertIsDisplayed()
    }

    @Test
    fun `future sessions offer moving the training to another day`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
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
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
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

    @Test
    @Config(qualifiers = "w393dp-h2000dp-xxhdpi")
    fun `readiness card comes first and the workout follows immediately`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today),
                )
            }
        }

        val greeting = compose.onNodeWithText("Boa tarde, Rafael").fetchSemanticsNode().boundsInRoot
        val readiness = compose.onNodeWithTag("readiness-card").fetchSemanticsNode().boundsInRoot
        val workout = compose.onNodeWithTag("today-workout-card").fetchSemanticsNode().boundsInRoot
        assertThat(readiness.top).isGreaterThanOrEqualTo(greeting.bottom)
        assertThat(workout.top).isGreaterThanOrEqualTo(readiness.bottom)

        // Regressão: nada de "Prontidão" dentro do card de treino (árvore unmerged inclusive).
        compose.onAllNodes(
            hasText("Prontidão", substring = true, ignoreCase = true) and
                hasAnyAncestor(hasTestTag("today-workout-card")),
            useUnmergedTree = true,
        ).assertCountEquals(0)
        compose.onNodeWithTag("today-readiness-summary").assertDoesNotExist()
    }

    @Test
    fun `readiness link opens the readiness explanation`() {
        val explanation = TodayExplanationUi(
            rationale = "Sua prontidão está alta (72/100): sono de 7h30.",
            confidence = DataConfidence.HIGH,
            usedData = listOf("Check-in de hoje"),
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

        compose.onNodeWithTag("today-list").performScrollToNode(hasTestTag("readiness-why-link"))
        compose.onNodeWithTag("readiness-why-link").performClick()

        compose.onNodeWithTag("explanation-title").assertTextEquals("Por que esta prontidão?")

        // Evidências visíveis ao abrir, sem tocar no toggle (M3): título/fonte
        // e os IDs de auditoria já estão na tela.
        compose
            .onNodeWithText("Saw et al., BJSM 2016", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        compose
            .onNodeWithText("EV-SAW-2016", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        compose
            .onNodeWithText("R-READY-01", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        compose
            .onNodeWithText("Ocultar fontes e detalhes técnicos")
            .performScrollTo()
            .assertIsDisplayed()

        // O toggle continua recolhendo.
        compose.onNodeWithTag("explanation-technical-toggle").performScrollTo().performClick()
        compose.onNodeWithText("EV-SAW-2016", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Ver fontes e detalhes técnicos").assertIsDisplayed()
    }

    @Test
    fun `readiness without data says sem dados in the top callout`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        readiness = demoTodayUiState(today).readiness.copy(hasData = false),
                    ),
                )
            }
        }

        compose.onNodeWithTag("today-list").performScrollToNode(hasTestTag("readiness-no-data"))
        compose.onNodeWithTag("readiness-no-data").assertIsDisplayed()
        compose.onNodeWithText("Sem dados").assertIsDisplayed()
        compose.onNodeWithText("Prontidão sem dados").assertDoesNotExist()
    }

    @Test
    fun `error notice shows the message and retry calls onRetry`() {
        var retries = 0
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        errorMessage = "Não foi possível carregar o seu dia.",
                    ),
                    onRetry = { retries++ },
                )
            }
        }

        compose.onNodeWithTag("today-error-card").assertIsDisplayed()
        compose.onNodeWithText("Não foi possível carregar o seu dia.").assertIsDisplayed()

        compose.onNodeWithTag("today-error-retry").performClick()

        assertThat(retries).isEqualTo(1)
    }

    @Test
    @Config(qualifiers = "w393dp-h2000dp-xxhdpi")
    fun `data incomplete notice is a discreet line after the workout`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(dataIncomplete = true),
                )
            }
        }

        compose.onNodeWithTag("today-data-incomplete").assertIsDisplayed()
        compose.onNodeWithText("Dados incompletos agora — seu plano pode ser provisório.")
            .assertIsDisplayed()
        val workout = compose.onNodeWithTag("today-workout-card").fetchSemanticsNode().boundsInRoot
        val notice = compose.onNodeWithTag("today-data-incomplete").fetchSemanticsNode().boundsInRoot
        assertThat(notice.top).isGreaterThanOrEqualTo(workout.bottom)
    }

    @Test
    fun `habitual training time line shows under the date when present`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(habitualTrainingTimeLabel = "18h30"),
                )
            }
        }

        compose.onNodeWithTag("today-habitual-time").assertIsDisplayed()
        compose.onNodeWithText("Seu horário habitual: 18h30").assertIsDisplayed()
    }

    @Test
    fun `habitual training time line is hidden when absent`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today),
                )
            }
        }

        compose.onNodeWithTag("today-habitual-time").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w393dp-h2000dp-xxhdpi")
    fun `pending check-in has no standalone card, the readiness callout remains`() {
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

        compose.onNodeWithTag("checkin-card-pending").assertDoesNotExist()
        compose.onNodeWithTag("readiness-checkin-pending", useUnmergedTree = true).assertExists()

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("readiness-checkin-action"))
        compose.onNodeWithTag("readiness-checkin-action").performClick()

        assertThat(checkedIn).isTrue()
    }

    @Test
    fun `forecast shows as a compact line inside the hero, not as a top card`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        weather = TodayWeatherUi.Forecast(
                            targetHourLabel = "18h",
                            temperatureC = 31,
                            apparentTemperatureC = 35,
                            collectedAtLabel = "15:20",
                            stale = false,
                            hours = listOf(
                                WeatherHourUi(
                                    hourLabel = "18h",
                                    temperatureC = 31,
                                    apparentTemperatureC = 35,
                                    humidityPct = 75,
                                    precipitationPct = 5,
                                    isTarget = true,
                                ),
                            ),
                        ),
                    ),
                )
            }
        }

        compose.onNodeWithTag("today-weather-card").assertDoesNotExist()
        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("today-weather-line"))
        compose.onNodeWithTag("today-weather-line").assertIsDisplayed()
        compose.onNodeWithText("Previsão 18h · 31 °C · sensação 35 °C", useUnmergedTree = true)
            .assertIsDisplayed()
        compose.onNodeWithText("Open-Meteo · coleta 15:20", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithContentDescription(
            "Previsão para 18h. 31 graus Celsius. Sensação de 35 graus. Fonte Open-Meteo, coleta às 15:20.",
        ).assertIsDisplayed()

        compose.onNodeWithTag("today-weather-hourly-open").performClick()

        compose.onNodeWithTag("today-weather-hourly-sheet").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w393dp-h2000dp-xxhdpi")
    fun `without forecast there is no weather line and no unavailable card`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(weather = TodayWeatherUi.Unavailable),
                )
            }
        }

        compose.onNodeWithTag("today-weather-card").assertDoesNotExist()
        compose.onNodeWithTag("today-weather-line").assertDoesNotExist()
        compose.onAllNodesWithText("Sem previsão agora.").assertCountEquals(0)
    }

    @Test
    fun `zero load snapshot still shows base fatigue and balance metrics`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        load = demoTodayUiState(today).load.copy(ctl = 0, atl = 0, tsb = 0),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("load-metrics"))
        compose.onNodeWithTag("load-metrics").assertIsDisplayed()
        compose.onNodeWithText("BASE").assertIsDisplayed()
    }

    @Test
    fun `manual done note states perceived effort without distance pace or zones`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithoutFuture()),
                    ),
                )
            }
        }

        compose.onNodeWithTag("today-list").performScrollToNode(hasTestTag("today-done-note"))
        compose.onNodeWithTag("today-done-note").assertTextEquals(
            "Você já concluiu este treino sem vincular uma corrida. " +
                "Treino manual entra como esforço percebido (fadiga estimada), sem distância, ritmo ou zonas.",
        )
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
