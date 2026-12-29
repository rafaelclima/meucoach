package com.meucoach.app.ui.today

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.model.DataConfidence
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * O bloco inline POR QUÊ (com rationale sempre visível e barra de altura
 * variável) virou uma linha compacta "Por que este treino?" de 48 dp que abre
 * o sheet de explicação — menos ruído no card, detalhe sob demanda.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayWhyBarTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 11, 4)

    @Test
    fun `why entry is a compact 48dp link without inline rationale`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("today-why-open"))

        compose.onNodeWithTag("today-why-open").assertIsDisplayed()
        compose.onNodeWithText("Por que este treino?").assertIsDisplayed()
        compose.onNodeWithText("POR QUÊ").assertDoesNotExist()
        compose.onNodeWithTag("today-why-bar", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("today-why-preview", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Base aeróbica", substring = true).assertDoesNotExist()

        val density = compose.density
        val heightDp = with(density) {
            compose.onNodeWithTag("today-why-open", useUnmergedTree = true)
                .fetchSemanticsNode().size.height.toDp()
        }
        assertThat(heightDp).isGreaterThanOrEqualTo(48.dp)
    }

    @Test
    fun `long rationale stays hidden until the explanation sheet opens`() {
        val demo = demoTodayUiState(today)
        val state = demo.copy(
            workout = demo.workout.copy(
                explanation = TodayExplanationUi(
                    rationale = demo.workout.workout.rationale,
                    confidence = DataConfidence.MEDIUM,
                    usedData = listOf("Check-in de hoje"),
                    missingData = emptyList(),
                    rules = emptyList(),
                    evidence = emptyList(),
                ),
            ),
        )
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = state,
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Por que este treino?"))
        compose.onNodeWithText("Base aeróbica", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("today-why-open").performClick()
        compose.onNodeWithTag("explanation-title").assertIsDisplayed()
        compose.onNodeWithText("Base aeróbica", substring = true).assertIsDisplayed()
    }
}
