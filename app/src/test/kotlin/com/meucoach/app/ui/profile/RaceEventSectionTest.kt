package com.meucoach.app.ui.profile

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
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
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.meucoach.app.ui.today.CycleOverviewFixtures
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.cycle.CycleOverview
import com.meucoach.core.domain.race.RacePredictionResult
import com.meucoach.core.domain.race.RaceTargetProjection
import com.meucoach.core.domain.race.RaceTargetProjector
import com.meucoach.core.domain.race.RaceTimePredictor
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.RaceCompletionSource
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.RaceEvent
import com.meucoach.core.model.RaceStatus
import com.meucoach.core.model.VdotSource
import com.meucoach.core.model.WeeklyAvailability
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RaceEventSectionTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 11, 6)

    @Test
    fun `shows the vdot race prediction with range and confidence`() {
        val event = plannedEvent()
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(
                        events = listOf(event),
                        projection = RaceTargetProjector.project(event.distance, event.targetTimeSec),
                        prediction = RaceTimePredictor.predict(calibratedProfile(), event.distance, today),
                        athlete = calibratedProfile(),
                    ),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-prediction"))
        compose.onNodeWithText("PREVISÃO DE REFERÊNCIA").assertIsDisplayed()
        compose.onNodeWithText("Tempo previsto").assertIsDisplayed()
        compose.onNodeWithText("1:04:27").assertIsDisplayed()
        compose.onNodeWithText("1:02:31–1:06:23").assertIsDisplayed()
        compose.onNodeWithText("Confiança alta").assertIsDisplayed()
        compose.onNodeWithTag("race-prediction-confidence").assertIsDisplayed()
        compose.onNodeWithText("Previsão de referência, não", substring = true).assertIsDisplayed()
        compose.onNodeWithText("R-RACE-03", substring = true).assertDoesNotExist()
        compose.onNodeWithText("EV-", substring = true).assertDoesNotExist()
    }

    @Test
    fun `shows the explicit gap between the goal and the current prediction`() {
        val event = plannedEvent()
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(
                        events = listOf(event),
                        projection = RaceTargetProjector.project(event.distance, event.targetTimeSec),
                        prediction = RaceTimePredictor.predict(calibratedProfile(), event.distance, today),
                        athlete = calibratedProfile(),
                    ),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-prediction-gap-note"))
        compose.onNodeWithTag("race-prediction-gap").assertIsDisplayed()
        compose.onNodeWithText("Meta × previsão").assertIsDisplayed()
        compose.onNodeWithText("mais rápida · ambiciosa", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("race-prediction-gap-note").assertIsDisplayed()
        compose.onNodeWithText("O ritmo do plano usa a previsão, não a meta.").assertIsDisplayed()
    }

    @Test
    fun `goal gap label and value keep a readable gap`() {
        val event = plannedEvent()
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(
                        events = listOf(event),
                        projection = RaceTargetProjector.project(event.distance, event.targetTimeSec),
                        prediction = RaceTimePredictor.predict(calibratedProfile(), event.distance, today),
                        athlete = calibratedProfile(),
                    ),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-prediction-gap"))
        val label = compose.onNodeWithTag("race-prediction-gap-label").getBoundsInRoot()
        val value = compose.onNodeWithTag("race-prediction-gap").getBoundsInRoot()
        assertThat(value.left.value).isGreaterThanOrEqualTo(label.right.value + 11f)
    }

    @Test
    fun `explains when the race prediction is unavailable`() {
        val event = plannedEvent()
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(
                        events = listOf(event),
                        prediction = RaceTimePredictor.predict(profile(), event.distance, today),
                    ),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-prediction-unavailable"))
        compose.onNodeWithText("Sem previsão: calibre com uma prova", substring = true).assertIsDisplayed()
    }

    @Test
    fun `shows the planned race and its declared target reference`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(
                        events = listOf(plannedEvent()),
                        projection = RaceTargetProjector.project(RaceDistance.TEN_K, 3_000),
                    ),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithText("10 km").assertIsDisplayed()
        compose.onNodeWithText("14/03/2027").assertIsDisplayed()
        compose.onNodeWithText("Tempo alvo").assertIsDisplayed()
        compose.onNodeWithText("50:00", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-projection"))
        compose.onNodeWithText("REFERÊNCIA DA META").assertIsDisplayed()
        compose.onNodeWithText("5:00/km").assertIsDisplayed()
        compose.onNodeWithText("4:51–5:09/km").assertIsDisplayed()
        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-splits-open"))
        compose.onNodeWithTag("race-splits-open").performClick()
        compose.onNodeWithText("1 km · 5:00").assertIsDisplayed()
        compose.onNodeWithTag("race-splits-close").performClick()
        compose.onNodeWithText("Planejada").assertIsDisplayed()
        compose.onNodeWithTag("race-profile-complete").assertIsDisplayed()
    }

    @Test
    fun `without a target time the reference is not invented`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = listOf(plannedEvent().copy(targetTimeSec = null))),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onAllNodesWithText("REFERÊNCIA DA META").assertCountEquals(0)
        compose.onAllNodesWithText("Ver passagens por km").assertCountEquals(0)
    }

    @Test
    fun `creates a race with the four supported distances`() {
        var saved: Triple<RaceDistance, LocalDate, Int?>? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = emptyList()),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                    onRaceSave = { distance, date, time -> saved = Triple(distance, date, time) },
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("race-add").performClick()
        compose.onNodeWithTag("race-distance-preset-five_k").performClick()
        compose.onNodeWithTag("race-distance-preset-five_k").assertIsSelected()
        compose.onNodeWithTag("race-date").performTextInput("14032027")
        compose.onNodeWithTag("race-date").assertTextContains("14/03/2027")
        compose.onNodeWithTag("race-time-minutes").performTextInput("25")
        compose.onNodeWithTag("race-time-seconds").performTextInput("00")
        compose.onNodeWithTag("race-save").performClick()

        assertThat(saved).isEqualTo(Triple(RaceDistance.FIVE_K, LocalDate.of(2027, 3, 14), 1_500))
    }

    @Test
    fun `chooses hours and applies the hours mask`() {
        var saved: Triple<RaceDistance, LocalDate, Int?>? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = emptyList()),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                    onRaceSave = { distance, date, time -> saved = Triple(distance, date, time) },
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("race-add").performClick()
        compose.onNodeWithTag("race-time-mask").assertTextEquals("Formato mm:ss")
        compose.onNodeWithTag("race-time-unit-hours").performClick()
        compose.onNodeWithTag("race-time-mask").assertTextEquals("Formato h:mm:ss")
        compose.onNodeWithTag("race-time-hours").performTextInput("1")
        compose.onNodeWithTag("race-time-minutes").performTextInput("02")
        compose.onNodeWithTag("race-time-seconds").performTextInput("03")
        compose.onNodeWithTag("race-date").performTextInput("14032027")
        compose.onNodeWithTag("race-save").performClick()

        assertThat(saved).isEqualTo(Triple(RaceDistance.TEN_K, LocalDate.of(2027, 3, 14), 3_723))
    }

    @Test
    fun `converts minutes to hours when the unit changes`() {
        var saved: Triple<RaceDistance, LocalDate, Int?>? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = emptyList()),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                    onRaceSave = { distance, date, time -> saved = Triple(distance, date, time) },
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("race-add").performClick()
        compose.onNodeWithTag("race-time-minutes").performTextInput("90")
        compose.onNodeWithTag("race-time-seconds").performTextInput("30")
        compose.onNodeWithTag("race-time-unit-hours").performClick()

        compose.onNodeWithTag("race-time-hours").assertTextContains("1")
        compose.onNodeWithTag("race-time-minutes").assertTextContains("30")
        compose.onNodeWithTag("race-time-seconds").assertTextContains("30")

        compose.onNodeWithTag("race-date").performTextInput("14032027")
        compose.onNodeWithTag("race-save").performClick()

        assertThat(saved).isEqualTo(Triple(RaceDistance.TEN_K, LocalDate.of(2027, 3, 14), 5_430))
    }

    @Test
    fun `edits the active race and keeps the declared time optional`() {
        var saved: Triple<RaceDistance, LocalDate, Int?>? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = listOf(plannedEvent())),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                    onRaceSave = { distance, date, time -> saved = Triple(distance, date, time) },
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("race-edit").performClick()
        compose.onNodeWithTag("race-time-minutes").performTextClearance()
        compose.onNodeWithTag("race-time-seconds").performTextClearance()
        compose.onNodeWithTag("race-save").performClick()

        assertThat(saved).isEqualTo(Triple(RaceDistance.TEN_K, LocalDate.of(2027, 3, 14), null))
    }

    @Test
    fun `completes without an activity and confirms cancel and no-show`() {
        var completed: String? = "not-called"
        var cancelled = false
        var noShow = false
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = listOf(plannedEvent())),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                    onRaceComplete = { activityId -> completed = activityId },
                    onRaceCancel = { cancelled = true },
                    onRaceNoShow = { noShow = true },
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("race-profile-complete").performClick()
        compose.onNodeWithText("Concluir sem corrida").assertIsDisplayed()
        compose.onNodeWithTag("race-profile-confirm").performClick()
        assertThat(completed).isNull()
        compose.onNodeWithTag("race-complete-dismiss").performClick()
        compose.onNodeWithTag("race-profile-complete-dialog").assertDoesNotExist()

        compose.onNodeWithTag("race-profile-cancel").performClick()
        compose.onNodeWithText("Cancelar prova?").assertIsDisplayed()
        compose.onNodeWithTag("race-cancel-dismiss").performClick()
        assertThat(cancelled).isFalse()
        compose.onNodeWithTag("race-profile-cancel").performClick()
        compose.onNodeWithTag("race-cancel-confirm").performClick()
        assertThat(cancelled).isTrue()

        compose.onNodeWithTag("race-profile-no-show").performClick()
        compose.onNodeWithText("Registrar que não compareceu?").assertIsDisplayed()
        compose.onNodeWithTag("race-noshow-dismiss").performClick()
        assertThat(noShow).isFalse()
        compose.onNodeWithTag("race-profile-no-show").performClick()
        compose.onNodeWithTag("race-noshow-confirm").performClick()
        assertThat(noShow).isTrue()
    }

    @Test
    fun `complete dialog selects a linked run and confirms with primary action`() {
        var completed: String? = "not-called"
        val activities = listOf(RaceActivityOption("activity-1", "Corrida · 10,0 km", "07:00:00"))
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = listOf(plannedEvent()), activities = activities),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                    onRaceComplete = { activityId -> completed = activityId },
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("race-profile-complete").performClick()
        compose.onNodeWithText("Concluir sem corrida").assertIsDisplayed()
        compose.onNodeWithTag("race-profile-activity-activity-1").performClick()
        compose.onNodeWithText("Selecionada").assertIsDisplayed()
        compose.onNodeWithText("Concluir com corrida").assertIsDisplayed()
        compose.onNodeWithTag("race-profile-confirm").performClick()

        assertThat(completed).isEqualTo("activity-1")
    }

    @Test
    fun `complete dialog dismisses without completing and toggling clears the selection`() {
        var completed: String? = "not-called"
        val activities = listOf(RaceActivityOption("activity-1", "Corrida · 10,0 km", "07:00:00"))
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = listOf(plannedEvent()), activities = activities),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                    onRaceComplete = { activityId -> completed = activityId },
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("race-profile-complete").performClick()
        compose.onNodeWithTag("race-complete-dismiss").performClick()
        compose.onNodeWithTag("race-profile-complete-dialog").assertDoesNotExist()
        assertThat(completed).isEqualTo("not-called")

        compose.onNodeWithTag("race-profile-complete").performClick()
        compose.onNodeWithTag("race-profile-activity-activity-1").performClick()
        compose.onNodeWithText("Concluir com corrida").assertIsDisplayed()
        compose.onNodeWithTag("race-profile-activity-activity-1").performClick()
        compose.onNodeWithText("Concluir sem corrida").assertIsDisplayed()
        compose.onNodeWithTag("race-profile-confirm").performClick()

        assertThat(completed).isNull()
    }

    @Test
    fun `race actions are disabled while a write is applying`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(
                        events = listOf(plannedEvent()),
                        isRaceActionApplying = true,
                    ),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("race-profile-complete").assertIsNotEnabled()
        compose.onNodeWithTag("race-edit").assertIsNotEnabled()
        compose.onNodeWithTag("race-profile-no-show").assertIsNotEnabled()
        compose.onNodeWithTag("race-profile-cancel").assertIsNotEnabled()
    }

    @Test
    fun `keeps resolved events in history without edit actions`() {
        val completed = plannedEvent().copy(
            status = com.meucoach.core.model.RaceStatus.COMPLETED,
            resolvedAt = Instant.parse("2027-03-14T12:00:00Z"),
        )
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = listOf(completed)),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithText("HISTÓRICO").assertIsDisplayed()
        compose.onNodeWithText("Concluída").assertIsDisplayed()
        compose.onAllNodesWithText("Editar").assertCountEquals(0)
    }

    @Test
    fun `an inferred completion exposes the correction action in history`() {
        var undone: String? = null
        val completed = plannedEvent().copy(
            status = RaceStatus.COMPLETED,
            resolvedAt = Instant.parse("2027-03-14T12:00:00Z"),
            activityId = "activity-1",
            completionSource = RaceCompletionSource.AUTO_IMPORT,
        )
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = listOf(completed)),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                    onRaceUndoAutoCompletion = { undone = it },
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithText("Concluída pela corrida importada.").assertExists()
        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-undo-auto-race-1"))
        compose.onNodeWithTag("race-undo-auto-race-1").performClick()

        assertThat(undone).isEqualTo("race-1")
    }

    @Test
    fun `race card shows the cycle summary and opens the same sheet`() {
        val event = plannedEvent()
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(
                        events = listOf(event),
                        cycleOverview = CycleOverviewFixtures.overview(RaceDistance.TEN_K),
                    ),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("cycle-summary"))
        compose.onNodeWithTag("cycle-summary").assertIsDisplayed()
        compose.onNodeWithText("Prova em 5 semanas").assertIsDisplayed()
        compose.onNodeWithTag("cycle-summary-open").performClick()
        compose.onNodeWithTag("cycle-sheet").assertIsDisplayed()
        compose.onNodeWithText("10 km · 10 de janeiro").assertExists()
    }

    @Test
    fun `planned race with a cycle error shows the neutral note and opens the failed sheet`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(
                        events = listOf(plannedEvent()),
                        cycleOverviewError = true,
                    ),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("cycle-error"))
        compose.onNodeWithTag("cycle-error").assertIsDisplayed()
        compose.onNodeWithText(
            "Não foi possível calcular o caminho da prova agora. O card da prova segue valendo.",
        ).assertIsDisplayed()
        compose.onNodeWithTag("cycle-error").performClick()

        compose.onNodeWithTag("cycle-sheet").assertIsDisplayed()
        compose.onNodeWithText(
            "Não foi possível calcular o caminho. O plano da semana continua valendo.",
        ).assertIsDisplayed()
    }

    @Test
    fun `planned race without a cycle error does not show the cycle error note`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = listOf(plannedEvent())),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("cycle-error").assertDoesNotExist()
    }

    @Test
    fun `cycle error note does not appear without a planned race`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = emptyList(), cycleOverviewError = true),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("cycle-error").assertDoesNotExist()
        compose.onNodeWithTag("race-add").assertIsDisplayed()
    }

    @Test
    fun `creates a custom 7 km race from the numeric field`() {
        var saved: Triple<RaceDistance, LocalDate, Int?>? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = emptyList()),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                    onRaceSave = { distance, date, time -> saved = Triple(distance, date, time) },
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("race-add").performClick()
        compose.onNodeWithTag("race-distance").performTextClearance()
        compose.onNodeWithTag("race-distance").performTextInput("7")
        compose.onNodeWithTag("race-date").performTextInput("14032027")
        compose.onNodeWithTag("race-save").performClick()

        assertThat(saved).isEqualTo(Triple(RaceDistance(7_000.0), LocalDate.of(2027, 3, 14), null))
    }

    @Test
    fun `accepts a decimal custom distance`() {
        var saved: Triple<RaceDistance, LocalDate, Int?>? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = emptyList()),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                    onRaceSave = { distance, date, time -> saved = Triple(distance, date, time) },
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("race-add").performClick()
        compose.onNodeWithTag("race-distance").performTextClearance()
        compose.onNodeWithTag("race-distance").performTextInput("15,5")
        compose.onNodeWithTag("race-date").performTextInput("14032027")
        compose.onNodeWithTag("race-save").performClick()

        assertThat(saved).isEqualTo(Triple(RaceDistance(15_500.0), LocalDate.of(2027, 3, 14), null))
    }

    @Test
    fun `half marathon preset stores the exact official meters`() {
        var saved: Triple<RaceDistance, LocalDate, Int?>? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = emptyList()),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                    onRaceSave = { distance, date, time -> saved = Triple(distance, date, time) },
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("race-add").performClick()
        compose.onNodeWithTag("race-distance-preset-half_marathon").performClick()
        compose.onNodeWithTag("race-distance").assertTextContains("21,1", substring = true)
        compose.onNodeWithTag("race-date").performTextInput("14032027")
        compose.onNodeWithTag("race-save").performClick()

        assertThat(saved).isEqualTo(Triple(RaceDistance.HALF_MARATHON, LocalDate.of(2027, 3, 14), null))
        assertThat((saved?.first as RaceDistance).meters).isEqualTo(21_097.5)
    }

    @Test
    fun `rejects out of range and over precise distances without saving`() {
        var saved: Triple<RaceDistance, LocalDate, Int?>? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = emptyList()),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                    onRaceSave = { distance, date, time -> saved = Triple(distance, date, time) },
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("race-add").performClick()
        compose.onNodeWithTag("race-date").performTextInput("14032027")
        compose.onNodeWithTag("race-distance").performTextClearance()
        compose.onNodeWithTag("race-distance").performTextInput("43")
        compose.onNodeWithTag("race-save").performClick()
        assertThat(saved).isNull()
        compose.onNodeWithText("Informe uma distância entre 1 e 42,2 km.").assertIsDisplayed()

        compose.onNodeWithTag("race-distance").performTextClearance()
        compose.onNodeWithTag("race-distance").performTextInput("7,55")
        compose.onNodeWithTag("race-save").performClick()
        assertThat(saved).isNull()
        compose.onNodeWithText("Use até uma casa decimal (ex.: 15 ou 15,5).").assertIsDisplayed()

        compose.onNodeWithTag("race-distance").performTextClearance()
        compose.onNodeWithTag("race-distance").performTextInput("7")
        compose.onNodeWithTag("race-save").performClick()
        assertThat(saved).isEqualTo(Triple(RaceDistance(7_000.0), LocalDate.of(2027, 3, 14), null))
    }

    @Test
    fun `editing a half marathon keeps the exact official meters`() {
        var saved: Triple<RaceDistance, LocalDate, Int?>? = null
        val event = plannedEvent().copy(distance = RaceDistance.HALF_MARATHON)
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = listOf(event)),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                    onRaceSave = { distance, date, time -> saved = Triple(distance, date, time) },
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("race-edit").performClick()
        compose.onNodeWithTag("race-distance").assertTextContains("21,1", substring = true)
        compose.onNodeWithTag("race-save").performClick()

        assertThat(saved).isEqualTo(Triple(RaceDistance.HALF_MARATHON, LocalDate.of(2027, 3, 14), 3_000))
        assertThat((saved?.first as RaceDistance).meters).isEqualTo(21_097.5)
    }

    @Test
    fun `race card shows numeric labels instead of half marathon and marathon names`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = listOf(plannedEvent().copy(distance = RaceDistance(15_000.0)))),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithText("15 km").assertIsDisplayed()
        compose.onAllNodesWithText("Meia maratona").assertCountEquals(0)
        compose.onAllNodesWithText("Maratona").assertCountEquals(0)
    }

    @Test
    fun `distance presets keep 48 dp touch targets`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = emptyList()),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("race-add").performClick()

        RaceDistance.PRESETS.forEach { preset ->
            val bounds = compose
                .onNodeWithTag("race-distance-preset-${preset.name.lowercase()}")
                .getBoundsInRoot()
            assertThat(bounds.bottom.value - bounds.top.value).isGreaterThanOrEqualTo(48f)
        }
    }

    @Test
    fun `race form saves with primary action and neutral cancel in reading order`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = emptyList()),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("race-add").performClick()

        compose.onNodeWithTag("race-save").assertIsDisplayed()
        compose.onNodeWithTag("race-cancel").assertIsDisplayed()
        compose.onNodeWithText("Salvar").assertIsDisplayed()
        compose.onNodeWithText("Cancelar").assertIsDisplayed()
        val cancel = compose.onNodeWithTag("race-cancel").getBoundsInRoot()
        val save = compose.onNodeWithTag("race-save").getBoundsInRoot()
        assertThat(cancel.left.value).isLessThan(save.left.value)
        assertThat(save.bottom.value - save.top.value).isGreaterThanOrEqualTo(48f)
        assertThat(cancel.bottom.value - cancel.top.value).isGreaterThanOrEqualTo(48f)

        compose.onNodeWithTag("race-cancel").performClick()
        compose.onNodeWithTag("race-form").assertDoesNotExist()
    }

    @Test
    fun `time field hides the technical mask word in both units`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = emptyList()),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("race-add").performClick()
        compose.onNodeWithTag("race-time-mask").assertTextEquals("Formato mm:ss")
        compose.onNodeWithTag("race-time-unit-hours").performClick()
        compose.onNodeWithTag("race-time-mask").assertTextEquals("Formato h:mm:ss")
        compose.onAllNodesWithText("Máscara", substring = true).assertCountEquals(0)
    }

    @Test
    fun `calendar picker opens from the date field, picks a day and saves`() {
        var saved: Triple<RaceDistance, LocalDate, Int?>? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = emptyList()),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                    onRaceSave = { distance, date, time -> saved = Triple(distance, date, time) },
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("race-add").performClick()
        compose.onNodeWithTag("race-date").performTextInput("14032027")
        compose.onNodeWithContentDescription("Escolher data no calendário").performClick()
        compose.onNodeWithTag("race-date-picker-dialog").assertIsDisplayed()
        compose.onNode(hasText("15", substring = true) and hasText("2027", substring = true))
            .performClick()
        compose.onNodeWithTag("race-date-picker-confirm").performClick()

        compose.onNodeWithTag("race-date").assertTextContains("15/03/2027")
        compose.onNodeWithTag("race-save").performClick()
        assertThat(saved).isEqualTo(Triple(RaceDistance.TEN_K, LocalDate.of(2027, 3, 15), null))
    }

    @Test
    fun `calendar picker defaults to today when the field is empty`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = emptyList()),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("race-add").performClick()
        compose.onNodeWithTag("race-date-picker-open").performClick()
        compose.onNodeWithTag("race-date-picker-confirm").performClick()
        val expected = "%02d/%02d/%04d".format(today.dayOfMonth, today.monthValue, today.year)
        compose.onNodeWithTag("race-date").assertTextContains(expected)
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
    fun `race form scrolls and keeps actions reachable at compact width and 200 percent`() {
        RuntimeEnvironment.setFontScale(2f)
        try {
            compose.setContent {
                McTheme(darkTheme = true) {
                    ProfileContent(
                        state = state(events = emptyList()),
                        onEdit = {},
                        onCalibrate = {},
                        onOpenHealth = {},
                        onManageData = {},
                        onShowTutorial = {},
                    )
                }
            }

            compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
            compose.onNodeWithTag("race-add").performClick()

            compose.onNodeWithTag("race-form-content").assert(hasScrollAction())
            compose.onNodeWithTag("race-date").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("race-time-mask").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("race-save").assertIsDisplayed()
            compose.onNodeWithTag("race-cancel").assertIsDisplayed()
        } finally {
            RuntimeEnvironment.setFontScale(1f)
        }
    }

    @Test
    fun `race form explains the declared goal honestly`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = emptyList()),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("race-add").performClick()
        compose.onNodeWithText("O tempo alvo é declarado por você", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText("não é prescrição nem garantia", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `race form requires a date and shows a field error`() {
        var saved: Triple<RaceDistance, LocalDate, Int?>? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = emptyList()),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                    onRaceSave = { distance, date, time -> saved = Triple(distance, date, time) },
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("race-add").performClick()
        compose.onNodeWithTag("race-save").performClick()

        assertThat(saved).isNull()
        compose.onNodeWithTag("race-date-error", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText("Informe uma data válida no formato dd/mm/aaaa.", useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `race form rejects a race date that is not in the future`() {
        var saved: Triple<RaceDistance, LocalDate, Int?>? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = emptyList()),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                    onRaceSave = { distance, date, time -> saved = Triple(distance, date, time) },
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("race-add").performClick()
        compose.onNodeWithTag("race-date").performTextInput("06112026")
        compose.onNodeWithTag("race-save").performClick()

        assertThat(saved).isNull()
        compose.onNodeWithTag("race-date-error", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText("A prova precisa estar no futuro.", useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `race form shows the time error next to the time field`() {
        var saved: Triple<RaceDistance, LocalDate, Int?>? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state(events = emptyList()),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                    onRaceSave = { distance, date, time -> saved = Triple(distance, date, time) },
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("race-add").performClick()
        compose.onNodeWithTag("race-date").performTextInput("14032027")
        compose.onNodeWithTag("race-time-seconds").performTextInput("60")
        compose.onNodeWithTag("race-save").performClick()

        assertThat(saved).isNull()
        compose.onNodeWithTag("race-time-error").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Use minutos e segundos (0–59), ou deixe vazio.").assertIsDisplayed()
    }

    @Test
    fun `race form stays open on action error and closes when the success tick advances`() {
        var saves = 0
        var current by mutableStateOf(state(events = emptyList()))
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = current,
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                    onRaceSave = { _, _, _ ->
                        saves += 1
                        current = current.copy(
                            raceMessage = if (saves == 1) {
                                "A prova precisa estar no futuro."
                            } else {
                                "Prova salva."
                            },
                            raceSuccessTick = if (saves == 2) current.raceSuccessTick + 1 else current.raceSuccessTick,
                        )
                    },
                )
            }
        }

        compose.onNodeWithTag("profile-list").performScrollToNode(hasTestTag("race-card"))
        compose.onNodeWithTag("race-add").performClick()
        compose.onNodeWithTag("race-date").performTextInput("14032027")
        compose.onNodeWithTag("race-save").performClick()

        compose.onNodeWithTag("race-form").assertIsDisplayed()
        compose.onNodeWithTag("race-dialog-error")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextEquals("A prova precisa estar no futuro.")

        compose.onNodeWithTag("race-save").performClick()
        compose.onNodeWithTag("race-form").assertDoesNotExist()
        compose.onNodeWithTag("profile-list").performScrollToNode(hasText("Prova salva."))
        compose.onNodeWithTag("race-message").assertIsDisplayed()
        compose.onNodeWithText("Prova salva.").assertIsDisplayed()
    }

    private fun state(
        events: List<RaceEvent>,
        projection: RaceTargetProjection? = null,
        prediction: RacePredictionResult? = null,
        athlete: AthleteProfile = profile(),
        cycleOverview: CycleOverview? = null,
        activities: List<RaceActivityOption> = emptyList(),
        raceMessage: String? = null,
        isRaceActionApplying: Boolean = false,
        raceSuccessTick: Long = 0L,
        cycleOverviewError: Boolean = false,
    ) = ProfileUiState(
        isLoading = false,
        profile = athlete,
        today = today,
        raceEvents = events,
        raceActivities = activities,
        raceProjection = projection,
        racePrediction = prediction,
        raceMessage = raceMessage,
        raceSuccessTick = raceSuccessTick,
        isRaceActionApplying = isRaceActionApplying,
        cycleOverview = cycleOverview,
        cycleOverviewError = cycleOverviewError,
    )

    private fun calibratedProfile() = profile().copy(
        vdot = 29.6477,
        vdotSource = VdotSource.PERFORMANCE,
        vdotCalibratedAt = today,
        vdotReferenceDistanceM = 5_000.0,
        vdotReferenceDurationSec = 1_859,
    )

    private fun plannedEvent() = RaceEvent(
        id = "race-1",
        distance = RaceDistance.TEN_K,
        targetDate = LocalDate.of(2027, 3, 14),
        targetTimeSec = 3_000,
        createdAt = Instant.parse("2026-10-01T12:00:00Z"),
        updatedAt = Instant.parse("2026-10-01T12:00:00Z"),
    )

    private fun profile() = ProfileTestFixtures.profile().copy(
        name = null,
        heightCm = null,
        weightKg = null,
        restingHeartRate = null,
        maxHeartRateObserved = null,
        goal = null,
        city = null,
        weeklyAvailability = WeeklyAvailability(
            mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 50),
        ),
    )
}
