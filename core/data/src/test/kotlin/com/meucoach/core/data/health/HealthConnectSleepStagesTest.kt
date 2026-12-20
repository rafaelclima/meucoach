package com.meucoach.core.data.health

import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.metadata.Metadata
import com.meucoach.core.domain.health.HealthMetricsAggregator
import com.meucoach.core.domain.health.HealthRawData
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * T-29 (F-06): Health Connect 1.1.0 exposes optional sleep stages (including
 * AWAKE), but the provider's session semantics are unconfirmed. This locks the
 * documented contract: the whole start..end interval is counted and stages are
 * not subtracted (ADR 0049 §13, R-DATA-02).
 */
class HealthConnectSleepStagesTest {
    @Test
    fun `keeps the full session when stages include awake`() {
        val start = Instant.parse("2026-10-29T22:00:00Z")
        val end = Instant.parse("2026-10-30T06:00:00Z")
        val record = SleepSessionRecord(
            startTime = start,
            startZoneOffset = ZoneOffset.UTC,
            endTime = end,
            endZoneOffset = ZoneOffset.UTC,
            metadata = Metadata.manualEntry(),
            stages = listOf(
                stage(start, start.plusSeconds(180 * 60), SleepSessionRecord.STAGE_TYPE_LIGHT),
                stage(start.plusSeconds(180 * 60), start.plusSeconds(300 * 60), SleepSessionRecord.STAGE_TYPE_DEEP),
                stage(start.plusSeconds(300 * 60), start.plusSeconds(360 * 60), SleepSessionRecord.STAGE_TYPE_AWAKE),
                stage(start.plusSeconds(360 * 60), end, SleepSessionRecord.STAGE_TYPE_REM),
            ),
        )
        assertThat(record.stages.map { it.stage }).contains(SleepSessionRecord.STAGE_TYPE_AWAKE)

        val session = record.toHealthSleepSession()
        val day = HealthMetricsAggregator.aggregate(
            HealthRawData(sleepSessions = listOf(session)),
            ZoneId.of("UTC"),
            LocalDate.of(2026, 10, 29),
            LocalDate.of(2026, 10, 30),
        ).single()

        assertThat(session.start).isEqualTo(start)
        assertThat(session.end).isEqualTo(end)
        // 8 h total; subtracting the 60 min AWAKE stage would yield 420 min.
        assertThat(day.sleepDurationMin).isEqualTo(480)
    }

    private fun stage(start: Instant, end: Instant, type: Int) = SleepSessionRecord.Stage(
        startTime = start,
        endTime = end,
        stage = type,
    )
}
