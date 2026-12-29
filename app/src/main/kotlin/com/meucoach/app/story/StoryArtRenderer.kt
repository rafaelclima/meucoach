package com.meucoach.app.story

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.Typeface
import androidx.core.graphics.PathParser
import com.meucoach.app.story.render.applyRouteStroke
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtColor
import com.meucoach.core.domain.story.ArtLayoutSpec
import com.meucoach.core.domain.story.ArtRecipe
import com.meucoach.core.domain.story.ArtTemplate
import com.meucoach.core.domain.story.ResolvedMetric
import com.meucoach.core.domain.story.StoryEssential
import com.meucoach.core.domain.story.StoryExtra
import com.meucoach.core.domain.story.StoryPlan
import com.meucoach.core.domain.story.StoryRenderSpec
import com.meucoach.core.domain.story.StoryRenderSpecResolver
import com.meucoach.core.domain.story.StoryRouteStroke
import com.meucoach.core.domain.story.StoryRouteSurface
import com.meucoach.core.domain.story.storyStrokeWidths
import java.io.OutputStream
import java.time.LocalDate

/**
 * Route card renderer (ADR 0058/0060), extended by the photo studio (ADR
 * 0061) and by the no-GPS/stacked variants (ADR 0075). A transparent card
 * starts on an empty canvas — no `drawColor` — so only text, route/icon and
 * markers are opaque. In photo mode the caller passes a bitmap already
 * cropped, upright and sized by [ArtPhotoLoader]; the renderer only draws it
 * full-bleed and never re-crops. Layout, baselines, offsets, clamping and
 * scrims come from [ArtLayoutEngine], so preview, export and the Studio share
 * one source of coordinates.
 */
