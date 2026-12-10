package com.meucoach.app.ui.coach

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.briefing.SessionBriefing
import com.meucoach.core.domain.coach.ChatTurn
import com.meucoach.core.domain.coach.CoachApplyReference
import com.meucoach.core.domain.coach.CoachApplyWorkoutPackBuilder
import com.meucoach.core.domain.coach.CoachNextSubject
import com.meucoach.core.domain.coach.CoachSection
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Pace
import org.assertj.core.api.Assertions.assertThat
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
class CoachApplyWorkoutScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `CTA como aplicar aparece no hoje e chama o fluxo`() {
        var applied = 0
        setContent(
            next = CoachNextUiState.Ready(todayContext()),
            onApplyWorkout = { applied++ },
        )

        compose.onNodeWithTag("coach-next-apply").performScrollTo().performClick()

        assertThat(applied).isEqualTo(1)
    }

    @Test
    fun `CTA escondido em descanso`() {
        setContent(next = CoachNextUiState.Ready(restContext()))

        compose.onNodeWithTag("coach-next-card").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-next-apply").assertDoesNotExist()
    }

    @Test
    fun `CTA escondido em dia futuro`() {
        setContent(next = CoachNextUiState.Ready(futureContext()))

        compose.onNodeWithTag("coach-next-card").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-next-apply").assertDoesNotExist()
    }

    @Test
    fun `card do apply aparece na thread sem duplicar a resposta persistida`() {
        val state = applyReady().copy(exchangeId = "e1")
        val duplicate = ChatTurn.Coach(
            id = "answer-apply",
            title = "Resposta antiga duplicada",
            body = "Este texto não pode aparecer ao lado do cartão.",
            bullets = emptyList(),
            createdAt = java.time.Instant.parse("2026-12-02T12:00:00Z"),
            origin = ChatTurn.Origin.ANSWER,
            inputsHash = state.inputsHash,
        )
        setContent(
            applyWorkout = state,
            exchanges = listOf(
                FreeExchange("e1", "Como aplico o treino de hoje?", FreeAnswerUiState.Attached),
            ),
            todayTurns = listOf(duplicate),
        )

        compose.onNodeWithTag("coach-exchange-e1").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithTag("coach-apply-card").assertCountEquals(1)
        compose.onNodeWithText("Resposta antiga duplicada").assertDoesNotExist()
    }

    private fun setContent(
        next: CoachNextUiState = CoachNextUiState.Hidden,
        applyWorkout: CoachApplyWorkoutUiState = CoachApplyWorkoutUiState.Hidden,
        exchanges: List<FreeExchange> = emptyList(),
        todayTurns: List<ChatTurn> = emptyList(),
        onApplyWorkout: () -> Unit = {},
    ) {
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
                    next = next,
                    applyWorkout = applyWorkout,
                    onApplyWorkout = onApplyWorkout,
                    onRetryApplyWorkout = {},
                    onAnalyzeLastRun = {},
                    exchanges = exchanges,
                    todayTurns = todayTurns,
                )
            }
        }
    }

    private fun applyReady(): CoachApplyWorkoutUiState.Ready {
        val briefing = SessionBriefing(
            date = TODAY,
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
        val pack = CoachApplyWorkoutPackBuilder.build(briefing, null)
        return CoachApplyWorkoutUiState.Ready(
            briefing = briefing,
            reference = null,
            facts = listOf(pack),
            narrative = CoachApplyWorkoutNarrative.Ready(
                title = "Rode leve hoje",
                body = "Comece solto e feche inteiro.",
                sections = listOf(
                    CoachSection("Como executar", "Comece solto."),
                    CoachSection("O que observar", "Esforço fácil."),
                    CoachSection("Se apertar", "Reduza."),
                ),
                factsUsed = listOf(pack.id),
                suggestedAction = "NONE",
            ),
            inputsHash = "apply|$TODAY|rx-1|daily-prescription-v10|session-briefing-v2|apply-workout-v1",
            question = "Como aplico o treino de hoje?",
        )
    }

    private fun todaySession(status: SessionStatus = SessionStatus.PLANNED) = PlannedSession(
        date = TODAY,
        type = WorkoutType.EASY,
        title = "Rodagem",
        durationMin = 40,
        rationale = "Base.",
        ruleIds = listOf("R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
        status = status,
    )

    private fun todayPrescription() = DailyPrescription(
        date = TODAY,
        plannedSessionId = null,
        plannedType = WorkoutType.EASY,
        plannedTitle = "Rodagem",
        plannedDurationMin = 40,
        prescribedType = WorkoutType.EASY,
        title = "Rodagem",
        prescribedDurationMin = 40,
        targets = PrescriptionTargets(primary = TargetKind.RPE, rpe = 4),
        adjustment = PrescriptionAdjustment.KEEP,
        rationale = "Base aeróbica.",
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-SEILER-2010"),
        confidence = DataConfidence.MEDIUM,
        engineVersion = "daily-prescription-v10",
        inputsHash = "hash-today",
    )

    private fun todayContext() = com.meucoach.app.coach.CoachNextContext(
        subject = CoachNextSubject.Training(todaySession()),
        today = TODAY,
        hasPlan = true,
        hasProfile = true,
        prescription = todayPrescription(),
        hasCheckIn = true,
        todaySession = todaySession(),
    )

    private fun restContext(): com.meucoach.app.coach.CoachNextContext {
        val rest = todayPrescription().copy(
            prescribedType = WorkoutType.REST,
            title = "Descanso",
            prescribedDurationMin = null,
            targets = PrescriptionTargets(primary = TargetKind.RPE),
        )
        val restSession = todaySession().copy(type = WorkoutType.REST, title = "Descanso", durationMin = null)
        return com.meucoach.app.coach.CoachNextContext(
            subject = CoachNextSubject.Training(restSession),
            today = TODAY,
            hasPlan = true,
            hasProfile = true,
            prescription = rest,
            hasCheckIn = true,
            todaySession = restSession,
        )
    }

    private fun futureContext(): com.meucoach.app.coach.CoachNextContext {
        val future = TODAY.plusDays(1)
        val session = todaySession().copy(date = future)
        return com.meucoach.app.coach.CoachNextContext(
            subject = CoachNextSubject.Training(session),
            today = TODAY,
            hasPlan = true,
            hasProfile = true,
            prescription = null,
            hasCheckIn = true,
            todaySession = null,
        )
    }

    private companion object {
        val TODAY: LocalDate = LocalDate.of(2026, 12, 2)

        @Suppress("unused")
        fun reference(): CoachApplyReference = CoachApplyReference(
            date = LocalDate.of(2026, 11, 25),
            workoutType = WorkoutType.EASY,
            distanceKm = 5.0,
            durationSec = 1_800,
            averagePace = Pace.fromSecondsPerKm(375),
            averageHeartRate = 152,
            rpe = 5,
        )

        @Suppress("unused")
        fun done(): PlannedSession = PlannedSession(
            date = TODAY,
            type = WorkoutType.EASY,
            title = "Rodagem",
            durationMin = 40,
            rationale = "Base.",
            ruleIds = listOf("R-ZONE-01"),
            evidenceIds = listOf("EV-SEILER-2010"),
            status = SessionStatus.DONE,
            completionEvidence = CompletionEvidence.MANUAL,
        )
    }
}
