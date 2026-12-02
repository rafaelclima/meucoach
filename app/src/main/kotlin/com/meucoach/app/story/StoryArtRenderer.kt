package com.meucoach.app.story

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.graphics.PathParser
import com.meucoach.app.story.render.applyRouteStroke
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtColor
import com.meucoach.core.domain.story.ArtLayoutSpec
import com.meucoach.core.domain.story.ArtRecipe
import com.meucoach.core.domain.story.ResolvedMetric
import com.meucoach.core.domain.story.StoryEssential
import com.meucoach.core.domain.story.StoryExtra
import com.meucoach.core.domain.story.StoryPlan
import com.meucoach.core.domain.story.StoryRenderSpec
import com.meucoach.core.domain.story.StoryRenderSpecResolver
import com.meucoach.core.domain.story.StoryRouteStroke
import java.io.OutputStream
import java.time.LocalDate
import kotlin.math.max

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
            photoBitmap?.let { drawPhoto(canvas, it, width, height) }
            layout.scrims.forEach { drawScrim(canvas, it, scale) }
        }
        drawBrand(canvas, layout.brand, scale)
        drawText(canvas, layout.distance.label, withAlpha(recipe.textColor.argb, LABEL_ALPHA), scale)
        drawText(canvas, layout.distance.number, recipe.textColor.argb, scale)
        layout.distance.unit?.let { drawText(canvas, it, recipe.textColor.argb, scale) }
        drawText(canvas, layout.paceTime.paceLabel, withAlpha(recipe.textColor.argb, LABEL_ALPHA), scale)
        drawText(canvas, layout.paceTime.paceValue, recipe.textColor.argb, scale)
        drawText(canvas, layout.paceTime.timeLabel, withAlpha(recipe.textColor.argb, LABEL_ALPHA), scale)
        drawText(canvas, layout.paceTime.timeValue, recipe.textColor.argb, scale)
        layout.extras?.let { drawText(canvas, it.line, withAlpha(recipe.textColor.argb, LABEL_ALPHA), scale) }
        if (spec.plan.route.points.size >= 2) {
            drawRoute(canvas, spec.plan, layout.route, recipe.routeColor.argb, scale)
        } else {
            drawSportIcon(canvas, layout.route, recipe.routeColor.argb, scale)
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
        )
    }

    private fun drawBrand(canvas: Canvas, brand: ArtBrandLayout, scale: Float) {
        val logo = logoBitmap
        val logoBounds = brand.logoBounds
        if (logo != null && logoBounds != null) {
            val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = PorterDuffColorFilter(recipe.textColor.argb, PorterDuff.Mode.SRC_IN)
            }
            canvas.drawBitmap(logo, null, logoBounds.toRectF(scale), paint)
        } else {
            brand.text?.let { drawText(canvas, it, recipe.textColor.argb, scale) }
        }
    }

    private fun drawText(canvas: Canvas, layout: ArtTextLayout, color: Int, scale: Float) {
        val paint = storyTextPaint(color, layout.size * scale, typeface, layout.bold).apply {
            textAlign = when (layout.align) {
                ArtTextAlign.LEFT -> Paint.Align.LEFT
                ArtTextAlign.CENTER -> Paint.Align.CENTER
                ArtTextAlign.RIGHT -> Paint.Align.RIGHT
            }
        }
        canvas.drawText(layout.text, layout.x * scale, layout.baseline * scale, paint)
    }

    /** Full-bleed cover: the loader already cropped to the format, this only guards rounding. */
    private fun drawPhoto(canvas: Canvas, bitmap: Bitmap, width: Float, height: Float) {
        val cover = max(width / bitmap.width, height / bitmap.height)
        val sourceWidth = width / cover
        val sourceHeight = height / cover
        val sourceLeft = (bitmap.width - sourceWidth) / 2f
        val sourceTop = (bitmap.height - sourceHeight) / 2f
        val source = Rect(
            sourceLeft.toInt(),
            sourceTop.toInt(),
            (sourceLeft + sourceWidth).toInt(),
            (sourceTop + sourceHeight).toInt(),
        )
        val destination = RectF(0f, 0f, width, height)
        canvas.drawBitmap(bitmap, source, destination, Paint(Paint.FILTER_BITMAP_FLAG))
    }

    private fun drawScrim(canvas: Canvas, scrim: ArtRect, scale: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ArtScrim.argb }
        val radius = ArtScrim.RADIUS * scale
        canvas.drawRoundRect(scrim.toRectF(scale), radius, radius, paint)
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
        if (stroke == StoryRouteStroke.NEON) {
            canvas.drawPath(
                path,
                routePaint(withAlpha(routeColor, NEON_GLOW_ALPHA), NEON_GLOW_WIDTH * scale),
            )
        }
        canvas.drawPath(
            path,
            routePaint(withAlpha(ROUTE_CASING, ROUTE_CASING_ALPHA), CASING_WIDTH * scale)
                .applyRouteStroke(stroke, scale),
        )
        canvas.drawPath(
            path,
            routePaint(routeColor, ROUTE_WIDTH * scale).applyRouteStroke(stroke, scale),
        )
        drawMarker(canvas, path, atStart = true, color = recipe.textColor.argb, scale = scale)
        drawMarker(canvas, path, atStart = false, color = ArtColor.CORAL.argb, scale = scale)
    }

    /** No-GPS fallback (ADR 0075 §2.2): sport icon centered in the route slot. */
    private fun drawSportIcon(canvas: Canvas, route: ArtRouteLayout, color: Int, scale: Float) {
        val side = route.square.width
        if (side <= 0f) return
        val size = minOf(
            side * ArtLayoutSpec.STACK_ICON_RATIO,
            ArtLayoutSpec.STACK_ICON_MAX_SIZE.toFloat(),
        )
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
        canvas.drawPath(path, casing)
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

    private fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha shl 24)

    private fun ArtRect.toRectF(scale: Float): RectF = RectF(
        left * scale,
        top * scale,
        right * scale,
        bottom * scale,
    )

    companion object {
        /** Fixed dark shell under the route so it reads on any photo (ADR 0058 §5.2). */
        const val ROUTE_CASING = 0xFF08090B.toInt()
        internal const val ROUTE_CASING_ALPHA = 178

        /** Halo of the neon stroke: wider than the shell so it stays visible around it. */
        private const val NEON_GLOW_ALPHA = 70
        private const val NEON_GLOW_WIDTH = 44f
        private const val CASING_WIDTH = 30f
        private const val ROUTE_WIDTH = 14f
        private const val LABEL_ALPHA = 178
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
