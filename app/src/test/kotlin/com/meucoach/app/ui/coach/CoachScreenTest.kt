package com.meucoach.app.ui.coach

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.application.ReplanChangeKind
import com.meucoach.app.coach.CoachGuardsContext
import com.meucoach.app.coach.CoachNextContext
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.app.ui.replan.LessTimeChange
import com.meucoach.app.ui.replan.LessTimeDayUi
import com.meucoach.app.ui.replan.MissedSessionUi
import com.meucoach.app.ui.replan.ReplanChangeUi
import com.meucoach.app.ui.replan.ReplanSuggestionUi
import com.meucoach.app.ui.replan.ReplanUiState
import com.meucoach.app.ui.replan.ReplanVersionChangeUi
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.briefing.SessionBriefing
import com.meucoach.core.domain.coach.CoachGuard
import com.meucoach.core.domain.coach.CoachGuardKind
import com.meucoach.core.domain.coach.CoachNextSubject
import com.meucoach.core.domain.coach.CoachRunAnalysisCalculator
import com.meucoach.core.domain.coach.CoachRunAnalysisPackBuilder
import com.meucoach.core.domain.coach.CoachRunInput
import com.meucoach.core.domain.coach.CoachSection
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.QualityBlockReason
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.readiness.ReadinessComponent
import com.meucoach.core.domain.readiness.ReadinessFlag
import com.meucoach.core.domain.readiness.ReadinessResult
import com.meucoach.core.domain.replan.ReplanCause
import com.meucoach.core.domain.replan.ReplanTrigger
import com.meucoach.core.domain.review.WeeklyAdherence
import com.meucoach.core.domain.review.WeeklyReview
import com.meucoach.core.domain.review.WeeklyReviewObservation
import com.meucoach.core.domain.review.WeeklyReviewObservationKind
import com.meucoach.core.domain.review.WeeklyReviewStatus
import com.meucoach.core.domain.review.WeeklyVolume
import com.meucoach.core.model.ActivityLap
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Pace
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.RaceEvent
import com.meucoach.core.model.ReadinessLevel
import com.meucoach.core.model.Sport
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CoachScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @After
    fun settleAnimations() {
        // Quick replies animate the feed scroll on the main clock. Let it
        // finish before the rule disposes, so `Dispatchers.Main` is free for
        // the next test class (otherwise coroutines-test warns/throws).
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
    }

    @Test
    fun `mostra a narrativa e o resumo deterministico da semana`() {
        setContent(
            review = review(),
            reviewState = CoachReviewState.Ready(
                title = "Semana passada",
                body = "Você cumpriu a maior parte do que planejou.",
                bullets = listOf("Mantenha o ritmo leve"),
            ),
        )

        compose.onNodeWithTag("coach-quick-lookback").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-lookback-review").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-review-card").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Semana de 09/11 a 15/11").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Você cumpriu a maior parte do que planejou.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-review-numbers").assertDoesNotExist()

        compose.onNodeWithTag("coach-review-numbers-toggle").performScrollTo().performClick()

        compose.onNodeWithText("3 de 4 sessões concluídas").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("75%").assertExists()
        compose.onNodeWithText("Volume: 120 min planejados", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `fallback mantem o resumo do plano com as observacoes`() {
        setContent(
            review = review(),
            reviewState = CoachReviewState.Fallback("O Coach não respondeu."),
        )

        compose.onNodeWithTag("coach-quick-lookback").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-lookback-review").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-review-numbers-toggle").performScrollTo().performClick()
        compose.onNodeWithText("O que a semana mostrou").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("3 de 4 sessões planejadas foram concluídas.", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText("Você cumpriu a maior parte do que planejou.").assertDoesNotExist()
    }

    @Test
    fun `semana sem dados explica a ausencia sem inventar`() {
        setContent(
            review = WeeklyReview(
                weekStart = LocalDate.of(2026, 11, 9),
                weekEnd = LocalDate.of(2026, 11, 15),
                status = WeeklyReviewStatus.EMPTY_NO_DATA,
                adherence = null,
                volume = null,
                quality = null,
                intensity = null,
                intensitySessions = 0,
                readiness = null,
                sleep = null,
                observations = emptyList(),
                ruleIds = emptyList(),
                evidenceIds = emptyList(),
                confidence = DataConfidence.LOW,
            ),
            reviewState = CoachReviewState.Unavailable,
        )

        compose.onNodeWithTag("coach-quick-lookback").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-lookback-review").performClick()
        compose.waitForIdle()
        compose.onNodeWithText(
            "Não há plano, corridas ou check-ins registrados nessa semana.",
        ).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `acoes rapidas cabem em tres chips com sheets`() {
        var plain = 0
        var missed = 0
        var lessTime = 0
        setContent(
            onReplanRequest = { plain++ },
            onReplanRequestMissed = { missed++ },
            onReplanRequestLessTime = { lessTime++ },
        )

        compose.onNodeWithTag("coach-quick-adjust").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-adjust-generic").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-quick-adjust").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-adjust-missed").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-quick-adjust").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-adjust-less-time").performClick()
        compose.waitForIdle()

        assertThat(plain).isEqualTo(1)
        assertThat(missed).isEqualTo(1)
        assertThat(lessTime).isEqualTo(1)
    }

    @Test
    fun `perdi um treino abre o picker e a selecao chama o callback`() {
        val monday = LocalDate.of(2026, 11, 2)
        var selected: LocalDate? = null
        setContent(
            replan = ReplanUiState(
                missedSessions = listOf(
                    MissedSessionUi(date = monday, title = "Fácil e conversável", durationMin = 30),
                ),
            ),
            onReplanMissedSelected = { selected = it },
        )

        compose.onNodeWithTag("coach-missed-sheet").assertIsDisplayed()
        compose.onNodeWithText("Seg 02/11 · Fácil e conversável · 30 min").assertIsDisplayed()
        compose.onNodeWithTag("coach-missed-2026-11-02").performClick()

        assertThat(selected).isEqualTo(monday)
    }

    @Test
    fun `picker de treino perdido vazio explica a ausencia`() {
        setContent(replan = ReplanUiState(missedSessions = emptyList()))

        compose.onNodeWithTag("coach-missed-empty").assertIsDisplayed()
        compose.onNodeWithText("Não encontrei treinos perdidos nesta semana.").assertIsDisplayed()
    }

    @Test
    fun `menos tempo valida os minutos localmente antes de avaliar`() {
        val friday = LocalDate.of(2026, 11, 6)
        var reviewed: List<LessTimeChange>? = null
        setContent(
            replan = ReplanUiState(
                lessTimeDays = listOf(LessTimeDayUi(date = friday, currentMinutes = 40)),
            ),
            onReplanLessTimeSelected = { reviewed = it },
        )

        compose.onNodeWithTag("coach-less-time-sheet").assertIsDisplayed()
        compose.onNodeWithTag("coach-less-time-minutes").performTextInput("40")
        compose.onNodeWithTag("coach-less-time-review").performClick()

        compose.onNodeWithTag("coach-less-time-error").assertIsDisplayed()
        assertThat(reviewed).isNull()

        compose.onNodeWithTag("coach-less-time-minutes").performTextClearance()
        compose.onNodeWithTag("coach-less-time-minutes").performTextInput("25")
        compose.onNodeWithTag("coach-less-time-review").performClick()

        assertThat(reviewed).containsExactly(LessTimeChange(friday, 25))
    }

    @Test
    fun `menos tempo permite remover mais de um dia`() {
        val thursday = LocalDate.of(2026, 11, 5)
        val friday = LocalDate.of(2026, 11, 6)
        var reviewed: List<LessTimeChange>? = null
        setContent(
            replan = ReplanUiState(
                lessTimeDays = listOf(
                    LessTimeDayUi(date = thursday, currentMinutes = 25),
                    LessTimeDayUi(date = friday, currentMinutes = 30),
                ),
            ),
            onReplanLessTimeSelected = { reviewed = it },
        )

        compose.onNodeWithTag("coach-less-time-day-$friday").performClick()
        compose.onNodeWithTag("coach-less-time-minutes").performTextInput("0")
        compose.onNodeWithTag("coach-less-time-review").performClick()

        assertThat(reviewed).containsExactly(
            LessTimeChange(thursday, 0),
            LessTimeChange(friday, 0),
        )
    }

    @Test
    fun `sugestao mostra o pedido explicito do usuario`() {
        setContent(
            replan = ReplanUiState(
                planVersion = 1,
                suggestion = ReplanSuggestionUi(
                    versionFrom = 1,
                    versionTo = 2,
                    trigger = ReplanTrigger.USER_REQUEST,
                    causes = listOf(ReplanCause.TEMPORARY_AVAILABILITY),
                    headline = "Cabe no tempo que você tem?",
                    body = "Só os próximos dias mudam para caber nesse tempo.",
                    changes = emptyList(),
                    confidence = DataConfidence.MEDIUM,
                    requestNote = "Você indicou 20 min para sexta-feira (06/11).",
                ),
            ),
        )

        compose.onNodeWithText("Você indicou 20 min para sexta-feira (06/11).").assertIsDisplayed()
    }

    @Test
    fun `sugestao abre o sheet com diff sem selo de versao`() {
        var accepted = false
        setContent(
            replan = ReplanUiState(
                planVersion = 1,
                suggestion = ReplanSuggestionUi(
                    versionFrom = 1,
                    versionTo = 2,
                    trigger = ReplanTrigger.USER_REQUEST,
                    causes = listOf(ReplanCause.USER_REQUEST),
                    headline = "Reorganizar o resto da semana?",
                    body = "O que já passou e o treino de hoje ficam como estão.",
                    changes = listOf(
                        ReplanChangeUi(
                            date = LocalDate.of(2026, 11, 6),
                            kind = ReplanChangeKind.ADDED,
                            kindLabel = "Novo",
                            previousLabel = null,
                            nextLabel = "Fácil e conversável · 25 min",
                        ),
                    ),
                    confidence = DataConfidence.MEDIUM,
                ),
            ),
            onReplanAccept = { accepted = true },
        )

        compose.onNodeWithTag("replan-suggestion-sheet").assertIsDisplayed()
        compose.onNodeWithTag("replan-version").assertDoesNotExist()
        compose.onNodeWithText("v1 → v2").assertDoesNotExist()
        compose.onNodeWithText("Reorganizar o resto da semana?").assertIsDisplayed()
        compose.onNodeWithText("Fácil e conversável · 25 min").assertIsDisplayed()
        compose.onNodeWithTag("replan-accept").performScrollTo().performClick()

        assertThat(accepted).isTrue()
    }

    @Test
    fun `desfazer aparece depois de aplicar e tambem no sheet do diff`() {
        var undone = 0
        setContent(
            replan = ReplanUiState(
                planVersion = 2,
                canUndo = true,
                message = "Semana ajustada. O que já passou e o treino de hoje não mudaram.",
                lastChange = ReplanVersionChangeUi(
                    fromVersion = 1,
                    toVersion = 2,
                    reason = "Revisão pedida por você.",
                    changes = listOf(
                        ReplanChangeUi(
                            date = LocalDate.of(2026, 11, 6),
                            kind = ReplanChangeKind.MODIFIED,
                            kindLabel = "Muda",
                            previousLabel = "Fácil e conversável · 30 min",
                            nextLabel = "Fácil e conversável · 25 min",
                        ),
                    ),
                ),
            ),
            onReplanUndo = { undone++ },
        )

        compose.onNodeWithTag("replan-undo").performScrollTo().performClick()
        assertThat(undone).isEqualTo(1)

        compose.onNodeWithTag("replan-show-changes").performScrollTo().performClick()
        compose.onNodeWithTag("replan-changes-sheet").assertIsDisplayed()
        compose.onNodeWithTag("replan-sheet-undo").performClick()
        assertThat(undone).isEqualTo(2)
    }

    @Test
    fun `sem plano mostra um unico caminho acionavel`() {
        setContent(next = CoachNextUiState.Onboarding)

        compose.onNodeWithTag("coach-next-onboarding").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Monte seu plano para começar").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(
            "Complete perfil e disponibilidade, importe um treino ou faça a calibração.",
            substring = true,
        ).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-onboarding-profile").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-onboarding-calibration").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-onboarding-import").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Semana concluída.").assertDoesNotExist()
        compose.onNodeWithText("Nenhum bloqueio ativo — siga o plano.").assertDoesNotExist()
        compose.onNodeWithTag("coach-guards-card").assertDoesNotExist()
        compose.onNodeWithTag("coach-progress-card").assertDoesNotExist()
    }

    @Test
    fun `fallback exibe copy de corredor e nao o motivo tecnico`() {
        setContent(
            explanation = CoachExplanationState.Fallback(
                reason = "Resposta contém código interno: ADHERENCE_PARTIAL",
                planRationale = "Plano da semana.",
            ),
        )

        compose.onNodeWithTag("coach-fallback-reason").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("me enrolei", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("ADHERENCE_PARTIAL", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Resposta contém", substring = true).assertDoesNotExist()
    }

    @Test
    fun `fallback de rede mantem copy amigavel`() {
        setContent(
            explanation = CoachExplanationState.Fallback(
                reason = "Sem conexão aqui — te mostro o plano direto do app.",
                planRationale = "Plano da semana.",
            ),
        )

        compose.onNodeWithText(
            "Sem conexão aqui — te mostro o plano direto do app.",
            substring = true,
        ).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `evolucao no rodape revela o card sem secao intermediaria`() {
        setContent(
            progress = CoachProgressUiState.Ready(
                summary = emptyProgressSummary(),
                totalWeeks = 4,
                profile = null,
                today = monday,
            ),
        )

        compose.onNodeWithTag("coach-retro-prompt").assertDoesNotExist()
        compose.onNodeWithTag("coach-quick-lookback").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-lookback-progress").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-progress-card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `acoes do fallback ficam abaixo do cartao sem sobrepor`() {
        setContent(
            explanation = CoachExplanationState.Fallback(
                reason = "Sem conexão aqui — te mostro o plano direto do app.",
                planRationale = "Plano da semana.",
            ),
        )

        compose.onNodeWithTag("coach-fallback-reason").performScrollTo()
        val cardY = compose.onNodeWithTag("coach-fallback-reason")
            .fetchSemanticsNode().positionInRoot.y
        val actionY = compose.onNodeWithText("Tentar de novo")
            .fetchSemanticsNode().positionInRoot.y

        assertThat(cardY).isLessThan(actionY)
    }

    @Test
    fun `fallback longo comeca curto e expande os detalhes`() {
        val rationale = "Primeira frase com detalhe suficiente para ocupar uma bolha inteira e nao ser " +
            "engolida pela seguinte, mantendo o texto longo. " +
            "Segunda frase com detalhe suficiente para ocupar outra bolha inteira e manter o texto longo. " +
            "Terceira frase com detalhe suficiente para ocupar mais uma bolha inteira e garantir a expansao. " +
            "Quarta frase com detalhe suficiente para aparecer somente depois de tocar em ver detalhes."
        setContent(
            explanation = CoachExplanationState.Fallback(
                reason = "Resposta contém número fora do contexto: 2",
                planRationale = rationale,
            ),
        )

        compose.onNodeWithTag("coach-fallback-plan-toggle").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Quarta frase", substring = true).assertDoesNotExist()

        compose.onNodeWithTag("coach-fallback-plan-toggle").performClick()

        compose.onNodeWithText("Quarta frase", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Mostrar menos").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `proximo treino aparece no topo com o planejado`() {
        setContent(next = CoachNextUiState.Ready(trainingContext(monday.plusDays(1))))

        compose.onNodeWithTag("coach-next-card").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-date-divider").assertIsDisplayed()
        compose.onNodeWithText("Amanhã · Planejado: Rodagem · 30 min").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `dia de prova sem sessao na data mostra dia de prova`() {
        setContent(next = CoachNextUiState.Ready(raceContext(monday.plusDays(1))))

        compose.onNodeWithTag("coach-next-card").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Amanhã · Dia de prova").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Rodagem", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Semana concluída.").assertDoesNotExist()
    }

    @Test
    fun `prescricao rebaixada manda no titulo e o planejado fica secundario`() {
        setContent(
            next = CoachNextUiState.Ready(
                trainingContext(
                    date = monday,
                    prescription = prescription(
                        adjustment = PrescriptionAdjustment.DOWNGRADE,
                        reason = QualityBlockReason.SUBJECTIVE_MISSING,
                    ),
                ),
            ),
        )

        compose.onNodeWithText("Hoje · Rodagem · 25 min").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Ajustado para fácil. Falta seu check-in de hoje.", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithTag("coach-next-motive").assertExists()
        compose.onNodeWithTag("coach-next-planned").assertDoesNotExist()
    }

    @Test
    fun `prescricao de descanso nao mostra duracao de treino`() {
        setContent(
            next = CoachNextUiState.Ready(
                trainingContext(
                    date = monday,
                    prescription = prescription(
                        adjustment = PrescriptionAdjustment.REST,
                        reason = QualityBlockReason.ILLNESS_OR_RED_READINESS,
                        prescribedType = WorkoutType.REST,
                        prescribedTitle = "Descanso",
                        prescribedDuration = null,
                    ),
                ),
            ),
        )

        compose.onNodeWithText("Hoje · Descanso").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-next-checkin").assertDoesNotExist()
        compose.onNodeWithText("Dia de cuidado: o corpo pede descanso.", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `unlockHint cru com ACWR nao aparece no card`() {
        setContent(
            next = CoachNextUiState.Ready(
                trainingContext(
                    date = monday,
                    prescription = prescription(
                        adjustment = PrescriptionAdjustment.DOWNGRADE,
                        reason = QualityBlockReason.ACWR_HIGH,
                        unlockHint = "ACWR 1,50 > 1,50. Reduza a carga.",
                    ),
                ),
            ),
        )

        compose.onNodeWithText("ACWR", substring = true).assertDoesNotExist()
        compose.onNodeWithText("1,50", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Carga alta: dia leve.", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `hoje sem check-in oferece Fazer check-in`() {
        var checkedIn = 0
        compose.setContent {
            McTheme(darkTheme = true) {
                CoachScreen(
                    consented = true,
                    showConsent = false,
                    explanation = readyExplanation(),
                    onGrant = {},
                    onDismiss = {},
                    onRevoke = {},
                    onRetry = {},
                    next = CoachNextUiState.Ready(trainingContext(date = monday)),
                    onNextCheckIn = { checkedIn++ },
                )
            }
        }

        compose.onNodeWithTag("coach-next-checkin").performScrollTo().performClick()
        assertThat(checkedIn).isEqualTo(1)
    }

    @Test
    fun `coach nao repete o score de prontidao no anexo`() {
        setContent(
            next = CoachNextUiState.Ready(
                trainingContext(
                    date = monday,
                    readiness = readiness(82, ReadinessLevel.GREEN, emptySet()),
                    hasCheckIn = true,
                ),
            ),
        )

        compose.onNodeWithTag("coach-next-card").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-next-readiness").assertDoesNotExist()
        compose.onNodeWithText("82/100", substring = true).assertDoesNotExist()
    }

    @Test
    fun `prontidao sem dados nao mostra moderada inventada`() {
        setContent(
            next = CoachNextUiState.Ready(
                trainingContext(
                    date = monday,
                    readiness = readiness(
                        score = 50,
                        level = ReadinessLevel.AMBER,
                        flags = setOf(
                            ReadinessFlag.INSUFFICIENT_DATA,
                            ReadinessFlag.SUBJECTIVE_MISSING,
                        ),
                    ),
                ),
            ),
        )

        compose.onNodeWithText("ainda não medida", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Prontidão Moderada", substring = true).assertDoesNotExist()
    }

    @Test
    fun `amanha nao mostra semaforo`() {
        setContent(
            next = CoachNextUiState.Ready(
                trainingContext(
                    date = monday.plusDays(1),
                    readiness = readiness(82, ReadinessLevel.GREEN, emptySet()),
                    hasCheckIn = true,
                ),
            ),
        )

        compose.onNodeWithTag("coach-next-readiness").assertDoesNotExist()
    }

    @Test
    fun `conteudo local aparece sem consentimento e a IA fica opcional`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                CoachScreen(
                    consented = false,
                    showConsent = true,
                    explanation = CoachExplanationState.Unavailable,
                    onGrant = {},
                    onDismiss = {},
                    onRevoke = {},
                    onRetry = {},
                    next = CoachNextUiState.Ready(trainingContext(monday.plusDays(1))),
                    guards = CoachGuardsUiState.Ready(CoachGuardsContext(emptyList())),
                    progress = CoachProgressUiState.Ready(
                        summary = emptyProgressSummary(),
                        totalWeeks = 4,
                        profile = null,
                        today = monday,
                    ),
                )
            }
        }

        compose.onNodeWithTag("coach-next-card").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-guards-card").assertDoesNotExist()
        compose.onNodeWithTag("coach-ai-invite").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-ai-grant").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-ai-later").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-quick-lookback").performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.onNodeWithTag("coach-lookback-progress")
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.onNodeWithTag("coach-progress-card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `depois mantem ativar IA persistente`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                CoachScreen(
                    consented = false,
                    showConsent = false,
                    explanation = CoachExplanationState.Unavailable,
                    onGrant = {},
                    onDismiss = {},
                    onRevoke = {},
                    onRetry = {},
                    next = CoachNextUiState.Ready(trainingContext(monday.plusDays(1))),
                )
            }
        }

        compose.onNodeWithTag("coach-ai-grant").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-ai-later").assertDoesNotExist()
    }

    @Test
    fun `onboarding leva a perfil calibracao e importacao`() {
        var profile = 0
        var calibration = 0
        var import = 0
        compose.setContent {
            McTheme(darkTheme = true) {
                CoachScreen(
                    consented = false,
                    showConsent = true,
                    explanation = CoachExplanationState.Unavailable,
                    onGrant = {},
                    onDismiss = {},
                    onRevoke = {},
                    onRetry = {},
                    next = CoachNextUiState.Onboarding,
                    onOnboardingProfile = { profile++ },
                    onOnboardingCalibration = { calibration++ },
                    onOnboardingImport = { import++ },
                )
            }
        }

        compose.onNodeWithTag("coach-onboarding-profile").performScrollTo().performClick()
        compose.onNodeWithTag("coach-onboarding-calibration").performScrollTo().performClick()
        compose.onNodeWithTag("coach-onboarding-import").performScrollTo().performClick()

        assertThat(profile).isEqualTo(1)
        assertThat(calibration).isEqualTo(1)
        assertThat(import).isEqualTo(1)
    }

    @Test
    fun `erro do proximo treino tem tentar de novo`() {
        var retried = 0
        compose.setContent {
            McTheme(darkTheme = true) {
                CoachScreen(
                    consented = true,
                    showConsent = false,
                    explanation = CoachExplanationState.Ready(
                        title = "Semana atual",
                        body = "Plano da semana.",
                        bullets = emptyList(),
                    ),
                    onGrant = {},
                    onDismiss = {},
                    onRevoke = {},
                    onRetry = {},
                    next = CoachNextUiState.Error("Sem conexão."),
                    onNextRetry = { retried++ },
                )
            }
        }

        compose.onNodeWithTag("coach-next-retry").performScrollTo().performClick()
        assertThat(retried).isEqualTo(1)
    }

    @Test
    fun `proximo leva ao Hoje`() {
        var today = 0
        compose.setContent {
            McTheme(darkTheme = true) {
                CoachScreen(
                    consented = true,
                    showConsent = false,
                    explanation = CoachExplanationState.Ready(
                        title = "Semana atual",
                        body = "Plano da semana.",
                        bullets = emptyList(),
                    ),
                    onGrant = {},
                    onDismiss = {},
                    onRevoke = {},
                    onRetry = {},
                    next = CoachNextUiState.Ready(trainingContext(monday.plusDays(1))),
                    onNextToday = { today++ },
                )
            }
        }

        compose.onNodeWithTag("coach-next-today").performScrollTo().performClick()
        assertThat(today).isEqualTo(1)
    }

    private val monday = LocalDate.of(2026, 11, 16)

    private fun readyExplanation() = CoachExplanationState.Ready(
        title = "Semana atual",
        body = "Plano da semana.",
        bullets = emptyList(),
    )

    private fun session(
        date: LocalDate = monday.plusDays(1),
        type: WorkoutType = WorkoutType.EASY,
        title: String = "Rodagem",
        durationMin: Int = 30,
    ) = PlannedSession(
        date = date,
        type = type,
        title = title,
        durationMin = durationMin,
        rationale = "Base.",
        ruleIds = listOf("R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
        status = SessionStatus.PLANNED,
    )

    private fun doneSession() = PlannedSession(
        date = monday,
        type = WorkoutType.EASY,
        title = "Rodagem",
        durationMin = 30,
        rationale = "Base.",
        ruleIds = listOf("R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
        status = SessionStatus.DONE,
        completionEvidence = CompletionEvidence.MANUAL,
    )

    private fun trainingContext(
        date: LocalDate = monday.plusDays(1),
        prescription: DailyPrescription? = null,
        readiness: ReadinessResult? = null,
        hasCheckIn: Boolean = false,
        sleepMinutes: Int? = null,
        todaySession: PlannedSession? = null,
        importedToday: Boolean = false,
    ) = CoachNextContext(
        subject = CoachNextSubject.Training(session(date)),
        today = monday,
        hasPlan = true,
        hasProfile = true,
        athleteName = "Rafael",
        prescription = prescription,
        readiness = readiness,
        hasCheckIn = hasCheckIn,
        sleepMinutes = sleepMinutes,
        todaySession = todaySession ?: session(date).takeIf { date == monday },
        importedToday = importedToday,
    )

    private fun raceContext(date: LocalDate) = CoachNextContext(
        subject = CoachNextSubject.Race(
            RaceEvent(
                id = "race-1",
                distance = RaceDistance.FIVE_K,
                targetDate = date,
                createdAt = java.time.Instant.parse("2026-11-16T12:00:00Z"),
                updatedAt = java.time.Instant.parse("2026-11-16T12:00:00Z"),
            ),
        ),
        today = monday,
        hasPlan = true,
        hasProfile = true,
    )

    private fun prescription(
        adjustment: PrescriptionAdjustment,
        reason: QualityBlockReason? = null,
        prescribedType: WorkoutType = WorkoutType.EASY,
        prescribedTitle: String = "Rodagem",
        prescribedDuration: Int? = 25,
        unlockHint: String = "Faça o check-in de hoje para liberar o treino forte.",
    ) = DailyPrescription(
        date = monday,
        plannedSessionId = null,
        plannedType = WorkoutType.QUALITY,
        plannedTitle = "Ritmo forte",
        plannedDurationMin = 35,
        prescribedType = prescribedType,
        title = prescribedTitle,
        prescribedDurationMin = prescribedDuration,
        targets = PrescriptionTargets(primary = TargetKind.RPE),
        adjustment = adjustment,
        rationale = "Dia leve.",
        ruleIds = listOf("R-PRESC-02"),
        evidenceIds = listOf("EV-SAW-2016"),
        confidence = DataConfidence.MEDIUM,
        engineVersion = "daily-prescription-v6",
        inputsHash = "hash",
        qualityBlockReason = reason,
        decisionDetail = if (reason == null) null else "check-in de hoje ausente",
        unlockHint = if (reason == null) null else unlockHint,
    )

    private fun readiness(score: Int, level: ReadinessLevel, flags: Set<ReadinessFlag>) = ReadinessResult(
        score = score,
        level = level,
        confidence = DataConfidence.MEDIUM,
        components = if (ReadinessFlag.INSUFFICIENT_DATA in flags) {
            emptyMap()
        } else {
            mapOf(ReadinessComponent.SUBJECTIVE to score)
        },
        missing = emptySet(),
        flags = flags,
    )

    private fun emptyProgressSummary() = com.meucoach.core.domain.coach.CoachProgressSummary(
        availableWeeks = 0,
        plannedSessions = 0,
        doneSessions = 0,
        adherencePercent = null,
        plannedMinutes = 0,
        executedMinutes = 0,
        extraMinutes = 0,
        volumePercent = null,
        avgReadiness = null,
        redDays = 0,
        avgSleepMinutes = null,
        shortNights = 0,
        easyPercent28d = null,
    )

    @Test
    fun `travas aparecem com titulo e detalhe`() {
        setContent(
            next = CoachNextUiState.Ready(
                trainingContext(prescription = prescription(PrescriptionAdjustment.DOWNGRADE)),
            ),
            guards = CoachGuardsUiState.Ready(
                CoachGuardsContext(
                    listOf(
                        CoachGuard(
                            CoachGuardKind.RECOVERY,
                            "Recuperação até 18/11.",
                            "Teto de 30 min, sem qualidade nem longão.",
                        ),
                        CoachGuard(
                            CoachGuardKind.CALIBRATION,
                            "Base de carga em calibração.",
                            "5 de 28 dias com carga objetiva.",
                        ),
                    ),
                ),
            ),
        )

        compose.onNodeWithTag("coach-guards-card").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Recuperação até 18/11.", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText("Base de card em calibração.").assertDoesNotExist()
        compose.onNodeWithText("Base de carga em calibração.", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `mais de quatro travas expandem sob demanda`() {
        val five = (1..5).map {
            CoachGuard(
                CoachGuardKind.NO_AVAILABILITY,
                "Trava $it",
                "Detalhe $it.",
            )
        }
        setContent(
            next = CoachNextUiState.Ready(
                trainingContext(prescription = prescription(PrescriptionAdjustment.DOWNGRADE)),
            ),
            guards = CoachGuardsUiState.Ready(CoachGuardsContext(five)),
        )

        compose.onNodeWithText("Trava 2", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Trava 3", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("coach-guards-more").performScrollTo().performClick()
        compose.onNodeWithText("Trava 5", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `sem travas nao ocupa o feed`() {
        setContent(guards = CoachGuardsUiState.Ready(CoachGuardsContext(emptyList())))

        compose.onNodeWithTag("coach-guards-card").assertDoesNotExist()
        compose.onNodeWithText("Nenhum bloqueio ativo — siga o plano.").assertDoesNotExist()
    }

    @Test
    fun `travas escondidas quando dia mantido`() {
        setContent(
            next = CoachNextUiState.Ready(
                trainingContext(prescription = prescription(PrescriptionAdjustment.KEEP)),
            ),
            guards = CoachGuardsUiState.Ready(
                CoachGuardsContext(
                    listOf(
                        CoachGuard(
                            CoachGuardKind.STRAIN,
                            "Pico de esforço.",
                            "Carga da semana acima do dobro da base — dia leve.",
                        ),
                    ),
                ),
            ),
        )

        compose.onNodeWithTag("coach-guards-card").assertDoesNotExist()
    }

    @Test
    fun `travas escondidas sem dia pronto`() {
        setContent(
            next = CoachNextUiState.Hidden,
            guards = CoachGuardsUiState.Ready(
                CoachGuardsContext(
                    listOf(
                        CoachGuard(
                            CoachGuardKind.STRAIN,
                            "Pico de esforço.",
                            "Carga da semana acima do dobro da base — dia leve.",
                        ),
                    ),
                ),
            ),
        )

        compose.onNodeWithTag("coach-guards-card").assertDoesNotExist()
    }

    @Test
    fun `erro das travas tem tentar de novo`() {
        var retried = 0
        compose.setContent {
            McTheme(darkTheme = true) {
                CoachScreen(
                    consented = true,
                    showConsent = false,
                    explanation = CoachExplanationState.Ready(
                        title = "Semana atual",
                        body = "Plano da semana.",
                        bullets = emptyList(),
                    ),
                    onGrant = {},
                    onDismiss = {},
                    onRevoke = {},
                    onRetry = {},
                    guards = CoachGuardsUiState.Error("Sem conexão."),
                    onGuardsRetry = { retried++ },
                )
            }
        }

        compose.onNodeWithTag("coach-guards-retry").performScrollTo().performClick()
        assertThat(retried).isEqualTo(1)
    }

    @Test
    fun `evolucao mostra os agregados das semanas`() {
        setContent(
            progress = CoachProgressUiState.Ready(
                summary = com.meucoach.core.domain.coach.CoachProgressSummary(
                    availableWeeks = 4,
                    plannedSessions = 9,
                    doneSessions = 6,
                    adherencePercent = 67,
                    plannedMinutes = 214,
                    executedMinutes = 219,
                    extraMinutes = 28,
                    volumePercent = 102,
                    avgReadiness = 62,
                    redDays = 1,
                    avgSleepMinutes = 360,
                    shortNights = 2,
                    easyPercent28d = 52,
                ),
                totalWeeks = 4,
                profile = null,
                today = LocalDate.of(2026, 11, 19),
            ),
        )

        compose.onNodeWithTag("coach-quick-lookback").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-lookback-progress").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-progress-card").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("6 de 9 sessões do plano (67%)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-progress-numbers").assertDoesNotExist()

        compose.onNodeWithTag("coach-progress-numbers-toggle").performScrollTo().performClick()

        compose.onNodeWithText("Planejado 3h34 · feito 3h39 (102%)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("52% fácil nos últimos 28 dias. O ideal é 80%.").performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText(
            "Sem índice de aptidão recente — você corre pelo esforço percebido.",
        ).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `evolucao vazia mostra caminho sem numero`() {
        setContent(
            progress = CoachProgressUiState.Ready(
                summary = com.meucoach.core.domain.coach.CoachProgressSummary(
                    availableWeeks = 0,
                    plannedSessions = 0,
                    doneSessions = 0,
                    adherencePercent = null,
                    plannedMinutes = 0,
                    executedMinutes = 0,
                    extraMinutes = 0,
                    volumePercent = null,
                    avgReadiness = null,
                    redDays = 0,
                    avgSleepMinutes = null,
                    shortNights = 0,
                    easyPercent28d = null,
                ),
                totalWeeks = 4,
                profile = null,
                today = LocalDate.of(2026, 11, 19),
            ),
        )

        compose.onNodeWithTag("coach-quick-lookback").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-lookback-progress").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Pouco histórico ainda.", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText("6 de 9 sessões do plano (67%)").assertDoesNotExist()
    }

    @Test
    fun `erro da evolucao tem tentar de novo`() {
        var retried = 0
        compose.setContent {
            McTheme(darkTheme = true) {
                CoachScreen(
                    consented = true,
                    showConsent = false,
                    explanation = CoachExplanationState.Ready(
                        title = "Semana atual",
                        body = "Plano da semana.",
                        bullets = emptyList(),
                    ),
                    onGrant = {},
                    onDismiss = {},
                    onRevoke = {},
                    onRetry = {},
                    progress = CoachProgressUiState.Error("Sem conexão."),
                    onProgressRetry = { retried++ },
                    onProgressTrends = {},
                )
            }
        }

        compose.onNodeWithTag("coach-quick-lookback").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-lookback-progress").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-progress-retry").performScrollTo().performClick()
        assertThat(retried).isEqualTo(1)
    }

    @Test
    fun `evolucao leva a Tendencias`() {
        var trends = 0
        compose.setContent {
            McTheme(darkTheme = true) {
                CoachScreen(
                    consented = true,
                    showConsent = false,
                    explanation = CoachExplanationState.Ready(
                        title = "Semana atual",
                        body = "Plano da semana.",
                        bullets = emptyList(),
                    ),
                    onGrant = {},
                    onDismiss = {},
                    onRevoke = {},
                    onRetry = {},
                    progress = CoachProgressUiState.Ready(
                        summary = com.meucoach.core.domain.coach.CoachProgressSummary(
                            availableWeeks = 0,
                            plannedSessions = 0,
                            doneSessions = 0,
                            adherencePercent = null,
                            plannedMinutes = 0,
                            executedMinutes = 0,
                            extraMinutes = 0,
                            volumePercent = null,
                            avgReadiness = null,
                            redDays = 0,
                            avgSleepMinutes = null,
                            shortNights = 0,
                            easyPercent28d = null,
                        ),
                        totalWeeks = 4,
                        profile = null,
                        today = LocalDate.of(2026, 11, 19),
                    ),
                    onProgressTrends = { trends++ },
                )
            }
        }

        compose.onNodeWithTag("coach-quick-lookback").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-lookback-progress").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-progress-trends").performScrollTo().performClick()
        assertThat(trends).isEqualTo(1)
    }

    @Test
    fun `sem api configurada o header diz plano no aparelho`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                CoachScreen(
                    consented = true,
                    aiAvailable = false,
                    showConsent = false,
                    explanation = CoachExplanationState.Unavailable,
                    onGrant = {},
                    onDismiss = {},
                    onRevoke = {},
                    onRetry = {},
                )
            }
        }

        compose.onNodeWithText("plano no aparelho").assertIsDisplayed()
        compose.onNodeWithTag("coach-quick-explain").assertDoesNotExist()
    }

    @Test
    fun `header mostra o transporte local com o modelo`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                CoachScreen(
                    consented = true,
                    showConsent = false,
                    headerStatus = CoachHeaderStatus(CoachTransport.LOCAL, "Gemma 4 E2B"),
                    explanation = CoachExplanationState.Unavailable,
                    onGrant = {},
                    onDismiss = {},
                    onRevoke = {},
                    onRetry = {},
                )
            }
        }

        compose.onNodeWithText("No aparelho · Gemma 4 E2B").assertIsDisplayed()
    }

    @Test
    fun `engrenagem do header abre o perfil`() {
        var settings = 0
        compose.setContent {
            McTheme(darkTheme = true) {
                CoachScreen(
                    consented = true,
                    showConsent = false,
                    explanation = CoachExplanationState.Unavailable,
                    onGrant = {},
                    onDismiss = {},
                    onRevoke = {},
                    onRetry = {},
                    onSettingsClick = { settings++ },
                )
            }
        }

        compose.onNodeWithTag("coach-chat-settings").performClick()

        assertThat(settings).isEqualTo(1)
    }

    @Test
    fun `pergunta persistida sem resposta oferece tentar de novo`() {
        val now = java.time.Instant.parse("2026-12-10T12:00:00Z")
        var retried: com.meucoach.core.domain.coach.ChatTurn.You? = null
        setContent(
            todayTurns = listOf(
                com.meucoach.core.domain.coach.ChatTurn.You("orphan-1", "o que é cadência?", now),
            ),
            onRetryPersistedTurn = { retried = it },
        )

        compose.onNodeWithTag("coach-orphan-retry").performScrollTo().performClick()

        assertThat(retried?.id).isEqualTo("orphan-1")
    }

    @Test
    fun `sem api e sem consentimento nao convida para ligar`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                CoachScreen(
                    consented = false,
                    aiAvailable = false,
                    showConsent = true,
                    explanation = CoachExplanationState.Unavailable,
                    onGrant = {},
                    onDismiss = {},
                    onRevoke = {},
                    onRetry = {},
                )
            }
        }

        compose.onNodeWithTag("coach-ai-invite").assertDoesNotExist()
        compose.onNodeWithTag("coach-ai-unavailable").assertIsDisplayed()
    }

    @Test
    fun `oferta de corrida nova aparece com CTA de 48 dp`() {
        var analyzed = 0
        setContent(
            runOffer = CoachRunAnalysisOffer(
                activityId = "run-1",
                date = LocalDate.of(2026, 11, 4),
                sport = Sport.RUNNING,
                distanceKm = 5.0,
                durationSec = 1_800,
            ),
            onAnalyzeRun = { analyzed++ },
        )

        compose.onNodeWithTag("coach-run-offer").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Você tem uma corrida nova. Quer a análise?").assertIsDisplayed()
        compose.onNodeWithTag("coach-run-offer-action").performScrollTo().performClick()

        assertThat(analyzed).isEqualTo(1)
    }

    @Test
    fun `card da analise aparece na thread sem duplicar a resposta persistida`() {
        val state = runAnalysisReady(automatic = false)
        val duplicate = com.meucoach.core.domain.coach.ChatTurn.Coach(
            id = "answer-run",
            title = "Resposta antiga duplicada",
            body = "Este texto não pode aparecer ao lado do cartão.",
            bullets = emptyList(),
            createdAt = java.time.Instant.parse("2026-11-04T12:00:00Z"),
            origin = com.meucoach.core.domain.coach.ChatTurn.Origin.ANSWER,
            inputsHash = state.inputsHash,
        )
        setContent(
            runAnalysis = state,
            exchanges = listOf(
                FreeExchange("e1", "analisa minha última corrida", FreeAnswerUiState.Attached),
            ),
            todayTurns = listOf(duplicate),
        )

        compose.onAllNodesWithTag("coach-run-analysis-card").assertCountEquals(1)
        compose.onNodeWithText("Resposta antiga duplicada").assertDoesNotExist()
        compose.onNodeWithText("Não consegui abrir a leitura").assertDoesNotExist()
    }

    @Test
    fun `toggle de analise automatica mora no como funciona`() {
        var auto: Boolean? = null
        setContent(
            autoAnalyzeRuns = true,
            onAutoAnalyzeChange = { auto = it },
        )

        compose.onNodeWithTag("coach-chat-info").performClick()
        compose.onNodeWithTag("coach-auto-analyze-toggle").assertIsDisplayed().performClick()

        assertThat(auto).isFalse()
    }

    @Test
    fun `header e composer expoem descricoes de TalkBack`() {
        setContent(consented = true)

        compose.onNodeWithContentDescription("Como funciona o Coach").assertExists()
        compose.onNodeWithContentDescription("Digite sua mensagem para o Coach").assertExists()
        compose.onNodeWithContentDescription("Enviar mensagem").assertExists()
    }

    @Test
    fun `chat header abre como funciona sem tecnices no corpo`() {
        setContent()

        compose.onNodeWithTag("coach-chat-header").assertIsDisplayed()
        compose.onNodeWithText("IA ligada").assertIsDisplayed()
        compose.onNodeWithText("IA ativa").assertDoesNotExist()
        compose.onNodeWithTag("coach-chat-info").performClick()
        compose.onNodeWithTag("coach-how-it-works-sheet").assertIsDisplayed()
        compose.onNodeWithText("As decisões de treino vêm do app", substring = true).assertIsDisplayed()
        compose.onNodeWithText("IA ativa neste aparelho.", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("coach-how-it-works-close").performClick()
        compose.onNodeWithTag("coach-how-it-works-sheet").assertDoesNotExist()
    }

    @Test
    fun `desativar IA mora no como funciona`() {
        var revoked = 0
        compose.setContent {
            McTheme(darkTheme = true) {
                CoachScreen(
                    consented = true,
                    showConsent = false,
                    explanation = readyExplanation(),
                    onGrant = {},
                    onDismiss = {},
                    onRevoke = { revoked++ },
                    onRetry = {},
                    next = CoachNextUiState.Hidden,
                )
            }
        }

        compose.onNodeWithTag("coach-disable").assertDoesNotExist()
        compose.onNodeWithTag("coach-chat-info").performClick()
        compose.onNodeWithTag("coach-disable").performClick()
        assertThat(revoked).isEqualTo(1)
        compose.onNodeWithTag("coach-how-it-works-sheet").assertDoesNotExist()
    }

    @Test
    fun `abertura conversa aparece antes do proximo treino`() {
        setContent(next = CoachNextUiState.Ready(trainingContext(monday.plusDays(1))))

        compose.onAllNodesWithTag("coach-chat-opening").onFirst().performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Amanhã · Planejado: Rodagem · 30 min")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `ajustar abre sheet com as tres opcoes`() {
        var missed = 0
        val echoes = mutableListOf<String>()
        setContent(onReplanRequestMissed = { missed++ }, onEchoQuestion = { echoes += it })

        compose.onNodeWithTag("coach-quick-adjust").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-adjust-sheet").assertIsDisplayed()
        compose.onNodeWithTag("coach-adjust-missed").performClick()
        compose.waitForIdle()
        assertThat(echoes).containsExactly("Perdi o treino de ontem")
        assertThat(missed).isEqualTo(1)
    }

    @Test
    fun `menos tempo sai do sheet de ajustar`() {
        var lessTime = 0
        val echoes = mutableListOf<String>()
        setContent(onReplanRequestLessTime = { lessTime++ }, onEchoQuestion = { echoes += it })

        compose.onNodeWithTag("coach-quick-adjust").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-adjust-less-time").performClick()
        compose.waitForIdle()
        assertThat(echoes).containsExactly("Tenho menos tempo essa semana")
        assertThat(lessTime).isEqualTo(1)
    }

    @Test
    fun `quick reply explica semana emite pergunta e pede a explicacao`() {
        var explained = 0
        val echoes = mutableListOf<String>()
        setContent(onExplain = { explained++ }, onEchoQuestion = { echoes += it })

        compose.onNodeWithTag("coach-quick-explain").performScrollTo().performClick()
        assertThat(echoes).containsExactly("Pode explicar minha semana?")
        assertThat(explained).isEqualTo(1)
    }

    @Test
    fun `toque duplo repassa as duas perguntas e a VM deduplica`() {
        val echoes = mutableListOf<String>()
        setContent(onEchoQuestion = { echoes += it })

        compose.onNodeWithTag("coach-quick-explain").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-quick-explain").performScrollTo().performClick()
        compose.waitForIdle()

        assertThat(echoes).containsExactly(
            "Pode explicar minha semana?",
            "Pode explicar minha semana?",
        )
    }

    @Test
    fun `atalhos cabem em tres chips sem botao morto`() {
        setContent()

        compose.onNodeWithTag("coach-quick-retro").assertDoesNotExist()
        compose.onNodeWithTag("coach-quick-review").assertDoesNotExist()
        compose.onNodeWithTag("coach-quick-progress").assertDoesNotExist()
        compose.onNodeWithTag("coach-quick-history").assertDoesNotExist()
        compose.onNodeWithTag("coach-quick-missed").assertDoesNotExist()
        compose.onNodeWithTag("coach-quick-less-time").assertDoesNotExist()
        compose.onNodeWithTag("coach-quick-explain").assertTextContains("Por quê?", substring = true)
        compose.onNodeWithTag("coach-quick-adjust").assertTextContains("Ajustar", substring = true)
        compose.onAllNodesWithTag("coach-quick-explain").assertCountEquals(1)
        compose.onAllNodesWithTag("coach-quick-adjust").assertCountEquals(1)
    }

    @Test
    fun `olhar pra tras mora num chip unico sem bolha-pergunta`() {
        setContent(
            review = review(),
            progress = CoachProgressUiState.Ready(
                summary = emptyProgressSummary(),
                totalWeeks = 4,
                profile = null,
                today = monday,
            ),
            history = CoachHistoryState.Ready(emptyList()),
        )

        compose.onNodeWithTag("coach-retro-prompt").assertDoesNotExist()
        compose.onNodeWithTag("coach-retro-bubble").assertDoesNotExist()
        compose.onNodeWithTag("coach-quick-lookback").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-lookback-sheet").assertDoesNotExist()
        compose.onNodeWithTag("coach-quick-lookback").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-lookback-sheet").assertIsDisplayed()
        compose.onNodeWithTag("coach-lookback-review").assertIsDisplayed()
        compose.onNodeWithTag("coach-lookback-progress").assertIsDisplayed()
        compose.onNodeWithTag("coach-lookback-history").assertIsDisplayed()
    }

    @Test
    fun `olhar pra tras abre semana passada e evolucao sem duplicar`() {
        val echoes = mutableListOf<String>()
        var explained = 0
        setContent(
            review = review(),
            reviewState = CoachReviewState.Ready(
                title = "Semana passada",
                body = "Você cumpriu a maior parte do que planejou.",
                bullets = emptyList(),
            ),
            progress = CoachProgressUiState.Ready(
                summary = emptyProgressSummary(),
                totalWeeks = 4,
                profile = null,
                today = monday,
            ),
            history = CoachHistoryState.Ready(emptyList()),
            onEchoQuestion = { echoes += it },
            onExplain = { explained++ },
        )

        compose.onNodeWithTag("coach-quick-lookback").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-lookback-review").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-review-card").performScrollTo().assertIsDisplayed()
        assertThat(echoes).containsExactly("Como foi minha semana passada?")

        compose.onNodeWithTag("coach-quick-lookback").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-lookback-progress").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-progress-card").performScrollTo().assertIsDisplayed()
        assertThat(echoes).containsExactly(
            "Como foi minha semana passada?",
            "Como estou evoluindo?",
        )
        assertThat(explained).isEqualTo(0)
    }

    @Test
    fun `importacao de hoje nao vira mensagem no feed`() {
        setContent(next = CoachNextUiState.Ready(trainingContext(importedToday = true)))

        compose.onNodeWithTag("coach-system-import").assertDoesNotExist()
        compose.onNodeWithTag("coach-import-ack").assertDoesNotExist()
        compose.onNodeWithText("Recebi sua corrida", substring = true).assertDoesNotExist()
    }

    @Test
    fun `treino feito aparece na abertura sem system turn`() {
        setContent(next = CoachNextUiState.Ready(trainingContext(todaySession = doneSession())))

        compose.onNodeWithTag("coach-chat-opening").assertTextContains(
            "Treino de hoje concluído",
            substring = true,
        )
        compose.onNodeWithTag("coach-system-done").assertDoesNotExist()
        compose.onNodeWithTag("coach-done-cheer").assertDoesNotExist()
    }

    @Test
    fun `treino pendente nao mostra conclusao`() {
        setContent(next = CoachNextUiState.Ready(trainingContext()))

        compose.onNodeWithTag("coach-chat-opening").assertTextContains("Hoje é descanso", substring = true)
        compose.onNodeWithTag("coach-system-done").assertDoesNotExist()
    }

    @Test
    fun `check-in feito aparece na abertura sem system turn`() {
        setContent(
            next = CoachNextUiState.Ready(
                trainingContext(
                    date = monday,
                    prescription = prescription(
                        adjustment = PrescriptionAdjustment.KEEP,
                    ),
                    hasCheckIn = true,
                ),
            ),
        )

        compose.onAllNodesWithTag("coach-chat-opening").onFirst()
            .assertTextContains("Check-in feito", substring = true)
        compose.onNodeWithTag("coach-system-checkin").assertDoesNotExist()
        compose.onNodeWithTag("coach-checkin-ack").assertDoesNotExist()
    }

    @Test
    fun `sem check-in a abertura pede check-in`() {
        setContent(next = CoachNextUiState.Ready(trainingContext(date = monday)))

        compose.onNodeWithTag("coach-chat-opening").assertTextContains("check-in", substring = true)
        compose.onNodeWithTag("coach-system-checkin").assertDoesNotExist()
    }

    @Test
    fun `abertura e anexo sobrevivem a fonte 200 porcento`() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                McTheme(darkTheme = true) {
                    CoachScreen(
                        consented = true,
                        showConsent = false,
                        explanation = CoachExplanationState.Unavailable,
                        onGrant = {},
                        onDismiss = {},
                        onRevoke = {},
                        onRetry = {},
                        next = CoachNextUiState.Ready(trainingContext(date = monday)),
                    )
                }
            }
        }

        compose.onAllNodesWithTag("coach-chat-opening").onFirst().assertIsDisplayed()
        compose.onNodeWithTag("coach-next-card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `abertura de prova fala boa prova`() {
        setContent(next = CoachNextUiState.Ready(raceContext(monday)))

        compose.onNodeWithTag("coach-chat-opening").assertTextContains("Boa prova", substring = true)
    }

    @Test
    fun `abertura sem check-in pede check-in`() {
        setContent(next = CoachNextUiState.Ready(trainingContext(monday)))

        compose.onNodeWithTag("coach-chat-opening").assertTextContains("check-in", substring = true)
    }

    @Test
    fun `digitando aparece enquanto a IA carrega`() {
        setContent(explanation = CoachExplanationState.Loading)

        compose.onNodeWithTag("coach-typing").assertIsDisplayed()
    }

    @Test
    fun `composer habilitado com opt-in mostra o campo`() {
        setContent()

        compose.onNodeWithTag("coach-composer-input").assertIsDisplayed()
        compose.onNodeWithTag("coach-composer-send").assertHasClickAction()
        compose.onNodeWithText("Ative a IA para digitar", substring = true)
            .assertDoesNotExist()
    }

    @Test
    fun `barra de input envolve o composer para ficar acima do teclado`() {
        setContent()

        // Regressão: sem o imePadding na barra, o teclado cobre o campo
        // e o usuário não vê o que digita.
        compose.onNodeWithTag("coach-input-bar").assertIsDisplayed()
        compose.onNodeWithTag("coach-composer-input").assertIsDisplayed()
        compose.onNodeWithTag("coach-composer-send").assertHasClickAction()
    }

    @Test
    fun `composer envia a mensagem digitada e limpa o campo`() {
        var sent: String? = null
        setContent(onSendFreeText = { sent = it })

        compose.onNodeWithTag("coach-composer-input").performTextInput("só tenho 30 min")
        compose.onNodeWithTag("coach-composer-send").performClick()

        assertThat(sent).isEqualTo("só tenho 30 min")
        compose.onNodeWithText("só tenho 30 min", substring = true).assertDoesNotExist()
    }

    @Test
    fun `composer trava o envio enquanto ha resposta carregando`() {
        setContent(
            exchanges = listOf(
                FreeExchange("e1", "o que tem hoje?", FreeAnswerUiState.Loading),
            ),
        )

        compose.onNodeWithTag("coach-composer-send").assertIsNotEnabled()
    }

    @Test
    fun `composer expoe descricoes de acessibilidade`() {
        setContent()

        compose.onNodeWithContentDescription("Digite sua mensagem para o Coach").assertIsDisplayed()
        compose.onNodeWithContentDescription("Enviar mensagem").assertHasClickAction()
    }

    @Test
    fun `composer some sem opt-in e mostra a dica`() {
        setContent(consented = false)

        compose.onNodeWithTag("coach-composer-input").assertDoesNotExist()
        compose.onNodeWithTag("coach-composer-send").assertDoesNotExist()
        compose.onNodeWithTag("coach-composer").assertIsDisplayed()
        compose.onNodeWithText("Ative a IA para digitar", substring = true).assertIsDisplayed()
    }

    @Test
    fun `referencia do motor aparece junto da resposta`() {
        setContent(
            exchanges = listOf(
                FreeExchange(
                    "e1",
                    "como corro hoje?",
                    FreeAnswerUiState.Ready(
                        listOf("Comece soltinho e encaixe o ritmo. Topa?"),
                        listOf("Ritmo: entre 6:04 e 6:32 por km", "FC: até 155 bpm"),
                    ),
                ),
            ),
        )

        compose.onNodeWithTag("coach-reference").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Referência do treino", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Ritmo: entre 6:04 e 6:32 por km", substring = true).performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `sem referencia nao mostra o cartao do motor`() {
        setContent(
            exchanges = listOf(
                FreeExchange("e1", "o que tem hoje?", FreeAnswerUiState.Ready(listOf("Fechado.", "Bora?"))),
            ),
        )

        compose.onNodeWithTag("coach-reference").assertDoesNotExist()
    }

    @Test
    fun `troca pergunta e resposta aparece adjacente no fluxo`() {
        setContent(
            exchanges = listOf(
                FreeExchange("e1", "o que tem hoje?", FreeAnswerUiState.Ready(listOf("Fechado.", "Bora?"))),
            ),
        )

        compose.onNodeWithText("o que tem hoje?").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Fechado.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Bora?").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `troca carregando mostra digitando junto a pergunta`() {
        setContent(
            exchanges = listOf(
                FreeExchange("e1", "o que tem hoje?", FreeAnswerUiState.Loading),
            ),
        )

        compose.onNodeWithText("o que tem hoje?").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-free-typing").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `troca sem resposta mostra so a pergunta`() {
        setContent(
            exchanges = listOf(
                FreeExchange("e1", "Perdi o treino de ontem", FreeAnswerUiState.Idle),
            ),
        )

        compose.onNodeWithText("Perdi o treino de ontem").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `fallback livre mostra a fala com tentar de novo`() {
        var retriedId: String? = null
        setContent(
            exchanges = listOf(
                FreeExchange("e1", "o que tem hoje?", FreeAnswerUiState.Fallback("Sem conexão com o Coach.")),
            ),
            onRetryFreeAnswer = { retriedId = it },
        )

        compose.onNodeWithTag("coach-free-fallback").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-free-retry").performScrollTo().performClick()

        assertThat(retriedId).isEqualTo("e1")
    }

    @Test
    fun `timeline de hoje mostra a conversa persistida em ordem`() {
        val now = java.time.Instant.parse("2026-12-01T12:00:00Z")
        setContent(
            next = CoachNextUiState.Empty,
            todayTurns = listOf(
                com.meucoach.core.domain.coach.ChatTurn.You(
                    "you-1",
                    "por que hoje é fácil?",
                    now.minusSeconds(120),
                ),
                com.meucoach.core.domain.coach.ChatTurn.Coach(
                    "message-1",
                    title = "Fácil",
                    body = "Porque o sono foi curto. Bora?",
                    bullets = emptyList(),
                    createdAt = now.minusSeconds(60),
                    origin = com.meucoach.core.domain.coach.ChatTurn.Origin.ANSWER,
                ),
            ),
        )

        compose.onNodeWithText("por que hoje é fácil?").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Fácil", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `thread persistida nao duplica a pergunta em voo`() {
        val now = java.time.Instant.parse("2026-12-01T12:00:00Z")
        val persisted = listOf(
            com.meucoach.core.domain.coach.ChatTurn.You("you-1", "o que tem hoje?", now),
        )
        val filtered = filterPersistedThread(persisted, setOf("o que tem hoje?"))

        assertThat(filtered).isEmpty()
    }

    @Test
    fun `thread persistida mantem o dia anterior fora do voo`() {
        val now = java.time.Instant.parse("2026-12-01T12:00:00Z")
        val persisted = listOf(
            com.meucoach.core.domain.coach.ChatTurn.You("you-old", "ontem?", now.minusSeconds(3600)),
            com.meucoach.core.domain.coach.ChatTurn.You("you-1", "o que tem hoje?", now),
        )
        val filtered = filterPersistedThread(persisted, setOf("o que tem hoje?"))

        assertThat(filtered.map { it.id }).containsExactly("you-old")
    }

    @Test
    fun `feed curto mostra os ultimos turnos e abre a conversa completa`() {
        val now = java.time.Instant.parse("2026-12-01T12:00:00Z")
        val turns = (1..4).flatMap { index ->
            listOf(
                com.meucoach.core.domain.coach.ChatTurn.You(
                    "you-$index",
                    "pergunta $index",
                    now.plusSeconds(index * 60L),
                ),
                com.meucoach.core.domain.coach.ChatTurn.Coach(
                    "answer-$index",
                    title = "resposta $index",
                    body = "corpo $index",
                    bullets = emptyList(),
                    createdAt = now.plusSeconds(index * 60L + 30),
                    origin = com.meucoach.core.domain.coach.ChatTurn.Origin.ANSWER,
                ),
            )
        }
        setContent(
            next = CoachNextUiState.Empty,
            todayTurns = turns,
            history = CoachHistoryState.Ready(turns),
        )

        compose.onNodeWithTag("coach-full-history").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-full-history")
            .assertTextContains("Ver conversa completa (8)", substring = true)
        compose.onNodeWithText("pergunta 1").assertDoesNotExist()
        compose.onNodeWithText("pergunta 4").performScrollTo().assertIsDisplayed()

        compose.onNodeWithTag("coach-full-history").performScrollTo().performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.onNodeWithTag("coach-history-sheet").assertIsDisplayed()
        compose.onNodeWithTag("coach-history-you-you-1").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `apply fica logo abaixo da pergunta que o pediu`() {
        setContent(
            exchanges = listOf(
                FreeExchange("apply-1", "Como aplico o treino de hoje?", FreeAnswerUiState.Attached),
            ),
            applyWorkout = applyState(),
        )

        compose.onNodeWithTag("coach-exchange-apply-1").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-exchange-apply-1")
            .onChildren()
            .filterToOne(hasTestTag("coach-apply-card"))
            .assertExists()
        compose.onAllNodesWithTag("coach-apply-card").assertCountEquals(1)
    }

    @Test
    fun `apply persistido reaparece no lugar e sem segundo plano`() {
        val now = java.time.Instant.parse("2026-12-01T12:00:00Z")
        setContent(
            next = CoachNextUiState.Empty,
            todayTurns = listOf(
                com.meucoach.core.domain.coach.ChatTurn.You(
                    "you-apply",
                    "Como aplico o treino de hoje?",
                    now,
                ),
                com.meucoach.core.domain.coach.ChatTurn.Coach(
                    "answer-apply",
                    title = "Como aplicar",
                    body = "Comece solto e feche inteiro. Bora?",
                    bullets = emptyList(),
                    createdAt = now.plusSeconds(30),
                    origin = com.meucoach.core.domain.coach.ChatTurn.Origin.ANSWER,
                    inputsHash = "apply|2026-12-02|rx-1",
                ),
            ),
        )

        compose.onNodeWithText("Como aplico o treino de hoje?").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Como aplicar", substring = true).performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithTag("coach-apply-card").assertCountEquals(0)
    }

    @Test
    fun `chips so ocupam espaco com o campo vazio e ocioso`() {
        setContent()

        compose.onNodeWithTag("coach-quick-replies").assertExists()
        compose.onNodeWithTag("coach-composer-input").performTextInput("oi")
        compose.onNodeWithTag("coach-quick-replies").assertDoesNotExist()
        compose.onNodeWithTag("coach-composer-input").performTextClearance()
        compose.onNodeWithTag("coach-quick-replies").assertExists()
    }

    @Test
    fun `chips somem enquanto uma resposta carrega`() {
        setContent(
            exchanges = listOf(
                FreeExchange("e1", "o que tem hoje?", FreeAnswerUiState.Loading),
            ),
        )

        compose.onNodeWithTag("coach-quick-replies").assertDoesNotExist()
    }

    @Test
    fun `feed curto e horario aparecem no tema claro`() {
        val now = java.time.Instant.parse("2026-12-01T12:00:00Z")
        setContent(
            next = CoachNextUiState.Empty,
            dark = false,
            zoneId = java.time.ZoneId.of("UTC"),
            todayTurns = listOf(
                com.meucoach.core.domain.coach.ChatTurn.You("you-1", "o que tem hoje?", now),
                com.meucoach.core.domain.coach.ChatTurn.Coach(
                    "answer-1",
                    title = "Fácil",
                    body = "Só rodagem leve. Bora?",
                    bullets = emptyList(),
                    createdAt = now.plusSeconds(60),
                    origin = com.meucoach.core.domain.coach.ChatTurn.Origin.ANSWER,
                ),
            ),
        )

        compose.onNodeWithText("12:00").assertExists()
        compose.onNodeWithText("12:01").assertExists()
        compose.onNodeWithTag("coach-timeline").assertIsDisplayed()
    }

    @Test
    fun `feed tail nunca corta a pergunta da resposta`() {
        val now = java.time.Instant.parse("2026-12-01T12:00:00Z")
        val first = com.meucoach.core.domain.coach.ChatTurn.You("you-1", "primeira", now)
        val firstAnswer = com.meucoach.core.domain.coach.ChatTurn.Coach(
            "answer-1",
            title = "uma",
            body = "um",
            bullets = emptyList(),
            createdAt = now.plusSeconds(1),
            origin = com.meucoach.core.domain.coach.ChatTurn.Origin.ANSWER,
        )
        val second = com.meucoach.core.domain.coach.ChatTurn.You("you-2", "segunda", now.plusSeconds(2))
        val secondAnswer = com.meucoach.core.domain.coach.ChatTurn.Coach(
            "answer-2",
            title = "duas",
            body = "dois",
            bullets = emptyList(),
            createdAt = now.plusSeconds(3),
            origin = com.meucoach.core.domain.coach.ChatTurn.Origin.ANSWER,
        )

        val tail = feedTail(listOf(first, firstAnswer, second, secondAnswer), maxExchanges = 1)

        assertThat(tail).containsExactly(second, secondAnswer)
    }

    @Test
    fun `feed exchanges pin the apply card inside the short window`() {
        val exchanges = (1..4).map { index ->
            FreeExchange("e$index", "pergunta $index", FreeAnswerUiState.Idle)
        }

        val visible = feedExchanges(exchanges, pinnedId = "e1")

        assertThat(visible.map { it.id }).containsExactly("e1", "e4")
    }

    @Test
    fun `feed tail drops historical orphans but keeps the last one`() {
        val now = java.time.Instant.parse("2026-12-01T12:00:00Z")
        val oldOrphan = com.meucoach.core.domain.coach.ChatTurn.You("old", "sem resposta", now)
        val question = com.meucoach.core.domain.coach.ChatTurn.You("you-2", "segunda", now.plusSeconds(2))
        val answer = com.meucoach.core.domain.coach.ChatTurn.Coach(
            "answer-2",
            title = "duas",
            body = "dois",
            bullets = emptyList(),
            createdAt = now.plusSeconds(3),
            origin = com.meucoach.core.domain.coach.ChatTurn.Origin.ANSWER,
        )
        val lastOrphan = com.meucoach.core.domain.coach.ChatTurn.You("last", "ultima", now.plusSeconds(4))

        val withoutOld = feedTail(listOf(oldOrphan, question, answer), maxExchanges = 3)
        val withLast = feedTail(listOf(oldOrphan, question, answer, lastOrphan), maxExchanges = 3)

        assertThat(withoutOld).containsExactly(question, answer)
        assertThat(withLast).containsExactly(question, answer, lastOrphan)
    }

    private fun applyState(): CoachApplyWorkoutUiState.Ready {
        val briefing = SessionBriefing(
            date = LocalDate.of(2026, 12, 2),
            title = "Rodagem",
            workoutType = WorkoutType.EASY,
            durationMin = 40,
            targets = PrescriptionTargets(primary = TargetKind.RPE, rpe = 4),
            rationale = "Base aeróbica para sustentar a semana.",
            confidence = DataConfidence.MEDIUM,
            ruleIds = listOf("R-PLAN-02"),
            evidenceIds = listOf("EV-SEILER-2010"),
            howToRun = "Mantenha o esforço fácil e conversável.",
            ifHard = "Reduza e feche leve.",
        )
        return CoachApplyWorkoutUiState.Ready(
            briefing = briefing,
            reference = null,
            facts = emptyList(),
            narrative = CoachApplyWorkoutNarrative.Ready(
                title = "Rode leve hoje",
                body = "Comece solto e feche inteiro.",
                sections = listOf(
                    CoachSection("Como executar", "Comece solto."),
                    CoachSection("O que observar", "Esforço fácil."),
                    CoachSection("Se apertar", "Reduza."),
                ),
                factsUsed = emptyList(),
                suggestedAction = "NONE",
            ),
            inputsHash = "apply|2026-12-02|rx-1",
            question = "Como aplico o treino de hoje?",
            exchangeId = "apply-1",
        )
    }

    @Test
    fun `shows the first-open tip at the top of the coach while due`() {
        FirstRunTipStore(ApplicationProvider.getApplicationContext()).reset()
        setContent(showFirstOpenTip = true)

        compose.onNodeWithTag("first-run-tip-coach-first-open").assertIsDisplayed()
        compose.onNodeWithText("O Coach explica o porquê").assertIsDisplayed()
        compose.onNodeWithText(
            "O Coach explica a semana com os fatos do plano. A IA é opcional e nunca decide o treino.",
        )
            .assertIsDisplayed()
    }

    private fun setContent(
        explanation: CoachExplanationState = CoachExplanationState.Unavailable,
        next: CoachNextUiState = CoachNextUiState.Hidden,
        guards: CoachGuardsUiState = CoachGuardsUiState.Hidden,
        progress: CoachProgressUiState = CoachProgressUiState.Hidden,
        review: WeeklyReview? = null,
        reviewState: CoachReviewState = CoachReviewState.Unavailable,
        history: CoachHistoryState = CoachHistoryState.Hidden,
        replan: ReplanUiState = ReplanUiState(),
        consented: Boolean = true,
        exchanges: List<FreeExchange> = emptyList(),
        todayTurns: List<com.meucoach.core.domain.coach.ChatTurn> = emptyList(),
        headerStatus: CoachHeaderStatus? = null,
        dark: Boolean = true,
        zoneId: java.time.ZoneId = java.time.ZoneId.systemDefault(),
        onSendFreeText: (String) -> Unit = {},
        onEchoQuestion: (String) -> Unit = {},
        onRetryFreeAnswer: (String) -> Unit = {},
        onRetryPersistedTurn: (com.meucoach.core.domain.coach.ChatTurn.You) -> Unit = {},
        onSettingsClick: () -> Unit = {},
        runAnalysis: CoachRunAnalysisUiState = CoachRunAnalysisUiState.Hidden,
        runOffer: CoachRunAnalysisOffer? = null,
        autoAnalyzeRuns: Boolean = true,
        applyWorkout: CoachApplyWorkoutUiState = CoachApplyWorkoutUiState.Hidden,
        onApplyWorkout: () -> Unit = {},
        onRetryApplyWorkout: () -> Unit = {},
        onAnalyzeRun: () -> Unit = {},
        onRetryRunAnalysis: () -> Unit = {},
        onOpenRun: (String) -> Unit = {},
        onAutoAnalyzeChange: (Boolean) -> Unit = {},
        onReplanRequest: () -> Unit = {},
        onReplanRequestMissed: () -> Unit = {},
        onReplanRequestLessTime: () -> Unit = {},
        onReplanMissedSelected: (LocalDate) -> Unit = {},
        onReplanLessTimeSelected: (List<LessTimeChange>) -> Unit = {},
        onReplanAccept: () -> Unit = {},
        onReplanUndo: () -> Unit = {},
        onRetry: () -> Unit = {},
        onExplain: () -> Unit = {},
        showFirstOpenTip: Boolean = false,
    ) {
        compose.setContent {
            McTheme(darkTheme = dark) {
                CoachScreen(
                    consented = consented,
                    showConsent = false,
                    showFirstOpenTip = showFirstOpenTip,
                    headerStatus = headerStatus,
                    explanation = explanation,
                    onGrant = {},
                    onDismiss = {},
                    onRevoke = {},
                    onRetry = onRetry,
                    onExplain = onExplain,
                    next = next,
                    onNextCheckIn = {},
                    onNextRetry = {},
                    onNextToday = {},
                    guards = guards,
                    onGuardsRetry = {},
                    progress = progress,
                    review = review,
                    reviewState = reviewState,
                    history = history,
                    replan = replan,
                    exchanges = exchanges,
                    todayTurns = todayTurns,
                    zoneId = zoneId,
                    onSendFreeText = onSendFreeText,
                    onEchoQuestion = onEchoQuestion,
                    onRetryFreeAnswer = onRetryFreeAnswer,
                    onRetryPersistedTurn = onRetryPersistedTurn,
                    onSettingsClick = onSettingsClick,
                    runAnalysis = runAnalysis,
                    runOffer = runOffer,
                    autoAnalyzeRuns = autoAnalyzeRuns,
                    applyWorkout = applyWorkout,
                    onApplyWorkout = onApplyWorkout,
                    onRetryApplyWorkout = onRetryApplyWorkout,
                    onAnalyzeRun = onAnalyzeRun,
                    onRetryRunAnalysis = onRetryRunAnalysis,
                    onOpenRun = onOpenRun,
                    onAutoAnalyzeChange = onAutoAnalyzeChange,
                    onReplanRequest = onReplanRequest,
                    onReplanRequestMissed = onReplanRequestMissed,
                    onReplanRequestLessTime = onReplanRequestLessTime,
                    onReplanMissedSelected = onReplanMissedSelected,
                    onReplanLessTimeSelected = onReplanLessTimeSelected,
                    onReplanAccept = onReplanAccept,
                    onReplanUndo = onReplanUndo,
                )
            }
        }
    }

    private fun runAnalysisReady(automatic: Boolean): CoachRunAnalysisUiState.Ready {
        val analysis = CoachRunAnalysisCalculator.calculate(
            CoachRunInput(
                activityId = "run-1",
                date = LocalDate.of(2026, 11, 4),
                sport = Sport.RUNNING,
                durationSec = 1_800,
                distanceM = 5_000.0,
                averagePace = Pace.fromSecondsPerKm(360),
                averageHeartRate = 150,
                maxHeartRate = 170,
                laps = (1..5).map { index ->
                    ActivityLap(
                        index = index - 1,
                        durationSec = 360,
                        distanceM = 1_000.0,
                        averageHeartRate = 145 + index,
                    )
                },
            ),
        )
        val pack = CoachRunAnalysisPackBuilder.build(analysis)
        return CoachRunAnalysisUiState.Ready(
            analysis = analysis,
            facts = listOf(pack),
            narrative = CoachRunAnalysisNarrative.Ready(
                title = "Sua corrida",
                body = "Você fez 5,0 km em 30 min.",
                sections = listOf(
                    CoachSection("O que foi bem", "Ritmo constante."),
                    CoachSection("O que observar", "A FC subiu no final."),
                    CoachSection("Como aplicar", "Comece tranquilo."),
                ),
                factsUsed = listOf(pack.id),
                suggestedAction = "NONE",
            ),
            inputsHash = "run|run-1|no-prescription|no-engine|run-analysis-v1",
            question = "Analise minha última corrida.",
            automatic = automatic,
        )
    }

    private fun review() = WeeklyReview(
        weekStart = LocalDate.of(2026, 11, 9),
        weekEnd = LocalDate.of(2026, 11, 15),
        status = WeeklyReviewStatus.AVAILABLE,
        adherence = WeeklyAdherence(
            planned = 4,
            done = 3,
            verified = 2,
            manual = 1,
            legacy = 0,
            skipped = 1,
        ),
        volume = WeeklyVolume(plannedMin = 120, executedMin = 90, percentOfPlan = 75, extraMin = 10),
        quality = null,
        intensity = null,
        intensitySessions = 0,
        readiness = null,
        sleep = null,
        observations = listOf(
            WeeklyReviewObservation(
                kind = WeeklyReviewObservationKind.ADHERENCE_PARTIAL,
                ruleId = "R-REVIEW-01",
                evidenceIds = emptyList(),
                confidence = DataConfidence.HIGH,
            ),
        ),
        ruleIds = listOf("R-REVIEW-01"),
        evidenceIds = emptyList(),
        confidence = DataConfidence.HIGH,
    )
}
