package com.meucoach.app.ui.activities

import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.Distance
import com.meucoach.core.model.Pace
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
        ).single()

        assertThat(section.count).isEqualTo(2)
        assertThat(section.knownDistanceCount).isEqualTo(2)
        assertThat(section.totalDistanceMeters).isEqualTo(8_250.5)
        assertThat(section.totalDurationSec).isEqualTo(4_200)
        assertThat(monthSummary(section)).isEqualTo("2 corridas · 8,3 km · 1 h 10 min")
    }

    @Test
    fun `ignores placeholder zero distances in the month total`() {
        val section = activityMonthSections(
            activities = listOf(
                activity("run-1", "2026-12-02T10:00:00Z", meters = 5_000.0),
                activity("run-2", "2026-12-07T10:00:00Z", hasDistance = false),
            ),
        ).single()

        assertThat(section.count).isEqualTo(2)
        assertThat(section.knownDistanceCount).isEqualTo(1)
        assertThat(section.totalDistanceMeters).isEqualTo(5_000.0)
        assertThat(monthSummary(section)).isEqualTo("2 corridas · 5,0 km (1 de 2 com distância) · 1 h 10 min")
    }

    @Test
    fun `month summary omits the distance when no activity measured one`() {
        val section = activityMonthSections(
            activities = listOf(
                activity("run-1", "2026-12-02T10:00:00Z", hasDistance = false),
                activity("run-2", "2026-12-07T10:00:00Z", hasDistance = false),
            ),
        ).single()

        assertThat(section.count).isEqualTo(2)
        assertThat(section.knownDistanceCount).isZero()
        assertThat(section.totalDistanceMeters).isZero()
        assertThat(monthSummary(section)).isEqualTo("2 corridas · 1 h 10 min")
    }

    @Test
    fun `month summary reports how many runs measured distance in a mixed month`() {
        val section = activityMonthSections(
            activities = listOf(
                activity("run-1", "2026-12-02T10:00:00Z", meters = 5_000.0),
                activity("run-2", "2026-12-05T10:00:00Z", meters = 3_000.0),
                activity("run-3", "2026-12-07T10:00:00Z", hasDistance = false),
            ),
        ).single()

        assertThat(section.knownDistanceCount).isEqualTo(2)
        assertThat(section.totalDistanceMeters).isEqualTo(8_000.0)
        assertThat(section.totalDurationSec).isEqualTo(6_300)
        assertThat(monthSummary(section)).isEqualTo("3 corridas · 8,0 km (2 de 3 com distância) · 1 h 45 min")
    }

    @Test
    fun `groups each activity by the month in its own zone`() {
        val instant = "2026-01-01T02:30:00Z"

        val sections = activityMonthSections(
            activities = listOf(
                activity("new-year-sao-paulo", instant, zoneId = "America/Sao_Paulo"),
                activity("new-year-utc", instant, zoneId = "UTC"),
            ),
        )

        assertThat(sections.map { it.month }).containsExactly(
            YearMonth.of(2026, 1),
            YearMonth.of(2025, 12),
        )
        assertThat(sections[0].activities.map { it.id }).containsExactly("new-year-utc")
        assertThat(sections[1].activities.map { it.id }).containsExactly("new-year-sao-paulo")
    }

    @Test
    fun `keeps activities from different zones together when each local date is the same month`() {
        val sections = activityMonthSections(
            activities = listOf(
                activity("dec-sao-paulo", "2026-12-10T12:00:00Z", zoneId = "America/Sao_Paulo"),
                activity("dec-utc", "2026-12-02T10:00:00Z", zoneId = "UTC"),
            ),
        )

        assertThat(sections).hasSize(1)
        assertThat(sections.single().month).isEqualTo(YearMonth.of(2026, 12))
        assertThat(sections.single().activities.map { it.id }).containsExactly("dec-sao-paulo", "dec-utc")
    }

    @Test
    fun `keeps the same month in different years as separate sections`() {
        val sections = activityMonthSections(
            activities = listOf(
                activity("dec-2026", "2026-12-02T10:00:00Z"),
                activity("dec-2025", "2025-12-02T10:00:00Z"),
            ),
        )

        assertThat(sections.map { it.month }).containsExactly(
            YearMonth.of(2026, 12),
            YearMonth.of(2025, 12),
        )
    }

    @Test
    fun `returns no sections for an empty log`() {
        assertThat(activityMonthSections(emptyList())).isEmpty()
    }

    private fun activity(
        id: String,
        startTime: String,
        meters: Double = 5_000.0,
        zoneId: String = "UTC",
        hasDistance: Boolean = true,
    ) = ActivitySummary(
        id = id,
        source = ActivitySource.GPX,
        sport = Sport.RUNNING,
        startTime = Instant.parse(startTime),
        durationSec = 2_100,
        distance = Distance(if (hasDistance) meters else 0.0),
        zoneId = zoneId,
        hasDistance = hasDistance,
    )

    @Test
    fun `row texts match the shared formatters for talkback and visuals`() {
        val run = activity(
            id = "run-1",
            startTime = "2026-12-02T10:00:00Z",
            meters = 5_000.0,
            zoneId = "America/Sao_Paulo",
        ).copy(averagePace = Pace.of(minutes = 7, seconds = 0))
        val zoneId = ZoneId.of(run.zoneId)

        val texts = activityRowTexts(run, linked = true)

        assertThat(texts.description).isEqualTo(activityRowDescription(run, zoneId, linked = true))
        assertThat(texts.secondary).isEqualTo(activitySecondaryLabel(run, zoneId))
        assertThat(texts.pace).isEqualTo(activityPaceValue(run))
        assertThat(texts.dayOfMonth).isEqualTo(formatDayOfMonth(run.startTime, zoneId))
        assertThat(texts.weekday).isEqualTo(formatWeekdayShort(run.startTime, zoneId))
        assertThat(texts.distance).isEqualTo("5,00 km")
    }

    @Test
    fun `visible activities cap the preview until fully expanded`() {
        val activities = (1..12).map { day ->
            activity("run-$day", "2026-12-${day.toString().padStart(2, '0')}T10:00:00Z")
        }
        val section = activityMonthSections(activities).single()

        assertThat(section.visibleActivities(fullyExpanded = false)).hasSize(10)
        assertThat(section.remainingCount(fullyExpanded = false)).isEqualTo(2)
        assertThat(section.visibleActivities(fullyExpanded = true)).hasSize(12)
        assertThat(section.remainingCount(fullyExpanded = true)).isZero()
    }

    @Test
    fun `sums the month duration even when distances are missing`() {
        val section = activityMonthSections(
            activities = listOf(
                activity("run-1", "2026-12-02T10:00:00Z", hasDistance = false),
                activity("run-2", "2026-12-07T10:00:00Z", hasDistance = false),
            ),
        ).single()

        assertThat(section.totalDurationSec).isEqualTo(4_200)
    }
}
