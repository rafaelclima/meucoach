package com.meucoach.app.ui.trends

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import com.meucoach.app.screenshot.CHART_SETTLE_MILLIS
import com.meucoach.app.screenshot.captureStableScreenshot
import com.meucoach.app.ui.profile.ProfileTestFixtures
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.trends.ComparisonPeriod
import com.meucoach.core.domain.trends.PeriodComparisonCalculator
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.Distance
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import com.meucoach.core.model.WeeklyAvailability
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PeriodComparisonScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun comparisonDark() {
        capture(darkTheme = true, file = "src/test/screenshots/period-comparison-dark.png")
    }

    @Test
    fun comparisonLight() {
        capture(darkTheme = false, file = "src/test/screenshots/period-comparison-light.png")
    }

    @Test
    fun comparisonEvolutionDark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/period-comparison-evolution-dark.png",
            scrollToTag = "compare-evolution-card",
        )
    }

    @Test
    fun comparisonVolumeDark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/period-comparison-volume-dark.png",
            scrollToTag = "compare-volume-card",
        )
    }

    @Test
    fun comparisonIntensityDark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/period-comparison-intensity-dark.png",
            scrollToTag = "compare-intensity-card",
        )
    }

    @Test
    fun comparisonEconomyDark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/period-comparison-economy-dark.png",
            scrollToTag = "compare-economy-card",
        )
    }

    @Test
    fun comparisonEvolutionLight() {
        capture(
            darkTheme = false,
            file = "src/test/screenshots/period-comparison-evolution-light.png",
            scrollToTag = "compare-evolution-card",
        )
    }

    @Test
    fun comparisonEconomyLight() {
        capture(
            darkTheme = false,
            file = "src/test/screenshots/period-comparison-economy-light.png",
            scrollToTag = "compare-economy-card",
        )
    }

    @Test
    fun comparisonVolumeLight() {
        capture(
            darkTheme = false,
            file = "src/test/screenshots/period-comparison-volume-light.png",
            scrollToTag = "compare-volume-card",
        )
    }

    @Test
    fun comparisonIntensityLight() {
        capture(
            darkTheme = false,
            file = "src/test/screenshots/period-comparison-intensity-light.png",
            scrollToTag = "compare-intensity-card",
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun comparisonNarrow200TopDark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/period-comparison-narrow-200-top-dark.png",
            fontScale = 2f,
            scrollToTag = "compare-periods-card",
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun comparisonNarrow200Dark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/period-comparison-narrow-200-dark.png",
            fontScale = 2f,
            scrollToTag = "compare-intensity-card",
        )
    }

    private fun capture(darkTheme: Boolean, file: String, fontScale: Float = 1f, scrollToTag: String? = null) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = fontScale),
            ) {
                McTheme(darkTheme = darkTheme) {
                    PeriodComparisonContent(state = state(), onBack = {})
                }
            }
        }
        if (scrollToTag != null) {
            compose.onNodeWithTag("compare-list")
                .performScrollToNode(hasTestTag(scrollToTag))
        }
        settle()
        compose.onRoot().captureStableScreenshot(
            compose,
            file,
            initialSettleMillis = CHART_SETTLE_MILLIS,
        )
    }

    private fun settle() {
        compose.waitForIdle()
        repeat(8) {
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.waitForIdle()
    }

    private fun state(): PeriodComparisonUiState {
        val runs = listOf(
            outdoor("feb-1", "2026-02-03T10:00:00Z", 5_000.0, 1_800, 360, 150),
            outdoor("feb-2", "2026-02-05T10:00:00Z", 5_000.0, 1_800, 360, 160),
            outdoor("feb-3", "2026-02-07T10:00:00Z", 5_000.0, 1_800, 360, 146),
            treadmill("feb-t1", "2026-02-10T10:00:00Z", 4_000.0, 1_440, 360, 148),
            treadmill("feb-t2", "2026-02-12T10:00:00Z", 4_000.0, 1_440, 360, 150),
            treadmill("feb-t3", "2026-02-14T10:00:00Z", 4_000.0, 1_440, 360, 152),
            outdoor("mar-1", "2026-03-03T10:00:00Z", 7_000.0, 2_450, 350, 151),
            outdoor("mar-2", "2026-03-06T10:00:00Z", 7_000.0, 2_450, 350, 153),
            outdoor("mar-3", "2026-03-10T10:00:00Z", 7_000.0, 2_450, 350, 149),
            treadmill("mar-t", "2026-03-14T10:00:00Z", 5_000.0, 1_750, 350, 150),
            outdoor("apr-1", "2026-04-02T10:00:00Z", 8_000.0, 2_720, 340, 152),
            outdoor("apr-2", "2026-04-06T10:00:00Z", 8_000.0, 2_720, 340, 154),
            outdoor("apr-3", "2026-04-10T10:00:00Z", 8_000.0, 2_720, 340, 150),
            treadmill("apr-t", "2026-04-14T10:00:00Z", 6_000.0, 2_040, 340, 152),
            outdoor("may-1", "2026-05-03T10:00:00Z", 8_000.0, 2_700, 330, 148),
            outdoor("may-2", "2026-05-05T10:00:00Z", 8_000.0, 2_700, 330, 152),
            outdoor("may-3", "2026-05-07T10:00:00Z", 8_000.0, 2_700, 330, 151),
            treadmill("may-t1", "2026-05-10T10:00:00Z", 6_000.0, 1_980, 330, 158),
            treadmill("may-t2", "2026-05-12T10:00:00Z", 6_000.0, 1_980, 330, 158),
            treadmill("may-t3", "2026-05-14T10:00:00Z", 6_000.0, 1_980, 330, 156),
        )
        val zone = ZoneId.of("America/Sao_Paulo")
        val today = LocalDate.of(2026, 5, 25)
        val february = YearMonth.of(2026, 2)
        val may = YearMonth.of(2026, 5)
        val calculator = PeriodComparisonCalculator()
        return PeriodComparisonUiState(
            isLoading = false,
            profile = profile(),
            availableMonths = listOf(
                may,
                YearMonth.of(2026, 4),
                YearMonth.of(2026, 3),
                february,
            ),
            periodA = february,
            periodB = may,
            preset = PeriodComparisonPreset.SINCE_START,
            comparison = calculator.compare(
                runs,
                ComparisonPeriod.ofMonth(february),
                ComparisonPeriod.ofMonth(may),
                zone,
                today,
            ),
            trajectory = listOf(
                february,
                YearMonth.of(2026, 3),
                YearMonth.of(2026, 4),
                may,
            ).map { month ->
                calculator.summarize(runs, ComparisonPeriod.ofMonth(month), zone, today)
            },
        )
    }

    private fun profile() = ProfileTestFixtures.profile().copy(
        name = null,
        heightCm = null,
        weightKg = null,
        restingHeartRate = null,
        maxHeartRateObserved = null,
        goal = null,
        city = null,
        weeklyAvailability = WeeklyAvailability(),
    )

    private fun outdoor(id: String, start: String, distanceM: Double, durationSec: Int, paceSec: Int, heartRate: Int) =
        activity(id, start, distanceM, durationSec, paceSec, heartRate, Sport.RUNNING)

    private fun treadmill(
        id: String,
        start: String,
        distanceM: Double,
        durationSec: Int,
        paceSec: Int,
        heartRate: Int,
    ) = activity(id, start, distanceM, durationSec, paceSec, heartRate, Sport.TREADMILL)

    private fun activity(
        id: String,
        start: String,
        distanceM: Double,
        durationSec: Int,
        paceSec: Int,
        heartRate: Int,
        sport: Sport,
    ): ActivitySummary {
        val modality = if (sport == Sport.TREADMILL) ActivityModality.TREADMILL else ActivityModality.OUTDOOR
        return ActivitySummary(
            id = id,
            source = ActivitySource.FIT,
            sport = sport,
            startTime = Instant.parse(start),
            durationSec = durationSec,
            distance = Distance(distanceM),
            averageHeartRate = heartRate,
            averagePace = Pace.fromSecondsPerKm(paceSec),
            modality = modality,
            modalitySource = ModalitySource.PARSER,
        )
    }
}
