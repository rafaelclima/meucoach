package com.meucoach.app.ui.trends

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.load.DailyLoad
import com.meucoach.core.domain.load.LoadCoverage
import com.meucoach.core.domain.load.LoadSnapshot
import com.meucoach.core.domain.prescription.PlanCompletion
import com.meucoach.core.domain.prescription.PlanCompletionWeek
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.readiness.ReadinessHistoryDay
import com.meucoach.core.domain.review.WeeklyAdherence
import com.meucoach.core.domain.review.WeeklyQuality
import com.meucoach.core.domain.review.WeeklyReadiness
import com.meucoach.core.domain.review.WeeklyReview
import com.meucoach.core.domain.review.WeeklyReviewObservation
import com.meucoach.core.domain.review.WeeklyReviewObservationKind
import com.meucoach.core.domain.review.WeeklyReviewStatus
import com.meucoach.core.domain.review.WeeklySleep
import com.meucoach.core.domain.trends.ActivityTrends
import com.meucoach.core.domain.trends.ConsistencyDay
import com.meucoach.core.domain.trends.ConsistencySummary
import com.meucoach.core.domain.trends.IntensityDistribution
import com.meucoach.core.domain.trends.PaceHeartRatePoint
import com.meucoach.core.domain.trends.PersonalRecords
import com.meucoach.core.domain.trends.WeeklyIntensity
import com.meucoach.core.domain.trends.WeeklyVolume
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Pace
import com.meucoach.core.model.ReadinessLevel
import com.meucoach.core.model.Sex
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek
import java.time.LocalDate
import com.meucoach.core.domain.review.WeeklyVolume as ReviewVolume

