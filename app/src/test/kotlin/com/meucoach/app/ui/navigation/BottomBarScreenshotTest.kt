package com.meucoach.app.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.meucoach.app.destinations
import com.meucoach.core.designsystem.component.McBottomBar
import com.meucoach.core.designsystem.component.McBottomBarItem
import com.meucoach.core.designsystem.theme.McTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.within
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BottomBarScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val items = destinations.map { destination ->
        McBottomBarItem(
            route = destination.route,
            label = destination.label,
            icon = destination.icon,
        )
    }

    @Test
    fun bottomBarDark() {
        capture(darkTheme = true, file = "src/test/screenshots/bottom-bar-dark.png")
    }

    @Test
    fun bottomBarLight() {
        capture(darkTheme = false, file = "src/test/screenshots/bottom-bar-light.png")
    }

    @Test
    fun bottomBarNarrow200Dark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/bottom-bar-narrow-200-dark.png",
            fontScale = 2f,
        )
    }

    @Test
    fun `bottom bar grows to fit two-line labels at 200 percent`() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                McTheme(darkTheme = true) {
                    McBottomBar(
                        items = items,
                        selectedRoute = "coach",
                        onSelect = {},
                    )
                }
            }
        }

        compose.onNodeWithTag("bottom-bar").assertHeightIsAtLeast(80.dp)
        destinations.forEach { destination ->
            compose.onNodeWithTag("bottom-bar-${destination.route}").assertExists()
        }
    }

    @Test
    fun `bottom bar stays compact at 56dp before insets`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                McBottomBar(
                    items = items,
                    selectedRoute = "coach",
                    onSelect = {},
                )
            }
        }

        // Revisão 25/12/2026: 56 dp de conteúdo + navigationBarsPadding (inset do
        // sistema). No Robolectric o inset é 0, então o nó mede só o conteúdo.
        // Acessibilidade plena (200% e TalkBack) fica como follow-up documentado.
        compose.onNodeWithTag("bottom-bar").assertHeightIsAtLeast(56.dp)
        val density = compose.density.density
        val barHeightDp = compose.onNodeWithTag("bottom-bar").fetchSemanticsNode().size.height / density
        assertThat(barHeightDp).isBetween(56f, 60f)
        destinations.forEach { destination ->
            compose.onNodeWithTag("bottom-bar-${destination.route}").assertHeightIsAtLeast(48.dp)
            compose.onNodeWithTag("bottom-bar-${destination.route}").assertWidthIsAtLeast(48.dp)
        }
    }

    @Test
    fun `floating pill keeps side and bottom margins`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    McBottomBar(
                        items = items,
                        selectedRoute = "coach",
                        onSelect = {},
                    )
                }
            }
        }

        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val bar = compose.onNodeWithTag("bottom-bar").fetchSemanticsNode().boundsInRoot
        val density = compose.density.density
        assertThat(bar.left / density).isCloseTo(12f, within(1f))
        assertThat((root.right - bar.right) / density).isCloseTo(12f, within(1f))
        assertThat((root.bottom - bar.bottom) / density).isCloseTo(12f, within(1f))
    }

    @Test
    fun `labels stay visible with two lines at 200 percent`() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                McTheme(darkTheme = true) {
                    McBottomBar(
                        items = items,
                        selectedRoute = "coach",
                        onSelect = {},
                    )
                }
            }
        }

        // “Tendências” é o label mais longo: em 200% ele pode quebrar em 2 linhas,
        // mas não pode sumir nem ser cortado para fora da barra.
        destinations.forEach { destination ->
            compose.onNodeWithTag("bottom-bar-${destination.route}").assertIsDisplayed()
        }
        compose.onNodeWithText("Tendências", substring = true).assertIsDisplayed()
    }

    @Test
    fun `coach is selected and every tab is reachable`() {
        var selected: String? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                McBottomBar(
                    items = items,
                    selectedRoute = "coach",
                    onSelect = { selected = it },
                )
            }
        }

        destinations.forEach { destination ->
            compose.onNodeWithTag("bottom-bar-${destination.route}").assertExists()
        }
        compose.onNodeWithTag("bottom-bar-coach").assertIsSelected()

        compose.onNodeWithTag("bottom-bar-today").performClick()
        assertThat(selected).isEqualTo("today")
    }

    private fun capture(darkTheme: Boolean, file: String, fontScale: Float = 1f) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = fontScale),
            ) {
                McTheme(darkTheme = darkTheme) {
                    val colors = McTheme.colors
                    val hazeState = rememberHazeState()
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.background),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .hazeSource(hazeState)
                                .verticalScroll(rememberScrollState())
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "Hoje",
                                style = MaterialTheme.typography.headlineLarge,
                                color = colors.textPrimary,
                            )
                            val swatches = listOf(
                                colors.surface,
                                colors.surfaceElevated,
                                colors.accentSoft,
                                colors.coralSoft,
                            )
                            repeat(10) { index ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(84.dp)
                                        .background(
                                            color = swatches[index % swatches.size],
                                            shape = RoundedCornerShape(24.dp),
                                        ),
                                )
                            }
                        }
                        McBottomBar(
                            items = items,
                            selectedRoute = "coach",
                            onSelect = {},
                            hazeState = hazeState,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        }

        compose.onRoot().captureRoboImage(file)
    }
}
