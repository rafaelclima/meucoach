package com.meucoach.app.story.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.meucoach.app.story.render.StoryRunnerAvatar.drawRunner
import com.meucoach.app.story.render.StoryRunnerAvatar.phaseRad
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.within
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StoryRunnerAvatarTest {
    private val style = StoryRunnerAvatar.RunnerStyle(
        accent = Color.YELLOW,
        casing = Color.BLACK,
        limb = Color.WHITE,
    )

    @Test
    fun `phase starts at zero and advances one cycle per stride`() {
        assertThat(phaseRad(0f)).isCloseTo(0f, within(0.001f))
        val period = 1f / StoryRunnerAvatar.STRIDE_HZ
        assertThat(phaseRad(period)).isCloseTo((Math.PI * 2).toFloat(), within(0.01f))
        assertThat(phaseRad(1f)).isGreaterThan(phaseRad(0.5f))
    }

    @Test
    fun `runner draws an opaque marker at the feet`() {
        val bitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.TRANSPARENT)
            with(StoryRunnerAvatar) {
                canvas.drawRunner(
                    x = 200f,
                    y = 300f,
                    scale = 1f,
                    timeSec = 0.35f,
                    avatar = null,
                    style = style,
                )
            }
            assertThat(bitmap.getPixel(200, 240)).isNotEqualTo(Color.TRANSPARENT)
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun `runner pose changes over time`() {
        fun snapshot(timeSec: Float): Int {
            val bitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(bitmap)
                with(StoryRunnerAvatar) {
                    canvas.drawRunner(
                        x = 200f,
                        y = 300f,
                        scale = 1f,
                        timeSec = timeSec,
                        avatar = null,
                        style = style,
                    )
                }
                // Right-foot strike zone: empty at phase 0, covered a
                // quarter period later when the stride is fully extended.
                return bitmap.getPixel(213, 296)
            } finally {
                bitmap.recycle()
            }
        }
        val quarterPeriod = 0.25f / StoryRunnerAvatar.STRIDE_HZ
        assertThat(snapshot(0f)).isNotEqualTo(snapshot(quarterPeriod))
    }

    @Test
    fun `runner with photo head does not crash`() {
        val photo = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
        photo.eraseColor(Color.CYAN)
        val bitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            with(StoryRunnerAvatar) {
                canvas.drawRunner(
                    x = 200f,
                    y = 300f,
                    scale = 1f,
                    timeSec = 1f,
                    avatar = photo,
                    style = style,
                )
            }
            assertThat(bitmap.getPixel(200, 220)).isNotEqualTo(Color.TRANSPARENT)
        } finally {
            bitmap.recycle()
            photo.recycle()
        }
    }
}
