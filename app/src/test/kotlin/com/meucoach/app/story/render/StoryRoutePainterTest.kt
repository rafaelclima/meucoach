package com.meucoach.app.story.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.PointF
import android.graphics.Typeface
import com.meucoach.app.story.StoryLayout
import com.meucoach.app.story.StoryMotion
import com.meucoach.app.story.StoryPalette
import com.meucoach.app.ui.activitydetail.ActivityDetailTestData
import com.meucoach.core.domain.story.StoryPlanCalculator
import com.meucoach.core.domain.story.StoryRouteStroke
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.within
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A live route's avatar must sit on the projected runner, not at the same
 * fraction of the screen-space path. Perspective makes the two fractions
 * diverge long before the camera reaches the horizon.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StoryRoutePainterTest {
    @Test
    fun `live marker follows geographic progress instead of screen length`() {
        val plan = checkNotNull(
            StoryPlanCalculator.calculate(
                ActivityDetailTestData.state().activity!!.imported,
                targetDurationSec = 30,
            ),
        )
        val timeSec = 8f
        val progress = StoryMotion.progressAt(plan, timeSec)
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
        val painter = StoryRoutePainter(
            scope = StoryDrawScope(palette(), Typeface.DEFAULT),
            avatarBitmap = null,
            hasMap = true,
            live = true,
            showZones = false,
        )
        val frame = StoryCameraFrame(
            cameraMatrix = Matrix(),
            square = StoryLayout.routeSquare(1080f, 1920f),
            overlayScale = 1f,
            width = 1080,
            height = 1920,
        )
        val bitmap = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        try {
            val marker = painter.drawRoute(
                canvas = Canvas(bitmap),
                plan = plan,
                timeSec = timeSec,
                frame = frame,
                route = source,
                stroke = StoryRouteStroke.SOLID,
            )
            val expected = checkNotNull(source.pointAtProgress(progress))

            assertThat(marker).isNotNull
            assertThat(marker!!.position[0]).isCloseTo(expected[0], within(0.001f))
            assertThat(marker.position[1]).isCloseTo(expected[1], within(0.001f))
            // Live chase keeps the back view: the camera flies behind the runner.
            assertThat(marker.bearingDeg).isNull()
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun `static snapshot reports the screen-space travel bearing`() {
        val plan = checkNotNull(
            StoryPlanCalculator.calculate(
                ActivityDetailTestData.state().activity!!.imported,
                targetDurationSec = 30,
            ),
        )
        // Straight east on screen: tangent (1, 0) -> bearing 90 degrees.
        val source = StoryRouteSource.fromPixels(
            pixels = listOf(PointF(0f, 500f), PointF(1_000f, 500f)),
            startPixel = null,
            endPixel = null,
            bitmapWidth = 1080,
            bitmapHeight = 1920,
            frameWidth = 1080f,
            frameHeight = 1920f,
            routeProgress = floatArrayOf(0f, 1f),
        )
        val painter = StoryRoutePainter(
            scope = StoryDrawScope(palette(), Typeface.DEFAULT),
            avatarBitmap = null,
            hasMap = true,
            showZones = false,
        )
        val frame = StoryCameraFrame(
            cameraMatrix = Matrix(),
            square = StoryLayout.routeSquare(1080f, 1920f),
            overlayScale = 1f,
            width = 1080,
            height = 1920,
        )
        val bitmap = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        try {
            val marker = painter.drawRoute(
                canvas = Canvas(bitmap),
                plan = plan,
                timeSec = 8f,
                frame = frame,
                route = source,
                stroke = StoryRouteStroke.SOLID,
            )
            assertThat(marker).isNotNull
            assertThat(marker!!.bearingDeg).isNotNull
            assertThat(marker.bearingDeg!!).isCloseTo(90f, within(1f))
            assertThat(StoryRunnerSprites.rowFor(marker.bearingDeg))
                .isEqualTo(StoryRunnerSprites.ROW_PROFILE_RIGHT)
        } finally {
            bitmap.recycle()
        }
    }

    private fun palette() = StoryPalette(
        background = 0xFF0B0C0F.toInt(),
        surface = 0xFF16181D.toInt(),
        surfaceInset = 0xFF1F2229.toInt(),
        border = 0xFF2A2E36.toInt(),
        textPrimary = 0xFFF4F5F7.toInt(),
        textSecondary = 0xFFB7BBC4.toInt(),
        textTertiary = 0xFF8B909A.toInt(),
        accent = 0xFFD8FF3E.toInt(),
        coral = 0xFFFF7A6B.toInt(),
        onAccent = 0xFF0B0C0F.toInt(),
        mapCasing = 0xFF08090B.toInt(),
        mapBaseRoute = 0xFF4A545F.toInt(),
        zone1 = 0xFF4C7DFF.toInt(),
        zone2 = 0xFF38C6A5.toInt(),
        zone3 = 0xFFD8FF3E.toInt(),
        zone4 = 0xFFFFB020.toInt(),
        zone5 = 0xFFFF7A6B.toInt(),
    )
}
