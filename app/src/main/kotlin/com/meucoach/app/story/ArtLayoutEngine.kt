package com.meucoach.app.story

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtBlock
import com.meucoach.core.domain.story.ArtFormat
import com.meucoach.core.domain.story.ArtLayout
import com.meucoach.core.domain.story.ArtLayoutSpec
import com.meucoach.core.domain.story.ArtOffset
import com.meucoach.core.domain.story.ArtScrimMode
import com.meucoach.core.domain.story.ArtTemplate

/** Horizontal anchoring of one measured text run. */
enum class ArtTextAlign { LEFT, CENTER, RIGHT }

/** Immutable rectangle in design units; the renderer only scales it to the canvas. */
data class ArtRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    init {
        require(right >= left) { "Art rect must not be inverted horizontally ($left..$right)." }
        require(bottom >= top) { "Art rect must not be inverted vertically ($top..$bottom)." }
    }

    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f

    fun shifted(dx: Float, dy: Float): ArtRect = copy(
        left = left + dx,
        top = top + dy,
        right = right + dx,
        bottom = bottom + dy,
    )

    fun expanded(padding: Float): ArtRect = ArtRect(
        left = left - padding,
        top = top - padding,
        right = right + padding,
        bottom = bottom + padding,
    )

    fun inset(padding: Float): ArtRect = ArtRect(
        left = left + padding,
        top = top + padding,
        right = right - padding,
        bottom = bottom - padding,
    )

    fun union(other: ArtRect): ArtRect = ArtRect(
        left = minOf(left, other.left),
        top = minOf(top, other.top),
        right = maxOf(right, other.right),
        bottom = maxOf(bottom, other.bottom),
    )

    fun contains(other: ArtRect): Boolean =
        other.left >= left && other.top >= top && other.right <= right && other.bottom <= bottom
}

/** One measured text run ready to be drawn at [baseline] and [x]. */
data class ArtTextLayout(
    val text: String,
    val x: Float,
    val baseline: Float,
    val size: Float,
    val align: ArtTextAlign,
    val bold: Boolean,
    val bounds: ArtRect,
    /** Explicit weight for styled runs; null preserves the legacy bold/typeface path. */
    val weight: Int? = null,
    /** Tracking in em applied both to measurement and drawing; legacy uses 0. */
    val letterSpacingEm: Float = 0f,
) {
    init {
        require(text.isNotEmpty()) { "Art text must not be empty." }
        require(size > 0f) { "Art text size must be positive." }
        require(letterSpacingEm.isFinite()) { "Art text tracking must be finite." }
    }

    fun shifted(dx: Float, dy: Float): ArtTextLayout = copy(
        x = x + dx,
        baseline = baseline + dy,
        bounds = bounds.shifted(dx, dy),
    )
}

/** Optional device line inside the brand block: watch icon plus the device name. */
data class ArtDeviceLayout(val bounds: ArtRect, val iconBounds: ArtRect, val text: ArtTextLayout) {
    fun shifted(dx: Float, dy: Float): ArtDeviceLayout = copy(
        bounds = bounds.shifted(dx, dy),
        iconBounds = iconBounds.shifted(dx, dy),
        text = text.shifted(dx, dy),
    )
}

/** Brand slot: one logo or the textual wordmark, never scaled by the text scale. */
data class ArtBrandLayout(
    val bounds: ArtRect,
    val text: ArtTextLayout?,
    val logoBounds: ArtRect?,
    val device: ArtDeviceLayout? = null,
)

/** Distance label + number + optional unit. */
data class ArtDistanceLayout(
    val label: ArtTextLayout,
    val number: ArtTextLayout,
    val unit: ArtTextLayout?,
    val bounds: ArtRect,
) {
    fun shifted(dx: Float, dy: Float): ArtDistanceLayout = copy(
        label = label.shifted(dx, dy),
        number = number.shifted(dx, dy),
        unit = unit?.shifted(dx, dy),
        bounds = bounds.shifted(dx, dy),
    )
}

/** Pace and total time stacked against the right margin. */
data class ArtPaceTimeLayout(
    val paceLabel: ArtTextLayout,
    val paceValue: ArtTextLayout,
    val timeLabel: ArtTextLayout,
    val timeValue: ArtTextLayout,
    val bounds: ArtRect,
) {
    fun shifted(dx: Float, dy: Float): ArtPaceTimeLayout = copy(
        paceLabel = paceLabel.shifted(dx, dy),
        paceValue = paceValue.shifted(dx, dy),
        timeLabel = timeLabel.shifted(dx, dy),
        timeValue = timeValue.shifted(dx, dy),
        bounds = bounds.shifted(dx, dy),
    )
}

/** Up to two extras as one value-only line. */
data class ArtExtrasLayout(val line: ArtTextLayout, val bounds: ArtRect) {
    fun shifted(dx: Float, dy: Float): ArtExtrasLayout = copy(
        line = line.shifted(dx, dy),
        bounds = bounds.shifted(dx, dy),
    )
}

/** Square route frame plus the inset path area the normalized route maps into. */
data class ArtRouteLayout(val square: ArtRect, val path: ArtRect)

