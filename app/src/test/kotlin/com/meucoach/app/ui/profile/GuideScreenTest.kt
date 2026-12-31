package com.meucoach.app.ui.profile

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import com.meucoach.core.designsystem.theme.McTheme
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GuideScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `lists the chapters and opens the real surfaces`() {
        val opened = mutableListOf<String>()
        setContent(opened)
        compose.onNodeWithText("Guia do MeuCoach").assertIsDisplayed()
        val list = compose.onNodeWithTag("guide-list")

        val chapters = listOf(
            Chapter("Quem decide o treino", "guide-coach-action"),
            Chapter("Corridas", "guide-runs-action"),
            Chapter("Saúde", "guide-health-action"),
            Chapter("Calibração", "guide-calibration-action"),
            Chapter("Tendências", "guide-trends-action"),
            Chapter("Provas e lembretes", "guide-race-action"),
            Chapter("Dados e privacidade", "guide-data-action"),
            Chapter("Story e Arte", "guide-story-action"),
        )
        chapters.forEach { chapter ->
            list.performScrollToNode(hasText(chapter.title))
            compose.onNodeWithText(chapter.title).assertIsDisplayed()
            list.performScrollToNode(hasTestTag(chapter.actionTag))
            compose.onNodeWithTag(chapter.actionTag).performClick()
        }

        list.performScrollToNode(hasTestTag("guide-coach-secondary"))
        compose.onNodeWithTag("guide-coach-secondary").performClick()

        assertThat(opened).containsExactly(
            "today",
            "activities",
            "health",
            "calibrate",
            "trends",
            "profile",
            "data",
            "activities",
            "coach",
        )
    }

    @Test
    fun `back closes the guide`() {
        val opened = mutableListOf<String>()
        setContent(opened)

        compose.onNodeWithTag("guide-back").performClick()

        assertThat(opened).containsExactly("back")
    }

    @Test
    fun `reads all chapters at 200 percent font`() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                McTheme(darkTheme = true) {
                    GuideContent(
                        onBack = {},
                        onOpenToday = {},
                        onOpenCoach = {},
                        onOpenActivities = {},
                        onOpenHealth = {},
                        onOpenTrends = {},
                        onOpenProfile = {},
                        onCalibrate = {},
                        onManageData = {},
                    )
                }
            }
        }

        val list = compose.onNodeWithTag("guide-list")
        list.performScrollToNode(hasTestTag("guide-story-action"))
        compose.onNodeWithTag("guide-story-action").assertIsDisplayed()
    }

    private fun setContent(opened: MutableList<String>) {
        compose.setContent {
            McTheme(darkTheme = true) {
                GuideContent(
                    onBack = { opened += "back" },
                    onOpenToday = { opened += "today" },
                    onOpenCoach = { opened += "coach" },
                    onOpenActivities = { opened += "activities" },
                    onOpenHealth = { opened += "health" },
                    onOpenTrends = { opened += "trends" },
                    onOpenProfile = { opened += "profile" },
                    onCalibrate = { opened += "calibrate" },
                    onManageData = { opened += "data" },
                )
            }
        }
    }

    private data class Chapter(val title: String, val actionTag: String)
}
