package com.meucoach.app.ui.coach

import com.meucoach.core.domain.briefing.SessionBriefing
import com.meucoach.core.domain.briefing.SessionBriefingEngine
import com.meucoach.core.domain.coach.CoachApplyReference
import com.meucoach.core.domain.prescription.BlockKind
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.HeartRateTarget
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
import org.junit.Test
import java.time.LocalDate

class CoachApplyWorkoutLabelsTest {
    @Test
    fun `resumo traz titulo e duracao`() {
        val briefing = briefing()
        assertThat(CoachApplyWorkoutLabels.summaryLine(briefing)).isEqualTo("Rodagem · 40 min")
    }

    @Test
    fun `alvos seguem a precedencia com nota do guia`() {
        val targets = PrescriptionTargets(
            pace = PaceTarget(Pace.fromSecondsPerKm(360), Pace.fromSecondsPerKm(390)),
            heartRate = HeartRateTarget(140, 155),
            distanceKm = 8.0,
            primary = TargetKind.PACE,
        )

        val rows = CoachApplyWorkoutLabels.targetRows(targets)

        assertThat(rows.first().first).isEqualTo("Ritmo")
        assertThat(rows.map { it.first }).contains("FC-alvo", "Distância")
        assertThat(CoachApplyWorkoutLabels.primaryNote(targets)).contains("ritmo do bloco")
    }

    @Test
    fun `referencia executada cita pace FC e RPE`() {
        val reference = CoachApplyReference(
            date = LocalDate.of(2026, 11, 25),
            workoutType = WorkoutType.EASY,
            distanceKm = 5.0,
            durationSec = 1_800,
            averagePace = Pace.fromSecondsPerKm(375),
            averageHeartRate = 152,
            rpe = 5,
        )

        val line = CoachApplyWorkoutLabels.referenceLine(reference)

        assertThat(line).contains("pace médio 6:15/km")
        assertThat(line).contains("FC média 152 bpm")
        assertThat(line).contains("RPE 5")
    }

    @Test
    fun `secoes deterministicas reusam o briefing sem inventar numero`() {
        val sections = CoachApplyWorkoutLabels.deterministicSections(briefing())

        assertThat(sections.map { it.heading })
            .containsExactly("Como executar", "O que observar", "Se apertar")
        assertThat(sections[0].text).contains("esforço fácil")
        assertThat(sections[1].text).contains("Base")
        assertThat(sections[2].text).contains("Reduza")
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
            inputsHash = "hash-labels",
            structure = structure,
        )
        return requireNotNull(SessionBriefingEngine().brief(prescription, SessionStatus.PLANNED))
    }
}
