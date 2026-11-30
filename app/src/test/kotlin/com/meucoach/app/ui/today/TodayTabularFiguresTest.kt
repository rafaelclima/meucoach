package com.meucoach.app.ui.today

import com.meucoach.core.designsystem.theme.McTextStyles
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * UX-HOJE-18: figuras tabulares nos números do Hoje.
 *
 * Durações do plano usam [PlanDurationTextStyle] (caption + tnum) para
 * alinhar a comparação vertical; metric/McStat/WorkoutMetric/deltas e
 * display já têm tnum (travados aqui como regressão) e o caption global
 * segue proporcional (sem mudança global de estilo).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TodayTabularFiguresTest {

    @Test
    fun `plan durations use tabular figures`() {
        assertThat(PlanDurationTextStyle.fontFeatureSettings).isEqualTo("tnum")
    }

    @Test
    fun `metric family keeps tabular figures`() {
        listOf(
            McTextStyles.metric,
            McTextStyles.metricHero,
            McTextStyles.metricSmall,
            McTextStyles.overline,
        ).forEach { style ->
            assertThat(style.fontFeatureSettings).isEqualTo("tnum")
        }
    }

    @Test
    fun `display keeps tabular figures with tight spacing`() {
        // Display usa -0.03em aprox. (DESIGN_SYSTEM.md §4.2); tnum nunca some.
        assertThat(McTextStyles.metric.fontFeatureSettings).isEqualTo("tnum")
        assertThat(McTextStyles.metric.letterSpacing.value).isLessThan(0f)
    }

    @Test
    fun `caption stays proportional by default`() {
        // Sem mudança global: só os pontos numéricos usam a variante tnum.
        assertThat(McTextStyles.caption.fontFeatureSettings).isNotEqualTo("tnum")
    }
}
