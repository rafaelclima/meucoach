package com.meucoach.core.domain.story

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class StoryStrokeWidthsTest {
    @Test
    fun `existing strokes keep their exact widths`() {
        assertThat(storyStrokeWidths(StoryRouteStroke.SOLID, StoryRouteSurface.VIDEO))
            .isEqualTo(StoryStrokeWidths(casing = 19f, line = 10f, traveled = 11f))
        assertThat(storyStrokeWidths(StoryRouteStroke.NEON, StoryRouteSurface.VIDEO))
            .isEqualTo(StoryStrokeWidths(casing = 19f, line = 10f, traveled = 11f))
        assertThat(storyStrokeWidths(StoryRouteStroke.DASHED, StoryRouteSurface.VIDEO))
            .isEqualTo(StoryStrokeWidths(casing = 19f, line = 10f, traveled = 11f))
        assertThat(storyStrokeWidths(StoryRouteStroke.DOTTED, StoryRouteSurface.VIDEO))
            .isEqualTo(StoryStrokeWidths(casing = 19f, line = 10f, traveled = 11f))
        assertThat(storyStrokeWidths(StoryRouteStroke.SOLID, StoryRouteSurface.ART))
            .isEqualTo(StoryStrokeWidths(casing = 30f, line = 14f, traveled = 14f))
        assertThat(storyStrokeWidths(StoryRouteStroke.SOLID, StoryRouteSurface.POSTER))
            .isEqualTo(StoryStrokeWidths(casing = 20f, line = 12f, traveled = 12f))
    }

    @Test
    fun `fine is a hairline on every surface`() {
        StoryRouteSurface.entries.forEach { surface ->
            val fine = storyStrokeWidths(StoryRouteStroke.FINE, surface)
            val solid = storyStrokeWidths(StoryRouteStroke.SOLID, surface)
            assertThat(fine.line).isLessThan(solid.line)
            assertThat(fine.casing).isLessThan(solid.casing)
            assertThat(fine.traveled).isLessThan(solid.traveled)
            // A lapped loop must read as a thread, not a band.
            assertThat(fine.line).isLessThanOrEqualTo(3f)
        }
    }

    @Test
    fun `every stroke resolves to valid widths on every surface`() {
        StoryRouteStroke.entries.forEach { stroke ->
            StoryRouteSurface.entries.forEach { surface ->
                val widths = storyStrokeWidths(stroke, surface)
                assertThat(widths.casing).isGreaterThan(0f)
                assertThat(widths.line).isGreaterThan(0f)
                assertThat(widths.traveled).isGreaterThan(0f)
                assertThat(widths.casing).isGreaterThanOrEqualTo(widths.line)
            }
        }
    }
}
