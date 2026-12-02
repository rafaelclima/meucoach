package com.meucoach.core.domain.story

import com.meucoach.core.model.Pace
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class StoryElapsedCalculatorTest {
    @Test
    fun `zero and clamped progress`() {
        val plan = plan(splits(300, 360, 420), durationTotalSec = 1_080)

        assertThat(StoryElapsedCalculator.elapsedSecAt(plan, 0f)).isEqualTo(0)
        assertThat(StoryElapsedCalculator.elapsedSecAt(plan, -0.5f)).isEqualTo(0)
        assertThat(StoryElapsedCalculator.elapsedSecAt(plan, 1.5f)).isEqualTo(1_080)
    }

    @Test
    fun `split boundaries are exact`() {
        val plan = plan(splits(300, 360, 420), durationTotalSec = 1_080)

        assertThat(StoryElapsedCalculator.elapsedSecAt(plan, 1f / 3f)).isEqualTo(300)
        assertThat(StoryElapsedCalculator.elapsedSecAt(plan, 2f / 3f)).isEqualTo(660)
        assertThat(StoryElapsedCalculator.elapsedSecAt(plan, 1f)).isEqualTo(1_080)
    }

    @Test
    fun `progress inside a split interpolates linearly`() {
        val plan = plan(splits(300, 360, 420), durationTotalSec = 1_080)

        // Halfway through the second kilometre: 300 + half of 360.
        assertThat(StoryElapsedCalculator.elapsedSecAt(plan, 0.5f)).isEqualTo(480)
    }

    @Test
    fun `partial final kilometre prorates its segment time`() {
        val plan = plan(
            allSplits = listOf(
                split(km = 1, seconds = 300, progress = 0.4f),
                split(km = 2, seconds = 480, progress = 1f),
            ),
            durationTotalSec = 780,
        )

        assertThat(StoryElapsedCalculator.elapsedSecAt(plan, 1f)).isEqualTo(780)
        // Halfway through the final 1.5 km stretch: 300 + half of 480.
        assertThat(StoryElapsedCalculator.elapsedSecAt(plan, 0.7f)).isEqualTo(540)
    }

    @Test
    fun `no splits falls back to a proportional share`() {
        val plan = plan(allSplits = emptyList(), durationTotalSec = 1_000)

        assertThat(StoryElapsedCalculator.elapsedSecAt(plan, 0.25f)).isEqualTo(250)
        assertThat(StoryElapsedCalculator.elapsedSecAt(plan, 1f)).isEqualTo(1_000)
    }

    private fun splits(vararg seconds: Int): List<StorySplit> = seconds.mapIndexed { index, second ->
        split(
            km = index + 1,
            seconds = second,
            progress = (index + 1).toFloat() / seconds.size,
        )
    }

    private fun split(km: Int, seconds: Int, progress: Float): StorySplit = StorySplit(
        km = km,
        pace = Pace.fromSecondsPerKm(seconds),
        heartRate = null,
        progress = progress,
    )

    private fun plan(allSplits: List<StorySplit>, durationTotalSec: Int): StoryPlan = StoryPlan(
        route = RouteData(emptyList()),
        splits = allSplits,
        allSplits = allSplits,
        splitBar = StorySplitBar.Empty,
        segments = emptyList(),
        durationSec = durationTotalSec.toFloat(),
        distanceKm = 3.0,
        durationTotalSec = durationTotalSec,
        calories = null,
        averagePace = null,
        averageHeartRate = null,
        boundingBox = null,
    )
}
