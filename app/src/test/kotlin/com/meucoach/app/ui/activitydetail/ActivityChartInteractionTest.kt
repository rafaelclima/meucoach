package com.meucoach.app.ui.activitydetail

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.model.ActivitySample
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ActivityChartInteractionTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `shows hint, duration and kilometre labels before interaction`() {
        setChartContent()

        compose.onNodeWithTag("activity-chart-hint").assertIsDisplayed()
        compose.onNodeWithText("Toque ou arraste no gráfico para ver um ponto.").assertIsDisplayed()
        compose.onNodeWithText("1 km").assertIsDisplayed()
        compose.onNodeWithText("2 km").assertIsDisplayed()
        compose.onNodeWithText("3 km").assertIsDisplayed()
        compose.onNodeWithTag("activity-chart-detail").assertDoesNotExist()
        compose.onNodeWithText("20:00").assertIsDisplayed()
        compose.onNodeWithTag("activity-chart").assertIsDisplayed()
    }

    @Test
    fun `tap selects the nearest point and shows its detail line`() {
        setChartContent()

        compose.onNodeWithTag("activity-chart").performTouchInput {
            down(Offset(width * 0.5f, height / 2f))
            up()
        }

        compose.onNodeWithTag("activity-chart-detail")
            .assertIsDisplayed()
            .assertTextEquals("Km ~1 · Tempo 10:00 · Ritmo 6:00 /km · FC 150 bpm")
        compose.onNodeWithTag("activity-chart-hint").assertDoesNotExist()
    }

    @Test
    fun `dragging horizontally updates the selected point`() {
        setChartContent()

        compose.onNodeWithTag("activity-chart").performTouchInput {
            down(Offset(width * 0.1f, height / 2f))
            moveTo(Offset(width * 0.5f, height / 2f))
            moveTo(Offset(width * 0.95f, height / 2f))
            up()
        }

        compose.onNodeWithTag("activity-chart-detail")
            .assertIsDisplayed()
            .assertTextEquals("Km ~3 · Tempo 20:00 · Ritmo 6:00 /km · FC 160 bpm")
    }

    @Test
    fun `heart-rate only chart keeps dashes and shows no kilometre guesses`() {
        val samples = listOf(
            ActivitySample(offsetSec = 0, heartRate = 140),
            ActivitySample(offsetSec = 600, heartRate = 150),
            ActivitySample(offsetSec = 1_200, heartRate = 160),
        )
        setChartContent(samples = samples)

        compose.onNodeWithTag("activity-chart-km-labels").assertDoesNotExist()
        compose.onNodeWithTag("activity-chart").performTouchInput {
            down(Offset(width * 0.5f, height / 2f))
            up()
        }

        compose.onNodeWithTag("activity-chart-detail")
            .assertIsDisplayed()
            .assertTextEquals("Tempo 10:00 · Ritmo — · FC 150 bpm")
    }

    @Test
    fun `table toggle expands an accessible summary with at most twelve rows`() {
        val samples = (0..24).map { index ->
            ActivitySample(
                offsetSec = index * 100,
                speedMps = 1_000.0 / 360.0,
                heartRate = 140 + index % 20,
            )
        }
        setChartContent(samples = samples, durationSec = 2_400)

        compose.onNodeWithTag("activity-chart-table-toggle")
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        compose.onNodeWithText("Ocultar tabela").assertIsDisplayed()
        compose.onNodeWithTag("activity-chart-table").assertIsDisplayed()
        compose.onNodeWithText("TEMPO").assertIsDisplayed()
        compose.onNodeWithText("RITMO /km").assertIsDisplayed()
        compose.onNodeWithText("FC bpm").assertIsDisplayed()
        compose.onNodeWithTag("activity-chart-table-row-0").assertExists()
        compose.onNodeWithTag("activity-chart-table-row-11").assertExists()
        compose.onNodeWithTag("activity-chart-table-row-12").assertDoesNotExist()

        compose.onNodeWithTag("activity-chart-table-toggle").performClick()
        compose.onNodeWithText("Ver tabela").assertIsDisplayed()
        compose.onNodeWithTag("activity-chart-table").assertDoesNotExist()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h1600dp-xxhdpi")
    fun `large font kilometre labels stay inside the chart card without clipping`() {
        setChartContent(fontScale = 2f)

        val rootBounds = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val labelsBounds = compose.onNodeWithTag("activity-chart-km-labels").fetchSemanticsNode().boundsInRoot
        assertThat(labelsBounds.left).isGreaterThanOrEqualTo(rootBounds.left - 0.5f)
        assertThat(labelsBounds.right).isLessThanOrEqualTo(rootBounds.right + 0.5f)

        listOf("activity-chart-km-1", "activity-chart-km-2").forEach { tag ->
            val label = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
            assertThat(label.left).isGreaterThanOrEqualTo(labelsBounds.left - 0.5f)
            assertThat(label.right).isLessThanOrEqualTo(labelsBounds.right + 0.5f)
            assertThat(label.top).isGreaterThanOrEqualTo(labelsBounds.top - 0.5f)
            assertThat(label.bottom).isLessThanOrEqualTo(labelsBounds.bottom + 0.5f)
        }

        compose.onNodeWithTag("activity-chart-table-toggle").performClick()
        compose.onNodeWithTag("activity-chart-table-row-0").assertExists()
        compose.onNodeWithText("Km ~1 · Tempo 10:00 · Ritmo 6:00 /km · FC 150 bpm").assertExists()
        val rowBounds = compose.onNodeWithTag("activity-chart-table-row-1").fetchSemanticsNode().boundsInRoot
        assertThat(rowBounds.left).isGreaterThanOrEqualTo(rootBounds.left - 0.5f)
        assertThat(rowBounds.right).isLessThanOrEqualTo(rootBounds.right + 0.5f)
    }

    private fun setChartContent(
        samples: List<ActivitySample> = chartSamples(),
        durationSec: Int = 1_200,
        fontScale: Float = 1f,
    ) {
        val data = checkNotNull(chartData(samples, durationSec)) {
            "Test chart samples need a usable pace or heart-rate series"
        }
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = fontScale),
            ) {
                McTheme(darkTheme = true) {
                    ActivityChartCard(data = data)
                }
            }
        }
    }

    private fun chartSamples(): List<ActivitySample> {
        val speed = 1_000.0 / 360.0
        return listOf(
            ActivitySample(offsetSec = 0, speedMps = speed, heartRate = 140),
            ActivitySample(offsetSec = 600, speedMps = speed, heartRate = 150),
            ActivitySample(offsetSec = 1_200, speedMps = speed, heartRate = 160),
        )
    }
}
