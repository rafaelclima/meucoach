package com.meucoach.app.ui.coach

import com.meucoach.core.domain.coach.CoachMissingFact
import com.meucoach.core.domain.coach.CoachRunAnalysisCalculator
import com.meucoach.core.domain.coach.CoachRunInput
import com.meucoach.core.domain.feedback.ComparisonPlan
import com.meucoach.core.domain.feedback.SessionComparisonCalculator
import com.meucoach.core.domain.prescription.HeartRateTarget
import com.meucoach.core.domain.prescription.PaceTarget
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.Distance
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class CoachRunAnalysisLabelsTest {
    @Test
    fun `free run never invents a target`() {
        val analysis = analysis(comparison = SessionComparisonCalculator.compare(null, summary()))

        assertThat(CoachRunAnalysisLabels.comparisonLine(analysis))
            .isEqualTo("Corrida livre, sem alvo prescrito.")
        assertThat(CoachRunAnalysisLabels.targetLines(analysis)).isEmpty()
    }

    @Test
    fun `linked comparison labels target and executed separately`() {
        val comparison = SessionComparisonCalculator.compare(linkedPlan(), summary())
        val analysis = analysis(comparison = comparison)

        val line = CoachRunAnalysisLabels.comparisonLine(analysis)
        assertThat(line).contains("Prescrição: Rodagem", "duração dentro do alvo", "ritmo dentro do alvo")
        assertThat(CoachRunAnalysisLabels.targetLines(analysis)).contains(
            "Duração alvo: 30 min",
            "Ritmo alvo: 5:50–6:10/km",
            "FC alvo: 140–155 bpm",
            "Distância alvo: 5,0 km",
        )
    }

    @Test
    fun `missing values stay absent and never become zero`() {
        val analysis = analysis(comparison = null)

        assertThat(CoachRunAnalysisLabels.missingLine(emptySet())).isNull()
        assertThat(CoachRunAnalysisLabels.missingLine(setOf(CoachMissingFact.HEART_RATE)))
            .isEqualTo("Sem dados: FC.")
        assertThat(CoachRunAnalysisLabels.executedRows(analysis).map { it.first })
            .doesNotContain("FC média", "FC máxima")
        assertThat(analysis.averageHeartRate).isNull()
    }

    @Test
    fun `deterministic sections stay honest when an insight is absent`() {
        val sections = CoachRunAnalysisLabels.deterministicSections(analysis(comparison = null))

        assertThat(sections.map { it.heading })
            .containsExactly("O que foi bem", "O que observar", "Como aplicar")
        assertThat(sections[2].text).isEqualTo("Sem próximo treino definido no plano.")
    }

    private fun analysis(comparison: com.meucoach.core.domain.feedback.SessionComparison?) =
        CoachRunAnalysisCalculator.calculate(
            CoachRunInput(
                activityId = "run-1",
                date = LocalDate.of(2026, 11, 4),
                sport = Sport.RUNNING,
                durationSec = 1_800,
                distanceM = 5_000.0,
                averagePace = Pace.fromSecondsPerKm(360),
                comparison = comparison,
            ),
        )

    private fun summary() = ActivitySummary(
        id = "run-1",
        source = ActivitySource.FIT,
        sport = Sport.RUNNING,
        startTime = Instant.parse("2026-11-04T10:00:00Z"),
        durationSec = 1_800,
        distance = Distance(5_000.0),
        averagePace = Pace.fromSecondsPerKm(360),
    )

    private fun linkedPlan() = ComparisonPlan(
        title = "Rodagem",
        type = WorkoutType.EASY,
        durationMin = 30,
        targets = PrescriptionTargets(
            pace = PaceTarget(
                fast = Pace.fromSecondsPerKm(350),
                slow = Pace.fromSecondsPerKm(370),
            ),
            heartRate = HeartRateTarget(minBpm = 140, maxBpm = 155),
            distanceKm = 5.0,
            primary = TargetKind.MIXED,
        ),
    )
}
