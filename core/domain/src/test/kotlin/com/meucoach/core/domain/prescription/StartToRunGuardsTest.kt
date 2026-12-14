package com.meucoach.core.domain.prescription

import com.meucoach.core.domain.cycle.CycleOverviewCalculator
import com.meucoach.core.domain.cycle.CycleOverviewInput
import com.meucoach.core.domain.readiness.ReadinessComponent
import com.meucoach.core.domain.readiness.ReadinessResult
import com.meucoach.core.domain.replan.PlanReplanner
import com.meucoach.core.domain.replan.PlanUpgrade
import com.meucoach.core.domain.replan.PlanUpgradeResult
import com.meucoach.core.domain.replan.ReplanInput
import com.meucoach.core.domain.replan.ReplanResult
import com.meucoach.core.domain.replan.ReplanTrigger
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Experience
import com.meucoach.core.model.ReadinessLevel
import com.meucoach.core.model.Sex
import com.meucoach.core.model.WeeklyAvailability
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class StartToRunGuardsTest {
    private val monday = LocalDate.of(2026, 12, 14)
    private val profile = AthleteProfile(
        id = "athlete-start",
        birthDate = LocalDate.of(1990, 1, 1),
        sex = Sex.MALE,
        experience = Experience.BEGINNER,
        timezone = "America/Sao_Paulo",
        weeklyAvailability = WeeklyAvailability(
            mapOf(
                DayOfWeek.MONDAY to 30,
                DayOfWeek.WEDNESDAY to 30,
                DayOfWeek.FRIDAY to 30,
            ),
        ),
    )

    @Test
    fun `standard replanner never overwrites a Start week`() {
        val start = StartToRunWeekGenerator.generate(profile, week = 1, weekStart = monday, today = monday)

        val result = PlanReplanner().evaluate(input(current = start, startToRunWeek = null))

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
        assertThat((result as ReplanResult.NoChange).reason).contains("Começo")
    }

    @Test
    fun `opting in may replace the standard future with walk-run sessions`() {
        val standard = WeeklyPlanGenerator().generate(
            WeeklyPlanInput(
                profile = profile,
                readiness = readiness(),
                weekStart = monday,
                today = monday,
            ),
        )

        val result = PlanReplanner().evaluate(
            input(current = standard, startToRunWeek = 1, trigger = ReplanTrigger.USER_REQUEST),
        )

        assertThat(result).isInstanceOf(ReplanResult.Suggest::class.java)
        val candidate = (result as ReplanResult.Suggest).candidate
        assertThat(candidate.isStartToRun).isTrue()
        assertThat(candidate.sessions).allSatisfy { session ->
            assertThat(session.type).isEqualTo(WorkoutType.EASY)
            assertThat(session.qualityKind).isNull()
        }
    }

    @Test
    fun `automatic upgrade never crosses the Start boundary`() {
        val start = StartToRunWeekGenerator.generate(profile, week = 1, weekStart = monday, today = monday)
        val standard = WeeklyPlanGenerator().generate(
            WeeklyPlanInput(
                profile = profile,
                readiness = readiness(),
                weekStart = monday,
                today = monday,
            ),
        )

        val result = PlanUpgrade.upgrade(
            current = start,
            regenerated = standard,
            today = monday,
            targetVersion = WeeklyPlanGenerator.ENGINE_VERSION,
            experience = Experience.BEGINNER,
        )

        assertThat(result).isInstanceOf(PlanUpgradeResult.Skipped::class.java)
    }

    @Test
    fun `cycle overview exposes the Start week without a race or macro`() {
        val start = StartToRunWeekGenerator.generate(profile, week = 4, weekStart = monday, today = monday)

        val overview = CycleOverviewCalculator.calculate(
            CycleOverviewInput(
                today = monday,
                experience = Experience.BEGINNER,
                currentPlan = start,
                startToRunWeek = 4,
            ),
        )

        assertThat(overview.startToRunWeek).isEqualTo(4)
        assertThat(overview.race).isNull()
        assertThat(overview.milestones).isEmpty()
        assertThat(overview.weeks.first().volume).isEqualTo(com.meucoach.core.domain.cycle.CycleVolumeIntent.MAINTAIN)
        assertThat(overview.weeks.first().phase).isNull()
    }

    private fun input(
        current: WeeklyPlan,
        startToRunWeek: Int?,
        trigger: ReplanTrigger = ReplanTrigger.MISSED_SESSIONS,
    ) = ReplanInput(
        currentPlan = current,
        currentVersion = 1,
        trigger = trigger,
        profile = profile,
        readiness = readiness(),
        today = monday,
        startToRunWeek = startToRunWeek,
    )

    private fun readiness() = ReadinessResult(
        score = 80,
        level = ReadinessLevel.GREEN,
        confidence = DataConfidence.HIGH,
        components = mapOf(ReadinessComponent.SUBJECTIVE to 80),
        missing = ReadinessComponent.entries.toSet() - setOf(ReadinessComponent.SUBJECTIVE),
        flags = emptySet(),
    )
}
