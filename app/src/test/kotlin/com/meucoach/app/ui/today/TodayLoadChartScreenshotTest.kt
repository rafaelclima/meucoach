package com.meucoach.app.ui.today

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.hasTestTag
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
 * Focused goldens of the weekly-load chart on a narrow screen (UX-HOJE-04):
 * today with zero load at 200% font and a whole week without runs. The capture
 * is the chart node only, so the goldens keep the chart as the subject.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayLoadChartScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun todayLoadChartNarrow200Dark() {
        capture(
            darkTheme = true,
            fontScale = 2f,
            file = "src/test/screenshots/today-load-chart-narrow-200-dark.png",
        )
    }

    @Test
    fun todayLoadChartNarrow200Light() {
        capture(
            darkTheme = false,
            fontScale = 2f,
            file = "src/test/screenshots/today-load-chart-narrow-200-light.png",
        )
    }

    @Test
    fun todayLoadChartEmptyDark() {
        capture(
            darkTheme = true,
            fontScale = 1f,
            emptyWeek = true,
            file = "src/test/screenshots/today-load-chart-empty-dark.png",
        )
    }

    @Test
    fun todayLoadChartEmptyLight() {
        capture(
            darkTheme = false,
            fontScale = 1f,
            emptyWeek = true,
            file = "src/test/screenshots/today-load-chart-empty-light.png",
        )
    }

    private fun capture(darkTheme: Boolean, fontScale: Float, file: String, emptyWeek: Boolean = false) {
        val today = LocalDate.of(2026, 10, 30)
        val state = if (emptyWeek) emptyWeekState(today) else demoTodayUiState(today)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = fontScale),
            ) {
                McTheme(darkTheme = darkTheme) {
                    TodayScreen(
                        onMissingProfile = {},
                        state = state,
                    )
                }
            }
        }
        // Scroll to the chart itself, not the card header: at 200% font the
        // header + delta above the chart push it below the fold, and Roborazzi
        // cannot capture a node that is outside the rendered root.
        compose.onNodeWithTag("today-list").performScrollToNode(hasTestTag("today-load-chart"))
        compose.onNodeWithTag("today-load-chart").captureRoboImage(file)
    }

    /** Load header with data, but no run inside the visible week yet. */
    private fun emptyWeekState(today: LocalDate): TodayUiState = demoTodayUiState(today).copy(
        load = demoTodayUiState(today).load.copy(
            weeklyLoadKm = 11.31,
            acwr = null,
            ctl = null,
            atl = null,
            tsb = null,
            days = (0..6).map { index ->
                DayLoadUi(
                    label = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")[index],
                    loadKm = 0.0,
                    isToday = index == 4,
                )
            },
        ),
    )
}
