package com.meucoach.app.story.render

/**
 * Where the runner is and which way it heads, resolved for the current frame.
 *
 * [bearingDeg] is clockwise from screen-up in degrees, or `null` when the
 * direction is unknown (degenerate path, hidden stretch, live chase): callers
 * then fall back to the back-view sprite.
 */
internal data class StoryRouteMarker(val position: FloatArray, val bearingDeg: Float?)
