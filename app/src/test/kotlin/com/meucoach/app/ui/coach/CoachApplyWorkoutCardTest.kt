package com.meucoach.app.ui.coach

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.briefing.SessionBriefing
import com.meucoach.core.domain.briefing.SessionBriefingEngine
import com.meucoach.core.domain.coach.CoachApplyReference
import com.meucoach.core.domain.coach.CoachApplyWorkoutPackBuilder
import com.meucoach.core.domain.coach.CoachSection
import com.meucoach.core.domain.prescription.BlockKind
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PaceTarget
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WorkoutBlock
import com.meucoach.core.domain.prescription.WorkoutStructure
import com.meucoach.core.domain.prescription.WorkoutType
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
class CoachApplyWorkoutCardTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `card mostra briefing alvos estrutura referencia e dados usados`() {
        setContent(state = readyState())

        compose.onNodeWithTag("coach-apply-card").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Como aplicar hoje").assertIsDisplayed()
        compose.onNodeWithText("Comece solto e feche inteiro.").assertIsDisplayed()
        compose.onNodeWithText("Rodagem · 40 min").assertDoesNotExist()
        compose.onNodeWithTag("coach-apply-summary").assertDoesNotExist()
        compose.onNodeWithTag("coach-apply-targets").assertDoesNotExist()
        compose.onNodeWithTag("coach-apply-steps").assertDoesNotExist()
        compose.onNodeWithTag("coach-apply-details-toggle").performScrollTo().performClick()
        compose.onNodeWithText("Rodagem · 40 min").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Como executar").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("O que observar").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Se apertar").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("ALVOS").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("ESTRUTURA").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Aqueça 10 min em ritmo leve.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("pace médio 6:15/km", substring = true).performScrollTo().assertIsDisplayed()

        compose.onNodeWithTag("coach-apply-data-used").assertDoesNotExist()
        compose.onNodeWithTag("coach-apply-data-used-toggle").performScrollTo().performClick()
        compose.onNodeWithTag("coach-apply-data-used").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("• Treino de quarta", substring = true).assertIsDisplayed()
    }

    @Test
    fun `acoes chamam hoje e analise`() {
        var today = 0
        var analyze = 0
        setContent(
            state = readyState(),
            onToday = { today++ },
            onAnalyzeLastRun = { analyze++ },
        )

        compose.onNodeWithTag("coach-apply-today").performScrollTo().performClick()
        compose.onNodeWithTag("coach-apply-analyze-last").performScrollTo().performClick()

        assertThat(today).isEqualTo(1)
        assertThat(analyze).isEqualTo(1)
    }

    @Test
    fun `loading mantem o deterministico e o aviso da narrativa`() {
        setContent(
            state = readyState().copy(narrative = CoachApplyWorkoutNarrative.Loading),
        )

        compose.onNodeWithTag("coach-apply-card").assertIsDisplayed()
        compose.onNodeWithTag("coach-apply-narrative-loading").assertIsDisplayed()
        compose.onNodeWithTag("coach-apply-details-toggle").performScrollTo().performClick()
        compose.onNodeWithText("Como executar").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("esforço fácil", substring = true).assertIsDisplayed()
    }

    @Test
    fun `fallback preserva o deterministico e oferece retry`() {
        var retries = 0
        setContent(
            state = readyState().copy(
                narrative = CoachApplyWorkoutNarrative.Fallback("Sem conexão agora."),
            ),
            onRetry = { retries++ },
        )

        compose.onNodeWithTag("coach-apply-narrative-fallback").assertIsDisplayed()
        compose.onNodeWithTag("coach-apply-details-toggle").performScrollTo().performClick()
        compose.onNodeWithText("esforço fácil", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-apply-retry").performScrollTo().performClick()

        assertThat(retries).isEqualTo(1)
    }

    @Test
    fun `erro da fonte mostra retry sem inventar dados`() {
        var retries = 0
        setContent(
            state = CoachApplyWorkoutUiState.Error("Não consegui carregar o treino de hoje."),
            onRetry = { retries++ },
        )

        compose.onNodeWithTag("coach-apply-error").assertIsDisplayed()
        compose.onNodeWithText("Não consegui carregar o treino de hoje.").assertIsDisplayed()
        compose.onNodeWithTag("coach-apply-retry").performClick()

        assertThat(retries).isEqualTo(1)
    }

    @Test
    fun `descanso esconde alvos estrutura e referencia`() {
        setContent(state = restState())

        compose.onNodeWithTag("coach-apply-card").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-apply-targets").assertDoesNotExist()
        compose.onNodeWithTag("coach-apply-steps").assertDoesNotExist()
        compose.onNodeWithTag("coach-apply-reference").assertDoesNotExist()
        compose.onNodeWithTag("coach-apply-no-reference").assertDoesNotExist()
        compose.onNodeWithTag("coach-apply-details-toggle").performScrollTo().performClick()
        compose.onNodeWithText("Descanso", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-apply-targets").assertDoesNotExist()
        compose.onNodeWithTag("coach-apply-steps").assertDoesNotExist()
    }

    @Test
    fun `sem referencia declara a ausencia`() {
        setContent(state = readyState().copy(reference = null))

        compose.onNodeWithTag("coach-apply-details-toggle").performScrollTo().performClick()
        compose.onNodeWithTag("coach-apply-no-reference").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-apply-reference").assertDoesNotExist()
    }

    private fun setContent(
        state: CoachApplyWorkoutUiState,
        onToday: () -> Unit = {},
        onAnalyzeLastRun: () -> Unit = {},
        onRetry: () -> Unit = {},
    ) {
        compose.setContent {
            McTheme(darkTheme = true) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                ) {
                    CoachApplyWorkoutAttachment(
                        state = state,
                        onToday = onToday,
                        onAnalyzeLastRun = onAnalyzeLastRun,
                        onRetry = onRetry,
                    )
                }
            }
        }
    }

    private fun readyState(): CoachApplyWorkoutUiState.Ready {
        val briefing = briefing()
        val reference = CoachApplyReference(
            date = LocalDate.of(2026, 11, 25),
            workoutType = WorkoutType.EASY,
            distanceKm = 5.0,
            durationSec = 1_800,
            averagePace = Pace.fromSecondsPerKm(375),
            averageHeartRate = 152,
            rpe = 5,
        )
        val pack = CoachApplyWorkoutPackBuilder.build(briefing, reference)
        return CoachApplyWorkoutUiState.Ready(
            briefing = briefing,
            reference = reference,
            facts = listOf(pack),
            narrative = CoachApplyWorkoutNarrative.Ready(
                title = "Rode leve hoje",
                body = "Comece solto e feche inteiro.",
                sections = listOf(
                    CoachSection("Como executar", "Comece solto e encaixe o ritmo."),
                    CoachSection("O que observar", "Mantenha o esforço fácil."),
                    CoachSection("Se apertar", "Reduza e feche leve."),
                ),
                factsUsed = listOf(pack.id),
                suggestedAction = "NONE",
            ),
            inputsHash = "apply|2026-12-02|rx-1|daily-prescription-v10|session-briefing-v2|apply-workout-v1",
            question = "Como aplico o treino de hoje?",
        )
    }

    private fun restState(): CoachApplyWorkoutUiState.Ready {
        val briefing = SessionBriefing(
            date = LocalDate.of(2026, 12, 2),
            title = "Descanso",
            workoutType = WorkoutType.REST,
            durationMin = null,
            targets = PrescriptionTargets(primary = TargetKind.RPE),
            rationale = "Recuperar para sustentar a semana.",
            confidence = DataConfidence.HIGH,
            ruleIds = listOf("R-SAFE-01"),
            evidenceIds = listOf("EV-SEILER-2010"),
            howToRun = "Descanse hoje.",
            ifHard = "Se estiver difícil, mantenha o descanso.",
        )
        val pack = CoachApplyWorkoutPackBuilder.build(briefing, null)
        return CoachApplyWorkoutUiState.Ready(
            briefing = briefing,
            reference = null,
            facts = listOf(pack),
            narrative = CoachApplyWorkoutNarrative.Fallback("Os alvos e a estrutura abaixo são do seu treino de hoje."),
            inputsHash = "apply|2026-12-02|rest|daily-prescription-v10|session-briefing-v2|apply-workout-v1",
            question = "Como aplico o treino de hoje?",
        )
    }

    private fun briefing(): SessionBriefing {
        val structure = WorkoutStructure(
            warmupMin = 10,
            blocks = listOf(WorkoutBlock(kind = BlockKind.WORK, workSec = 20 * 60)),
            cooldownMin = 10,
            totalMin = 40,
        )
        val prescription = DailyPrescription(
            date = LocalDate.of(2026, 12, 2),
            plannedSessionId = null,
            plannedType = WorkoutType.EASY,
            plannedTitle = "Rodagem",
            plannedDurationMin = 40,
            prescribedType = WorkoutType.EASY,
            title = "Rodagem",
            prescribedDurationMin = 40,
            targets = PrescriptionTargets(
                pace = PaceTarget(Pace.fromSecondsPerKm(364), Pace.fromSecondsPerKm(392)),
                primary = TargetKind.RPE,
                rpe = 4,
            ),
            adjustment = PrescriptionAdjustment.KEEP,
            rationale = "Base aeróbica para sustentar a semana.",
            ruleIds = listOf("R-PLAN-02"),
            evidenceIds = listOf("EV-SEILER-2010"),
            confidence = DataConfidence.MEDIUM,
            engineVersion = "daily-prescription-v10",
            inputsHash = "hash-card",
            structure = structure,
        )
        return requireNotNull(SessionBriefingEngine().brief(prescription, SessionStatus.PLANNED))
    }
}
