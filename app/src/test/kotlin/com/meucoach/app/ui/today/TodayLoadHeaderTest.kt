package com.meucoach.app.ui.today

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import com.meucoach.core.designsystem.theme.McTheme
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayLoadHeaderTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `number is the hero and the delta sits below on one line at 200 percent`() {
        setLoadState(acwr = 1.42)

        val header = bounds("today-load-header")
        val value = bounds("today-load-value")
        val unit = bounds("today-load-unit")
        val delta = bounds("today-load-delta")

        // Number and unit share a line: the unit is to the right and inside the
        // number's vertical band, never over it.
        assertThat(unit.left).isGreaterThanOrEqualTo(value.right)
        assertThat(unit.top).isGreaterThanOrEqualTo(value.top - 1f)
        assertThat(unit.bottom).isLessThanOrEqualTo(value.bottom + 1f)

        // The delta is a separate line below both, so it cannot squeeze the hero.
        assertThat(delta.top).isGreaterThanOrEqualTo(value.bottom)
        assertThat(delta.top).isGreaterThanOrEqualTo(unit.bottom)
        assertThat(header.top).isLessThanOrEqualTo(value.top)
        assertThat(header.bottom).isGreaterThanOrEqualTo(delta.bottom)

        // The number stays the largest element of the header.
        assertThat(value.height).isGreaterThan(unit.height)
        assertThat(value.height).isGreaterThan(delta.height)

        val layout = textLayout("1,42× vs. 4 sem")
        assertThat(layout.lineCount).isEqualTo(1)
        assertThat(layout.layoutInput.maxLines).isEqualTo(1)
        assertThat(layout.layoutInput.softWrap).isFalse()
        assertThat(layout.layoutInput.overflow).isEqualTo(TextOverflow.Ellipsis)
        assertThat(layout.layoutInput.style.fontFeatureSettings).isEqualTo("tnum")

        compose
            .onNodeWithContentDescription(
                "Carga dos últimos 7 dias: 1,42 vezes a média das 4 semanas anteriores.",
            )
            .assertIsDisplayed()
        compose.onAllNodesWithText("Aumento", substring = true).assertCountEquals(0)

        val heightDp = with(deltaNode().layoutInfo.density) { delta.height.toDp() }
        assertThat(heightDp.value).isBetween(28f, 36.5f)
    }

    @Test
    fun `delta keeps direction and meaning without turning colour into the verdict`() {
        setLoadState(acwr = 0.91)

        compose.onNodeWithText("0,91× vs. 4 sem").assertIsDisplayed()
        compose
            .onNodeWithContentDescription(
                "Carga dos últimos 7 dias: 0,91 vez a média das 4 semanas anteriores.",
            )
            .assertIsDisplayed()
    }

    @Test
    fun `calibration stays a neutral one-line chip with a readable description`() {
        setLoadState(acwr = 1.6, acwrReliable = false)

        compose.onNodeWithText("Carga em calibração").assertIsDisplayed()
        compose
            .onNodeWithContentDescription(
                "Carga em calibração: histórico de 28 dias ainda insuficiente.",
            )
            .assertIsDisplayed()
        compose.onAllNodesWithText("Aumento", substring = true).assertCountEquals(0)
    }

    @Test
    fun `a long delta never wraps and keeps the full value in the description`() {
        setLoadState(acwr = 1234.56)

        val layout = textLayout("1234,56× vs. 4 sem")
        assertThat(layout.lineCount).isEqualTo(1)
        assertThat(layout.layoutInput.maxLines).isEqualTo(1)
        assertThat(layout.layoutInput.softWrap).isFalse()
        assertThat(layout.layoutInput.overflow).isEqualTo(TextOverflow.Ellipsis)

        val header = bounds("today-load-header")
        val delta = bounds("today-load-delta")
        assertThat(delta.right).isLessThanOrEqualTo(header.right + 1f)
        assertThat(delta.top).isGreaterThanOrEqualTo(bounds("today-load-value").bottom)

        compose
            .onNodeWithContentDescription(
                "Carga dos últimos 7 dias: 1234,56 vezes a média das 4 semanas anteriores.",
            )
            .assertIsDisplayed()
    }

    private fun setLoadState(acwr: Double, acwrReliable: Boolean = true) {
        val today = LocalDate.of(2026, 11, 2)
        val state = demoTodayUiState(today).copy(
            load = demoTodayUiState(today).load.copy(
                weeklyLoadKm = 11.31,
                acwr = acwr,
                acwrReliable = acwrReliable,
                ctl = null,
                atl = null,
                tsb = null,
                days = emptyList(),
            ),
        )
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                McTheme(darkTheme = true) {
                    TodayScreen(onMissingProfile = {}, state = state)
                }
            }
        }
        compose.onNodeWithTag("today-list").performScrollToNode(hasText("CARGA DA SEMANA"))
        // UX-HOJE-05 encurtou o card do treino; o scroll mínimo até o título
        // pode deixar o delta fora do viewport em 200%. Rola até o fim do card
        // para garantir que valor/unidade/delta estejam compostos e visíveis.
        compose.onNodeWithTag("today-list").performScrollToNode(hasText("Ver tendências"))
    }

    private fun bounds(tag: String): Rect = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    private fun deltaNode() = compose.onNodeWithTag("today-load-delta").fetchSemanticsNode()

    private fun textLayout(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        val node = compose
            .onNodeWithText(text, useUnmergedTree = true)
            .fetchSemanticsNode()
        val action = checkNotNull(node.config[SemanticsActions.GetTextLayoutResult]).action
        checkNotNull(action).invoke(results)
        assertThat(results).hasSize(1)
        return results.single()
    }
}
