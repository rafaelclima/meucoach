package com.meucoach.core.data.health

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

/** Pure partial-permissions planners (post-audit item 2), no client needed. */
class HealthPartialPermissionsPlannerTest {
    private val requiredByKind = mapOf(
        DailyMetricKind.SLEEP to "sleep",
        DailyMetricKind.RESTING_HEART_RATE to "resting-hr",
        DailyMetricKind.HRV to "hrv",
        DailyMetricKind.SPO2 to "spo2",
    )

    @Test
    fun `daily planner keeps only the granted kinds`() {
        assertThat(grantedDailyKinds(setOf("sleep", "spo2"), requiredByKind))
            .containsExactlyInAnyOrder(DailyMetricKind.SLEEP, DailyMetricKind.SPO2)
    }

    @Test
    fun `daily planner with nothing granted returns no kinds`() {
        assertThat(grantedDailyKinds(emptySet(), requiredByKind)).isEmpty()
    }

    @Test
    fun `daily planner with everything granted returns every kind`() {
        assertThat(grantedDailyKinds(requiredByKind.values.toSet(), requiredByKind))
            .containsExactlyInAnyOrderElementsOf(DailyMetricKind.entries)
    }

    @Test
    fun `daily planner ignores unmapped granted permissions`() {
        assertThat(grantedDailyKinds(setOf("hrv", "history"), requiredByKind))
            .containsExactly(DailyMetricKind.HRV)
    }

    @Test
    fun `exercise planner distance only`() {
        assertThat(
            grantedExerciseAggregateGroups(
                granted = setOf("distance"),
                distancePermission = "distance",
                heartRatePermission = "heart-rate",
            ),
        ).containsExactly(ExerciseAggregateGroup.DISTANCE)
    }

    @Test
    fun `exercise planner heart-rate only`() {
        assertThat(
            grantedExerciseAggregateGroups(
                granted = setOf("heart-rate"),
                distancePermission = "distance",
                heartRatePermission = "heart-rate",
            ),
        ).containsExactly(ExerciseAggregateGroup.HEART_RATE)
    }

    @Test
    fun `exercise planner complete and empty`() {
        assertThat(
            grantedExerciseAggregateGroups(
                granted = setOf("distance", "heart-rate"),
                distancePermission = "distance",
                heartRatePermission = "heart-rate",
            ),
        ).containsExactlyInAnyOrderElementsOf(ExerciseAggregateGroup.entries)
        assertThat(
            grantedExerciseAggregateGroups(
                granted = emptySet(),
                distancePermission = "distance",
                heartRatePermission = "heart-rate",
            ),
        ).isEmpty()
    }
}
