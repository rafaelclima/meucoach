package com.meucoach.app.story.render

import android.graphics.Path
import android.graphics.PointF
import com.meucoach.app.story.StoryMapCameraCalculator
import com.meucoach.app.story.StoryMapProjection
import com.meucoach.app.story.StoryMapScript
import com.meucoach.app.story.StoryMapSnapshot
import com.meucoach.core.domain.story.BoundingBox
import com.meucoach.core.domain.story.StoryGeoPoint
import com.meucoach.core.domain.story.StoryPlan

/**
 * Traveled prefix of the route up to a story progress value. [marker] is null
 * when the progress falls in a stretch hidden behind the camera.
 */
internal data class StoryRoutePrefix(val path: Path, val marker: FloatArray?)

/**
 * Route vertices in frame coordinates. A real snapshot supplies the native
 * `pixelForLatLng` pixels; the pure projection is only used by the map-less
 * preview/test fallback (MAP-02/MAP-03).
 *
 * When [progressAt] is available (live chase frames), each vertex knows the
 * geographic fraction it represents. The marker and the traveled prefix are
 * then located by distance, not by screen-space path length: under a pitched
 * camera the same street covers very different pixel lengths near the horizon
 * and near the bottom, and a PathMeasure fraction would slide the avatar
 * away from the runner.
 */
