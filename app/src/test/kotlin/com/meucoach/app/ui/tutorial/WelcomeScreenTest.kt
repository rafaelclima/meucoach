package com.meucoach.app.ui.tutorial

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
class WelcomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `shows the promise and starts on CTA`() {
        var started = false
        setContent(onStart = { started = true })

        compose.onNodeWithText("Seu treino, com um porquê.").assertIsDisplayed()
        compose.onNodeWithTag("welcome-start").performClick()

        assertThat(started).isTrue()
    }

    @Test
    fun `data link expands the privacy info`() {
        setContent(onStart = {})

        compose.onNodeWithTag("welcome-data-info").assertDoesNotExist()
        compose.onNodeWithTag("welcome-data-link").performClick()
        compose.onNodeWithTag("welcome-data-info").assertIsDisplayed()
    }

    private fun setContent(onStart: () -> Unit) {
        compose.setContent {
            McTheme(darkTheme = true) {
                WelcomeContent(onStart = onStart)
            }
        }
    }
}
