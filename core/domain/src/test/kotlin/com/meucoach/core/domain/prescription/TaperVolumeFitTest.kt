package com.meucoach.core.domain.prescription

import com.meucoach.core.domain.readiness.ReadinessComponent
import com.meucoach.core.domain.readiness.ReadinessResult
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Experience
import com.meucoach.core.model.Pace
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.ReadinessLevel
import com.meucoach.core.model.Sex
import com.meucoach.core.model.WeeklyAvailability
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * F-01 (T-25): when the per-session floors exceed the taper target, optional
 * easy-volume days are discarded so the race week does not end up longer than
 * the previous taper week. The synthetic fixture mirrors the audited case:
 * four race-week slots between 20 and 60 min, three eligible pre-taper weeks
 * (98/127/100 -> average 108) and the previous taper week at 55 min.
 */
class TaperVolumeFitTest {
    private val generator = WeeklyPlanGenerator()
    private val raceDate = LocalDate.of(2026, 12, 20)
    private val race = RacePlan("race-1", RaceDistance.FIVE_K, raceDate)
    private val references = listOf(
        reference(LocalDate.of(2026, 11, 2), 98),
        reference(LocalDate.of(2026, 11, 9), 127),
        reference(LocalDate.of(2026, 11, 23), 100),
    )

    @Test
    fun `race week volume is below taper week`() {
        val taperWeek = generate(
            weekStart = LocalDate.of(2026, 12, 7),
            availability = mapOf(
                DayOfWeek.THURSDAY to 40,
                DayOfWeek.SATURDAY to 40,
            ),
        )
        val raceWeek = generate(
            weekStart = LocalDate.of(2026, 12, 14),
            availability = mapOf(
                DayOfWeek.MONDAY to 30,
                DayOfWeek.TUESDAY to 20,
                DayOfWeek.THURSDAY to 40,
                DayOfWeek.SATURDAY to 60,
            ),
        )

        assertThat(taperWeek.weeklyMinutes).isEqualTo(55)
        assertThat(raceWeek.weeklyMinutes)
            .withFailMessage(
                "race week ${raceWeek.weeklyMinutes} min should be below taper week " +
                    "${taperWeek.weeklyMinutes} min: ${raceWeek.rationale}",
            )
            .isLessThan(taperWeek.weeklyMinutes)
        assertThat(raceWeek.rationale)
            .contains("Alvo desta semana: 49 min")
            .doesNotContain("Semana mínima")
    }

    @Test
    fun `taper minimal copy names the stimulus floor when only stimulus exceeds target`() {
        val tinyHistory = listOf(
            reference(LocalDate.of(2026, 11, 2), 30),
            reference(LocalDate.of(2026, 11, 9), 30),
            reference(LocalDate.of(2026, 11, 23), 30),
        )
        val plan = generate(
            weekStart = LocalDate.of(2026, 12, 14),
            availability = mapOf(
                DayOfWeek.MONDAY to 20,
                DayOfWeek.SATURDAY to 30,
            ),
            references = tinyHistory,
        )

        assertThat(plan.weeklyMinutes).isEqualTo(25)
        assertThat(plan.sessions).hasSize(1)
        assertThat(plan.sessions.single().type).isEqualTo(WorkoutType.QUALITY)
        assertThat(plan.sessions.single().durationMin).isEqualTo(25)
        assertThat(plan.rationale).contains(
            "Alvo desta semana: 14 min",
            "Semana mínima",
            "piso mínimo executável soma 25 min",
            "estímulo obrigatório foi mantido",
        )
    }

    private fun generate(
        weekStart: LocalDate,
        availability: Map<DayOfWeek, Int>,
        references: List<VolumeReference> = this.references,
    ): WeeklyPlan = generator.generate(
        WeeklyPlanInput(
            profile = profile(availability),
            readiness = readiness(),
            weekStart = weekStart,
            today = weekStart,
            volumeReferences = references,
            race = race,
        ),
    )

    private fun reference(weekStart: LocalDate, strongMinutes: Int) = VolumeReference(
        weekStart = weekStart,
        plannedMinutes = strongMinutes,
        executedMinutes = strongMinutes,
        strongMinutes = strongMinutes,
        strongSessions = 4,
        plannedSessions = 4,
        createdOn = weekStart,
        specialWeek = false,
    )

    private fun readiness() = ReadinessResult(
        score = 80,
        level = ReadinessLevel.GREEN,
        confidence = DataConfidence.HIGH,
        components = mapOf(ReadinessComponent.SUBJECTIVE to 80),
        missing = emptySet(),
        flags = emptySet(),
    )

    private fun profile(availability: Map<DayOfWeek, Int>) = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        restingHeartRate = 58,
        maxHeartRateObserved = 187,
        lactateThresholdHeartRate = 180,
        thresholdPace = Pace.fromSecondsPerKm(360),
        experience = Experience.INTERMEDIATE,
        timezone = "America/Sao_Paulo",
        weeklyAvailability = WeeklyAvailability(availability),
    )
}
