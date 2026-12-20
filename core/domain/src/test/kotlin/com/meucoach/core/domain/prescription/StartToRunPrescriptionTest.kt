package com.meucoach.core.domain.prescription

import com.meucoach.core.domain.readiness.ReadinessComponent
import com.meucoach.core.domain.readiness.ReadinessResult
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Experience
import com.meucoach.core.model.HeatLevel
import com.meucoach.core.model.ReadinessLevel
import com.meucoach.core.model.Sex
import com.meucoach.core.model.WeatherHeat
import com.meucoach.core.model.WeeklyAvailability
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class StartToRunPrescriptionTest {
    private val engine = DailyPrescriptionEngine()
    private val monday = LocalDate.of(2026, 12, 14)

    @Test
    fun `self reported heat replaces running with walking and keeps the total time`() {
        val plan = startPlan()
        val session = plan.sessions.first()

        val prescription = engine.prescribe(
            input(
                planned = session,
                heat = HeatSignal.selfReport(HeatLevel.HOT),
                startToRunWeek = 1,
            ),
        )

        assertThat(prescription.title).isEqualTo("Começo · caminhada (calor)")
        assertThat(prescription.structure?.blocks?.map { it.kind }).containsOnly(BlockKind.WALK)
        assertThat(prescription.prescribedDurationMin).isEqualTo(session.durationMin)
        assertThat(prescription.targets.pace).isNull()
        assertThat(prescription.targets.heartRate).isNull()
        assertThat(prescription.targets.primary).isEqualTo(TargetKind.RPE)
        assertThat(prescription.appliedHeat?.source).isEqualTo(HeatSource.SELF_REPORT)
        assertThat(prescription.rationale).contains("Prefira sombra ou o início do dia e beba água")
    }

    @Test
    fun `forecast heat alone never replaces the walk-run session`() {
        val plan = startPlan()
        val session = plan.sessions.first()

        val prescription = engine.prescribe(
            input(
                planned = session,
                heat = HeatSignal.forecast(
                    level = WeatherHeat.HOT,
                    validAtEpochSec = 1_800_000_000,
                    fetchedAtEpochSec = 1_800_000_000,
                    temperatureC = 31.0,
                    dewPointC = 23.0,
                ),
                startToRunWeek = 1,
            ),
        )

        assertThat(prescription.title).isNotEqualTo("Começo · caminhada (calor)")
        assertThat(prescription.structure?.blocks?.map { it.kind }).contains(BlockKind.WORK)
    }

    @Test
    fun `no plan in the Start phase falls back to walk-run instead of continuous easy`() {
        val prescription = engine.prescribe(
            input(planned = null, heat = HeatSignal.NONE, startToRunWeek = 1),
        )

        assertThat(prescription.adjustment).isEqualTo(PrescriptionAdjustment.NO_PLAN)
        assertThat(prescription.prescribedType).isEqualTo(WorkoutType.EASY)
        assertThat(prescription.structure?.startToRunWeek).isEqualTo(1)
        assertThat(prescription.structure?.blocks?.map { it.kind }).contains(BlockKind.WORK)
        assertThat(prescription.targets.pace).isNull()
        assertThat(prescription.targets.heartRate).isNull()
    }

    @Test
    fun `no plan in the Start phase with self reported heat is walk only`() {
        val prescription = engine.prescribe(
            input(
                planned = null,
                heat = HeatSignal.selfReport(HeatLevel.HOT),
                startToRunWeek = 2,
            ),
        )

        assertThat(prescription.title).isEqualTo("Começo · caminhada (calor)")
        assertThat(prescription.structure?.blocks?.map { it.kind }).containsOnly(BlockKind.WALK)
        assertThat(prescription.rationale).contains(
            "Calor informado no check-in: hoje é caminhada",
            "Prefira sombra ou o início do dia e beba água",
        )
        assertThat(prescription.targets.pace).isNull()
        assertThat(prescription.targets.heartRate).isNull()
    }

    @Test
    fun `a reduced Start day drops repetitions instead of shrinking the run interval`() {
        val plan = startPlan()
        val session = plan.sessions.first()

        val prescription = engine.prescribe(
            input(
                planned = session,
                heat = HeatSignal.NONE,
                startToRunWeek = 1,
                readiness = amberReadiness(),
            ),
        )

        val work = requireNotNull(prescription.structure?.blocks?.firstOrNull { it.kind == BlockKind.WORK })
        assertThat(prescription.prescribedDurationMin).isLessThan(session.durationMin!!)
        assertThat(work.workSec).isEqualTo(60)
        assertThat(work.repetitions).isLessThan(6)
    }

    private fun startPlan(): WeeklyPlan = StartToRunWeekGenerator.generate(
        profile = profile(),
        week = 1,
        weekStart = monday,
        today = monday,
    )

    private fun input(
        planned: PlannedSession?,
        heat: HeatSignal,
        startToRunWeek: Int?,
        readiness: ReadinessResult = greenReadiness(),
    ) = DailyPrescriptionInput(
        date = monday,
        profile = profile(),
        readiness = readiness,
        heatSignal = heat,
        plannedSession = planned,
        plannedSessionId = planned?.let { "plan-${it.date}" },
        startToRunWeek = startToRunWeek,
    )

    private fun greenReadiness() = ReadinessResult(
        score = 80,
        level = ReadinessLevel.GREEN,
        confidence = DataConfidence.HIGH,
        components = mapOf(ReadinessComponent.SUBJECTIVE to 80),
        missing = ReadinessComponent.entries.toSet() - setOf(ReadinessComponent.SUBJECTIVE),
        flags = emptySet(),
    )

    private fun amberReadiness() = ReadinessResult(
        score = 55,
        level = ReadinessLevel.AMBER,
        confidence = DataConfidence.MEDIUM,
        components = mapOf(ReadinessComponent.SUBJECTIVE to 55),
        missing = ReadinessComponent.entries.toSet() - setOf(ReadinessComponent.SUBJECTIVE),
        flags = emptySet(),
    )

    private fun profile() = AthleteProfile(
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
}
