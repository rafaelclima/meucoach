package com.meucoach.app.story

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.view.View

/**
 * Lightweight on-screen route for the replay renderer. The map itself is a
 * TextureView; this view sits above it and draws the same projected route the
 * encoder will compose, so the user sees the path while the video renders.
 * The final HUD/cards stay exclusive to the exported frames.
 */
internal class StoryReplayRouteView(context: Context, private val palette: StoryPalette) : View(context) {
    private var points: List<PointF> = emptyList()
    private var breaks: BooleanArray = BooleanArray(0)
    private var marker: PointF? = null
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = palette.accent
    }
    private val casing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = palette.mapCasing
        alpha = 200
    }
    private val pin = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accent }

    fun update(points: List<PointF>, breaks: BooleanArray, marker: PointF?) {
        this.points = points
        this.breaks = breaks
        this.marker = marker
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (points.size < 2) return
        val scale = width / 1080f
        if (width <= 0 || height <= 0) return
        val path = Path()
        points.forEachIndexed { index, point ->
            val x = point.x * width / 1080f
            val y = point.y * height / 1920f
            if (index == 0 || (index < breaks.size && breaks[index])) {
                path.moveTo(x, y)
            } else {
                path.lineTo(x, y)
            }
        }
        casing.strokeWidth = 19f * scale
        line.strokeWidth = 10f * scale
        canvas.drawPath(path, casing)
        canvas.drawPath(path, line)
        marker?.let {
            canvas.drawCircle(it.x * width / 1080f, it.y * height / 1920f, 7f * scale, pin)
        }
    }
}
