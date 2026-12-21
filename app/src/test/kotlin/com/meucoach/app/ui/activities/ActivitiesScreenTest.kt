package com.meucoach.app.ui.activities

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.core.data.db.entity.ImportJobStatus
import com.meucoach.core.data.repository.ImportJobSummary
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
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ActivitiesScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun hideFirstRunTip() {
        FirstRunTipStore(ApplicationProvider.getApplicationContext<Context>())
            .markShown("first-import")
    }

    @Test
    fun `latest month starts expanded and older months stay collapsed`() {
        setContent(
            listOf(
                activity("dec-02", "2026-12-02T10:00:00Z"),
                activity("dec-07", "2026-12-07T10:00:00Z"),
                activity("dec-09", "2026-12-09T10:00:00Z"),
                activity("nov-30", "2026-11-30T10:00:00Z"),
            ),
        )

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-month-2026-12"))
        compose.onNodeWithTag("activity-month-2026-12")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expandido"))
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-row-dec-02"))
        compose.onNodeWithTag("activity-row-dec-02").assertIsDisplayed()
        compose.onNodeWithTag("activity-row-nov-30").assertDoesNotExist()

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-month-2026-11"))
        compose.onNodeWithTag("activity-month-2026-11")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Recolhido"))
    }

    @Test
    fun `sparse latest month also opens the previous month`() {
        setContent(
            listOf(
                activity("dec-02", "2026-12-02T10:00:00Z"),
                activity("nov-30", "2026-11-30T10:00:00Z"),
            ),
        )

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-month-2026-12"))
        compose.onNodeWithTag("activity-month-2026-12")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expandido"))
        compose.onNodeWithTag("activity-month-2026-11")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expandido"))

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-row-dec-02"))
        compose.onNodeWithTag("activity-row-dec-02").assertIsDisplayed()
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-row-nov-30"))
        compose.onNodeWithTag("activity-row-nov-30").assertIsDisplayed()
    }

    @Test
    fun `tapping an older month reveals its runs`() {
        setContent(
            listOf(
                activity("dec-02", "2026-12-02T10:00:00Z"),
                activity("dec-07", "2026-12-07T10:00:00Z"),
                activity("dec-09", "2026-12-09T10:00:00Z"),
                activity("nov-30", "2026-11-30T10:00:00Z"),
            ),
        )

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-month-2026-11"))
        compose.onNodeWithTag("activity-month-2026-11")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Recolhido"))
            .performClick()

        compose.onNodeWithTag("activity-month-2026-11")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expandido"))
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-row-nov-30"))
        compose.onNodeWithTag("activity-row-nov-30").assertIsDisplayed()
    }

    @Test
    fun `tapping the open month collapses it`() {
        setContent(
            listOf(
                activity("dec-02", "2026-12-02T10:00:00Z"),
                activity("dec-07", "2026-12-07T10:00:00Z"),
            ),
        )

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-month-2026-12"))
        compose.onNodeWithTag("activity-month-2026-12").performClick()

        compose.onNodeWithTag("activity-month-2026-12")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Recolhido"))
        compose.onNodeWithTag("activity-row-dec-02").assertDoesNotExist()

        compose.onNodeWithTag("activity-month-2026-12").performClick()
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-row-dec-02"))
        compose.onNodeWithTag("activity-row-dec-02").assertIsDisplayed()
    }

    @Test
    fun `month shows ten runs and reveals the rest on demand`() {
        val activities = (1..12).map { day ->
            val suffix = day.toString().padStart(2, '0')
            activity("dec-$suffix", "2026-12-${suffix}T10:00:00Z")
        }
        setContent(activities)

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-month-more-2026-12"))
        compose.onNodeWithTag("activity-month-more-2026-12").assertIsDisplayed()
        compose.onNodeWithText("Ver mais 2 corridas", useUnmergedTree = true).assertExists()

        compose.onNodeWithTag("activity-month-more-2026-12").performClick()
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-row-dec-01"))
        compose.onNodeWithTag("activity-row-dec-01").assertIsDisplayed()
    }

    @Test
    fun `large font keeps the compact row readable`() {
        setContent(listOf(activity("dec-02", "2026-12-02T10:00:00Z")), fontScale = 2f)

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-row-dec-02"))
        compose.onNodeWithTag("activity-row-dec-02")
            .assertIsDisplayed()
            .assertContentDescriptionContains("5,00 km", substring = true)
            .assertContentDescriptionContains("7:00/km", substring = true)
    }

    @Test
    fun `activity row speaks the full date and metrics`() {
        setContent(listOf(activity("dec-02", "2026-12-02T10:00:00Z")))

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-row-dec-02"))
        compose.onNodeWithTag("activity-row-dec-02")
            .assertContentDescriptionContains("qua, 2 dez · 10:00", substring = true)
            .assertContentDescriptionContains("5,00 km · 35:00 · 7:00/km", substring = true)
    }

    @Test
    fun `imports stay compact and keep failures visible`() {
        setContent(
            state = ActivitiesUiState(
                isLoading = false,
                activities = listOf(activity("dec-02", "2026-12-02T10:00:00Z")),
                recentImports = listOf(
                    job("ok-1", "ok-1.fit", ImportJobStatus.DONE),
                    job("failed", "falhou.fit", ImportJobStatus.FAILED, error = "Arquivo inválido"),
                    job("ok-2", "ok-2.fit", ImportJobStatus.DONE),
                ),
            ),
        )

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("imports-toggle"))
        compose.onNodeWithTag("imports-toggle")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Recolhido"))
        compose.onNodeWithText("falhou.fit", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("2 imports concluídos", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("ok-1.fit", useUnmergedTree = true).assertDoesNotExist()

        compose.onNodeWithTag("imports-toggle").performClick()
        compose.onNodeWithTag("imports-toggle")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expandido"))
        compose.onNodeWithText("ok-1.fit", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `shows the first-import tip at the top of the library while due`() {
        FirstRunTipStore(ApplicationProvider.getApplicationContext<Context>()).reset()
        setContent(
            ActivitiesUiState(
                isLoading = false,
                activities = listOf(activity("dec-02", "2026-12-02T10:00:00Z")),
                showFirstImportTip = true,
            ),
        )

        compose.onNodeWithTag("first-run-tip-first-import").assertIsDisplayed()
        compose.onNodeWithText("Corrida importada").assertIsDisplayed()
        compose.onNodeWithText("Corrida importada. Abra o detalhe para ver trechos, zonas e o planejado × executado.")
            .assertIsDisplayed()
    }

    private fun setContent(activities: List<ActivitySummary>, fontScale: Float = 1f) {
        setContent(
            state = ActivitiesUiState(isLoading = false, activities = activities),
            fontScale = fontScale,
        )
    }

    private fun setContent(state: ActivitiesUiState, fontScale: Float = 1f) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = fontScale),
            ) {
                McTheme(darkTheme = true) {
                    ActivitiesContent(
                        state = state,
                        onImportClick = {},
                        onMessageShown = {},
                        onActivityClick = {},
                        zoneId = ZoneId.of("UTC"),
                    )
                }
            }
        }
    }

    private fun activity(id: String, startTime: String, meters: Double = 5_000.0) = ActivitySummary(
        id = id,
        source = ActivitySource.GPX,
        sport = Sport.RUNNING,
        startTime = Instant.parse(startTime),
        durationSec = 2_100,
        distance = Distance(meters),
        averageHeartRate = 145,
        maxHeartRate = 160,
        averagePace = Pace.of(minutes = 7, seconds = 0),
        averageCadenceSpm = 174,
    )

    private fun job(id: String, fileName: String, status: ImportJobStatus, error: String? = null) = ImportJobSummary(
        id = id,
        fileName = fileName,
        status = status,
        activityId = null,
        errorCode = null,
        errorMessage = error,
        createdAt = Instant.parse("2026-12-02T10:00:00Z"),
        finishedAt = null,
    )
}
