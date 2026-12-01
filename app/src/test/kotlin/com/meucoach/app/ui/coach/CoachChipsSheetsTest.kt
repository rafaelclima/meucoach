package com.meucoach.app.ui.coach

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.theme.McTheme
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CoachChipsSheetsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `adjust sheet expoe tres opcoes com acao e fechar 48dp`() {
        var missed = 0
        var lessTime = 0
        var generic = 0
        var closed = 0
        setAdjust(
            onPickMissed = { missed++ },
            onPickLessTime = { lessTime++ },
            onPickGeneric = { generic++ },
            onDismiss = { closed++ },
        )

        compose.onNodeWithTag("coach-adjust-sheet").assertIsDisplayed()
        compose.onNodeWithTag("coach-adjust-title").assertIsDisplayed()
        compose.onNodeWithTag("coach-adjust-missed").assertHasClickAction()
        compose.onNodeWithTag("coach-adjust-less-time").assertHasClickAction()
        compose.onNodeWithTag("coach-adjust-generic").assertHasClickAction()
        compose.onNodeWithTag("coach-adjust-close").assertHasClickAction()
        assertMinHeight("coach-adjust-missed")
        assertMinHeight("coach-adjust-less-time")
        assertMinHeight("coach-adjust-generic")
        assertMinHeight("coach-adjust-close")

        compose.onNodeWithTag("coach-adjust-missed").performClick()
        compose.onNodeWithTag("coach-adjust-less-time").performClick()
        compose.onNodeWithTag("coach-adjust-generic").performClick()
        compose.onNodeWithTag("coach-adjust-close").performClick()
        assertThat(missed).isEqualTo(1)
        assertThat(lessTime).isEqualTo(1)
        assertThat(generic).isEqualTo(1)
        assertThat(closed).isEqualTo(1)
    }

    @Test
    fun `lookback sheet expoe revisao evolucao e historico com fechar 48dp`() {
        var review = 0
        var progress = 0
        var history = 0
        setLookBack(
            onPickReview = { review++ },
            onPickProgress = { progress++ },
            onPickHistory = { history++ },
        )

        compose.onNodeWithTag("coach-lookback-sheet").assertIsDisplayed()
        compose.onNodeWithTag("coach-lookback-title").assertIsDisplayed()
        compose.onNodeWithTag("coach-lookback-review").assertHasClickAction()
        compose.onNodeWithTag("coach-lookback-progress").assertHasClickAction()
        compose.onNodeWithTag("coach-lookback-history").assertHasClickAction()
        compose.onNodeWithTag("coach-lookback-close").assertHasClickAction()
        assertMinHeight("coach-lookback-review")
        assertMinHeight("coach-lookback-progress")
        assertMinHeight("coach-lookback-history")
        assertMinHeight("coach-lookback-close")

        compose.onNodeWithTag("coach-lookback-review").performClick()
        compose.onNodeWithTag("coach-lookback-progress").performClick()
        compose.onNodeWithTag("coach-lookback-history").performClick()
        assertThat(review).isEqualTo(1)
        assertThat(progress).isEqualTo(1)
        assertThat(history).isEqualTo(1)
    }

    @Test
    fun `adjust funciona no tema claro e em fonte 200 porcento`() {
        setAdjust(dark = false, fontScale = 2f)
        compose.onNodeWithTag("coach-adjust-sheet").assertIsDisplayed()
        compose.onNodeWithTag("coach-adjust-close").assertIsDisplayed()
    }

    @Test
    fun `lookback funciona no tema claro e em fonte 200 porcento`() {
        setLookBack(dark = false, fontScale = 2f)
        compose.onNodeWithTag("coach-lookback-sheet").assertIsDisplayed()
        compose.onNodeWithTag("coach-lookback-close").assertIsDisplayed()
    }

    private fun setAdjust(
        dark: Boolean = true,
        fontScale: Float = 1f,
        onPickMissed: () -> Unit = {},
        onPickLessTime: () -> Unit = {},
        onPickGeneric: () -> Unit = {},
        onDismiss: () -> Unit = {},
    ) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = density.density, fontScale = fontScale),
            ) {
                McTheme(darkTheme = dark) {
                    CoachAdjustSheet(
                        onPickMissed = onPickMissed,
                        onPickLessTime = onPickLessTime,
                        onPickGeneric = onPickGeneric,
                        onDismiss = onDismiss,
                    )
                }
            }
        }
    }

    private fun setLookBack(
        dark: Boolean = true,
        fontScale: Float = 1f,
        onPickReview: () -> Unit = {},
        onPickProgress: () -> Unit = {},
        onPickHistory: () -> Unit = {},
    ) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = density.density, fontScale = fontScale),
            ) {
                McTheme(darkTheme = dark) {
                    CoachLookBackSheet(
                        reviewAvailable = true,
                        progressAvailable = true,
                        historyAvailable = true,
                        onPickReview = onPickReview,
                        onPickProgress = onPickProgress,
                        onPickHistory = onPickHistory,
                        onDismiss = {},
                    )
                }
            }
        }
    }

    private fun assertMinHeight(tag: String) {
        val node = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()
        val heightDp = with(compose.density) { node.size.height.toDp() }
        assertThat(heightDp).isGreaterThanOrEqualTo(48.dp)
    }
}
