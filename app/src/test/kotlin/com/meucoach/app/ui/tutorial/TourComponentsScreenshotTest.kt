package com.meucoach.app.ui.tutorial

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.meucoach.core.designsystem.component.McBottomBarItem
import com.meucoach.core.designsystem.component.TourHeroRoute
import com.meucoach.core.designsystem.component.TourPhoneFrame
import com.meucoach.core.designsystem.component.TourTabMap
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
class TourComponentsScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun tourComponentsDark() {
        capture(darkTheme = true, file = "src/test/screenshots/tour-components-dark.png")
    }

    @Test
    fun tourComponentsLight() {
        capture(darkTheme = false, file = "src/test/screenshots/tour-components-light.png")
    }

    private fun capture(darkTheme: Boolean, file: String) {
        compose.setContent {
            McTheme(darkTheme = darkTheme) {
                Column {
                    TourPhoneFrame {
                        TourHeroRoute()
                    }
                    TourTabMap(
                        items = listOf(
                            McBottomBarItem("today", "Hoje", Icons.Outlined.WbSunny),
                            McBottomBarItem(
                                "activities",
                                "Corridas",
                                Icons.AutoMirrored.Outlined.DirectionsRun,
                            ),
                            McBottomBarItem("coach", "Coach", Icons.Outlined.AutoAwesome),
                            McBottomBarItem(
                                "trends",
                                "Tendências",
                                Icons.AutoMirrored.Outlined.ShowChart,
                            ),
                            McBottomBarItem("health", "Saúde", Icons.Outlined.MonitorHeart),
                        ),
                        selectedRoute = "coach",
                        onSelect = {},
                    )
                    Text(text = "Fim dos componentes do tour.")
                }
            }
        }

        compose.waitForIdle()
        compose.onRoot().captureRoboImage(file)
    }
}
