package com.meucoach.app.story

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtColor
import com.meucoach.core.domain.story.ArtFont
import com.meucoach.core.domain.story.ArtRecipe
import com.meucoach.core.domain.story.PhotoStoryTimeline
import com.meucoach.core.domain.story.StoryExtra
import com.meucoach.core.domain.story.StoryPlan
import com.meucoach.core.domain.story.StoryRouteStroke
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Goldens of the foto viva frames: the photo with the static art composition,
 * the route drawing itself, the avatar pin and the minimal HUD. Synthetic
 * photo, no real data.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PhotoStoryScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun photoStoryMidAnimation() {
        val recipe = ArtRecipe(
            background = ArtBackgroundMode.PHOTO,
            extras = listOf(StoryExtra.DATE, StoryExtra.AVG_HR),
            font = ArtFont.ANTON,
            routeColor = ArtColor.LIME,
        )
        capture(recipe = recipe, timeSec = 2.5f, name = "photo-story-mid.png")
    }

    @Test
    fun photoStoryFinal() {
        val recipe = ArtRecipe(
            background = ArtBackgroundMode.PHOTO,
            extras = listOf(StoryExtra.DATE, StoryExtra.AVG_HR),
            font = ArtFont.ANTON,
            routeColor = ArtColor.LIME,
        )
        val plan = fiveKStoryPlan()
        capture(
            recipe = recipe,
            timeSec = PhotoStoryTimeline.totalSecFor(plan.distanceKm),
            name = "photo-story-final.png",
        )
    }

    @Test
    fun photoStoryFineStroke() {
        val recipe = ArtRecipe(
            background = ArtBackgroundMode.PHOTO,
            extras = listOf(StoryExtra.DATE, StoryExtra.AVG_HR),
            routeStroke = StoryRouteStroke.FINE,
        )
        capture(recipe = recipe, timeSec = 2.5f, name = "photo-story-fine.png")
    }

    private fun capture(recipe: ArtRecipe, timeSec: Float, name: String, plan: StoryPlan = fiveKStoryPlan()) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val photo = SyntheticArtPhoto.landscape(1080, 1920)
        val bitmap = checkNotNull(
            PhotoStoryFrameRenderer(recipe, recipe.font.typeface(context), StoryBranding.logo(context))
                .render(plan, plan.localDate, photo, timeSec, 1080, 1920),
        )
        compose.setContent {
            McTheme(darkTheme = true) {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Foto viva da rota",
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        contentScale = ContentScale.Fit,
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name")
        bitmap.recycle()
        photo.recycle()
    }
}
