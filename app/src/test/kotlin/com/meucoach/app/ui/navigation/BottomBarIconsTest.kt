package com.meucoach.app.ui.navigation

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.meucoach.app.destinations
import com.meucoach.core.designsystem.component.McBottomBar
import com.meucoach.core.designsystem.component.McBottomBarItem
import com.meucoach.core.designsystem.theme.McTheme
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * UX-HOJE-17: ícones da bottom bar consistentes.
 *
 * Regressão: os 5 destinos usam a família outlined (sem fill misturado),
 * cada tab mantém seu label (reconhecimento do ícone de Saúde via "Saúde")
 * e as rotas são únicas. A evidência de "corrida sólida" não reproduz no
 * código — todos os vetores já são outlined.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BottomBarIconsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `all destination icons come from the outlined family`() {
        assertThat(destinations).hasSize(5)
        destinations.forEach { destination ->
            assertThat(destination.icon.name)
                .`as`("icon for ${destination.route}")
                .contains("Outlined")
        }
    }

    @Test
    fun `every tab keeps its label for recognition`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                McBottomBar(
                    items = destinations.map { destination ->
                        McBottomBarItem(
                            route = destination.route,
                            label = destination.label,
                            icon = destination.icon,
                        )
                    },
                    selectedRoute = "coach",
                    onSelect = {},
                )
            }
        }

        destinations.forEach { destination ->
            compose.onNodeWithText(destination.label).assertExists()
        }
        compose.onNodeWithText("Saúde").assertExists()
    }

    @Test
    fun `routes are unique`() {
        val routes = destinations.map { it.route }
        assertThat(routes).doesNotHaveDuplicates()
    }
}
