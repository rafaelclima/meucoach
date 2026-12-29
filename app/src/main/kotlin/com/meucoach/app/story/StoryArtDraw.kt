package com.meucoach.app.story

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.graphics.PathParser

/**
 * Static drawing shared by the transparent/photo art card and the foto viva
 * video: photo cover, scrims, brand and metric texts. The foto viva final
 * frame must equal today's art, so both renderers paint through these
 * helpers instead of copying the code.
 */
internal fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha shl 24)

internal fun ArtRect.toRectF(scale: Float): RectF = RectF(
    left * scale,
    top * scale,
    right * scale,
    bottom * scale,
)

internal fun Canvas.drawArtPhoto(bitmap: Bitmap, width: Float, height: Float) {
    val cover = maxOf(width / bitmap.width, height / bitmap.height)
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
    drawBitmap(bitmap, source, destination, Paint(Paint.FILTER_BITMAP_FLAG))
}

internal fun Canvas.drawArtScrim(scrim: ArtRect, scale: Float) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ArtScrim.argb }
    val radius = ArtScrim.RADIUS * scale
    drawRoundRect(scrim.toRectF(scale), radius, radius, paint)
}

/**
 * Builds the paint for one measured art text run. Legacy layouts pass no
 * explicit weight and keep the shared `storyTextPaint` behavior; poster runs
 * carry their weight and tracking so measurement and drawing match.
 */
internal fun artTextPaint(
    color: Int,
    size: Float,
    typeface: Typeface,
    bold: Boolean = false,
    weight: Int? = null,
    letterSpacingEm: Float = 0f,
): Paint {
    if (weight == null) {
        return storyTextPaint(color, size, typeface, bold).apply {
            if (letterSpacingEm != 0f) letterSpacing = letterSpacingEm
        }
    }
    return Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        this.typeface = Typeface.create(typeface, weight, false)
        fontFeatureSettings = "tnum"
        letterSpacing = letterSpacingEm
    }
}

internal fun Canvas.drawArtText(layout: ArtTextLayout, color: Int, scale: Float, typeface: Typeface) {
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
    drawText(layout.text, layout.x * scale, layout.baseline * scale, paint)
}

internal fun Canvas.drawArtBrand(
    brand: ArtBrandLayout,
    logo: Bitmap?,
    textColor: Int,
    scale: Float,
    typeface: Typeface,
) {
    val logoBounds = brand.logoBounds
    if (logo != null && logoBounds != null) {
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = android.graphics.PorterDuffColorFilter(
                textColor,
                android.graphics.PorterDuff.Mode.SRC_IN,
            )
        }
        drawBitmap(logo, null, logoBounds.toRectF(scale), paint)
    } else {
        brand.text?.let { drawArtText(it, textColor, scale, typeface) }
    }
}

/** Draws the optional device line (watch icon + name) in the recipe text color. */
internal fun Canvas.drawArtDevice(device: ArtDeviceLayout, textColor: Int, scale: Float, typeface: Typeface) {
    val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textColor
        style = Paint.Style.FILL
    }
    drawWatchIcon(device.iconBounds.toRectF(scale), iconPaint)
    drawArtText(device.text, textColor, scale, typeface)
}

/** Draws the generic Material watch icon into [bounds] with the given fill paint. */
internal fun Canvas.drawWatchIcon(bounds: android.graphics.RectF, paint: Paint) {
    if (bounds.width() <= 0f || bounds.height() <= 0f) return
    val path = PathParser.createPathFromPathData(WATCH_ICON_PATH_DATA).apply {
        fillType = android.graphics.Path.FillType.EVEN_ODD
    }
    save()
    translate(bounds.left, bounds.top)
    scale(bounds.width() / WATCH_ICON_VIEWPORT, bounds.height() / WATCH_ICON_VIEWPORT)
    drawPath(path, paint)
    restore()
}

/** Material Symbols `directions_run` (Apache 2.0) path, shared with the icon fallback. */
internal const val SPORT_ICON_PATH_DATA =
    "M13.49 5.48c1.1 0 2-.9 2-2s-.9-2-2-2-2 .9-2 2 .9 2 2 2zm-3.6 13.9l1-4.4 " +
        "2.1 2v6h2v-7.5l-2.1-2 .6-3c1.3 1.5 3.3 2.5 5.5 2.5v-2c-1.9 0-3.5-1-4.3-2.4l-1-1.6c-.4-.6-1-1-" +
        "1.7-1-.3 0-.5.1-.8.1l-5.2 2.2v4.7h2v-3.4l1.8-.7-1.6 8.1-4.9-1-.4 2 7 1.4z"

/** Material Symbols `watch` (Apache 2.0), 24 dp viewport. */
private const val WATCH_ICON_VIEWPORT = 24f
private const val WATCH_ICON_PATH_DATA =
    "M20 12c0-2.54-1.19-4.81-3.04-6.27L16 0H8l-.95 5.73C5.19 7.19 4 9.45 4 12s1.19 4.81 3.05 " +
        "6.27L8 24h8l.96-5.73C18.81 16.81 20 14.54 20 12zM6 12c0-3.31 2.69-6 6-6s6 2.69 6 6-2.69 " +
        "6-6 6-6-2.69-6-6z"

internal fun sportIconPath(): android.graphics.Path = PathParser.createPathFromPathData(SPORT_ICON_PATH_DATA)
