package com.meucoach.app.ui.coach

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.coach.CoachRunAnalysis
import com.meucoach.core.domain.coach.CoachRunAnalysisCalculator
import com.meucoach.core.domain.coach.CoachRunAnalysisPackBuilder
import com.meucoach.core.domain.coach.CoachRunInput
import com.meucoach.core.domain.coach.CoachSection
import com.meucoach.core.model.ActivityLap
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h3600dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CoachRunAnalysisScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun coachRunAnalysisDark() {
        capture(darkTheme = true, fontScale = 1f, file = "src/test/screenshots/coach-run-analysis-dark.png")
    }

    @Test
    fun coachRunAnalysisLight() {
        capture(darkTheme = false, fontScale = 1f, file = "src/test/screenshots/coach-run-analysis-light.png")
    }

    @Test
    fun coachRunAnalysis200Dark() {
        capture(
            darkTheme = true,
            fontScale = 2f,
            file = "src/test/screenshots/coach-run-analysis-200-dark.png",
        )
    }

    private fun capture(darkTheme: Boolean, fontScale: Float, file: String) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = fontScale),
            ) {
                McTheme(darkTheme = darkTheme) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(McTheme.colors.background)
                            .padding(16.dp),
                    ) {
                        CoachRunAnalysisCard(
                            state = readyState(),
                            onOpenActivity = {},
                            onToday = {},
                            onAdjust = {},
                            onRetry = {},
                        )
                    }
                }
            }
        }

        compose.onNodeWithTag("coach-run-analysis-card").captureRoboImage(file)
    }

    private fun readyState(): CoachRunAnalysisUiState.Ready {
        val analysis = analysis()
        val pack = CoachRunAnalysisPackBuilder.build(analysis)
        return CoachRunAnalysisUiState.Ready(
            analysis = analysis,
            facts = listOf(pack),
            narrative = CoachRunAnalysisNarrative.Ready(
                title = "Sua corrida",
                body = "Você fez 5,0 km em 30 min e sustentou o ritmo.",
                sections = listOf(
                    CoachSection("O que foi bem", "Ritmo constante do começo ao fim."),
                    CoachSection("O que observar", "A FC subiu no final; acompanhe nas próximas."),
                    CoachSection("Como aplicar", "No próximo treino, comece tranquilo e mantenha a respiração."),
                ),
                factsUsed = listOf(pack.id),
                suggestedAction = "ADJUST_WEEK",
            ),
            inputsHash = "run|run-1|no-prescription|no-engine|run-analysis-v1",
            question = "Analise minha última corrida.",
            automatic = false,
        )
    }

    private fun analysis(): CoachRunAnalysis = CoachRunAnalysisCalculator.calculate(
        CoachRunInput(
            activityId = "run-1",
            date = LocalDate.of(2026, 11, 4),
            sport = Sport.RUNNING,
            durationSec = 1_800,
            movingTimeSec = 1_750,
            distanceM = 5_000.0,
            averagePace = Pace.fromSecondsPerKm(360),
            averageHeartRate = 150,
            maxHeartRate = 170,
            averageCadenceSpm = 170,
            elevationGainM = 40.0,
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
}
