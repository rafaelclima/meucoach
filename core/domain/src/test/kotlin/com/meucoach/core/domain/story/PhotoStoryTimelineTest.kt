package com.meucoach.core.domain.story

import com.meucoach.core.model.Pace
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class PhotoStoryTimelineTest {
    @Test
    fun `animation lasts one second per kilometre within bounds`() {
        assertThat(PhotoStoryTimeline.animateSecFor(0.4)).isEqualTo(5f)
        assertThat(PhotoStoryTimeline.animateSecFor(5.0)).isEqualTo(5f)
        assertThat(PhotoStoryTimeline.animateSecFor(10.0)).isEqualTo(10f)
        assertThat(PhotoStoryTimeline.animateSecFor(42.2)).isEqualTo(15f)
    }

    @Test
    fun `total holds the finished art for two seconds`() {
        assertThat(PhotoStoryTimeline.totalSecFor(10.0)).isEqualTo(12f)
    }

    @Test
    fun `progress runs linearly then holds at one`() {
        assertThat(PhotoStoryTimeline.progressAt(0f, 10.0)).isEqualTo(0f)
        assertThat(PhotoStoryTimeline.progressAt(-1f, 10.0)).isEqualTo(0f)
        assertThat(PhotoStoryTimeline.progressAt(5f, 10.0)).isEqualTo(0.5f)
        assertThat(PhotoStoryTimeline.progressAt(10f, 10.0)).isEqualTo(1f)
        assertThat(PhotoStoryTimeline.progressAt(11.9f, 10.0)).isEqualTo(1f)
    }

    @Test
    fun `current kilometre follows the split boundaries`() {
        val plan = plan(splits(300, 360, 420))

        assertThat(PhotoStoryTimeline.currentKmAt(plan, 0f)).isEqualTo(1)
        assertThat(PhotoStoryTimeline.currentKmAt(plan, 1f / 3f)).isEqualTo(1)
        assertThat(PhotoStoryTimeline.currentKmAt(plan, 0.5f)).isEqualTo(2)
        assertThat(PhotoStoryTimeline.currentKmAt(plan, 1f)).isEqualTo(3)
    }

    @Test
    fun `current kilometre without splits falls back to the distance share`() {
        val plan = plan(emptyList(), distanceKm = 5.0)

        assertThat(PhotoStoryTimeline.currentKmAt(plan, 0f)).isEqualTo(1)
        assertThat(PhotoStoryTimeline.currentKmAt(plan, 0.5f)).isEqualTo(3)
        assertThat(PhotoStoryTimeline.currentKmAt(plan, 1f)).isEqualTo(5)
    }

    private fun splits(vararg seconds: Int): List<StorySplit> = seconds.mapIndexed { index, second ->
        StorySplit(
            km = index + 1,
            pace = Pace.fromSecondsPerKm(second),
            heartRate = null,
            progress = (index + 1).toFloat() / seconds.size,
        )
    }

    private fun plan(allSplits: List<StorySplit>, distanceKm: Double = 3.0): StoryPlan = StoryPlan(
        route = RouteData(emptyList()),
        splits = allSplits,
        allSplits = allSplits,
        splitBar = StorySplitBar.Empty,
        segments = emptyList(),
        durationSec = 0f,
        distanceKm = distanceKm,
        durationTotalSec = 0,
        calories = null,
        averagePace = null,
        averageHeartRate = null,
        boundingBox = null,
    )
}
