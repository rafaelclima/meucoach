package com.meucoach.app.ui.activitydetail

import com.meucoach.core.domain.feedback.ComparisonPlan
import com.meucoach.core.domain.feedback.ComparisonTarget
import com.meucoach.core.domain.feedback.SessionComparison
import com.meucoach.core.domain.feedback.SessionComparisonCalculator
import com.meucoach.core.domain.prescription.HeartRateTarget
import com.meucoach.core.domain.prescription.PaceTarget
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.Distance
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.Instant
import kotlin.math.roundToInt

class ActivityComparisonFormatTest {
    @Test
    fun `maps every available metric to a row`() {
        val rows = comparisonRows(comparison())

        assertThat(rows.map { it.label }).containsExactly("Duração", "Distância", "Ritmo", "FC média", "Esforço")
        assertThat(rows.first { it.label == "Duração" }.planned).isEqualTo("30 min")
        assertThat(rows.first { it.label == "Duração" }.actual).isEqualTo("30 min")
        assertThat(rows.first { it.label == "Ritmo" }.planned).isEqualTo("5:50–6:30/km")
        assertThat(rows.first { it.label == "Ritmo" }.actual).isEqualTo("6:00/km")
        assertThat(rows.first { it.label == "FC média" }.planned).isEqualTo("140–155 bpm")
        assertThat(rows.first { it.label == "FC média" }.actual).isEqualTo("150 bpm")
        assertThat(rows.first { it.label == "Esforço" }.planned).isEqualTo("4/10")
        assertThat(rows.first { it.label == "Esforço" }.actual).isEqualTo("5/10")
    }

    @Test
    fun `omits a row when one side is missing`() {
        val rows = comparisonRows(
            comparison(
                plan = ComparisonPlan(
                    title = "Fácil",
                    type = WorkoutType.EASY,
                    durationMin = 30,
                    targets = PrescriptionTargets(primary = TargetKind.RPE),
                ),
                activity = activity(heartRate = null, averagePace = null, distanceM = 0.0),
                rpe = null,
            ),
        )

        assertThat(rows.map { it.label }).containsExactly("Duração")
    }

    @Test
    fun `shows the reported effort even without an RPE target`() {
        val rows = comparisonRows(
            comparison(
                plan = ComparisonPlan(
                    title = "Fácil",
                    type = WorkoutType.EASY,
                    durationMin = 30,
                    targets = PrescriptionTargets(primary = TargetKind.RPE),
                ),
                rpe = 7,
            ),
        )

        val effort = rows.first { it.label == "Esforço" }
        assertThat(effort.planned).isEqualTo("—")
        assertThat(effort.actual).isEqualTo("7/10")
    }

    @Test
    fun `describes differences without judging them`() {
        val notes = comparisonNotes(
            comparison(
                activity = activity(durationSec = 2_400, distanceM = 6_200.0, heartRate = 168),
                rpe = 8,
            ),
        )

        assertThat(notes).containsExactly(
            "Duração acima do planejado (133%)",
            "Distância acima do planejado (113%)",
            "FC média acima da faixa-alvo",
            "Esforço percebido acima do previsto",
        )
        assertThat(notes.joinToString(" ")).doesNotContain("bom", "ruim", "falhou")
    }

    @Test
    fun `summarises a run inside every target`() {
        val comparison = comparison()
        assertThat(comparisonSummary(comparison)).isEqualTo("Tudo dentro do planejado.")
        assertThat(comparisonNotes(comparison)).isEmpty()
        assertThat(comparison.unmeasuredTargets).isEmpty()
    }

    @Test
    fun `does not claim full compliance when a prescribed target was not measured`() {
        val partial = comparison(
            activity = activity(heartRate = null),
            rpe = 4,
        )

        assertThat(partial.unmeasuredTargets).containsExactly(ComparisonTarget.HEART_RATE)
        assertThat(comparisonRows(partial).map { it.label }).doesNotContain("FC média")
        assertThat(comparisonSummary(partial))
            .isEqualTo("Dentro do planejado no que foi medido; sem dados para FC média.")
    }

    @Test
    fun `lists every prescribed target missing from the partial comparison`() {
        val partial = comparison(
            activity = activity(distanceM = 0.0, heartRate = null, averagePace = null),
            rpe = null,
        )

        assertThat(partial.unmeasuredTargets).containsExactly(
            ComparisonTarget.DISTANCE,
            ComparisonTarget.PACE,
            ComparisonTarget.HEART_RATE,
            ComparisonTarget.RPE,
        )
        assertThat(comparisonSummary(partial)).isEqualTo(
            "Dentro do planejado no que foi medido; sem dados para distância, ritmo, FC média e esforço.",
        )
    }

    @Test
    fun `does not produce distance rows or verdicts when the activity has no distance`() {
        val plan = ComparisonPlan(
            title = "Fácil 30 min",
            type = WorkoutType.EASY,
            durationMin = 30,
            targets = PrescriptionTargets(
                heartRate = HeartRateTarget(140, 155),
                zone = "Z2",
                distanceKm = 5.5,
                rpe = 4,
                primary = TargetKind.HEART_RATE,
            ),
        )
        val comparison = comparison(
            plan = plan,
            activity = activity(distanceM = 0.0, averagePace = null),
            rpe = 4,
        )

        assertThat(comparison.distancePercentOfPlan).isNull()
        assertThat(comparison.distanceVerdict).isNull()
        assertThat(comparisonRows(comparison).map { it.label })
            .containsExactly("Duração", "FC média", "Esforço")
        assertThat(comparisonSummary(comparison))
            .isEqualTo("Dentro do planejado no que foi medido; sem dados para distância.")
    }

