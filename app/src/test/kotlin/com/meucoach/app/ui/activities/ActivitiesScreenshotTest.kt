package com.meucoach.app.ui.activities

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.Distance
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ActivitiesScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun hideFirstRunTip() {
        FirstRunTipStore(ApplicationProvider.getApplicationContext<Context>())
            .markShown("first-import")
    }

    @Test
    fun activitiesDark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/activities-dark.png",
        )
    }

    @Test
    fun activitiesLight() {
        capture(
            darkTheme = false,
            file = "src/test/screenshots/activities-light.png",
        )
    }

    @Test
    fun activitiesNarrow200Dark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/activities-narrow-200-dark.png",
            fontScale = 2f,
            scrollToActivity = true,
        )
    }

    @Test
    fun activitiesFilterEmptyDark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/activities-filter-empty-dark.png",
            state = ActivitiesUiState(
                isLoading = false,
                activities = emptyList(),
                totalActivityCount = 4,
                filter = ActivityHistoryFilter(query = "xyz"),
            ),
        )
    }

    private fun capture(
        darkTheme: Boolean,
        file: String,
        fontScale: Float = 1f,
        scrollToActivity: Boolean = false,
        state: ActivitiesUiState? = null,
    ) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = fontScale),
            ) {
                McTheme(darkTheme = darkTheme) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(McTheme.colors.background),
                    ) {
                        ActivitiesContent(
                            state = state ?: ActivitiesUiState(
                                isLoading = false,
                                activities = activities(),
                            ),
                            onImportClick = {},
                            onMessageShown = {},
                            onActivityClick = {},
                        )
                    }
                }
            }
        }

        if (scrollToActivity) {
            compose.onNodeWithTag("activities-list")
                .performScrollToNode(hasTestTag("activity-row-dec-02"))
        }
        compose.onRoot().captureRoboImage(file)
    }

    private fun activities() = listOf(
        activity(
            id = "dec-07",
            startTime = "2026-12-07T10:00:00Z",
            meters = 8_120.0,
            durationSec = 3_150,
            pace = Pace.of(minutes = 6, seconds = 28),
        ),
        activity(
            id = "dec-02",
            startTime = "2026-12-02T10:00:00Z",
            meters = 5_000.0,
            durationSec = 2_100,
            pace = Pace.of(minutes = 7, seconds = 0),
        ),
        activity(
            id = "nov-30",
            startTime = "2026-11-30T10:00:00Z",
            meters = 5_210.0,
            durationSec = 2_140,
            pace = Pace.of(minutes = 6, seconds = 50),
        ),
        activity(
            id = "nov-24",
            startTime = "2026-11-24T10:00:00Z",
            meters = 10_010.0,
            durationSec = 3_720,
            pace = Pace.of(minutes = 6, seconds = 55),
        ),
    )

    private fun activity(id: String, startTime: String, meters: Double, durationSec: Int, pace: Pace) = ActivitySummary(
        id = id,
        source = ActivitySource.GPX,
        sport = Sport.RUNNING,
        startTime = Instant.parse(startTime),
        durationSec = durationSec,
        distance = Distance(meters),
        averageHeartRate = 145,
        maxHeartRate = 160,
        averagePace = pace,
        averageCadenceSpm = 174,
        zoneId = "UTC",
    )
}
