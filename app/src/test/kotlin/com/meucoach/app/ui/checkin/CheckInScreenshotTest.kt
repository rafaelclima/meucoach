package com.meucoach.app.ui.checkin

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import com.github.takahirom.roborazzi.captureRoboImage
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.model.HeatLevel
import com.meucoach.core.model.WeatherHeat
import com.meucoach.core.model.WeatherSource
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CheckInScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun checkInDark() {
        capture(darkTheme = true, file = "src/test/screenshots/checkin-dark.png")
    }

    @Test
    fun checkInLight() {
        capture(darkTheme = false, file = "src/test/screenshots/checkin-light.png")
    }

    @Test
    fun checkInHeatPrefillDark() {
        val state = loadedState()
        capture(
            darkTheme = true,
            file = "src/test/screenshots/checkin-heat-prefill-dark.png",
            state = state.copy(
                form = state.form.copy(heatLevel = HeatLevel.HOT),
                heatPrefill = HeatHint(WeatherHeat.HOT, "18h", WeatherSource.OPEN_METEO),
            ),
            scrollTo = "Está muito calor?",
        )
    }

    private fun capture(
        darkTheme: Boolean,
        file: String,
        state: CheckInUiState = loadedState(),
        scrollTo: String? = null,
    ) {
        compose.setContent {
            McTheme(darkTheme = darkTheme) {
                CheckInContent(
                    state = state,
                    onUpdate = {},
                    onSave = {},
                    onBack = {},
                )
            }
        }

        scrollTo?.let { text ->
            compose.onNodeWithTag("checkin-list").performScrollToNode(hasText(text))
        }
        compose.onRoot().captureRoboImage(file)
    }

    private fun loadedState() = CheckInUiState(
        isLoading = false,
        date = java.time.LocalDate.of(2026, 11, 6),
        form = CheckInForm(sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
    )
}
