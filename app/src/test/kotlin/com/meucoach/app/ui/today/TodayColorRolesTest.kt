package com.meucoach.app.ui.today

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertAny
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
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

/**
 * UX-HOJE-13: matriz de papéis de cor. Lima é ação/seleção/progresso, nunca texto decorativo;
 * `warning` é atenção (balanço negativo); fase usa fundo `accentSoft` com texto neutro.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayColorRolesTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = java.time.LocalDate.of(2026, 11, 4)
    private val normal = Color(0xFFF4F6F7)
    private val alert = Color(0xFFFFB454)

    @Test
    fun `negative balance uses the alert color`() {
        assertThat(loadBalanceColor(tsb = -7, normal = normal, alert = alert)).isEqualTo(alert)
        assertThat(loadBalanceColor(tsb = -1, normal = normal, alert = alert)).isEqualTo(alert)
    }

    @Test
    fun `absent zero or positive balance uses the neutral color`() {
        assertThat(loadBalanceColor(tsb = null, normal = normal, alert = alert)).isEqualTo(normal)
        assertThat(loadBalanceColor(tsb = 0, normal = normal, alert = alert)).isEqualTo(normal)
        assertThat(loadBalanceColor(tsb = 5, normal = normal, alert = alert)).isEqualTo(normal)
    }

    @Test
    fun `neutral text on phase surface meets AA`() {
        // Texto dos pills de fase/evento sobre accentSoft, nas duas marcas.
        assertThat(contrast("#F4F6F7", "#2A3310")).isGreaterThanOrEqualTo(4.5)
        assertThat(contrast("#0A0B0D", "#F1FBCB")).isGreaterThanOrEqualTo(4.5)
    }

    @Test
    fun `tertiary text on dark elevated surface meets AA`() {
        // textTertiary escuro #7F8895 sobre surfaceElevated #191C21 (≈4,76:1, margem fina).
        assertThat(contrast("#7F8895", "#191C21")).isGreaterThanOrEqualTo(4.5)
    }

    @Test
    fun `success on light inset surface meets AA`() {
        // success claro #1F7A4D sobre surfaceInset #F1F3F5 (≈4,78:1, margem fina).
        assertThat(contrast("#1F7A4D", "#F1F3F5")).isGreaterThanOrEqualTo(4.5)
    }

    @Test
    fun `accent text token meets AA where raw accent fails`() {
        // accentText claro #4F6600 sobre branco (≈6,50:1); o lima bruto #D8FF3E sobre branco é 1,15:1.
        assertThat(contrast("#4F6600", "#FFFFFF")).isGreaterThanOrEqualTo(4.5)
        // No escuro, accentText é o próprio lima sobre surface #121418 (≈16,1:1).
        assertThat(contrast("#D8FF3E", "#121418")).isGreaterThanOrEqualTo(4.5)
    }

    @Test
    fun `check-in callout title and body meet AA on accentSoft`() {
        // Título em textPrimary e corpo em textSecondary sobre accentSoft, nas duas marcas.
        assertThat(contrast("#F4F6F7", "#2A3310")).isGreaterThanOrEqualTo(4.5)
        assertThat(contrast("#A2A9B0", "#2A3310")).isGreaterThanOrEqualTo(4.5)
        assertThat(contrast("#0A0B0D", "#F1FBCB")).isGreaterThanOrEqualTo(4.5)
        assertThat(contrast("#5C646D", "#F1FBCB")).isGreaterThanOrEqualTo(4.5)
    }

    @Test
    fun `phase pill carries text not only color`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(
                            plan = com.meucoach.core.domain.prescription.WeeklyPlan(
                                weekStart = today.minusDays(today.dayOfWeek.value - 1L),
                                sessions = emptyList(),
                                weeklyMinutes = 0,
                                longRunMinutes = null,
                                qualityCount = 0,
                                rationale = "Semana leve.",
                                confidence = com.meucoach.core.model.DataConfidence.MEDIUM,
                                ruleIds = listOf("R-ZONE-01"),
                                evidenceIds = listOf("EV-SEILER-2010"),
                            ),
                            cycleOverview = CycleOverviewFixtures.overview(),
                        ),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("cycle-summary"))
        compose.onNodeWithTag("cycle-summary").assertIsDisplayed()
    }

    @Test
    fun `check-in action follows the navigation policy`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Check-in de hoje"))
        // Navegação com seta (lacuna da P1-10 corrigida na matriz) e alvo de 48 dp.
        compose.onAllNodes(hasTestTag("mc-link-arrow"), useUnmergedTree = true)
            .assertAny(hasAnyAncestor(hasTestTag("checkin-action")))
        val node = compose.onNodeWithTag("checkin-action", useUnmergedTree = true).fetchSemanticsNode()
        val heightDp = with(compose.density) { node.size.height.toDp() }
        assertThat(heightDp).isGreaterThanOrEqualTo(48.dp)
    }

    @Test
    fun `why link is exposed as text`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Por que este treino?"))
        compose.onNodeWithText("Por que este treino?").assertIsDisplayed()
        compose.onNodeWithTag("today-why-open").assertIsDisplayed()
    }

    private fun contrast(foreground: String, background: String): Double {
        fun channel(hex: String, start: Int): Double {
            val v = hex.substring(start, start + 2).toInt(16) / 255.0
            return if (v <= 0.03928) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
        }
        fun luminance(hex: String): Double {
            val r = channel(hex, 1)
            val g = channel(hex, 3)
            val b = channel(hex, 5)
            return 0.2126 * r + 0.7152 * g + 0.0722 * b
        }
        val l1 = luminance(foreground)
        val l2 = luminance(background)
        val (lighter, darker) = if (l1 > l2) l1 to l2 else l2 to l1
        return (lighter + 0.05) / (darker + 0.05)
    }
}
