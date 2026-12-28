package com.meucoach.core.data.health

import androidx.health.connect.client.records.ExerciseLap
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.units.Length
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Sport
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

/**
 * ADR 0105: pure mapper from Health Connect exercise sessions to the canonical
 * model. Records are constructible on the JVM (SleepSessionRecord precedent);
 * aggregates arrive pre-filtered by origin from the adapter.
 */
class HealthConnectExerciseMapperTest {
    private val now: Instant = Instant.parse("2026-10-30T12:00:00Z")
    private val start: Instant = Instant.parse("2026-10-29T10:00:00Z")

    @Test
    fun `maps a complete running session with laps and heart rate`() {
        val candidate = candidate(
            session = session(
                laps = listOf(
                    lap(start, start.plusSeconds(900), 2_500.0),
                    lap(start.plusSeconds(900), start.plusSeconds(1_800), 2_500.0),
                ),
            ),
            distanceM = 5_000.0,
            averageHeartRate = 150,
            maxHeartRate = 170,
            calories = 320,
            samples = listOf(
                HealthExerciseHrSample(start.plusSeconds(60), 140),
                HealthExerciseHrSample(start.plusSeconds(840), 145),
                HealthExerciseHrSample(start.plusSeconds(960), 155),
            ),
        )

        val mapped = (HealthConnectExerciseMapper.map(candidate, now) as HealthExerciseMapping.Mapped).activity

        assertThat(mapped.source).isEqualTo(ActivitySource.HEALTH_CONNECT)
        assertThat(mapped.sport).isEqualTo(Sport.RUNNING)
        assertThat(mapped.startTime).isEqualTo(start)
        assertThat(mapped.durationSec).isEqualTo(1_800)
        assertThat(mapped.distanceM).isEqualTo(5_000.0)
        assertThat(mapped.averagePace?.secondsPerKm).isEqualTo(360)
        assertThat(mapped.averageHeartRate).isEqualTo(150)
        assertThat(mapped.maxHeartRate).isEqualTo(170)
        assertThat(mapped.calories).isEqualTo(320)
        assertThat(mapped.sourceId).isEqualTo("health-connect:session-1")
        assertThat(mapped.modality).isEqualTo(ActivityModality.UNKNOWN)
        assertThat(mapped.modalitySource).isNull()
        assertThat(mapped.samples).isEmpty()
        assertThat(mapped.laps).hasSize(2)
        assertThat(mapped.laps[0].distanceM).isEqualTo(2_500.0)
        assertThat(mapped.laps[0].averageHeartRate).isEqualTo(143)
        assertThat(mapped.laps[1].averageHeartRate).isEqualTo(155)
    }

    @Test
    fun `treadmill sessions map to the treadmill sport and modality`() {
        val mapped = (
            HealthConnectExerciseMapper.map(
                candidate(session(type = ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL)),
                now,
            ) as HealthExerciseMapping.Mapped
            ).activity

        assertThat(mapped.sport).isEqualTo(Sport.TREADMILL)
        assertThat(mapped.modality).isEqualTo(ActivityModality.TREADMILL)
        assertThat(mapped.modalitySource).isEqualTo(ModalitySource.PARSER)
    }

    @Test
    fun `non running sessions are skipped without reaching the repository`() {
        val walking = HealthConnectExerciseMapper.map(
            candidate(session(type = ExerciseSessionRecord.EXERCISE_TYPE_WALKING)),
            now,
        )
        val other = HealthConnectExerciseMapper.map(
            candidate(session(type = ExerciseSessionRecord.EXERCISE_TYPE_OTHER_WORKOUT)),
            now,
        )

        assertThat(walking).isEqualTo(HealthExerciseMapping.Skipped(HealthExerciseSkip.NON_RUNNING))
        assertThat(other).isEqualTo(HealthExerciseMapping.Skipped(HealthExerciseSkip.NON_RUNNING))
    }

