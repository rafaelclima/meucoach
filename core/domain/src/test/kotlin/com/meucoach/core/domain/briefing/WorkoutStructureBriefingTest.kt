package com.meucoach.core.domain.briefing

import com.meucoach.core.domain.prescription.BlockKind
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WorkoutBlock
import com.meucoach.core.domain.prescription.WorkoutStepDescriptor
import com.meucoach.core.domain.prescription.WorkoutStepKind
import com.meucoach.core.domain.prescription.WorkoutStructure
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.DataConfidence
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test
import java.time.LocalDate

/**
 * C4-19 — estrutura no briefing (ADR 0047 §2.1/§2.8, FR-403/FR-410).
 */
class WorkoutStructureBriefingTest {
    private val date = LocalDate.of(2026, 11, 10)

    private fun structure() = WorkoutStructure(
        warmupMin = 10,
        blocks = listOf(
            WorkoutBlock(
                kind = BlockKind.WORK,
                repetitions = 5,
                workSec = 180,
                recoverySec = 120,
                target = "I",
                note = "3 min fortes, 2 min leves",
            ),
        ),
        cooldownMin = 5,
        totalMin = 40,
    )

    private fun prescription(structure: WorkoutStructure?) = DailyPrescription(
        date = date,
        plannedSessionId = "plan-$date",
        plannedType = WorkoutType.QUALITY,
        plannedTitle = "Intervalado",
        plannedDurationMin = 40,
        prescribedType = WorkoutType.QUALITY,
        title = "Intervalado",
        prescribedDurationMin = 40,
        targets = PrescriptionTargets(primary = TargetKind.RPE),
        adjustment = PrescriptionAdjustment.KEEP,
        rationale = "Plano mantido: Intervalos, 40 min.",
        ruleIds = listOf("R-PRESC-01"),
        evidenceIds = listOf("EV-DANIELS-2014"),
        confidence = DataConfidence.MEDIUM,
        engineVersion = "daily-prescription-v5",
        inputsHash = "inputs-hash",
        structure = structure,
    )

    @Test
    fun `kept quality carries the executable structure without promising extra time`() {
        val briefing = SessionBriefingEngine().brief(prescription(structure()), SessionStatus.PLANNED)!!
        val briefingStructure = requireNotNull(briefing.structure)

        assertThat(briefing.structure).isEqualTo(structure())
        assertThat(briefing.steps).isNotEmpty
        assertThat(briefingStructure.totalMin).isEqualTo(briefing.durationMin)
        assertThat(briefingStructure.plannedSeconds).isLessThanOrEqualTo(40L * 60L)
    }

    @Test
    fun `easy day without structure has no steps`() {
        val briefing = SessionBriefingEngine().brief(prescription(null), SessionStatus.PLANNED)!!

        assertThat(briefing.structure).isNull()
        assertThat(briefing.steps).isEmpty()
    }

    @Test
    fun `structured briefing carries descriptors mirroring the steps`() {
        val briefing = SessionBriefingEngine().brief(prescription(structure()), SessionStatus.PLANNED)!!

        assertThat(briefing.stepDescriptors).isNotEmpty
        assertThat(briefing.stepDescriptors.map { it.detail })
            .containsExactlyElementsOf(briefing.steps)
        val group = briefing.stepDescriptors.single { it.repetitions != null }
        assertThat(group.repetitions).isEqualTo(5)
        assertThat(group.children.map { it.kind }).containsExactly(
            WorkoutStepKind.WORK,
            WorkoutStepKind.RECOVERY,
        )
        assertThat(briefing.totalStepsDurationSec).isEqualTo(2_400L)
    }

    @Test
    fun `briefing without structure carries no descriptors and no steps total`() {
        val briefing = SessionBriefingEngine().brief(prescription(null), SessionStatus.PLANNED)!!

        assertThat(briefing.stepDescriptors).isEmpty()
        assertThat(briefing.totalStepsDurationSec).isNull()
    }

    @Test
    fun `briefing rejects descriptors without a structure`() {
        assertThatThrownBy {
            briefingWith(
                structure = null,
                steps = emptyList(),
                descriptors = listOf(descriptor()),
            )
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `briefing rejects a structure without descriptors or with mismatched details`() {
        val structure = structure()

        assertThatThrownBy {
            briefingWith(
                structure = structure,
                steps = structure.steps(),
                descriptors = emptyList(),
            )
        }.isInstanceOf(IllegalArgumentException::class.java)

        assertThatThrownBy {
            briefingWith(
                structure = structure,
                steps = listOf("Outro passo."),
                descriptors = structure.stepDescriptors(),
            )
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    private fun descriptor() = WorkoutStepDescriptor(
        kind = WorkoutStepKind.WORK,
        title = "Corrida contínua",
        detail = "Corra 10 min.",
        durationSec = 600,
    )

    private fun briefingWith(
        structure: WorkoutStructure?,
        steps: List<String>,
        descriptors: List<WorkoutStepDescriptor>,
    ) = SessionBriefing(
        date = date,
        title = "Intervalado",
        workoutType = WorkoutType.QUALITY,
        durationMin = structure?.totalMin,
        targets = PrescriptionTargets(primary = TargetKind.RPE),
        rationale = "Plano mantido: Intervalos, 40 min.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-PRESC-01"),
        evidenceIds = listOf("EV-DANIELS-2014"),
        howToRun = "Faça o treino forte no esforço prescrito.",
        ifHard = "Reduza o esforço se precisar.",
        structure = structure,
        steps = steps,
        stepDescriptors = descriptors,
    )
}
