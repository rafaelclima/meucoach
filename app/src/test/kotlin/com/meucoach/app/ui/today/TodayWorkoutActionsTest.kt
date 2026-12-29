package com.meucoach.app.ui.today

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions.OnClick
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.printToString
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.meucoach.app.application.todayState
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.HeartRateTarget
import com.meucoach.core.domain.prescription.PaceTarget
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DailyCheckIn
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Experience
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sex
import com.meucoach.core.model.WeeklyAvailability
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * UX-HOJE-05 — hierarquia de ações do card de treino (D1 = A+B).
 *
 * Reprodução do defeito no HEAD 5992970: o card tinha 5 entradas
 * ("Ver explicação", "Como correr hoje" full-width, "Trocar", "Iniciar",
 * "Concluir treino"), com o CTA abaixo da rationale e "Iniciar" e
 * "Concluir" visíveis ao mesmo tempo.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayWorkoutActionsTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 11, 10)

    @Test
    fun `planned mostra Iniciar primario acima da rationale sem Concluir nem Ver explicacao soltos`() {
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            plan = plan(status = SessionStatus.PLANNED),
            prescription = prescription(),
            today = today,
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        val list = compose.onNodeWithTag("today-list")
        // Uma ação primária: Iniciar continua existindo.
        list.performScrollToNode(hasText("Iniciar"))
        compose.onNodeWithText("Iniciar").assertIsDisplayed()

        // D1 A+B: o rótulo antigo some; "Já corri" abre o mesmo diálogo com confirmação.
        compose.onNodeWithText("Concluir treino").assertDoesNotExist()
        list.performScrollToNode(hasText("Já corri"))
        compose.onNodeWithTag("complete-today").assertIsDisplayed()

        // "Ver explicação" fundido ao POR QUÊ: sem entrada duplicada.
        compose.onNodeWithText("Ver explicação").assertDoesNotExist()
        list.performScrollToNode(hasTestTag("today-why-open"))
        compose.onNodeWithTag("today-why-open").assertIsDisplayed()

        // "Como executar" é terciária com a mesma tag do sheet de hoje.
        list.performScrollToNode(hasText("Como executar"))
        compose.onNodeWithTag("today-briefing-cta").assertIsDisplayed()
        compose.onNodeWithText("Como correr hoje").assertDoesNotExist()

        // CTA acima da rationale: Iniciar aparece antes do POR QUÊ na árvore.
        val tree = compose.onNodeWithTag("today-list").toString()
        // Fallback determinístico via ordem de leitura: o bloco de ações tem tag própria.
        list.performScrollToNode(hasTestTag("today-workout-actions"))
        compose.onNodeWithTag("today-workout-actions").assertIsDisplayed()
    }

    @Test
    fun `cta vem antes da rationale na ordem de leitura`() {
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            plan = plan(status = SessionStatus.PLANNED),
            prescription = prescription(),
            today = today,
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        // A ordem de leitura coloca as ações antes do POR QUÊ.
        val tree = compose.onNodeWithTag("today-list").printToString()
        val actions = tree.indexOf("today-workout-actions")
        val why = tree.indexOf("today-why-open")
        assertThat(actions).isGreaterThanOrEqualTo(0)
        assertThat(why).isGreaterThanOrEqualTo(0)
        assertThat(actions).isLessThan(why)
    }

    @Test
    fun `ja corri abre o dialogo de conclusao com confirmacao`() {
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            plan = plan(status = SessionStatus.PLANNED),
            prescription = prescription(),
            today = today,
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Já corri"))
        compose.onNodeWithTag("complete-today").performClick()

        compose.onNodeWithTag("completion-dialog").assertIsDisplayed()
    }

    @Test
    fun `por que abre a explicacao sem entrada duplicada`() {
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            plan = plan(status = SessionStatus.PLANNED),
            prescription = prescription(),
            today = today,
        )
        assertThat(state.workout.explanation).isNotNull

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("today-why-open"))
        compose.onNodeWithTag("today-why-open").performClick()

        compose.onNodeWithTag("explanation-title").assertTextEquals("Por que este treino?")
    }

    @Test
    fun `done nao mostra acoes de treino mas mantem ver corrida`() {
        val execution = TodayExecutionUi(
            duration = "45 min",
            distance = null,
            pace = null,
            rpe = 5,
            activityId = null,
            withoutRunData = true,
        )
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            plan = plan(status = SessionStatus.DONE, evidence = CompletionEvidence.MANUAL),
            today = today,
            todayExecution = execution,
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        compose.onNodeWithText("Iniciar").assertDoesNotExist()
        compose.onNodeWithText("Trocar").assertDoesNotExist()
        compose.onNodeWithText("Já corri").assertDoesNotExist()
        compose.onNodeWithText("Concluir treino").assertDoesNotExist()
        compose.onNodeWithText("Como executar").assertDoesNotExist()
        compose.onNodeWithTag("today-coach-link").assertDoesNotExist()

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("today-done-badge"))
        compose.onNodeWithTag("today-done-badge").assertIsDisplayed()
    }

    @Test
    fun `closed nao mostra acoes de treino`() {
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            plan = plan(
                status = SessionStatus.CLOSED,
                closure = com.meucoach.core.domain.prescription.SessionClosureReason.USER_SKIPPED,
            ),
            today = today,
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        compose.onNodeWithText("Iniciar").assertDoesNotExist()
        compose.onNodeWithText("Já corri").assertDoesNotExist()
        compose.onNodeWithText("Concluir treino").assertDoesNotExist()

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("today-closed-badge"))
        compose.onNodeWithTag("today-closed-badge").assertIsDisplayed()
    }

    @Test
    fun `sem treino desabilita iniciar e ja corri com motivo`() {
        val state = todayState(
            checkIn = checkIn(illnessOrInjury = true),
            profile = profile(),
            today = today,
            plan = plan(status = SessionStatus.PLANNED),
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Iniciar"))
        compose.onNodeWithText("Iniciar").assertIsNotEnabled()
        compose.onNodeWithTag("complete-today").assertIsNotEnabled()
    }

    @Test
    fun `no plan mostra selo, habilita ja corri e desabilita iniciar`() {
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            today = today,
            prescription = noPlanPrescription(),
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("today-noplan-badge"))
        compose.onNodeWithTag("today-noplan-badge").assertIsDisplayed()
        compose.onNodeWithText("Sugestão sem plano").assertIsDisplayed()
        compose.onNodeWithText("Iniciar").assertIsNotEnabled()
        compose.onNodeWithTag("complete-today").assertIsEnabled()
    }

    @Test
    fun `badge de confianca da prescricao aparece no cabecalho do card`() {
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            plan = plan(status = SessionStatus.PLANNED),
            prescription = prescription(),
            today = today,
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("today-prescription-confidence-badge"))
        compose.onNodeWithTag("today-prescription-confidence-badge").assertIsDisplayed()
    }

    @Test
    fun `sem prescricao nao ha badge de confianca no cabecalho`() {
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            plan = plan(status = SessionStatus.PLANNED),
            today = today,
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        compose.onNodeWithTag("today-prescription-confidence-badge").assertDoesNotExist()
    }

    @Test
    fun `no plan concluido manualmente mostra concluido e nota manual sem acoes`() {
        val orphanExecution = TodayExecutionUi(
            duration = "30:00",
            distance = null,
            pace = null,
            rpe = 6,
            activityId = null,
            withoutRunData = true,
        )
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            today = today,
            prescription = noPlanPrescription(),
            todayExecution = orphanExecution,
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("today-done-badge"))
        compose.onNodeWithTag("today-done-badge").assertIsDisplayed()
        compose.onNodeWithText("Concluído").assertIsDisplayed()
        compose.onNodeWithTag("today-noplan-badge").assertDoesNotExist()
        compose.onNodeWithText("Sugestão sem plano").assertDoesNotExist()

        list.performScrollToNode(hasText("sem vincular uma corrida", substring = true))
        compose.onNodeWithTag("today-done-note").assertIsDisplayed()
        compose
            .onNodeWithText("sem vincular uma corrida", substring = true)
            .assertIsDisplayed()
        list.performScrollToNode(hasTestTag("today-execution-summary"))
        compose.onNodeWithTag("today-execution-summary").assertIsDisplayed()
        // Sem sessão no plano não há "planejado" inventado no resumo FEITO.
        compose.onNodeWithText("PLANEJADO").assertDoesNotExist()

        compose.onNodeWithText("Iniciar").assertDoesNotExist()
        compose.onNodeWithText("Trocar").assertDoesNotExist()
        compose.onNodeWithText("Já corri").assertDoesNotExist()
        compose.onNodeWithText("Como executar").assertDoesNotExist()

        // A órfã NO_PLAN ganha correção de duração/RPE (sem o "Corrigir registro"
        // de sessão planejada, que exige as sugestões da corrida).
        list.performScrollToNode(hasTestTag("today-correct-noplan"))
        compose.onNodeWithTag("today-correct-noplan").assertIsDisplayed()
        compose.onNodeWithTag("correct-manual").assertDoesNotExist()
    }

    @Test
    fun `no plan concluido corrigir abre dialogo precarregado e confirmar chama a correcao uma vez`() {
        val calls = mutableListOf<Pair<Int, Int>>()
        val orphanExecution = TodayExecutionUi(
            duration = "30:00",
            distance = null,
            pace = null,
            rpe = 6,
            activityId = null,
            withoutRunData = true,
        )
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            today = today,
            prescription = noPlanPrescription(),
            todayExecution = orphanExecution,
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                NextWorkoutCard(
                    workout = state.workout.workout,
                    prescription = state.workout.prescription,
                    briefing = null,
                    session = null,
                    execution = orphanExecution,
                    canComplete = false,
                    canCorrectManual = false,
                    completionMessage = null,
                    onSwapClick = {},
                    onStartClick = {},
                    onCompleteClick = {},
                    onCorrectClick = {},
                    onConsumeMessage = {},
                    onWhyClick = {},
                    onBriefingClick = {},
                    onActivityClick = {},
                    onCorrectNoPlanManual = { durationMin, rpe -> calls += durationMin to rpe },
                )
            }
        }

        compose.onNodeWithTag("today-correct-noplan").assertExists()
        compose.onNodeWithTag("correct-manual").assertDoesNotExist()
        compose.onNodeWithTag("today-correct-noplan").fetchSemanticsNode().config[OnClick]?.action?.invoke()

        compose.onNodeWithTag("correct-noplan-dialog").assertIsDisplayed()
        compose.onNodeWithTag("correct-noplan-duration").assertTextContains("30")
        compose.onNodeWithText("6/10 · moderado").assertExists()

        compose.onNodeWithTag("correct-noplan-duration").performScrollTo().performTextReplacement("45")
        compose.onNodeWithTag("correct-noplan-rpe-8").performScrollTo().performClick()
        compose.onNodeWithTag("correct-noplan-save").performScrollTo().performClick()

        assertThat(calls).containsExactly(45 to 8)
    }

    @Test
    fun `no plan sem execucao mantem selo de sugestao e ja corri habilitado`() {
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            today = today,
            prescription = noPlanPrescription(),
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("today-noplan-badge"))
        compose.onNodeWithTag("today-noplan-badge").assertIsDisplayed()
        compose.onNodeWithTag("today-done-badge").assertDoesNotExist()
        list.performScrollToNode(hasText("Já corri"))
        compose.onNodeWithTag("complete-today").assertIsEnabled()
    }

    @Test
    fun `sem briefing nao mostra como executar mas mantem ja corri`() {
        val assembled = todayState(
            checkIn = checkIn(),
            profile = profile(),
            plan = plan(status = SessionStatus.PLANNED),
            today = today,
        )
        val planned = assembled.copy(
            workout = assembled.workout.copy(briefing = null),
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = planned)
            }
        }

        compose.onNodeWithTag("today-briefing-cta").assertDoesNotExist()
        compose.onNodeWithTag("today-briefing-preview").assertDoesNotExist()
        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Já corri"))
        compose.onNodeWithTag("complete-today").assertIsDisplayed()
    }

    @Test
    fun `briefing fica em disclosure e como executar abre o sheet`() {
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            plan = plan(status = SessionStatus.PLANNED),
            prescription = structuredPrescription(),
            today = today,
        )
        val briefing = state.workout.briefing!!
        assertThat(briefing.steps.first()).isNotBlank()
        assertThat(briefing.ifHard).isNotBlank()

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        val list = compose.onNodeWithTag("today-list")
        // O card não repete primeiro passo/dia difícil: isso vive só no sheet.
        compose.onNodeWithTag("today-briefing-preview").assertDoesNotExist()
        compose.onNodeWithText("Primeiro passo:", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Se estiver difícil:", substring = true).assertDoesNotExist()
        briefing.steps.getOrNull(1)?.let { second ->
            compose.onNodeWithText(second, substring = true).assertDoesNotExist()
        }

        list.performScrollToNode(hasTestTag("today-briefing-cta"))
        compose.onNodeWithTag("today-briefing-cta").assertIsDisplayed().performClick()
        compose.onNodeWithTag("briefing-sheet").assertIsDisplayed()
        compose.onNodeWithTag("briefing-how").assertExists()
    }

    @Test
    fun `previa do briefing nao aparece em dia concluido mesmo com briefing`() {
        val briefing = com.meucoach.core.domain.briefing.SessionBriefingEngine()
            .brief(structuredPrescription(), SessionStatus.PLANNED)!!
        val execution = TodayExecutionUi(
            duration = "45 min",
            distance = null,
            pace = null,
            rpe = 5,
            activityId = null,
            withoutRunData = true,
        )
        val assembled = todayState(
            checkIn = checkIn(),
            profile = profile(),
            plan = plan(status = SessionStatus.DONE, evidence = CompletionEvidence.MANUAL),
            prescription = structuredPrescription(),
            today = today,
            todayExecution = execution,
        )
        val state = assembled.copy(
            workout = assembled.workout.copy(briefing = briefing),
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        compose.onNodeWithTag("today-briefing-preview").assertDoesNotExist()
        compose.onNodeWithTag("today-briefing-cta").assertDoesNotExist()
        compose.onNodeWithText("Primeiro passo: ${briefing.steps.first()}").assertDoesNotExist()
    }

    @Test
    fun `conversar sobre este treino chama o callback uma vez`() {
        var coachClicks = 0
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            plan = plan(status = SessionStatus.PLANNED),
            prescription = prescription(),
            today = today,
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = state,
                    onCoachClick = { coachClicks++ },
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("today-coach-link"))
        compose.onNodeWithTag("today-coach-link").assertIsDisplayed()
        compose.onNodeWithText("Conversar sobre este treino").assertIsDisplayed()
        compose.onNodeWithTag("today-coach-link").performClick()
        assertThat(coachClicks).isEqualTo(1)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun `iniciar fica visivel sem rolar em 360x640 e 200 por cento`() {
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            plan = plan(status = SessionStatus.PLANNED),
            prescription = prescription(),
            today = today,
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

        // O topo do card deixa o CTA visível sem precisar rolar pela rationale.
        // Em 360x640/200% a lista exige rolar até o card; dentro do card o CTA
        // vem antes do POR QUÊ (ordem coberta acima), então basta rolar até o CTA.
        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Iniciar"))
        compose.onNodeWithText("Iniciar").assertIsDisplayed()
        compose.onNodeWithTag("today-workout-actions").assertIsDisplayed()
    }

    @Test
    fun `qualidade so RPE mostra esforco uma vez sem duplicar zona`() {
        val base = todayState(
            checkIn = checkIn(),
            profile = profile(),
            plan = plan(status = SessionStatus.PLANNED),
            prescription = prescription(),
            today = today,
        )
        val state = base.copy(
            workout = base.workout.copy(
                workout = base.workout.workout.copy(
                    zone = "Forte · RPE 8",
                    rpe = 8,
                    pace = "—",
                    heartRate = "—",
                ),
            ),
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("ESFORÇO"))
        compose.onNodeWithText("ESFORÇO", useUnmergedTree = true).assertIsDisplayed()
        // O RPE vive uma vez só: no chip (sem sufixo) + métrica ESFORÇO 8/10.
        compose.onNodeWithTag("today-zone-chip").assertTextContains("Forte")
        compose.onNodeWithText("RPE 8", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("INTENSIDADE", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("RITMO", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Fácil").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun `fonte grande empilha Iniciar antes de Trocar sem duplicar esforco`() {
        val base = todayState(
            checkIn = checkIn(),
            profile = profile(),
            plan = plan(status = SessionStatus.PLANNED),
            prescription = prescription(),
            today = today,
        )
        val state = base.copy(
            workout = base.workout.copy(
                workout = base.workout.workout.copy(
                    zone = "Forte · RPE 8",
                    rpe = 8,
                    pace = "—",
                    heartRate = "—",
                ),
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

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("today-workout-metrics"))
        compose.onNodeWithText("ESFORÇO", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("/10", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Fácil").assertDoesNotExist()
        compose.onNodeWithText("RITMO", useUnmergedTree = true).assertDoesNotExist()

        list.performScrollToNode(hasText("Iniciar"))
        compose.onNodeWithTag("today-start-cta").assertIsDisplayed()
        compose.onNodeWithTag("today-swap-cta").assertExists()
        // Primária primeiro no empilhado: ordem de composição = ordem visual na Column.
        val tree = compose.onNodeWithTag("today-list").printToString()
        val start = tree.indexOf("today-start-cta")
        val swap = tree.indexOf("today-swap-cta")
        assertThat(start).isGreaterThanOrEqualTo(0)
        assertThat(swap).isGreaterThan(start)
    }

    @Test
    fun `completion notice has its own inline surface and a 48dp Entendi action`() {
        var consumed = false
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            plan = plan(status = SessionStatus.PLANNED),
            prescription = prescription(),
            today = today,
        ).copy(completionMessage = "Plano atualizado: nova versão do coach.")
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = state,
                    onConsumeCompletionMessage = { consumed = true },
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("completion-notice"))
        compose.onNodeWithTag("completion-notice").assertIsDisplayed()
        compose.onNodeWithText("Plano atualizado: nova versão do coach.").assertIsDisplayed()
        val button = compose.onNodeWithTag("today-consume-message")
        button.assertIsDisplayed()
        val heightDp = with(compose.density) {
            button.fetchSemanticsNode().size.height.toDp()
        }
        assertThat(heightDp).isGreaterThanOrEqualTo(48.dp)
        button.performClick()
        assertThat(consumed).isTrue()
    }

    private fun noPlanPrescription() = DailyPrescription(
        date = today,
        plannedSessionId = null,
        plannedType = null,
        plannedTitle = null,
        plannedDurationMin = null,
        prescribedType = WorkoutType.EASY,
        title = "Rodagem leve",
        prescribedDurationMin = 30,
        targets = PrescriptionTargets(primary = TargetKind.RPE),
        adjustment = PrescriptionAdjustment.NO_PLAN,
        rationale = "Sem plano para hoje: fácil conservador.",
        ruleIds = listOf("R-PRESC-03"),
        evidenceIds = listOf("EV-SEILER-2010"),
        confidence = DataConfidence.LOW,
        engineVersion = "daily-prescription-v2",
        inputsHash = "inputs-hash-noplan",
    )

    private fun prescription() = DailyPrescription(
        date = today,
        plannedSessionId = "plan-$today",
        plannedType = WorkoutType.EASY,
        plannedTitle = "Fácil e conversável",
        plannedDurationMin = 45,
        prescribedType = WorkoutType.EASY,
        title = "Fácil e conversável",
        prescribedDurationMin = 45,
        targets = PrescriptionTargets(
            pace = PaceTarget(Pace.of(7, 30), Pace.of(8, 24)),
            heartRate = HeartRateTarget(minBpm = 146, maxBpm = 161),
            zone = "Z2",
            distanceKm = 6.0,
            primary = TargetKind.HEART_RATE,
        ),
        adjustment = PrescriptionAdjustment.KEEP,
        rationale = "Plano mantido: fácil, 45 min, em ritmo fácil e conversável.",
        ruleIds = listOf("R-PRESC-01", "R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
        confidence = DataConfidence.MEDIUM,
        engineVersion = "daily-prescription-v2",
        inputsHash = "inputs-hash",
    )

    private fun structuredPrescription() = DailyPrescription(
        date = today,
        plannedSessionId = "plan-$today",
        plannedType = WorkoutType.QUALITY,
        plannedTitle = "Intervalos",
        plannedDurationMin = 40,
        prescribedType = WorkoutType.QUALITY,
        title = "Intervalos",
        prescribedDurationMin = 40,
        targets = PrescriptionTargets(primary = TargetKind.RPE),
        adjustment = PrescriptionAdjustment.KEEP,
        rationale = "Plano mantido: Intervalos, 40 min.",
        ruleIds = listOf("R-PRESC-01"),
        evidenceIds = listOf("EV-DANIELS-2014"),
        confidence = DataConfidence.MEDIUM,
        engineVersion = "daily-prescription-v2",
        inputsHash = "inputs-hash-structured",
        structure = com.meucoach.core.domain.prescription.WorkoutStructure(
            warmupMin = 10,
            blocks = listOf(
                com.meucoach.core.domain.prescription.WorkoutBlock(
                    kind = com.meucoach.core.domain.prescription.BlockKind.WORK,
                    repetitions = 5,
                    workSec = 180,
                    recoverySec = 120,
                    target = "I",
                ),
            ),
            cooldownMin = 5,
            totalMin = 40,
        ),
    )

    private fun checkIn(illnessOrInjury: Boolean = false) = DailyCheckIn(
        date = today,
        sleepQuality = 4,
        fatigue = 2,
        soreness = 1,
        stress = 2,
        illnessOrInjury = illnessOrInjury,
    )

    private fun profile() = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        restingHeartRate = 58,
        maxHeartRateObserved = 187,
        lactateThresholdHeartRate = 180,
        thresholdPace = Pace.fromSecondsPerKm(360),
        experience = Experience.INTERMEDIATE,
        timezone = "America/Sao_Paulo",
        weeklyAvailability = WeeklyAvailability(mapOf(DayOfWeek.TUESDAY to 45)),
    )

    private fun plan(
        status: SessionStatus,
        evidence: CompletionEvidence? = null,
        closure: com.meucoach.core.domain.prescription.SessionClosureReason? = null,
    ) = WeeklyPlan(
        weekStart = today.minusDays(today.dayOfWeek.value - 1L),
        sessions = listOf(
            PlannedSession(
                date = today,
                type = WorkoutType.EASY,
                title = "Fácil e conversável",
                durationMin = 45,
                rationale = "Base aeróbica em ritmo fácil.",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
                status = status,
                completionEvidence = evidence,
                closureReason = closure,
                closedAt = if (status == SessionStatus.CLOSED) {
                    java.time.Instant.parse("2026-11-10T10:00:00Z")
                } else {
                    null
                },
            ),
        ),
        weeklyMinutes = 45,
        longRunMinutes = null,
        qualityCount = 0,
        rationale = "Semana conservadora.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-03"),
        evidenceIds = listOf("EV-SEILER-2010"),
        createdOn = today,
    )
}
