package com.meucoach.app.story

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.Typeface
import com.meucoach.app.story.render.applyRouteStroke
import com.meucoach.app.story.render.drawAvatarPin
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtColor
import com.meucoach.core.domain.story.ArtFormat
import com.meucoach.core.domain.story.ArtLayoutSpec
import com.meucoach.core.domain.story.ArtRecipe
import com.meucoach.core.domain.story.PhotoStoryTimeline
import com.meucoach.core.domain.story.StoryElapsedCalculator
import com.meucoach.core.domain.story.StoryPlan
import com.meucoach.core.domain.story.StoryRenderSpecResolver
import com.meucoach.core.domain.story.StoryRouteStroke
import com.meucoach.core.domain.story.StoryRouteSurface
import com.meucoach.core.domain.story.storyStrokeWidths
import java.time.LocalDate
import java.util.Locale

/**
 * One frame of the foto viva (ADR 0062 §7): the photo with the static art
 * composition of today (brand, metrics, extras) plus the route drawing
 * itself, the avatar pin at the head and a minimal `KM · tempo` HUD. At
 * progress 1 the HUD hides and the frame equals today's static art plus the
 * pin at the finish. Route-gated like the map video: without GPS there is
 * nothing to animate.
 */
class PhotoStoryFrameRenderer(
    private val recipe: ArtRecipe,
    private val typeface: Typeface,
    private val logoBitmap: Bitmap? = null,
    private val avatarBitmap: Bitmap? = null,
) {
    /**
     * Renders one frame into an already-owned canvas (the encoder's scratch
     * frame). The produced bitmap is drawn over and recycled inside, so the
     * caller never holds two 1080×1920 buffers. Returns false without a photo
     * or a usable route.
     */
    fun renderInto(
        canvas: Canvas,
        plan: StoryPlan,
        localDate: LocalDate?,
        photoBitmap: Bitmap?,
        timeSec: Float,
    ): Boolean {
        val rendered = render(
            plan,
            localDate,
            photoBitmap,
            timeSec,
            canvas.width,
            canvas.height,
        ) ?: return false
        try {
            canvas.drawBitmap(rendered, 0f, 0f, null)
        } finally {
            rendered.recycle()
        }
        return true
    }

    /**
     * Renders one frame at the requested size. Returns `null` without a photo
     * or without a usable route. The caller owns the returned bitmap.
     */
    fun render(
        plan: StoryPlan,
        localDate: LocalDate?,
        photoBitmap: Bitmap?,
        timeSec: Float,
        width: Int = StoryVideoExporter.WIDTH,
        height: Int = StoryVideoExporter.HEIGHT,
    ): Bitmap? {
        if (photoBitmap == null || plan.route.points.size < 2) return null
        // The foto viva is always a 9:16 story, whatever the saved art format.
        val videoRecipe = recipe.copy(format = ArtFormat.PORTRAIT_9_16)
        val text = ArtLayoutTextFactory.fromPlan(plan, localDate, videoRecipe) ?: return null
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val scale = width.toFloat() / ArtLayoutSpec.DESIGN_WIDTH
            val layout = ArtLayoutEngine(typeface).layout(
                format = ArtFormat.PORTRAIT_9_16,
                background = ArtBackgroundMode.PHOTO,
                layout = videoRecipe.layout,
                text = text,
                canvasHeight = height / scale,
                logoAspectRatio = logoBitmap?.let { it.width.toFloat() / it.height },
                scrim = videoRecipe.scrim,
            )
            val progress = PhotoStoryTimeline.progressAt(timeSec, plan.distanceKm)
            val canvas = Canvas(bitmap)
            canvas.drawArtPhoto(photoBitmap, width.toFloat(), height.toFloat())
            layout.scrims.forEach { canvas.drawArtScrim(it, scale) }
            canvas.drawArtBrand(layout.brand, logoBitmap, recipe.textColor.argb, scale, typeface)
            drawTexts(canvas, layout, scale)
            drawRoute(canvas, plan, layout.route, progress, scale)
            if (progress < 1f) {
                drawHud(canvas, layout, plan, progress, scale)
            }
        } catch (error: Throwable) {
            bitmap.recycle()
            throw error
        }
        return bitmap
    }

    private fun drawTexts(canvas: Canvas, layout: ArtCardLayout, scale: Float) {
        val textColor = recipe.textColor.argb
        canvas.drawArtText(layout.distance.label, withAlpha(textColor, LABEL_ALPHA), scale, typeface)
        canvas.drawArtText(layout.distance.number, textColor, scale, typeface)
        layout.distance.unit?.let { canvas.drawArtText(it, textColor, scale, typeface) }
        canvas.drawArtText(layout.paceTime.paceLabel, withAlpha(textColor, LABEL_ALPHA), scale, typeface)
        canvas.drawArtText(layout.paceTime.paceValue, textColor, scale, typeface)
        canvas.drawArtText(layout.paceTime.timeLabel, withAlpha(textColor, LABEL_ALPHA), scale, typeface)
        canvas.drawArtText(layout.paceTime.timeValue, textColor, scale, typeface)
        layout.extras?.let { canvas.drawArtText(it.line, withAlpha(textColor, LABEL_ALPHA), scale, typeface) }
    }

    private fun drawRoute(canvas: Canvas, plan: StoryPlan, route: ArtRouteLayout, progress: Float, scale: Float) {
        val area = route.path.toRectF(scale)
        val full = Path()
        plan.route.points.forEachIndexed { index, point ->
            val x = area.left + point.x * area.width()
            val y = area.top + point.y * area.height()
            if (index == 0) full.moveTo(x, y) else full.lineTo(x, y)
        }
        val measure = PathMeasure(full, false)
        if (measure.length <= 0f) return
        val head = FloatArray(2)
        measure.getPosTan(measure.length * progress, head, null)
        val stroke = recipe.routeStroke
        val widths = storyStrokeWidths(stroke, StoryRouteSurface.ART)
        if (progress > 0f) {
            val traveled = Path()
            measure.getSegment(0f, measure.length * progress, traveled, true)
            if (stroke == StoryRouteStroke.NEON) {
                canvas.drawPath(
                    traveled,
                    routePaint(withAlpha(routeColor(), NEON_GLOW_ALPHA), NEON_GLOW_WIDTH * scale),
                )
            }
            canvas.drawPath(
                traveled,
                routePaint(
                    withAlpha(StoryArtRenderer.ROUTE_CASING, StoryArtRenderer.ROUTE_CASING_ALPHA),
                    widths.casing * scale,
                ).applyRouteStroke(stroke, scale),
            )
            canvas.drawPath(
                traveled,
                routePaint(routeColor(), widths.line * scale).applyRouteStroke(stroke, scale),
            )
        }
        drawDot(canvas, FloatArray(2).also { measure.getPosTan(0f, it, null) }, recipe.textColor.argb, scale)
        if (progress >= 1f) {
            drawDot(
                canvas,
                FloatArray(2).also { measure.getPosTan(measure.length, it, null) },
                ArtColor.CORAL.argb,
                scale,
            )
        }
        canvas.drawAvatarPin(
            avatarBitmap,
            head[0],
            head[1],
            scale,
            recipe.routeColor.argb,
            StoryArtRenderer.ROUTE_CASING,
        )
    }

    private fun drawDot(canvas: Canvas, point: FloatArray, color: Int, scale: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        canvas.drawCircle(point[0], point[1], 13f * scale, paint)
    }

    /**
     * Minimal HUD (`KM k · mm:ss`) in a dark pill anchored to the route slot,
     * above it when there is room, below it otherwise. Only while animating:
     * the finished frame keeps just the static art and the pin.
     */
    private fun drawHud(canvas: Canvas, layout: ArtCardLayout, plan: StoryPlan, progress: Float, scale: Float) {
        val km = PhotoStoryTimeline.currentKmAt(plan, progress)
        val elapsed = StoryElapsedCalculator.elapsedSecAt(plan, progress)
        val text = "KM $km · ${formatMmSs(elapsed)}"
        val paint = storyTextPaint(recipe.textColor.argb, HUD_TEXT_SIZE * scale, typeface, bold = true).apply {
            textAlign = Paint.Align.CENTER
        }
        val textWidth = paint.measureText(text)
        val pillWidth = textWidth + HUD_PAD_H * 2f * scale
        val pillHeight = HUD_PILL_H * scale
        val centerX = layout.route.square.centerX * scale
        val aboveTop = layout.route.square.top * scale - pillHeight - HUD_GAP * scale
        val pillTop = if (aboveTop >= layout.safeArea.top * scale) {
            aboveTop
        } else {
            layout.route.square.bottom * scale + HUD_GAP * scale
        }
        val pill = RectF(centerX - pillWidth / 2f, pillTop, centerX + pillWidth / 2f, pillTop + pillHeight)
        canvas.drawRoundRect(
            pill,
            pillHeight / 2f,
            pillHeight / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(StoryArtRenderer.ROUTE_CASING, HUD_PILL_ALPHA)
            },
        )
        canvas.drawText(text, centerX, pill.centerY() + HUD_TEXT_SIZE * scale * HUD_BASELINE_RATIO, paint)
    }

    private fun routeColor(): Int = recipe.routeColor.argb

    private fun routePaint(color: Int, strokeWidth: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        this.strokeWidth = strokeWidth
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        this.color = color
    }

    private fun formatMmSs(totalSec: Int): String = String.format(
        Locale.ROOT,
        "%d:%02d",
        totalSec / 60,
        totalSec % 60,
    )

    companion object {
        private const val LABEL_ALPHA = 178
        private const val NEON_GLOW_ALPHA = 70
        private const val NEON_GLOW_WIDTH = 44f
        private const val HUD_TEXT_SIZE = 44f
        private const val HUD_PILL_H = 88f
        private const val HUD_PAD_H = 36f
        private const val HUD_GAP = 24f
        private const val HUD_PILL_ALPHA = 210
        private const val HUD_BASELINE_RATIO = 0.35f
    }
}
