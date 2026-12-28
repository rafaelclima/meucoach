package com.meucoach.app.ui.activities

import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.Distance
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Sport
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class ActivityHistoryFilterTest {
    private val today = LocalDate.of(2026, 12, 28)
    private val utc = ZoneId.of("UTC")

    @Test
    fun `inactive filter keeps the original list and order`() {
        val activities = listOf(
            activity("newest", "2026-12-27T10:00:00Z"),
            activity("oldest", "2026-11-01T10:00:00Z"),
            activity("middle", "2026-12-02T10:00:00Z"),
        )

        val result = filterActivities(activities, ActivityHistoryFilter(), today, utc)

        assertThat(result).containsExactlyElementsOf(activities)
        assertThat(result).isSameAs(activities)
    }

    @Test
    fun `isActive ignores blank queries and counts active facets`() {
        assertThat(ActivityHistoryFilter().isActive).isFalse()
        assertThat(ActivityHistoryFilter(query = "   ").isActive).isFalse()
        assertThat(ActivityHistoryFilter().activeFacetCount).isZero()
        assertThat(ActivityHistoryFilter(query = "   ").activeFacetCount).isZero()

        val queryOnly = ActivityHistoryFilter(query = "rua")
        assertThat(queryOnly.isActive).isTrue()
        assertThat(queryOnly.activeFacetCount).isZero()

        val allFacets = ActivityHistoryFilter(
            query = "rua",
            modality = ActivityModalityFilter.TREADMILL,
            source = ActivitySourceFilter.FIT,
            period = ActivityPeriodFilter.LAST_30_DAYS,
        )
        assertThat(allFacets.isActive).isTrue()
        assertThat(allFacets.activeFacetCount).isEqualTo(3)
    }

    @Test
    fun `filter labels match the pt-br copy`() {
        assertThat(ActivityModalityFilter.entries.map { it.label })
            .containsExactly("Todas", "Rua", "Esteira", "Não informada")
        assertThat(ActivitySourceFilter.entries.map { it.label })
            .containsExactly("Todas", "FIT", "TCX", "GPX")
        assertThat(ActivityPeriodFilter.entries.map { it.label })
            .containsExactly("Todos", "Este mês", "30 dias", "90 dias")
    }

    @Test
    fun `filters by modality preserving the input order`() {
        val activities = listOf(
            activity("unknown", "2026-12-02T10:00:00Z"),
            activity("outdoor", "2026-12-03T10:00:00Z", modality = ActivityModality.OUTDOOR),
            activity("treadmill", "2026-12-04T10:00:00Z", modality = ActivityModality.TREADMILL),
            activity("outdoor-2", "2026-12-05T10:00:00Z", modality = ActivityModality.OUTDOOR),
        )

        assertThat(ids(activities, ActivityHistoryFilter(modality = ActivityModalityFilter.OUTDOOR)))
            .containsExactly("outdoor", "outdoor-2")
        assertThat(ids(activities, ActivityHistoryFilter(modality = ActivityModalityFilter.TREADMILL)))
            .containsExactly("treadmill")
        assertThat(ids(activities, ActivityHistoryFilter(modality = ActivityModalityFilter.UNKNOWN)))
            .containsExactly("unknown")
        assertThat(ids(activities, ActivityHistoryFilter(modality = ActivityModalityFilter.ALL)))
            .containsExactly("unknown", "outdoor", "treadmill", "outdoor-2")
    }

    @Test
    fun `filters by source and keeps other sources only under all`() {
        val activities = listOf(
            activity("fit", "2026-12-02T10:00:00Z", source = ActivitySource.FIT),
            activity("tcx", "2026-12-03T10:00:00Z", source = ActivitySource.TCX),
            activity("gpx", "2026-12-04T10:00:00Z", source = ActivitySource.GPX),
            activity("manual", "2026-12-05T10:00:00Z", source = ActivitySource.MANUAL),
            activity("health", "2026-12-06T10:00:00Z", source = ActivitySource.HEALTH_CONNECT),
        )

        assertThat(ids(activities, ActivityHistoryFilter(source = ActivitySourceFilter.FIT)))
            .containsExactly("fit")
        assertThat(ids(activities, ActivityHistoryFilter(source = ActivitySourceFilter.TCX)))
            .containsExactly("tcx")
        assertThat(ids(activities, ActivityHistoryFilter(source = ActivitySourceFilter.GPX)))
            .containsExactly("gpx")
        assertThat(ids(activities, ActivityHistoryFilter(source = ActivitySourceFilter.ALL)))
            .containsExactly("fit", "tcx", "gpx", "manual", "health")
    }

    @Test
    fun `this month compares the local year month`() {
        val activities = listOf(
            activity("nov-end", "2026-11-30T10:00:00Z"),
            activity("dec-start", "2026-12-01T10:00:00Z"),
            activity("dec-today", "2026-12-28T10:00:00Z"),
            activity("dec-future", "2026-12-29T10:00:00Z"),
            activity("dec-2025", "2025-12-10T10:00:00Z"),
        )

        val result = ids(activities, ActivityHistoryFilter(period = ActivityPeriodFilter.THIS_MONTH))

        assertThat(result).containsExactly("dec-start", "dec-today", "dec-future")
    }

    @Test
    fun `last 30 days is an inclusive closed window ending today`() {
        val activities = listOf(
            activity("today", "2026-12-28T10:00:00Z"),
            activity("day-29", "2026-11-29T10:00:00Z"),
            activity("day-30", "2026-11-28T10:00:00Z"),
            activity("future", "2026-12-29T10:00:00Z"),
        )

        val result = ids(activities, ActivityHistoryFilter(period = ActivityPeriodFilter.LAST_30_DAYS))

        assertThat(result).containsExactly("today", "day-29")
    }

    @Test
    fun `last 90 days is an inclusive closed window ending today`() {
        val activities = listOf(
            activity("day-89", "2026-09-30T10:00:00Z"),
            activity("day-88", "2026-10-01T10:00:00Z"),
            activity("day-90", "2026-09-29T10:00:00Z"),
            activity("today", "2026-12-28T10:00:00Z"),
            activity("future", "2026-12-29T10:00:00Z"),
        )

        val result = ids(activities, ActivityHistoryFilter(period = ActivityPeriodFilter.LAST_90_DAYS))

        assertThat(result).containsExactly("day-89", "day-88", "today")
    }

    @Test
    fun `period uses the activity zone instead of the profile fallback`() {
        val instant = "2026-12-01T02:30:00Z"
        val activities = listOf(
            activity("utc", instant, zoneId = "UTC"),
            activity("sao-paulo", instant, zoneId = "America/Sao_Paulo"),
        )

        val result = filterActivities(
            activities = activities,
            filter = ActivityHistoryFilter(period = ActivityPeriodFilter.THIS_MONTH),
            today = LocalDate.of(2026, 12, 1),
            zoneId = ZoneId.of("Asia/Tokyo"),
        )

        assertThat(result.map { it.id }).containsExactly("utc")
    }

    @Test
    fun `unreadable activity zone falls back to the profile zone`() {
        val activities = listOf(activity("broken", "2026-12-01T02:30:00Z", zoneId = "not/a-zone"))

        val saoPaulo = filterActivities(
            activities = activities,
            filter = ActivityHistoryFilter(period = ActivityPeriodFilter.THIS_MONTH),
            today = LocalDate.of(2026, 12, 1),
            zoneId = ZoneId.of("America/Sao_Paulo"),
        )
        val utcResult = filterActivities(
            activities = activities,
            filter = ActivityHistoryFilter(period = ActivityPeriodFilter.THIS_MONTH),
            today = LocalDate.of(2026, 12, 1),
            zoneId = utc,
        )

        assertThat(saoPaulo).isEmpty()
        assertThat(utcResult.map { it.id }).containsExactly("broken")
    }

    @Test
    fun `search matches dates year and month names in the activity zone`() {
        val activities = listOf(
            activity("dec", "2026-12-02T10:00:00Z"),
            activity("jan", "2026-01-15T10:00:00Z"),
        )

        assertThat(searchIds(activities, "02/12")).containsExactly("dec")
        assertThat(searchIds(activities, "02/12/2026")).containsExactly("dec")
        assertThat(searchIds(activities, "2026")).containsExactly("dec", "jan")
        assertThat(searchIds(activities, "DEZ")).containsExactly("dec")
        assertThat(searchIds(activities, "dezembro")).containsExactly("dec")
        assertThat(searchIds(activities, "janeiro")).containsExactly("jan")
        assertThat(searchIds(activities, "03/12")).isEmpty()
    }

    @Test
    fun `search formats the date in the activity zone`() {
        val activity = activity("sp", "2026-12-02T02:30:00Z", zoneId = "America/Sao_Paulo")

        assertThat(searchIds(listOf(activity), "01/12/2026")).containsExactly("sp")
        assertThat(searchIds(listOf(activity), "02/12/2026")).isEmpty()
        assertThat(searchIds(listOf(activity), "dezembro")).containsExactly("sp")
    }

    @Test
    fun `search matches modality sport and source without accents or case`() {
        val activities = listOf(
            activity(
                "treadmill",
                "2026-12-02T10:00:00Z",
                source = ActivitySource.MANUAL,
                modality = ActivityModality.TREADMILL,
            ),
            activity(
                "outdoor",
                "2026-12-03T10:00:00Z",
                source = ActivitySource.MANUAL,
                modality = ActivityModality.OUTDOOR,
            ),
            activity(
                "walk",
                "2026-12-04T10:00:00Z",
                source = ActivitySource.MANUAL,
                sport = Sport.WALKING,
            ),
            activity(
                "fit",
                "2026-12-05T10:00:00Z",
                source = ActivitySource.FIT,
            ),
            activity("gpx", "2026-12-06T10:00:00Z", source = ActivitySource.GPX),
            activity("tcx", "2026-12-07T10:00:00Z", source = ActivitySource.TCX),
        )

        assertThat(searchIds(activities, "esteira")).containsExactly("treadmill")
        assertThat(searchIds(activities, "ESTEIRA")).containsExactly("treadmill")
        assertThat(searchIds(activities, "rua")).containsExactly("outdoor")
        assertThat(searchIds(activities, "corrida")).containsExactly(
            "treadmill",
            "outdoor",
            "fit",
            "gpx",
            "tcx",
        )
        assertThat(searchIds(activities, "caminhada")).containsExactly("walk")
        assertThat(searchIds(activities, "fit")).containsExactly("fit")
        assertThat(searchIds(activities, "gpx")).containsExactly("gpx")
        assertThat(searchIds(activities, "tcx")).containsExactly("tcx")
        assertThat(searchIds(activities, "  Rua  ")).containsExactly("outdoor")
    }

    @Test
    fun `search matches unknown modality with or without accent`() {
        val activities = listOf(
            activity("unknown", "2026-12-02T10:00:00Z"),
            activity("outdoor", "2026-12-03T10:00:00Z", modality = ActivityModality.OUTDOOR),
        )

        assertThat(searchIds(activities, "nao informada")).containsExactly("unknown")
        assertThat(searchIds(activities, "Não informada")).containsExactly("unknown")
    }

    @Test
    fun `search includes alternate sources`() {
        val activity = activity(
            "gpx-with-fit-alternate",
            "2026-12-02T10:00:00Z",
            source = ActivitySource.GPX,
            sources = listOf(ActivitySource.GPX, ActivitySource.FIT),
        )

        assertThat(searchIds(listOf(activity), "fit")).containsExactly("gpx-with-fit-alternate")
    }

    @Test
    fun `blank query does not narrow the results`() {
        val activities = listOf(
            activity("dec", "2026-12-02T10:00:00Z"),
            activity("jan", "2026-01-15T10:00:00Z"),
        )

        assertThat(ids(activities, ActivityHistoryFilter(query = "   \t ")))
            .containsExactly("dec", "jan")
    }

    @Test
    fun `combines query modality source and period without reordering`() {
        val activities = listOf(
            activity(
                "match-2",
                "2026-12-10T10:00:00Z",
                source = ActivitySource.FIT,
                modality = ActivityModality.TREADMILL,
            ),
            activity(
                "wrong-source",
                "2026-12-11T10:00:00Z",
                source = ActivitySource.GPX,
                modality = ActivityModality.TREADMILL,
            ),
            activity(
                "wrong-modality",
                "2026-12-12T10:00:00Z",
                source = ActivitySource.FIT,
                modality = ActivityModality.OUTDOOR,
            ),
            activity(
                "old",
                "2026-11-10T10:00:00Z",
                source = ActivitySource.FIT,
                modality = ActivityModality.TREADMILL,
            ),
            activity(
                "match-1",
                "2026-12-01T10:00:00Z",
                source = ActivitySource.FIT,
                modality = ActivityModality.TREADMILL,
            ),
        )
        val filter = ActivityHistoryFilter(
            query = "dezembro",
            modality = ActivityModalityFilter.TREADMILL,
            source = ActivitySourceFilter.FIT,
            period = ActivityPeriodFilter.THIS_MONTH,
        )

        assertThat(ids(activities, filter)).containsExactly("match-2", "match-1")
    }

    @Test
    fun `returns empty for an empty input list`() {
        val filter = ActivityHistoryFilter(
            query = "esteira",
            modality = ActivityModalityFilter.TREADMILL,
            source = ActivitySourceFilter.FIT,
            period = ActivityPeriodFilter.LAST_30_DAYS,
        )

        assertThat(filterActivities(emptyList(), filter, today, utc)).isEmpty()
    }

    private fun ids(activities: List<ActivitySummary>, filter: ActivityHistoryFilter): List<String> =
        filterActivities(activities, filter, today, utc).map { it.id }

    private fun searchIds(activities: List<ActivitySummary>, query: String): List<String> =
        ids(activities, ActivityHistoryFilter(query = query))

    private fun activity(
        id: String,
        startTime: String,
        source: ActivitySource = ActivitySource.GPX,
        sport: Sport = Sport.RUNNING,
        modality: ActivityModality = ActivityModality.UNKNOWN,
        sources: List<ActivitySource> = listOf(source),
        zoneId: String = "UTC",
    ) = ActivitySummary(
        id = id,
        source = source,
        sport = sport,
        startTime = Instant.parse(startTime),
        durationSec = 2_100,
        distance = Distance(5_000.0),
        modality = modality,
        modalitySource = if (modality == ActivityModality.UNKNOWN) null else ModalitySource.PARSER,
        sources = sources,
        zoneId = zoneId,
    )
}
