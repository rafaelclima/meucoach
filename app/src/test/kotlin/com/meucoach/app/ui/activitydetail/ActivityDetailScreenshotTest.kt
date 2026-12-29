package com.meucoach.app.ui.activitydetail

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.feedback.ExecutedWorkout
import com.meucoach.core.domain.feedback.SessionComparisonCalculator
import com.meucoach.core.domain.feedback.WorkoutFeedback
import com.meucoach.core.domain.feedback.WorkoutFeedbackCalculator
import com.meucoach.core.domain.story.RouteData
import com.meucoach.core.domain.story.RouteKmMark
import com.meucoach.core.domain.story.RoutePoint
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ExecutionSource
import com.meucoach.core.model.Pace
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
class ActivityDetailScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun activityDetailDark() {
        compose.setContent {
            McTheme(darkTheme = true) {
                ActivityDetailContent(state = ActivityDetailTestData.state(), onBack = {})
            }
        }

        compose.onRoot().captureRoboImage("src/test/screenshots/activity-detail-dark.png")
    }

    @Test
    fun activityDetailLight() {
        compose.setContent {
            McTheme(darkTheme = false) {
                ActivityDetailContent(state = ActivityDetailTestData.state(), onBack = {})
            }
        }

        compose.onRoot().captureRoboImage("src/test/screenshots/activity-detail-light.png")
    }

    @Test
    fun activityDetailNarrow200Dark() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                McTheme(darkTheme = true) {
                    ActivityDetailContent(state = ActivityDetailTestData.state(), onBack = {})
                }
            }
        }

        compose.onRoot().captureRoboImage("src/test/screenshots/activity-detail-narrow-200-dark.png")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
    fun activityDetailZonesNarrow200Dark() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                McTheme(darkTheme = true) {
                    ActivityDetailContent(state = ActivityDetailTestData.state(), onBack = {})
                }
            }
        }

        compose.onNodeWithTag("activity-detail-list").performScrollToNode(hasTestTag("activity-zones-card"))
        compose.onRoot().captureRoboImage("src/test/screenshots/activity-detail-zones-narrow-200-dark.png")
    }

    @Test
    fun activityDetailMissingDistanceWarningsDark() {
        val warnings = listOf(
            "O arquivo não trouxe a identificação do relógio.",
            "O arquivo tinha mais de uma sessão; só a primeira foi importada.",
        )
        compose.setContent {
            McTheme(darkTheme = true) {
                ActivityDetailContent(
                    state = ActivityDetailTestData.state(
                        storedActivity = ActivityDetailTestData.activity(distanceM = null),
                        importWarnings = warnings,
                    ),
                    onBack = {},
                )
            }
        }

        compose.onRoot().captureRoboImage("src/test/screenshots/activity-detail-missing-distance-dark.png")
    }

    @Test
    fun activityDetailSplitsNarrow200Dark() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                McTheme(darkTheme = true) {
                    ActivityDetailContent(state = ActivityDetailTestData.state(), onBack = {})
                }
            }
        }

        compose.onNodeWithTag("activity-detail-list")
            .performScrollToNode(hasTestTag("activity-splits-large-text"))
        compose.onRoot().captureRoboImage("src/test/screenshots/activity-detail-splits-narrow-200-dark.png")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
    fun activityDetailHeroNarrow200Dark() {
        val activity = ActivityDetailTestData.activity(
            distanceM = 42_200.0,
            alternates = listOf(
                ActivityDetailTestData.alternate(ActivitySource.TCX),
                ActivityDetailTestData.alternate(ActivitySource.GPX),
            ),
        )
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                McTheme(darkTheme = true) {
                    ActivityDetailContent(
                        state = ActivityDetailTestData.state(storedActivity = activity),
                        onBack = {},
                    )
                }
            }
        }

        compose.onRoot().captureRoboImage("src/test/screenshots/activity-detail-hero-narrow-200-dark.png")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
    fun activityDetailFeedbackNarrow200Dark() {
        val activity = ActivityDetailTestData.activity(
            userRpe = 4,
            userNote = "Confortável, dava para conversar.",
            userFeedbackAt = Instant.parse("2026-10-30T02:30:00Z"),
        )
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                McTheme(darkTheme = true) {
                    ActivityDetailContent(
                        state = ActivityDetailTestData.state(storedActivity = activity),
                        onBack = {},
                        onSaveFeedback = { _, _ -> },
                    )
                }
            }
        }

        compose.onNodeWithTag("activity-detail-list")
            .performScrollToNode(hasTestTag("activity-feedback-card"))
        compose.onRoot().captureRoboImage("src/test/screenshots/activity-detail-feedback-narrow-200-dark.png")
    }

    @Test
    fun workoutFeedbackDark() {
        compose.setContent {
            McTheme(darkTheme = true) {
                ActivityDetailContent(
                    state = ActivityDetailTestData.state(
                        comparison = ActivityDetailTestData.linkedComparison(),
                    ).copy(workoutFeedback = perfectFeedback()),
                    onBack = {},
                )
            }
        }

        compose.onNodeWithTag("activity-detail-list")
            .performScrollToNode(hasTestTag("workout-feedback-card"))
        compose.onRoot().captureRoboImage("src/test/screenshots/workout-feedback-dark.png")
    }

    @Test
    fun workoutFeedbackLight() {
        compose.setContent {
            McTheme(darkTheme = false) {
                ActivityDetailContent(
                    state = ActivityDetailTestData.state(
                        comparison = ActivityDetailTestData.linkedComparison(),
                    ).copy(workoutFeedback = perfectFeedback()),
                    onBack = {},
                )
            }
        }

        compose.onNodeWithTag("activity-detail-list")
            .performScrollToNode(hasTestTag("workout-feedback-card"))
        compose.onRoot().captureRoboImage("src/test/screenshots/workout-feedback-light.png")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
    fun workoutFeedbackNarrow200Dark() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                McTheme(darkTheme = true) {
                    ActivityDetailContent(
                        state = ActivityDetailTestData.state(
                            comparison = ActivityDetailTestData.linkedComparison(),
                        ).copy(workoutFeedback = perfectFeedback()),
                        onBack = {},
                    )
                }
            }
        }

        compose.onNodeWithTag("activity-detail-list")
            .performScrollToNode(hasTestTag("workout-feedback-card"))
        compose.onRoot().captureRoboImage("src/test/screenshots/workout-feedback-narrow-200-dark.png")
    }

    @Test
    fun workoutFeedbackAttentionDark() {
        val plan = requireNotNull(ActivityDetailTestData.linkedComparison().plan)
        val executed = ExecutedWorkout(
            durationSec = 1_800,
            distanceM = 5_000.0,
            averagePace = Pace.fromSecondsPerKm(360),
            averageHeartRate = 168,
            rpe = null,
            source = ExecutionSource.ACTIVITY,
            modality = ActivityModality.UNKNOWN,
        )
        compose.setContent {
            McTheme(darkTheme = true) {
                ActivityDetailContent(
                    state = ActivityDetailTestData.state(
                        comparison = SessionComparisonCalculator.compare(plan, executed),
                    ).copy(workoutFeedback = WorkoutFeedbackCalculator.grade(plan, executed)),
                    onBack = {},
                )
            }
        }

        compose.onNodeWithTag("activity-detail-list")
            .performScrollToNode(hasTestTag("workout-feedback-card"))
        compose.onRoot().captureRoboImage("src/test/screenshots/workout-feedback-attention-dark.png")
    }

    /** Perfect easy grade over the linked-comparison fake plan (ADR 0111). */
    private fun perfectFeedback(): WorkoutFeedback {
        val plan = ActivityDetailTestData.linkedComparison().plan
        val executed = ExecutedWorkout(
            durationSec = 1_800,
            distanceM = 5_100.0,
            averagePace = Pace.fromSecondsPerKm(353),
            averageHeartRate = 150,
            rpe = 5,
            source = ExecutionSource.ACTIVITY,
            modality = ActivityModality.UNKNOWN,
        )
        return WorkoutFeedbackCalculator.grade(plan, executed)
    }

    @Test
    fun activityDetailRouteStoryDark() {
        val route = RouteData(
            points = listOf(
                RoutePoint(0.1f, 0.9f),
                RoutePoint(0.35f, 0.55f),
                RoutePoint(0.6f, 0.7f),
                RoutePoint(0.85f, 0.2f),
            ),
            kmMarks = listOf(
                RouteKmMark(1, 0.35f, 0.55f),
                RouteKmMark(2, 0.6f, 0.7f),
                RouteKmMark(3, 0.75f, 0.45f),
            ),
            elevationProfile = listOf(0f, 0.25f, 0.6f, 0.45f, 1f, 0.8f),
        )
        compose.setContent {
            McTheme(darkTheme = true) {
                ActivityDetailContent(
                    state = ActivityDetailTestData.state().copy(routeData = route),
                    onBack = {},
                )
            }
        }

        compose.onNodeWithTag("activity-detail-list")
            .performScrollToNode(hasTestTag("activity-route-card"))
        compose.onRoot().captureRoboImage("src/test/screenshots/activity-detail-route-story-dark.png")
    }
}
