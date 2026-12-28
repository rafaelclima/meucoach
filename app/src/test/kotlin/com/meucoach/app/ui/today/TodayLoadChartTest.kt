package com.meucoach.app.ui.today

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import com.meucoach.core.designsystem.theme.McTheme
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import kotlin.math.abs

/**
 * Contract of the weekly-load chart (UX-HOJE-04): one question per chart, a
 * readable zero and a today marker that is never a data bar.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayLoadChartTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `charts daily values with unit and a reading line`() {
        setContent(demoTodayUiState(FRIDAY))

        compose.onNodeWithText("Carga por dia da semana, em km.").assertIsDisplayed()
        compose
            .onNodeWithContentDescription(
                "Carga por dia da semana, em km. " +
                    "Seg: sem corrida. Ter: 4,2 km. Qua: sem corrida. Qui: 5,6 km. " +
                    "hoje (Sex): sem corrida. Sáb: 8,1 km. Dom: sem corrida.",
            )
            .assertIsDisplayed()
    }

    @Test
    fun `today with zero load is marked as a label, not as a bar`() {
        setContent(demoTodayUiState(FRIDAY))

        // The old chart painted a 2 dp lime dash for today's empty day, which
        // looked like a selected tab. Lime may only appear when today has load.
        assertThat(accentPixels()).isZero()
        compose.onNodeWithTag("today-load-today-label", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `days without load reserve space instead of tick dashes`() {
        setContent(demoTodayUiState(FRIDAY))

        val bars = compose.onAllNodesWithTag("today-load-bar", useUnmergedTree = true)
        // Ter, Qui and Sáb have load; Seg, Qua, Sex (hoje) and Dom do not.
        assertThat(bars.fetchSemanticsNodes()).hasSize(3)
        bars.fetchSemanticsNodes().forEach { node ->
            val heightDp = with(node.layoutInfo.density) { node.size.height.toDp() }
            assertThat(heightDp.value).isGreaterThanOrEqualTo(8f)
        }
    }

    @Test
    fun `today with load keeps its bar highlighted and described`() {
        val state = demoTodayUiState(FRIDAY).copy(
            load = demoTodayUiState(FRIDAY).load.copy(
                days = demoTodayUiState(FRIDAY).load.days.map { day ->
                    if (day.isToday) day.copy(loadKm = 6.2) else day
                },
            ),
        )
        setContent(state)

        assertThat(accentPixels()).isGreaterThan(0)
        compose
            .onNodeWithContentDescription(
                "Carga por dia da semana, em km. " +
                    "Seg: sem corrida. Ter: 4,2 km. Qua: sem corrida. Qui: 5,6 km. " +
                    "hoje (Sex): 6,2 km. Sáb: 8,1 km. Dom: sem corrida.",
            )
            .assertIsDisplayed()
    }

    @Test
    fun `whole empty week shows a clear state instead of a row of dashes`() {
        setContent(emptyWeekState(FRIDAY))

        compose.onNodeWithText("Sem corridas nesta semana.").assertIsDisplayed()
        assertThat(
            compose.onAllNodesWithTag("today-load-bar", useUnmergedTree = true).fetchSemanticsNodes(),
        ).isEmpty()
        compose.onNodeWithTag("today-load-today-label", useUnmergedTree = true).assertIsDisplayed()
    }

    private fun setContent(state: TodayUiState) {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }
        compose.onNodeWithTag("today-list").performScrollToNode(hasText("CARGA DA SEMANA"))
    }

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

    /** Counts pixels close enough to the lime accent to exclude anti-aliasing noise. */
    private fun accentPixels(): Int {
        compose.waitForIdle()
        val pixels = compose.onNodeWithTag("today-load-chart").captureToImage().toPixelMap()
        val accent = ACCENT_TOKEN
        var count = 0
        for (y in 0 until pixels.height) {
            for (x in 0 until pixels.width) {
                val pixel = pixels[x, y]
                if (
                    pixel.alpha > 0.5f &&
                    abs(pixel.red - accent.red) < COLOR_TOLERANCE &&
                    abs(pixel.green - accent.green) < COLOR_TOLERANCE &&
                    abs(pixel.blue - accent.blue) < COLOR_TOLERANCE
                ) {
                    count++
                }
            }
        }
        return count
    }

    private companion object {
        val FRIDAY: LocalDate = LocalDate.of(2026, 10, 30)

        /** Token `accent/lime` from the dark and light palettes. */
        val ACCENT_TOKEN = Color(0xFFD8FF3E)

        const val COLOR_TOLERANCE = 0.05f
    }
}
