package com.meucoach.app.ui.trends

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.trends.ComparisonPeriod
import com.meucoach.core.domain.trends.PeriodComparisonCalculator
import com.meucoach.core.domain.trends.PeriodSummary
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.Distance
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sex
import com.meucoach.core.model.Sport
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

private const val COMPARE_ERROR = "Não foi possível comparar seus períodos. Tente de novo."

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PeriodComparisonScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `shows loading with the back action available`() {
        var back = false
        setContent(PeriodComparisonUiState(), onBack = { back = true })

        compose.onNodeWithTag("compare-loading").assertIsDisplayed()
        compose.onNodeWithTag("compare-back").performClick()

        assertThat(back).isTrue()
    }

    @Test
    fun `shows an error card and retries when the comparison fails without a previous state`() {
        var retried = 0
        setContent(
            PeriodComparisonUiState(isLoading = false, errorMessage = COMPARE_ERROR),
            onRetry = { retried++ },
        )

        compose.onNodeWithTag("compare-error-card").assertIsDisplayed()
        compose.onNodeWithText(COMPARE_ERROR).assertIsDisplayed()
        compose.onNodeWithText("Perfil não configurado").assertDoesNotExist()
        compose.onNodeWithText("Ainda não há corridas para comparar").assertDoesNotExist()
        compose.onNodeWithTag("compare-error-retry").performClick()

        assertThat(retried).isEqualTo(1)
    }

    @Test
    fun `keeps the comparison content and shows the error card when a refresh fails`() {
        var retried = 0
        setContent(
            readyState().copy(errorMessage = COMPARE_ERROR),
            onRetry = { retried++ },
        )

        compose.onNodeWithTag("compare-list").assertIsDisplayed()
        compose.onNodeWithTag("compare-error-card").assertIsDisplayed()
        compose.onNodeWithText(COMPARE_ERROR).assertIsDisplayed()
        compose.onNodeWithTag("compare-error-retry").performClick()

        assertThat(retried).isEqualTo(1)
        val list = compose.onNodeWithTag("compare-list")
        list.performScrollToNode(hasTestTag("compare-hero"))
        compose.onNodeWithTag("compare-hero-value").assertIsDisplayed()
    }

    @Test
    fun `does not show the error card without a failure`() {
        setContent(readyState())

        compose.onNodeWithTag("compare-error-card").assertDoesNotExist()
    }

    @Test
    fun `shows an honest empty state without a profile`() {
        setContent(PeriodComparisonUiState(isLoading = false))

        compose.onNodeWithText("Perfil não configurado").assertIsDisplayed()
    }

    @Test
    fun `shows an honest empty state without running activities`() {
        setContent(
            PeriodComparisonUiState(
                isLoading = false,
                profile = profile(),
            ),
        )

        compose.onNodeWithText("Ainda não há corridas para comparar").assertIsDisplayed()
        compose.onNodeWithText("Seus dados ficam só neste aparelho.", substring = true).assertIsDisplayed()
    }

    @Test
    fun `shows hero, charts and comparison cards with accessible descriptions`() {
        setContent(readyState())

        compose.onNodeWithText("EVOLUÇÃO").assertIsDisplayed()
        compose.onNodeWithText("Comparar períodos").assertIsDisplayed()
        compose.onNodeWithText("Fevereiro").assertIsDisplayed()
        compose.onNodeWithText("Maio").assertIsDisplayed()
        compose.onNodeWithText("2026 · começou em 3 fev · 26 dias registrados").assertIsDisplayed()
        compose.onNodeWithText("2026 · em andamento · até 25 mai").assertIsDisplayed()
        compose.onNodeWithText(
            "A é a base e B é comparado a A. Toque em um período para escolher outro mês.",
        ).assertDoesNotExist()

        val list = compose.onNodeWithTag("compare-list")
        list.performScrollToNode(hasTestTag("compare-hero"))
        compose.onNodeWithTag("compare-hero-value").assertIsDisplayed()
        compose.onNodeWithText("36,0 km").assertIsDisplayed()
        compose.onNodeWithContentDescription("Maio contra Fevereiro: +97% por semana.").assertExists()
        compose.onNodeWithText("+97% por semana").assertExists()
        compose.onNodeWithText("diferença de +5,0 km/semana", substring = true).assertExists()
        list.performScrollToNode(hasTestTag("compare-summary-card"))
        compose.onNodeWithTag("compare-summary-card").assertIsDisplayed()
        compose.onNodeWithText("O que mudou").assertIsDisplayed()
        compose.onAllNodesWithTag("compare-summary-row").assertCountEquals(4)
        compose.onNodeWithText("Volume por semana").assertExists()
        compose.onNodeWithText("FC média").assertExists()
        compose.onNodeWithText("Ritmo · Rua").assertExists()
        compose.onNodeWithText("Economia · Rua").assertExists()
        compose.onNodeWithText("Fev 5,1 km → Mai 10,1 km (até dia 25)").assertExists()
        compose.onNodeWithText("Fev 151 bpm → Mai 153 bpm").assertExists()
        compose.onNodeWithText("Fev 6:00 /km → Mai 5:30 /km").assertExists()
        compose.onNodeWithText("Fev 1,10 m/batimento → Mai 1,21 m/batimento").assertExists()
        compose.onNodeWithText("+5,0 km/semana").assertExists()
        compose.onNodeWithText("+2 bpm").assertExists()
        compose.onNodeWithText("−30 s/km").assertExists()
        compose.onNodeWithText("+0,11 m/b").assertExists()
        compose.onNodeWithContentDescription("FC média: Maio contra Fevereiro: +2 bpm.").assertExists()
        compose.onNode(
            hasText("Com FC:", substring = true) and hasAnyAncestor(hasTestTag("compare-summary-card")),
        ).assertDoesNotExist()
        compose.onNodeWithText("Ritmo · Esteira").assertDoesNotExist()
        compose.onNodeWithText("Economia · Esteira").assertDoesNotExist()

        list.performScrollToNode(hasTestTag("compare-partial-note"))
        compose.onNodeWithTag("compare-partial-note").assertIsDisplayed()
        compose.onNodeWithText(
            "Fevereiro começou em 03/02 (primeira corrida registrada); " +
                "as taxas por semana consideram só os dias desde então. " +
                "Maio está em andamento: entram só os dias até 25/05; " +
                "os volumes por semana normalizam pelos dias decorridos.",
        ).assertIsDisplayed()
        compose.onNode(
            hasTestTag("compare-partial-note") and hasAnyAncestor(hasTestTag("compare-periods-card")),
        ).assertDoesNotExist()

        list.performScrollToNode(hasTestTag("compare-evolution-card"))
        compose.onNodeWithTag("compare-evolution-card").assertIsDisplayed()
        compose.onNodeWithTag("compare-chart-legend").assertIsDisplayed()
        compose.onNodeWithContentDescription(
            "Distância por mês, em km. Fevereiro de 2026 (período A): 19,0 km; " +
                "Março de 2026: sem dado; Abril de 2026: sem dado; " +
                "Maio de 2026 (período B): 36,0 km.",
        ).assertExists()
        compose.onNodeWithTag("compare-chart-metric-runs").performClick()
        compose.onNodeWithContentDescription(
            "Corridas por mês, em corridas. Fevereiro de 2026 (período A): 4 corridas; " +
                "Março de 2026: 0 corridas; Abril de 2026: 0 corridas; " +
                "Maio de 2026 (período B): 5 corridas.",
        ).assertExists()
        compose.onNodeWithTag("compare-chart-metric-heart_rate").performClick()
        list.performScrollToNode(hasTestTag("compare-chart-axis-note"))
        compose.onNodeWithTag("compare-chart-axis-note").assertIsDisplayed()

        list.performScrollToNode(hasTestTag("compare-volume-card"))
        compose.onNodeWithContentDescription(
            "Distância total. Fevereiro de 2026: 19,0 km. Maio de 2026: 36,0 km.",
            substring = true,
        ).assertExists()
        compose.onNodeWithContentDescription(
            "Distância total. Fevereiro de 2026: 19,0 km. Maio de 2026: 36,0 km. " +
                "Diferença não exibida. Totais de janelas diferentes; a variação está na taxa por semana.",
            substring = true,
        ).assertExists()
        compose.onNodeWithContentDescription(
            "Totais de janelas diferentes; diferença não calculada.",
            substring = true,
        ).assertExists()
        compose.onNodeWithContentDescription(
            "Corridas. Fevereiro de 2026: 4. Maio de 2026: 5. Diferença: +1 corrida.",
            substring = true,
        ).assertExists()
        compose.onNodeWithText("Variação de", substring = true).assertDoesNotExist()

        list.performScrollToNode(hasTestTag("compare-intensity-card"))
        compose.onNodeWithContentDescription(
            "FC média. Fevereiro de 2026: 151 bpm. Maio de 2026: 153 bpm. Diferença: +2 bpm.",
            substring = true,
        ).assertExists()
        compose.onNode(
            hasText("Cobertura de", substring = true) and hasAnyAncestor(hasTestTag("compare-intensity-card")),
        ).assertDoesNotExist()
        list.performScrollToNode(hasTestTag("compare-modality-treadmill"))
        compose.onNodeWithTag("compare-modality-outdoor").assertExists()
        compose.onNodeWithTag("compare-modality-treadmill").assertIsDisplayed()

        list.performScrollToNode(hasTestTag("compare-economy-card"))
        compose.onNodeWithTag("compare-economy-card").assertIsDisplayed()
        compose.onNodeWithContentDescription("Economia em metros por batimento por mês.", substring = true)
            .assertExists()
        compose.onNodeWithTag("compare-economy-axis-note").assertIsDisplayed()
    }

    @Test
    fun `shows the honest empty economy state without pace and heart rate`() {
        val base = readyState()
        val noEconomy = base.copy(
            comparison = null,
            trajectory = emptyList(),
        )
        // Ready state requires a comparison; build a minimal pair without HR/pace directly via the domain.
        val runs = listOf(
            activity("feb", "2026-02-03T10:00:00Z", heartRate = null, paceSec = null),
        )
        val calculator = PeriodComparisonCalculator()
        val comparison = calculator.compare(
            runs,
            ComparisonPeriod.ofMonth(YearMonth.of(2026, 2)),
            ComparisonPeriod.ofMonth(YearMonth.of(2026, 5)),
            zoneId,
            today,
        )
        val summary: PeriodSummary = calculator.summarize(
            runs,
            ComparisonPeriod.ofMonth(YearMonth.of(2026, 2)),
            zoneId,
            today,
        )
        setContent(
            noEconomy.copy(
                comparison = comparison,
                trajectory = listOf(summary),
            ),
        )

        val list = compose.onNodeWithTag("compare-list")
        list.performScrollToNode(hasTestTag("compare-economy-card"))
        compose.onNodeWithTag("compare-economy-empty").assertIsDisplayed()
        compose.onNodeWithText("Sem corridas com pace e FC nos meses do gráfico.").assertIsDisplayed()
    }

    @Test
    fun `shows a single month without self comparison rows when A equals B`() {
        val runs = listOf(
            outdoor("feb-1", "2026-02-03T10:00:00Z", 5_000.0, 1_800, 360, 150),
            outdoor("feb-2", "2026-02-05T10:00:00Z", 5_000.0, 1_800, 360, 150),
            outdoor("feb-3", "2026-02-07T10:00:00Z", 5_000.0, 1_800, 360, 150),
        )
        val calculator = PeriodComparisonCalculator()
        val summary = calculator.summarize(
            runs,
            ComparisonPeriod.ofMonth(february),
            zoneId,
            today,
        )
        setContent(
            PeriodComparisonUiState(
                isLoading = false,
                profile = profile(),
                availableMonths = listOf(february),
                periodA = february,
                periodB = february,
                preset = PeriodComparisonPreset.SINCE_START,
                comparison = calculator.compare(
                    runs,
                    ComparisonPeriod.ofMonth(february),
                    ComparisonPeriod.ofMonth(february),
                    zoneId,
                    today,
                ),
                trajectory = listOf(summary),
                runsByMonth = mapOf(february to 3),
            ),
        )

        compose.onNodeWithText("Só há um mês de corridas registrado; compare quando houver outro.").assertExists()
        compose.onNodeWithTag("compare-summary-card").assertDoesNotExist()
        val list = compose.onNodeWithTag("compare-list")
        list.performScrollToNode(hasTestTag("compare-volume-card"))
        compose.onNodeWithText("Um só mês com corridas por enquanto.", substring = true).assertIsDisplayed()
        list.performScrollToNode(hasTestTag("compare-evolution-card"))
        compose.onNodeWithText("A e B · Fev").assertExists()
        list.performScrollToNode(hasTestTag("compare-chart-metric-duration"))
        compose.onNodeWithTag("compare-chart-metric-duration").performClick()
        compose.onNodeWithContentDescription(
            "Tempo por mês, em minutos. Fevereiro de 2026 (períodos A e B): 1h30.",
            substring = true,
        ).assertExists()
        list.performScrollToNode(hasTestTag("compare-intensity-card"))
        compose.onNodeWithText("Sem outro mês para comparar ritmo, FC e economia.").assertIsDisplayed()
    }

    @Test
    fun `opens month picker, reports the chosen month and closes`() {
        var picked: YearMonth? = null
        setContent(readyState(), onSelectPeriodA = { picked = it })

        compose.onNodeWithTag("compare-period-a").performClick()

        compose.onNodeWithText("Escolher período A").assertIsDisplayed()
        compose.onNodeWithText("Período B atual").assertExists()
        assertThat(
            compose.onAllNodesWithText("sem corridas registradas")
                .fetchSemanticsNodes(),
        ).hasSize(2)
        compose.onNodeWithTag("compare-month-2026-03").performClick()

        assertThat(picked).isEqualTo(YearMonth.of(2026, 3))
        compose.onNodeWithText("Escolher período A").assertDoesNotExist()
    }

    @Test
    fun `opens the B month picker and reports the chosen month of B`() {
        var pickedA: YearMonth? = null
        var pickedB: YearMonth? = null
        setContent(
            readyState(),
            onSelectPeriodA = { pickedA = it },
            onSelectPeriodB = { pickedB = it },
        )

        compose.onNodeWithTag("compare-period-b").performClick()

        compose.onNodeWithText("Escolher período B").assertIsDisplayed()
        compose.onNodeWithText("Período A atual").assertExists()
        compose.onNodeWithTag("compare-month-2026-02").assertIsNotEnabled()
        compose.onNodeWithTag("compare-month-2026-03").performClick()

        assertThat(pickedB).isEqualTo(YearMonth.of(2026, 3))
        assertThat(pickedA).isNull()
        compose.onNodeWithText("Escolher período B").assertDoesNotExist()
    }

    @Test
    fun `disables the other slot month in the month picker and ignores taps`() {
        var picked: YearMonth? = null
        setContent(readyState(), onSelectPeriodA = { picked = it })

        compose.onNodeWithTag("compare-period-a").performClick()
        compose.onNodeWithText("Escolher período A").assertIsDisplayed()
        compose.onNodeWithText("Período B atual").assertExists()

        compose.onNodeWithTag("compare-month-2026-05")
            .assertIsNotEnabled()
            .performClick()

        assertThat(picked).isNull()
        compose.onNodeWithText("Escolher período A").assertIsDisplayed()
    }

    @Test
    fun `dismisses the month picker and can open the other slot next`() {
        var pickedB: YearMonth? = null
        setContent(readyState(), onSelectPeriodB = { pickedB = it })

        compose.onNodeWithTag("compare-period-a").performClick()
        compose.onNodeWithText("Escolher período A").assertIsDisplayed()

        val closeSheet = ApplicationProvider.getApplicationContext<Context>()
            .getString(androidx.compose.ui.R.string.close_sheet)
        compose.onNodeWithContentDescription(closeSheet)
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()

        compose.onNodeWithText("Escolher período A").assertDoesNotExist()
        assertThat(pickedB).isNull()

        compose.onNodeWithTag("compare-period-b").performClick()
        compose.onNodeWithText("Escolher período B").assertIsDisplayed()
        compose.onNodeWithTag("compare-month-2026-03").performClick()

        assertThat(pickedB).isEqualTo(YearMonth.of(2026, 3))
    }

    @Test
    fun `presets are a radio segmented control and report the selected preset`() {
        var preset: PeriodComparisonPreset? = null
        var back = false
        setContent(
            readyState(),
            onBack = { back = true },
            onSelectPreset = { preset = it },
        )

        compose.onNodeWithText("1º mês × atual").assertIsDisplayed()
        compose.onNodeWithText("Desde o início").assertDoesNotExist()
        compose.onNodeWithTag("compare-preset-start")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assertIsSelected()
            .assertIsEnabled()
        compose.onNodeWithTag("compare-preset-month")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assertIsNotSelected()
            .assertIsEnabled()
        compose.onNodeWithTag("compare-preset-month").performClick()
        assertThat(preset).isEqualTo(PeriodComparisonPreset.MONTH_TO_MONTH)

        compose.onNodeWithTag("compare-preset-start").performClick()
        assertThat(preset).isEqualTo(PeriodComparisonPreset.SINCE_START)

        compose.onNodeWithTag("compare-back").performClick()
        assertThat(back).isTrue()
    }

    @Test
    fun `keeps both presets unselected when a custom month pair has no preset`() {
        setContent(readyState().copy(preset = null))

        compose.onNodeWithTag("compare-preset-start").assertIsNotSelected()
        compose.onNodeWithTag("compare-preset-month").assertIsNotSelected()
    }

    @Test
    fun `disables month to month preset with at most two months`() {
        var preset: PeriodComparisonPreset? = null
        val twoMonths = readyState().copy(availableMonths = listOf(may, february))
        setContent(twoMonths, onSelectPreset = { preset = it })

        compose.onNodeWithTag("compare-preset-month")
            .assertIsDisplayed()
            .assertIsNotEnabled()
            .assertIsNotSelected()
            .performClick()

        assertThat(preset).isNull()
        compose.onNodeWithTag("compare-preset-start").assertIsEnabled().assertIsSelected()
    }

    @Test
    fun `keeps the hero pill as a plain percent when B is a closed month`() {
        val runs = listOf(
            outdoor("feb-1", "2026-02-03T10:00:00Z", 5_000.0, 1_800, 360, 150),
            outdoor("feb-2", "2026-02-05T10:00:00Z", 5_000.0, 1_800, 360, 150),
            outdoor("apr-1", "2026-04-03T10:00:00Z", 8_000.0, 2_700, 330, 150),
            outdoor("apr-2", "2026-04-05T10:00:00Z", 8_000.0, 2_700, 330, 150),
            outdoor("apr-3", "2026-04-07T10:00:00Z", 8_000.0, 2_700, 330, 150),
        )
        val april = YearMonth.of(2026, 4)
        val calculator = PeriodComparisonCalculator()
        val comparison = calculator.compare(
            runs,
            ComparisonPeriod.ofMonth(february),
            ComparisonPeriod.ofMonth(april),
            zoneId,
            today,
        )
        val summary = calculator.summarize(runs, ComparisonPeriod.ofMonth(april), zoneId, today)
        setContent(
            PeriodComparisonUiState(
                isLoading = false,
                profile = profile(),
                availableMonths = listOf(april, YearMonth.of(2026, 3), february),
                periodA = february,
                periodB = april,
                preset = PeriodComparisonPreset.SINCE_START,
                comparison = comparison,
                trajectory = listOf(summary),
                runsByMonth = mapOf(february to 2, april to 3),
            ),
        )

        val list = compose.onNodeWithTag("compare-list")
        list.performScrollToNode(hasTestTag("compare-hero"))
        compose.onNodeWithContentDescription("Abril contra Fevereiro: +140%.").assertExists()
        compose.onNodeWithContentDescription("Abril contra Fevereiro: +140% por semana.").assertDoesNotExist()
    }

    @Test
    fun `opens the help sheet with the interpretation rules`() {
        setContent(readyState())
        val list = compose.onNodeWithTag("compare-list")
        list.performScrollToNode(hasTestTag("compare-help-button"))
        compose.onNodeWithTag("compare-help-button").performClick()

        compose.onNodeWithTag("compare-help-content").assertIsDisplayed()
        compose.onNodeWithText("Como ler a comparação").assertIsDisplayed()
        compose.onNodeWithText("Sem nota, meta ou julgamento.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Amostra pequena", substring = true).assertExists()
        compose.onNodeWithText("A é a base e B é comparado a A", substring = true).assertExists()
        compose.onNodeWithText("primeiro mês com corridas × o mês atual", substring = true).assertExists()
        compose.onNodeWithText("não é um acumulado desde o início", substring = true).assertExists()
        compose.onNodeWithText("Mês a mês usa o mês anterior × o atual", substring = true).assertExists()
        compose.onNodeWithText("Totais de janelas diferentes não têm delta", substring = true).assertExists()
        compose.onNodeWithText("pode ficar oculta em janela curta", substring = true).assertExists()
        compose.onNodeWithText("só é sinalizada quando está incompleta", substring = true).assertExists()
        compose.onNodeWithText("menos de 3 corridas comparáveis por período", substring = true).assertExists()
        compose.onNodeWithText(
            "corridas sem modalidade declarada ficam fora de rua e esteira",
            substring = true,
        ).assertExists()
        compose.onNodeWithText(
            "dado ausente em um dos períodos significa diferença não calculada",
            substring = true,
        ).assertExists()
        compose.onNodeWithText("Cada gráfico mostra uma métrica por vez", substring = true).assertExists()
        compose.onNodeWithText("compare condições parecidas", substring = true).assertExists()
    }

    @Test
    fun `shows an incomplete distance hero and suppresses the delta`() {
        val runs = listOf(
            outdoor("feb-1", "2026-02-01T10:00:00Z", 5_000.0, 1_800, 360, 150),
            outdoor("feb-2", "2026-02-03T10:00:00Z", 0.0, 1_800, 360, 150),
            outdoor("may-1", "2026-05-03T10:00:00Z", 5_000.0, 1_700, 340, 150),
            outdoor("may-2", "2026-05-05T10:00:00Z", 5_000.0, 1_700, 340, 150),
            outdoor("may-3", "2026-05-07T10:00:00Z", 5_000.0, 1_700, 340, 150),
        )
        setContent(comparisonState(runs))

        val list = compose.onNodeWithTag("compare-list")
        list.performScrollToNode(hasTestTag("compare-hero"))
        compose.onNodeWithTag("compare-hero-value").assertTextEquals("15,0 km")
        compose.onNodeWithText(
            "Fevereiro: 5,0 km · distância incompleta em um dos períodos; diferença não calculada.",
        ).assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Maio contra Fevereiro", substring = true)
            .assertCountEquals(0)

        list.performScrollToNode(hasTestTag("compare-volume-card"))
        compose.onAllNodesWithContentDescription(
            "Distância registrada em Fev 1 de 2 e Mai 3 de 3 corridas; diferença não calculada.",
            substring = true,
        ).assertCountEquals(3)
    }

    @Test
    fun `hides the raw delta when a partial month has a short weekly window`() {
        val runs = listOf(
            outdoor("apr-1", "2026-04-01T10:00:00Z", 5_000.0, 1_800, 360, 150),
            outdoor("apr-2", "2026-04-03T10:00:00Z", 5_000.0, 1_800, 360, 150),
            outdoor("may-1", "2026-05-03T10:00:00Z", 4_000.0, 1_500, 330, 150),
        )
        setContent(
            comparisonState(
                runs = runs,
                periodA = YearMonth.of(2026, 4),
                periodB = may,
                todayDate = LocalDate.of(2026, 5, 5),
            ),
        )

        val list = compose.onNodeWithTag("compare-list")
        list.performScrollToNode(hasTestTag("compare-partial-note"))
        compose.onNodeWithText(
            "Maio está em andamento: entram só os dias até 05/05; " +
                "por ser uma janela curta, a taxa por semana não é exibida.",
        ).assertIsDisplayed()

        list.performScrollToNode(hasTestTag("compare-hero"))
        compose.onNodeWithText(
            "Abril: 10,0 km · Maio até dia 5: 4,0 km · taxa por semana ainda não exibida.",
        ).assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Maio contra Abril", substring = true)
            .assertCountEquals(0)

        list.performScrollToNode(hasTestTag("compare-volume-card"))
        compose.onNodeWithContentDescription(
            "Taxa por semana não exibida: janela observável curta em Maio.",
            substring = true,
        ).assertExists()
    }

    @Test
    fun `shows a missing distance hero when period A has no distance`() {
        val runs = listOf(
            outdoor("feb-1", "2026-02-01T10:00:00Z", 0.0, 1_800, 360, 150),
            outdoor("may-1", "2026-05-03T10:00:00Z", 5_000.0, 1_700, 340, 150),
            outdoor("may-2", "2026-05-05T10:00:00Z", 5_000.0, 1_700, 340, 150),
            outdoor("may-3", "2026-05-07T10:00:00Z", 5_000.0, 1_700, 340, 150),
        )
        setContent(comparisonState(runs))

        val list = compose.onNodeWithTag("compare-list")
        list.performScrollToNode(hasTestTag("compare-hero"))
        compose.onNodeWithTag("compare-hero-value").assertTextEquals("15,0 km")
        compose.onNodeWithText("Sem distância registrada em Fevereiro para comparar.").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Maio contra Fevereiro", substring = true)
            .assertCountEquals(0)

        list.performScrollToNode(hasTestTag("compare-volume-card"))
        compose.onAllNodesWithContentDescription(
            "Distância registrada em Fev 0 de 1 e Mai 3 de 3 corridas; diferença não calculada.",
            substring = true,
        ).assertCountEquals(3)
        compose.onAllNodesWithContentDescription("Fevereiro de 2026: sem dado.", substring = true)
            .assertCountEquals(3)
    }

    @Test
    fun `shows a missing distance hero when period B has no distance`() {
        val runs = listOf(
            outdoor("feb-1", "2026-02-01T10:00:00Z", 5_000.0, 1_800, 360, 150),
            outdoor("feb-2", "2026-02-03T10:00:00Z", 5_000.0, 1_800, 360, 150),
            outdoor("feb-3", "2026-02-05T10:00:00Z", 5_000.0, 1_800, 360, 150),
            outdoor("may-1", "2026-05-03T10:00:00Z", 0.0, 1_500, 330, 150),
        )
        setContent(comparisonState(runs))

        val list = compose.onNodeWithTag("compare-list")
        list.performScrollToNode(hasTestTag("compare-hero"))
        compose.onNodeWithTag("compare-hero-value").assertTextEquals("—")
        compose.onNodeWithText("Sem distância registrada em Maio.").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Maio contra Fevereiro", substring = true)
            .assertCountEquals(0)

        list.performScrollToNode(hasTestTag("compare-volume-card"))
        compose.onAllNodesWithContentDescription(
            "Distância registrada em Fev 3 de 3 e Mai 0 de 1 corridas; diferença não calculada.",
            substring = true,
        ).assertCountEquals(3)
        compose.onAllNodesWithContentDescription("Maio de 2026: sem dado.", substring = true)
            .assertCountEquals(3)
    }

    @Test
    fun `shows a missing distance hero when neither period has distance`() {
        val runs = listOf(
            outdoor("feb-1", "2026-02-01T10:00:00Z", 0.0, 1_800, 360, 150),
            outdoor("may-1", "2026-05-03T10:00:00Z", 0.0, 1_800, 330, 150),
        )
        setContent(comparisonState(runs))

        val list = compose.onNodeWithTag("compare-list")
        list.performScrollToNode(hasTestTag("compare-hero"))
        compose.onNodeWithTag("compare-hero-value").assertTextEquals("—")
        compose.onNodeWithText("Sem distância registrada nos dois períodos.").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Maio contra Fevereiro", substring = true)
            .assertCountEquals(0)

        list.performScrollToNode(hasTestTag("compare-volume-card"))
        compose.onAllNodesWithContentDescription(
            "Distância registrada em Fev 0 de 1 e Mai 0 de 1 corridas; diferença não calculada.",
            substring = true,
        ).assertCountEquals(3)
        compose.onAllNodesWithContentDescription(
            "Fevereiro de 2026: sem dado. Maio de 2026: sem dado.",
            substring = true,
        ).assertCountEquals(3)
    }

    @Test
    fun `shows the summary fallback when no metric is comparable`() {
        val runs = listOf(
            outdoor("feb-1", "2026-02-01T10:00:00Z", 0.0, 1_800, 360, 150),
            outdoor("may-1", "2026-05-03T10:00:00Z", 0.0, 1_800, 330, 150),
        )
        setContent(comparisonState(runs))

        val list = compose.onNodeWithTag("compare-list")
        list.performScrollToNode(hasTestTag("compare-summary-card"))
        compose.onNodeWithTag("compare-summary-card").assertIsDisplayed()
        compose.onNodeWithText(
            "Sem métricas comparáveis nos dois períodos. Os valores, a cobertura e os avisos " +
                "estão nos cartões abaixo.",
        ).assertIsDisplayed()
    }

    @Test
    fun `shows structured summary rows with coverage notes only when a metric is incomplete`() {
        val april = YearMonth.of(2026, 4)
        val runs = listOf(
            outdoor("feb-1", "2026-02-03T10:00:00Z", 5_000.0, 1_800, 360, 150),
            outdoor("feb-2", "2026-02-05T10:00:00Z", 5_000.0, 1_800, 360, 152),
            outdoor("feb-3", "2026-02-07T10:00:00Z", 5_000.0, 1_800, 360, 148),
            activity("feb-no-hr", "2026-02-09T10:00:00Z"),
            outdoor("apr-1", "2026-04-03T10:00:00Z", 5_000.0, 1_800, 330, 150),
            outdoor("apr-2", "2026-04-05T10:00:00Z", 5_000.0, 1_800, 330, 150),
            outdoor("apr-3", "2026-04-07T10:00:00Z", 5_000.0, 1_800, 330, 150),
        )
        setContent(comparisonState(runs = runs, periodA = february, periodB = april))

        val list = compose.onNodeWithTag("compare-list")
        list.performScrollToNode(hasTestTag("compare-summary-card"))
        compose.onNodeWithTag("compare-summary-card").assertIsDisplayed()
        compose.onAllNodesWithTag("compare-summary-row").assertCountEquals(4)
        compose.onNodeWithText("Fev 150 bpm → Abr 150 bpm").assertExists()
        compose.onNodeWithText("Com FC: Fev 3/4 · Abr 3/3").assertExists()
        compose.onNodeWithText("Com ritmo: Fev 3/4 · Abr 3/3").assertExists()
        compose.onNodeWithText("Com pace e FC: Fev 3/4 · Abr 3/3").assertExists()
    }

    @Test
    fun `moves the partial note outside the selector and after the summary`() {
        setContent(readyState())

        compose.onNodeWithTag("compare-periods-card").assertIsDisplayed()
        compose.onNodeWithText(
            "A é a base e B é comparado a A. Toque em um período para escolher outro mês.",
        ).assertDoesNotExist()

        val list = compose.onNodeWithTag("compare-list")
        list.performScrollToNode(hasTestTag("compare-summary-card"))
        compose.onNodeWithTag("compare-summary-card").assertIsDisplayed()
        list.performScrollToNode(hasTestTag("compare-partial-note"))
        compose.onNodeWithTag("compare-partial-note").assertIsDisplayed()
        compose.onNodeWithText(
            "Fevereiro começou em 03/02 (primeira corrida registrada); " +
                "as taxas por semana consideram só os dias desde então. " +
                "Maio está em andamento: entram só os dias até 25/05; " +
                "os volumes por semana normalizam pelos dias decorridos.",
        ).assertIsDisplayed()
        compose.onNode(
            hasTestTag("compare-partial-note") and hasAnyAncestor(hasTestTag("compare-periods-card")),
        ).assertDoesNotExist()
    }

    @Test
    fun `keeps compact period slots and presets functional`() {
        var preset: PeriodComparisonPreset? = null
        setContent(readyState(), onSelectPreset = { preset = it })

        compose.onNodeWithTag("compare-periods-card").assertIsDisplayed()
        compose.onNodeWithTag("compare-period-a").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("compare-period-b").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText("Fevereiro").assertIsDisplayed()
        compose.onNodeWithText("Maio").assertIsDisplayed()
        compose.onNodeWithText("1º mês × atual").assertIsDisplayed()
        compose.onNodeWithText("Mês a mês").assertIsDisplayed()
        compose.onNodeWithText(
            "A é a base e B é comparado a A. Toque em um período para escolher outro mês.",
        ).assertDoesNotExist()
        compose.onNodeWithText("Só há um mês de corridas registrado", substring = true).assertDoesNotExist()

        compose.onNodeWithTag("compare-preset-month").performClick()
        assertThat(preset).isEqualTo(PeriodComparisonPreset.MONTH_TO_MONTH)
        compose.onNodeWithTag("compare-preset-start").performClick()
        assertThat(preset).isEqualTo(PeriodComparisonPreset.SINCE_START)
    }

    @Test
    fun `shows an empty modality and notes runs with unknown modality`() {
        val runs = listOf(
            outdoor("feb-1", "2026-02-01T10:00:00Z", 5_000.0, 1_800, 360, 150),
            outdoor("feb-2", "2026-02-03T10:00:00Z", 5_000.0, 1_800, 360, 150),
            outdoor("may-1", "2026-05-03T10:00:00Z", 5_000.0, 1_700, 330, 150),
            outdoor("may-2", "2026-05-05T10:00:00Z", 5_000.0, 1_700, 330, 150),
            outdoor("may-3", "2026-05-07T10:00:00Z", 5_000.0, 1_700, 330, 150),
            activity("may-unknown", "2026-05-08T10:00:00Z", 5_000.0, 1_700, 330, 149).copy(
                modality = ActivityModality.UNKNOWN,
                modalitySource = null,
            ),
        )
        setContent(comparisonState(runs))

        val list = compose.onNodeWithTag("compare-list")
        list.performScrollToNode(hasTestTag("compare-modality-treadmill"))
        compose.onNodeWithTag("compare-modality-treadmill").assertIsDisplayed()
        compose.onNodeWithText("Sem corridas de esteira nesses meses.").assertIsDisplayed()

        list.performScrollToNode(hasTestTag("compare-unknown-modality-note"))
        compose.onNodeWithTag("compare-unknown-modality-note").assertIsDisplayed()
        compose.onNodeWithText(
            "Corridas sem modalidade declarada ficam fora de rua e esteira (Fev: 0 · Mai: 1).",
        ).assertIsDisplayed()
    }

    @Test
    fun `shows the short economy message without a chart below three runs per month`() {
        val runs = listOf(
            outdoor("feb-1", "2026-02-01T10:00:00Z", 5_000.0, 1_800, 360, 150),
            outdoor("feb-2", "2026-02-03T10:00:00Z", 5_000.0, 1_800, 360, 150),
            outdoor("may-1", "2026-05-03T10:00:00Z", 8_000.0, 2_700, 330, 150),
            outdoor("may-2", "2026-05-05T10:00:00Z", 8_000.0, 2_700, 330, 150),
        )
        setContent(comparisonState(runs))

        val list = compose.onNodeWithTag("compare-list")
        list.performScrollToNode(hasTestTag("compare-economy-card"))
        compose.onNodeWithTag("compare-economy-card").assertIsDisplayed()
        compose.onNodeWithTag("compare-economy-empty").assertIsDisplayed()
        compose.onNodeWithText(
            "Sem meses com pelo menos 3 corridas com pace e FC para desenhar a economia.",
        ).assertIsDisplayed()
        compose.onNodeWithTag("compare-economy-chart").assertDoesNotExist()
        compose.onNodeWithTag("compare-economy-axis-note").assertDoesNotExist()
    }

    @Test
    fun `notes a selected month outside the 24 month trajectory window`() {
        val outside = YearMonth.of(2024, 1)
        setContent(readyState().copy(outsideTrajectoryMonth = outside))

        val list = compose.onNodeWithTag("compare-list")
        list.performScrollToNode(hasText("Janeiro ficou fora desta janela de até 24 meses.", substring = true))
        compose.onNodeWithText(
            "Janeiro ficou fora desta janela de até 24 meses.",
            substring = true,
        ).assertIsDisplayed()

        list.performScrollToNode(hasText("Janeiro ficou fora da janela de até 24 meses deste gráfico."))
        compose.onNodeWithText(
            "Janeiro ficou fora da janela de até 24 meses deste gráfico.",
        ).assertIsDisplayed()
    }

    @Test
    fun `stays readable and scrollable at 200 percent font scale`() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                McTheme(darkTheme = true) {
                    PeriodComparisonContent(state = readyState(), onBack = {})
                }
            }
        }

        val list = compose.onNodeWithTag("compare-list")
        list.performScrollToNode(hasTestTag("compare-hero"))
        compose.onNodeWithTag("compare-hero-value").assertIsDisplayed()
        list.performScrollToNode(hasTestTag("compare-summary-card"))
        compose.onNodeWithTag("compare-summary-card").assertIsDisplayed()
        list.performScrollToNode(hasTestTag("compare-volume-card"))
        compose.onNodeWithTag("compare-volume-card").assertIsDisplayed()
        list.performScrollToNode(hasText("RITMO, FC E ECONOMIA"))
        compose.onNodeWithText("RITMO, FC E ECONOMIA").assertIsDisplayed()
        list.performScrollToNode(hasTestTag("compare-economy-card"))
        compose.onNodeWithTag("compare-economy-card").assertIsDisplayed()
    }

    private fun setContent(
        state: PeriodComparisonUiState,
        onBack: () -> Unit = {},
        onSelectPreset: (PeriodComparisonPreset) -> Unit = {},
        onSelectPeriodA: (YearMonth) -> Unit = {},
        onSelectPeriodB: (YearMonth) -> Unit = {},
        onRetry: () -> Unit = {},
    ) {
        compose.setContent {
            McTheme(darkTheme = true) {
                PeriodComparisonContent(
                    state = state,
                    onBack = onBack,
                    onSelectPreset = onSelectPreset,
                    onSelectPeriodA = onSelectPeriodA,
                    onSelectPeriodB = onSelectPeriodB,
                    onRetry = onRetry,
                )
            }
        }
    }

    private val zoneId = ZoneId.of("America/Sao_Paulo")
    private val today = LocalDate.of(2026, 5, 25)
    private val february = YearMonth.of(2026, 2)
    private val may = YearMonth.of(2026, 5)

    private fun comparisonState(
        runs: List<ActivitySummary>,
        periodA: YearMonth = february,
        periodB: YearMonth = may,
        todayDate: LocalDate = today,
        trajectoryMonths: List<YearMonth> = listOf(periodA, periodB).distinct().sorted(),
        availableMonths: List<YearMonth> = trajectoryMonths.reversed(),
    ): PeriodComparisonUiState {
        val calculator = PeriodComparisonCalculator()
        return PeriodComparisonUiState(
            isLoading = false,
            profile = profile(),
            availableMonths = availableMonths,
            periodA = periodA,
            periodB = periodB,
            preset = PeriodComparisonPreset.SINCE_START,
            comparison = calculator.compare(
                activities = runs,
                periodA = ComparisonPeriod.ofMonth(periodA),
                periodB = ComparisonPeriod.ofMonth(periodB),
                zoneId = zoneId,
                today = todayDate,
            ),
            trajectory = trajectoryMonths.map { month ->
                calculator.summarize(runs, ComparisonPeriod.ofMonth(month), zoneId, todayDate)
            },
        )
    }

    private fun readyState(): PeriodComparisonUiState {
        val runs = listOf(
            outdoor("feb-1", "2026-02-03T10:00:00Z", 5_000.0, 1_800, 360, 150),
            outdoor("feb-2", "2026-02-05T10:00:00Z", 5_000.0, 1_800, 360, 160),
            outdoor("feb-3", "2026-02-07T10:00:00Z", 5_000.0, 1_800, 360, 146),
            treadmill("feb-t", "2026-02-10T10:00:00Z", 4_000.0, 1_440, 360, 148),
            outdoor("may-1", "2026-05-03T10:00:00Z", 8_000.0, 2_700, 330, 148),
            outdoor("may-2", "2026-05-05T10:00:00Z", 8_000.0, 2_700, 330, 152),
            outdoor("may-3", "2026-05-07T10:00:00Z", 8_000.0, 2_700, 330, 151),
            treadmill("may-t1", "2026-05-10T10:00:00Z", 6_000.0, 1_980, 330, 158),
            treadmill("may-t2", "2026-05-12T10:00:00Z", 6_000.0, 1_980, 330, 158),
        )
        val calculator = PeriodComparisonCalculator()
        val trajectory = listOf(february, YearMonth.of(2026, 3), YearMonth.of(2026, 4), may)
            .map { month ->
                calculator.summarize(runs, ComparisonPeriod.ofMonth(month), zoneId, today)
            }
        return PeriodComparisonUiState(
            isLoading = false,
            profile = profile(),
            availableMonths = listOf(may, YearMonth.of(2026, 4), YearMonth.of(2026, 3), february),
            periodA = february,
            periodB = may,
            preset = PeriodComparisonPreset.SINCE_START,
            comparison = calculator.compare(
                runs,
                ComparisonPeriod.ofMonth(february),
                ComparisonPeriod.ofMonth(may),
                zoneId,
                today,
            ),
            trajectory = trajectory,
            runsByMonth = mapOf(february to 4, YearMonth.of(2026, 3) to 0, YearMonth.of(2026, 4) to 0, may to 5),
        )
    }

    private fun profile() = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        timezone = "America/Sao_Paulo",
    )

    private fun outdoor(
        id: String,
        start: String,
        distanceM: Double,
        durationSec: Int,
        paceSec: Int,
        heartRate: Int?,
    ) = activity(id, start, distanceM, durationSec, paceSec, heartRate)

    private fun treadmill(
        id: String,
        start: String,
        distanceM: Double,
        durationSec: Int,
        paceSec: Int,
        heartRate: Int?,
    ) = activity(id, start, distanceM, durationSec, paceSec, heartRate, Sport.TREADMILL)

    private fun activity(
        id: String,
        start: String,
        distanceM: Double = 5_000.0,
        durationSec: Int = 1_800,
        paceSec: Int? = null,
        heartRate: Int? = null,
        sport: Sport = Sport.RUNNING,
    ): ActivitySummary {
        val modality = if (sport == Sport.TREADMILL) ActivityModality.TREADMILL else ActivityModality.OUTDOOR
        return ActivitySummary(
            id = id,
            source = ActivitySource.FIT,
            sport = sport,
            startTime = Instant.parse(start),
            durationSec = durationSec,
            distance = Distance(distanceM),
            averageHeartRate = heartRate,
            averagePace = paceSec?.let(Pace::fromSecondsPerKm),
            modality = modality,
            modalitySource = ModalitySource.PARSER,
        )
    }
}
