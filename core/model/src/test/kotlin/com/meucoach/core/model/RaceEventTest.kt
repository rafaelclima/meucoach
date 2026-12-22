package com.meucoach.core.model

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class RaceEventTest {
    private val at = Instant.parse("2026-11-10T12:00:00Z")
    private val date = LocalDate.of(2026, 12, 6)

    @Test
    fun `planned event requires no resolution timestamp or activity`() {
        val event = event()

        assertThat(event.status).isEqualTo(RaceStatus.PLANNED)
        assertThat(event.resolvedAt).isNull()
        assertThat(event.activityId).isNull()
        assertThat(event.distance.meters).isEqualTo(10_000.0)
    }

    @Test
    fun `completed event can exist without an activity`() {
        val completed = event(status = RaceStatus.COMPLETED, resolvedAt = at)

        assertThat(completed.status).isEqualTo(RaceStatus.COMPLETED)
        assertThat(completed.activityId).isNull()
    }

    @Test
    fun `completed event accepts an optional activity`() {
        val completed = event(
            status = RaceStatus.COMPLETED,
            resolvedAt = at,
            activityId = "activity-1",
        )

        assertThat(completed.activityId).isEqualTo("activity-1")
    }

    @Test
    fun `terminal states require a resolution timestamp`() {
        assertThatThrownBy {
            event(status = RaceStatus.CANCELLED)
        }.isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("resolved")
    }

    @Test
    fun `planned event rejects a resolution timestamp`() {
        assertThatThrownBy {
            event(status = RaceStatus.PLANNED, resolvedAt = at)
        }.isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("resolved")
    }

    @Test
    fun `activity is only allowed on a completed event`() {
        assertThatThrownBy {
            event(status = RaceStatus.PLANNED, activityId = "activity-1")
        }.isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("activity")
    }

    @Test
    fun `completed event can carry the source of its completion`() {
        for (source in RaceCompletionSource.entries) {
            val completed = event(
                status = RaceStatus.COMPLETED,
                resolvedAt = at,
                completionSource = source,
            )

            assertThat(completed.completionSource).isEqualTo(source)
        }
    }

    @Test
    fun `a legacy completed event may have no completion source`() {
        val completed = event(status = RaceStatus.COMPLETED, resolvedAt = at)

        assertThat(completed.completionSource).isNull()
    }

    @Test
    fun `completion source is only allowed on a completed event`() {
        assertThatThrownBy {
            event(completionSource = RaceCompletionSource.AUTO_IMPORT)
        }.isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("completion source")

        assertThatThrownBy {
            event(
                status = RaceStatus.CANCELLED,
                resolvedAt = at,
                completionSource = RaceCompletionSource.USER,
            )
        }.isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("completion source")
    }

    @Test
    fun `target time must be positive`() {
        assertThatThrownBy { event(targetTimeSec = 0) }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("time")
    }

    @Test
    fun `a past target date remains a valid planned event`() {
        val past = event(targetDate = LocalDate.of(2026, 1, 1))

        assertThat(past.status).isEqualTo(RaceStatus.PLANNED)
        assertThat(past.targetDate).isBefore(LocalDate.of(2026, 11, 10))
    }

    @Test
    fun `supported distances expose canonical meters`() {
        assertThat(RaceDistance.PRESETS.map { it.meters })
            .containsExactly(5_000.0, 10_000.0, 21_097.5, 42_195.0)
    }

    @Test
    fun `custom distances are accepted across the supported range`() {
        assertThat(RaceDistance(7_000.0).displayLabel).isEqualTo("7 km")
        assertThat(RaceDistance(15_000.0).displayLabel).isEqualTo("15 km")
        assertThat(RaceDistance(7_500.0).displayLabel).isEqualTo("7,5 km")
        assertThat(RaceDistance(RaceDistance.MIN_METERS).kilometers).isEqualTo(1.0)
        assertThatThrownBy { RaceDistance(999.0) }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("42.2")
        assertThatThrownBy { RaceDistance(42_300.0) }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("42.2")
        assertThatThrownBy { RaceDistance(Double.NaN) }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("finite")
    }

    @Test
    fun `custom distances round up to the conservative rule class`() {
        val expected = mapOf(
            5_000.0 to RaceDistanceClass.FIVE_K,
            5_100.0 to RaceDistanceClass.TEN_K,
            7_000.0 to RaceDistanceClass.TEN_K,
            10_000.0 to RaceDistanceClass.TEN_K,
            10_100.0 to RaceDistanceClass.HALF_MARATHON,
            15_000.0 to RaceDistanceClass.HALF_MARATHON,
            21_097.5 to RaceDistanceClass.HALF_MARATHON,
            21_100.0 to RaceDistanceClass.HALF_MARATHON,
            21_200.0 to RaceDistanceClass.MARATHON,
            30_000.0 to RaceDistanceClass.MARATHON,
            42_195.0 to RaceDistanceClass.MARATHON,
            42_200.0 to RaceDistanceClass.MARATHON,
        )
        expected.forEach { (meters, ruleClass) ->
            assertThat(RaceDistance(meters).ruleClass).describedAs("$meters m").isEqualTo(ruleClass)
        }
    }

    @Test
    fun `display labels use numeric kilometers and pt-BR decimal comma`() {
        assertThat(RaceDistance.PRESETS.map { it.displayLabel })
            .containsExactly("5 km", "10 km", "21,1 km", "42,2 km")
        assertThat(RaceDistance(21_100.0).displayLabel).isEqualTo("21,1 km")
    }

    @Test
    fun `canonical names stay stable and custom keys keep the exact meters`() {
        assertThat(RaceDistance.PRESETS.map { it.name })
            .containsExactly("FIVE_K", "TEN_K", "HALF_MARATHON", "MARATHON")
        assertThat(RaceDistance.valueOf("HALF_MARATHON")).isEqualTo(RaceDistance.HALF_MARATHON)

        val custom = RaceDistance(7_000.0)
        assertThat(custom.name).isEqualTo("CUSTOM_7000.0")
        assertThat(RaceDistance.valueOf(custom.name)).isEqualTo(custom)
    }

    private fun event(
        status: RaceStatus = RaceStatus.PLANNED,
        resolvedAt: Instant? = null,
        activityId: String? = null,
        completionSource: RaceCompletionSource? = null,
        targetTimeSec: Int? = 3_600,
        targetDate: LocalDate = date,
    ) = RaceEvent(
        id = "race-1",
        distance = RaceDistance.TEN_K,
        targetDate = targetDate,
        targetTimeSec = targetTimeSec,
        status = status,
        activityId = activityId,
        completionSource = completionSource,
        createdAt = at,
        updatedAt = at,
        resolvedAt = resolvedAt,
    )
}