class StoryArtRenderer(
    private val recipe: ArtRecipe,
    private val typeface: Typeface,
    private val logoBitmap: Bitmap? = null,
) {
    /**
     * Renders the card at the requested size — preview uses ~540 px, export
     * 1080. Returns `null` when photo mode lacks a bitmap; without a usable
     * route the card still renders with the sport icon (ADR 0075 §2.2). The
     * caller owns the returned bitmap.
     */
    fun render(plan: StoryPlan, localDate: LocalDate?, width: Int, height: Int, photoBitmap: Bitmap? = null): Bitmap? {
        if (recipe.background == ArtBackgroundMode.PHOTO && photoBitmap == null) return null
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val spec = StoryRenderSpecResolver.fromPlan(plan, localDate, recipe.toStoryRecipe())
            draw(Canvas(bitmap), spec, localDate, width.toFloat(), height.toFloat(), photoBitmap)
        } catch (error: Throwable) {
            bitmap.recycle()
            throw error
        }
        return bitmap
    }

    /** Writes the transparent card as PNG, recycling the render bitmap either way. */
    fun writePng(plan: StoryPlan, localDate: LocalDate?, width: Int, height: Int, output: OutputStream): Boolean {
        val bitmap = render(plan, localDate, width, height) ?: return false
        return try {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        } finally {
            bitmap.recycle()
        }
    }

    /**
     * Writes a photo card as JPEG at the recipe format's full width (1080) and
     * quality 92. Only photo mode is valid here; the transparent path keeps
     * using [writePng].
     */
    fun writeJpg(plan: StoryPlan, localDate: LocalDate?, photoBitmap: Bitmap?, output: OutputStream): Boolean {
        if (recipe.background != ArtBackgroundMode.PHOTO) return false
        val bitmap = render(
            plan = plan,
            localDate = localDate,
            width = recipe.format.width,
            height = recipe.format.height,
            photoBitmap = photoBitmap,
        ) ?: return false
        return try {
            bitmap.compress(Bitmap.CompressFormat.JPEG, JPG_QUALITY, output)
        } finally {
            bitmap.recycle()
        }
    }

    private fun draw(
        canvas: Canvas,
        spec: StoryRenderSpec,
        localDate: LocalDate?,
        width: Float,
        height: Float,
        photoBitmap: Bitmap?,
    ) {
        val scale = width / ArtLayoutSpec.DESIGN_WIDTH
        val layout = ArtLayoutEngine(typeface).layout(
            format = recipe.format,
            background = recipe.background,
            layout = recipe.layout,
            text = layoutText(spec, localDate),
            canvasHeight = height / scale,
            logoAspectRatio = logoBitmap?.let { it.width.toFloat() / it.height },
            scrim = recipe.scrim,
        )
        if (recipe.background == ArtBackgroundMode.PHOTO) {
            photoBitmap?.let { canvas.drawArtPhoto(it, width, height) }
            layout.scrims.forEach { canvas.drawArtScrim(it, scale) }
        }
        val poster = recipe.layout.template == ArtTemplate.POSTER
        canvas.drawArtBrand(layout.brand, logoBitmap, recipe.textColor.argb, scale, typeface)
        layout.brand.device?.let {
            canvas.drawArtDevice(it, recipe.textColor.argb, scale, typeface)
        }
        val secondary = withAlpha(recipe.textColor.argb, layout.labelAlpha)
        canvas.drawArtText(layout.distance.label, secondary, scale, typeface)
        canvas.drawArtText(layout.distance.number, recipe.textColor.argb, scale, typeface)
        layout.distance.unit?.let { canvas.drawArtText(it, recipe.textColor.argb, scale, typeface) }
        canvas.drawArtText(layout.paceTime.paceLabel, secondary, scale, typeface)
        canvas.drawArtText(layout.paceTime.paceValue, recipe.textColor.argb, scale, typeface)
        canvas.drawArtText(layout.paceTime.timeLabel, secondary, scale, typeface)
        canvas.drawArtText(layout.paceTime.timeValue, recipe.textColor.argb, scale, typeface)
        layout.extras?.let { canvas.drawArtText(it.line, secondary, scale, typeface) }
        if (spec.plan.route.points.size >= 2) {
            drawRoute(canvas, spec.plan, layout.route, recipe.routeColor.argb, scale)
        } else {
            drawSportIcon(canvas, layout.route, recipe.routeColor.argb, scale, poster)
        }
    }

    private fun layoutText(spec: StoryRenderSpec, localDate: LocalDate?): ArtLayoutText {
        val distance = metric(spec, StoryEssential.DISTANCE)
        val pace = metric(spec, StoryEssential.AVG_PACE)
        val time = metric(spec, StoryEssential.TOTAL_TIME)
        val values = recipe.extras.mapNotNull { extra -> extraValue(spec, extra, localDate) }
        return ArtLayoutText(
            distanceLabel = distance.label,
            distanceValue = distance.value,
            paceLabel = pace.label,
            paceValue = pace.value,
            timeLabel = time.label,
            timeValue = time.value,
            extras = values.takeIf { it.isNotEmpty() }?.joinToString(" · "),
            deviceName = deviceNameOrNull(spec.plan.deviceName),
        )
    }

    private fun extraValue(spec: StoryRenderSpec, extra: StoryExtra, localDate: LocalDate?): String? {
        val resolved = spec.closing.firstOrNull { it.id == extra.name && it.isAvailable } ?: return null
        // The art keeps its own date copy; the catalog one belongs to the video.
        return if (extra == StoryExtra.DATE) ArtDateFormatter.format(localDate) else resolved.value
    }

    private fun drawRoute(canvas: Canvas, plan: StoryPlan, route: ArtRouteLayout, routeColor: Int, scale: Float) {
        val area = route.path.toRectF(scale)
        val path = Path()
        plan.route.points.forEachIndexed { index, point ->
            val x = area.left + point.x * area.width()
            val y = area.top + point.y * area.height()
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }

        val stroke = recipe.routeStroke
        val poster = recipe.layout.template == ArtTemplate.POSTER
        val surface = if (poster) StoryRouteSurface.POSTER else StoryRouteSurface.ART
        val widths = storyStrokeWidths(stroke, surface)
        if (!poster) {
            if (stroke == StoryRouteStroke.NEON) {
                canvas.drawPath(
                    path,
                    routePaint(withAlpha(routeColor, NEON_GLOW_ALPHA), NEON_GLOW_WIDTH * scale),
                )
            }
            canvas.drawPath(
                path,
                routePaint(withAlpha(ROUTE_CASING, ROUTE_CASING_ALPHA), widths.casing * scale)
                    .applyRouteStroke(stroke, scale),
            )
        }
        val lineWidth = if (poster) {
            maxOf(widths.line, ArtLayoutSpec.POSTER_ROUTE_LINE_WIDTH.toFloat())
        } else {
            widths.line
        }
        canvas.drawPath(
            path,
            routePaint(routeColor, lineWidth * scale).applyRouteStroke(stroke, scale),
        )
        if (!poster) {
            drawMarker(canvas, path, atStart = true, color = recipe.textColor.argb, scale = scale)
            drawMarker(canvas, path, atStart = false, color = ArtColor.CORAL.argb, scale = scale)
        }
    }

    /** No-GPS fallback (ADR 0075 §2.2): sport icon centered in the route slot. */
    private fun drawSportIcon(canvas: Canvas, route: ArtRouteLayout, color: Int, scale: Float, bare: Boolean) {
        val side = route.square.width
        if (side <= 0f) return
        val size = if (bare) {
            minOf(side * ArtLayoutSpec.POSTER_ICON_RATIO, ArtLayoutSpec.POSTER_ICON_MAX_SIZE.toFloat())
        } else {
            minOf(side * ArtLayoutSpec.STACK_ICON_RATIO, ArtLayoutSpec.STACK_ICON_MAX_SIZE.toFloat())
        }
        val left = (route.square.centerX - size / 2f) * scale
        val top = (route.square.centerY - size / 2f) * scale
        val iconScale = size * scale / SPORT_ICON_VIEWPORT
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }
        val casing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = withAlpha(ROUTE_CASING, ROUTE_CASING_ALPHA)
            style = Paint.Style.STROKE
            strokeWidth = SPORT_ICON_CASING_WIDTH
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        val path = PathParser.createPathFromPathData(SPORT_ICON_PATH)
        canvas.save()
        canvas.translate(left, top)
        canvas.scale(iconScale, iconScale)
        if (!bare) canvas.drawPath(path, casing)
        canvas.drawPath(path, paint)
        canvas.restore()
    }

    private fun drawMarker(canvas: Canvas, path: Path, atStart: Boolean, color: Int, scale: Float) {
        val measure = PathMeasure(path, false)
        if (measure.length <= 0f) return
        val point = FloatArray(2)
        measure.getPosTan(if (atStart) 0f else measure.length, point, null)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        canvas.drawCircle(point[0], point[1], 13f * scale, paint)
    }

    private fun routePaint(color: Int, strokeWidth: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        this.strokeWidth = strokeWidth
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        this.color = color
    }

    private fun metric(spec: StoryRenderSpec, essential: StoryEssential): ResolvedMetric = spec.closing.first {
        it.id == essential.name
    }

    companion object {
        /** Fixed dark shell under the route so it reads on any photo (ADR 0058 §5.2). */
        const val ROUTE_CASING = 0xFF08090B.toInt()
        internal const val ROUTE_CASING_ALPHA = 178

        /** Halo of the neon stroke: wider than the shell so it stays visible around it. */
        private const val NEON_GLOW_ALPHA = 70
        private const val NEON_GLOW_WIDTH = 44f
        private const val JPG_QUALITY = 92

        /** Material Symbols `directions_run` (Apache 2.0), drawn in the route slot without GPS. */
        private const val SPORT_ICON_VIEWPORT = 24f
        private const val SPORT_ICON_CASING_WIDTH = 2.5f
        private const val SPORT_ICON_PATH =
            "M13.49 5.48c1.1 0 2-.9 2-2s-.9-2-2-2-2 .9-2 2 .9 2 2 2zm-3.6 13.9l1-4.4 " +
                "2.1 2v6h2v-7.5l-2.1-2 .6-3c1.3 1.5 3.3 2.5 5.5 2.5v-2c-1.9 0-3.5-1-4.3-2.4l-1-1.6c-.4-.6-1-1-" +
                "1.7-1-.3 0-.5.1-.8.1l-5.2 2.2v4.7h2v-3.4l1.8-.7-1.6 8.1-4.9-1-.4 2 7 1.4z"
    }
}
