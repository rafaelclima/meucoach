package com.meucoach.core.domain.prescription

import com.meucoach.core.model.Experience
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * ADR 0090/T-37: pure initial-dose policy for NO_HISTORY weeks. Ceilings are
 * a LIMITED product convention (calibratable in the pilot), derived only
 * from declared experience and the agenda — never from body measures.
 */
class InitialDosePolicyTest {
    private val monday = LocalDate.of(2026, 11, 2)

    @Test
    fun `ceilings by experience`() {
        assertThat(InitialDosePolicy.ceilingMinutes(Experience.BEGINNER)).isEqualTo(110)
        assertThat(InitialDosePolicy.ceilingMinutes(Experience.INTERMEDIATE)).isEqualTo(160)
        assertThat(InitialDosePolicy.ceilingMinutes(Experience.ADVANCED)).isEqualTo(200)
    }

    @Test
    fun `target is the smaller of the ceiling and the availability`() {
        assertThat(InitialDosePolicy.targetMinutes(Experience.BEGINNER, availabilityCeilingMinutes = 310))
            .isEqualTo(110)
        assertThat(InitialDosePolicy.targetMinutes(Experience.BEGINNER, availabilityCeilingMinutes = 95))
            .isEqualTo(95)
        assertThat(InitialDosePolicy.targetMinutes(Experience.ADVANCED, availabilityCeilingMinutes = 325))
            .isEqualTo(200)
    }

    @Test
    fun `applies only to NO_HISTORY outside special weeks`() {
        assertThat(
            InitialDosePolicy.appliesTo(VolumeGrowthBlock.NO_HISTORY, VolumeGrowthBlock.NONE),
        ).isTrue()
        assertThat(
            InitialDosePolicy.appliesTo(VolumeGrowthBlock.NO_HISTORY, VolumeGrowthBlock.TAPER),
        ).isFalse()
        assertThat(
            InitialDosePolicy.appliesTo(VolumeGrowthBlock.NO_HISTORY, VolumeGrowthBlock.DELOAD),
        ).isFalse()
        assertThat(
            InitialDosePolicy.appliesTo(VolumeGrowthBlock.NO_HISTORY, VolumeGrowthBlock.RECOVERY),
        ).isFalse()
        assertThat(
            InitialDosePolicy.appliesTo(VolumeGrowthBlock.NONE, VolumeGrowthBlock.NONE),
        ).isFalse()
        assertThat(
            InitialDosePolicy.appliesTo(VolumeGrowthBlock.READINESS, VolumeGrowthBlock.NONE),
        ).isFalse()
    }

    @Test
    fun `structured easy floor is protected at twenty five minutes`() {
        val structured = session(type = WorkoutType.EASY, minutes = 25, structured = true)
        val plain = session(type = WorkoutType.EASY, minutes = 60, structured = false)
        val quality = session(type = WorkoutType.QUALITY, minutes = 45, structured = true)
        val long = session(type = WorkoutType.LONG, minutes = 60, structured = false)

        assertThat(InitialDosePolicy.initialFloorMinutes(structured, longFloorMinutes = 45))
            .isEqualTo(25)
        assertThat(InitialDosePolicy.initialFloorMinutes(plain, longFloorMinutes = 45)).isEqualTo(20)
        assertThat(InitialDosePolicy.initialFloorMinutes(quality, longFloorMinutes = 45)).isEqualTo(25)
        assertThat(InitialDosePolicy.initialFloorMinutes(long, longFloorMinutes = 45)).isEqualTo(45)
        assertThat(
            InitialDosePolicy.floorsSumMinutes(listOf(structured, plain, plain, long), longFloorMinutes = 45),
        ).isEqualTo(110)
    }

    private fun session(type: WorkoutType, minutes: Int, structured: Boolean): PlannedSession = PlannedSession(
        date = monday.plusDays(if (type == WorkoutType.LONG) 5 else 0),
        type = type,
        title = "Sessão",
        durationMin = minutes,
        rationale = "Teste.",
        ruleIds = listOf("R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
        structure = if (structured) {
            WorkoutStructure(
                warmupMin = 5,
                blocks = listOf(WorkoutBlock(kind = BlockKind.WORK, workSec = (minutes - 10) * 60)),
                cooldownMin = 5,
                totalMin = minutes,
            )
        } else {
            null
        },
    )
}
