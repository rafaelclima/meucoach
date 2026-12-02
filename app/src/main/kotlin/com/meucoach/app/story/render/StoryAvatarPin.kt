package com.meucoach.app.story.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

/**
 * Profile photo as the moving runner pin, shared by the map video and the
 * foto viva. A circular badge with an accent ring and a small pointer keeps
 * the runner visible at 1080×1920; the size stays in screen space via [scale].
 * Without a photo the pin falls back to a glow dot at the route head.
 */
internal fun Canvas.drawAvatarPin(avatar: Bitmap?, x: Float, y: Float, scale: Float, accent: Int, casing: Int) {
    if (avatar == null) {
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            alpha = 60
        }
        drawCircle(x, y, 24f * scale, glow)
        drawCircle(
            x,
            y,
            9f * scale,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent
                alpha = 255
            },
        )
        return
    }
    val radius = 38f * scale
    val centerY = y - radius - 9f * scale

    val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
        alpha = 55
    }
    drawCircle(x, centerY, radius + 14f * scale, glow)

    val pointer = Path().apply {
        moveTo(x - 9f * scale, centerY + radius - 2f * scale)
        lineTo(x + 9f * scale, centerY + radius - 2f * scale)
        lineTo(x, y)
        close()
    }
    drawPath(
        pointer,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = casing
            alpha = 225
        },
    )
    drawCircle(
        x,
        centerY,
        radius + 5f * scale,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent },
    )

    save()
    clipPath(
        Path().apply { addCircle(x, centerY, radius, Path.Direction.CW) },
    )
    drawBitmap(
        avatar,
        null,
        RectF(x - radius, centerY - radius, x + radius, centerY + radius),
        Paint(Paint.FILTER_BITMAP_FLAG),
    )
    restore()
}