/** Everything the renderer needs for one card: measured boxes, baselines, route and scrims. */
data class ArtCardLayout(
    val width: Float,
    val height: Float,
    val safeArea: ArtRect,
    val brand: ArtBrandLayout,
    val distance: ArtDistanceLayout,
    val paceTime: ArtPaceTimeLayout,
    val extras: ArtExtrasLayout?,
    val route: ArtRouteLayout,
    val scrims: List<ArtRect>,
    /** Alpha of labels and extras; legacy templates keep 178, POSTER uses 255. */
    val labelAlpha: Int = LEGACY_LABEL_ALPHA,
) {
    companion object {
        const val LEGACY_LABEL_ALPHA = 178
    }
}

/** All text the layout needs, already formatted by the renderer. */
data class ArtLayoutText(
    val distanceLabel: String,
    val distanceValue: String,
    val paceLabel: String,
    val paceValue: String,
    val timeLabel: String,
    val timeValue: String,
    val extras: String? = null,
    /** Device name for the POSTER footer line; null/blank omits the line. */
    val deviceName: String? = null,
)

/** Blocks placed by a template before offsets and clamping (shared with [PosterArtLayout]). */
internal data class PlacedBlocks(
    val distance: ArtDistanceLayout,
    val paceTime: ArtPaceTimeLayout,
    val extras: ArtExtrasLayout?,
    val route: ArtRouteLayout,
    /** Only [ArtTemplate.STACK] and [ArtTemplate.POSTER] compute the brand themselves. */
    val brand: ArtBrandLayout? = null,
)

/**
 * Design values of the photo scrim (PRD §5.4). These are not `dp`: preview and
 * export scale them by the canvas width, so the JPG does not change with the
 * device density.
 */
object ArtScrim {
    const val COLOR = 0xFF000000.toInt()
    const val ALPHA = 148
    const val PADDING = 36f
    const val RADIUS = 48f
    val argb: Int get() = (ALPHA shl 24) or (COLOR and 0x00FFFFFF)
}

/**
 * Measures text with the real [Typeface] and turns the numeric
 * [ArtLayoutSpec] into boxes in design units (1080 wide). The renderer draws
 * only what this engine returns; preview, export and the future clamp UI share
 * the same positions, so no coordinate is duplicated (ADR 0061 §2.4).
 *
 * Text scale multiplies sizes, line offsets and internal gaps of the text
 * blocks. Brand, route, markers and casing keep their own scale. Offsets are
 * applied after the template and are never multiplied by the text scale.
 */
class ArtLayoutEngine(private val typeface: Typeface) {
    fun layout(
        format: ArtFormat,
        background: ArtBackgroundMode,
        layout: ArtLayout,
        text: ArtLayoutText,
        canvasHeight: Float,
        logoAspectRatio: Float? = null,
        scrim: ArtScrimMode = ArtScrimMode.ON,
    ): ArtCardLayout {
        require(canvasHeight > 0f) { "Canvas height must be positive." }
        val width = ArtLayoutSpec.DESIGN_WIDTH.toFloat()
        val textScale = layout.textScalePercent / 100f
        val safe = safeArea(format, background, canvasHeight)
        val free = freeClamp(canvasHeight)
        val brandTop = brandTop(format, background)
        val baseBrand = if (layout.template == ArtTemplate.STACK || layout.template == ArtTemplate.POSTER) {
            null
        } else {
            brand(brandTop, logoAspectRatio)
        }
        val paceWidth = paceWidth(text, textScale)
        val placed = when (layout.template) {
            ArtTemplate.TOP -> topTemplate(format, text, paceWidth, safe, textScale, brandTop)
            ArtTemplate.CENTER -> centerTemplate(format, text, paceWidth, safe, textScale)
            ArtTemplate.BOTTOM -> bottomTemplate(format, text, paceWidth, safe, textScale, checkNotNull(baseBrand))
            ArtTemplate.STACK -> stackTemplate(text, safe, textScale, logoAspectRatio)
            ArtTemplate.POSTER -> PosterArtLayout.layout(format, text, safe, textScale, logoAspectRatio, typeface)
        }
        val baseBrandLayout = placed.brand ?: checkNotNull(baseBrand)
        val brand = baseBrandLayout.shiftedBy(layout.brandOffset, width, canvasHeight, free)
        val distance = placed.distance.shiftedBy(layout.distanceOffset, width, canvasHeight, free)
        val paceTime = placed.paceTime.shiftedBy(layout.paceTimeOffset, width, canvasHeight, free)
        val extras = placed.extras?.shiftedBy(layout.extrasOffset, width, canvasHeight, free)
        val route = placed.route.shiftedBy(layout.routeOffset, width, canvasHeight, free)
        val scrims = scrims(background, scrim, brand, distance, paceTime, extras)
        return ArtCardLayout(
            width = width,
            height = canvasHeight,
            safeArea = safe,
            brand = brand,
            distance = distance,
            paceTime = paceTime,
            extras = extras,
            route = route,
            scrims = scrims,
            labelAlpha = if (layout.template == ArtTemplate.POSTER) {
                ArtLayoutSpec.POSTER_LABEL_ALPHA
            } else {
                ArtCardLayout.LEGACY_LABEL_ALPHA
            },
        )
    }

