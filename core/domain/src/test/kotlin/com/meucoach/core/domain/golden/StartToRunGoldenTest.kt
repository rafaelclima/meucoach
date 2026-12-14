package com.meucoach.core.domain.golden

import com.meucoach.core.domain.prescription.BlockKind
import com.meucoach.core.domain.prescription.StartToRunLadder
import com.meucoach.core.domain.prescription.StartToRunWeekGenerator
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.Experience
import com.meucoach.core.model.Sex
import com.meucoach.core.model.WeeklyAvailability
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

/**
 * G-START-01 (ADR 0087 §5): freezes the walk-run week 1, the consolidation
 * week 6 and the graduation week 12, including availability fitting. No pace,
 * heart rate, quality, long run or strides may appear.
 */
class StartToRunGoldenTest {
    private val monday = LocalDate.of(2026, 12, 14)

    @Test
    fun `G-START-01 week one is 28 minutes of six walk-run repetitions`() {
        val structure = requireNotNull(StartToRunLadder.structure(week = 1, availableMin = 28))

        assertThat(structure.totalMin).isEqualTo(28)
        assertThat(structure.startToRunWeek).isEqualTo(1)
        assertThat(structure.blocks.map { it.kind })
            .containsExactly(BlockKind.WALK, BlockKind.WORK, BlockKind.WALK)
        assertThat(structure.steps()).containsExactly(
            "Caminhe 5 min em ritmo leve.",
            "Faça 6 × 1 min correndo em esforço 3-4 de 10, com 2 min de caminhada após cada um.",
            "Caminhe 5 min em ritmo leve.",
        )
    }

    @Test
    fun `G-START-01 week six is 34 minutes and never becomes quality`() {
        val plan = StartToRunWeekGenerator.generate(profile(), week = 6, weekStart = monday, today = monday)

        assertThat(plan.weeklyMinutes).isEqualTo(34 * 3)
        assertThat(plan.qualityCount).isZero()
        assertThat(plan.longRunMinutes).isNull()
        assertThat(plan.sessions).allSatisfy { session ->
            assertThat(session.type).isEqualTo(WorkoutType.EASY)
            assertThat(session.ruleIds).contains("R-START-01", "R-PER-02")
            assertThat(session.targets.pace).isNull()
            assertThat(session.targets.heartRate).isNull()
            assertThat(session.structure?.blocks?.map { it.kind }).doesNotContain(BlockKind.STRIDES)
        }
    }

    @Test
    fun `G-START-01 week twelve reaches twenty-five continuous minutes on a 35-minute day`() {
        val structure = requireNotNull(StartToRunLadder.structure(week = 12, availableMin = 35))
        val work = structure.blocks.first { it.kind == BlockKind.WORK }

        assertThat(work.workSec).isEqualTo(25 * 60)
        assertThat(work.repetitions).isNull()
        assertThat(structure.totalMin).isEqualTo(35)
        assertThat(structure.steps()).contains("Corra 25 min em esforço 3-4 de 10.")
    }

    private fun profile() = AthleteProfile(
        id = "athlete-golden",
        birthDate = LocalDate.of(1990, 1, 1),
        sex = Sex.MALE,
        experience = Experience.BEGINNER,
        timezone = ZoneId.of("America/Sao_Paulo").id,
        weeklyAvailability = WeeklyAvailability(
            mapOf(
                DayOfWeek.MONDAY to 35,
                DayOfWeek.WEDNESDAY to 35,
                DayOfWeek.FRIDAY to 35,
            ),
        ),
    )
}
