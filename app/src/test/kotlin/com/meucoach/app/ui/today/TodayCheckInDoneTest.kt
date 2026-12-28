package com.meucoach.app.ui.today

import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.theme.McTheme
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * UX-HOJE-16: check-in concluído sem superfície accent e com affordance única.
 *
 * Estado concluído usa superfície padrão/inset + ícone de sucesso e tinta sutil;
 * um único alvo de toque (só o link "Revisar"); título "Check-in de hoje" com check.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayCheckInDoneTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 11, 2)

    @Test
    fun `done title is Check-in de hoje with success icon`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        readiness = demoTodayUiState(today).readiness.copy(hasCheckedIn = true),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Sono, fadiga, dor e estresse registrados."))
        compose.onNodeWithText("Check-in de hoje").assertIsDisplayed()
        compose.onNodeWithText("Check-in feito hoje").assertDoesNotExist()
        compose.onNodeWithTag("checkin-done-icon", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `done card uses neutral surface not accent`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        readiness = demoTodayUiState(today).readiness.copy(hasCheckedIn = true),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Sono, fadiga, dor e estresse registrados."))
        compose.onNodeWithTag("checkin-card-done").assertIsDisplayed()
        compose.onNodeWithTag("checkin-card-accent").assertDoesNotExist()
    }

    @Test
    fun `done keeps a single 48dp secondary action`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        readiness = demoTodayUiState(today).readiness.copy(hasCheckedIn = true),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Sono, fadiga, dor e estresse registrados."))
        compose.onNodeWithText("Revisar").assertIsDisplayed()
        // Navegação com seta (política P1-10) e alvo de 48 dp.
        compose.onNodeWithTag("checkin-action", useUnmergedTree = true).assertIsDisplayed()
        val node = compose.onNodeWithTag("checkin-action", useUnmergedTree = true).fetchSemanticsNode()
        val heightDp = with(compose.density) { node.size.height.toDp() }
        assertThat(heightDp).isGreaterThanOrEqualTo(48.dp)
        // O card em si não é clicável: alvo único é o link.
        compose.onNodeWithTag("checkin-card-done", useUnmergedTree = true)
            .assertHasNoClickAction()
    }

    @Test
    fun `pending lives in the readiness callout without a standalone card`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        readiness = demoTodayUiState(today).readiness.copy(hasCheckedIn = false),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Falta o check-in de hoje"))
        compose.onNodeWithTag("readiness-checkin-pending").assertIsDisplayed()
        compose.onNodeWithTag("checkin-card-pending").assertDoesNotExist()
    }
}