private const val TRENDS_ERROR = "Não foi possível carregar suas tendências. Tente de novo."

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TrendsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `shows loading`() {
        setContent(TrendsUiState())

        compose.onNodeWithTag("trends-loading").assertIsDisplayed()
    }

    @Test
    fun `shows an error card and retries when trends fail without a previous state`() {
        var retried = 0
        setContent(
            state = TrendsUiState(
                isLoading = false,
                errorMessage = TRENDS_ERROR,
            ),
            onRetry = { retried++ },
        )

        compose.onNodeWithTag("trends-error-card").assertIsDisplayed()
        compose.onNodeWithText(TRENDS_ERROR).assertIsDisplayed()
        compose.onNodeWithText("Perfil não configurado").assertDoesNotExist()
        compose.onNodeWithText("Ainda não há corridas para mostrar").assertDoesNotExist()
        compose.onNodeWithTag("trends-error-retry").performClick()

        assertThat(retried).isEqualTo(1)
    }

    @Test
    fun `keeps trends content and shows the error card when a refresh fails`() {
        var retried = 0
        setContent(
            state = TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true),
                errorMessage = TRENDS_ERROR,
            ),
            onRetry = { retried++ },
        )

        compose.onNodeWithTag("trends-error-card").assertIsDisplayed()
        compose.onNodeWithText(TRENDS_ERROR).assertIsDisplayed()
        compose.onNodeWithTag("trends-error-retry").performClick()

        assertThat(retried).isEqualTo(1)
        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Carga de treino"))
        compose.onNodeWithText("Carga de treino").assertIsDisplayed()
    }

    @Test
    fun `keeps the empty state and shows the error card when a refresh fails before load data`() {
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = false),
                errorMessage = TRENDS_ERROR,
            ),
        )

        compose.onNodeWithTag("trends-error-card").assertExists()
        compose.onNodeWithText(TRENDS_ERROR).assertExists()
        compose.onNodeWithText("Ainda não há corridas para mostrar").assertExists()
        compose.onNodeWithText("Perfil não configurado").assertDoesNotExist()
    }

    @Test
    fun `does not show the error card without a failure`() {
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true),
            ),
        )

        compose.onNodeWithTag("trends-error-card").assertDoesNotExist()
    }

    @Test
    fun `shows an empty state without a profile`() {
        setContent(TrendsUiState(isLoading = false))

        compose.onNodeWithText("Perfil não configurado").assertIsDisplayed()
    }

    @Test
    fun `shows an empty state without load data`() {
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = false),
            ),
        )

        compose.onNodeWithText("Ainda não há corridas para mostrar")
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText(
            "Importe uma corrida ou faça o check-in de hoje. " +
                "Seu volume, hábito e carga aparecem com o tempo.",
        ).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `wires the empty state import and check-in actions`() {
        FirstRunTipStore(ApplicationProvider.getApplicationContext<Context>()).reset()
        var imported = 0
        var checkedIn = 0
        setContent(
            state = TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = false),
            ),
            onCheckInClick = { checkedIn++ },
            onImportClick = { imported++ },
        )

        compose.onNodeWithText("A evolução aparece com o tempo").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Importar corrida").performScrollTo().performClick()
        compose.onNodeWithTag("trends-empty-checkin").performScrollTo().assertIsDisplayed().performClick()

        assertThat(imported).isEqualTo(1)
        assertThat(checkedIn).isEqualTo(1)
    }

    @Test
    fun `shows the load summary and PMC`() {
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true),
            ),
        )

        compose.onNodeWithText("Sua evolução").assertIsDisplayed()
        compose.onNodeWithText(
            "Como seu treino evoluiu ao longo das semanas. É tendência, não prescrição.",
        ).assertIsDisplayed()

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Carga de treino"))
        compose.onNodeWithText("Carga de treino").assertIsDisplayed()
        compose.onNodeWithText("CARGA DE TREINO").assertDoesNotExist()
        list.performScrollToNode(hasText("Em pontos de esforço"))
        compose.onNodeWithText("Em pontos de esforço").assertIsDisplayed()
        list.performScrollToNode(hasText("Base", ignoreCase = true))
        compose.onNodeWithText("Base", ignoreCase = true).assertIsDisplayed()
        list.performScrollToNode(hasText("Aumento", ignoreCase = true))
        compose.onNodeWithText("Aumento", ignoreCase = true).assertIsDisplayed()
        compose.onNodeWithText("ACWR", ignoreCase = true).assertDoesNotExist()

        list.performScrollToNode(hasText("Sem alerta de carga"))
        compose.onNodeWithText("Sem alerta de carga").assertIsDisplayed()

        list.performScrollToNode(hasText("Como a carga acumulou"))
        compose.onNodeWithContentDescription("Gráfico de carga de base e fadiga recente dos últimos 42 dias")
            .assertExists()
    }

    @Test
    fun `shows the load empty card without load but keeps activities`() {
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = false),
                activityTrends = trends(),
            ),
        )

        compose.onNodeWithText("Ainda não há corridas para mostrar").assertDoesNotExist()
        compose.onNodeWithText("Sem carga para mostrar").assertDoesNotExist()

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Carga de treino"))
        compose.onNodeWithText("Carga de treino").assertIsDisplayed()
        list.performScrollToNode(hasTestTag("load-empty-card"))
        compose.onNodeWithTag("load-empty-card").assertIsDisplayed()
        compose.onNodeWithText("Sem dados de carga ainda").assertIsDisplayed()
        compose.onNodeWithText(
            "A carga aparece com corridas que tenham FC ou ritmo. " +
                "Enquanto isso, suas atividades continuam abaixo.",
        ).assertIsDisplayed()
        compose.onNodeWithText("Como a carga acumulou").assertDoesNotExist()
        compose.onNodeWithText("Sem alerta de carga").assertDoesNotExist()

        list.performScrollToNode(hasText("Atividades"))
        compose.onNodeWithText("Atividades").assertIsDisplayed()
        list.performScrollToNode(hasText("Volume · 2 semanas"))
        list.performScrollToNode(hasText("Distância por semana"))
        compose.onNodeWithText("Distância por semana").assertIsDisplayed()
        list.performScrollToNode(hasText("Hábito · Dias ativos"))
        compose.onNodeWithText("Hábito · Dias ativos").assertIsDisplayed()
    }

    @Test
    fun `shows the calibration note when the ratio is unreliable`() {
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true, reliable = false),
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("8 de 28 dias de histórico; aumento em calibração"))
        compose.onNodeWithText("8 de 28 dias de histórico; aumento em calibração").assertIsDisplayed()
        compose.onNodeWithText("1,60", substring = true).assertDoesNotExist()

        list.performScrollToNode(hasText("Aumento em calibração: sem alerta de carga"))
        compose.onNodeWithText("Aumento em calibração: sem alerta de carga").assertIsDisplayed()
        compose.onNodeWithText("Carga subindo rápido: não aumente").assertDoesNotExist()
        compose.onAllNodesWithText("não aumente", substring = true).assertCountEquals(0)
    }

    @Test
    fun `shows the high load alert for a reliable high ratio`() {
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true, acwrOverride = 1.6),
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Carga subindo rápido: não aumente"))
        compose.onNodeWithText("Carga subindo rápido: não aumente").assertIsDisplayed()
    }

    @Test
    fun `shows the above range warning for a reliable elevated ratio`() {
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true, acwrOverride = 1.4),
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Carga recente acima da faixa; revise a semana"))
        compose.onNodeWithText("Carga recente acima da faixa; revise a semana").assertIsDisplayed()
    }

    @Test
    fun `shows the low load warning for a reliable low ratio`() {
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true, acwrOverride = 0.7),
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Carga recente baixa; retome com cautela"))
        compose.onNodeWithText("Carga recente baixa; retome com cautela").assertIsDisplayed()
    }

    @Test
    fun `shows no alert for a reliable ratio in range`() {
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true, acwrOverride = 1.1),
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Sem alerta de carga"))
        compose.onNodeWithText("Sem alerta de carga").assertIsDisplayed()
        compose.onNodeWithText("Carga subindo rápido: não aumente").assertDoesNotExist()
    }

    @Test
    fun `shows the stale copy when the load source is not fresh`() {
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true).copy(
                    acwr = null,
                    coverage = LoadCoverage(
                        daysInWindow = 28,
                        daysWithLoad = 12,
                        daysWithoutActivity = 16,
                        daysWithoutData = 0,
                        lastActivityAt = null,
                        sourceFresh = false,
                    ),
                ),
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Dados de carga desatualizados"))
        compose.onNodeWithText("Dados de carga desatualizados").assertIsDisplayed()
    }

    @Test
    fun `shows the insufficient data copy without a ratio`() {
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true).copy(acwr = null),
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Sem dados suficientes para comparar a carga"))
        compose.onNodeWithText("Sem dados suficientes para comparar a carga").assertIsDisplayed()
    }

    @Test
    fun `hides the calibration note when the ratio is reliable`() {
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true),
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Aumento", ignoreCase = true))
        compose.onAllNodesWithText("em calibração", substring = true, ignoreCase = true)
            .assertCountEquals(0)
    }

    @Test
    fun `shows readiness history`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TrendsContent(
                    state = TrendsUiState(
                        isLoading = false,
                        profile = profile(),
                        snapshot = snapshot(hasData = true),
                        readinessHistory = listOf(
                            ReadinessHistoryDay(
                                date = LocalDate.of(2026, 10, 29),
                                score = 48,
                                level = ReadinessLevel.AMBER,
                                confidence = DataConfidence.LOW,
                                hasCheckIn = true,
                            ),
                        ),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Prontidão · 14 dias"))
        compose.onNodeWithText("Prontidão · 14 dias").assertIsDisplayed()
        list.performScrollToNode(hasText("48"))
        compose.onNodeWithText("48").assertIsDisplayed()
        compose.onNodeWithText("Moderada").assertIsDisplayed()
    }

    @Test
    fun `shows volume, consistency and pace heart rate`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TrendsContent(
                    state = TrendsUiState(
                        isLoading = false,
                        profile = profile(),
                        snapshot = snapshot(hasData = true),
                        activityTrends = trends(),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Atividades"))
        compose.onNodeWithText("Atividades").assertIsDisplayed()
        list.performScrollToNode(hasText("Período"))
        compose.onNodeWithText("Período").assertIsDisplayed()
        compose.onNodeWithText("Período das atividades").assertDoesNotExist()
        list.performScrollToNode(
            hasText(
                "Muda o período de volume, hábito e economia. " +
                    "Carga e equilíbrio têm janelas próprias.",
            ),
        )
        list.performScrollToNode(hasText("Volume · 2 semanas"))
        compose.onNodeWithText("Volume · 2 semanas").assertIsDisplayed()
        list.performScrollToNode(hasText("Hábito · Dias ativos"))
        list.performScrollToNode(hasText("DIAS ATIVOS"))
        compose.onNodeWithText("DIAS ATIVOS").assertIsDisplayed()
        list.performScrollToNode(hasText("Economia · Ritmo vs FC"))
        list.performScrollToNode(hasText("Metros por batimento"))
        compose.onNodeWithText("Metros por batimento").assertIsDisplayed()
        list.performScrollToNode(hasText("Escala ampliada", substring = true))
        compose
            .onNodeWithText("Escala ampliada", substring = true)
            .assertIsDisplayed()
        compose
            .onNodeWithText("para destacar diferenças pequenas entre corridas", substring = true)
            .assertIsDisplayed()
        compose.onNodeWithText("Eixo de", substring = true).assertDoesNotExist()
        list.performScrollToNode(hasText("6:00 /km"))
        compose.onNodeWithText("6:00 /km").assertIsDisplayed()
    }

    @Test
    fun `keeps the current week out of average and best`() {
        val trends = trends().copy(
            weeks = listOf(
                WeeklyVolume(LocalDate.of(2026, 10, 12), 10.0, runs = 2, runsWithDistance = 2),
                WeeklyVolume(LocalDate.of(2026, 10, 19), 6.0, runs = 2, runsWithDistance = 2),
                WeeklyVolume(LocalDate.of(2026, 10, 26), 30.0, runs = 3, runsWithDistance = 3),
            ),
        )
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true),
                activityTrends = trends,
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Distância por semana"))
        compose.onNodeWithText("46,0").assertIsDisplayed()
        compose.onNodeWithText("km no período").assertIsDisplayed()
        list.performScrollToNode(hasText("semanas fechadas"))
        compose.onNodeWithText("semanas fechadas").assertIsDisplayed()
        compose.onNodeWithText("8,0 km").assertIsDisplayed()
        list.performScrollToNode(hasText("10,0 km"))
        compose.onNodeWithText("10,0 km").assertIsDisplayed()
        compose.onAllNodesWithText("30,0 km").assertCountEquals(0)
    }

    @Test
    fun `selects a different activity period`() {
        var selected: TrendsPeriod? = null
        setContent(
            state = TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true),
                activityTrends = trends(),
            ),
            onPeriodSelected = { selected = it },
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("12 sem"))
        compose.onNodeWithText("6 sem")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assertIsSelected()
        compose.onNodeWithText("12 sem").assertIsNotSelected().performClick()

        assertThat(selected).isEqualTo(TrendsPeriod.WEEKS_12)
    }

    @Test
    fun `shows the intensity split with weekly rows`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TrendsContent(
                    state = TrendsUiState(
                        isLoading = false,
                        profile = profile().copy(lactateThresholdHeartRate = 160),
                        snapshot = snapshot(hasData = true),
                        activityTrends = trends(),
                        intensity = IntensityDistribution(
                            windowDays = 28,
                            easySec = 1_800,
                            moderateSec = 300,
                            hardSec = 300,
                            sessions = 4,
                            weeks = listOf(
                                WeeklyIntensity(LocalDate.of(2026, 10, 19), 1_200, 300, 0),
                                WeeklyIntensity(LocalDate.of(2026, 10, 26), 600, 0, 300),
                            ),
                            confidence = DataConfidence.MEDIUM,
                        ),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(
            hasContentDescription("Distribuição por tempo: 75% fácil, 13% moderado e 13% forte"),
        )
        compose
            .onNodeWithContentDescription("Distribuição por tempo: 75% fácil, 13% moderado e 13% forte")
            .assertExists()
        list.performScrollToNode(hasText("Fácil · Z1–Z2"))
        compose.onNodeWithText("Fácil · Z1–Z2").assertIsDisplayed()
        compose.onNodeWithText("Confiança média").assertIsDisplayed()
        list.performScrollToNode(hasText("67% fácil"))
        compose.onNodeWithText("67% fácil").assertIsDisplayed()
    }

    @Test
    fun `explains the intensity split without a calibrated threshold`() {
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true),
                activityTrends = trends(),
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Sem limite de esforço calibrado"))
        compose.onNodeWithText("Sem limite de esforço calibrado").assertIsDisplayed()
    }

    @Test
    fun `shows the consistency heatmap`() {
        val start = LocalDate.of(2026, 10, 5)
        val heatmap = (0 until 26).map { offset ->
            val date = start.plusDays(offset.toLong())
            val active = date.dayOfWeek == java.time.DayOfWeek.MONDAY
            ConsistencyDay(
                date = date,
                kilometers = if (active) 5.0 else 0.0,
                runs = if (active) 1 else 0,
            )
        }
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true),
                activityTrends = trends().copy(heatmap = heatmap),
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Dias que você correu"))
        compose.onNodeWithText("Dias que você correu").assertIsDisplayed()
        compose
            .onNodeWithContentDescription("Mapa de consistência de 26 dias: 4 dias ativos")
            .assertExists()
        compose.onNodeWithText("4 dias ativos").assertIsDisplayed()
    }

    @Test
    fun `aligns a non monday heatmap window to calendar weeks`() {
        val end = LocalDate.of(2026, 10, 31)
        val start = end.minusDays(41)
        val heatmap = (0 until 42).map { offset ->
            val date = start.plusDays(offset.toLong())
            val active = date.dayOfWeek == DayOfWeek.MONDAY
            ConsistencyDay(
                date = date,
                kilometers = if (active) 5.0 else 0.0,
                runs = if (active) 1 else 0,
            )
        }
        val activeDays = heatmap.count { it.runs > 0 }
        assertThat(start.dayOfWeek).isEqualTo(DayOfWeek.SUNDAY)
        assertThat(activeDays).isEqualTo(6)
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true),
                activityTrends = trends().copy(
                    consistency = ConsistencySummary(
                        windowDays = 42,
                        activeDays = activeDays,
                        runs = activeDays,
                        daysSinceLastRun = 0,
                    ),
                    heatmap = heatmap,
                ),
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Dias que você correu"))
        compose.onNodeWithText("Dias que você correu").assertIsDisplayed()
        compose.onNodeWithContentDescription("Mapa de consistência de 42 dias: $activeDays dias ativos")
            .assertExists()
        compose.onNodeWithText("$activeDays dias ativos").assertIsDisplayed()
    }

    @Test
    fun `shows plan completion`() {
        val weeks = (0 until 8).map { index ->
            PlanCompletionWeek(
                weekStart = LocalDate.of(2026, 9, 7).plusWeeks(index.toLong()),
                planned = when (index) {
                    0 -> 2
                    1 -> 3
                    else -> 0
                },
                done = when (index) {
                    0 -> 1
                    1 -> 2
                    else -> 0
                },
                skipped = if (index == 0) 1 else 0,
                verified = when (index) {
                    0 -> 0
                    1 -> 2
                    else -> 0
                },
                manual = if (index == 0) 1 else 0,
                legacy = 0,
            )
        }
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true),
                activityTrends = trends(),
                planCompletion = PlanCompletion(weeks = weeks, windowWeeks = 8),
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("3 de 5 sessões concluídas · 1 pulada"))
        compose.onNodeWithText("Sessões concluídas").assertIsDisplayed()
        compose.onNodeWithText("Adesão ao plano").assertDoesNotExist()
        compose.onNodeWithText("3 de 5 sessões concluídas · 1 pulada").assertIsDisplayed()
    }

    @Test
    fun `calls out a zero completion week without dropping it from the chart`() {
        val weeks = (0 until 8).map { index ->
            PlanCompletionWeek(
                weekStart = LocalDate.of(2026, 9, 7).plusWeeks(index.toLong()),
                planned = if (index == 7) 4 else 0,
                done = 0,
                skipped = 0,
                verified = 0,
                manual = 0,
                legacy = 0,
            )
        }
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true),
                activityTrends = trends(),
                planCompletion = PlanCompletion(weeks = weeks, windowWeeks = 8),
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasTestTag("plan-zero-weeks"))
        compose.onNodeWithTag("plan-zero-weeks").assertIsDisplayed()
        compose.onNodeWithText("0% em 26/10: 0 de 4 sessões concluídas").assertIsDisplayed()
        compose.onNodeWithText("Sem dados no período.").assertDoesNotExist()
        compose.onNodeWithContentDescription(
            "Conclusão do plano nas últimas 8 semanas: 0 de 4 sessões concluídas, " +
                "0 confirmadas por corrida, e 0 puladas",
        ).assertExists()
    }

    @Test
    fun `shows the weekly review with facts and observations`() {
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true),
                weeklyReview = review(),
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Revisão da semana"))
        compose.onNodeWithText("Revisão da semana").assertExists()
        compose.onNodeWithText("REVISÃO DA SEMANA").assertDoesNotExist()
        list.performScrollToNode(hasText("Semana de 19/10 a 25/10"))
        compose.onNodeWithText("Semana de 19/10 a 25/10").assertIsDisplayed()
        list.performScrollToNode(hasText("Confiança média"))
        compose.onNodeWithText("Confiança média").assertIsDisplayed()

        list.performScrollToNode(hasText("2 de 4 sessões concluídas"))
        compose.onNodeWithText("2 de 4 sessões concluídas").assertIsDisplayed()
        compose.onNodeWithText("50%").assertIsDisplayed()
        list.performScrollToNode(hasText("1 confirmadas por corrida · 1 sem registro · 2 puladas"))
        compose.onNodeWithText("1 confirmadas por corrida · 1 sem registro · 2 puladas").assertIsDisplayed()

        list.performScrollToNode(hasText("2h30"))
        compose.onNodeWithText("2h30").assertIsDisplayed()
        list.performScrollToNode(hasText("1h40"))
        compose.onNodeWithText("1h40").assertIsDisplayed()
        list.performScrollToNode(hasText("67%"))
        compose.onNodeWithText("67%").assertIsDisplayed()

        list.performScrollToNode(
            hasContentDescription("Distribuição por tempo da semana: 50% fácil, 25% moderado e 25% forte"),
        )
        list.performScrollToNode(hasText("50% fácil · 25% moderado · 25% forte · 4 sessões"))
        compose.onNodeWithText("50% fácil · 25% moderado · 25% forte · 4 sessões").assertIsDisplayed()

        list.performScrollToNode(hasText("O que a semana mostrou"))
        compose.onNodeWithText("O que a semana mostrou").assertIsDisplayed()
        list.performScrollToNode(hasText("2 de 4 sessões planejadas foram concluídas."))
        compose.onNodeWithText("2 de 4 sessões planejadas foram concluídas.").assertIsDisplayed()
        list.performScrollToNode(hasText("O volume ficou 33% abaixo do planejado."))
        compose.onNodeWithText("O volume ficou 33% abaixo do planejado.").assertIsDisplayed()
        compose.onNodeWithText("R-REVIEW-01").assertDoesNotExist()
        compose.onNodeWithText("EV-", substring = true).assertDoesNotExist()
    }

    @Test
    fun `shows the quality outcome and the extra training credit`() {
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true),
                weeklyReview = review().copy(
                    quality = WeeklyQuality(
                        planned = 1,
                        kept = 0,
                        downgraded = 1,
                        firstDowngradeDetail = "check-in de hoje ausente",
                    ),
                    volume = ReviewVolume(plannedMin = 150, executedMin = 178, percentOfPlan = 119, extraMin = 28),
                ),
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasTestTag("weekly-review-quality"))
        compose.onNodeWithTag("weekly-review-quality").assertIsDisplayed()
        compose.onNodeWithText(
            "Treino forte: 1 planejado, 1 ajustado para fácil (check-in de hoje ausente)",
        ).assertIsDisplayed()
        list.performScrollToNode(hasText("Inclui 28 min de treino fora do plano — contou para o volume."))
        compose.onNodeWithText("Inclui 28 min de treino fora do plano — contou para o volume.").assertIsDisplayed()
    }

    @Test
    fun `shows what changes in the current week after the closed-week review`() {
        val weekStart = LocalDate.of(2026, 10, 26)
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true),
                weeklyReview = review(),
                currentWeekPlan = WeeklyPlan(
                    weekStart = weekStart,
                    sessions = listOf(
                        PlannedSession(
                            date = weekStart,
                            type = WorkoutType.QUALITY,
                            title = "Ritmo forte",
                            durationMin = 40,
                            rationale = "Estímulo.",
                            ruleIds = listOf("R-PER-04"),
                            evidenceIds = listOf("EV-SEILER-2010"),
                        ),
                        PlannedSession(
                            date = weekStart.plusDays(6),
                            type = WorkoutType.LONG,
                            title = "Longão",
                            durationMin = 70,
                            rationale = "Longo.",
                            ruleIds = listOf("R-PLAN-03"),
                            evidenceIds = listOf("EV-PFITZINGER-2008"),
                        ),
                    ),
                    weeklyMinutes = 110,
                    longRunMinutes = 70,
                    qualityCount = 1,
                    rationale = "Semana seguinte.",
                    confidence = DataConfidence.MEDIUM,
                    ruleIds = listOf("R-PER-04"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                ),
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasTestTag("weekly-review-next-week"))
        compose.onNodeWithTag("weekly-review-next-week").assertIsDisplayed()
        compose.onNodeWithText("Próxima semana").assertIsDisplayed()
        compose.onNodeWithText("110 min").assertIsDisplayed()
        compose.onNodeWithText("70 min").assertIsDisplayed()
        list.performScrollToNode(
            hasText("O check-in e a prontidão confirmam os treinos fortes; o volume pode se ajustar."),
        )
        compose.onNodeWithText("O check-in e a prontidão confirmam os treinos fortes; o volume pode se ajustar.")
            .assertIsDisplayed()
    }

    @Test
    fun `shows an honest empty weekly review`() {
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true),
                weeklyReview = emptyReview(),
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Revisão da semana"))
        compose.onNodeWithText("Revisão da semana").assertExists()
        list.performScrollToNode(hasText("Ainda não há dados desta semana."))
        compose.onNodeWithText("Ainda não há dados desta semana.").assertIsDisplayed()
        compose.onNodeWithText("Sem plano registrado nesta semana.").assertDoesNotExist()
        compose.onNodeWithText("Confiança baixa").assertDoesNotExist()
    }

    @Test
    fun `hides an empty weekly review without load when other content exists`() {
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = false),
                weeklyReview = emptyReview(),
                readinessHistory = listOf(
                    ReadinessHistoryDay(
                        date = LocalDate.of(2026, 10, 29),
                        score = 48,
                        level = ReadinessLevel.AMBER,
                        confidence = DataConfidence.LOW,
                        hasCheckIn = true,
                    ),
                ),
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Sem dados de carga ainda"))
        compose.onNodeWithText("Sem dados de carga ainda").assertIsDisplayed()
        list.performScrollToNode(hasText("Prontidão · 14 dias"))
        compose.onNodeWithText("Prontidão · 14 dias").assertIsDisplayed()
        compose.onNodeWithText("Revisão da semana").assertDoesNotExist()
        compose.onNodeWithText("Ainda não há dados desta semana.").assertDoesNotExist()
    }

    @Test
    fun `shows a weekly review with content even without load`() {
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = false),
                weeklyReview = review(),
            ),
        )

        compose.onNodeWithText("Ainda não há corridas para mostrar").assertDoesNotExist()
        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Revisão da semana"))
        compose.onNodeWithText("Revisão da semana").assertIsDisplayed()
        list.performScrollToNode(hasText("Semana de 19/10 a 25/10"))
        compose.onNodeWithText("Semana de 19/10 a 25/10").assertIsDisplayed()
        list.performScrollToNode(hasText("Sem dados de carga ainda"))
        compose.onNodeWithText("Sem dados de carga ainda").assertIsDisplayed()
        compose.onNodeWithText("Atividades").assertDoesNotExist()
    }

    @Test
    fun `shows a review without a plan but keeps the executed facts`() {
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true),
                weeklyReview = emptyReview().copy(
                    status = WeeklyReviewStatus.EMPTY_NO_PLAN,
                    volume = ReviewVolume(plannedMin = null, executedMin = 30, percentOfPlan = null),
                ),
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Sem plano registrado nesta semana."))
        compose.onNodeWithText("Sem plano registrado nesta semana.").assertIsDisplayed()
        list.performScrollToNode(hasText("30 min"))
        compose.onNodeWithText("30 min").assertIsDisplayed()
        compose.onNodeWithText("sessões concluídas", substring = true).assertDoesNotExist()
        compose.onNodeWithText("feito ÷ planejado").assertIsDisplayed()
    }

    @Test
    fun `weekly review stays readable at 200 percent font`() {
        compose.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f),
            ) {
                McTheme(darkTheme = true) {
                    TrendsContent(
                        state = TrendsUiState(
                            isLoading = false,
                            profile = profile(),
                            snapshot = snapshot(hasData = true),
                            weeklyReview = review(),
                        ),
                    )
                }
            }
        }

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasTestTag("weekly-review-adherence"))
        compose.onNodeWithTag("weekly-review-adherence").assertIsDisplayed()
        list.performScrollToNode(hasText("O que a semana mostrou"))
        compose.onNodeWithText("O que a semana mostrou").assertIsDisplayed()
    }

    @Test
    fun `shows personal records from imported runs`() {
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true),
                activityTrends = trends().copy(
                    records = PersonalRecords(
                        longestDistanceKm = 8.4,
                        longestDistanceDate = LocalDate.of(2026, 10, 12),
                        outdoorBestPace = Pace.fromSecondsPerKm(348),
                        outdoorBestPaceDate = LocalDate.of(2026, 10, 8),
                        outdoorBestPaceDistanceKm = 5.0,
                        treadmillBestPace = Pace.fromSecondsPerKm(330),
                        treadmillBestPaceDate = LocalDate.of(2026, 10, 20),
                        treadmillBestPaceDistanceKm = 6.0,
                        longestDurationSec = 3_640,
                        longestDurationDate = LocalDate.of(2026, 10, 12),
                    ),
                ),
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Suas melhores marcas · até hoje"))
        compose.onNodeWithText("Suas melhores marcas · até hoje").assertIsDisplayed()
        compose.onNodeWithText("Seus melhores trechos").assertDoesNotExist()
        list.performScrollToNode(
            hasText("Considera todo o histórico, não só o período escolhido. Não é uma meta."),
        )
        compose.onNodeWithText("Considera todo o histórico, não só o período escolhido. Não é uma meta.")
            .assertIsDisplayed()
        list.performScrollToNode(hasText("Maior distância"))
        compose.onNodeWithText("Maior distância").assertIsDisplayed()
        compose.onNodeWithText("8,4 km").assertIsDisplayed()
        list.performScrollToNode(hasText("Melhor ritmo na rua"))
        compose.onNodeWithText("Melhor ritmo na rua").assertIsDisplayed()
        compose.onNodeWithText("5:48 /km").assertIsDisplayed()
        list.performScrollToNode(hasText("Melhor ritmo na esteira"))
        compose.onNodeWithText("Melhor ritmo na esteira").assertIsDisplayed()
        compose.onNodeWithText("5:30 /km").assertIsDisplayed()
    }

    @Test
    fun `explains missing heart rate in the intensity split`() {
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile().copy(lactateThresholdHeartRate = 160),
                snapshot = snapshot(hasData = true),
                activityTrends = trends(),
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Nenhuma corrida com FC suficiente nos últimos 28 dias."))
        compose
            .onNodeWithText("Nenhuma corrida com FC suficiente nos últimos 28 dias.")
            .assertIsDisplayed()
    }

    private fun trends() = ActivityTrends(
        weeks = listOf(
            WeeklyVolume(LocalDate.of(2026, 10, 19), 10.0, runs = 2, runsWithDistance = 2),
            WeeklyVolume(LocalDate.of(2026, 10, 26), 13.0, runs = 3, runsWithDistance = 3),
        ),
        consistency = ConsistencySummary(
            windowDays = 28,
            activeDays = 4,
            runs = 5,
            daysSinceLastRun = 1,
        ),
        paceHeartRate = listOf(
            PaceHeartRatePoint(
                date = LocalDate.of(2026, 10, 20),
                pace = Pace.fromSecondsPerKm(372),
                heartRate = 148,
                modality = ActivityModality.OUTDOOR,
            ),
            PaceHeartRatePoint(
                date = LocalDate.of(2026, 10, 24),
                pace = Pace.fromSecondsPerKm(366),
                heartRate = 149,
                modality = ActivityModality.OUTDOOR,
            ),
            PaceHeartRatePoint(
                date = LocalDate.of(2026, 10, 29),
                pace = Pace.fromSecondsPerKm(360),
                heartRate = 150,
                modality = ActivityModality.OUTDOOR,
            ),
        ),
        totalKilometers = 23.0,
        runsWithDistance = 5,
        outdoorAveragePace = Pace.fromSecondsPerKm(360),
        treadmillAveragePace = null,
        averageHeartRate = 150,
    )

    @Test
    fun `shows missing distance as dash with coverage instead of zero`() {
        val trends = trends().copy(
            weeks = listOf(
                WeeklyVolume(LocalDate.of(2026, 10, 19), null, runs = 2, runsWithDistance = 0),
                WeeklyVolume(LocalDate.of(2026, 10, 26), 13.0, runs = 3, runsWithDistance = 2),
            ),
            consistency = ConsistencySummary(
                windowDays = 28,
                activeDays = 3,
                runs = 5,
                daysSinceLastRun = 1,
            ),
            paceHeartRate = emptyList(),
            totalKilometers = null,
            runsWithDistance = 2,
            outdoorAveragePace = null,
            treadmillAveragePace = null,
        )
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true),
                activityTrends = trends,
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Distância por semana"))
        compose.onNodeWithText("sem distância medida").assertIsDisplayed()
        list.performScrollToNode(hasTestTag("volume-distance-coverage"))
        compose.onNodeWithTag("volume-distance-coverage").assertIsDisplayed()
        list.performScrollToNode(hasText("Hábito · Dias ativos"))
        list.performScrollToNode(hasText("— no período"))
        compose.onNodeWithText("— no período").assertIsDisplayed()
        list.performScrollToNode(hasTestTag("consistency-distance-coverage"))
        compose.onNodeWithTag("consistency-distance-coverage").assertIsDisplayed()
        compose.onAllNodesWithText("0,0 km", substring = true).assertCountEquals(0)
        compose.onNodeWithText("Economia · Ritmo vs FC").assertDoesNotExist()
    }

    @Test
    fun `labels measured volume when only some runs have distance`() {
        val trends = trends().copy(
            weeks = listOf(
                WeeklyVolume(LocalDate.of(2026, 10, 19), 10.0, runs = 2, runsWithDistance = 1),
                WeeklyVolume(LocalDate.of(2026, 10, 26), 13.0, runs = 3, runsWithDistance = 2),
            ),
            consistency = ConsistencySummary(
                windowDays = 28,
                activeDays = 3,
                runs = 5,
                daysSinceLastRun = 1,
            ),
            totalKilometers = 23.0,
            runsWithDistance = 3,
            outdoorAveragePace = null,
            treadmillAveragePace = null,
        )
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true),
                activityTrends = trends,
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Distância por semana"))
        compose.onNodeWithText("23,0").assertIsDisplayed()
        compose.onNodeWithText("km medidos no período").assertIsDisplayed()
        list.performScrollToNode(hasTestTag("volume-distance-coverage"))
        compose.onNodeWithTag("volume-distance-coverage").assertIsDisplayed()
        list.performScrollToNode(hasText("Hábito · Dias ativos"))
        list.performScrollToNode(hasTestTag("consistency-distance-coverage"))
        compose.onNodeWithTag("consistency-distance-coverage").assertIsDisplayed()
    }

    @Test
    fun `shows consistency pace per modality with unit`() {
        val trends = trends().copy(
            outdoorAveragePace = Pace.fromSecondsPerKm(360),
            treadmillAveragePace = Pace.fromSecondsPerKm(330),
        )
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true),
                activityTrends = trends,
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        val summary = "23,0 km no período · ritmo médio rua 6:00 /km · ritmo médio esteira 5:30 /km"
        list.performScrollToNode(hasText(summary))
        compose.onNodeWithText(summary).assertIsDisplayed()
        compose.onNodeWithText("5 de 5 corridas com distância").assertDoesNotExist()
    }

    @Test
    fun `shows legitimate zero distance when the period has no runs`() {
        val trends = trends().copy(
            consistency = ConsistencySummary(
                windowDays = 28,
                activeDays = 0,
                runs = 0,
                daysSinceLastRun = null,
            ),
            totalKilometers = 0.0,
            runsWithDistance = 0,
            outdoorAveragePace = null,
            treadmillAveragePace = null,
        )
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true),
                activityTrends = trends,
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("0,0 km no período"))
        compose.onNodeWithText("0,0 km no período").assertIsDisplayed()
        compose.onNodeWithTag("consistency-distance-coverage").assertDoesNotExist()
    }

    @Test
    fun `separates economy by modality and refuses chart below three runs`() {
        val trends = trends().copy(
            paceHeartRate = listOf(
                PaceHeartRatePoint(
                    date = LocalDate.of(2026, 10, 20),
                    pace = Pace.fromSecondsPerKm(360),
                    heartRate = 150,
                    modality = ActivityModality.OUTDOOR,
                ),
                PaceHeartRatePoint(
                    date = LocalDate.of(2026, 10, 22),
                    pace = Pace.fromSecondsPerKm(330),
                    heartRate = 142,
                    modality = ActivityModality.TREADMILL,
                ),
                PaceHeartRatePoint(
                    date = LocalDate.of(2026, 10, 24),
                    pace = Pace.fromSecondsPerKm(330),
                    heartRate = 143,
                    modality = ActivityModality.TREADMILL,
                ),
            ),
        )
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true),
                activityTrends = trends,
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Economia · Ritmo vs FC"))
        list.performScrollToNode(hasText("1 corrida na rua — mínimo de 3 para o gráfico"))
        compose.onNodeWithText("1 corrida na rua — mínimo de 3 para o gráfico").assertIsDisplayed()
        compose.onNodeWithText("Rua").assertExists()
        list.performScrollToNode(hasText("2 corridas na esteira — mínimo de 3 para o gráfico"))
        compose.onNodeWithText("2 corridas na esteira — mínimo de 3 para o gráfico").assertIsDisplayed()
        compose.onNodeWithText("Esteira").assertExists()
        compose.onNodeWithContentDescription("Evolução da economia de corrida", substring = true)
            .assertDoesNotExist()
        compose.onNodeWithText("Escala ampliada", substring = true).assertDoesNotExist()
    }

    @Test
    fun `charts each modality separately with at least three runs`() {
        val outdoor = listOf(
            PaceHeartRatePoint(
                date = LocalDate.of(2026, 10, 1),
                pace = Pace.fromSecondsPerKm(370),
                heartRate = 148,
                modality = ActivityModality.OUTDOOR,
            ),
            PaceHeartRatePoint(
                date = LocalDate.of(2026, 10, 5),
                pace = Pace.fromSecondsPerKm(365),
                heartRate = 149,
                modality = ActivityModality.OUTDOOR,
            ),
            PaceHeartRatePoint(
                date = LocalDate.of(2026, 10, 9),
                pace = Pace.fromSecondsPerKm(360),
                heartRate = 150,
                modality = ActivityModality.OUTDOOR,
            ),
        )
        val treadmill = listOf(
            PaceHeartRatePoint(
                date = LocalDate.of(2026, 10, 2),
                pace = Pace.fromSecondsPerKm(340),
                heartRate = 140,
                modality = ActivityModality.TREADMILL,
            ),
            PaceHeartRatePoint(
                date = LocalDate.of(2026, 10, 6),
                pace = Pace.fromSecondsPerKm(335),
                heartRate = 141,
                modality = ActivityModality.TREADMILL,
            ),
            PaceHeartRatePoint(
                date = LocalDate.of(2026, 10, 10),
                pace = Pace.fromSecondsPerKm(330),
                heartRate = 142,
                modality = ActivityModality.TREADMILL,
            ),
        )
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true),
                activityTrends = trends().copy(paceHeartRate = outdoor + treadmill),
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Metros por batimento"))
        compose.onAllNodesWithContentDescription(
            "Evolução da economia de corrida em 3 corridas na rua",
            substring = true,
        ).assertCountEquals(1)
        compose.onAllNodesWithContentDescription(
            "Evolução da economia de corrida em 3 corridas na esteira",
            substring = true,
        ).assertCountEquals(1)
        compose.onAllNodesWithText("Rua").assertCountEquals(1)
        compose.onAllNodesWithText("Esteira").assertCountEquals(1)
        compose.onAllNodesWithText("Últimas corridas").assertCountEquals(2)
        compose.onAllNodesWithText("6:00 /km").assertCountEquals(1)
        compose.onAllNodesWithText("5:30 /km").assertCountEquals(1)
    }

    @Test
    fun `opens the period comparison from the trends entry card`() {
        var opened = false
        compose.setContent {
            McTheme(darkTheme = true) {
                TrendsContent(
                    state = TrendsUiState(
                        isLoading = false,
                        profile = profile(),
                        snapshot = snapshot(hasData = true),
                    ),
                    onComparePeriodsClick = { opened = true },
                )
            }
        }

        compose.onNodeWithTag("trends-compare-entry").assertIsDisplayed()
        compose.onNodeWithText("Compare seus períodos").assertIsDisplayed()
        compose.onNodeWithTag("trends-compare-entry").performClick()

        assertThat(opened).isTrue()
    }

    @Test
    fun `explains every load number on demand`() {
        setContent(
            TrendsUiState(
                isLoading = false,
                profile = profile(),
                snapshot = snapshot(hasData = true),
            ),
        )

        val list = compose.onNodeWithTag("trends-list")
        list.performScrollToNode(hasText("Entenda cada número"))
        compose.onNodeWithTag("load-help-button").performClick()

        compose.onNodeWithTag("load-help-content").assertIsDisplayed()
        compose.onNodeWithText("Como ler a carga").assertIsDisplayed()
        compose.onNodeWithText("Média diária de esforço das últimas 6 semanas", substring = true)
            .assertIsDisplayed()
        compose.onNodeWithText("Negativo significa que a fadiga recente", substring = true)
            .assertIsDisplayed()
        compose.onNodeWithText("Carga dos últimos 7 dias dividida", substring = true)
            .assertExists()
    }

    private fun setContent(
        state: TrendsUiState,
        onPeriodSelected: (TrendsPeriod) -> Unit = {},
        onCheckInClick: () -> Unit = {},
        onImportClick: () -> Unit = {},
        onRetry: () -> Unit = {},
    ) {
        compose.setContent {
            McTheme(darkTheme = true) {
                TrendsContent(
                    state = state,
                    onPeriodSelected = onPeriodSelected,
                    onCheckInClick = onCheckInClick,
                    onImportClick = onImportClick,
                    onRetry = onRetry,
                )
            }
        }
    }

    private fun profile() = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        timezone = "America/Sao_Paulo",
    )

    private fun review() = WeeklyReview(
        weekStart = LocalDate.of(2026, 10, 19),
        weekEnd = LocalDate.of(2026, 10, 25),
        status = WeeklyReviewStatus.AVAILABLE,
        adherence = WeeklyAdherence(
            planned = 4,
            done = 2,
            verified = 1,
            manual = 1,
            legacy = 0,
            skipped = 2,
        ),
        volume = ReviewVolume(plannedMin = 150, executedMin = 100, percentOfPlan = 67),
        intensity = WeeklyIntensity(LocalDate.of(2026, 10, 19), 3_600, 1_800, 1_800),
        intensitySessions = 4,
        readiness = WeeklyReadiness(measuredDays = 5, averageScore = 48, redDays = 3),
        sleep = WeeklySleep(measuredNights = 6, averageMinutes = 451, shortNights = 3),
        observations = listOf(
            observation(WeeklyReviewObservationKind.ADHERENCE_PARTIAL),
            observation(WeeklyReviewObservationKind.VOLUME_BELOW_PLAN),
        ),
        ruleIds = listOf("R-REVIEW-01"),
        evidenceIds = emptyList(),
        confidence = DataConfidence.MEDIUM,
    )

    private fun emptyReview() = WeeklyReview(
        weekStart = LocalDate.of(2026, 10, 19),
        weekEnd = LocalDate.of(2026, 10, 25),
        status = WeeklyReviewStatus.EMPTY_NO_DATA,
        adherence = null,
        volume = null,
        intensity = null,
        intensitySessions = 0,
        readiness = null,
        sleep = null,
        observations = emptyList(),
        ruleIds = emptyList(),
        evidenceIds = emptyList(),
        confidence = DataConfidence.LOW,
    )

    private fun observation(kind: WeeklyReviewObservationKind) = WeeklyReviewObservation(
        kind = kind,
        ruleId = "R-REVIEW-01",
        evidenceIds = emptyList(),
        confidence = DataConfidence.MEDIUM,
    )

    private fun snapshot(hasData: Boolean, reliable: Boolean = true, acwrOverride: Double? = null): LoadSnapshot {
        val start = LocalDate.of(2026, 9, 19)
        val daily = List(42) { index ->
            DailyLoad(
                date = start.plusDays(index.toLong()),
                load = if (hasData && index >= 35) 50.0 else 0.0,
                metric = if (hasData && index >= 35) {
                    com.meucoach.core.domain.load.LoadMetric.RTSS
                } else {
                    null
                },
            )
        }
        return LoadSnapshot(
            daily = daily,
            ctlSeries = daily.map { if (hasData) it.load / 2 else 0.0 },
            atlSeries = daily.map { if (hasData) it.load else 0.0 },
            ctl = if (hasData) 10.0 else 0.0,
            atl = if (hasData) 20.0 else 0.0,
            tsb = if (hasData) -10.0 else 0.0,
            acuteAverage7d = if (hasData) 25.0 else 0.0,
            chronicAverage28d = if (hasData) 22.0 else 0.0,
            acwr = if (hasData) acwrOverride ?: 1.1 else null,
            monotony = if (hasData) 0.8 else null,
            missingDays = if (hasData) 35 else 42,
            coverage = LoadCoverage(
                daysInWindow = 28,
                daysWithLoad = if (hasData) 12 else 0,
                daysWithoutActivity = if (hasData) 16 else 28,
                daysWithoutData = 0,
                lastActivityAt = null,
                sourceFresh = true,
            ),
        ).let { snapshot ->
            if (hasData && !reliable) {
                snapshot.copy(
                    acwr = acwrOverride ?: 1.6,
                    monotony = 0.63,
                    coverage = LoadCoverage(
                        daysInWindow = 28,
                        daysWithLoad = 8,
                        daysWithoutActivity = 7,
                        daysWithoutData = 13,
                        lastActivityAt = null,
                        sourceFresh = true,
                        daysBeforeHistory = 13,
                    ),
                )
            } else {
                snapshot
            }
        }
    }
}