    /**
     * Effective offset of one block after the box-aware clamp (PRD §5.3). The
     * renderer applies the same clamp silently against the free region
     * ([ArtLayoutSpec.NUDGE_MARGIN]); the Studio persists the effective value
     * so a stored recipe never relies on a silent correction.
     *
     * The comparison uses two measured layouts: the base (zero offset for the
     * block) and the candidate with [desired]. Both share the template, the
     * text scale and the other blocks, so only the clamp of this block moves
     * the box.
     */
    fun effectiveOffset(
        format: ArtFormat,
        background: ArtBackgroundMode,
        layout: ArtLayout,
        block: ArtBlock,
        desired: ArtOffset,
        text: ArtLayoutText,
        canvasHeight: Float,
        logoAspectRatio: Float? = null,
        scrim: ArtScrimMode = ArtScrimMode.ON,
    ): ArtOffset {
        require(canvasHeight > 0f) { "Canvas height must be positive." }
        val safeDesired = ArtOffset(
            dx = desired.dx.coerceIn(ArtOffset.MIN, ArtOffset.MAX),
            dy = desired.dy.coerceIn(ArtOffset.MIN, ArtOffset.MAX),
        )
        val width = ArtLayoutSpec.DESIGN_WIDTH.toFloat()
        val base = layout(
            format = format,
            background = background,
            layout = layout.withOffset(block, ArtOffset()),
            text = text,
            canvasHeight = canvasHeight,
            logoAspectRatio = logoAspectRatio,
            scrim = scrim,
        )
        val candidate = layout(
            format = format,
            background = background,
            layout = layout.withOffset(block, safeDesired),
            text = text,
            canvasHeight = canvasHeight,
            logoAspectRatio = logoAspectRatio,
            scrim = scrim,
        )
        val baseBounds = boundsOf(base, block) ?: return safeDesired
        val candidateBounds = boundsOf(candidate, block) ?: return safeDesired
        val effectiveDx = ((candidateBounds.left - baseBounds.left) / width)
            .coerceIn(ArtOffset.MIN, ArtOffset.MAX)
        val effectiveDy = ((candidateBounds.top - baseBounds.top) / canvasHeight)
            .coerceIn(ArtOffset.MIN, ArtOffset.MAX)
        return ArtOffset(effectiveDx, effectiveDy)
    }

    private fun boundsOf(card: ArtCardLayout, block: ArtBlock): ArtRect? = when (block) {
        ArtBlock.DISTANCE -> card.distance.bounds
        ArtBlock.PACE_TIME -> card.paceTime.bounds
        ArtBlock.EXTRAS -> card.extras?.bounds
        ArtBlock.ROUTE -> card.route.square
        ArtBlock.BRAND -> card.brand.bounds
    }

    private fun topTemplate(
        format: ArtFormat,
        text: ArtLayoutText,
        paceWidth: Float,
        safe: ArtRect,
        textScale: Float,
        brandTop: Float,
    ): PlacedBlocks {
        val labelBaseline = legacyLabelBaseline(format, brandTop)
        val distance = distance(format, text, paceWidth, safe, textScale, labelBaseline)
        val paceTime = paceTime(text, safe, textScale, labelBaseline)
        val baseBaseline = maxOf(distance.number.baseline, paceTime.timeValue.baseline)
        val extrasText = extrasMeasure(text.extras, safe, textScale)
        val gap = extrasGap(
            bottomFromBase = maxOf(distance.bounds.bottom, paceTime.bounds.bottom) - baseBaseline,
            extrasAscent = extrasText?.ascent ?: 0f,
            textScale = textScale,
        )
        val extras = extrasText?.let { extras(it, baseBaseline + gap) }
        val contentBaseline = extras?.line?.baseline ?: baseBaseline
        val routeTop = contentBaseline + ROUTE_TOP_GAP * textScale
        val route = route(safe, routeTop, safe.bottom, centerVertically = true)
        return PlacedBlocks(distance, paceTime, extras, route)
    }

    private fun centerTemplate(
        format: ArtFormat,
        text: ArtLayoutText,
        paceWidth: Float,
        safe: ArtRect,
        textScale: Float,
    ): PlacedBlocks {
        val metrics = groupMetrics(format, text, paceWidth, safe, textScale)
        val groupTop = (safe.top + (safe.height - metrics.height) / 2f).coerceAtLeast(safe.top)
        val labelBaseline = groupTop - metrics.labelAscent
        val distance = distance(format, text, paceWidth, safe, textScale, labelBaseline)
        val paceTime = paceTime(text, safe, textScale, labelBaseline)
        val extras = extrasMeasure(text.extras, safe, textScale)
            ?.let { extras(it, metrics.extrasBaseline + labelBaseline) }
        val groupBottom = maxOf(
            distance.bounds.bottom,
            paceTime.bounds.bottom,
            extras?.bounds?.bottom ?: Float.NEGATIVE_INFINITY,
        )
        val routeTop = groupBottom + ArtLayoutSpec.ROUTE_GAP * textScale
        val route = route(safe, routeTop, safe.bottom, centerVertically = false)
        return PlacedBlocks(distance, paceTime, extras, route)
    }

