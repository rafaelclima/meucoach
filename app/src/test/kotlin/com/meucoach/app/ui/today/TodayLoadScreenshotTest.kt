package com.meucoach.app.ui.today

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import com.meucoach.core.designsystem.theme.McTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * Focused goldens of the weekly-load header on a narrow screen at 200% font.
 *
 * The state hides the bar chart and the CTL/ATL/TSB row so the card fits in the
 * viewport and the golden keeps the header as the subject.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayLoadScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun todayLoadHeaderNarrow200Dark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/today-load-header-narrow-200-dark.png",
        )
    }

    @Test
    fun todayLoadHeaderNarrow200Light() {
        capture(
            darkTheme = false,
            file = "src/test/screenshots/today-load-header-narrow-200-light.png",
        )
    }

    private fun capture(darkTheme: Boolean, file: String) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                McTheme(darkTheme = darkTheme) {
                    TodayScreen(
                        onMissingProfile = {},
                        state = loadHeaderState(),
                    )
                }
            }
        }
        compose.onNodeWithTag("today-list").performScrollToNode(hasText("CARGA DA SEMANA"))
        compose.onNodeWithTag("today-load-card").captureRoboImage(file)
    }

    private fun loadHeaderState(): TodayUiState {
        val today = LocalDate.of(2026, 10, 30)
        return demoTodayUiState(today).copy(
            load = demoTodayUiState(today).load.copy(
                weeklyLoadKm = 11.31,
                acwr = 1.42,
                ctl = null,
                atl = null,
                tsb = null,
                days = emptyList(),
            ),
        )
    }
}
