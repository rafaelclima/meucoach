package com.meucoach.core.domain.coach.gateway

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test

class CoachGatewayContractsTest {

    @Test
    fun `pagination validates limit and cursor`() {
        assertThatThrownBy { HealthQuery(limit = 0) }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { HealthQuery(limit = 21) }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { HealthQuery(cursor = "-1") }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { HealthQuery(cursor = "abc") }.isInstanceOf(IllegalArgumentException::class.java)
        HealthQuery(limit = 1)
        HealthQuery(limit = 20, cursor = "0")
    }

    @Test
    fun `pagination reports truncated and next cursor`() {
        val items = (1..12).toList()

        val page = GatewayPagination.page(items, limit = 5, cursor = null)
        assertThat(page.items).containsExactly(1, 2, 3, 4, 5)
        assertThat(page.meta.count).isEqualTo(5)
        assertThat(page.meta.truncated).isTrue()
        assertThat(page.meta.nextCursor).isEqualTo("5")

        val last = GatewayPagination.page(items, limit = 5, cursor = "10")
        assertThat(last.items).containsExactly(11, 12)
        assertThat(last.meta.truncated).isFalse()
        assertThat(last.meta.nextCursor).isNull()

        val beyond = GatewayPagination.page(items, limit = 5, cursor = "99")
        assertThat(beyond.items).isEmpty()
        assertThat(beyond.meta.count).isEqualTo(0)
        assertThat(beyond.meta.truncated).isFalse()
    }

    @Test
    fun `dates must be ISO local and range ordered`() {
        assertThatThrownBy { HealthQuery(from = "22/12/2026") }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { HealthQuery(from = "2026-12-23", to = "2026-12-22") }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThat(GatewayDates.parseLocalDate("2026-12-23", "date").toString()).isEqualTo("2026-12-23")
    }

    @Test
    fun `plan week start must be a Monday`() {
        assertThatThrownBy { PlanQuery(weekStart = "2026-12-22") }
            .isInstanceOf(IllegalArgumentException::class.java)
        PlanQuery(weekStart = "2026-12-21")
    }

    @Test
    fun `progress weeks bounded 1 to 20`() {
        assertThatThrownBy { ProgressQuery(weeks = 0) }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { ProgressQuery(weeks = 21) }.isInstanceOf(IllegalArgumentException::class.java)
        ProgressQuery(weeks = 4)
    }

    @Test
    fun `calculate pace from time and distance`() {
        val result = CoachCalculator.calculate(
            CalculateQuery(CalculateKind.PACE_FROM_TIME_DISTANCE, timeSec = 1500, distanceM = 5000.0),
        )
        assertThat(result.paceSecPerKm).isEqualTo(300)
        assertThat(result.pace).isEqualTo("5:00")
    }

    @Test
    fun `calculate time from pace and distance`() {
        val result = CoachCalculator.calculate(
            CalculateQuery(CalculateKind.TIME_FROM_PACE_DISTANCE, paceSecPerKm = 300, distanceM = 10_000.0),
        )
        assertThat(result.timeSec).isEqualTo(3000)
        assertThat(result.time).isEqualTo("50:00")
    }

    @Test
    fun `calculate distance from pace and time`() {
        val result = CoachCalculator.calculate(
            CalculateQuery(CalculateKind.DISTANCE_FROM_PACE_TIME, paceSecPerKm = 315, timeSec = 3150),
        )
        assertThat(result.distanceM).isEqualTo(10_000.0)
        assertThat(result.distanceKm).isEqualTo(10.0)
    }

    @Test
    fun `calculate half time`() {
        val result = CoachCalculator.calculate(CalculateQuery(CalculateKind.HALF_TIME, timeSec = 3150))
        assertThat(result.halfTimeSec).isEqualTo(1575)
        assertThat(result.halfTime).isEqualTo("26:15")
    }

