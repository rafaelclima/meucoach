package com.meucoach.app.ui.activities

import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.Distance
import com.meucoach.core.model.Sport
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

class ActivityMonthSectionsTest {
    @Test
    fun `groups by month in descending order and keeps the newest activity first`() {
        val sections = activityMonthSections(
            activities = listOf(
                activity("dec-02", "2026-12-02T10:00:00Z"),
                activity("nov-30", "2026-11-30T10:00:00Z"),
                activity("dec-07", "2026-12-07T10:00:00Z"),
            ),
            zoneId = ZoneId.of("UTC"),
        )

        assertThat(sections.map { it.month }).containsExactly(
            YearMonth.of(2026, 12),
            YearMonth.of(2026, 11),
        )
        assertThat(sections.first().activities.map { it.id }).containsExactly("dec-07", "dec-02")
    }

    @Test
    fun `sums the canonical distances and counts the activities`() {
        val section = activityMonthSections(
            activities = listOf(
                activity("run-1", "2026-12-02T10:00:00Z", meters = 5_000.0),
                activity("run-2", "2026-12-07T10:00:00Z", meters = 3_250.5),
            ),
            zoneId = ZoneId.of("UTC"),
        ).single()

        assertThat(section.count).isEqualTo(2)
        assertThat(section.totalDistanceMeters).isEqualTo(8_250.5)
    }

    @Test
    fun `uses the display zone to decide the month`() {
        val instant = "2026-01-01T02:30:00Z"

        val saoPaulo = activityMonthSections(
            activities = listOf(activity("new-year", instant)),
            zoneId = ZoneId.of("America/Sao_Paulo"),
        ).single()
        val utc = activityMonthSections(
            activities = listOf(activity("new-year", instant)),
            zoneId = ZoneId.of("UTC"),
        ).single()

        assertThat(saoPaulo.month).isEqualTo(YearMonth.of(2025, 12))
        assertThat(utc.month).isEqualTo(YearMonth.of(2026, 1))
    }

    @Test
    fun `keeps the same month in different years as separate sections`() {
        val sections = activityMonthSections(
            activities = listOf(
                activity("dec-2026", "2026-12-02T10:00:00Z"),
                activity("dec-2025", "2025-12-02T10:00:00Z"),
            ),
            zoneId = ZoneId.of("UTC"),
        )

        assertThat(sections.map { it.month }).containsExactly(
            YearMonth.of(2026, 12),
            YearMonth.of(2025, 12),
        )
    }

    @Test
    fun `returns no sections for an empty log`() {
        assertThat(activityMonthSections(emptyList(), ZoneId.of("UTC"))).isEmpty()
    }

    private fun activity(id: String, startTime: String, meters: Double = 5_000.0) = ActivitySummary(
        id = id,
        source = ActivitySource.GPX,
        sport = Sport.RUNNING,
        startTime = Instant.parse(startTime),
        durationSec = 2_100,
        distance = Distance(meters),
    )
}
