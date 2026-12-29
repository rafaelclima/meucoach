package com.meucoach.app.ui.today

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import com.meucoach.core.designsystem.theme.McTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class TodayWeatherCardTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 10, 27)

    @Test
    fun `forecast shows hour, temperature, sensation and attribution`() {
        setState(forecast())

        compose.onNodeWithText("Ter, 27 de outubro · Natal").assertIsDisplayed()
        compose.onNodeWithTag("today-list")
            .performScrollToNode(hasTestTag("today-weather-line"))
        compose.onNodeWithText("Previsão 18h · 31 °C · sensação 35 °C", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Open-Meteo · coleta 15:20", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `stale forecast says it may be outdated`() {
        setState(forecast(stale = true))

        compose.onNodeWithTag("today-list")
            .performScrollToNode(hasTestTag("today-weather-line"))
        compose.onNodeWithText(
            "Open-Meteo · coleta 09:10 · pode estar desatualizada",
            useUnmergedTree = true,
        ).assertIsDisplayed()
    }

    // Onda 2: sem card no topo — Loading/Unavailable simplesmente não renderizam linha.
    @Test
    fun `loading state has no temperature`() {
        setState(TodayWeatherUi.Loading)

        compose.onNodeWithTag("today-weather-line").assertDoesNotExist()
        compose.onAllNodesWithText("°C", substring = true).assertCountEquals(0)
    }

    @Test
    fun `unavailable state never shows a number`() {
        setState(TodayWeatherUi.Unavailable)

        compose.onNodeWithTag("today-weather-line").assertDoesNotExist()
        compose.onAllNodesWithText("°C", substring = true).assertCountEquals(0)
    }

    @Test
    fun `weather off hides the card and keeps the city in the greeting`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        header = demoTodayUiState(today).header.copy(
                            cityLabel = "Natal",
                        ),
                        weather = null,
                    ),
                )
            }
        }

        compose.onNodeWithText("Ter, 27 de outubro · Natal").assertIsDisplayed()
        compose.onNodeWithTag("today-weather-line").assertDoesNotExist()
        compose.onAllNodesWithText("Consultando previsão…").assertCountEquals(0)
        compose.onAllNodesWithText("Sem previsão agora.").assertCountEquals(0)
    }

    // Onda 2: a previsão virou linha dentro do hero; a descrição mesclada do card
    // antigo volta numa onda futura de acessibilidade (fora do escopo atual).
    @Test
    fun `forecast line inside the workout shows hour temperature sensation and attribution`() {
        setState(forecast())

        compose.onNodeWithTag("today-list")
            .performScrollToNode(hasTestTag("today-weather-line"))
        compose.onNodeWithTag("today-weather-line").assertIsDisplayed()
        compose.onNodeWithText("Previsão 18h · 31 °C · sensação 35 °C", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Open-Meteo · coleta 15:20", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `card survives 200 percent font`() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                McTheme(darkTheme = true) {
                    TodayScreen(
                        onMissingProfile = {},
                        state = demoTodayUiState(today).copy(
                            header = demoTodayUiState(today).header.copy(
                                cityLabel = "Natal",
                            ),
                            weather = forecast(stale = true),
                        ),
                    )
                }
            }
        }

        compose.onNodeWithTag("today-list")
            .performScrollToNode(hasTestTag("today-weather-line"))
        compose.onNodeWithTag("today-weather-line").assertIsDisplayed()
        compose.onNodeWithText(
            "Open-Meteo · coleta 09:10 · pode estar desatualizada",
            useUnmergedTree = true,
        ).assertIsDisplayed()
    }

    @Test
    fun `a hot forecast keeps the weather card free of the treadmill toggle`() {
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
                )
            }
        }

        compose.onNode(
            hasTestTag("today-treadmill-toggle") and
                hasAnyAncestor(hasTestTag("today-weather-line")),
        ).assertDoesNotExist()
    }

    private fun setState(weather: TodayWeatherUi) {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        header = demoTodayUiState(today).header.copy(
                            cityLabel = "Natal",
                        ),
                        weather = weather,
                    ),
                )
            }
        }
    }

    private fun forecast(stale: Boolean = false) = TodayWeatherUi.Forecast(
        targetHourLabel = "18h",
        temperatureC = 31,
        apparentTemperatureC = 35,
        collectedAtLabel = if (stale) "09:10" else "15:20",
        stale = stale,
        hours = listOf(
            WeatherHourUi(
                hourLabel = "16h",
                temperatureC = 30,
                apparentTemperatureC = 34,
                humidityPct = 70,
                precipitationPct = 10,
                isTarget = false,
            ),
            WeatherHourUi(
                hourLabel = "18h",
                temperatureC = 31,
                apparentTemperatureC = 35,
                humidityPct = 75,
                precipitationPct = 5,
                isTarget = true,
            ),
            WeatherHourUi(
                hourLabel = "20h",
                temperatureC = 28,
                apparentTemperatureC = 30,
                humidityPct = 80,
                precipitationPct = null,
                isTarget = false,
            ),
        ),
    )

    @Test
    fun `hourly button opens the day sheet without numbers invented`() {
        setState(forecast())

        compose.onNodeWithTag("today-list")
            .performScrollToNode(hasTestTag("today-weather-line"))
        compose.onNodeWithTag("today-weather-hourly-open").assertIsDisplayed().performClick()

        compose.onNodeWithTag("today-weather-hourly-sheet").assertIsDisplayed()
        compose.onNodeWithText("Previsão hora a hora").assertIsDisplayed()
        compose.onNodeWithTag("today-weather-hour-row-16h").assertIsDisplayed()
        compose.onNodeWithText("30 °C · sensação 34 °C · UR 70% · chuva 10%", substring = true)
            .assertIsDisplayed()
        compose.onNodeWithText("treino").assertIsDisplayed()
    }

    @Test
    fun `forecast without hours hides the hourly button`() {
        setState(
            TodayWeatherUi.Forecast(
                targetHourLabel = "18h",
                temperatureC = 31,
                apparentTemperatureC = 35,
                collectedAtLabel = "15:20",
                stale = false,
                hours = emptyList(),
            ),
        )

        compose.onNodeWithTag("today-weather-hourly-open").assertDoesNotExist()
    }
}