    private fun bottomTemplate(
        format: ArtFormat,
        text: ArtLayoutText,
        paceWidth: Float,
        safe: ArtRect,
        textScale: Float,
        brand: ArtBrandLayout,
    ): PlacedBlocks {
        val metrics = groupMetrics(format, text, paceWidth, safe, textScale)
        val labelBaseline = safe.bottom - metrics.bottomFromBaseline
        val distance = distance(format, text, paceWidth, safe, textScale, labelBaseline)
        val paceTime = paceTime(text, safe, textScale, labelBaseline)
        val extras = extrasMeasure(text.extras, safe, textScale)
            ?.let { extras(it, metrics.extrasBaseline + labelBaseline) }
        val groupTop = minOf(
            distance.bounds.top,
            paceTime.bounds.top,
            extras?.bounds?.top ?: Float.POSITIVE_INFINITY,
        )
        val routeTop = brand.bounds.bottom + ArtLayoutSpec.BRAND_GAP
        val routeBottom = groupTop - ArtLayoutSpec.ROUTE_GAP * textScale
        val route = route(safe, routeTop, routeBottom, centerVertically = false)
        return PlacedBlocks(distance, paceTime, extras, route)
    }

    /**
     * Compact stacked story preset (ADR 0075 §2.3): one centered metric column,
     * the route/icon right below it and the brand immediately after, so the
     * block reads as one unit. The whole group sits at the top of the safe
     * area; the user can move any block (including the brand) with offsets.
     */
    private fun stackTemplate(
        text: ArtLayoutText,
        safe: ArtRect,
        textScale: Float,
        logoAspectRatio: Float?,
    ): PlacedBlocks {
        val centerX = safe.centerX
        val labelSize = ArtLayoutSpec.STACK_LABEL_SIZE * textScale
        val valueSize = ArtLayoutSpec.STACK_VALUE_SIZE * textScale
        val labelGap = ArtLayoutSpec.STACK_LABEL_GAP * textScale
        val groupGap = ArtLayoutSpec.STACK_GROUP_GAP * textScale
        val top = safe.top + ArtLayoutSpec.STACK_TOP_GAP * textScale

        val distance = stackDistance(
            text = text,
            centerX = centerX,
            top = top,
            textScale = textScale,
            labelGap = labelGap,
            safeWidth = safe.width,
        )

        val paceLabel = measured(text.paceLabel, labelSize, bold = true)
        val paceLabelBaseline = distance.bounds.bottom + groupGap - paceLabel.ascent
        val paceValue = fitted(text.paceValue, valueSize, bold = true, maxWidth = safe.width)
        val paceValueBaseline = paceLabelBaseline + paceLabel.descent + labelGap - paceValue.ascent
        val paceLabelLayout = paceLabel.layout(centerX, paceLabelBaseline, ArtTextAlign.CENTER)
        val paceValueLayout = paceValue.layout(centerX, paceValueBaseline, ArtTextAlign.CENTER)
        val paceBottom = paceValueBaseline + paceValue.descent

        val timeLabel = measured(text.timeLabel, labelSize, bold = true)
        val timeLabelBaseline = paceBottom + groupGap - timeLabel.ascent
        val timeValue = fitted(text.timeValue, valueSize, bold = true, maxWidth = safe.width)
        val timeValueBaseline = timeLabelBaseline + timeLabel.descent + labelGap - timeValue.ascent
        val timeLabelLayout = timeLabel.layout(centerX, timeLabelBaseline, ArtTextAlign.CENTER)
        val timeValueLayout = timeValue.layout(centerX, timeValueBaseline, ArtTextAlign.CENTER)
        val paceTimeBounds = paceLabelLayout.bounds
            .union(paceValueLayout.bounds)
            .union(timeLabelLayout.bounds)
            .union(timeValueLayout.bounds)
        val paceTime = ArtPaceTimeLayout(
            paceLabel = paceLabelLayout,
            paceValue = paceValueLayout,
            timeLabel = timeLabelLayout,
            timeValue = timeValueLayout,
            bounds = paceTimeBounds,
        )

        val extras = extrasMeasure(text.extras, safe, textScale)?.let { line ->
            val baseline = timeValueBaseline + timeValue.descent + groupGap - line.ascent
            val layout = line.layout(centerX, baseline, ArtTextAlign.CENTER)
            ArtExtrasLayout(layout, layout.bounds)
        }
        val stackBottom = extras?.bounds?.bottom ?: (timeValueBaseline + timeValue.descent)
        val brandHeight = ArtLayoutSpec.BRAND_HEIGHT.toFloat()
        val route = route(
            safe = safe,
            top = stackBottom + ArtLayoutSpec.STACK_ROUTE_GAP,
            bottom = safe.bottom - brandHeight - ArtLayoutSpec.STACK_BRAND_GAP,
            centerVertically = false,
            maxSide = ArtLayoutSpec.STACK_MAX_ROUTE_SIDE.toFloat(),
        )
        val brand = brandCentered(route.square.bottom + ArtLayoutSpec.STACK_BRAND_GAP, logoAspectRatio)
        return PlacedBlocks(distance, paceTime, extras, route, brand)
    }

