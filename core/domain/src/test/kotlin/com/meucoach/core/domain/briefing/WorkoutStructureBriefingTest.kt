package com.meucoach.core.domain.briefing

import com.meucoach.core.domain.prescription.BlockKind
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PaceTarget
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionPolicy
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.QualityKind
import com.meucoach.core.domain.prescription.RacePacePlan
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WorkoutBlock
import com.meucoach.core.domain.prescription.WorkoutStepDescriptor
import com.meucoach.core.domain.prescription.WorkoutStepKind
import com.meucoach.core.domain.prescription.WorkoutStructure
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Experience
import com.meucoach.core.model.Pace
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.Sex
import com.meucoach.core.model.WeeklyAvailability
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test
import java.time.DayOfWeek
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

    @Test
    fun `peak briefing descriptors carry distance and pace labels`() {
        val briefing = SessionBriefingEngine().brief(peakPrescription(), SessionStatus.PLANNED)!!

        val warmup = briefing.stepDescriptors.first()
        assertThat(warmup.kind).isEqualTo(WorkoutStepKind.WARMUP)
        assertThat(warmup.paceLabel).isEqualTo("7:30–8:24/km")

        val group = briefing.stepDescriptors.single { it.repetitions != null }
        assertThat(group.children[0].distanceMeters).isEqualTo(1_000)
        assertThat(group.children[0].paceLabel).isEqualTo("5:30/km")
        assertThat(group.children[1].paceLabel).isNull()
        assertThat(briefing.totalDistanceMeters).isEqualTo(5_000)
        assertThat(briefing.stepDescriptors.map { it.detail })
            .containsExactlyElementsOf(briefing.steps)
    }

    @Test
    fun `interval briefing carries pace labels but no total distance`() {
        val interval = structure()
        val prescription = prescription(interval).copy(
            targets = PrescriptionPolicy.targets(
                WorkoutType.QUALITY,
                calibratedProfile(),
                40,
                qualityKind = QualityKind.INTERVALS,
                structure = interval,
            ),
        )

        val briefing = SessionBriefingEngine().brief(prescription, SessionStatus.PLANNED)!!

        val group = briefing.stepDescriptors.single { it.repetitions != null }
        assertThat(group.children[0].distanceMeters).isNull()
        assertThat(group.children[0].paceLabel).isEqualTo("5:31–5:42/km")
        assertThat(briefing.totalDistanceMeters).isNull()
    }

    @Test
    fun `mixed distance and duration work blocks have no total distance`() {
        val mixed = WorkoutStructure(
            warmupMin = 0,
            blocks = listOf(
                WorkoutBlock(
                    kind = BlockKind.RACE_PACE,
                    repetitions = 5,
                    workDistanceM = 1_000,
                    workEstSec = 240,
                    recoverySec = 120,
                    target = "GOAL_5K",
                ),
                WorkoutBlock(kind = BlockKind.WORK, workSec = 600, target = "E"),
            ),
            cooldownMin = 0,
            totalMin = 40,
        )
        val prescription = prescription(mixed).copy(
            targets = PrescriptionPolicy.targets(
                WorkoutType.QUALITY,
                calibratedProfile(),
                40,
                qualityKind = QualityKind.RACE_PACE,
                structure = mixed,
            ),
        )

        val briefing = SessionBriefingEngine().brief(prescription, SessionStatus.PLANNED)!!

        assertThat(briefing.totalDistanceMeters).isNull()
    }

    private fun peakStructure() = WorkoutStructure(
        warmupMin = 10,
        blocks = listOf(
            WorkoutBlock(
                kind = BlockKind.RACE_PACE,
                repetitions = 5,
                workDistanceM = 1_000,
                workEstSec = 330,
                recoverySec = 120,
                target = "GOAL_5K",
            ),
        ),
        cooldownMin = 5,
        totalMin = 53,
    )

    private fun peakPrescription(): DailyPrescription {
        val structure = peakStructure()
        val plan = RacePacePlan(
            distance = RaceDistance.FIVE_K,
            paceTarget = PaceTarget(Pace.fromSecondsPerKm(330), Pace.fromSecondsPerKm(330)),
            blockTarget = "5:30/km",
            rpe = null,
            goalGap = null,
            prediction = null,
            note = "Previsão atual.",
            ruleIds = listOf("R-PER-04"),
            evidenceIds = listOf("EV-DANIELS-2014"),
        )
        return DailyPrescription(
            date = date,
            plannedSessionId = "plan-$date",
            plannedType = WorkoutType.QUALITY,
            plannedTitle = "Pace de prova 5K",
            plannedDurationMin = 53,
            prescribedType = WorkoutType.QUALITY,
            title = "Pace de prova 5K",
            prescribedDurationMin = 53,
            targets = PrescriptionPolicy.targets(
                WorkoutType.QUALITY,
                calibratedProfile(),
                53,
                racePace = plan,
                qualityKind = QualityKind.RACE_PACE,
                structure = structure,
            ),
            adjustment = PrescriptionAdjustment.KEEP,
            rationale = "Plano mantido: Pace de prova 5K.",
            ruleIds = listOf("R-PER-04"),
            evidenceIds = listOf("EV-DANIELS-2014"),
            confidence = DataConfidence.MEDIUM,
            engineVersion = "daily-prescription-v16",
            inputsHash = "inputs-hash",
            structure = structure,
        )
    }

    private fun calibratedProfile() = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        restingHeartRate = 58,
        maxHeartRateObserved = 187,
        lactateThresholdHeartRate = 180,
        thresholdPace = Pace.fromSecondsPerKm(360),
        experience = Experience.INTERMEDIATE,
        timezone = "America/Sao_Paulo",
        weeklyAvailability = WeeklyAvailability(mapOf(DayOfWeek.TUESDAY to 40)),
    )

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
