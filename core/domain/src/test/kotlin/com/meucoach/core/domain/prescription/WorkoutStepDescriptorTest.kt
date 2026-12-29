package com.meucoach.core.domain.prescription

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test

/**
 * Structured projection of [WorkoutStructure] for the dedicated steps view:
 * same sentences as [WorkoutStructure.steps], grouped so a repetition block
 * shows one work/recovery cycle instead of a flat line. Pure projection —
 * no pace, no distance, no persistence in V1.
 */
class WorkoutStepDescriptorTest {
    private fun intervalStructure() = WorkoutStructure(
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

    private fun leaf(
        kind: WorkoutStepKind = WorkoutStepKind.WORK,
        repetitions: Int? = null,
        children: List<WorkoutStepDescriptor> = emptyList(),
        durationSec: Int = 600,
        title: String = "Corrida contínua",
        detail: String = "Corra 10 min.",
        verbalTarget: String? = null,
        note: String? = null,
    ) = WorkoutStepDescriptor(
        kind = kind,
        title = title,
        detail = detail,
        durationSec = durationSec,
        repetitions = repetitions,
        children = children,
        verbalTarget = verbalTarget,
        note = note,
    )

    @Test
    fun `canonical interval projects warmup repetition group and cooldown`() {
        val structure = intervalStructure()

        val descriptors = structure.stepDescriptors()

        assertThat(descriptors.map { it.kind }).containsExactly(
            WorkoutStepKind.WARMUP,
            WorkoutStepKind.WORK,
            WorkoutStepKind.COOLDOWN,
        )
        assertThat(descriptors[0].title).isEqualTo("Aquecimento")
        assertThat(descriptors[0].durationSec).isEqualTo(600)
        assertThat(descriptors[2].title).isEqualTo("Desaquecimento")
        assertThat(descriptors[2].durationSec).isEqualTo(300)

        val group = descriptors[1]
        assertThat(group.title).isEqualTo("Repetir 5 vezes")
        assertThat(group.repetitions).isEqualTo(5)
        assertThat(group.durationSec).isEqualTo(1_500)
        assertThat(group.note).isEqualTo("3 min fortes, 2 min leves")
        assertThat(group.children.map { it.kind }).containsExactly(
            WorkoutStepKind.WORK,
            WorkoutStepKind.RECOVERY,
        )
        assertThat(group.children.map { it.durationSec }).containsExactly(180, 120)
        assertThat(group.children[0].verbalTarget).isEqualTo("ritmo de intervalado")
        assertThat(group.children[0].repetitions).isNull()
        assertThat(group.children[0].children).isEmpty()

        assertThat(descriptors.map { it.detail }).containsExactlyElementsOf(structure.steps())
        assertThat(descriptors.totalDurationSecOrNull()).isEqualTo(2_400L)
        assertThat(descriptors.sumOf { it.durationSec }).isEqualTo(structure.plannedSeconds.toInt())
    }

    @Test
    fun `repetition group counts recovery after the last repetition`() {
        val structure = WorkoutStructure(
            warmupMin = 5,
            blocks = listOf(
                WorkoutBlock(kind = BlockKind.WORK, repetitions = 3, workSec = 60, recoverySec = 30),
            ),
            cooldownMin = 2,
            totalMin = 12,
        )

        val group = structure.stepDescriptors().single { it.repetitions != null }

        assertThat(group.durationSec).isEqualTo(270)
        assertThat(structure.plannedSeconds).isEqualTo(690L)
    }

    @Test
    fun `continuous block projects as a leaf with its verbal target`() {
        val structure = WorkoutStructure(
            warmupMin = 0,
            blocks = listOf(
                WorkoutBlock(kind = BlockKind.WORK, workSec = 600, target = "T"),
                WorkoutBlock(kind = BlockKind.RECOVERY, workSec = 120),
            ),
            cooldownMin = 0,
            totalMin = 12,
        )

        val descriptors = structure.stepDescriptors()

        assertThat(descriptors.map { it.kind }).containsExactly(
            WorkoutStepKind.WORK,
            WorkoutStepKind.RECOVERY,
        )
        assertThat(descriptors[0].title).isEqualTo("Corrida contínua")
        assertThat(descriptors[0].verbalTarget).isEqualTo("ritmo forte sustentado")
        assertThat(descriptors[0].repetitions).isNull()
        assertThat(descriptors[0].children).isEmpty()
        assertThat(descriptors[1].title).isEqualTo("Corrida leve")
        assertThat(descriptors[1].verbalTarget).isNull()
    }

    @Test
    fun `explicit single repetition stays a leaf`() {
        val structure = WorkoutStructure(
            warmupMin = 0,
            blocks = listOf(
                WorkoutBlock(
                    kind = BlockKind.WORK,
                    repetitions = 1,
                    workSec = 600,
                    recoverySec = 120,
                    target = "T",
                ),
            ),
            cooldownMin = 0,
            totalMin = 12,
        )

        val descriptor = structure.stepDescriptors().single()

        assertThat(descriptor.repetitions).isNull()
        assertThat(descriptor.children).isEmpty()
        assertThat(descriptor.durationSec).isEqualTo(720)
        assertThat(descriptor.detail).isEqualTo(structure.steps().single())
    }

    @Test
    fun `strides group keeps the fast and loose cue without a verbal target`() {
        val structure = WorkoutStructure(
            warmupMin = 8,
            blocks = listOf(
                WorkoutBlock(
                    kind = BlockKind.STRIDES,
                    repetitions = 6,
                    workSec = 20,
                    recoverySec = 60,
                    target = "RPE 8",
                ),
            ),
            cooldownMin = 9,
            totalMin = 25,
        )

        val group = structure.stepDescriptors().single { it.kind == WorkoutStepKind.STRIDES }

        assertThat(group.title).isEqualTo("Repetir 6 vezes")
        assertThat(group.durationSec).isEqualTo(480)
        assertThat(group.children[0].detail).contains("rápidos e soltos")
        assertThat(group.children[0].verbalTarget).isNull()
        assertThat(group.children[1].detail).isEqualTo("Corra 1 min em ritmo leve.")
    }

    @Test
    fun `walk child requires an explicit walk recovery kind`() {
        val walkStructure = WorkoutStructure(
            warmupMin = 0,
            blocks = listOf(
                WorkoutBlock(
                    kind = BlockKind.WORK,
                    repetitions = 4,
                    workSec = 60,
                    recoverySec = 120,
                    recoveryKind = BlockKind.WALK,
                ),
            ),
            cooldownMin = 0,
            totalMin = 12,
        )
        val notedStructure = WorkoutStructure(
            warmupMin = 0,
            blocks = listOf(
                WorkoutBlock(
                    kind = BlockKind.WORK,
                    repetitions = 4,
                    workSec = 60,
                    recoverySec = 120,
                    note = "desça caminhando",
                ),
            ),
            cooldownMin = 0,
            totalMin = 12,
        )

        val walkGroup = walkStructure.stepDescriptors().single()
        val notedGroup = notedStructure.stepDescriptors().single()

        assertThat(walkGroup.children[1].kind).isEqualTo(WorkoutStepKind.WALK)
        assertThat(walkGroup.children[1].title).isEqualTo("Caminhada de recuperação")
        assertThat(walkGroup.children[1].detail).isEqualTo("Caminhe 2 min em ritmo leve.")
        assertThat(notedGroup.children[1].kind).isEqualTo(WorkoutStepKind.RECOVERY)
    }

    @Test
    fun `race pace child carries the current race verbal target`() {
        val structure = WorkoutStructure(
            warmupMin = 0,
            blocks = listOf(
                WorkoutBlock(
                    kind = BlockKind.RACE_PACE,
                    repetitions = 3,
                    workSec = 120,
                    recoverySec = 60,
                    target = "GOAL_5K",
                ),
            ),
            cooldownMin = 0,
            totalMin = 9,
        )

        val group = structure.stepDescriptors().single()

        assertThat(group.children[0].kind).isEqualTo(WorkoutStepKind.RACE_PACE)
        assertThat(group.children[0].verbalTarget).isEqualTo("ritmo atual de 5 km")
        assertThat(group.children[0].detail).isEqualTo("Corra 2 min no ritmo atual de 5 km.")
    }

    @Test
    fun `zero warmup and cooldown are omitted and spare minutes become the easy remaining leaf`() {
        val structure = WorkoutStructure(
            warmupMin = 0,
            blocks = listOf(WorkoutBlock(kind = BlockKind.WORK, workSec = 1_800, target = "E")),
            cooldownMin = 0,
            totalMin = 40,
        )

        val descriptors = structure.stepDescriptors()

        assertThat(descriptors.map { it.kind }).containsExactly(
            WorkoutStepKind.WORK,
            WorkoutStepKind.EASY_REMAINING,
        )
        assertThat(descriptors.last().title).isEqualTo("Ritmo leve")
        assertThat(descriptors.last().detail).isEqualTo("Complete os 10 min restantes em ritmo leve.")
        assertThat(descriptors.last().durationSec).isEqualTo(600)
        assertThat(descriptors.totalDurationSecOrNull()).isEqualTo(2_400L)
    }

    @Test
    fun `descriptors mirror steps text and timed steps durations`() {
        val structures = listOf(
            intervalStructure(),
            WorkoutStructure(
                warmupMin = 8,
                blocks = listOf(
                    WorkoutBlock(
                        kind = BlockKind.STRIDES,
                        repetitions = 6,
                        workSec = 20,
                        recoverySec = 60,
                        target = "RPE 8",
                    ),
                ),
                cooldownMin = 9,
                totalMin = 25,
            ),
            WorkoutStructure(
                warmupMin = 0,
                blocks = listOf(WorkoutBlock(kind = BlockKind.WALK, workSec = 600)),
                cooldownMin = 0,
                totalMin = 30,
                lowImpact = true,
            ),
        )

        structures.forEach { structure ->
            val descriptors = structure.stepDescriptors()
            assertThat(descriptors.map { it.detail }).containsExactlyElementsOf(structure.steps())
            assertThat(descriptors.map { it.durationSec }).containsExactlyElementsOf(
                structure.timedSteps().map { it.durationSec },
            )
            assertThat(descriptors.totalDurationSecOrNull())
                .isEqualTo(structure.timedSteps().sumOf { it.durationSec }.toLong())
        }

        val lowImpact = structures.last()
        assertThat(lowImpact.stepDescriptors().last().detail)
            .isEqualTo("Caminhe os 20 min restantes em ritmo leve.")
    }

    @Test
    fun `total duration is null without descriptors`() {
        assertThat(emptyList<WorkoutStepDescriptor>().totalDurationSecOrNull()).isNull()
    }

    @Test
    fun `descriptor rejects blank text and non positive durations`() {
        assertThatThrownBy { leaf(title = " ") }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { leaf(detail = "") }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { leaf(durationSec = 0) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { leaf(verbalTarget = " ") }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { leaf(note = "") }
            .isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `descriptor rejects a leaf carrying children`() {
        assertThatThrownBy { leaf(children = listOf(leaf())) }
            .isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `descriptor rejects malformed repetition groups`() {
        assertThatThrownBy { leaf(repetitions = 5) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { leaf(repetitions = 1, children = listOf(leaf())) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { leaf(repetitions = 0, children = listOf(leaf())) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy {
            leaf(
                repetitions = 3,
                children = listOf(leaf(), leaf(), leaf()),
            )
        }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy {
            leaf(
                repetitions = 3,
                children = listOf(
                    leaf(repetitions = 2, children = listOf(leaf())),
                ),
            )
        }.isInstanceOf(IllegalArgumentException::class.java)
    }
}
