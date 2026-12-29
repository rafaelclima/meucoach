package com.meucoach.app.story

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Typeface
import com.meucoach.app.story.render.applyRouteStroke
import com.meucoach.app.story.render.drawAvatarPin
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtColor
import com.meucoach.core.domain.story.ArtFormat
import com.meucoach.core.domain.story.ArtLayoutSpec
import com.meucoach.core.domain.story.ArtRecipe
import com.meucoach.core.domain.story.ArtTemplate
import com.meucoach.core.domain.story.PhotoStoryTimeline
import com.meucoach.core.domain.story.StoryElapsedCalculator
import com.meucoach.core.domain.story.StoryPlan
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
 *
 * PER-01/PER-07: the renderer keeps one prepared frame (recipe format pinned
 * to 9:16, measured text/layout, full route path/measure, reusable paints)
 * keyed by `(plan, localDate, width, height)`. The export loop and the Studio
 * preview reuse the same instance across frames, and [renderInto] paints the
 * frame straight onto the encoder canvas without an intermediate bitmap.
 * Instances are owned by one export/preview coroutine; the synchronized draw
 * keeps an obsolete preview render from racing with the next one, and the
 * owner must not recycle the logo/avatar bitmaps while frames are rendering.
 */
class PhotoStoryFrameRenderer(
    private val recipe: ArtRecipe,
    private val typeface: Typeface,
    private val logoBitmap: Bitmap? = null,
    private val avatarBitmap: Bitmap? = null,
) {
    private var cachedPlan: StoryPlan? = null
    private var cachedLocalDate: LocalDate? = null
    private var cachedWidth = 0
    private var cachedHeight = 0
    private var cachedPrepared: PreparedFrame? = null

    /**
     * Renders one frame into an already-owned canvas (the encoder's scratch
     * frame or the preview bitmap) without allocating an intermediate frame.
     * Returns false without a photo or a usable route.
     */
    fun renderInto(
        canvas: Canvas,
        plan: StoryPlan,
        localDate: LocalDate?,
        photoBitmap: Bitmap?,
        timeSec: Float,
    ): Boolean {
        if (photoBitmap == null || plan.route.points.size < 2) return false
        return synchronized(this) {
            val prepared = preparedFrame(plan, localDate, canvas.width, canvas.height)
                ?: return@synchronized false
            drawPrepared(canvas, prepared, plan, photoBitmap, timeSec)
            true
        }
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
        val prepared = synchronized(this) {
            preparedFrame(plan, localDate, width, height)
        } ?: return null
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            synchronized(this) {
                drawPrepared(Canvas(bitmap), prepared, plan, photoBitmap, timeSec)
            }
        } catch (error: Throwable) {
            bitmap.recycle()
            throw error
        }
        return bitmap
    }

    private fun preparedFrame(plan: StoryPlan, localDate: LocalDate?, width: Int, height: Int): PreparedFrame? {
        if (isCached(plan, localDate, width, height)) return cachedPrepared
        val prepared = prepare(plan, localDate, width, height) ?: return null
        cachedPlan = plan
        cachedLocalDate = localDate
        cachedWidth = width
        cachedHeight = height
        cachedPrepared = prepared
        return prepared
    }

    private fun isCached(plan: StoryPlan, localDate: LocalDate?, width: Int, height: Int): Boolean {
        if (cachedPrepared == null) return false
        val samePlan = cachedPlan === plan && cachedLocalDate == localDate
        val sameSize = cachedWidth == width && cachedHeight == height
        return samePlan && sameSize
    }

    private fun prepare(plan: StoryPlan, localDate: LocalDate?, width: Int, height: Int): PreparedFrame? {
        if (plan.route.points.size < 2) return null
        // The foto viva is always a 9:16 story, whatever the saved art format.
        val videoRecipe = recipe.copy(format = ArtFormat.PORTRAIT_9_16)
        val text = ArtLayoutTextFactory.fromPlan(plan, localDate, videoRecipe) ?: return null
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
        val textColor = recipe.textColor.argb
        return PreparedFrame(
            scale = scale,
            brand = prepareBrand(layout, scale, textColor).copy(
                device = prepareDevice(layout.brand.device, scale, textColor),
            ),
            texts = prepareTexts(layout, scale, textColor),
            scrims = PreparedScrims(
                rects = layout.scrims.map { it.toRectF(scale) },
                paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ArtScrim.argb },
                radius = ArtScrim.RADIUS * scale,
            ),
            geometry = prepareRouteGeometry(plan, layout, scale),
            routePaints = prepareRoutePaints(textColor, scale),
            hud = prepareHud(layout, scale, textColor),
        )
    }

    private fun prepareTexts(layout: ArtCardLayout, scale: Float, textColor: Int): List<PreparedText> = buildList {
        val secondary = withAlpha(textColor, layout.labelAlpha)
        add(preparedText(layout.distance.label, secondary, scale))
        add(preparedText(layout.distance.number, textColor, scale))
        layout.distance.unit?.let { add(preparedText(it, textColor, scale)) }
        add(preparedText(layout.paceTime.paceLabel, secondary, scale))
        add(preparedText(layout.paceTime.paceValue, textColor, scale))
        add(preparedText(layout.paceTime.timeLabel, secondary, scale))
        add(preparedText(layout.paceTime.timeValue, textColor, scale))
        layout.extras?.let { add(preparedText(it.line, secondary, scale)) }
    }

    private fun prepareBrand(layout: ArtCardLayout, scale: Float, textColor: Int): PreparedBrand {
        val brandBounds = layout.brand.logoBounds
        if (logoBitmap != null && brandBounds != null) {
            return PreparedBrand(
                text = null,
                logoBounds = brandBounds.toRectF(scale),
                logoPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                    colorFilter = PorterDuffColorFilter(textColor, PorterDuff.Mode.SRC_IN)
                },
            )
        }
        return PreparedBrand(
            text = layout.brand.text?.let { preparedText(it, textColor, scale) },
            logoBounds = null,
            logoPaint = null,
        )
    }

    private fun prepareDevice(device: ArtDeviceLayout?, scale: Float, textColor: Int): PreparedDevice? {
        if (device == null) return null
        return PreparedDevice(
            text = preparedText(device.text, textColor, scale),
            iconBounds = device.iconBounds.toRectF(scale),
            iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                style = Paint.Style.FILL
            },
        )
    }

    private fun prepareRouteGeometry(plan: StoryPlan, layout: ArtCardLayout, scale: Float): PreparedRouteGeometry {
        val area = layout.route.path.toRectF(scale)
        val routePath = Path()
        plan.route.points.forEachIndexed { index, point ->
            val x = area.left + point.x * area.width()
            val y = area.top + point.y * area.height()
            if (index == 0) routePath.moveTo(x, y) else routePath.lineTo(x, y)
        }
        val measure = PathMeasure(routePath, false)
        val routeLength = measure.length
        val startPoint = FloatArray(2)
        val endPoint = FloatArray(2)
        if (routeLength > 0f) {
            measure.getPosTan(0f, startPoint, null)
            measure.getPosTan(routeLength, endPoint, null)
        }
        return PreparedRouteGeometry(
            measure = measure,
            length = routeLength,
            startPoint = startPoint,
            endPoint = endPoint,
            head = FloatArray(2),
            traveledPath = Path(),
        )
    }

    private fun prepareRoutePaints(textColor: Int, scale: Float): PreparedRoutePaints {
        val routeColor = recipe.routeColor.argb
        val stroke = recipe.routeStroke
        val bare = recipe.layout.template == ArtTemplate.POSTER
        val surface = if (bare) StoryRouteSurface.POSTER else StoryRouteSurface.ART
        val widths = storyStrokeWidths(stroke, surface)
        val neonPaint = if (!bare && stroke == StoryRouteStroke.NEON) {
            routePaint(withAlpha(routeColor, NEON_GLOW_ALPHA), NEON_GLOW_WIDTH * scale)
        } else {
            null
        }
        val lineWidth = if (bare) {
            maxOf(widths.line, ArtLayoutSpec.POSTER_ROUTE_LINE_WIDTH.toFloat())
        } else {
            widths.line
        }
        return PreparedRoutePaints(
            color = routeColor,
            neon = neonPaint,
            casing = routePaint(
                withAlpha(StoryArtRenderer.ROUTE_CASING, StoryArtRenderer.ROUTE_CASING_ALPHA),
                widths.casing * scale,
            ).applyRouteStroke(stroke, scale),
            line = routePaint(routeColor, lineWidth * scale).applyRouteStroke(stroke, scale),
            dotRadius = DOT_RADIUS * scale,
            dotStart = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = textColor },
            dotEnd = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ArtColor.CORAL.argb },
            bare = bare,
        )
    }

    private fun prepareHud(layout: ArtCardLayout, scale: Float, textColor: Int): PreparedHud = PreparedHud(
        centerX = layout.route.square.centerX * scale,
        routeTop = layout.route.square.top * scale,
        routeBottom = layout.route.square.bottom * scale,
        safeTop = layout.safeArea.top * scale,
        pill = RectF(),
        pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(StoryArtRenderer.ROUTE_CASING, HUD_PILL_ALPHA)
        },
        textPaint = storyTextPaint(textColor, HUD_TEXT_SIZE * scale, typeface, bold = true).apply {
            textAlign = Paint.Align.CENTER
        },
    )

    private fun preparedText(layout: ArtTextLayout, color: Int, scale: Float): PreparedText {
        val paint = artTextPaint(
            color = color,
            size = layout.size * scale,
            typeface = typeface,
            bold = layout.bold,
            weight = layout.weight,
            letterSpacingEm = layout.letterSpacingEm,
        ).apply {
            textAlign = when (layout.align) {
                ArtTextAlign.LEFT -> Paint.Align.LEFT
                ArtTextAlign.CENTER -> Paint.Align.CENTER
                ArtTextAlign.RIGHT -> Paint.Align.RIGHT
            }
        }
        return PreparedText(
            text = layout.text,
            x = layout.x * scale,
            baseline = layout.baseline * scale,
            paint = paint,
        )
    }

    private fun drawPrepared(
        canvas: Canvas,
        prepared: PreparedFrame,
        plan: StoryPlan,
        photoBitmap: Bitmap,
        timeSec: Float,
    ) {
        val progress = PhotoStoryTimeline.progressAt(timeSec, plan.distanceKm)
        canvas.drawArtPhoto(photoBitmap, width = canvas.width.toFloat(), height = canvas.height.toFloat())
        val scrims = prepared.scrims
        scrims.rects.forEach { rect ->
            canvas.drawRoundRect(rect, scrims.radius, scrims.radius, scrims.paint)
        }
        val brand = prepared.brand
        if (logoBitmap != null && brand.logoBounds != null && brand.logoPaint != null) {
            canvas.drawBitmap(logoBitmap, null, brand.logoBounds, brand.logoPaint)
        } else {
            brand.text?.drawOn(canvas)
        }
        brand.device?.let { device ->
            canvas.drawWatchIcon(device.iconBounds, device.iconPaint)
            device.text.drawOn(canvas)
        }
        prepared.texts.forEach { it.drawOn(canvas) }
        drawRoute(canvas, prepared.scale, prepared.geometry, prepared.routePaints, progress)
        if (progress < 1f) {
            drawHud(canvas, prepared.hud, prepared.scale, plan, progress)
        }
    }

    private fun drawRoute(
        canvas: Canvas,
        scale: Float,
        geometry: PreparedRouteGeometry,
        paints: PreparedRoutePaints,
        progress: Float,
    ) {
        val length = geometry.length
        if (length <= 0f) return
        geometry.measure.getPosTan(length * progress, geometry.head, null)
        if (progress > 0f) {
            geometry.traveledPath.reset()
            geometry.measure.getSegment(0f, length * progress, geometry.traveledPath, true)
            paints.neon?.let { canvas.drawPath(geometry.traveledPath, it) }
            if (!paints.bare) canvas.drawPath(geometry.traveledPath, paints.casing)
            canvas.drawPath(geometry.traveledPath, paints.line)
        }
        if (!paints.bare) {
            canvas.drawCircle(
                geometry.startPoint[0],
                geometry.startPoint[1],
                paints.dotRadius,
                paints.dotStart,
            )
            if (progress >= 1f) {
                canvas.drawCircle(
                    geometry.endPoint[0],
                    geometry.endPoint[1],
                    paints.dotRadius,
                    paints.dotEnd,
                )
            }
        }
        canvas.drawAvatarPin(
            avatarBitmap,
            geometry.head[0],
            geometry.head[1],
            scale,
            paints.color,
            StoryArtRenderer.ROUTE_CASING,
        )
    }

    /**
     * Minimal HUD (`KM k · mm:ss`) in a dark pill anchored to the route slot,
     * above it when there is room, below it otherwise. Only while animating:
     * the finished frame keeps just the static art and the pin.
     */
    private fun drawHud(canvas: Canvas, hud: PreparedHud, scale: Float, plan: StoryPlan, progress: Float) {
        val km = PhotoStoryTimeline.currentKmAt(plan, progress)
        val elapsed = StoryElapsedCalculator.elapsedSecAt(plan, progress)
        val text = "KM $km · ${formatMmSs(elapsed)}"
        val textWidth = hud.textPaint.measureText(text)
        val pillWidth = textWidth + HUD_PAD_H * 2f * scale
        val pillHeight = HUD_PILL_H * scale
        val aboveTop = hud.routeTop - pillHeight - HUD_GAP * scale
        val pillTop = if (aboveTop >= hud.safeTop) {
            aboveTop
        } else {
            hud.routeBottom + HUD_GAP * scale
        }
        hud.pill.set(
            hud.centerX - pillWidth / 2f,
            pillTop,
            hud.centerX + pillWidth / 2f,
            pillTop + pillHeight,
        )
        canvas.drawRoundRect(hud.pill, pillHeight / 2f, pillHeight / 2f, hud.pillPaint)
        canvas.drawText(
            text,
            hud.centerX,
            hud.pill.centerY() + HUD_TEXT_SIZE * scale * HUD_BASELINE_RATIO,
            hud.textPaint,
        )
    }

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

    private data class PreparedText(val text: String, val x: Float, val baseline: Float, val paint: Paint) {
        fun drawOn(canvas: Canvas) = canvas.drawText(text, x, baseline, paint)
    }

    private data class PreparedBrand(
        val text: PreparedText?,
        val logoBounds: RectF?,
        val logoPaint: Paint?,
        val device: PreparedDevice? = null,
    )

    private data class PreparedDevice(val text: PreparedText, val iconBounds: RectF, val iconPaint: Paint)

    private data class PreparedScrims(val rects: List<RectF>, val paint: Paint, val radius: Float)

    private data class PreparedRouteGeometry(
        val measure: PathMeasure,
        val length: Float,
        val startPoint: FloatArray,
        val endPoint: FloatArray,
        val head: FloatArray,
        val traveledPath: Path,
    )

    private data class PreparedRoutePaints(
        val color: Int,
        val neon: Paint?,
        val casing: Paint,
        val line: Paint,
        val dotRadius: Float,
        val dotStart: Paint,
        val dotEnd: Paint,
        val bare: Boolean,
    )

    private data class PreparedHud(
        val centerX: Float,
        val routeTop: Float,
        val routeBottom: Float,
        val safeTop: Float,
        val pill: RectF,
        val pillPaint: Paint,
        val textPaint: Paint,
    )

    private class PreparedFrame(
        val scale: Float,
        val brand: PreparedBrand,
        val texts: List<PreparedText>,
        val scrims: PreparedScrims,
        val geometry: PreparedRouteGeometry,
        val routePaints: PreparedRoutePaints,
        val hud: PreparedHud,
    )

    companion object {
        private const val NEON_GLOW_ALPHA = 70
        private const val NEON_GLOW_WIDTH = 44f
        private const val DOT_RADIUS = 13f
        private const val HUD_TEXT_SIZE = 44f
        private const val HUD_PILL_H = 88f
        private const val HUD_PAD_H = 36f
        private const val HUD_GAP = 24f
        private const val HUD_PILL_ALPHA = 210
        private const val HUD_BASELINE_RATIO = 0.35f
    }
}
