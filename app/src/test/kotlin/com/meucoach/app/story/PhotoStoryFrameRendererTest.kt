package com.meucoach.app.story

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import androidx.test.core.app.ApplicationProvider
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtColor
import com.meucoach.core.domain.story.ArtRecipe
import com.meucoach.core.domain.story.PhotoStoryTimeline
import com.meucoach.core.domain.story.RouteData
import com.meucoach.core.domain.story.StoryRouteStroke
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PhotoStoryFrameRendererTest {
    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun renderer(
        recipe: ArtRecipe = ArtRecipe(background = ArtBackgroundMode.PHOTO),
        avatar: Bitmap? = null,
    ): PhotoStoryFrameRenderer = PhotoStoryFrameRenderer(
        recipe = recipe,
        typeface = Typeface.DEFAULT,
        logoBitmap = StoryBranding.logo(context),
        avatarBitmap = avatar,
    )

    private fun photo(): Bitmap = SyntheticArtPhoto.landscape(1080, 1920)

    @Test
    fun `returns null without a photo`() {
        val plan = fiveKStoryPlan()

        assertThat(renderer().render(plan, plan.localDate, null, timeSec = 2f)).isNull()
    }

    @Test
    fun `returns null without a route`() {
        val plan = fiveKStoryPlan().copy(route = RouteData(emptyList()))

        assertThat(renderer().render(plan, plan.localDate, photo(), timeSec = 2f)).isNull()
    }

    @Test
    fun `route grows with the timeline`() {
        val plan = fiveKStoryPlan()
        val total = PhotoStoryTimeline.totalSecFor(plan.distanceKm)

        val start = checkNotNull(renderer().render(plan, plan.localDate, photo(), timeSec = 0f))
        val mid = checkNotNull(renderer().render(plan, plan.localDate, photo(), timeSec = total / 2f))
        val final = checkNotNull(renderer().render(plan, plan.localDate, photo(), timeSec = total))

        assertThat(limePixels(mid)).isGreaterThan(limePixels(start))
        assertThat(limePixels(final)).isGreaterThan(limePixels(mid))
        listOf(start, mid, final).forEach { it.recycle() }
    }

    @Test
    fun `mid frame differs from the finished frame`() {
        val plan = fiveKStoryPlan()
        val total = PhotoStoryTimeline.totalSecFor(plan.distanceKm)

        val mid = checkNotNull(renderer().render(plan, plan.localDate, photo(), timeSec = total / 2f))
        val final = checkNotNull(renderer().render(plan, plan.localDate, photo(), timeSec = total))

        assertThat(mid.sameAs(final)).isFalse()
        mid.recycle()
        final.recycle()
    }

    @Test
    fun `hold keeps the finished frame stable`() {
        val plan = fiveKStoryPlan()
        val total = PhotoStoryTimeline.totalSecFor(plan.distanceKm)

        val atHold = checkNotNull(renderer().render(plan, plan.localDate, photo(), timeSec = total))
        val afterHold = checkNotNull(renderer().render(plan, plan.localDate, photo(), timeSec = total + 1f))

        assertThat(afterHold.sameAs(atHold)).isTrue()
        atHold.recycle()
        afterHold.recycle()
    }

    @Test
    fun `renders without an avatar`() {
        val plan = fiveKStoryPlan()

        val bitmap = checkNotNull(renderer().render(plan, plan.localDate, photo(), timeSec = 2f))

        bitmap.recycle()
    }

    @Test
    fun `fine stroke renders distinctly from solid`() {
        val plan = fiveKStoryPlan()

        val solid = checkNotNull(renderer().render(plan, plan.localDate, photo(), timeSec = 2f))
        val fine = checkNotNull(
            renderer(ArtRecipe(background = ArtBackgroundMode.PHOTO, routeStroke = StoryRouteStroke.FINE))
                .render(plan, plan.localDate, photo(), timeSec = 2f),
        )

        assertThat(fine.sameAs(solid)).isFalse()
        solid.recycle()
        fine.recycle()
    }

    @Test
    fun `renderInto matches render pixel for pixel without an intermediate bitmap`() {
        val plan = fiveKStoryPlan()
        val photo = photo()
        val renderer = renderer()

        val rendered = checkNotNull(renderer.render(plan, plan.localDate, photo, timeSec = 2.5f, 540, 960))
        val target = Bitmap.createBitmap(540, 960, Bitmap.Config.ARGB_8888)
        try {
            assertThat(renderer.renderInto(Canvas(target), plan, plan.localDate, photo, 2.5f)).isTrue()
            assertThat(target.sameAs(rendered)).isTrue()
        } finally {
            rendered.recycle()
            target.recycle()
        }
    }

    @Test
    fun `prepared frame is reused across times and invalidated by size and date`() {
        val plan = fiveKStoryPlan()
        val photo = photo()
        val renderer = renderer(
            ArtRecipe(
                background = ArtBackgroundMode.PHOTO,
                extras = listOf(com.meucoach.core.domain.story.StoryExtra.DATE),
            ),
        )

        val first = checkNotNull(renderer.render(plan, plan.localDate, photo, timeSec = 1f, 360, 640))
        val later = checkNotNull(renderer.render(plan, plan.localDate, photo, timeSec = 3f, 360, 640))
        try {
            assertThat(first.sameAs(later)).isFalse()
            val otherSize = checkNotNull(renderer.render(plan, plan.localDate, photo, timeSec = 1f, 540, 960))
            val freshSize = checkNotNull(
                renderer(
                    ArtRecipe(
                        background = ArtBackgroundMode.PHOTO,
                        extras = listOf(com.meucoach.core.domain.story.StoryExtra.DATE),
                    ),
                ).render(plan, plan.localDate, photo, timeSec = 1f, 540, 960),
            )
            assertThat(otherSize.sameAs(freshSize)).isTrue()
            otherSize.recycle()
            freshSize.recycle()

            val otherDate = plan.copy(localDate = java.time.LocalDate.parse("2026-11-01"))
            val dated = checkNotNull(renderer.render(otherDate, otherDate.localDate, photo, timeSec = 1f, 360, 640))
            val freshDate = checkNotNull(
                renderer(
                    ArtRecipe(
                        background = ArtBackgroundMode.PHOTO,
                        extras = listOf(com.meucoach.core.domain.story.StoryExtra.DATE),
                    ),
                ).render(otherDate, otherDate.localDate, photo, timeSec = 1f, 360, 640),
            )
            assertThat(dated.sameAs(freshDate)).isTrue()
            dated.recycle()
            freshDate.recycle()
        } finally {
            first.recycle()
            later.recycle()
        }
    }

    @Test
    fun `renderInto paints the frame on the caller canvas`() {
        val plan = fiveKStoryPlan()
        val target = Bitmap.createBitmap(540, 960, Bitmap.Config.ARGB_8888)
        target.eraseColor(0xFF123456.toInt())
        try {
            assertThat(
                renderer().renderInto(Canvas(target), plan, plan.localDate, photo(), 2.5f),
            ).isTrue()

            val pixels = IntArray(target.width * target.height)
            target.getPixels(pixels, 0, target.width, 0, 0, target.width, target.height)
            // The route and the avatar pin land on the caller canvas: this is
            // what the encoder muxes, so a black video fails here first.
            assertThat(pixels.count { it == ArtColor.LIME.argb }).isGreaterThan(0)
            // The photo is full-bleed: no caller pixel survives.
            assertThat(pixels.count { it == 0xFF123456.toInt() }).isZero()
        } finally {
            target.recycle()
        }
    }

    @Test
    fun `renderInto returns false without a photo`() {
        val plan = fiveKStoryPlan()
        val target = Bitmap.createBitmap(540, 960, Bitmap.Config.ARGB_8888)
        try {
            assertThat(renderer().renderInto(Canvas(target), plan, plan.localDate, null, 2.5f)).isFalse()
        } finally {
            target.recycle()
        }
    }

    private fun limePixels(bitmap: Bitmap): Int {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return pixels.count { it == ArtColor.LIME.argb }
    }
}
