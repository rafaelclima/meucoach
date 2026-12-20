package com.meucoach.app.ui.tutorial

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.meucoach.core.designsystem.theme.McTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WelcomeScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun welcomeDark() {
        capture(darkTheme = true, file = "src/test/screenshots/welcome-dark.png")
    }

    @Test
    fun welcomeLight() {
        capture(darkTheme = false, file = "src/test/screenshots/welcome-light.png")
    }

    private fun capture(darkTheme: Boolean, file: String) {
        compose.setContent {
            McTheme(darkTheme = darkTheme) {
                WelcomeContent(onStart = {})
            }
        }

        compose.waitForIdle()
        compose.onRoot().captureRoboImage(file)
    }
}
