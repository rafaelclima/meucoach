package com.meucoach.app.story

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import com.meucoach.core.domain.story.ArtFormat
import com.meucoach.core.domain.story.ArtLayoutSpec

/**
 * Poster template layout (ADR 0110): full-bleed editorial composition with a
 * huge centered distance, two labeled columns (time left, pace right),
 * optional extras, a square route in the free band and a footer brand/device
 * anchored to the safe bottom. Kept outside [ArtLayoutEngine] so the shared
 * engine stays within its class-size budget while preview, export, clamp and
 * photo story share the same measurements.
 */
internal object PosterArtLayout {
    private const val SEMI_BOLD_WEIGHT = 600
    private const val WORDMARK = "MEUCOACH"
    private const val MIN_TEXT_SIZE = 8f

    fun layout(
        format: ArtFormat,
        text: ArtLayoutText,
        safe: ArtRect,
        textScale: Float,
        logoAspectRatio: Float?,
        typeface: Typeface,
    ): PlacedBlocks {
        val formatScale = formatScale(format)
        val scale = formatScale * textScale
        val centerX = safe.centerX
        val contentLeft = safe.left + ArtLayoutSpec.POSTER_SIDE_MARGIN
        val contentRight = safe.right - ArtLayoutSpec.POSTER_SIDE_MARGIN
        val contentWidth = (contentRight - contentLeft).coerceAtLeast(MIN_TEXT_SIZE)
        val brand = brand(safe, formatScale, logoAspectRatio, deviceNameOrNull(text.deviceName), typeface)

        val distance = distanceBlock(text, safe, scale, contentWidth, centerX, typeface)
        val frame = PosterFrame(safe, scale, contentLeft, contentRight, contentWidth)
        val paceTime = paceTimeBlock(
            text = text,
            frame = frame,
            anchorBaseline = distance.layout.number.baseline,
            anchorInkBottom = distance.numberInkBottom,
            typeface = typeface,
        )
        val extras = extras(text.extras, scale, contentWidth, centerX, paceTime.bounds.bottom, typeface)
        val freeTop = if (extras != null) {
            extras.bounds.bottom + ArtLayoutSpec.POSTER_ROUTE_GAP * scale
        } else {
            paceTime.bounds.bottom
        }
        val route = route(
            safe = safe,
            top = freeTop,
            bottom = brand.bounds.top,
            centerVertically = true,
            maxSide = ArtLayoutSpec.POSTER_ROUTE_MAX_SIDE * formatScale,
        )
        return PlacedBlocks(distance.layout, paceTime, extras, route, brand)
    }

    private fun distanceBlock(
        text: ArtLayoutText,
        safe: ArtRect,
        scale: Float,
        contentWidth: Float,
        centerX: Float,
        typeface: Typeface,
    ): PosterDistance {
        val distanceLabel = styledFitted(
            text = text.distanceLabel,
            preferred = ArtLayoutSpec.POSTER_LABEL_SIZE * scale,
            weight = ArtLayoutSpec.POSTER_LABEL_WEIGHT,
            letterSpacingEm = ArtLayoutSpec.POSTER_LABEL_TRACKING_EM,
            maxWidth = contentWidth,
            typeface = typeface,
        )
        val distanceLabelBaseline = safe.top - distanceLabel.ascent
        val distanceLabelLayout = distanceLabel.layout(centerX, distanceLabelBaseline, ArtTextAlign.CENTER)

        val unitText = distanceUnit(text)
        val unitSize = ArtLayoutSpec.POSTER_UNIT_SIZE * scale
        val unitGap = ArtLayoutSpec.POSTER_UNIT_GAP * scale
        val unit = unitText?.let {
            styled(it, unitSize, ArtLayoutSpec.POSTER_UNIT_WEIGHT, 0f, typeface)
        }
        val reservedUnit = unit?.let { it.width + unitGap } ?: 0f
        val number = styledFitted(
            text = distanceNumberText(text),
            preferred = ArtLayoutSpec.POSTER_DISTANCE_SIZE * scale,
            weight = ArtLayoutSpec.POSTER_DISTANCE_WEIGHT,
            letterSpacingEm = ArtLayoutSpec.POSTER_DISTANCE_TRACKING_EM,
            maxWidth = (contentWidth - reservedUnit).coerceAtLeast(MIN_TEXT_SIZE),
            typeface = typeface,
        )
        val numberBaseline = distanceLabelBaseline + distanceLabel.inkBottom +
            ArtLayoutSpec.POSTER_DISTANCE_LABEL_GAP * scale - number.inkTop
        val groupLeft = centerX - (number.width + reservedUnit) / 2f
        val numberLayout = number.layout(groupLeft, numberBaseline, ArtTextAlign.LEFT)
        val unitLayout = unit?.layout(
            x = groupLeft + number.width + unitGap,
            baseline = numberBaseline,
            align = ArtTextAlign.LEFT,
        )
        var bounds = distanceLabelLayout.bounds.union(numberLayout.bounds)
        if (unitLayout != null) bounds = bounds.union(unitLayout.bounds)
        return PosterDistance(
            layout = ArtDistanceLayout(distanceLabelLayout, numberLayout, unitLayout, bounds),
            numberInkBottom = number.inkBottom,
        )
    }

