package com.meucoach.app.ui.trends

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.load.DailyLoad
import com.meucoach.core.domain.load.LoadCoverage
import com.meucoach.core.domain.load.LoadMetric
import com.meucoach.core.domain.load.LoadSnapshot
import com.meucoach.core.domain.trends.ComparisonPeriod
import com.meucoach.core.domain.trends.PeriodComparisonCalculator
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.Distance
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sex
import com.meucoach.core.model.Sport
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
class TrendsComparisonNavigationTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `opens period comparison from trends and returns with the back button`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                val nav = rememberNavController()
                NavHost(navController = nav, startDestination = "trends") {
                    composable("trends") {
                        TrendsContent(
                            state = trendsState(),
                            onComparePeriodsClick = { nav.navigate("trends/compare") },
                        )
                    }
                    composable("trends/compare") {
                        PeriodComparisonContent(
                            state = comparisonState(),
                            onBack = { nav.popBackStack() },
                        )
                    }
                }
            }
        }

        compose.onNodeWithTag("trends-compare-entry").assertIsDisplayed()
        compose.onNodeWithTag("trends-compare-entry").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("compare-list").assertIsDisplayed()
        compose.onNodeWithTag("trends-list").assertDoesNotExist()

        compose.onNodeWithTag("compare-back").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("trends-compare-entry").assertIsDisplayed()
        compose.onNodeWithTag("compare-list").assertDoesNotExist()
    }

    private fun trendsState(): TrendsUiState {
        val start = LocalDate.of(2026, 9, 19)
        val daily = List(42) { index ->
            DailyLoad(
                date = start.plusDays(index.toLong()),
                load = if (index in 28..41) (index - 27) * 3.0 else 0.0,
                metric = if (index in 28..41) LoadMetric.RTSS else null,
            )
        }
        val ctl = daily.map { it.load / 2.0 }
        val atl = daily.map { it.load }
        return TrendsUiState(
            isLoading = false,
            profile = profile(),
            snapshot = LoadSnapshot(
                daily = daily,
                ctlSeries = ctl,
                atlSeries = atl,
                ctl = ctl.last(),
                atl = atl.last(),
                tsb = ctl.last() - atl.last(),
                acuteAverage7d = daily.takeLast(7).map { it.load }.average(),
                chronicAverage28d = daily.takeLast(28).map { it.load }.average(),
                acwr = 1.2,
                monotony = 0.8,
                missingDays = 28,
                coverage = LoadCoverage(
                    daysInWindow = 28,
                    daysWithLoad = 14,
                    daysWithoutActivity = 14,
                    daysWithoutData = 0,
                    lastActivityAt = null,
                    sourceFresh = true,
                ),
            ),
        )
    }

    private fun comparisonState(): PeriodComparisonUiState {
        val runs = listOf(
            outdoor("feb-1", "2026-02-01T10:00:00Z", 5_000.0, 1_800, 360, 150),
            outdoor("feb-2", "2026-02-03T10:00:00Z", 5_000.0, 1_800, 360, 150),
            outdoor("may-1", "2026-05-03T10:00:00Z", 8_000.0, 2_700, 330, 150),
            outdoor("may-2", "2026-05-05T10:00:00Z", 8_000.0, 2_700, 330, 150),
            outdoor("may-3", "2026-05-07T10:00:00Z", 8_000.0, 2_700, 330, 150),
        )
        val zone = ZoneId.of("America/Sao_Paulo")
        val today = LocalDate.of(2026, 5, 25)
        val february = YearMonth.of(2026, 2)
        val may = YearMonth.of(2026, 5)
        val calculator = PeriodComparisonCalculator()
        return PeriodComparisonUiState(
            isLoading = false,
            profile = profile(),
            availableMonths = listOf(may, YearMonth.of(2026, 4), YearMonth.of(2026, 3), february),
            periodA = february,
            periodB = may,
            preset = PeriodComparisonPreset.SINCE_START,
            comparison = calculator.compare(
                activities = runs,
                periodA = ComparisonPeriod.ofMonth(february),
                periodB = ComparisonPeriod.ofMonth(may),
                zoneId = zone,
                today = today,
            ),
            trajectory = listOf(february, YearMonth.of(2026, 3), YearMonth.of(2026, 4), may).map { month ->
                calculator.summarize(runs, ComparisonPeriod.ofMonth(month), zone, today)
            },
        )
    }

    private fun profile() = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        timezone = "America/Sao_Paulo",
    )

    private fun outdoor(id: String, start: String, distanceM: Double, durationSec: Int, paceSec: Int, heartRate: Int) =
        activity(id, start, distanceM, durationSec, paceSec, heartRate)

    private fun activity(
        id: String,
        start: String,
        distanceM: Double,
        durationSec: Int,
        paceSec: Int,
        heartRate: Int,
    ): ActivitySummary = ActivitySummary(
        id = id,
        source = ActivitySource.FIT,
        sport = Sport.RUNNING,
        startTime = Instant.parse(start),
        durationSec = durationSec,
        distance = Distance(distanceM),
        averageHeartRate = heartRate,
        averagePace = Pace.fromSecondsPerKm(paceSec),
        modality = ActivityModality.OUTDOOR,
        modalitySource = ModalitySource.PARSER,
    )
}
