package com.meucoach.app.ui.today

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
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
 * UX-HOJE-20: a barra do POR QUÊ acompanha a altura do bloco.
 *
 * A barra lima é identidade (§0.4), mas a altura fixa (42 dp) parecia
 * cortada com rationale de 2 e 4 linhas. Ela preenche a altura intrínseca
 * do bloco ([today-why-open]) em qualquer tamanho de rationale.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayWhyBarTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 11, 4)

    @Test
    fun `bar spans a short rationale block`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        workout = demoTodayUiState(today).workout.copy(
                            workout = demoTodayUiState(today).workout.workout.copy(rationale = "Base leve."),
                        ),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("POR QUÊ"))

        val density = compose.density
        val rowHeight = with(density) {
            compose.onNodeWithTag("today-why-open", useUnmergedTree = true)
                .fetchSemanticsNode().size.height.toDp()
        }
        val barHeight = with(density) {
            compose.onNodeWithTag("today-why-bar", useUnmergedTree = true)
                .fetchSemanticsNode().size.height.toDp()
        }
        assertThat(barHeight).isEqualTo(rowHeight)
    }

    @Test
    fun `bar spans a long rationale block`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("POR QUÊ"))

        val density = compose.density
        val rowHeight = with(density) {
            compose.onNodeWithTag("today-why-open", useUnmergedTree = true)
                .fetchSemanticsNode().size.height.toDp()
        }
        val barHeight = with(density) {
            compose.onNodeWithTag("today-why-bar", useUnmergedTree = true)
                .fetchSemanticsNode().size.height.toDp()
        }
        assertThat(barHeight).isEqualTo(rowHeight)
        assertThat(barHeight.value).isGreaterThan(42f)
    }
}