    @Test
    fun `omits the pace row for a treadmill run under an RPE-led prescription`() {
        val plan = ComparisonPlan(
            title = "Esteira por esforço",
            type = WorkoutType.EASY,
            durationMin = 30,
            targets = PrescriptionTargets(
                pace = PaceTarget(fast = Pace.fromSecondsPerKm(350), slow = Pace.fromSecondsPerKm(390)),
                heartRate = HeartRateTarget(140, 155),
                zone = "Esforço",
                distanceKm = 5.5,
                rpe = 4,
                primary = TargetKind.RPE,
            ),
        )
        val comparison = comparison(
            plan = plan,
            activity = activity(
                heartRate = 150,
                sport = Sport.TREADMILL,
                modality = ActivityModality.TREADMILL,
            ),
            rpe = 4,
        )

        assertThat(comparison.paceVerdict).isNull()
        assertThat(comparisonRows(comparison).map { it.label })
            .containsExactly("Duração", "Distância", "FC média", "Esforço")
        assertThat(comparisonSummary(comparison))
            .isEqualTo("Dentro do planejado no que foi medido; sem dados para ritmo.")
    }

    @Test
    fun `treats a null actual distance as missing and uses a dash`() {
        val activity = activity(
            distanceM = 0.0,
            hasDistance = false,
            heartRate = null,
            averagePace = null,
        )
        val linked = comparison(
            plan = ComparisonPlan(
                title = "Fácil 30 min",
                type = WorkoutType.EASY,
                durationMin = 30,
                targets = PrescriptionTargets(
                    distanceKm = 5.5,
                    primary = TargetKind.RPE,
                ),
            ),
            activity = activity,
            rpe = null,
        )

        assertThat(linked.actualDistanceM).isNull()
        assertThat(comparisonRows(linked).map { it.label }).containsExactly("Duração")
        assertThat(linked.unmeasuredTargets).containsExactly(ComparisonTarget.DISTANCE)

        val freeRun = comparison(plan = null, activity = activity, rpe = null)
        assertThat(freeRun.actualDistanceM).isNull()
        assertThat(freeRunSummary(freeRun)).isEqualTo("Duração 30 min · Distância — · Ritmo — · FC média —")
    }

    @Test
    fun `asks for more data instead of judging an empty comparison`() {
        val empty = comparison(
            plan = ComparisonPlan(title = "Fácil", type = WorkoutType.EASY, durationMin = null),
            activity = activity(heartRate = null, averagePace = null, distanceM = 0.0),
            rpe = null,
        )

        assertThat(comparisonSummary(empty)).isEqualTo("Sem alvos suficientes para comparar.")
    }

    @Test
    fun `summarises a free run with a dash for every missing value`() {
        val freeRun = comparison(
            plan = null,
            activity = activity(heartRate = null, averagePace = null, distanceM = 0.0),
            rpe = null,
        )

        assertThat(freeRunSummary(freeRun)).isEqualTo(
            "Duração 30 min · Distância — · Ritmo — · FC média —",
        )
        assertThat(comparisonSummary(freeRun)).isNull()
        assertThat(comparisonNotes(freeRun)).isEmpty()
    }

    @Test
    fun `shows the actual values of a free run when they exist`() {
        val freeRun = comparison(
            plan = null,
            activity = activity(durationSec = 1_740, distanceM = 5_200.0),
            rpe = null,
        )

        assertThat(freeRunSummary(freeRun)).isEqualTo(
            "Duração 29 min · Distância 5,20 km · Ritmo 5:35/km · FC média 150 bpm",
        )
    }

    @Test
    fun `adds the perceived effort to a free run when it was reported`() {
        val freeRun = comparison(plan = null, activity = activity(), rpe = 7)

        assertThat(freeRunSummary(freeRun)).isEqualTo(
            "Duração 30 min · Distância 5,00 km · Ritmo 6:00/km · FC média 150 bpm · Esforço 7/10",
        )
    }

    private fun comparison(
        plan: ComparisonPlan? = ComparisonPlan(
            title = "Fácil 30 min",
            type = WorkoutType.EASY,
            durationMin = 30,
            targets = PrescriptionTargets(
                pace = PaceTarget(fast = Pace.fromSecondsPerKm(350), slow = Pace.fromSecondsPerKm(390)),
                heartRate = HeartRateTarget(140, 155),
                zone = "Z2",
                distanceKm = 5.5,
                rpe = 4,
                primary = TargetKind.HEART_RATE,
            ),
        ),
        activity: ActivitySummary = activity(),
        rpe: Int? = 5,
    ): SessionComparison = SessionComparisonCalculator.compare(plan, activity, rpe)

    private fun activity(
        durationSec: Int = 1_800,
        distanceM: Double = 5_000.0,
        hasDistance: Boolean = true,
        heartRate: Int? = 150,
        averagePace: Pace? = if (hasDistance && distanceM > 0.0) {
            Pace.fromSecondsPerKm((durationSec / (distanceM / 1_000.0)).roundToInt())
        } else {
            null
        },
        sport: Sport = Sport.RUNNING,
        modality: ActivityModality = ActivityModality.UNKNOWN,
    ) = ActivitySummary(
        id = "activity-1",
        source = ActivitySource.FIT,
        sport = sport,
        startTime = Instant.parse("2026-10-24T08:17:10Z"),
        durationSec = durationSec,
        distance = Distance(if (hasDistance) distanceM else 0.0),
        averageHeartRate = heartRate,
        averagePace = averagePace,
        modality = modality,
        modalitySource = if (modality == ActivityModality.UNKNOWN) null else ModalitySource.PARSER,
        hasDistance = hasDistance,
    )
}
