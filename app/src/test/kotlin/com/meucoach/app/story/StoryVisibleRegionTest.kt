package com.meucoach.app.story

import com.meucoach.core.domain.story.StoryGeoPoint
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class StoryVisibleRegionTest {
    private val corners = listOf(
        StoryGeoPoint(-5.80, -35.22),
        StoryGeoPoint(-5.80, -35.18),
        StoryGeoPoint(-5.78, -35.18),
        StoryGeoPoint(-5.78, -35.22),
    )

    @Test
    fun `point inside the visible quad is kept`() {
        assertThat(StoryVisibleRegion.contains(corners, StoryGeoPoint(-5.79, -35.20))).isTrue
    }

    @Test
    fun `point outside the visible quad is removed`() {
        assertThat(StoryVisibleRegion.contains(corners, StoryGeoPoint(-5.83, -35.20))).isFalse
        assertThat(StoryVisibleRegion.contains(corners, StoryGeoPoint(-5.79, -35.26))).isFalse
    }

    @Test
    fun `rotated quad still tests the real ground region`() {
        val rotated = listOf(
            StoryGeoPoint(-5.80, -35.21),
            StoryGeoPoint(-5.79, -35.18),
            StoryGeoPoint(-5.77, -35.19),
            StoryGeoPoint(-5.78, -35.22),
        )

        assertThat(StoryVisibleRegion.contains(rotated, StoryGeoPoint(-5.785, -35.20))).isTrue
        assertThat(StoryVisibleRegion.contains(rotated, StoryGeoPoint(-5.79, -35.23))).isFalse
    }
}