internal class StoryRouteSource(
    val size: Int,
    val hasMap: Boolean,
    val start: FloatArray,
    val end: FloatArray,
    private val point: (Int) -> FloatArray,
    private val progressAt: ((Int) -> Float)? = null,
    private val breakAt: ((Int) -> Boolean)? = null,
) {
    fun pointAt(index: Int): FloatArray = point(index)

    /** True when [index] starts a new visible contour instead of continuing the previous one. */
    fun isContourStart(index: Int): Boolean = index == 0 || breakAt?.invoke(index) == true

    @Suppress("ReturnCount") // Endpoints, each contour boundary and the hidden-gap case.
    fun pointAtProgress(progress: Float): FloatArray? {
        val progressOf = progressAt ?: return null
        val target = progress.coerceIn(0f, 1f)
        if (size == 1) return point(0)
        for (index in 1 until size) {
            val previousProgress = progressOf(index - 1)
            val currentProgress = progressOf(index)
            if (target <= previousProgress) return point(index - 1)
            if (target > currentProgress) continue
            // A break means the stretch between the previous and current
            // vertices is hidden; interpolating it would place the pin across
            // the screen, off the route.
            if (target < currentProgress && isContourStart(index)) return null
            val start = point(index - 1)
            val end = point(index)
            val span = currentProgress - previousProgress
            val fraction = if (span <= EPSILON) 1f else ((target - previousProgress) / span).coerceIn(0f, 1f)
            return floatArrayOf(
                start[0] + (end[0] - start[0]) * fraction,
                start[1] + (end[1] - start[1]) * fraction,
            )
        }
        return point(size - 1)
    }

    /**
     * Path from the route start up to [progress], ending exactly at the
     * runner's geographic position. Hidden stretches are skipped with a new
     * contour, so no chord is drawn across the frame. Returns null when this
     * source has no progress mapping and the caller must fall back to a
     * PathMeasure.
     */
    @Suppress("NestedBlockDepth") // One state machine emits the path and the marker together.
    fun prefixAt(progress: Float): StoryRoutePrefix? {
        val progressOf = progressAt ?: return null
        val target = progress.coerceIn(0f, 1f)
        val path = Path()
        val first = point(0)
        path.moveTo(first[0], first[1])
        var marker: FloatArray? = first
        var finished = size == 1
        var index = 1
        while (index < size && !finished) {
            val previousProgress = progressOf(index - 1)
            val currentProgress = progressOf(index)
            val current = point(index)
            when {
                target <= previousProgress -> {
                    marker = point(index - 1)
                    finished = true
                }

                target < currentProgress -> {
                    if (isContourStart(index)) {
                        marker = null
                    } else {
                        val previous = point(index - 1)
                        val span = currentProgress - previousProgress
                        val fraction = if (span <= EPSILON) {
                            1f
                        } else {
                            ((target - previousProgress) / span).coerceIn(0f, 1f)
                        }
                        marker = floatArrayOf(
                            previous[0] + (current[0] - previous[0]) * fraction,
                            previous[1] + (current[1] - previous[1]) * fraction,
                        )
                        path.lineTo(marker[0], marker[1])
                    }
                    finished = true
                }

                else -> {
                    if (isContourStart(index)) {
                        path.moveTo(current[0], current[1])
                    } else {
                        path.lineTo(current[0], current[1])
                    }
                    if (target <= currentProgress) {
                        marker = current
                        finished = true
                    }
                }
            }
            index++
        }
        if (!finished) marker = point(size - 1)
        return StoryRoutePrefix(path, marker)
    }

    companion object {
        private const val EPSILON = 1e-6f

        /**
         * Live replay: the MapLibre MapView already projected the route to the
         * captured bitmap. [bitmapWidth]/[bitmapHeight] are scaled to the frame;
         * no geography is reprojected here, so the line follows the live 3D
         * camera exactly.
         */
        fun fromPixels(
            pixels: List<PointF>,
            startPixel: PointF?,
            endPixel: PointF?,
            bitmapWidth: Int,
            bitmapHeight: Int,
            frameWidth: Float,
            frameHeight: Float,
            hasMap: Boolean = true,
            routeProgress: FloatArray? = null,
            routeBreaks: BooleanArray? = null,
        ): StoryRouteSource {
            require(pixels.size >= 2) { "A rota do story precisa de pelo menos dois pontos." }
            require(routeProgress == null || routeProgress.size == pixels.size) {
                "Cada pixel da rota precisa de um progresso correspondente."
            }
            require(routeBreaks == null || routeBreaks.size == pixels.size) {
                "Cada pixel da rota precisa de uma quebra correspondente."
            }
            val scaleX = frameWidth / bitmapWidth
            val scaleY = frameHeight / bitmapHeight
            fun pointAt(index: Int): FloatArray {
                val point = pixels[index]
                return floatArrayOf(point.x * scaleX, point.y * scaleY)
            }
            val progress = routeProgress?.copyOf()
            val breaks = routeBreaks?.copyOf()
            return StoryRouteSource(
                size = pixels.size,
                hasMap = hasMap,
                start = startPixel?.let { floatArrayOf(it.x * scaleX, it.y * scaleY) } ?: pointAt(0),
                end = endPixel?.let { floatArrayOf(it.x * scaleX, it.y * scaleY) } ?: pointAt(pixels.lastIndex),
                point = ::pointAt,
                progressAt = progress?.let { values -> { index: Int -> values[index] } },
                breakAt = breaks?.let { values -> { index: Int -> values[index] } },
            )
        }

        fun of(
            plan: StoryPlan,
            snapshot: StoryMapSnapshot?,
            frame: StoryCameraFrame,
            hasMap: Boolean,
        ): StoryRouteSource {
            val square = frame.square
            val routePixels = snapshot?.routePixels?.takeIf { it.size >= 2 }
            // The pure port is only reachable when the renderer has no snapshot;
            // a production snapshot never falls back to it (MAP-03).
            val fallbackProjection = if (snapshot == null) {
                fallbackProjection(plan, frame.width, frame.height)
            } else {
                null
            }
            val scaleX = if (routePixels != null) frame.width.toFloat() / snapshot.bitmap.width else 1f
            val scaleY = if (routePixels != null) frame.height.toFloat() / snapshot.bitmap.height else 1f
            fun normalizedX(x: Float): Float = if (!hasMap) {
                square.left + x * square.side
            } else {
                square.centerX + (x - 0.5f) * square.side
            }
            fun normalizedY(y: Float): Float = if (!hasMap) {
                square.top + y * square.side
            } else {
                square.centerY + (y - 0.5f) * square.side
            }
            fun pointAt(index: Int): FloatArray = when {
                routePixels != null -> {
                    val point = routePixels[index]
                    floatArrayOf(point.x * scaleX, point.y * scaleY)
                }

                fallbackProjection != null -> {
                    val point = plan.geoPoints[index]
                    fallbackProjection.project(point.latitude, point.longitude)
                }

                else -> {
                    val point = plan.route.points[index]
                    floatArrayOf(normalizedX(point.x), normalizedY(point.y))
                }
            }
            val size = when {
                routePixels != null -> routePixels.size
                fallbackProjection != null -> plan.geoPoints.size
                else -> plan.route.points.size
            }
            require(size > 0) { "A rota do story precisa de pelo menos um ponto." }
            val start = snapshot?.startPixel?.let { floatArrayOf(it.x * scaleX, it.y * scaleY) } ?: pointAt(0)
            val end = snapshot?.endPixel?.let { floatArrayOf(it.x * scaleX, it.y * scaleY) } ?: pointAt(size - 1)
            return StoryRouteSource(
                size = size,
                hasMap = hasMap,
                start = start,
                end = end,
                point = ::pointAt,
                progressAt = progressLookup(snapshot, routePixels),
                breakAt = breakLookup(snapshot, routePixels),
            )
        }

        private fun progressLookup(snapshot: StoryMapSnapshot?, routePixels: List<PointF>?): ((Int) -> Float)? {
            val values = snapshot?.routeProgress ?: return null
            if (routePixels == null || values.size != routePixels.size) return null
            val progress = values.copyOf()
            return { index -> progress[index] }
        }

        private fun breakLookup(snapshot: StoryMapSnapshot?, routePixels: List<PointF>?): ((Int) -> Boolean)? {
            val values = snapshot?.routeBreaks ?: return null
            if (routePixels == null || values.size != routePixels.size) return null
            val breaks = values.copyOf()
            return { index -> breaks[index] }
        }

        private fun fallbackProjection(plan: StoryPlan, width: Int, height: Int): StoryMapProjection? {
            val bounds: BoundingBox = plan.boundingBox ?: return null
            val geoPoints: List<StoryGeoPoint> = plan.geoPoints
            if (geoPoints.size < 2) return null
            return StoryMapProjection(
                StoryMapCameraCalculator.calculateForStory(
                    bounds,
                    width,
                    height,
                    pitchDegrees = StoryMapScript.FOLLOW_PITCH_DEGREES,
                ),
                width,
                height,
            )
        }
    }
}