    private fun paceTimeBlock(
        text: ArtLayoutText,
        frame: PosterFrame,
        anchorBaseline: Float,
        anchorInkBottom: Float,
        typeface: Typeface,
    ): ArtPaceTimeLayout {
        val scale = frame.scale
        val safe = frame.safe
        val contentLeft = frame.contentLeft
        val contentRight = frame.contentRight
        val columnGap = ArtLayoutSpec.POSTER_COLUMN_GAP * scale
        val maxColumnWidth = ((frame.contentWidth - columnGap) / 2f).coerceAtLeast(MIN_TEXT_SIZE)
        val valueSize = ArtLayoutSpec.POSTER_VALUE_SIZE * scale
        val timeValue = styledFitted(
            text = text.timeValue,
            preferred = valueSize,
            weight = ArtLayoutSpec.POSTER_VALUE_WEIGHT,
            letterSpacingEm = 0f,
            maxWidth = maxColumnWidth,
            typeface = typeface,
        )
        val paceValue = styledFitted(
            text = text.paceValue,
            preferred = valueSize,
            weight = ArtLayoutSpec.POSTER_VALUE_WEIGHT,
            letterSpacingEm = 0f,
            maxWidth = maxColumnWidth,
            typeface = typeface,
        )
        val timeCenterX = contentLeft + timeValue.width / 2f
        val paceCenterX = contentRight - paceValue.width / 2f
        val columnLabelCap = capHeight(
            size = ArtLayoutSpec.POSTER_LABEL_SIZE * scale,
            weight = ArtLayoutSpec.POSTER_LABEL_WEIGHT,
            letterSpacingEm = ArtLayoutSpec.POSTER_LABEL_TRACKING_EM,
            typeface = typeface,
        )
        val columnLabelBaseline = anchorBaseline + anchorInkBottom +
            ArtLayoutSpec.POSTER_DISTANCE_BLOCK_GAP * scale + columnLabelCap
        val timeLabel = styledFitted(
            text = text.timeLabel,
            preferred = ArtLayoutSpec.POSTER_LABEL_SIZE * scale,
            weight = ArtLayoutSpec.POSTER_LABEL_WEIGHT,
            letterSpacingEm = ArtLayoutSpec.POSTER_LABEL_TRACKING_EM,
            maxWidth = labelWidthLimit(timeCenterX, safe),
            typeface = typeface,
        )
        val paceLabel = styledFitted(
            text = text.paceLabel,
            preferred = ArtLayoutSpec.POSTER_LABEL_SIZE * scale,
            weight = ArtLayoutSpec.POSTER_LABEL_WEIGHT,
            letterSpacingEm = ArtLayoutSpec.POSTER_LABEL_TRACKING_EM,
            maxWidth = labelWidthLimit(paceCenterX, safe),
            typeface = typeface,
        )
        val timeLabelLayout = timeLabel.layout(
            x = labelCenter(timeCenterX, timeLabel.width, safe),
            baseline = columnLabelBaseline,
            align = ArtTextAlign.CENTER,
        )
        val paceLabelLayout = paceLabel.layout(
            x = labelCenter(paceCenterX, paceLabel.width, safe),
            baseline = columnLabelBaseline,
            align = ArtTextAlign.CENTER,
        )
        val valueCap = capHeight(valueSize, ArtLayoutSpec.POSTER_VALUE_WEIGHT, 0f, typeface)
        val valueBaseline = columnLabelBaseline + ArtLayoutSpec.POSTER_COLUMN_LABEL_GAP * scale + valueCap
        val timeValueLayout = timeValue.layout(contentLeft, valueBaseline, ArtTextAlign.LEFT)
        val paceValueLayout = paceValue.layout(contentRight, valueBaseline, ArtTextAlign.RIGHT)
        val bounds = timeLabelLayout.bounds
            .union(paceLabelLayout.bounds)
            .union(timeValueLayout.bounds)
            .union(paceValueLayout.bounds)
        return ArtPaceTimeLayout(
            paceLabel = paceLabelLayout,
            paceValue = paceValueLayout,
            timeLabel = timeLabelLayout,
            timeValue = timeValueLayout,
            bounds = bounds,
        )
    }

