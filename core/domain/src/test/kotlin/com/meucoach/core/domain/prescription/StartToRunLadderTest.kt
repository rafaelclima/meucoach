package com.meucoach.core.domain.prescription

import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.Experience
import com.meucoach.core.model.Sex
import com.meucoach.core.model.WeeklyAvailability
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

class StartToRunLadderTest {
    private val monday = LocalDate.of(2026, 12, 14)

    @Test
    fun `ladder keeps running monotonic and total within the 15-35 envelope`() {
        var previousRunning = -1
        for (week in 1..StartToRunLadder.WEEKS) {
            val step = StartToRunLadder.step(week)
            assertThat(step.totalMin).isBetween(StartToRunLadder.MIN_MINUTES, StartToRunLadder.MAX_MINUTES)
            assertThat(step.runningMin).isGreaterThanOrEqualTo(previousRunning)
            previousRunning = step.runningMin
        }
        assertThat(StartToRunLadder.step(12).continuousRunMin).isEqualTo(25)
        assertThat(StartToRunLadder.step(0).isWalkOnly).isTrue()
    }

    @Test
    fun `week one builds six walk-run repetitions with walking recovery`() {
        val structure = requireNotNull(StartToRunLadder.structure(week = 1, availableMin = 28))

        assertThat(structure.startToRunWeek).isEqualTo(1)
        assertThat(structure.totalMin).isEqualTo(28)
        assertThat(structure.blocks.map { it.kind })
            .containsExactly(BlockKind.WALK, BlockKind.WORK, BlockKind.WALK)
        val work = structure.blocks.first { it.kind == BlockKind.WORK }
        assertThat(work.repetitions).isEqualTo(6)
        assertThat(work.workSec).isEqualTo(60)
        assertThat(work.recoverySec).isEqualTo(120)
        assertThat(work.recoveryKind).isEqualTo(BlockKind.WALK)
        assertThat(structure.steps().joinToString(" ")).contains("correndo").contains("caminhada")
    }

    @Test
    fun `availability shrinks repetitions instead of inventing minutes`() {
        val structure = requireNotNull(StartToRunLadder.structure(week = 1, availableMin = 20))

        val work = structure.blocks.first { it.kind == BlockKind.WORK }
        assertThat(structure.totalMin).isLessThanOrEqualTo(20)
        assertThat(work.repetitions).isEqualTo(3)
    }

    @Test
    fun `a day below fifteen minutes cannot host the Start floor`() {
        assertThat(StartToRunLadder.structure(week = 1, availableMin = 14)).isNull()
    }

    @Test
    fun `week zero is a walk-only session`() {
        val structure = requireNotNull(StartToRunLadder.structure(week = 0, availableMin = 25))

        assertThat(structure.blocks).hasSize(1)
        assertThat(structure.blocks.single().kind).isEqualTo(BlockKind.WALK)
        assertThat(structure.blocks.single().workSec).isEqualTo(25 * 60)
        assertThat(structure.startToRunWeek).isZero()
    }

    @Test
    fun `continuous week is fitted to a shorter day without faking graduation`() {
        val structure = requireNotNull(StartToRunLadder.structure(week = 12, availableMin = 30))

        val work = structure.blocks.first { it.kind == BlockKind.WORK }
        assertThat(work.repetitions).isNull()
        assertThat(work.workSec).isEqualTo(20 * 60)
        assertThat(structure.totalMin).isEqualTo(30)
    }

    @Test
    fun `generator places at most three walk-run sessions and never quality`() {
        val profile = profile(
            mapOf(
                DayOfWeek.MONDAY to 30,
                DayOfWeek.TUESDAY to 30,
                DayOfWeek.WEDNESDAY to 30,
                DayOfWeek.THURSDAY to 30,
                DayOfWeek.FRIDAY to 30,
            ),
        )

        val plan = StartToRunWeekGenerator.generate(
            profile = profile,
            week = 3,
            weekStart = monday,
            today = monday,
        )

        assertThat(plan.isStartToRun).isTrue()
        assertThat(plan.startToRunWeek).isEqualTo(3)
        assertThat(plan.sessions).hasSize(3)
        assertThat(plan.qualityCount).isZero()
        assertThat(plan.longRunMinutes).isNull()
        assertThat(plan.sessions).allSatisfy { session ->
            assertThat(session.type).isEqualTo(WorkoutType.EASY)
            assertThat(session.targets.primary).isEqualTo(TargetKind.RPE)
            assertThat(session.targets.pace).isNull()
            assertThat(session.targets.heartRate).isNull()
            assertThat(session.qualityKind).isNull()
            assertThat(session.structure?.startToRunWeek).isEqualTo(3)
            assertThat(session.structure?.blocks?.map { it.kind }).doesNotContain(BlockKind.STRIDES)
        }
    }

    @Test
    fun `generator skips days below the Start minimum`() {
        val profile = profile(
            mapOf(
                DayOfWeek.MONDAY to 30,
                DayOfWeek.WEDNESDAY to 14,
                DayOfWeek.FRIDAY to 30,
            ),
        )

        val plan = StartToRunWeekGenerator.generate(profile, week = 1, weekStart = monday, today = monday)

        assertThat(plan.sessions.map { it.date }).containsExactly(monday, monday.plusDays(4))
    }

    @Test
    fun `progression advances only by two thirds adherence and graduates at week twelve`() {
        assertThat(StartToRunProgress.evaluate(week = 1, plannedSessions = 3, completedSessions = 2))
            .isEqualTo(StartToRunProgress.Advance(week = 2, graduated = false))
        assertThat(StartToRunProgress.evaluate(week = 1, plannedSessions = 3, completedSessions = 1))
            .isEqualTo(StartToRunProgress.Advance(week = 1, graduated = false))
        assertThat(StartToRunProgress.evaluate(week = 12, plannedSessions = 3, completedSessions = 2))
            .isEqualTo(StartToRunProgress.Advance(week = 12, graduated = true))
        assertThat(StartToRunProgress.evaluate(week = 1, plannedSessions = 0, completedSessions = 0))
            .isEqualTo(StartToRunProgress.Advance(week = 1, graduated = false))
    }

    private fun profile(availability: Map<DayOfWeek, Int>) = AthleteProfile(
        id = "athlete",
        birthDate = LocalDate.of(1990, 1, 1),
        sex = Sex.MALE,
        experience = Experience.BEGINNER,
        timezone = ZoneId.of("America/Sao_Paulo").id,
        weeklyAvailability = WeeklyAvailability(availability),
    )
}
