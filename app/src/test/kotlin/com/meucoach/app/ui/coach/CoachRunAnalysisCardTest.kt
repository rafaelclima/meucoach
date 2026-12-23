package com.meucoach.app.ui.coach

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.coach.CoachRunAnalysis
import com.meucoach.core.domain.coach.CoachRunAnalysisCalculator
import com.meucoach.core.domain.coach.CoachRunInput
import com.meucoach.core.domain.coach.CoachStageContext
import com.meucoach.core.model.ActivityLap
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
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
class CoachRunAnalysisCardTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `card mostra dados e secoes deterministicas`() {
        setContent(state = readyState())

        compose.onNodeWithTag("coach-run-analysis-card").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Análise da corrida").assertIsDisplayed()
        compose.onAllNodesWithText("5,0 km").onFirst().assertIsDisplayed()
        compose.onNodeWithText("O que foi bem").assertDoesNotExist()
        compose.onNodeWithText("O que observar").assertDoesNotExist()
        compose.onNodeWithText("Como aplicar").assertDoesNotExist()
        compose.onNodeWithTag("coach-run-analysis-details-toggle").performScrollTo().performClick()
        compose.onNodeWithText("O que foi bem").assertExists()
        compose.onNodeWithText("O que observar").assertExists()
        compose.onNodeWithText("Como aplicar").assertExists()
        compose.onNodeWithTag("coach-run-section-O que foi bem")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }

    @Test
    fun `start card uses total time and hides pace`() {
        val start = CoachStageContext(com.meucoach.core.model.TrainingStage.START_TO_RUN, startToRunWeek = 1)
        setContent(state = readyState().copy(analysis = analysis(movingTimeSec = null, stage = start)))

        compose.onNodeWithText("Tempo total", substring = true).assertExists()
        compose.onNodeWithText("Pace médio").assertDoesNotExist()
        compose.onNodeWithText("FC média").assertDoesNotExist()
    }

    @Test
    fun `acoes seguras chamam navegacao`() {
        var opened: String? = null
        var today = 0
        setContent(
            state = readyState(),
            onOpenActivity = { opened = it },
            onToday = { today++ },
        )

        compose.onNodeWithTag("coach-run-open").performScrollTo().performClick()
        compose.onNodeWithTag("coach-run-today").performScrollTo().performClick()

        assertThat(opened).isEqualTo("run-1")
        assertThat(today).isEqualTo(1)
        compose.onNodeWithTag("coach-run-adjust").assertDoesNotExist()
    }

    @Test
    fun `erro da fonte mostra retry sem inventar dados`() {
        var retries = 0
        setContent(
            state = CoachRunAnalysisUiState.Error("Não consegui carregar sua corrida agora."),
            onRetry = { retries++ },
        )

        compose.onNodeWithTag("coach-run-analysis-error").assertIsDisplayed()
        compose.onNodeWithText("Não consegui carregar sua corrida agora.").assertIsDisplayed()
        compose.onNodeWithTag("coach-run-retry").performClick()

        assertThat(retries).isEqualTo(1)
    }

    @Test
    fun `card empilha em 200 por cento sem cortar acoes`() {
        setContent(state = readyState(), fontScale = 2f)

        compose.onNodeWithTag("coach-run-analysis-card").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-run-open").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("coach-run-adjust").assertDoesNotExist()
    }

    private fun setContent(
        state: CoachRunAnalysisUiState,
        fontScale: Float = 1f,
        onOpenActivity: (String) -> Unit = {},
        onToday: () -> Unit = {},
        onRetry: () -> Unit = {},
    ) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = fontScale),
            ) {
                McTheme(darkTheme = true) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                    ) {
                        CoachRunAnalysisAttachment(
                            state = state,
                            onOpenActivity = onOpenActivity,
                            onToday = onToday,
                            onRetry = onRetry,
                        )
                    }
                }
            }
        }
    }

    private fun readyState(): CoachRunAnalysisUiState.Ready = CoachRunAnalysisUiState.Ready(
        analysis = analysis(),
        inputsHash = "run|run-1|no-prescription|no-engine|run-analysis-v1",
        question = "Analise minha última corrida.",
        automatic = false,
    )

    private fun analysis(
        movingTimeSec: Int? = 1_750,
        stage: CoachStageContext = CoachStageContext.STANDARD,
    ): CoachRunAnalysis = CoachRunAnalysisCalculator.calculate(
        CoachRunInput(
            activityId = "run-1",
            date = RUN_DATE,
            sport = Sport.RUNNING,
            durationSec = 1_800,
            movingTimeSec = movingTimeSec,
            distanceM = 5_000.0,
            averagePace = Pace.fromSecondsPerKm(360),
            averageHeartRate = 150,
            maxHeartRate = 170,
            averageCadenceSpm = 170,
            elevationGainM = 40.0,
            stage = stage,
            laps = (1..5).map { index ->
                ActivityLap(
                    index = index - 1,
                    durationSec = 360,
                    distanceM = 1_000.0,
                    averageHeartRate = 145 + index,
                    maxHeartRate = 165 + index,
                    elevationGainM = 8.0,
                )
            },
        ),
    )

    private companion object {
        val RUN_DATE: LocalDate = LocalDate.of(2026, 11, 4)
    }
}
