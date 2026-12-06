package com.meucoach.app.story.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RadialGradient
import android.graphics.Shader
import com.meucoach.app.story.StoryMotion
import com.meucoach.core.domain.story.StoryPlan
import com.meucoach.core.domain.story.StoryRouteStroke
import com.meucoach.core.domain.story.StoryRouteSurface
import com.meucoach.core.domain.story.storyStrokeWidths

/**
 * Stroke styling of the story route: casing, base, traveled zones, km ticks,
 * runner marker and the avatar pin. Vertex coordinates come from
 * [StoryRouteSource]; this class only paints them.
 */
internal class StoryRoutePainter(
    private val scope: StoryDrawScope,
    private val avatarBitmap: Bitmap?,
    private val hasMap: Boolean,
    /**
     * Live chase frames draw the untraveled route as a faint hairline and add
     * a casing only to the traveled prefix. Without this, an out-and-back GPS
     * path paints two full-width bands on the same street and the colored
     * zone runs read as a striped blob.
     */
    private val live: Boolean = false,
    /** Live chase frames use one accent line instead of per-zone stripes. */
    private val showZones: Boolean = true,
) {
    @Suppress("CyclomaticComplexMethod") // One orchestration point for casing, base, zones and markers.
    fun drawRoute(
        canvas: Canvas,
        plan: StoryPlan,
        timeSec: Float,
        frame: StoryCameraFrame,
        route: StoryRouteSource,
        stroke: StoryRouteStroke,
    ): FloatArray? {
        val palette = scope.palette
        val overlayScale = frame.overlayScale
        val side = frame.square.side
        val widths = storyStrokeWidths(stroke, StoryRouteSurface.VIDEO)
        val routePath = Path()
        for (index in 0 until route.size) {
            val point = route.pointAt(index)
            if (route.isContourStart(index)) {
                routePath.moveTo(point[0], point[1])
            } else {
                routePath.lineTo(point[0], point[1])
            }
        }
        val measure = PathMeasure(routePath, false)
        val progress = StoryMotion.progressAt(plan, timeSec)
        // Live chase frames locate the runner by geographic progress. A
        // PathMeasure fraction would use screen length, which a pitched camera
        // stretches near the bottom and compresses near the horizon.
        val prefix = if (live) route.prefixAt(progress) else null
        val position = prefix?.marker ?: if (prefix == null) {
            FloatArray(2).also { measure.getPosTan(measure.length * progress, it, null) }
        } else {
            null
        }
        val traveledPath = prefix?.path ?: buildMeasuredPrefix(measure, progress)
        // Directional light around the runner: the map recedes and the eye
        // follows the route instead of scanning the whole snapshot.
        if (route.hasMap && position != null) drawSpotlight(canvas, position[0], position[1], side)
        if (route.hasMap && !live) {
            val casing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = widths.casing * overlayScale
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = palette.mapCasing
                alpha = 210
                applyRouteStroke(stroke, overlayScale)
            }
            canvas.drawPath(routePath, casing)
        }
        val base = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = widths.line * (if (live) 0.48f else 1f) * overlayScale
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = if (route.hasMap) palette.mapBaseRoute else palette.textTertiary
            alpha = if (live) {
                90
            } else if (route.hasMap) {
                240
            } else {
                220
            }
            applyRouteStroke(stroke, overlayScale)
        }
        canvas.drawPath(routePath, base)

        if (live) drawTraveledCasing(canvas, traveledPath, progress, overlayScale, widths.casing)
        drawTraveledRoute(canvas, plan, measure, progress, traveledPath, overlayScale, stroke)
        drawKmTicks(canvas, plan, measure, route, overlayScale)

        // The start/end dots are a static-story affordance. In the chase they
        // can project far outside the visible ground and read as stray dots.
        if (!live) {
            val start = route.start
            val end = route.end
            if (route.hasMap) {
                val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.mapCasing
                    alpha = 210
                }
                canvas.drawCircle(start[0], start[1], 9f * overlayScale, ring)
                canvas.drawCircle(end[0], end[1], 9f * overlayScale, ring)
            }
            canvas.drawCircle(
                start[0],
                start[1],
                6f * overlayScale,
                scope.paint(palette.textPrimary, 0f).apply { alpha = 255 },
            )
            canvas.drawCircle(
                end[0],
                end[1],
                6f * overlayScale,
                scope.paint(palette.coral, 0f).apply { alpha = 255 },
            )
        }
        return position
    }

    /**
     * Animated runner seen from behind, running on the route head. The feet
     * sit at ([x], [y]); the profile photo becomes the head when present.
     * Screen-space on purpose: the marker stays upright while the map
     * rotates/zooms underneath.
     */
    fun drawRunnerAvatar(canvas: Canvas, x: Float, y: Float, scale: Float, timeSec: Float) {
        with(StoryRunnerAvatar) {
            canvas.drawRunner(
                x = x,
                y = y,
                scale = scale,
                timeSec = timeSec,
                avatar = avatarBitmap,
                style = StoryRunnerAvatar.RunnerStyle(
                    accent = scope.palette.accent,
                    casing = scope.palette.mapCasing,
                    limb = scope.palette.textPrimary,
                ),
            )
        }
    }

    /**
     * Profile photo as the moving pin. The drawing lives in [drawAvatarPin]
     * so the foto viva reuses the same badge.
     */
    fun drawAvatarPin(canvas: Canvas, x: Float, y: Float, scale: Float) {
        canvas.drawAvatarPin(avatarBitmap, x, y, scale, scope.palette.accent, scope.palette.mapCasing)
    }

    private fun buildMeasuredPrefix(measure: PathMeasure, progress: Float): Path? {
        if (measure.length <= 0f || progress <= 0f) return null
        return Path().also { measure.getSegment(0f, measure.length * progress, it, true) }
    }

    /** Dark shell around only the traveled prefix in live chase frames. */
    private fun drawTraveledCasing(
        canvas: Canvas,
        traveled: Path?,
        progress: Float,
        overlayScale: Float,
        casingWidth: Float,
    ) {
        if (traveled == null || progress <= 0f) return
        val casing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = casingWidth * 0.82f * overlayScale
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = scope.palette.mapCasing
            alpha = 220
        }
        canvas.drawPath(traveled, casing)
    }

    /** Paints the traveled part of the route with the zone measured on that stretch. */
    private fun drawTraveledRoute(
        canvas: Canvas,
        plan: StoryPlan,
        measure: PathMeasure,
        progress: Float,
        traveledPath: Path?,
        overlayScale: Float,
        stroke: StoryRouteStroke,
    ) {
        if (progress <= 0f || traveledPath == null) return
        if (plan.zoneRuns.isEmpty() || !showZones) {
            val widths = storyStrokeWidths(stroke, StoryRouteSurface.VIDEO)
            val paint = routePaint(scope.palette.accent, overlayScale, widths.traveled)
                .applyRouteStroke(stroke, overlayScale)
            drawTraveledGlow(canvas, traveledPath, scope.palette.accent, overlayScale, stroke)
            canvas.drawPath(traveledPath, paint)
            return
        }
        if (measure.length <= 0f) return
        val segment = Path()
        plan.zoneRuns.forEach { run ->
            val endProgress = minOf(run.endProgress, progress)
            if (endProgress <= run.startProgress) return@forEach
            segment.reset()
            measure.getSegment(
                measure.length * run.startProgress,
                measure.length * endProgress,
                segment,
                true,
            )
            val color = scope.palette.zoneColor(run.zone)
            val phase = routeStrokePhase(stroke, overlayScale, measure.length * run.startProgress)
            val widths = storyStrokeWidths(stroke, StoryRouteSurface.VIDEO)
            val paint = routePaint(color, overlayScale, widths.traveled).applyRouteStroke(stroke, overlayScale, phase)
            drawTraveledGlow(canvas, segment, color, overlayScale, stroke)
            canvas.drawPath(segment, paint)
        }
    }

    /** Soft halo behind the traveled line; only [StoryRouteStroke.NEON] asks for it. */
    private fun drawTraveledGlow(
        canvas: Canvas,
        path: Path,
        color: Int,
        overlayScale: Float,
        stroke: StoryRouteStroke,
    ) {
        if (stroke != StoryRouteStroke.NEON) return
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 24f * overlayScale
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            this.color = color
            alpha = 70
        }
        canvas.drawPath(path, glow)
    }

    /**
     * Small ticks at each finished kilometre. They turn the line into a scale:
     * the viewer can see "how many km until the card" without reading numbers.
     */
    private fun drawKmTicks(
        canvas: Canvas,
        plan: StoryPlan,
        measure: PathMeasure,
        route: StoryRouteSource,
        overlayScale: Float,
    ) {
        val splits = plan.allSplits.ifEmpty { plan.splits }
        if (measure.length <= 0f || splits.size < 2) return
        val point = FloatArray(2)
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = scope.palette.mapCasing
            alpha = 160
        }
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = scope.palette.textPrimary
            alpha = 190
        }
        splits.drop(1).forEach { split ->
            val progressPoint = if (live) {
                route.pointAtProgress(split.progress) ?: return@forEach
            } else {
                measure.getPosTan(measure.length * split.progress, point, null)
                floatArrayOf(point[0], point[1])
            }
            canvas.drawCircle(progressPoint[0], progressPoint[1], 5.5f * overlayScale, ring)
            canvas.drawCircle(progressPoint[0], progressPoint[1], 3f * overlayScale, dot)
        }
    }

    /** Soft accent halo under the route, centred on the current position. */
    private fun drawSpotlight(canvas: Canvas, x: Float, y: Float, side: Float) {
        if (!hasMap) return
        val palette = scope.palette
        val radius = side * 0.55f
        val shader = RadialGradient(
            x,
            y,
            radius,
            intArrayOf(
                scope.withAlpha(palette.accent, 26),
                scope.withAlpha(palette.accent, 0),
            ),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(x, y, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader })
    }

    private fun routePaint(color: Int, scale: Float, width: Float, alpha: Float = 1f): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = width * scale
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            this.color = color
            this.alpha = (255 * alpha).toInt().coerceIn(0, 255)
        }
}