    private fun stackDistance(
        text: ArtLayoutText,
        centerX: Float,
        top: Float,
        textScale: Float,
        labelGap: Float,
        safeWidth: Float,
    ): ArtDistanceLayout {
        val labelSize = ArtLayoutSpec.STACK_LABEL_SIZE * textScale
        val valueSize = ArtLayoutSpec.STACK_DISTANCE_VALUE_SIZE * textScale
        val unitSize = ArtLayoutSpec.STACK_UNIT_SIZE * textScale
        val label = measured(text.distanceLabel, labelSize, bold = true)
        val labelBaseline = top - label.ascent
        val unitText = distanceUnit(text)
        val unit = unitText?.let { measured(it, unitSize, bold = true) }
        val unitGap = ArtLayoutSpec.STACK_UNIT_GAP * textScale
        val reservedUnit = unit?.let { it.width + unitGap } ?: 0f
        val number = fitted(
            text = distanceNumberText(text),
            preferred = valueSize,
            bold = true,
            maxWidth = (safeWidth - reservedUnit).coerceAtLeast(MIN_TEXT_SIZE),
        )
        val combinedWidth = number.width + reservedUnit
        val left = centerX - combinedWidth / 2f
        val numberBaseline = labelBaseline + label.descent + labelGap - number.ascent
        val numberLayout = number.layout(left, numberBaseline, ArtTextAlign.LEFT)
        val unitLayout = unit?.layout(
            x = left + number.width + unitGap,
            baseline = numberBaseline,
            align = ArtTextAlign.LEFT,
        )
        val labelLayout = label.layout(centerX, labelBaseline, ArtTextAlign.CENTER)
        var bounds = labelLayout.bounds.union(numberLayout.bounds)
        if (unitLayout != null) bounds = bounds.union(unitLayout.bounds)
        return ArtDistanceLayout(labelLayout, numberLayout, unitLayout, bounds)
    }

    private fun legacyLabelBaseline(format: ArtFormat, brandTop: Float): Float {
        val base = if (format == ArtFormat.SQUARE) SQUARE_LABEL_BASELINE else LABEL_BASELINE
        return base + (brandTop - ArtLayoutSpec.BRAND_TOP)
    }

    private fun distance(
        format: ArtFormat,
        text: ArtLayoutText,
        paceWidth: Float,
        safe: ArtRect,
        textScale: Float,
        labelBaseline: Float,
    ): ArtDistanceLayout {
        val label = measured(text.distanceLabel, ArtLayoutSpec.DISTANCE_LABEL_SIZE * textScale, bold = true)
            .layout(safe.left, labelBaseline, ArtTextAlign.LEFT)
        val number = distanceNumber(format, text, paceWidth, safe, textScale)
        val unitText = distanceUnit(text)
        val unit = unitText?.let { measured(it, UNIT_SIZE * textScale, bold = true) }
        val distanceBaseline = labelBaseline + number.size + DISTANCE_LINE_GAP * textScale
        val numberLayout = number.layout(safe.left, distanceBaseline, ArtTextAlign.LEFT)
        val unitLayout = unit?.layout(
            x = safe.left + number.width + UNIT_GAP * textScale,
            baseline = distanceBaseline,
            align = ArtTextAlign.LEFT,
        )
        var bounds = label.bounds.union(numberLayout.bounds)
        if (unitLayout != null) bounds = bounds.union(unitLayout.bounds)
        return ArtDistanceLayout(label, numberLayout, unitLayout, bounds)
    }

    private fun distanceNumber(
        format: ArtFormat,
        text: ArtLayoutText,
        paceWidth: Float,
        safe: ArtRect,
        textScale: Float,
    ): MeasuredText {
        val unitWidth = distanceUnit(text)
            ?.let { measured(it, UNIT_SIZE * textScale, bold = true).width } ?: 0f
        val reserve = paceWidth + ArtLayoutSpec.BLOCK_GAP * textScale
        val maxNumberWidth = (safe.width - unitWidth - UNIT_GAP * textScale - reserve)
            .coerceAtLeast(MIN_TEXT_SIZE)
        val preferred = distanceSize(format) * textScale
        return fitted(distanceNumberText(text), preferred, bold = true, maxWidth = maxNumberWidth)
    }

    private fun distanceSize(format: ArtFormat): Float = when (format) {
        ArtFormat.PORTRAIT_4_5 -> ArtLayoutSpec.DISTANCE_SIZE_4_5.toFloat()
        ArtFormat.SQUARE -> ArtLayoutSpec.DISTANCE_SIZE_SQUARE.toFloat()
        ArtFormat.PORTRAIT_9_16 -> ArtLayoutSpec.DISTANCE_SIZE_9_16.toFloat()
    }

    private fun distanceNumberText(text: ArtLayoutText): String =
        text.distanceValue.substringBeforeLast(" ").ifBlank { text.distanceValue }

    private fun distanceUnit(text: ArtLayoutText): String? {
        val number = distanceNumberText(text)
        return text.distanceValue.substringAfterLast(" ", "")
            .takeIf { it.isNotBlank() && number != text.distanceValue }
    }

