package com.meucoach.app.ui.metrics

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.meucoach.core.data.health.HealthConnectStatus
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.health.DailyMetricsTrendsCalculator
import com.meucoach.core.domain.health.HealthMetric
import com.meucoach.core.domain.health.HealthMetricPoint
import com.meucoach.core.model.DailyMetrics
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthMetricsContentTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `shows the recovery summary and all metric charts`() {
        setContent(stateWithMetrics())

        compose.onNodeWithTag("metrics-import-list")
            .performScrollToNode(hasTestTag("health-coverage"))
        compose.onNodeWithTag("health-coverage").assertIsDisplayed()
        compose.onNodeWithTag("metrics-import-list")
            .performScrollToNode(hasTestTag("health-card-sleep"))
        compose.onNodeWithText("Sono").assertExists()
        compose
            .onNodeWithContentDescription("Sono nos últimos 30 dias", substring = true)
            .assertExists()
        listOf(
            "health-card-resting_heart_rate" to "FC de repouso nos últimos 30 dias",
            "health-card-hrv" to "Variabilidade cardíaca nos últimos 30 dias",
            "health-card-spo2" to "Oxigenação nos últimos 30 dias",
        ).forEach { (cardTag, description) ->
            compose.onNodeWithTag("metrics-import-list")
                .performScrollToNode(hasTestTag(cardTag))
            compose
                .onNodeWithContentDescription(description, substring = true)
                .assertExists()
        }
    }

    @Test
    fun `opens the table alternative for a metric`() {
        setContent(stateWithMetrics())

        val list = compose.onNodeWithTag("metrics-import-list")
        list.performScrollToNode(hasTestTag("health-table-sleep"))
        compose.onNodeWithTag("health-table-sleep").performClick()

        list.performScrollToNode(hasText("Ocultar tabela"))
        compose.onNodeWithText("Ocultar tabela").assertIsDisplayed()
        list.performScrollToNode(hasText("03/11"))
        compose.onNodeWithText("03/11").assertExists()
    }

    @Test
    fun `changes the health window`() {
        var selected: Int? = null
        setContent(stateWithMetrics(), onWindowSelected = { selected = it })

        compose.onNodeWithTag("metrics-import-list")
            .performScrollToNode(hasTestTag("health-window-7"))
        compose.onNodeWithTag("health-window-7").performClick()

        assertThat(selected).isEqualTo(7)
    }

    @Test
    fun `shows a centered spinner without a metrics header while not loaded`() {
        setContent(MetricsImportUiState(isLoaded = false))

        compose.onNodeWithTag("metrics-import-list")
            .performScrollToNode(hasTestTag("health-metrics-loading"))
        compose.onNodeWithTag("health-metrics-loading").assertIsDisplayed()
        compose.onNodeWithText("Como seu corpo chegou").assertDoesNotExist()
        compose.onNodeWithTag("health-coverage").assertDoesNotExist()
    }

    @Test
    fun `explains the empty state before asking for a source`() {
        setContent(MetricsImportUiState(isLoaded = true))

        compose.onNodeWithText("Fontes de dados").assertIsDisplayed()
        compose.onNodeWithTag("metrics-import-list")
            .performScrollToNode(hasTestTag("health-metrics-empty"))
        compose.onNodeWithText("Ainda sem dados de recuperação").assertIsDisplayed()
    }

    @Test
    fun `renders every metric card with a placeholder when a metric is absent`() {
        val base = stateWithMetrics()
        val trends = base.trends.copy(
            trends = base.trends.trends.map { trend ->
                if (trend.metric == HealthMetric.HRV) {
                    trend.copy(
                        points = emptyList(),
                        rollingAverage7d = emptyList(),
                        latest = HealthMetricPoint(LocalDate.of(2026, 10, 20), 61.0),
                        average7d = null,
                        baseline = null,
                        change = null,
                    )
                } else {
                    trend
                }
            },
        )

        setContent(base.copy(trends = trends))

        compose.onNodeWithTag("metrics-import-list")
            .performScrollToNode(hasTestTag("health-card-hrv"))
        compose.onNodeWithTag("health-card-hrv").assertIsDisplayed()
        compose.onNodeWithText("Sem medição neste período", substring = true).assertExists()
        compose.onNodeWithText("Última medição em 20/10").assertExists()
        compose.onNodeWithTag("health-table-hrv").assertDoesNotExist()
    }

    @Test
    fun `suppresses the delta pill at zero change`() {
        val base = stateWithMetrics()
        val flat = base.copy(
            trends = base.trends.copy(
                trends = base.trends.trends.map { trend ->
                    if (trend.metric == HealthMetric.SLEEP) {
                        trend.copy(change = 0.0, baseline = 420.0)
                    } else {
                        trend
                    }
                },
            ),
        )
        setContent(flat)

        compose.onNodeWithTag("metrics-import-list")
            .performScrollToNode(hasTestTag("health-card-sleep"))
        compose.onNodeWithText("sem mudança").assertExists()
        compose.onNodeWithText("0 min").assertDoesNotExist()
    }

    @Test
    fun `prefixes a real delta against the baseline`() {
        val base = stateWithMetrics()
        val moved = base.copy(
            trends = base.trends.copy(
                trends = base.trends.trends.map { trend ->
                    if (trend.metric == HealthMetric.SLEEP) {
                        trend.copy(change = 15.0, baseline = 420.0)
                    } else {
                        trend
                    }
                },
            ),
        )
        setContent(moved)

        compose.onNodeWithTag("metrics-import-list")
            .performScrollToNode(hasTestTag("health-card-sleep"))
        compose.onNodeWithText("vs. base +15 min").assertExists()
    }

    @Test
    fun `shows the card latest date when it is not today`() {
        val base = stateWithMetrics()
        val trends = base.trends.copy(
            trends = base.trends.trends.map { trend ->
                if (trend.metric == HealthMetric.SLEEP) {
                    trend.copy(latest = HealthMetricPoint(LocalDate.of(2026, 11, 1), 420.0))
                } else {
                    trend
                }
            },
        )
        setContent(base.copy(trends = trends))

        compose.onNodeWithTag("metrics-import-list")
            .performScrollToNode(hasTestTag("health-latest-date-sleep"))
        compose.onNodeWithText("há 3d · 01/11").assertIsDisplayed()
    }

    @Test
    fun `shows a hint when today's data has not arrived`() {
        setContent(
            state = stateWithMetrics(),
            healthState = connectedHealth(),
            today = LocalDate.of(2026, 11, 5),
        )

        compose.onNodeWithTag("metrics-import-list")
            .performScrollToNode(hasText("Os dados de hoje ainda não chegaram"))
        compose.onNodeWithText("Os dados de hoje ainda não chegaram").assertIsDisplayed()
        compose.onNodeWithTag("health-freshness-sync").assertIsDisplayed()
    }

    @Test
    fun `clicking the freshness action syncs`() {
        var synced = false
        compose.setContent {
            McTheme(darkTheme = true) {
                HealthContent(
                    state = stateWithMetrics(),
                    onPick = {},
                    onBack = {},
                    healthState = connectedHealth(),
                    onSync = { synced = true },
                    today = LocalDate.of(2026, 11, 5),
                )
            }
        }

        compose.onNodeWithTag("metrics-import-list")
            .performScrollToNode(hasTestTag("health-freshness-sync"))
        compose.onNodeWithTag("health-freshness-sync").performClick()

        assertThat(synced).isTrue()
    }

    @Test
    fun `shows only the last-sync caption when today already has data`() {
        val now = Instant.parse("2026-11-04T18:00:00Z")
        setContent(
            state = stateWithMetrics(),
            healthState = connectedHealth().copy(now = now, lastSyncedAt = now, zone = ZoneOffset.UTC),
            today = LocalDate.of(2026, 11, 4),
        )

        compose.onNodeWithText("Os dados de hoje ainda não chegaram").assertDoesNotExist()
        compose.onNodeWithTag("metrics-import-list")
            .performScrollToNode(hasTestTag("health-freshness-caption"))
        assertThat(
            compose.onAllNodesWithText("Atualizado agora").fetchSemanticsNodes(),
        ).isNotEmpty()
    }

    @Test
    fun `hides the hint when today's data is present`() {
        setContent(
            state = stateWithMetrics(),
            healthState = connectedHealth(),
            today = LocalDate.of(2026, 11, 4),
        )

        compose.onNodeWithText("Os dados de hoje ainda não chegaram").assertDoesNotExist()
    }

    private fun connectedHealth() = HealthConnectUiState(
        isLoading = false,
        status = HealthConnectStatus.AVAILABLE,
        missingPermissions = emptySet(),
    )

    private fun setContent(
        state: MetricsImportUiState,
        onWindowSelected: (Int) -> Unit = {},
        healthState: HealthConnectUiState = HealthConnectUiState(),
        today: LocalDate = LocalDate.now(),
    ) {
        compose.setContent {
            McTheme(darkTheme = true) {
                HealthContent(
                    state = state,
                    onPick = {},
                    onBack = {},
                    healthState = healthState,
                    onWindowSelected = onWindowSelected,
                    today = today,
                )
            }
        }
    }

    private fun stateWithMetrics(): MetricsImportUiState {
        val days = (0 until 30).map { offset ->
            val date = LocalDate.of(2026, 11, 4).minusDays((29 - offset).toLong())
            DailyMetrics(
                date = date,
                sleepDurationMin = 390 + (offset % 6) * 15,
                restingHeartRate = 58.0 + (offset % 4),
                hrvRmssdMs = 55.0 + (offset % 5) * 2,
                spo2Avg = 96.0 + (offset % 3) * 0.5,
            )
        }
        val trends = DailyMetricsTrendsCalculator().calculate(
            metrics = days,
            today = LocalDate.of(2026, 11, 4),
            windowDays = 30,
        )
        return MetricsImportUiState(
            isLoaded = true,
            storedDays = days.size,
            latestMetricDate = days.last().date,
            windowDays = 30,
            trends = trends,
        )
    }
}
