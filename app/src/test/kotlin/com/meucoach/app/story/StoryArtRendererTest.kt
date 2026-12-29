package com.meucoach.app.story

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import androidx.test.core.app.ApplicationProvider
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtColor
import com.meucoach.core.domain.story.ArtFont
import com.meucoach.core.domain.story.ArtFormat
import com.meucoach.core.domain.story.ArtLayout
import com.meucoach.core.domain.story.ArtRecipe
import com.meucoach.core.domain.story.ArtScrimMode
import com.meucoach.core.domain.story.ArtTemplate
import com.meucoach.core.domain.story.RouteData
import com.meucoach.core.domain.story.RoutePoint
import com.meucoach.core.domain.story.StoryExtra
import com.meucoach.core.domain.story.StoryPlan
import com.meucoach.core.domain.story.StoryPlanCalculator
import com.meucoach.core.domain.story.StoryRouteStroke
import com.meucoach.core.model.ActivitySample
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.within
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalDate
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StoryArtRendererTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private val renderer = StoryArtRenderer(
        recipe = ArtRecipe(),
        typeface = ArtFont.INTER.typeface(context),
        logoBitmap = StoryBranding.logo(context),
    )

    @Test
    fun `renders the 4x5 card at 1080x1350`() {
        val bitmap = checkNotNull(renderer.render(plan(), plan().localDate, 1080, 1350))

        assertThat(bitmap.width).isEqualTo(1080)
        assertThat(bitmap.height).isEqualTo(1350)
        assertThat(bitmap.config).isEqualTo(android.graphics.Bitmap.Config.ARGB_8888)
        bitmap.recycle()
    }

    @Test
    fun `renders the 1x1 card at 1080x1080`() {
        val square = StoryArtRenderer(
            recipe = ArtRecipe(format = ArtFormat.SQUARE),
            typeface = ArtFont.INTER.typeface(context),
        )
        val bitmap = checkNotNull(square.render(plan(), plan().localDate, 1080, 1080))

        assertThat(bitmap.width).isEqualTo(1080)
        assertThat(bitmap.height).isEqualTo(1080)
        bitmap.recycle()
    }

    @Test
    fun `background alpha is zero for every pixel the content does not cover`() {
        val bitmap = checkNotNull(renderer.render(plan(), plan().localDate, 1080, 1350))
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        bitmap.recycle()

        // Corners stay empty: every block is inside the margins.
        listOf(0, 1_080 - 24, (1_350 - 24) * 1_080, (1_350 - 24) * 1_080 + 1_080 - 24).forEach { seed ->
            (0..23).forEach { row ->
                (0..23).forEach { column ->
                    val pixel = pixels[seed + row * 1_080 + column]
                    assertThat(pixel and 0xFF000000.toInt()).isEqualTo(0)
                }
            }
        }

        // No opaque background layer: most of the canvas must stay transparent.
        val transparent = pixels.count { it and 0xFF000000.toInt() == 0 }
        assertThat(transparent).isGreaterThan(pixels.size / 2)
    }

    @Test
    fun `renders the 9x16 card at 1080x1920`() {
        val story = StoryArtRenderer(
            recipe = ArtRecipe(format = ArtFormat.PORTRAIT_9_16),
            typeface = ArtFont.INTER.typeface(context),
            logoBitmap = StoryBranding.logo(context),
        )
        val bitmap = checkNotNull(story.render(plan(), plan().localDate, 1080, 1920))

        assertThat(bitmap.width).isEqualTo(1080)
        assertThat(bitmap.height).isEqualTo(1920)
        assertThat(bitmap.getPixel(0, 0) and 0xFF000000.toInt()).isEqualTo(0)
        bitmap.recycle()
    }

    @Test
    fun `stale footer tagline is gone from the 4x5 card`() {
        val bitmap = checkNotNull(renderer.render(plan(), plan().localDate, 1080, 1350))
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        bitmap.recycle()

        // The old footer baseline was y≈1292; the new route ends above this
        // band, so any opaque pixel here means the tagline came back.
        val bottomBand = (1_310 until 1_350).flatMap { y ->
            (0 until 1_080).map { x -> pixels[y * 1_080 + x] }
        }
        assertThat(bottomBand.filter { it and 0xFF000000.toInt() != 0 }).isEmpty()
    }

    @Test
    fun `preview renders at half resolution with the same transparent background`() {
        val bitmap = checkNotNull(renderer.render(plan(), plan().localDate, 540, 675))

        assertThat(bitmap.width).isEqualTo(540)
        assertThat(bitmap.height).isEqualTo(675)
        assertThat(bitmap.getPixel(0, 0) and 0xFF000000.toInt()).isEqualTo(0)
        assertThat(bitmap.getPixel(539, 674) and 0xFF000000.toInt()).isEqualTo(0)
        bitmap.recycle()
    }

    @Test
    fun `pace and time block stays inside the margins`() {
        val bitmap = checkNotNull(renderer.render(plan(), plan().localDate, 1080, 1350))
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        bitmap.recycle()

        // Band of the new pace/time block (design y 290..470); nothing may
        // spill past the horizontal margins by more than the glyph antialiasing.
        val top = 290
        val bottom = 470
        val leftEdge = 88 - 8
        val rightEdge = 1080 - 88 + 8
        val spills = (top until bottom).flatMap { y ->
            (0..leftEdge).map { x -> pixels[y * 1080 + x] } +
                (rightEdge until 1080).map { x -> pixels[y * 1080 + x] }
        }.filter { it and 0xFF000000.toInt() != 0 }

        assertThat(spills).isEmpty()
    }

    @Test
    fun `renders the sport icon without a route`() {
        val routeless = plan().copy(route = RouteData(emptyList()))

        val bitmap = checkNotNull(renderer.render(routeless, routeless.localDate, 1080, 1350))
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val iconPixels = pixels.count { it == ArtColor.LIME.argb }

        assertThat(bitmap.width).isEqualTo(1080)
        assertThat(bitmap.height).isEqualTo(1350)
        assertThat(bitmap.getPixel(0, 0) and 0xFF000000.toInt()).isEqualTo(0)
        assertThat(iconPixels).isGreaterThan(50)
        bitmap.recycle()
    }

    @Test
    fun `writes the card as png`() {
        val output = ByteArrayOutputStream()

        assertThat(renderer.writePng(plan(), plan().localDate, 1080, 1350, output)).isTrue()

        val png = output.toByteArray()
        assertThat(png.size).isGreaterThan(1_000)
        assertThat(png.copyOfRange(0, PNG_SIGNATURE.size)).isEqualTo(PNG_SIGNATURE)
        val decoded = checkNotNull(BitmapFactory.decodeByteArray(png, 0, png.size))
        assertThat(decoded.width).isEqualTo(1080)
        assertThat(decoded.height).isEqualTo(1350)
        decoded.recycle()
    }

    @Test
    fun `route keeps its aspect inside the square area`() {
        // Closed-ish loop whose endpoints stay away from the bbox extremes, so
        // the start/end markers never clip the measured extent.
        val loop = listOf(
            RoutePoint(0.50f, 0.02f),
            RoutePoint(0.90f, 0.02f),
            RoutePoint(0.90f, 0.40f),
            RoutePoint(0.10f, 0.40f),
            RoutePoint(0.10f, 0.06f),
            RoutePoint(0.45f, 0.05f),
        )
        val plan = plan().copy(route = RouteData(loop))
        val spans = plan.route.let { points ->
            val xs = points.points.map { it.x }
            val ys = points.points.map { it.y }
            (xs.max() - xs.min()) to (ys.max() - ys.min())
        }

        val bitmap = checkNotNull(renderer.render(plan, plan.localDate, 1080, 1350))
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        bitmap.recycle()

        val lime = ArtColor.LIME.argb
        val xs = pixels.withIndex().filter { it.value == lime }.map { it.index % bitmap.width }
        val ys = pixels.withIndex().filter { it.value == lime }.map { it.index / bitmap.width }
        val drawnAspect = (xs.max() - xs.min()).toFloat() / (ys.max() - ys.min()).toFloat()
        val routeAspect = (spans.first / spans.second).toFloat()

        assertThat(drawnAspect).isCloseTo(routeAspect, withinPercentage(5.0))
    }

    @Test
    fun `renders with the recipe colors and markers`() {
        val recipe = ArtRecipe(
            extras = listOf(StoryExtra.DATE, StoryExtra.AVG_HR),
            font = ArtFont.ANTON,
            textColor = ArtColor.WHITE,
            routeColor = ArtColor.LIME,
        )
        val renderer = StoryArtRenderer(
            recipe = recipe,
            typeface = recipe.font.typeface(context),
            logoBitmap = StoryBranding.logo(context),
        )
        val bitmap = checkNotNull(renderer.render(plan(), plan().localDate, 1080, 1350))
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        bitmap.recycle()

        assertThat(pixels.count { it == ArtColor.LIME.argb }).isGreaterThan(0)
        assertThat(pixels.count { it == ArtColor.CORAL.argb }).isGreaterThan(0)
        assertThat(pixels.count { it == ArtColor.WHITE.argb }).isGreaterThan(0)
    }

    @Test
    fun `route strokes render distinct cards`() {
        fun card(stroke: StoryRouteStroke): android.graphics.Bitmap = checkNotNull(
            StoryArtRenderer(
                recipe = ArtRecipe(routeStroke = stroke),
                typeface = ArtFont.INTER.typeface(context),
            ).render(plan(), plan().localDate, 540, 675),
        )

        val solid = card(StoryRouteStroke.SOLID)
        val neon = card(StoryRouteStroke.NEON)
        val dashed = card(StoryRouteStroke.DASHED)
        val dotted = card(StoryRouteStroke.DOTTED)
        val fine = card(StoryRouteStroke.FINE)

        assertThat(neon.sameAs(solid)).isFalse()
        assertThat(dashed.sameAs(solid)).isFalse()
        assertThat(dotted.sameAs(solid)).isFalse()
        assertThat(dotted.sameAs(dashed)).isFalse()
        assertThat(fine.sameAs(solid)).isFalse()
        assertThat(fine.sameAs(dotted)).isFalse()
        listOf(solid, neon, dashed, dotted, fine).forEach { it.recycle() }
    }

    @Test
    fun `square card renders the distance and the stacked metric block`() {
        val square = StoryArtRenderer(
            recipe = ArtRecipe(format = ArtFormat.SQUARE, font = ArtFont.OSWALD),
            typeface = ArtFont.OSWALD.typeface(context),
        )
        val bitmap = checkNotNull(square.render(plan(), plan().localDate, 1080, 1080))
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        bitmap.recycle()

        assertThat(pixels.count { it == ArtColor.LIME.argb }).isGreaterThan(0)
        assertThat(pixels.count { it == ArtColor.WHITE.argb }).isGreaterThan(0)
    }

    @Test
    fun `poster route is bare without casing markers or neon glow`() {
        val plan = fiveKStoryPlan()
        val recipe = posterRecipe()
        val typeface = recipe.font.typeface(context)
        val renderer = posterRenderer(recipe)
        val bitmap = checkNotNull(renderer.render(plan, plan.localDate, 1080, 1920))
        val pixels = bitmapPixels(bitmap)
        val lime = ArtColor.LIME.argb
        val coral = ArtColor.CORAL.argb

        assertThat(pixels.count { it == coral }).isZero()
        assertThat(pixels.count { it == lime }).isGreaterThan(50)
        assertThat(pixels.count { isDarkOpaque(it) }).isZero()

        val text = checkNotNull(ArtLayoutTextFactory.fromPlan(plan, plan.localDate, recipe))
        val layout = ArtLayoutEngine(typeface).layout(
            format = recipe.format,
            background = recipe.background,
            layout = recipe.layout,
            text = text,
            canvasHeight = 1920f,
            logoAspectRatio = StoryBranding.logo(context)?.let { it.width.toFloat() / it.height },
            scrim = recipe.scrim,
        )
        val start = plan.route.points.first()
        val startX = (layout.route.path.left + start.x * layout.route.path.width).roundToInt()
        val startY = (layout.route.path.top + start.y * layout.route.path.height).roundToInt()
        assertThat(bitmap.getPixel(startX, startY)).isEqualTo(lime)

        val neon = checkNotNull(
            posterRenderer(recipe.copy(routeStroke = StoryRouteStroke.NEON))
                .render(plan, plan.localDate, 1080, 1920),
        )
        val dashed = checkNotNull(
            posterRenderer(recipe.copy(routeStroke = StoryRouteStroke.DASHED))
                .render(plan, plan.localDate, 1080, 1920),
        )
        assertThat(neon.sameAs(bitmap)).isTrue()
        assertThat(dashed.sameAs(bitmap)).isFalse()
        bitmap.recycle()
        neon.recycle()
        dashed.recycle()
    }

    @Test
    fun `poster draws opaque labels device and larger footer logo`() {
        val plan = fiveKStoryPlan().copy(deviceName = "Garmin Forerunner 165")
        val recipe = posterRecipe()
        val typeface = recipe.font.typeface(context)
        val logo = StoryBranding.logo(context)
        val bitmap = checkNotNull(posterRenderer(recipe).render(plan, plan.localDate, 1080, 1920))
        val pixels = bitmapPixels(bitmap)
        val white = ArtColor.WHITE.argb

        val text = checkNotNull(ArtLayoutTextFactory.fromPlan(plan, plan.localDate, recipe))
        val layout = ArtLayoutEngine(typeface).layout(
            format = recipe.format,
            background = recipe.background,
            layout = recipe.layout,
            text = text,
            canvasHeight = 1920f,
            logoAspectRatio = logo?.let { it.width.toFloat() / it.height },
            scrim = recipe.scrim,
        )
        val labelPixels = countExactPixels(bitmap, layout.distance.label.bounds, white)
        val device = checkNotNull(layout.brand.device)
        val iconPixels = countExactPixels(bitmap, device.iconBounds, white)
        val deviceTextPixels = countExactPixels(bitmap, device.text.bounds, white)
        val logoBounds = checkNotNull(layout.brand.logoBounds)
        val logoPixels = countExactPixels(bitmap, logoBounds, white)

        assertThat(labelPixels).isGreaterThan(20)
        assertThat(iconPixels).isGreaterThan(5)
        assertThat(deviceTextPixels).isGreaterThan(20)
        assertThat(logoBounds.height).isCloseTo(90f, within(0.01f))
        assertThat(logoPixels).isGreaterThan(200)
        assertThat(bitmap.getPixel(0, 0) ushr 24).isZero()
        assertThat(bitmap.getPixel(1_079, 1_919) ushr 24).isZero()
        assertThat(pixels.count { it ushr 24 == 0 }).isGreaterThan(pixels.size / 2)
        bitmap.recycle()
    }

    @Test
    fun `poster no gps fallback draws a bare sport icon`() {
        val plan = fiveKStoryPlan().copy(route = RouteData(emptyList()), deviceName = null)
        val recipe = posterRecipe()
        val bitmap = checkNotNull(posterRenderer(recipe).render(plan, plan.localDate, 1080, 1920))
        val pixels = bitmapPixels(bitmap)

        assertThat(pixels.count { it == ArtColor.LIME.argb }).isGreaterThan(50)
        assertThat(pixels.count { isDarkOpaque(it) }).isZero()
        assertThat(bitmap.getPixel(0, 0) ushr 24).isZero()
        bitmap.recycle()
    }

    private fun posterRecipe(): ArtRecipe = ArtRecipe(
        format = ArtFormat.PORTRAIT_9_16,
        font = ArtFont.GEIST,
        textColor = ArtColor.WHITE,
        routeColor = ArtColor.LIME,
        background = ArtBackgroundMode.TRANSPARENT,
        scrim = ArtScrimMode.OFF,
        layout = ArtLayout(template = ArtTemplate.POSTER),
    )

    private fun posterRenderer(recipe: ArtRecipe): StoryArtRenderer = StoryArtRenderer(
        recipe = recipe,
        typeface = recipe.font.typeface(context),
        logoBitmap = StoryBranding.logo(context),
    )

    private fun bitmapPixels(bitmap: Bitmap): IntArray {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return pixels
    }

    private fun isDarkOpaque(pixel: Int): Boolean {
        val alpha = pixel ushr 24
        if (alpha == 0) return false
        val red = (pixel shr 16) and 0xFF
        val green = (pixel shr 8) and 0xFF
        val blue = pixel and 0xFF
        return red < 80 && green < 80 && blue < 80
    }

    private fun countExactPixels(bitmap: Bitmap, bounds: ArtRect, color: Int): Int {
        val left = bounds.left.toInt().coerceIn(0, bitmap.width)
        val right = bounds.right.toInt().coerceIn(0, bitmap.width)
        val top = bounds.top.toInt().coerceIn(0, bitmap.height)
        val bottom = bounds.bottom.toInt().coerceIn(0, bitmap.height)
        var count = 0
        for (y in top until bottom) {
            for (x in left until right) {
                if (bitmap.getPixel(x, y) == color) count++
            }
        }
        return count
    }

    private fun plan(): StoryPlan {
        val samples = (0..5).map { km ->
            ActivitySample(
                offsetSec = km * 360,
                latitude = -5.790 + km * 0.009,
                longitude = -35.210 + if (km % 2 == 0) 0.0 else 0.002,
                heartRate = 150,
                cadenceSpm = 170,
            )
        }
        val activity = ImportedActivity(
            source = ActivitySource.GPX,
            sport = Sport.RUNNING,
            startTime = Instant.parse("2026-10-24T12:00:00Z"),
            durationSec = 1_800,
            distanceM = 5_000.0,
            calories = 310,
            averageHeartRate = 150,
            maxHeartRate = 170,
            averagePace = Pace.fromSecondsPerKm(360),
            averageCadenceSpm = 170,
            elevationGainM = 24.0,
            samples = samples,
        )
        return checkNotNull(StoryPlanCalculator.calculate(activity))
            .copy(localDate = LocalDate.parse("2026-10-24"))
    }

    private fun withinPercentage(percentage: Double): org.assertj.core.data.Percentage =
        org.assertj.core.data.Percentage.withPercentage(percentage)

    private companion object {
        val PNG_SIGNATURE = byteArrayOf(
            0x89.toByte(),
            0x50,
            0x4E,
            0x47,
            0x0D,
            0x0A,
            0x1A,
            0x0A,
        )
    }
}