    private fun paceTime(
        text: ArtLayoutText,
        safe: ArtRect,
        textScale: Float,
        labelBaseline: Float,
    ): ArtPaceTimeLayout {
        val labelSize = ArtLayoutSpec.PACE_TIME_LABEL_SIZE * textScale
        val valueSize = ArtLayoutSpec.PACE_TIME_VALUE_SIZE * textScale
        val paceLabel = measured(text.paceLabel, labelSize, bold = true)
            .layout(safe.right, labelBaseline, ArtTextAlign.RIGHT)
        val paceValue = measured(text.paceValue, valueSize, bold = true)
            .layout(safe.right, labelBaseline + PACE_VALUE_OFFSET * textScale, ArtTextAlign.RIGHT)
        val timeLabel = measured(text.timeLabel, labelSize, bold = true)
            .layout(safe.right, labelBaseline + TIME_LABEL_OFFSET * textScale, ArtTextAlign.RIGHT)
        val timeValue = measured(text.timeValue, valueSize, bold = true)
            .layout(safe.right, labelBaseline + TIME_VALUE_OFFSET * textScale, ArtTextAlign.RIGHT)
        val bounds = paceLabel.bounds
            .union(paceValue.bounds)
            .union(timeLabel.bounds)
            .union(timeValue.bounds)
        return ArtPaceTimeLayout(paceLabel, paceValue, timeLabel, timeValue, bounds)
    }

    private fun paceWidth(text: ArtLayoutText, textScale: Float): Float {
        val labelSize = ArtLayoutSpec.PACE_TIME_LABEL_SIZE * textScale
        val valueSize = ArtLayoutSpec.PACE_TIME_VALUE_SIZE * textScale
        return maxOf(
            measured(text.paceLabel, labelSize, bold = true).width,
            measured(text.paceValue, valueSize, bold = true).width,
            measured(text.timeLabel, labelSize, bold = true).width,
            measured(text.timeValue, valueSize, bold = true).width,
        )
    }

    private fun extrasMeasure(text: String?, safe: ArtRect, textScale: Float): MeasuredText? =
        text?.takeIf { it.isNotBlank() }
            ?.let { fitted(it, ArtLayoutSpec.EXTRA_SIZE * textScale, bold = false, maxWidth = safe.width) }

    private fun extras(line: MeasuredText, baseline: Float): ArtExtrasLayout {
        val layout = line.layout(
            x = ArtLayoutSpec.MARGIN.toFloat(),
            baseline = baseline,
            align = ArtTextAlign.LEFT,
        )
        return ArtExtrasLayout(layout, layout.bounds)
    }

    private fun extrasGap(bottomFromBase: Float, extrasAscent: Float, textScale: Float): Float {
        // At 100% the legacy 65 px gap is the frozen ADR 0060 baseline; other
        // scales grow the gap only when the measured descents would collide.
        if (textScale == 1f) return EXTRAS_GAP
        val required = bottomFromBase - extrasAscent
        return maxOf(EXTRAS_GAP * textScale, required)
    }

    private fun groupMetrics(
        format: ArtFormat,
        text: ArtLayoutText,
        paceWidth: Float,
        safe: ArtRect,
        textScale: Float,
    ): GroupMetrics {
        val label = measured(text.distanceLabel, ArtLayoutSpec.DISTANCE_LABEL_SIZE * textScale, bold = true)
        val number = distanceNumber(format, text, paceWidth, safe, textScale)
        val distanceLine = number.size + DISTANCE_LINE_GAP * textScale
        val distanceBottom = distanceLine + number.descent
        val valueSize = ArtLayoutSpec.PACE_TIME_VALUE_SIZE * textScale
        val paceBottom = TIME_VALUE_OFFSET * textScale + fontDescent(valueSize, bold = true)
        val baseOffset = maxOf(distanceLine, TIME_VALUE_OFFSET * textScale)
        val extrasText = extrasMeasure(text.extras, safe, textScale)
        val gap = extrasGap(
            bottomFromBase = maxOf(distanceBottom, paceBottom) - baseOffset,
            extrasAscent = extrasText?.ascent ?: 0f,
            textScale = textScale,
        )
        val extrasBaseline = baseOffset + gap
        val extrasBottom = extrasText?.let { extrasBaseline + it.descent } ?: Float.NEGATIVE_INFINITY
        val bottomFromBaseline = maxOf(distanceBottom, paceBottom, extrasBottom)
        return GroupMetrics(
            height = bottomFromBaseline - label.ascent,
            bottomFromBaseline = bottomFromBaseline,
            extrasBaseline = extrasBaseline,
            labelAscent = label.ascent,
        )
    }

    private fun route(
        safe: ArtRect,
        top: Float,
        bottom: Float,
        centerVertically: Boolean,
        maxSide: Float = ArtLayoutSpec.MAX_ROUTE_SIDE.toFloat(),
    ): ArtRouteLayout {
        val available = (bottom - top).coerceAtLeast(0f)
        val side = minOf(safe.width, available, maxSide)
        val left = safe.centerX - side / 2f
        val areaTop = if (centerVertically) top + (available - side) / 2f else top
        val square = ArtRect(left, areaTop, left + side, areaTop + side)
        return ArtRouteLayout(square, square.inset(minOf(ArtLayoutSpec.ROUTE_INSET.toFloat(), side / 2f)))
    }

