package com.meucoach.app.story

import com.meucoach.core.domain.story.StoryGeoPoint
import kotlin.math.PI
import kotlin.math.ln
import kotlin.math.tan

/**
 * Ground polygon currently visible under the Live 3D camera.
 *
 * MapLibre's `Projection.toScreenLocation` also returns coordinates for points
 * behind the camera or beyond the horizon; connecting those points draws
 * chords across the frame. The visible-region quad is the depth test that the
 * screen bounds lack, so route contours are clipped against it before they
 * become a `Path`.
 */
internal object StoryVisibleRegion {
    /**
     * Point-in-polygon over the four visible-region corners. Coordinates are
     * projected to Mercator first so the test stays correct when the map is
     * rotated by the chase bearing.
     */
    fun contains(corners: List<StoryGeoPoint>, point: StoryGeoPoint): Boolean {
        if (corners.size < 3) return true
        var inside = false
        var previous = corners.lastIndex
        for (index in corners.indices) {
            val current = corners[index]
            val before = corners[previous]
            val currentX = mercatorX(current.longitude)
            val currentY = mercatorY(current.latitude)
            val beforeX = mercatorX(before.longitude)
            val beforeY = mercatorY(before.latitude)
            val pointX = mercatorX(point.longitude)
            val pointY = mercatorY(point.latitude)
            if ((currentY > pointY) != (beforeY > pointY) &&
                pointX < (beforeX - currentX) * (pointY - currentY) / (beforeY - currentY) + currentX
            ) {
                inside = !inside
            }
            previous = index
        }
        return inside
    }

    private fun mercatorX(longitude: Double): Double = (longitude + 180.0) / 360.0

    private fun mercatorY(latitude: Double): Double {
        val clamped = latitude.coerceIn(-MAX_MERCATOR_LAT, MAX_MERCATOR_LAT)
        val radians = Math.toRadians(clamped)
        return 0.5 - ln(tan(PI / 4.0 + radians / 2.0)) / (2.0 * PI)
    }

    private const val MAX_MERCATOR_LAT = 85.05112878
}