    @Test
    fun `calculate rejects missing or non-positive inputs`() {
        assertThatThrownBy { CalculateQuery(CalculateKind.PACE_FROM_TIME_DISTANCE, timeSec = 1500) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy {
            CalculateQuery(
                CalculateKind.PACE_FROM_TIME_DISTANCE,
                timeSec = 1500,
                distanceM = 0.0,
            )
        }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy {
            CalculateQuery(CalculateKind.DISTANCE_FROM_PACE_TIME, paceSecPerKm = 0, timeSec = 100)
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `knowledge resolves catalog ids and keywords`() {
        assertThat(CoachKnowledge.lookup("R-LOAD-03").matches.map { it.id }).contains("R-LOAD-03")
        assertThat(CoachKnowledge.lookup("acwr").matches.map { it.id }).contains("R-LOAD-03")
        assertThat(CoachKnowledge.lookup("VDOT").matches.map { it.id }).contains("R-CAL-01")
        assertThat(CoachKnowledge.lookup("taper").matches.map { it.id }).contains("R-PLAN-05")
        assertThat(CoachKnowledge.lookup("EV-GABBETT-2016").matches.map { it.id })
            .contains("EV-GABBETT-2016")
    }

    @Test
    fun `knowledge unknown topic returns no matches`() {
        val result = CoachKnowledge.lookup("topico-inexistente-xyz")
        assertThat(result.matches).isEmpty()
    }

    @Test
    fun `knowledge rejects blank topic`() {
        assertThatThrownBy { KnowledgeQuery(topic = "  ") }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `search activities query validates dates limit and cursor`() {
        assertThatThrownBy { SearchActivitiesQuery(limit = 0) }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { SearchActivitiesQuery(limit = 21) }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { SearchActivitiesQuery(cursor = "-1") }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { SearchActivitiesQuery(from = "2026-12-23", to = "2026-12-22") }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { SearchActivitiesQuery(from = "23/12/2026") }
            .isInstanceOf(IllegalArgumentException::class.java)
        SearchActivitiesQuery(
            from = "2026-12-20",
            to = "2026-12-20",
            sport = com.meucoach.core.model.Sport.RUNNING,
            modality = com.meucoach.core.model.ActivityModality.OUTDOOR,
            limit = 20,
            cursor = "0",
        )
    }

    @Test
    fun `activity and series queries validate id bucket limit and cursor`() {
        assertThatThrownBy { ActivityQuery(activityId = "  ") }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { ActivitySeriesQuery(activityId = "") }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { ActivitySeriesQuery(activityId = "act-1", limit = 21) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { ActivitySeriesQuery(activityId = "act-1", cursor = "x") }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThat(ActivitySeriesQuery(activityId = "act-1").bucket).isEqualTo(SeriesBucket.KM)
        ActivitySeriesQuery(activityId = "act-1", bucket = SeriesBucket.FIVE_MINUTES, limit = 1, cursor = "5")
    }

    @Test
    fun `chat history query validates dates search length limit and cursor`() {
        assertThatThrownBy { ChatHistoryQuery(limit = 0) }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { ChatHistoryQuery(from = "2026-12-23", to = "2026-12-22") }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { ChatHistoryQuery(searchText = "x".repeat(101)) }
            .isInstanceOf(IllegalArgumentException::class.java)
        ChatHistoryQuery(from = "2026-12-20", to = "2026-12-21", searchText = "prova", limit = 20, cursor = "0")
        ChatHistoryQuery(searchText = "")
    }

    @Test
    fun `app state query and snapshots carry no denylisted values`() {
        val input = AppStateInput(
            healthSync = HealthSyncSnapshot(lastSyncedDate = "2026-12-23"),
            treadmillOverrideDate = "2026-12-23",
            lowImpactWalkDate = "2026-12-22",
            coachModel = CoachModelSnapshot(installed = true, selectedModelId = "gemma-test", state = "Installed"),
            coachLocal = CoachLocalSnapshot(enabled = true, licenseAccepted = true),
        )
        assertThat(input.treadmillOverrideDate).isEqualTo("2026-12-23")
        assertThat(AppStateQuery()).isNotNull
        assertThat(AppStateDto(date = "2026-12-23", timezone = "America/Sao_Paulo").excludedStores)
            .contains("DATA_EPOCH", "TOUR", "STORY", "TIPS")
    }

    @Test
    fun `coverage registry names every table with no CL-02b deferral left`() {
        assertThat(CoachGatewayCoverage.tables.keys).contains(
            "athlete_profile",
            "daily_metrics",
            "daily_check_ins",
            "weekly_plans",
            "planned_sessions",
            "daily_prescriptions",
            "session_executions",
            "weekly_plan_revisions",
            "race_events",
            "weather_snapshots",
            "activities",
            "laps",
            "sample_blobs",
            "activity_alternates",
            "import_jobs",
            "chat_turns",
        )
        assertThat(CoachGatewayCoverage.deferredToCl02b).isEmpty()
        assertThat(CoachGatewayCoverage.tables.getValue("import_jobs").columns)
            .containsEntry("status", ColumnDisposition.AGGREGATE_ONLY)
            .containsEntry("fileName", ColumnDisposition.DENIED)
            .containsEntry("sha256", ColumnDisposition.DENIED)
            .containsEntry("errorMessage", ColumnDisposition.DENIED)
        assertThat(CoachGatewayCoverage.tables.getValue("activities").columns)
            .containsEntry("sourceId", ColumnDisposition.DENIED)
            .containsEntry("deletedAt", ColumnDisposition.DENIED)
            .containsEntry("userRpe", ColumnDisposition.DENIED)
            .containsEntry("userNote", ColumnDisposition.DENIED)
            .containsEntry("userFeedbackAt", ColumnDisposition.DENIED)
            .containsEntry("sport", ColumnDisposition.EXPOSED)
        assertThat(CoachGatewayCoverage.tables.getValue("sample_blobs").columns)
            .containsEntry("bytes", ColumnDisposition.DENIED)
        assertThat(CoachGatewayCoverage.tables.getValue("chat_turns").columns)
            .containsEntry("inputsHash", ColumnDisposition.DENIED)
            .containsEntry("expiresAt", ColumnDisposition.DENIED)
            .containsEntry("body", ColumnDisposition.EXPOSED)
    }
}
