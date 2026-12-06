package com.meucoach.app.ui.today

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import com.meucoach.core.designsystem.theme.McTheme
import org.assertj.core.api.Assertions.assertThat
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
        compose.onNodeWithText("Previsão 18h · 31 °C · sensação 35 °C").assertIsDisplayed()
        compose.onNodeWithText("Open-Meteo · coleta 15:20").assertIsDisplayed()
    }

    @Test
    fun `stale forecast says it may be outdated`() {
        setState(forecast(stale = true))

        compose.onNodeWithText(
            "Open-Meteo · coleta 09:10 · pode estar desatualizada",
        ).assertIsDisplayed()
    }

    @Test
    fun `loading state has no temperature`() {
        setState(TodayWeatherUi.Loading)

        compose.onNodeWithText("Consultando previsão…").assertIsDisplayed()
        compose.onAllNodesWithText("°C", substring = true).assertCountEquals(0)
    }

    @Test
    fun `unavailable state never shows a number`() {
        setState(TodayWeatherUi.Unavailable)

        compose.onNodeWithText("Sem previsão agora.").assertIsDisplayed()
        compose.onNodeWithText("O check-in continua valendo.").assertIsDisplayed()
        compose.onAllNodesWithText("°C", substring = true).assertCountEquals(0)
    }

    @Test
    fun `weather off hides the card and keeps the city in the greeting`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onDemoAction = {},
                    state = demoTodayUiState(today).copy(
                        cityLabel = "Natal",
                        weather = null,
                    ),
                )
            }
        }

        compose.onNodeWithText("Ter, 27 de outubro · Natal").assertIsDisplayed()
        compose.onNodeWithTag("today-weather-card").assertDoesNotExist()
        compose.onAllNodesWithText("Consultando previsão…").assertCountEquals(0)
        compose.onAllNodesWithText("Sem previsão agora.").assertCountEquals(0)
    }

    @Test
    fun `accessibility announces the full forecast instead of loose fragments`() {
        setState(forecast())

        compose.onNodeWithContentDescription(
            "Previsão para 18h. 31 graus Celsius. Sensação de 35 graus. " +
                "Fonte Open-Meteo, coleta às 15:20.",
        ).assertIsDisplayed()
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
                        onDemoAction = {},
                        state = demoTodayUiState(today).copy(
                            cityLabel = "Natal",
                            weather = forecast(stale = true),
                        ),
                    )
                }
            }
        }

        compose.onNodeWithTag("today-weather-card").assertIsDisplayed()
        compose.onNodeWithText(
            "Open-Meteo · coleta 09:10 · pode estar desatualizada",
        ).assertIsDisplayed()
    }

    @Test
    fun `a hot forecast offers the explicit treadmill override`() {
        var toggled: Boolean? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onDemoAction = {},
                    state = demoTodayUiState(today).copy(
                        cityLabel = "Natal",
                        weather = forecast(),
                        treadmillHeatOverrideAvailable = true,
                    ),
                    onTreadmillHeatOverride = { toggled = it },
                )
            }
        }

        compose.onNodeWithText("Vou correr na esteira").assertIsDisplayed().performClick()
        assertThat(toggled).isTrue()
    }

    @Test
    fun `an active treadmill override says the heat was not applied and can be undone`() {
        var toggled: Boolean? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onDemoAction = {},
                    state = demoTodayUiState(today).copy(
                        cityLabel = "Natal",
                        weather = forecast(),
                        treadmillHeatOverride = true,
                        treadmillHeatOverrideAvailable = true,
                    ),
                    onTreadmillHeatOverride = { toggled = it },
                )
            }
        }

        compose.onNodeWithText("Ajuste de calor não aplicado: esteira escolhida.").assertIsDisplayed()
        compose.onNodeWithText("Voltar para rua").assertIsDisplayed().performClick()
        assertThat(toggled).isFalse()
    }

    private fun setState(weather: TodayWeatherUi) {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onDemoAction = {},
                    state = demoTodayUiState(today).copy(
                        cityLabel = "Natal",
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
