package com.meucoach.app.story

import com.meucoach.app.ui.activitydetail.ActivityDetailTestData
import com.meucoach.core.domain.story.StoryGeoPoint
import com.meucoach.core.domain.story.StoryPlanCalculator
import com.meucoach.core.domain.story.StorySegmentType
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.within
import org.junit.Test

class StoryChaseCameraTest {
    private val plan = run {
        val activity = ActivityDetailTestData.state().activity!!.imported
        checkNotNull(StoryPlanCalculator.calculate(activity, targetDurationSec = 30))
    }

    private val geometry = checkNotNull(StoryRouteGeometry.from(plan.geoPoints))

    @Test
    fun `geometry interpolates points and distances`() {
        val start = geometry.pointAt(0f)
        val middle = geometry.pointAt(0.5f)
        val end = geometry.pointAt(1f)

        assertThat(geometry.totalMeters).isGreaterThan(0.0)
        assertThat(start).isEqualTo(plan.geoPoints.first())
        assertThat(end).isEqualTo(plan.geoPoints.last())
        assertThat(middle.latitude).isBetween(
            minOf(start.latitude, end.latitude),
            maxOf(start.latitude, end.latitude),
        )
    }

    @Test
    fun `vertex progress follows cumulative distance`() {
        assertThat(geometry.progressAt(0)).isCloseTo(0f, within(1e-6f))
        assertThat(geometry.progressAt(plan.geoPoints.lastIndex)).isCloseTo(1f, within(1e-6f))
        assertThat(geometry.progressAt(1)).isBetween(0f, 1f)
    }

    @Test
    fun `bearing follows an eastbound route`() {
        val east = StoryRouteGeometry.from(
            listOf(
                StoryGeoPoint(-5.79, -35.21),
                StoryGeoPoint(-5.79, -35.20),
            ),
        )!!

        assertThat(east.bearingAt(0.5f)).isCloseTo(90.0, within(1.0))
    }

    @Test
    fun `bearing follows a southbound route`() {
        val south = StoryRouteGeometry.from(
            listOf(
                StoryGeoPoint(-5.79, -35.21),
                StoryGeoPoint(-5.80, -35.21),
            ),
        )!!

        assertThat(south.bearingAt(0.5f)).isCloseTo(180.0, within(1.0))
    }

    @Test
    fun `blending the camera never snaps across north`() {
        assertThat(blendBearing(350.0, 10.0, 0.5)).isCloseTo(0.0, within(0.001))
        assertThat(bearingDelta(350.0, 10.0)).isCloseTo(20.0, within(1e-9))
        assertThat(bearingDelta(10.0, 350.0)).isCloseTo(-20.0, within(1e-9))
    }

    @Test
    fun `starts on the aerial overview`() {
        val frame = StoryChaseCamera.frame(plan, geometry, timeSec = 0f, viewportWidth = 1080, viewportHeight = 1920)
        val overview = StoryMapCameraCalculator.calculateForStory(
            bounds = checkNotNull(plan.boundingBox),
            width = 1080,
            height = 1920,
            pitchDegrees = StoryChaseCamera.OVERVIEW_PITCH_DEGREES.toFloat(),
            bearingDegrees = 0f,
        )

        assertThat(frame.latitude).isCloseTo(overview.latitude, within(1e-6))
        assertThat(frame.longitude).isCloseTo(overview.longitude, within(1e-6))
        assertThat(frame.zoom).isCloseTo(overview.zoom, within(1e-6))
        assertThat(frame.pitchDegrees).isCloseTo(StoryChaseCamera.OVERVIEW_PITCH_DEGREES, within(1e-6))
    }

    @Test
    fun `body uses the pitched chase camera and route bearing`() {
        val frame = StoryChaseCamera.frame(plan, geometry, timeSec = 10f, viewportWidth = 1080, viewportHeight = 1920)
        val progress = StoryMotion.progressAt(plan, timeSec = 10f)
        val heading = geometry.bearingAt(progress)
        val target = geometry.pointAhead(progress, StoryChaseCamera.LOOK_AHEAD_METERS)

        assertThat(frame.zoom).isCloseTo(StoryChaseCamera.CHASE_ZOOM, within(0.12))
        assertThat(frame.pitchDegrees).isCloseTo(StoryChaseCamera.CHASE_PITCH_DEGREES, within(2.0))
        assertThat(frame.bearingDegrees).isCloseTo(heading, within(8.0))
        assertThat(frame.latitude).isCloseTo(target.latitude, within(1e-5))
        assertThat(frame.longitude).isCloseTo(target.longitude, within(1e-5))
    }

    @Test
    fun `pulls back for the closing card`() {
        val finalStart = plan.segments.last { it.type == StorySegmentType.FINAL }.startSec
        val finalFrame = StoryChaseCamera.frame(
            plan,
            geometry,
            timeSec = finalStart + 2.4f,
            viewportWidth = 1080,
            viewportHeight = 1920,
        )

        assertThat(finalFrame.pitchDegrees).isCloseTo(StoryChaseCamera.OVERVIEW_PITCH_DEGREES, within(0.5))
        assertThat(finalFrame.zoom).isLessThan(StoryChaseCamera.CHASE_ZOOM)
    }

    @Test
    fun `camera is continuous through the intro`() {
        val samples = (0..30).map { step ->
            StoryChaseCamera.frame(plan, geometry, step / 10f, 1080, 1920)
        }

        samples.zipWithNext().forEach { (a, b) ->
            assertThat(kotlin.math.abs(a.zoom - b.zoom)).isLessThan(0.6)
            assertThat(kotlin.math.abs(a.pitchDegrees - b.pitchDegrees)).isLessThan(2.5)
            assertThat(kotlin.math.abs(bearingDelta(a.bearingDegrees, b.bearingDegrees))).isLessThan(8.0)
        }
    }

    @Test
    fun `rejects a route without length`() {
        assertThat(StoryRouteGeometry.from(emptyList())).isNull()
        assertThat(StoryRouteGeometry.from(listOf(StoryGeoPoint(-5.79, -35.21)))).isNull()
        assertThat(
            StoryRouteGeometry.from(
                listOf(StoryGeoPoint(-5.79, -35.21), StoryGeoPoint(-5.79, -35.21)),
            ),
        ).isNull()
    }
}
