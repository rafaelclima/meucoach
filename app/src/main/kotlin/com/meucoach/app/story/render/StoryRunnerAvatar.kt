package com.meucoach.app.story.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Procedural runner marker for the story video, in the spirit of the
 * runcut-style replay: a small athlete seen from behind, running in place on
 * the route head with a ground shadow, stride swing and vertical bob.
 *
 * Decorative on purpose (social export only): the stride rate is fixed and
 * never presented as the athlete's real cadence. Phase is a pure function of
 * [timeSec] so previews, workers and the live chase render the same pose.
 */
object StoryRunnerAvatar {
    /** Fixed stride rate: 1.4 Hz reads as ~168 steps/min, a relaxed run. */
    const val STRIDE_HZ = 1.4f

    private const val TWO_PI = Math.PI.toFloat() * 2f

    /** Paint colors of the marker, resolved from the story palette by the caller. */
    data class RunnerStyle(val accent: Int, val casing: Int, val limb: Int)

    /** Deterministic run-cycle phase for [timeSec], in radians. */
    fun phaseRad(timeSec: Float): Float = timeSec * STRIDE_HZ * TWO_PI

    /**
     * Draws the runner with the feet at ([x], [y]).
     *
     * When [avatar] is present it becomes the head (profile photo as the
     * athlete's head); otherwise the head is a plain dot.
     */
    fun Canvas.drawRunner(
        x: Float,
        y: Float,
        scale: Float,
        timeSec: Float,
        avatar: Bitmap?,
        style: RunnerStyle,
    ) {
        val phase = phaseRad(timeSec)
        val swing = sin(phase)
        val lift = abs(cos(phase))
        val bob = -lift * 4f * scale
        val hipY = y - 44f * scale + bob * 0.5f
        val shoulderY = y - 76f * scale + bob

        drawShadow(x, y, scale, lift)
        drawLegs(x, y, hipY, scale, swing, style.limb, style.casing)
        drawTorso(x, hipY, shoulderY, scale, style.accent, style.casing)
        drawArms(x, shoulderY, scale, swing, style.limb, style.casing)
        drawHead(x, shoulderY, scale, bob, avatar, runnerStyle = style)
    }

    private fun Canvas.drawShadow(x: Float, y: Float, scale: Float, lift: Float) {
        val stretch = 1f + lift * 0.12f
        drawOval(
            RectF(
                x - 22f * scale * stretch,
                y - 5f * scale,
                x + 22f * scale * stretch,
                y + 7f * scale,
            ),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF000000.toInt()
                alpha = 90
            },
        )
    }

    private fun Canvas.drawLegs(
        x: Float,
        hipY: Float,
        footY: Float,
        scale: Float,
        swing: Float,
        limb: Int,
        casing: Int,
    ) {
        val stride = swing * 15f * scale
        val lift1 = (0.5f + 0.5f * cos(phaseOf(swing))) * 8f * scale
        val lift2 = (0.5f - 0.5f * cos(phaseOf(swing))) * 8f * scale
        leg(x, hipY, x + stride, footY - lift1, scale, limb, casing)
        leg(x, hipY, x - stride, footY - lift2, scale, limb, casing)
        drawCircle(
            x,
            hipY - 4f * scale,
            11f * scale,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = casing },
        )
    }

    private fun phaseOf(swing: Float): Float = swing * Math.PI.toFloat() / 2f

    private fun Canvas.leg(x1: Float, y1: Float, x2: Float, y2: Float, scale: Float, limb: Int, casing: Int) {
        drawLine(
            x1,
            y1,
            x2,
            y2,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = casing
                strokeWidth = 11f * scale
                strokeCap = Paint.Cap.ROUND
            },
        )
        drawLine(
            x1,
            y1,
            x2,
            y2,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = limb
                strokeWidth = 7f * scale
                strokeCap = Paint.Cap.ROUND
            },
        )
    }

    private fun Canvas.drawTorso(x: Float, hipY: Float, shoulderY: Float, scale: Float, accent: Int, casing: Int) {
        drawLine(
            x,
            hipY,
            x,
            shoulderY,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = casing
                strokeWidth = 21f * scale
                strokeCap = Paint.Cap.ROUND
            },
        )
        drawLine(
            x,
            hipY,
            x,
            shoulderY,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent
                strokeWidth = 15f * scale
                strokeCap = Paint.Cap.ROUND
            },
        )
    }

    private fun Canvas.drawArms(x: Float, shoulderY: Float, scale: Float, swing: Float, limb: Int, casing: Int) {
        val reach = swing * 12f * scale
        arm(x, shoulderY, x - reach, shoulderY + 20f * scale, scale, limb, casing)
        arm(x, shoulderY, x + reach, shoulderY + 20f * scale, scale, limb, casing)
    }

    private fun Canvas.arm(x1: Float, y1: Float, x2: Float, y2: Float, scale: Float, limb: Int, casing: Int) {
        drawLine(
            x1,
            y1,
            x2,
            y2,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = casing
                strokeWidth = 9f * scale
                strokeCap = Paint.Cap.ROUND
            },
        )
        drawLine(
            x1,
            y1,
            x2,
            y2,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = limb
                strokeWidth = 5.5f * scale
                strokeCap = Paint.Cap.ROUND
            },
        )
    }

    private fun Canvas.drawHead(
        x: Float,
        shoulderY: Float,
        scale: Float,
        bob: Float,
        avatar: Bitmap?,
        runnerStyle: RunnerStyle,
    ) {
        val centerY = shoulderY - 15f * scale + bob * 0.5f
        val radius = 12f * scale
        drawCircle(
            x,
            centerY,
            radius + 3f * scale,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = runnerStyle.casing },
        )
        if (avatar == null) {
            drawCircle(
                x,
                centerY,
                radius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = runnerStyle.limb },
            )
            drawArc(
                RectF(x - radius, centerY - radius, x + radius, centerY + radius * 0.4f),
                180f,
                180f,
                false,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = runnerStyle.accent
                    style = Paint.Style.STROKE
                    strokeWidth = 4f * scale
                    strokeCap = Paint.Cap.ROUND
                },
            )
            return
        }
        drawCircle(
            x,
            centerY,
            radius + 1.5f * scale,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = runnerStyle.accent },
        )
        val saved = save()
        try {
            clipPath(
                Path().apply {
                    addCircle(x, centerY, radius, Path.Direction.CW)
                },
            )
            drawBitmap(
                avatar,
                null,
                RectF(x - radius, centerY - radius, x + radius, centerY + radius),
                Paint(Paint.FILTER_BITMAP_FLAG),
            )
        } finally {
            restoreToCount(saved)
        }
    }
}
