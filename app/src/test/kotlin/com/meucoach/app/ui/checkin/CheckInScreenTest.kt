package com.meucoach.app.ui.checkin

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.model.DailyCheckIn
import com.meucoach.core.model.HeatLevel
import com.meucoach.core.model.WeatherHeat
import com.meucoach.core.model.WeatherSource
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
class CheckInScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `shows the four questions and saves`() {
        var saved = false
        setContent(loadedState(), onSave = { saved = true })

        compose.onNodeWithText("Como você está hoje?").assertIsDisplayed()
        compose.onNodeWithText("Sono").assertIsDisplayed()
        compose.onNodeWithText("Fadiga").assertIsDisplayed()
        compose.onNodeWithTag("checkin-list").performScrollToNode(hasText("Dor muscular"))
        compose.onNodeWithText("Dor muscular").assertIsDisplayed()
        compose.onNodeWithTag("checkin-list").performScrollToNode(hasText("Estresse"))
        compose.onNodeWithText("Estresse").assertIsDisplayed()
        compose.onNodeWithTag("checkin-save").performClick()

        assertThat(saved).isTrue()
    }

    @Test
    fun `disables save until all four questions are answered`() {
        setContent(
            CheckInUiState(
                isLoading = false,
                date = LocalDate.of(2026, 11, 6),
                form = CheckInForm(sleepQuality = 4, fatigue = 2, soreness = null, stress = 2),
            ),
        )

        compose.onNodeWithTag("checkin-save").assertIsNotEnabled()
    }

    @Test
    fun `shows the middle labels explaining that three is moderate`() {
        setContent(loadedState())

        compose.onNodeWithText("3 é moderado", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Regular").assertIsDisplayed()
        compose.onNodeWithTag("checkin-list").performScrollToNode(hasText("Dor muscular"))
        compose.onAllNodesWithText("Moderada").assertCountEquals(2)
        compose.onNodeWithTag("checkin-list").performScrollToNode(hasText("Moderado"))
        compose.onNodeWithText("Moderado").assertIsDisplayed()
    }

    @Test
    fun `labels an existing check-in as update`() {
        setContent(loadedState().copy(existing = true))

        compose.onNodeWithText("Atualizar check-in").assertIsDisplayed()
    }

    @Test
    fun `shows the forecast caption while the heat prefill is active`() {
        setContent(
            loadedState().copy(
                form = CheckInForm(
                    sleepQuality = 4,
                    fatigue = 2,
                    soreness = 2,
                    stress = 2,
                    heatLevel = HeatLevel.HOT,
                ),
                heatPrefill = HeatHint(WeatherHeat.HOT, "18h", WeatherSource.OPEN_METEO),
            ),
        )

        val list = compose.onNodeWithTag("checkin-list")
        list.performScrollToNode(hasText("Calor pré-preenchido", substring = true))
        compose.onNodeWithText(
            "Calor pré-preenchido pela previsão de 18h (Open-Meteo). Ajuste se necessário.",
        ).assertIsDisplayed()
    }

    @Test
    fun `hides the forecast caption when there is no heat prefill`() {
        setContent(loadedState())

        val list = compose.onNodeWithTag("checkin-list")
        list.performScrollToNode(hasText("Está muito calor?"))
        compose.onAllNodesWithText("Calor pré-preenchido", substring = true).assertCountEquals(0)
    }

    @Test
    fun `updates a score`() {
        var sleep: Int? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                CheckInContent(
                    state = loadedState(),
                    onUpdate = { transform ->
                        sleep = transform(CheckInForm()).sleepQuality
                    },
                    onSave = {},
                    onBack = {},
                )
            }
        }

        compose.onAllNodesWithText("4")[0].performClick()

        assertThat(sleep).isEqualTo(4)
    }

    @Test
    fun `shows recent check-ins`() {
        val today = LocalDate.now()
        setContent(
            loadedState().copy(
                history = listOf(
                    DailyCheckIn(
                        date = today.minusDays(1),
                        sleepQuality = 4,
                        fatigue = 2,
                        soreness = 1,
                        stress = 2,
                        illnessOrInjury = true,
                    ),
                    DailyCheckIn(
                        date = today.minusDays(2),
                        sleepQuality = 3,
                        fatigue = 3,
                        soreness = 2,
                        stress = 3,
                        heatLevel = HeatLevel.HOT,
                    ),
                ),
            ),
        )

        val list = compose.onNodeWithTag("checkin-list")
        list.performScrollToNode(hasText("ÚLTIMOS CHECK-INS"))
        compose.onNodeWithText("ÚLTIMOS CHECK-INS").assertIsDisplayed()
        list.performScrollToNode(hasText("Doente/lesão"))
        compose.onNodeWithText("Doente/lesão").assertIsDisplayed()
        list.performScrollToNode(hasText("Calor"))
        compose.onNodeWithText("Calor").assertIsDisplayed()
        compose.onAllNodesWithText("menor é melhor").assertCountEquals(2)
        compose.onAllNodesWithText("Hooper").assertCountEquals(0)
    }

    @Test
    fun `shows the optional pain section and saves without it`() {
        var saved = false
        setContent(loadedState(), onSave = { saved = true })

        val list = compose.onNodeWithTag("checkin-list")
        list.performScrollToNode(hasText("Dor em um ponto (opcional)"))
        compose.onNodeWithText("Dor em um ponto (opcional)").assertIsDisplayed()
        compose.onNodeWithText("Está mancando ou mudando a passada por causa da dor?")
            .assertIsDisplayed()
        compose.onNodeWithContentDescription("Passada alterada: não respondi").assertIsSelected()
        compose.onNodeWithContentDescription("Dor em um ponto: 4 de 10").assertExists()
        compose.onNodeWithTag("checkin-save").assertIsEnabled()
        compose.onNodeWithTag("checkin-save").performClick()

        assertThat(saved).isTrue()
    }

    @Test
    fun `selecting pain and gait updates the form`() {
        var updated: CheckInForm? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                CheckInContent(
                    state = loadedState(),
                    onUpdate = { transform -> updated = transform(updated ?: loadedState().form) },
                    onSave = {},
                    onBack = {},
                )
            }
        }

        val list = compose.onNodeWithTag("checkin-list")
        list.performScrollToNode(hasText("Dor em um ponto (opcional)"))
        compose.onNodeWithContentDescription("Dor em um ponto: 6 de 10").performClick()
        assertThat(updated?.painLevel0to10).isEqualTo(6)

        compose.onNodeWithContentDescription("Passada alterada: sim").performClick()
        assertThat(updated?.gaitAltered).isTrue()

        list.performScrollToNode(hasContentDescription("Piora no dia seguinte: não"))
        compose.onNodeWithContentDescription("Piora no dia seguinte: não").performClick()
        assertThat(updated?.painWorseNextDay).isFalse()
    }

    @Test
    fun `history only shows the pain that was answered`() {
        val today = LocalDate.of(2026, 11, 6)
        setContent(
            loadedState().copy(
                history = listOf(
                    DailyCheckIn(
                        date = today.minusDays(1),
                        sleepQuality = 4,
                        fatigue = 2,
                        soreness = 1,
                        stress = 2,
                        painLevel0to10 = 4,
                        gaitAltered = true,
                    ),
                    DailyCheckIn(
                        date = today.minusDays(2),
                        sleepQuality = 3,
                        fatigue = 3,
                        soreness = 2,
                        stress = 3,
                    ),
                ),
            ),
        )

        val list = compose.onNodeWithTag("checkin-list")
        list.performScrollToNode(hasText("Dor em um ponto 4/10"))
        compose.onNodeWithText("Dor em um ponto 4/10").assertIsDisplayed()
        list.performScrollToNode(hasText("Passada alterada"))
        compose.onNodeWithText("Passada alterada").assertIsDisplayed()
        compose.onAllNodesWithText("Dor em um ponto 0/10").assertCountEquals(0)
    }

    @Test
    fun `hides the form while loading`() {
        setContent(CheckInUiState(date = LocalDate.of(2026, 11, 6)))

        compose.onNodeWithText("Como você está hoje?").assertDoesNotExist()
    }

    private fun setContent(state: CheckInUiState, onSave: () -> Unit = {}) {
        compose.setContent {
            McTheme(darkTheme = true) {
                CheckInContent(
                    state = state,
                    onUpdate = {},
                    onSave = onSave,
                    onBack = {},
                )
            }
        }
    }

    private fun loadedState() = CheckInUiState(
        isLoading = false,
        date = LocalDate.of(2026, 11, 6),
        form = CheckInForm(sleepQuality = 4, fatigue = 2, soreness = 2, stress = 2),
    )
}