    private fun extras(
        text: String?,
        scale: Float,
        contentWidth: Float,
        centerX: Float,
        paceTimeBottom: Float,
        typeface: Typeface,
    ): ArtExtrasLayout? = text?.takeIf { it.isNotBlank() }?.let { value ->
        val line = styledFitted(
            text = value,
            preferred = ArtLayoutSpec.POSTER_EXTRAS_SIZE * scale,
            weight = ArtLayoutSpec.POSTER_EXTRAS_WEIGHT,
            letterSpacingEm = 0f,
            maxWidth = contentWidth,
            typeface = typeface,
        )
        val baseline = paceTimeBottom + ArtLayoutSpec.POSTER_EXTRAS_GAP * scale - line.ascent
        val layout = line.layout(centerX, baseline, ArtTextAlign.CENTER)
        ArtExtrasLayout(layout, layout.bounds)
    }

    private fun brand(
        safe: ArtRect,
        formatScale: Float,
        logoAspectRatio: Float?,
        deviceName: String?,
        typeface: Typeface,
    ): ArtBrandLayout {
        val centerX = safe.centerX
        val brandHeight = ArtLayoutSpec.POSTER_BRAND_HEIGHT * formatScale
        val contentWidth = (safe.width - 2f * ArtLayoutSpec.POSTER_SIDE_MARGIN).coerceAtLeast(MIN_TEXT_SIZE)
        var device: ArtDeviceLayout? = null
        val logoTop: Float
        if (deviceName != null) {
            val iconSize = ArtLayoutSpec.POSTER_DEVICE_ICON_SIZE * formatScale
            val iconGap = ArtLayoutSpec.POSTER_DEVICE_ICON_GAP * formatScale
            val maxTextWidth = (contentWidth - iconSize - iconGap).coerceAtLeast(MIN_TEXT_SIZE)
            val deviceText = styledFitted(
                text = deviceName,
                preferred = ArtLayoutSpec.POSTER_DEVICE_TEXT_SIZE * formatScale,
                weight = ArtLayoutSpec.POSTER_DEVICE_TEXT_WEIGHT,
                letterSpacingEm = 0f,
                maxWidth = maxTextWidth,
                typeface = typeface,
            )
            val groupWidth = iconSize + iconGap + deviceText.width
            val groupLeft = centerX - groupWidth / 2f
            val textBaseline = safe.bottom - deviceText.descent
            val textLayout = deviceText.layout(groupLeft + iconSize + iconGap, textBaseline, ArtTextAlign.LEFT)
            val textBounds = textLayout.bounds
            val iconCenterY = (textBounds.top + textBounds.bottom) / 2f
            val iconBounds = ArtRect(
                left = groupLeft,
                top = iconCenterY - iconSize / 2f,
                right = groupLeft + iconSize,
                bottom = iconCenterY + iconSize / 2f,
            )
            val deviceBounds = iconBounds.union(textBounds)
            device = ArtDeviceLayout(deviceBounds, iconBounds, textLayout)
            logoTop = deviceBounds.top - ArtLayoutSpec.POSTER_DEVICE_GAP * formatScale - brandHeight
        } else {
            logoTop = safe.bottom - brandHeight
        }

        val brandSlot: ArtRect
        val wordmark: ArtTextLayout?
        if (logoAspectRatio != null && logoAspectRatio > 0f) {
            val width = brandHeight * logoAspectRatio
            brandSlot = ArtRect(centerX - width / 2f, logoTop, centerX + width / 2f, logoTop + brandHeight)
            wordmark = null
        } else {
            val measured = styledFitted(
                text = WORDMARK,
                preferred = ArtLayoutSpec.POSTER_BRAND_WORDMARK_SIZE * formatScale,
                weight = ArtLayoutSpec.POSTER_BRAND_WORDMARK_WEIGHT,
                letterSpacingEm = 0f,
                maxWidth = contentWidth,
                typeface = typeface,
            )
            val lineHeight = measured.descent - measured.ascent
            val baseline = logoTop + (brandHeight - lineHeight) / 2f - measured.ascent
            val layout = measured.layout(centerX, baseline, ArtTextAlign.CENTER)
            val width = maxOf(layout.bounds.width, 1f)
            brandSlot = ArtRect(centerX - width / 2f, logoTop, centerX + width / 2f, logoTop + brandHeight)
            wordmark = layout
        }
        val bounds = device?.let { brandSlot.union(it.bounds) } ?: brandSlot
        val logoBounds = if (wordmark == null) brandSlot else null
        return ArtBrandLayout(bounds = bounds, text = wordmark, logoBounds = logoBounds, device = device)
    }

