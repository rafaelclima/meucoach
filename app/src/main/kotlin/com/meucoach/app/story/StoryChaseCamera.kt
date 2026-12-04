package com.meucoach.app.story

import com.meucoach.core.domain.story.StoryPlan
import com.meucoach.core.domain.story.StorySegmentType

/**
 * Camera pose for the live 3D replay. Mirrors the MapLibre camera fields but
 * stays a pure value so the whole path can be tested without MapLibre native.
 */
data class StoryLiveCamera(
    val latitude: Double,
    val longitude: Double,
    val zoom: Double,
    val pitchDegrees: Double,
    val bearingDegrees: Double,
)

/**
 * The camera script of the chase replay.
 *
 * - Overview at the start and at the closing card: the whole route fits the
 *   story's route square, exactly like the static story opening/final.
 * - Body: a pitched chase camera following the runner, with the bearing of the
 *   route and a small look-ahead so the road ahead is visible.
 *
 * [StoryMotion.followIntensity] already eases the intro (1.6 s) and the outro
 * (1.2 s); reusing it keeps both renderers on the same narrative beats. The
 * camera never cuts: every field is a continuous function of time.
 */
internal object StoryChaseCamera {
    const val OVERVIEW_PITCH_DEGREES = 30.0
    const val CHASE_PITCH_DEGREES = 50.0
    const val CHASE_ZOOM = 15.80

    /** The camera looks slightly ahead of the runner, not straight down. */
    const val LOOK_AHEAD_METERS = 150.0

    /** A km card gets a small push-in, not a new shot. */
    const val CARD_ZOOM = 0.03
    const val CARD_PITCH_DEGREES = 0.8

    /** Chase pacing: the dive in and the closing pullback are deliberately slow. */
    const val INTRO_SECONDS = 2.4f
    const val OUTRO_SECONDS = 2.0f

    /** Temporal bearing window; the map turns through a corner instead of snapping. */
    const val BEARING_WINDOW_SECONDS = 0.45f

    /**
     * Local intro/outro, slower than the aerial story. The map needs more time
     * to dive into the chase without the "fast zoom" feeling.
     */
    private fun followIntensity(plan: StoryPlan, timeSec: Float): Float {
        val finalStart = plan.segments.lastOrNull { it.type == StorySegmentType.FINAL }
            ?.startSec ?: plan.durationSec
        val intro = StoryMotion.easeInOut((timeSec / INTRO_SECONDS).coerceIn(0f, 1f))
        val outro = if (timeSec <= finalStart) {
            1f
        } else {
            1f - StoryMotion.easeInOut(((timeSec - finalStart) / OUTRO_SECONDS).coerceIn(0f, 1f))
        }
        return minOf(intro, outro)
    }

    fun frame(
        plan: StoryPlan,
        geometry: StoryRouteGeometry,
        timeSec: Float,
        viewportWidth: Int,
        viewportHeight: Int,
    ): StoryLiveCamera {
        val progress = StoryMotion.progressAt(plan, timeSec)
        val follow = followIntensity(plan, timeSec).toDouble()
        val card = StoryMotion.cardFocus(plan, timeSec).toDouble()
        val target = geometry.pointAhead(progress, LOOK_AHEAD_METERS)
        val beforeProgress = StoryMotion.progressAt(plan, (timeSec - BEARING_WINDOW_SECONDS).coerceAtLeast(0f))
        val afterProgress = StoryMotion.progressAt(
            plan,
            (timeSec + BEARING_WINDOW_SECONDS).coerceAtMost(plan.durationSec),
        )
        val heading = blendBearing(
            geometry.bearingAt(beforeProgress),
            geometry.bearingAt(afterProgress),
            0.5,
        )

        val chase = StoryLiveCamera(
            latitude = target.latitude,
            longitude = target.longitude,
            zoom = CHASE_ZOOM + CARD_ZOOM * card,
            pitchDegrees = CHASE_PITCH_DEGREES + CARD_PITCH_DEGREES * card,
            bearingDegrees = heading,
        )
        val bounds = plan.boundingBox ?: return chase
        val overview = StoryMapCameraCalculator.calculateForStory(
            bounds = bounds,
            width = viewportWidth,
            height = viewportHeight,
            pitchDegrees = OVERVIEW_PITCH_DEGREES.toFloat(),
            bearingDegrees = 0f,
        )
        // At follow = 0 the route square is in frame; at follow = 1 the runner
        // sits under a pitched chase camera. Blending in Mercator would be more
        // exact, but the overview/chase targets are at most a few km apart.
        return StoryLiveCamera(
            latitude = lerp(overview.latitude, chase.latitude, follow),
            longitude = lerp(overview.longitude, chase.longitude, follow),
            zoom = lerp(overview.zoom, chase.zoom, follow),
            pitchDegrees = lerp(overview.pitchDegrees.toDouble(), chase.pitchDegrees, follow),
            bearingDegrees = blendBearing(overview.bearingDegrees.toDouble(), chase.bearingDegrees, follow),
        )
    }
}
