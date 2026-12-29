package com.meucoach.app.ui.activitydetail

import com.meucoach.core.domain.content.ForbiddenVocabulary
import com.meucoach.core.domain.feedback.ComparisonPlan
import com.meucoach.core.domain.feedback.ExecutedWorkout
import com.meucoach.core.domain.feedback.NotGradedReason
import com.meucoach.core.domain.feedback.SessionComparisonCalculator
import com.meucoach.core.domain.feedback.WorkoutFeedback
import com.meucoach.core.domain.feedback.WorkoutFeedbackCalculator
import com.meucoach.core.domain.feedback.WorkoutFeedbackReason
import com.meucoach.core.domain.feedback.WorkoutStars
import com.meucoach.core.domain.prescription.HeartRateTarget
import com.meucoach.core.domain.prescription.PaceTarget
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.ExecutionSource
import com.meucoach.core.model.Pace
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class WorkoutFeedbackFormatTest {
    @Test
    fun `perfect easy run earns five stars with at most three positives`() {
        val plan = easyPlan()
        val executed = executed(durationSec = 1_800, distanceM = 5_100.0, heartRate = 150, rpe = 4)
        val comparison = SessionComparisonCalculator.compare(plan, executed)
        val feedback = WorkoutFeedbackCalculator.grade(plan, executed)

        val ui = workoutFeedbackUi(feedback, comparison)

        assertThat(ui.showStarsCard).isTrue()
        assertThat(ui.stars).isEqualTo(5)
        assertThat(ui.bandLabel).isEqualTo("Dentro do planejado")
        assertThat(ui.headline).isEqualTo("Foto do plano, do começo ao fim.")
        assertThat(ui.positives).hasSize(3)
        assertThat(ui.positives.joinToString(" ")).contains("planejado")
        assertThat(ui.attention).isNull()
        assertThat(ui.confidenceNote).isNull()
        assertCleanCopy(ui)
    }

    @Test
    fun `good run above the heart-rate band keeps four stars and one attention point`() {
        // QUALITY avoids the easy/long above-target ceiling (3 stars, ADR 0111 §2.3).
        val plan = easyPlan().copy(type = WorkoutType.QUALITY)
        val executed = executed(durationSec = 1_800, distanceM = 5_100.0, heartRate = 168, rpe = 4)
        val comparison = SessionComparisonCalculator.compare(plan, executed)
        val feedback = WorkoutFeedbackCalculator.grade(plan, executed)

        val ui = workoutFeedbackUi(feedback, comparison)

        assertThat(ui.stars).isEqualTo(4)
        assertThat(ui.bandLabel).isEqualTo("Quase tudo dentro do planejado")
        assertThat(ui.attention).isNotNull()
        assertThat(ui.attention).contains("FC média acima da faixa do plano", "168 bpm", "140–155 bpm")
        assertThat(ui.positives).isNotEmpty()
        assertThat(ui.positives.joinToString(" ")).doesNotContain("FC média")
        assertCleanCopy(ui)
    }

    @Test
    fun `short run lands on two stars without a lecture`() {
        val plan = ComparisonPlan(
            title = "Fácil 30 min",
            type = WorkoutType.EASY,
            durationMin = 30,
            targets = PrescriptionTargets(
                heartRate = HeartRateTarget(140, 155),
                primary = TargetKind.HEART_RATE,
            ),
        )
        val executed = ExecutedWorkout(
            durationSec = 900,
            distanceM = null,
            averagePace = null,
            averageHeartRate = 150,
            rpe = null,
            source = ExecutionSource.ACTIVITY,
            modality = ActivityModality.UNKNOWN,
        )
        val comparison = SessionComparisonCalculator.compare(plan, executed)
        val feedback = WorkoutFeedbackCalculator.grade(plan, executed)

        val ui = workoutFeedbackUi(feedback, comparison)

        assertThat(ui.stars).isEqualTo(2)
        assertThat(ui.bandLabel).isEqualTo("Parte do planejado entregue")
        assertThat(ui.headline).isEqualTo("Você foi — e isso conta.")
        assertThat(ui.attention).isNotNull()
        assertThat(ui.attention).contains("Duração abaixo do planejado", "15 min", "30 min")
        assertCleanCopy(ui)
    }

    @Test
    fun `one star headline is never a sermon`() {
        val feedback = WorkoutFeedback(
            stars = WorkoutStars(1),
            notGradedReason = null,
            dimensions = emptyList(),
            reasons = listOf(WorkoutFeedbackReason.VOLUME_OUTSIDE_PLAN),
            confidence = DataConfidence.MEDIUM,
        )

        val ui = workoutFeedbackUi(feedback, comparison = null)

        assertThat(ui.bandLabel).isEqualTo("Pouco do planejado entregue")
        assertThat(ui.headline).isEqualTo("Valeu ter ido.")
        assertCleanCopy(ui)
    }

    @Test
    fun `treadmill run does not compare belt pace and says so honestly`() {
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
        val executed = ExecutedWorkout(
            durationSec = 1_800,
            distanceM = 5_000.0,
            averagePace = Pace.fromSecondsPerKm(360),
            averageHeartRate = 150,
            rpe = 4,
            source = ExecutionSource.ACTIVITY,
            modality = ActivityModality.TREADMILL,
        )
        val comparison = SessionComparisonCalculator.compare(plan, executed)
        val feedback = WorkoutFeedbackCalculator.grade(plan, executed)

        val ui = workoutFeedbackUi(feedback, comparison, isTreadmill = true)

        assertThat(comparison.paceVerdict).isNull()
        assertThat(ui.stars).isEqualTo(5)
        assertThat(ui.isTreadmill).isTrue()
        assertThat(ui.confidenceNote).isNotNull()
        assertThat(ui.confidenceNote).contains("Ritmo da esteira não foi comparado ao plano.")
        assertThat(allCopy(ui)).doesNotContain("mais lento")
        assertThat(ui.positives.joinToString(" ")).doesNotContain("Ritmo")
        assertCleanCopy(ui)
    }

    @Test
    fun `manual evidence shows a welcoming card without stars`() {
        val plan = easyPlan()
        val executed = executed(
            durationSec = 1_800,
            distanceM = 5_100.0,
            heartRate = 150,
            rpe = 6,
            source = ExecutionSource.MANUAL,
        )
        val comparison = SessionComparisonCalculator.compare(plan, executed)
        val feedback = WorkoutFeedbackCalculator.grade(plan, executed)

        val ui = workoutFeedbackUi(feedback, comparison)

        assertThat(feedback.notGradedReason).isEqualTo(NotGradedReason.MANUAL_EVIDENCE_V1)
        assertThat(ui.showStarsCard).isTrue()
        assertThat(ui.stars).isNull()
        assertThat(ui.headline).isEqualTo("Registrado sem corrida vinculada.")
        assertThat(ui.positives).containsExactly("Duração registrada: 30 min.", "Esforço registrado: 6/10.")
        assertCleanCopy(ui)
    }

    @Test
    fun `guided evidence with stars shows the normal stars card, not the manual copy`() {
        // Amendment of 29/12/2026 (ADR 0111 §2.5): guided runs are app-timed
        // with mandatory RPE, so they earn the normal stars card; the
        // prescribed heart-rate target is unmeasured and caps the grade at 4.
        val plan = easyPlan()
        val executed = executed(
            durationSec = 1_800,
            distanceM = 5_100.0,
            heartRate = null,
            rpe = 4,
            source = ExecutionSource.GUIDED,
        )
        val comparison = SessionComparisonCalculator.compare(plan, executed)
        val feedback = WorkoutFeedbackCalculator.grade(plan, executed)

        val ui = workoutFeedbackUi(feedback, comparison)

        assertThat(feedback.notGradedReason).isNull()
        assertThat(ui.showStarsCard).isTrue()
        assertThat(ui.stars).isEqualTo(4)
        assertThat(ui.headline).isEqualTo("Quase tudo como o plano pediu.")
        assertThat(allCopy(ui)).doesNotContain("Registrado sem corrida vinculada.")
        assertCleanCopy(ui)
    }

    @Test
    fun `free run hides the stars card`() {
        val executed = executed(durationSec = 1_800, distanceM = 5_000.0, heartRate = 150, rpe = null)
        val comparison = SessionComparisonCalculator.compare(null, executed)
        val feedback = WorkoutFeedbackCalculator.grade(null, executed)

        val ui = workoutFeedbackUi(feedback, comparison)

        assertThat(feedback.notGradedReason).isEqualTo(NotGradedReason.FREE_RUN_NO_TARGET)
        assertThat(ui.stars).isNull()
        assertThat(ui.showStarsCard).isFalse()
    }

    @Test
    fun `insufficient dimensions explains instead of grading`() {
        val plan = ComparisonPlan(
            title = "Fácil 30 min",
            type = WorkoutType.EASY,
            durationMin = 30,
            targets = PrescriptionTargets(primary = TargetKind.RPE),
        )
        val executed = ExecutedWorkout(
            durationSec = 1_800,
            distanceM = null,
            averagePace = null,
            averageHeartRate = null,
            rpe = null,
            source = ExecutionSource.ACTIVITY,
            modality = ActivityModality.UNKNOWN,
        )
        val comparison = SessionComparisonCalculator.compare(plan, executed)
        val feedback = WorkoutFeedbackCalculator.grade(plan, executed)

        val ui = workoutFeedbackUi(feedback, comparison)

        assertThat(feedback.notGradedReason).isEqualTo(NotGradedReason.INSUFFICIENT_DIMENSIONS)
        assertThat(ui.showStarsCard).isTrue()
        assertThat(ui.stars).isNull()
        assertThat(ui.headline).isEqualTo("Não deu para comparar com o plano desta vez.")
        assertThat(ui.confidenceNote).isNotNull()
        assertCleanCopy(ui)
    }

    @Test
    fun `unmeasured targets become a confidence caption, never a negative bullet`() {
        val plan = easyPlan()
        val executed = executed(durationSec = 1_800, distanceM = 5_100.0, heartRate = null, rpe = 4)
        val comparison = SessionComparisonCalculator.compare(plan, executed)
        val feedback = WorkoutFeedbackCalculator.grade(plan, executed)

        val ui = workoutFeedbackUi(feedback, comparison)

        assertThat(ui.stars).isNotNull()
        assertThat(ui.confidenceNote).isNotNull()
        assertThat(ui.confidenceNote).contains("FC média")
        assertThat(ui.positives.joinToString(" ")).doesNotContain("FC média")
        assertThat(ui.attention).isNull()
        assertCleanCopy(ui)
    }

    private fun easyPlan() = ComparisonPlan(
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
    )

    private fun executed(
        durationSec: Int,
        distanceM: Double?,
        heartRate: Int?,
        rpe: Int?,
        source: ExecutionSource = ExecutionSource.ACTIVITY,
    ) = ExecutedWorkout(
        durationSec = durationSec,
        distanceM = distanceM,
        averagePace = distanceM?.takeIf { it > 0.0 }?.let {
            Pace.fromSecondsPerKm((durationSec / (it / 1_000.0)).toInt())
        },
        averageHeartRate = heartRate,
        rpe = rpe,
        source = source,
        modality = ActivityModality.UNKNOWN,
    )

    private fun allCopy(ui: WorkoutFeedbackUi): String = listOfNotNull(
        ui.bandLabel,
        ui.headline,
        ui.positives.joinToString(" "),
        ui.attention,
        ui.confidenceNote,
    ).joinToString(" ")

    private fun assertCleanCopy(ui: WorkoutFeedbackUi) {
        val copy = allCopy(ui)
        assertThat(ForbiddenVocabulary.violates(copy)).describedAs(copy).isFalse()
        val title = "${ui.bandLabel} ${ui.headline}"
        assertThat(Regex("(?i)\\b(nota|desempenho|bom|ruim)\\b").containsMatchIn(title))
            .describedAs(title)
            .isFalse()
    }
}
