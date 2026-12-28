package com.meucoach.app.ui.today

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import com.meucoach.core.designsystem.theme.McTextStyles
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
 * UX-HOJE-12: métricas Base/Fadiga/Balanço com unidade explícita, hints curtos cuja
 * unidade nunca quebra de linha, colunas equilibradas com divisores e numerais tabulares.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayLoadMetricsTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 11, 4)

    private fun setContent() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = demoTodayUiState(today))
            }
        }
    }

    @Test
    fun `metrics carry an explicit carga unit`() {
        setContent()
        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("CARGA DA SEMANA"))
        compose.onNodeWithText("BASE").assertIsDisplayed()
        compose.onNodeWithText("FADIGA").assertIsDisplayed()
        compose.onNodeWithText("BALANÇO").assertIsDisplayed()
        // Uma linha "carga" por coluna, em linha própria abaixo do valor.
        compose.onAllNodesWithText("carga", substring = false).assertCountEquals(3)
    }

    @Test
    fun `hints are short and keep number and unit together`() {
        setContent()
        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("CARGA DA SEMANA"))
        // Espaço inquebrável entre número e "d": a unidade nunca quebra de linha.
        compose.onNodeWithText("média 42\u00A0d").assertTextEquals("média 42\u00A0d")
        compose.onNodeWithText("média 7\u00A0d").assertTextEquals("média 7\u00A0d")
        compose.onNodeWithText("base − fadiga").assertIsDisplayed()
        compose.onAllNodesWithText("média/dia", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("42 dias", substring = false).assertCountEquals(0)
        compose.onAllNodesWithText("recuperação (base", substring = true).assertCountEquals(0)
    }

    @Test
    fun `columns share dividers in a single metrics row`() {
        setContent()
        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("CARGA DA SEMANA"))
        compose.onNodeWithTag("load-metrics").assertIsDisplayed()
        compose.onAllNodesWithTag("load-metrics-divider").assertCountEquals(2)
    }

    @Test
    fun `hints stay visible at 200 percent`() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                McTheme(darkTheme = true) {
                    TodayScreen(onMissingProfile = {}, state = demoTodayUiState(today))
                }
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("CARGA DA SEMANA"))
        list.performScrollToNode(hasText("média 42\u00A0d"))
        compose.onNodeWithText("média 42\u00A0d").assertIsDisplayed()
        compose.onNodeWithText("média 7\u00A0d").assertIsDisplayed()
        compose.onNodeWithText("base − fadiga").assertIsDisplayed()
        compose.onAllNodesWithText("carga", substring = false).assertCountEquals(3)
    }

    @Test
    fun `values use tabular figures`() {
        // Os números das métricas (metric) e os rótulos (overline) são tabulares; o caption
        // dos hints segue o estilo global e fica fora desta fatia.
        assertThat(McTextStyles.metric.fontFeatureSettings).isEqualTo("tnum")
        assertThat(McTextStyles.overline.fontFeatureSettings).isEqualTo("tnum")
    }
}
