package com.meucoach.app.ui.activitydetail

import com.meucoach.core.domain.feedback.ComparisonPlan
import com.meucoach.core.domain.feedback.SessionComparisonCalculator
import com.meucoach.core.domain.insights.ActivityInsight
import com.meucoach.core.domain.insights.ActivityInsightRules
import com.meucoach.core.domain.insights.ActivityInsightTone
import com.meucoach.core.domain.prescription.HeartRateTarget
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivityLap
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Distance
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class ActivityDetailReadingTest {
    @Test
    fun `linked summary is the first line`() {
        val lines = activityReadingLines(ActivityDetailTestData.linkedComparison(), emptyList())

        assertThat(lines).containsExactly(ActivityReadingLine(text = "Tudo dentro do planejado."))
    }

    @Test
    fun `linked partial summary names the unmeasured target`() {
        val comparison = SessionComparisonCalculator.compare(
            linkedPlan = ComparisonPlan(
                title = "Fácil",
                type = WorkoutType.EASY,
                durationMin = 30,
                targets = PrescriptionTargets(
                    heartRate = HeartRateTarget(140, 155),
                    primary = TargetKind.HEART_RATE,
                ),
            ),
            activity = summary(heartRate = null),
        )

        assertThat(comparisonReadingLine(comparison))
            .isEqualTo("Dentro do planejado no que foi medido; sem dados para FC média.")
    }

    @Test
    fun `linked notes become one short factual line and omit extra differences`() {
        val comparison = SessionComparisonCalculator.compare(
            linkedPlan = ComparisonPlan(
                title = "Fácil",
                type = WorkoutType.EASY,
                durationMin = 30,
                targets = PrescriptionTargets(
                    heartRate = HeartRateTarget(140, 155),
                    distanceKm = 5.0,
                    primary = TargetKind.HEART_RATE,
                ),
            ),
            activity = summary(
                durationSec = 2_400,
                distanceM = 6_200.0,
                heartRate = 168,
            ),
        )

        assertThat(comparisonReadingLine(comparison)).isEqualTo(
            "Duração acima do planejado (133%) · Distância acima do planejado (124%) · …",
        )
    }

    @Test
    fun `free run contributes no reading line and never generic praise`() {
        val freeRun = ActivityDetailTestData.freeRunComparison()

        assertThat(comparisonReadingLine(freeRun)).isNull()
        assertThat(activityReadingLines(freeRun, emptyList())).isEmpty()
        val withInsight =
            activityReadingLines(freeRun, listOf(insight("Ritmo constante: a segunda metade ficou dentro.")))
        assertThat(withInsight.map { it.text })
            .containsExactly("Ritmo constante: a segunda metade ficou dentro.")
        assertThat(withInsight.joinToString(" ") { it.text }).doesNotContain("Corrida feita", "Cada corrida conta")
    }

    @Test
    fun `insights follow the comparison line with tone and at most three lines total`() {
        val insights = listOf(
            insight("Ritmo constante.", tone = ActivityInsightTone.POSITIVE),
            insight("FC subiu com ritmo estável.", tone = ActivityInsightTone.WARNING, drift = true),
            insight("Terceira observação não deve aparecer."),
        )

        val lines = activityReadingLines(ActivityDetailTestData.linkedComparison(), insights)

        assertThat(lines).hasSize(3)
        assertThat(lines[0].text).isEqualTo("Tudo dentro do planejado.")
        assertThat(lines[0].tone).isNull()
        assertThat(lines[1]).isEqualTo(
            ActivityReadingLine("Ritmo constante.", ActivityInsightTone.POSITIVE),
        )
        assertThat(lines[2]).isEqualTo(
            ActivityReadingLine("FC subiu com ritmo estável.", ActivityInsightTone.WARNING),
        )
        assertThat(lines.map { it.text }).doesNotContain("Terceira observação não deve aparecer.")
    }

    @Test
    fun `adds the fastest and slowest lap summary when there is room`() {
        val laps = listOf(
            ActivityLap(index = 0, durationSec = 360, distanceM = 1_000.0),
            ActivityLap(index = 1, durationSec = 400, distanceM = 1_000.0),
        )

        val lines = activityReadingLines(null, emptyList(), laps)

        assertThat(lines).containsExactly(
            ActivityReadingLine(text = "Mais rápido: trecho 1 · Mais lento: trecho 2"),
        )
    }

    @Test
    fun `keeps the reading at three lines and omits the split line when full`() {
        val laps = listOf(
            ActivityLap(index = 0, durationSec = 360, distanceM = 1_000.0),
            ActivityLap(index = 1, durationSec = 400, distanceM = 1_000.0),
        )
        val insights = listOf(insight("Ritmo constante."), insight("FC subiu com ritmo estável.", drift = true))

        val lines = activityReadingLines(ActivityDetailTestData.linkedComparison(), insights, laps)

        assertThat(lines).hasSize(3)
        assertThat(lines.map { it.text }).doesNotContain("Mais rápido: trecho 1 · Mais lento: trecho 2")
    }

    @Test
    fun `equal laps add no split line to the reading`() {
        val laps = listOf(
            ActivityLap(index = 0, durationSec = 360, distanceM = 1_000.0),
            ActivityLap(index = 1, durationSec = 360, distanceM = 1_000.0),
        )

        assertThat(activityReadingLines(null, emptyList(), laps)).isEmpty()
    }

    @Test
    fun `appends the next planned session when there is room`() {
        val lines = activityReadingLines(
            comparison = ActivityDetailTestData.freeRunComparison(),
            insights = emptyList(),
            nextPlanStep = NextPlanStep(
                date = LocalDate.parse("2026-12-29"),
                title = "Fácil 30 min",
                isRest = false,
            ),
        )

        assertThat(lines).containsExactly(
            ActivityReadingLine(text = "Próximo do plano: 29/12 · Fácil 30 min"),
        )
    }

    @Test
    fun `labels a rest day as Descanso without repeating the title`() {
        val lines = activityReadingLines(
            comparison = null,
            insights = emptyList(),
            nextPlanStep = NextPlanStep(
                date = LocalDate.parse("2026-12-29"),
                title = "Descanso",
                isRest = true,
            ),
        )

        assertThat(lines).containsExactly(
            ActivityReadingLine(text = "Próximo do plano: 29/12 · Descanso"),
        )
    }

    @Test
    fun `omits the next planned session when the reading already has three lines`() {
        val insights = listOf(
            insight("Ritmo constante."),
            insight("FC subiu com ritmo estável.", drift = true),
        )

        val lines = activityReadingLines(
            comparison = ActivityDetailTestData.linkedComparison(),
            insights = insights,
            nextPlanStep = NextPlanStep(
                date = LocalDate.parse("2026-12-29"),
                title = "Fácil 30 min",
                isRest = false,
            ),
        )

        assertThat(lines).hasSize(3)
        assertThat(lines.map { it.text }).doesNotContain("Próximo do plano: 29/12 · Fácil 30 min")
    }

    @Test
    fun `next planned session is the last line when two lines already exist`() {
        val lines = activityReadingLines(
            comparison = ActivityDetailTestData.linkedComparison(),
            insights = listOf(insight("Ritmo constante.")),
            nextPlanStep = NextPlanStep(
                date = LocalDate.parse("2026-12-29"),
                title = "Fácil 30 min",
                isRest = false,
            ),
        )

        assertThat(lines.map { it.text }).containsExactly(
            "Tudo dentro do planejado.",
            "Ritmo constante.",
            "Próximo do plano: 29/12 · Fácil 30 min",
        )
        assertThat(lines.last().tone).isNull()
    }

    private fun insight(
        message: String,
        tone: ActivityInsightTone = ActivityInsightTone.NEUTRAL,
        drift: Boolean = false,
    ) = ActivityInsight(
        ruleId = if (drift) ActivityInsightRules.HEART_RATE_DRIFT else ActivityInsightRules.PACING,
        evidenceIds = listOf("EV-TEST"),
        confidence = DataConfidence.LOW,
        tone = tone,
        message = message,
    )

    private fun summary(durationSec: Int = 1_800, distanceM: Double = 5_000.0, heartRate: Int? = 150) = ActivitySummary(
        id = "activity-1",
        source = ActivitySource.FIT,
        sport = Sport.RUNNING,
        startTime = Instant.parse("2026-10-24T08:17:10Z"),
        durationSec = durationSec,
        distance = Distance(distanceM),
        averageHeartRate = heartRate,
        maxHeartRate = heartRate?.let { it + 15 },
        averagePace = Pace.fromSecondsPerKm(360),
    )
}
