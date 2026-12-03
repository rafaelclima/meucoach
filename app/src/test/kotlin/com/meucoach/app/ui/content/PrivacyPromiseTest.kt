package com.meucoach.app.ui.content

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.ui.onboarding.OnboardingContent
import com.meucoach.app.ui.onboarding.OnboardingForm
import com.meucoach.app.ui.onboarding.OnboardingUiState
import com.meucoach.app.ui.profile.ProfileContent
import com.meucoach.app.ui.profile.ProfileUiState
import com.meucoach.app.ui.tutorial.TutorialContent
import com.meucoach.app.ui.tutorial.tutorialState
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.Sex
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * BV-03: no first-run surface may promise that nothing ever leaves the
 * device. The plan is computed on-device, but the optional Coach AI receives
 * the question and the consent-described summary (no name, no map).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PrivacyPromiseTest {
    @get:Rule
    val compose = createComposeRule()

    private val absolutePromises = listOf("Nada é enviado", "Nada sai do aparelho")

    @Test
    fun `strings xml makes no absolute no-transfer promise`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val texts = com.meucoach.app.R.string::class.java.declaredFields
            .filter { it.type == Int::class.javaPrimitiveType }
            .map { field ->
                val id = field.getInt(null)
                context.resources.getResourceEntryName(id) to context.getString(id)
            }
        assertThat(texts).isNotEmpty()
        absolutePromises.forEach { promise ->
            assertThat(texts.filter { (_, text) -> promise in text })
                .describedAs("Absolute promise still present: %s", promise)
                .isEmpty()
        }
        val trust = texts.first { (name, _) -> name == "tutorial_scene_1_trust" }.second
        assertThat(trust).contains("calculado no aparelho")
        assertThat(trust).contains("opcional")
        assertThat(trust).contains("sem nome nem mapa")
    }

    @Test
    fun `tutorial trust line states the honest scope`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TutorialContent(
                    state = tutorialState(),
                    onFinish = {},
                    onDismiss = {},
                    onCheckIn = {},
                    onImport = {},
                    onHealth = {},
                    onRetry = {},
                )
            }
        }

        compose.onNodeWithText("Nada é enviado").assertDoesNotExist()
        compose.onNodeWithTag("tutorial-page-list-1")
            .performScrollToNode(hasText("sem nome nem mapa", substring = true))
        compose.onNodeWithText("sem nome nem mapa", substring = true).assertIsDisplayed()
    }

    @Test
    fun `onboarding first step keeps profile data on device`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                OnboardingContent(
                    state = OnboardingUiState(isLoading = false, step = 0, form = OnboardingForm()),
                    onUpdate = {},
                    onNext = {},
                    onBack = {},
                    onSave = {},
                    onToggleDay = {},
                    onDayMinutes = { _, _ -> },
                    onCancel = null,
                )
            }
        }

        compose.onNodeWithText("Nada sai do aparelho").assertDoesNotExist()
        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasText("ficam no seu aparelho", substring = true))
        compose.onNodeWithText("ficam no seu aparelho", substring = true).assertIsDisplayed()
    }

    @Test
    fun `empty profile states the honest scope`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = ProfileUiState(isLoading = false, profile = null),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        compose.onNodeWithText("Nada sai do aparelho").assertDoesNotExist()
        compose.onNodeWithText("ficam no aparelho", substring = true).assertIsDisplayed()
    }

    @Test
    fun `data card sends nothing without an explicit action`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = ProfileUiState(
                        isLoading = false,
                        profile = AthleteProfile(
                            id = "athlete-1",
                            birthDate = LocalDate.of(1988, 1, 1),
                            sex = Sex.MALE,
                        ),
                    ),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        compose.onNodeWithText("Nada sai deste aparelho sem você.").assertDoesNotExist()
        compose.onNodeWithTag("profile-list")
            .performScrollToNode(hasText("sem uma ação sua", substring = true))
        compose.onNodeWithText("sem uma ação sua", substring = true).assertIsDisplayed()
    }
}