    private fun safeArea(format: ArtFormat, background: ArtBackgroundMode, height: Float): ArtRect {
        val side = ArtLayoutSpec.MARGIN.toFloat()
        val photoStory = format == ArtFormat.PORTRAIT_9_16 && background == ArtBackgroundMode.PHOTO
        val top = if (photoStory) ArtLayoutSpec.PHOTO_9X16_SAFE_TOP.toFloat() else side
        val bottom = if (photoStory) {
            height - ArtLayoutSpec.PHOTO_9X16_SAFE_BOTTOM
        } else {
            height - ArtLayoutSpec.BOTTOM_MARGIN.toFloat()
        }
        return ArtRect(side, top, ArtLayoutSpec.DESIGN_WIDTH - side, bottom)
    }

    private fun brandTop(format: ArtFormat, background: ArtBackgroundMode): Float =
        if (format == ArtFormat.PORTRAIT_9_16 && background == ArtBackgroundMode.PHOTO) {
            ArtLayoutSpec.PHOTO_9X16_SAFE_TOP.toFloat()
        } else {
            ArtLayoutSpec.BRAND_TOP.toFloat()
        }

    /**
     * Free nudge region: the whole canvas inset by [ArtLayoutSpec.NUDGE_MARGIN].
     * Templates place the blocks inside the safe area, but an explicit offset
     * may push any block out to this region before it is clamped.
     */
    private fun freeClamp(canvasHeight: Float): ArtRect {
        val edge = ArtLayoutSpec.NUDGE_MARGIN.toFloat()
        return ArtRect(edge, edge, ArtLayoutSpec.DESIGN_WIDTH - edge, canvasHeight - edge)
    }

    private fun brand(top: Float, logoAspectRatio: Float?): ArtBrandLayout {
        val margin = ArtLayoutSpec.MARGIN.toFloat()
        val height = ArtLayoutSpec.BRAND_HEIGHT.toFloat()
        if (logoAspectRatio != null && logoAspectRatio > 0f) {
            val width = height * logoAspectRatio
            val bounds = ArtRect(margin, top, margin + width, top + height)
            return ArtBrandLayout(bounds, text = null, logoBounds = bounds)
        }
        val wordmark = measured("MEUCOACH", ArtLayoutSpec.BRAND_TEXT_SIZE.toFloat(), bold = true)
            .layout(margin, top + BRAND_TEXT_BASELINE, ArtTextAlign.LEFT)
        val bounds = ArtRect(margin, top, margin + maxOf(wordmark.bounds.width, 1f), top + height)
        return ArtBrandLayout(bounds, text = wordmark, logoBounds = null)
    }

    /** Centered brand at [top], used by [ArtTemplate.STACK] right after its route. */
    private fun brandCentered(top: Float, logoAspectRatio: Float?): ArtBrandLayout {
        val height = ArtLayoutSpec.BRAND_HEIGHT.toFloat()
        val center = ArtLayoutSpec.DESIGN_WIDTH / 2f
        if (logoAspectRatio != null && logoAspectRatio > 0f) {
            val width = height * logoAspectRatio
            val bounds = ArtRect(center - width / 2f, top, center + width / 2f, top + height)
            return ArtBrandLayout(bounds, text = null, logoBounds = bounds)
        }
        val wordmark = measured("MEUCOACH", ArtLayoutSpec.BRAND_TEXT_SIZE.toFloat(), bold = true)
            .layout(center, top + BRAND_TEXT_BASELINE, ArtTextAlign.CENTER)
        val width = maxOf(wordmark.bounds.width, 1f)
        val bounds = ArtRect(center - width / 2f, top, center + width / 2f, top + height)
        return ArtBrandLayout(bounds, text = wordmark, logoBounds = null)
    }

    private fun scrims(
        background: ArtBackgroundMode,
        scrim: ArtScrimMode,
        brand: ArtBrandLayout,
        distance: ArtDistanceLayout,
        paceTime: ArtPaceTimeLayout,
        extras: ArtExtrasLayout?,
    ): List<ArtRect> {
        if (background != ArtBackgroundMode.PHOTO || scrim == ArtScrimMode.OFF) return emptyList()
        return buildList {
            add(brand.bounds.expanded(ArtScrim.PADDING))
            add(distance.bounds.expanded(ArtScrim.PADDING))
            add(paceTime.bounds.expanded(ArtScrim.PADDING))
            extras?.let { add(it.bounds.expanded(ArtScrim.PADDING)) }
        }
    }

    private fun measured(text: String, size: Float, bold: Boolean): MeasuredText {
        val paint = paint(size, bold)
        val metrics = paint.fontMetrics
        return MeasuredText(
            text = text,
            width = paint.measureText(text),
            ascent = metrics.ascent,
            descent = metrics.descent,
            size = size,
            bold = bold,
        )
    }

    private fun fitted(text: String, preferred: Float, bold: Boolean, maxWidth: Float): MeasuredText {
        val paint = paint(preferred, bold)
        paint.textSize = fittedTextSize(paint, text, maxWidth, preferred)
        val metrics = paint.fontMetrics
        return MeasuredText(
            text = text,
            width = paint.measureText(text),
            ascent = metrics.ascent,
            descent = metrics.descent,
            size = paint.textSize,
            bold = bold,
        )
    }

