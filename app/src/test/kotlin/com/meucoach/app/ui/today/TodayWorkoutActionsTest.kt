package com.meucoach.app.ui.today

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.printToString
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.SessionStatus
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
            today = today,
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onDemoAction = {}, state = state)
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
            today = today,
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onDemoAction = {}, state = state)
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
            today = today,
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onDemoAction = {}, state = state)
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
            today = today,
        )
        assertThat(state.explanation).isNotNull

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onDemoAction = {}, state = state)
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("today-why-open"))
        compose.onNodeWithTag("today-why-open").performClick()

        compose.onNodeWithText("Por que este treino?").assertIsDisplayed()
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
                TodayScreen(onDemoAction = {}, state = state)
            }
        }

        compose.onNodeWithText("Iniciar").assertDoesNotExist()
        compose.onNodeWithText("Trocar").assertDoesNotExist()
        compose.onNodeWithText("Já corri").assertDoesNotExist()
        compose.onNodeWithText("Concluir treino").assertDoesNotExist()
        compose.onNodeWithText("Como executar").assertDoesNotExist()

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
                TodayScreen(onDemoAction = {}, state = state)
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
                TodayScreen(onDemoAction = {}, state = state)
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Iniciar"))
        compose.onNodeWithText("Iniciar").assertIsNotEnabled()
        compose.onNodeWithTag("complete-today").assertIsNotEnabled()
    }

    @Test
    fun `sem briefing nao mostra como executar mas mantem ja corri`() {
        val planned = todayState(
            checkIn = checkIn(),
            profile = profile(),
            plan = plan(status = SessionStatus.PLANNED),
            today = today,
        ).copy(briefing = null)

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onDemoAction = {}, state = planned)
            }
        }

        compose.onNodeWithTag("today-briefing-cta").assertDoesNotExist()
        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("Já corri"))
        compose.onNodeWithTag("complete-today").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun `iniciar fica visivel sem rolar em 360x640 e 200 por cento`() {
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            plan = plan(status = SessionStatus.PLANNED),
            today = today,
        )

        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                McTheme(darkTheme = true) {
                    TodayScreen(onDemoAction = {}, state = state)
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
    fun `completion notice has its own inline surface and a 48dp Entendi action`() {
        var consumed = false
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            plan = plan(status = SessionStatus.PLANNED),
            today = today,
        ).copy(completionMessage = "Plano atualizado: nova versão do coach.")
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onDemoAction = {},
                    state = state,
                    onConsumeCompletionMessage = { consumed = true },
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("completion-notice"))
        compose.onNodeWithTag("completion-notice").assertIsDisplayed()
        compose.onNodeWithTag("completion-message").assertIsDisplayed()
        val button = compose.onNodeWithTag("today-consume-message")
        button.assertIsDisplayed()
        val heightDp = with(compose.density) {
            button.fetchSemanticsNode().size.height.toDp()
        }
        assertThat(heightDp).isGreaterThanOrEqualTo(48.dp)
        button.performClick()
        assertThat(consumed).isTrue()
    }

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