    @Test
    fun `a session without any distance evidence is skipped instead of recording zero`() {
        val noAggregate = HealthConnectExerciseMapper.map(
            candidate(distanceM = null, session = session(laps = listOf(lap(start, start.plusSeconds(1_800), null)))),
            now,
        )
        val zeroAggregate = HealthConnectExerciseMapper.map(
            candidate(distanceM = 0.0, session = session()),
            now,
        )

        assertThat(noAggregate).isEqualTo(HealthExerciseMapping.Skipped(HealthExerciseSkip.NO_DISTANCE))
        assertThat(zeroAggregate).isEqualTo(HealthExerciseMapping.Skipped(HealthExerciseSkip.NO_DISTANCE))
    }

    @Test
    fun `laps provide the distance when the aggregate is missing`() {
        val mapped = (
            HealthConnectExerciseMapper.map(
                candidate(
                    distanceM = null,
                    session = session(laps = listOf(lap(start, start.plusSeconds(1_800), 5_000.0))),
                ),
                now,
            ) as HealthExerciseMapping.Mapped
            ).activity

        assertThat(mapped.distanceM).isEqualTo(5_000.0)
        assertThat(mapped.averagePace?.secondsPerKm).isEqualTo(360)
    }

    @Test
    fun `sub-minute auto-detect fragments are skipped as invalid`() {
        // Device evidence: a 4s/7m fragment minutes before a real run.
        val fragment = HealthConnectExerciseMapper.map(
            candidate(
                session = session(start = start, end = start.plusSeconds(4)),
                distanceM = 7.0,
            ),
            now,
        )

        assertThat(fragment).isEqualTo(HealthExerciseMapping.Skipped(HealthExerciseSkip.INVALID_DURATION))
    }

    @Test
    fun `future and invalid sessions are skipped`() {
        val future = HealthConnectExerciseMapper.map(
            candidate(session(start = now.plusSeconds(3600))),
            now,
        )

        assertThat(future).isEqualTo(HealthExerciseMapping.Skipped(HealthExerciseSkip.FUTURE))
    }

    @Test
    fun `implausible heart rates are dropped instead of failing the session`() {
        val mapped = (
            HealthConnectExerciseMapper.map(
                candidate(
                    session = session(),
                    averageHeartRate = 260,
                    maxHeartRate = 20,
                    samples = listOf(
                        HealthExerciseHrSample(start.plusSeconds(60), 10),
                        HealthExerciseHrSample(start.plusSeconds(120), 300),
                        HealthExerciseHrSample(start.plusSeconds(180), 150),
                    ),
                ),
                now,
            ) as HealthExerciseMapping.Mapped
            ).activity

        assertThat(mapped.averageHeartRate).isNull()
        assertThat(mapped.maxHeartRate).isNull()
    }

    @Test
    fun `an empty metadata id falls back to a stable origin and window key`() {
        val mapped = (
            HealthConnectExerciseMapper.map(candidate(session(metadataId = "")), now)
                as HealthExerciseMapping.Mapped
            ).activity

        assertThat(mapped.sourceId)
            .isEqualTo("health-connect:${start.epochSecond}:${start.plusSeconds(1_800).epochSecond}")
    }

    private fun candidate(
        session: ExerciseSessionRecord,
        distanceM: Double? = 5_000.0,
        averageHeartRate: Int? = 150,
        maxHeartRate: Int? = 170,
        calories: Int? = 320,
        samples: List<HealthExerciseHrSample> = emptyList(),
    ) = HealthExerciseCandidate(
        session = session,
        distanceM = distanceM,
        averageHeartRate = averageHeartRate,
        maxHeartRate = maxHeartRate,
        calories = calories,
        heartRateSamples = samples,
    )

    private fun session(
        start: Instant = this.start,
        end: Instant? = null,
        type: Int = ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
        laps: List<ExerciseLap> = emptyList(),
        metadataId: String = "session-1",
    ) = ExerciseSessionRecord(
        startTime = start,
        startZoneOffset = ZoneOffset.UTC,
        endTime = end ?: start.plusSeconds(1_800),
        endZoneOffset = ZoneOffset.UTC,
        metadata = Metadata.manualEntryWithId(metadataId),
        exerciseType = type,
        laps = laps,
    )

    private fun lap(start: Instant, end: Instant, distanceM: Double?) = ExerciseLap(
        startTime = start,
        endTime = end,
        length = distanceM?.let(Length::meters),
    )
}
