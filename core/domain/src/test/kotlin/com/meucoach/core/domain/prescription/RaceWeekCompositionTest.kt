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
 * T-26 / ADR 0088 — race-week composition (F-02):
 * - no LONG in any day of the race civil week nor inside the conservative cutoff
 *   (10 days 5K/10K, 14 days half/marathon);
 * - one micro-dose <=25 min as the last intense session, preferring the
 *   7..10 (5K/10K) or 10..14 (half/marathon) window with a named fallback;
 * - no activation in the final 48 h (D-2/D-1) and the eve is at most a 20 min
 *   plain EASY shakeout (rest when availability is below the executable floor);
 * - beginner taper strides (`EASY` <=25 min, no QUALITY) stay out of the final 48 h.
 */
class RaceWeekCompositionTest {
    private val generator = WeeklyPlanGenerator()
    private val raceWeekMonday = LocalDate.of(2026, 12, 14)
    private val raceSunday = LocalDate.of(2026, 12, 20)

    @Test
    fun `race week never schedules LONG`() {
        val fourDays = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.TUESDAY to 20,
            DayOfWeek.THURSDAY to 40,
            DayOfWeek.FRIDAY to 40,
        )
        listOf(
            RaceDistance.FIVE_K,
            RaceDistance.TEN_K,
            RaceDistance.HALF_MARATHON,
            RaceDistance.MARATHON,
        ).forEach { distance ->
            val plan = generate(
                weekStart = raceWeekMonday,
                race = RacePlan("race-1", distance, raceSunday),
                availability = fourDays,
            )

            assertThat(plan.sessions.none { it.type == WorkoutType.LONG })
                .describedAs("$distance race week has no LONG: ${plan.sessions.map { it.type }}")
                .isTrue()
            assertThat(plan.longRunMinutes).describedAs("$distance longRunMinutes").isNull()
            val qualities = plan.sessions.filter { it.type == WorkoutType.QUALITY }
            assertThat(qualities).describedAs("$distance at most one micro-dose").hasSizeLessThanOrEqualTo(1)
            assertThat(qualities.all { it.qualityKind == QualityKind.STRIDES_ONLY && (it.durationMin ?: 0) <= 25 })
                .describedAs("$distance only micro-dose quality")
                .isTrue()
            val friday = plan.sessions.firstOrNull { it.date == raceSunday.minusDays(2) }
            assertThat(
                friday == null ||
                    (
                        friday.type == WorkoutType.EASY &&
                            friday.structure == null &&
                            friday.qualityKind == null
                        ),
            )
                .describedAs("$distance D-2 becomes easy/rest, not another strong session: $friday")
                .isTrue()
        }
    }

    @Test
    fun `conservative cutoff never schedules LONG`() {
        val fiveKMonday = LocalDate.of(2026, 11, 2)
        val fiveK = generate(
            weekStart = fiveKMonday,
            race = RacePlan("race-1", RaceDistance.FIVE_K, fiveKMonday.plusDays(13)),
            availability = mapOf(DayOfWeek.THURSDAY to 40, DayOfWeek.FRIDAY to 40),
        )
        assertThat(fiveK.sessions.none { it.type == WorkoutType.LONG })
            .describedAs("5K cutoff (10 days) has no LONG: ${fiveK.sessions.map { it.type }}")
            .isTrue()

        val halfMonday = LocalDate.of(2026, 11, 2)
        val half = generate(
            weekStart = halfMonday,
            race = RacePlan("race-1", RaceDistance.HALF_MARATHON, halfMonday.plusDays(17)),
            availability = mapOf(DayOfWeek.THURSDAY to 40, DayOfWeek.FRIDAY to 40),
        )
        assertThat(half.sessions.none { it.type == WorkoutType.LONG })
            .describedAs("half cutoff (14 days) has no LONG: ${half.sessions.map { it.type }}")
            .isTrue()

        val marathonMonday = LocalDate.of(2026, 11, 2)
        val marathon = generate(
            weekStart = marathonMonday,
            race = RacePlan("race-1", RaceDistance.MARATHON, marathonMonday.plusDays(17)),
            availability = mapOf(DayOfWeek.THURSDAY to 40, DayOfWeek.FRIDAY to 40),
        )
        assertThat(marathon.sessions.none { it.type == WorkoutType.LONG })
            .describedAs("marathon cutoff (14 days) has no LONG: ${marathon.sessions.map { it.type }}")
            .isTrue()
    }

    @Test
    fun `last intense micro-dose prefers 7–10d window`() {
        val monday = LocalDate.of(2026, 12, 7)
        val raceDate = LocalDate.of(2026, 12, 20)
        val race = RacePlan("race-1", RaceDistance.FIVE_K, raceDate)
        val availability = mapOf(
            DayOfWeek.THURSDAY to 40, // D-10
            DayOfWeek.FRIDAY to 40, // D-9
            DayOfWeek.SATURDAY to 40, // D-8
            DayOfWeek.SUNDAY to 40, // D-7 (closest to the end of the window)
        )
        val plan = generate(
            weekStart = monday,
            race = race,
            availability = availability,
        )

        val micro = plan.sessions.single { it.type == WorkoutType.QUALITY }
        assertThat(micro.qualityKind).isEqualTo(QualityKind.STRIDES_ONLY)
        assertThat(micro.date)
            .describedAs("preferred 7–10 window, closest to its end")
            .isEqualTo(LocalDate.of(2026, 12, 13))
        assertThat(race.daysTo(micro.date)).isEqualTo(7)
    }

    @Test
    fun `last intense micro-dose prefers 10–14d window for long races`() {
        val monday = LocalDate.of(2026, 11, 2)
        val raceDate = LocalDate.of(2026, 11, 19)
        listOf(RaceDistance.HALF_MARATHON, RaceDistance.MARATHON).forEach { distance ->
            val race = RacePlan("race-1", distance, raceDate)
            val plan = generate(
                weekStart = monday,
                race = race,
                availability = mapOf(
                    DayOfWeek.THURSDAY to 40, // D-14
                    DayOfWeek.FRIDAY to 40, // D-13
                    DayOfWeek.SATURDAY to 40, // D-12
                    DayOfWeek.SUNDAY to 40, // D-11 (closest to the end of the available window)
                ),
            )

            val micro = plan.sessions.single { it.type == WorkoutType.QUALITY }
            assertThat(micro.qualityKind).describedAs("$distance").isEqualTo(QualityKind.STRIDES_ONLY)
            assertThat(micro.date)
                .describedAs("$distance preferred 10–14 window, closest to its end")
                .isEqualTo(LocalDate.of(2026, 11, 8))
            assertThat(race.daysTo(micro.date)).isEqualTo(11)
        }
    }

    @Test
    fun `micro-dose fallback names the preferred window`() {
        val plan = generate(
            weekStart = raceWeekMonday,
            race = RacePlan("race-1", RaceDistance.FIVE_K, raceSunday),
            availability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.THURSDAY to 40),
        )

        val micro = plan.sessions.single { it.type == WorkoutType.QUALITY }
        assertThat(micro.qualityKind).isEqualTo(QualityKind.STRIDES_ONLY)
        assertThat(micro.date.dayOfWeek).isEqualTo(DayOfWeek.THURSDAY)
        assertThat(micro.rationale)
            .contains("janela preferencial", "7–10")
            .doesNotContain("Semana de prova: dose pequena")
    }

    @Test
    fun `race eve keeps at most one easy shakeout of twenty minutes`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.TUESDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.THURSDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SATURDAY to 40,
        )
        val plan = generate(
            weekStart = raceWeekMonday,
            race = RacePlan("race-1", RaceDistance.FIVE_K, raceSunday),
            availability = availability,
        )

        val eveSessions = plan.sessions.filter { it.date == raceSunday.minusDays(1) }
        assertThat(eveSessions).hasSize(1)
        val eve = eveSessions.single()
        assertThat(eve.type).isEqualTo(WorkoutType.EASY)
        assertThat(eve.durationMin).isLessThanOrEqualTo(20)
        assertThat(eve.qualityKind).isNull()
        assertThat(eve.structure).isNull()
        assertThat(eve.planDecision).isNull()
        assertThat(eve.targets.pace).isNull()
        assertThat(eve.targets.heartRate).isNull()
        assertThat(eve.rationale).contains("Véspera da prova")
        assertThat(plan.sessions.none { it.date == raceSunday }).isTrue()
        assertThat(plan.sessions.none { it.type == WorkoutType.QUALITY && it.date == eve.date }).isTrue()
    }

    @Test
    fun `race eve rests when availability is below the executable minimum`() {
        val plan = generate(
            weekStart = raceWeekMonday,
            race = RacePlan("race-1", RaceDistance.FIVE_K, raceSunday),
            availability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.SATURDAY to 15),
        )

        assertThat(plan.sessions.none { it.date == raceSunday.minusDays(1) }).isTrue()
        assertThat(plan.rationale).contains("menos de 20 min")
    }

    @Test
    fun `no strong stimulus in the final forty eight hours`() {
        val availability = mapOf(
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SATURDAY to 40,
        )
        val plan = generate(
            weekStart = raceWeekMonday,
            race = RacePlan("race-1", RaceDistance.FIVE_K, raceSunday),
            availability = availability,
        )

        val dMinus2 = plan.sessions.firstOrNull { it.date == raceSunday.minusDays(2) }
        val dMinus1 = plan.sessions.firstOrNull { it.date == raceSunday.minusDays(1) }
        assertThat(plan.sessions.none { it.type == WorkoutType.QUALITY || it.type == WorkoutType.LONG }).isTrue()
        if (dMinus2 != null) {
            assertThat(dMinus2.type).isEqualTo(WorkoutType.EASY)
            assertThat(dMinus2.structure).isNull()
            assertThat(dMinus2.qualityKind).isNull()
        }
        if (dMinus1 != null) {
            assertThat(dMinus1.type).isEqualTo(WorkoutType.EASY)
            assertThat(dMinus1.durationMin).isLessThanOrEqualTo(20)
            assertThat(dMinus1.structure).isNull()
            assertThat(dMinus1.qualityKind).isNull()
        }
    }

    @Test
    fun `micro-dose never lands on the race day or after it`() {
        val raceWednesday = raceWeekMonday.plusDays(2)
        val availability = DayOfWeek.entries.associateWith { 40 }
        val plan = generate(
            weekStart = raceWeekMonday,
            race = RacePlan("race-1", RaceDistance.FIVE_K, raceWednesday),
            availability = availability,
        )

        assertThat(plan.sessions.none { it.type == WorkoutType.QUALITY }).isTrue()
        assertThat(plan.sessions.none { it.type == WorkoutType.LONG }).isTrue()
        assertThat(plan.sessions.none { it.date == raceWednesday }).isTrue()
        val postRace = plan.sessions.filter { it.date.isAfter(raceWednesday) }
        assertThat(postRace).isNotEmpty
        assertThat(postRace.all { it.type == WorkoutType.EASY && (it.durationMin ?: 0) <= 30 }).isTrue()
    }

    @Test
    fun `beginner taper strides never land in the final forty eight hours`() {
        val availability = mapOf(DayOfWeek.WEDNESDAY to 25)
        val raceFriday = raceWeekMonday.plusDays(4)
        val plan = generate(
            weekStart = raceWeekMonday,
            race = RacePlan("race-1", RaceDistance.FIVE_K, raceFriday),
            availability = availability,
            experience = Experience.BEGINNER,
        )

        assertThat(plan.sessions.none { it.title == "Acelerações curtas" }).isTrue()
        assertThat(plan.sessions.none { it.type == WorkoutType.QUALITY }).isTrue()
        assertThat(plan.rationale).contains("sem acelerações", "nenhum treino forte foi inventado")
    }

    private fun generate(
        weekStart: LocalDate,
        race: RacePlan,
        availability: Map<DayOfWeek, Int>,
        experience: Experience = Experience.INTERMEDIATE,
    ): WeeklyPlan = generator.generate(
        WeeklyPlanInput(
            profile = AthleteProfile(
                id = "athlete-1",
                birthDate = LocalDate.of(1988, 1, 1),
                sex = Sex.MALE,
                restingHeartRate = 58,
                maxHeartRateObserved = 187,
                lactateThresholdHeartRate = 180,
                thresholdPace = Pace.fromSecondsPerKm(360),
                experience = experience,
                timezone = "America/Sao_Paulo",
                weeklyAvailability = WeeklyAvailability(availability),
            ),
            readiness = ReadinessResult(
                score = 80,
                level = ReadinessLevel.GREEN,
                confidence = DataConfidence.HIGH,
                components = mapOf(ReadinessComponent.SUBJECTIVE to 80),
                missing = emptySet(),
                flags = emptySet(),
            ),
            weekStart = weekStart,
            today = weekStart,
            race = race,
        ),
    )
}