    private fun fontDescent(size: Float, bold: Boolean): Float = paint(size, bold).fontMetrics.descent

    private fun paint(size: Float, bold: Boolean): Paint = storyTextPaint(0xFFFFFFFF.toInt(), size, typeface, bold)

    private data class MeasuredText(
        val text: String,
        val width: Float,
        val ascent: Float,
        val descent: Float,
        val size: Float,
        val bold: Boolean,
        val weight: Int? = null,
        val letterSpacingEm: Float = 0f,
        val inkTop: Float = ascent,
        val inkBottom: Float = descent,
    ) {
        fun layout(x: Float, baseline: Float, align: ArtTextAlign): ArtTextLayout {
            val left = when (align) {
                ArtTextAlign.LEFT -> x
                ArtTextAlign.CENTER -> x - width / 2f
                ArtTextAlign.RIGHT -> x - width
            }
            return ArtTextLayout(
                text = text,
                x = x,
                baseline = baseline,
                size = size,
                align = align,
                bold = bold,
                bounds = ArtRect(left, baseline + ascent, left + width, baseline + descent),
                weight = weight,
                letterSpacingEm = letterSpacingEm,
            )
        }
    }

    private data class GroupMetrics(
        val height: Float,
        val bottomFromBaseline: Float,
        val extrasBaseline: Float,
        val labelAscent: Float,
    )

    private fun ArtDistanceLayout.shiftedBy(
        offset: ArtOffset,
        width: Float,
        height: Float,
        region: ArtRect,
    ): ArtDistanceLayout {
        val (dx, dy) = clampShift(bounds, region, offset.dx * width, offset.dy * height)
        return shifted(dx, dy)
    }

    private fun ArtBrandLayout.shiftedBy(
        offset: ArtOffset,
        width: Float,
        height: Float,
        region: ArtRect,
    ): ArtBrandLayout {
        val (dx, dy) = clampShift(bounds, region, offset.dx * width, offset.dy * height)
        return copy(
            bounds = bounds.shifted(dx, dy),
            text = text?.shifted(dx, dy),
            logoBounds = logoBounds?.shifted(dx, dy),
            device = device?.shifted(dx, dy),
        )
    }

    private fun ArtPaceTimeLayout.shiftedBy(
        offset: ArtOffset,
        width: Float,
        height: Float,
        region: ArtRect,
    ): ArtPaceTimeLayout {
        val (dx, dy) = clampShift(bounds, region, offset.dx * width, offset.dy * height)
        return shifted(dx, dy)
    }

    private fun ArtExtrasLayout.shiftedBy(
        offset: ArtOffset,
        width: Float,
        height: Float,
        region: ArtRect,
    ): ArtExtrasLayout {
        val (dx, dy) = clampShift(bounds, region, offset.dx * width, offset.dy * height)
        return shifted(dx, dy)
    }

    private fun ArtRouteLayout.shiftedBy(
        offset: ArtOffset,
        width: Float,
        height: Float,
        region: ArtRect,
    ): ArtRouteLayout {
        val side = square.width
        val minLeft = region.left
        val maxLeft = region.right - side
        val minTop = region.top
        val maxTop = region.bottom - side
        val left = if (minLeft <= maxLeft) {
            (square.left + offset.dx * width).coerceIn(minLeft, maxLeft)
        } else {
            region.centerX - side / 2f
        }
        val top = if (minTop <= maxTop) {
            (square.top + offset.dy * height).coerceIn(minTop, maxTop)
        } else {
            region.top + (region.height - side) / 2f
        }
        val shifted = ArtRect(left, top, left + side, top + side)
        return ArtRouteLayout(shifted, shifted.inset(ArtLayoutSpec.ROUTE_INSET.toFloat()))
    }

    private fun clampShift(bounds: ArtRect, region: ArtRect, dx: Float, dy: Float): Pair<Float, Float> {
        val minDx = region.left - bounds.left
        val maxDx = region.right - bounds.right
        val minDy = region.top - bounds.top
        val maxDy = region.bottom - bounds.bottom
        val effectiveDx = if (minDx <= maxDx) dx.coerceIn(minDx, maxDx) else region.centerX - bounds.centerX
        val effectiveDy = if (minDy <= maxDy) {
            dy.coerceIn(minDy, maxDy)
        } else {
            (region.top + region.bottom) / 2f - (bounds.top + bounds.bottom) / 2f
        }
        return effectiveDx to effectiveDy
    }

    private companion object {
        const val LABEL_BASELINE = 307f
        const val SQUARE_LABEL_BASELINE = 265f
        const val DISTANCE_LINE_GAP = 18f
        const val UNIT_SIZE = 48f
        const val UNIT_GAP = 14f
        const val PACE_VALUE_OFFSET = 46f
        const val TIME_LABEL_OFFSET = 98f
        const val TIME_VALUE_OFFSET = 144f
        const val EXTRAS_GAP = 65f
        const val ROUTE_TOP_GAP = 70f
        const val BRAND_TEXT_BASELINE = 36f
        const val MIN_TEXT_SIZE = 8f
    }
}
