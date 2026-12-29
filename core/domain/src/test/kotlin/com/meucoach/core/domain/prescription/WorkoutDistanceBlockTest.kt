package com.meucoach.core.domain.prescription

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test

/**
 * ADR 0113 F1 — distance blocks: exactly one of duration/distance, the
 * planning estimate carries the time budget, and fitting never cuts meters
 * off a repetition in silence.
 */
class WorkoutDistanceBlockTest {
    private fun peakStructure() = WorkoutStructure(
        warmupMin = 10,
        blocks = listOf(
            WorkoutBlock(
                kind = BlockKind.RACE_PACE,
                repetitions = 5,
                workDistanceM = 1_000,
                workEstSec = 240,
                recoverySec = 120,
                target = "GOAL_5K",
            ),
        ),
        cooldownMin = 5,
        totalMin = 45,
    )

    @Test
    fun `distance block plans time from the planning estimate`() {
        assertThat(peakStructure().plannedSeconds).isEqualTo(2_700L)
        assertThat(peakStructure().plannedMinutes).isEqualTo(45)
    }

    @Test
    fun `block requires exactly one of duration or distance`() {
        assertThatThrownBy {
            WorkoutBlock(kind = BlockKind.WORK, workSec = 240, workDistanceM = 1_000, workEstSec = 240)
        }.isInstanceOf(IllegalArgumentException::class.java)

        assertThatThrownBy {
            WorkoutBlock(kind = BlockKind.WORK)
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `distance block requires a positive planning estimate and duration forbids one`() {
        assertThatThrownBy {
            WorkoutBlock(kind = BlockKind.WORK, workDistanceM = 800)
        }.isInstanceOf(IllegalArgumentException::class.java)

        assertThatThrownBy {
            WorkoutBlock(kind = BlockKind.WORK, workDistanceM = 800, workEstSec = 0)
        }.isInstanceOf(IllegalArgumentException::class.java)

        assertThatThrownBy {
            WorkoutBlock(kind = BlockKind.WORK, workSec = 240, workEstSec = 240)
        }.isInstanceOf(IllegalArgumentException::class.java)

        assertThatThrownBy {
            WorkoutBlock(kind = BlockKind.WORK, workDistanceM = 0, workEstSec = 240)
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `only work and race pace blocks may carry a distance`() {
        assertThatThrownBy {
            WorkoutBlock(kind = BlockKind.STRIDES, workDistanceM = 100, workEstSec = 20)
        }.isInstanceOf(IllegalArgumentException::class.java)

        assertThatThrownBy {
            WorkoutBlock(kind = BlockKind.WALK, workDistanceM = 500, workEstSec = 300)
        }.isInstanceOf(IllegalArgumentException::class.java)

        assertThatThrownBy {
            WorkoutBlock(kind = BlockKind.RECOVERY, workDistanceM = 1_000, workEstSec = 360)
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `distance steps read as meters and kilometers`() {
        assertThat(peakStructure().steps()).containsExactly(
            "Aqueça 10 min em ritmo leve.",
            "Faça 5 × 1 km no ritmo atual de 5 km, com 2 min de recuperação após cada um.",
            "Termine com 5 min em ritmo leve.",
        )

        val continuous = WorkoutStructure(
            warmupMin = 0,
            blocks = listOf(
                WorkoutBlock(
                    kind = BlockKind.WORK,
                    workDistanceM = 800,
                    workEstSec = 260,
                    target = "I",
                ),
            ),
            cooldownMin = 0,
            totalMin = 5,
        )
        assertThat(continuous.steps()).containsExactly("Corra 800 m em ritmo de intervalado.")

        val fractional = WorkoutStructure(
            warmupMin = 0,
            blocks = listOf(
                WorkoutBlock(
                    kind = BlockKind.WORK,
                    repetitions = 2,
                    workDistanceM = 1_500,
                    workEstSec = 360,
                    recoverySec = 60,
                    target = "T",
                ),
            ),
            cooldownMin = 0,
            totalMin = 14,
        )
        assertThat(fractional.steps()).containsExactly(
            "Faça 2 × 1,5 km em ritmo forte sustentado, com 1 min de recuperação após cada um.",
        )
    }

    @Test
    fun `distance descriptors group one estimated cycle`() {
        val structure = peakStructure()

        val descriptors = structure.stepDescriptors()
        val group = descriptors.single { it.repetitions != null }

        assertThat(group.durationSec).isEqualTo(1_800)
        assertThat(group.children.map { it.durationSec }).containsExactly(240, 120)
        assertThat(group.children[0].detail).isEqualTo("Corra 1 km no ritmo atual de 5 km.")
        assertThat(descriptors.map { it.detail }).containsExactlyElementsOf(structure.steps())
        assertThat(descriptors.map { it.durationSec }).containsExactlyElementsOf(
            structure.timedSteps().map { it.durationSec },
        )
    }

    @Test
    fun `distance timed steps are marked estimated with the label suffix`() {
        val timed = peakStructure().timedSteps()

        assertThat(timed.map { it.estimated }).containsExactly(false, true, false)
        assertThat(timed[1].durationSec).isEqualTo(1_800)
        assertThat(timed[1].label).isEqualTo(
            "Faça 5 × 1 km no ritmo atual de 5 km, com 2 min de recuperação após cada um (tempo estimado).",
        )

        val duration = WorkoutStructure(
            warmupMin = 10,
            blocks = listOf(WorkoutBlock(kind = BlockKind.WORK, workSec = 600, target = "I")),
            cooldownMin = 5,
            totalMin = 30,
        )
        assertThat(duration.timedSteps().all { !it.estimated }).isTrue()
    }

    @Test
    fun `fitted distance structure loses repetitions before meters`() {
        val fitted = peakStructure().fittedTo(30)

        val block = fitted.blocks.single()
        assertThat(block.repetitions).isEqualTo(2)
        assertThat(block.workDistanceM).isEqualTo(1_000)
        assertThat(block.workEstSec).isEqualTo(240)
        assertThat(fitted.plannedSeconds).isLessThanOrEqualTo(30L * 60L)
    }

    @Test
    fun `fitted single distance repetition shrinks only the recovery`() {
        val structure = WorkoutStructure(
            warmupMin = 0,
            blocks = listOf(
                WorkoutBlock(
                    kind = BlockKind.RACE_PACE,
                    repetitions = 1,
                    workDistanceM = 1_000,
                    workEstSec = 240,
                    recoverySec = 120,
                    target = "GOAL_5K",
                ),
            ),
            cooldownMin = 0,
            totalMin = 6,
        )

        val fitted = structure.fittedTo(5)
        val block = fitted.blocks.single()

        assertThat(block.workDistanceM).isEqualTo(1_000)
        assertThat(block.workEstSec).isEqualTo(240)
        assertThat(block.recoverySec).isEqualTo(60)
        assertThat(fitted.plannedSeconds).isEqualTo(300L)
    }

    @Test
    fun `fitted single distance repetition that cannot fit is rejected`() {
        val structure = WorkoutStructure(
            warmupMin = 0,
            blocks = listOf(
                WorkoutBlock(
                    kind = BlockKind.RACE_PACE,
                    repetitions = 1,
                    workDistanceM = 1_000,
                    workEstSec = 240,
                    recoverySec = 120,
                    target = "GOAL_5K",
                ),
            ),
            cooldownMin = 0,
            totalMin = 6,
        )

        assertThatThrownBy { structure.fittedTo(4) }
            .isInstanceOf(IllegalArgumentException::class.java)
    }
}
