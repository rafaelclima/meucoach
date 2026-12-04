package com.meucoach.app.story.render

import android.graphics.PointF
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.within
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StoryRouteSourceTest {
    @Test
    fun `live pixels are scaled into the frame and keep their endpoints`() {
        val source = StoryRouteSource.fromPixels(
            pixels = listOf(PointF(0f, 0f), PointF(540f, 960f), PointF(1080f, 1920f)),
            startPixel = PointF(10f, 20f),
            endPixel = PointF(1000f, 1900f),
            bitmapWidth = 1080,
            bitmapHeight = 1920,
            frameWidth = 540f,
            frameHeight = 960f,
        )

        assertThat(source.size).isEqualTo(3)
        assertThat(source.hasMap).isTrue()
        assertThat(source.start[0]).isCloseTo(5f, within(0.001f))
        assertThat(source.start[1]).isCloseTo(10f, within(0.001f))
        assertThat(source.end[0]).isCloseTo(500f, within(0.001f))
        assertThat(source.end[1]).isCloseTo(950f, within(0.001f))
        assertThat(source.pointAt(1)[0]).isCloseTo(270f, within(0.001f))
        assertThat(source.pointAt(1)[1]).isCloseTo(480f, within(0.001f))
    }

    @Test
    fun `live pixels require at least two points`() {
        assertThatThrownBy {
            StoryRouteSource.fromPixels(
                pixels = listOf(PointF(0f, 0f)),
                startPixel = null,
                endPixel = null,
                bitmapWidth = 1080,
                bitmapHeight = 1920,
                frameWidth = 1080f,
                frameHeight = 1920f,
            )
        }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("dois pontos")
    }

    @Test
    fun `progress interpolation ignores screen-space path length`() {
        // Perspective compresses far vertices: the middle of the run is at
        // x=100 even though the screen-space midpoint is x=500. The avatar
        // must follow geographic progress, not PathMeasure.
        val source = StoryRouteSource.fromPixels(
            pixels = listOf(PointF(0f, 0f), PointF(100f, 0f), PointF(1_000f, 0f)),
            startPixel = null,
            endPixel = null,
            bitmapWidth = 1080,
            bitmapHeight = 1920,
            frameWidth = 1080f,
            frameHeight = 1920f,
            routeProgress = floatArrayOf(0f, 0.5f, 1f),
        )

        assertThat(source.pointAtProgress(0.5f)!![0]).isCloseTo(100f, within(0.001f))
        assertThat(source.pointAtProgress(0.25f)!![0]).isCloseTo(50f, within(0.001f))
        assertThat(source.pointAtProgress(0.75f)!![0]).isCloseTo(550f, within(0.001f))
        assertThat(source.prefixAt(0.5f)!!.marker!![0]).isCloseTo(100f, within(0.001f))
    }

    @Test
    fun `progress interpolation clamps to the route ends`() {
        val source = StoryRouteSource.fromPixels(
            pixels = listOf(PointF(10f, 20f), PointF(30f, 40f)),
            startPixel = null,
            endPixel = null,
            bitmapWidth = 100,
            bitmapHeight = 100,
            frameWidth = 100f,
            frameHeight = 100f,
            routeProgress = floatArrayOf(0f, 1f),
        )

        assertThat(source.pointAtProgress(-1f)!![0]).isCloseTo(10f, within(0.001f))
        assertThat(source.pointAtProgress(2f)!![0]).isCloseTo(30f, within(0.001f))
        assertThat(source.prefixAt(-1f)!!.marker!![0]).isCloseTo(10f, within(0.001f))
        assertThat(source.prefixAt(2f)!!.marker!![0]).isCloseTo(30f, within(0.001f))
    }

    @Test
    fun `hidden stretch is not connected and has no marker`() {
        val source = StoryRouteSource.fromPixels(
            pixels = listOf(PointF(0f, 0f), PointF(100f, 0f), PointF(200f, 0f), PointF(300f, 0f)),
            startPixel = null,
            endPixel = null,
            bitmapWidth = 1080,
            bitmapHeight = 1920,
            frameWidth = 1080f,
            frameHeight = 1920f,
            routeProgress = floatArrayOf(0f, 0.25f, 0.5f, 1f),
            routeBreaks = booleanArrayOf(true, false, true, false),
        )

        assertThat(source.isContourStart(0)).isTrue
        assertThat(source.isContourStart(1)).isFalse
        assertThat(source.isContourStart(2)).isTrue
        assertThat(source.pointAtProgress(0.4f)).isNull()
        assertThat(source.prefixAt(0.4f)!!.marker).isNull()
        assertThat(source.pointAtProgress(0.5f)!![0]).isCloseTo(200f, within(0.001f))
        assertThat(source.prefixAt(0.75f)!!.marker!![0]).isCloseTo(250f, within(0.001f))
    }

    @Test
    fun `break array must match the pixel count`() {
        assertThatThrownBy {
            StoryRouteSource.fromPixels(
                pixels = listOf(PointF(0f, 0f), PointF(10f, 10f)),
                startPixel = null,
                endPixel = null,
                bitmapWidth = 100,
                bitmapHeight = 100,
                frameWidth = 100f,
                frameHeight = 100f,
                routeBreaks = booleanArrayOf(true),
            )
        }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("quebra")
    }

    @Test
    fun `progress array must match the pixel count`() {
        assertThatThrownBy {
            StoryRouteSource.fromPixels(
                pixels = listOf(PointF(0f, 0f), PointF(10f, 10f)),
                startPixel = null,
                endPixel = null,
                bitmapWidth = 100,
                bitmapHeight = 100,
                frameWidth = 100f,
                frameHeight = 100f,
                routeProgress = floatArrayOf(0f),
            )
        }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("progresso")
    }
}