    private fun formatScale(format: ArtFormat): Float = when (format) {
        ArtFormat.PORTRAIT_9_16 -> ArtLayoutSpec.POSTER_FORMAT_SCALE_9_16
        ArtFormat.PORTRAIT_4_5 -> ArtLayoutSpec.POSTER_FORMAT_SCALE_4_5
        ArtFormat.SQUARE -> ArtLayoutSpec.POSTER_FORMAT_SCALE_SQUARE
    }

    private fun labelWidthLimit(centerX: Float, safe: ArtRect): Float =
        (2f * minOf(centerX - safe.left, safe.right - centerX)).coerceAtLeast(MIN_TEXT_SIZE)

    private fun labelCenter(centerX: Float, width: Float, safe: ArtRect): Float {
        val half = width / 2f
        val minLeft = safe.left + half
        val maxLeft = safe.right - half
        return if (minLeft <= maxLeft) centerX.coerceIn(minLeft, maxLeft) else safe.centerX
    }

    private fun route(
        safe: ArtRect,
        top: Float,
        bottom: Float,
        centerVertically: Boolean,
        maxSide: Float,
    ): ArtRouteLayout {
        val available = (bottom - top).coerceAtLeast(0f)
        val side = minOf(safe.width, available, maxSide)
        val left = safe.centerX - side / 2f
        val areaTop = if (centerVertically) top + (available - side) / 2f else top
        val square = ArtRect(left, areaTop, left + side, areaTop + side)
        return ArtRouteLayout(square, square.inset(minOf(ArtLayoutSpec.ROUTE_INSET.toFloat(), side / 2f)))
    }

    private fun distanceNumberText(text: ArtLayoutText): String =
        text.distanceValue.substringBeforeLast(" ").ifBlank { text.distanceValue }

    private fun distanceUnit(text: ArtLayoutText): String? {
        val number = distanceNumberText(text)
        return text.distanceValue.substringAfterLast(" ", "")
            .takeIf { it.isNotBlank() && number != text.distanceValue }
    }

    private fun styled(
        text: String,
        size: Float,
        weight: Int,
        letterSpacingEm: Float,
        typeface: Typeface,
    ): MeasuredText {
        val paint = styledPaint(size, weight, letterSpacingEm, typeface)
        return styledMeasured(text, paint, weight, letterSpacingEm)
    }

    private fun styledFitted(
        text: String,
        preferred: Float,
        weight: Int,
        letterSpacingEm: Float,
        maxWidth: Float,
        typeface: Typeface,
    ): MeasuredText {
        val paint = styledPaint(preferred, weight, letterSpacingEm, typeface)
        paint.textSize = fittedTextSize(paint, text, maxWidth, preferred)
        return styledMeasured(text, paint, weight, letterSpacingEm)
    }

    private fun styledMeasured(text: String, paint: Paint, weight: Int, letterSpacingEm: Float): MeasuredText {
        val metrics = paint.fontMetrics
        val ink = Rect()
        paint.getTextBounds(text, 0, text.length, ink)
        return MeasuredText(
            text = text,
            width = paint.measureText(text),
            ascent = metrics.ascent,
            descent = metrics.descent,
            size = paint.textSize,
            weight = weight,
            letterSpacingEm = letterSpacingEm,
            inkTop = ink.top.toFloat(),
            inkBottom = ink.bottom.toFloat(),
        )
    }

    private fun styledPaint(size: Float, weight: Int, letterSpacingEm: Float, typeface: Typeface): Paint = artTextPaint(
        color = 0xFFFFFFFF.toInt(),
        size = size,
        typeface = typeface,
        bold = weight >= SEMI_BOLD_WEIGHT,
        weight = weight,
        letterSpacingEm = letterSpacingEm,
    )

    private fun capHeight(size: Float, weight: Int, letterSpacingEm: Float, typeface: Typeface): Float {
        val paint = styledPaint(size, weight, letterSpacingEm, typeface)
        val bounds = Rect()
        paint.getTextBounds("H", 0, 1, bounds)
        return (-bounds.top).toFloat().coerceAtLeast(1f)
    }

    private data class PosterFrame(
        val safe: ArtRect,
        val scale: Float,
        val contentLeft: Float,
        val contentRight: Float,
        val contentWidth: Float,
    )

    private data class PosterDistance(val layout: ArtDistanceLayout, val numberInkBottom: Float)

    private data class MeasuredText(
        val text: String,
        val width: Float,
        val ascent: Float,
        val descent: Float,
        val size: Float,
        val weight: Int,
        val letterSpacingEm: Float,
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
                bold = weight >= SEMI_BOLD_WEIGHT,
                bounds = ArtRect(left, baseline + ascent, left + width, baseline + descent),
                weight = weight,
                letterSpacingEm = letterSpacingEm,
            )
        }
    }
}
