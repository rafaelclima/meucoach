package com.meucoach.core.domain.prescription

import com.meucoach.core.domain.load.LoadCoverage
import com.meucoach.core.domain.load.LoadSnapshot
import com.meucoach.core.domain.readiness.ReadinessComponent
import com.meucoach.core.domain.readiness.ReadinessFlag
import com.meucoach.core.domain.readiness.ReadinessResult
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Experience
import com.meucoach.core.model.Pace
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.ReadinessLevel
import com.meucoach.core.model.Sex
import com.meucoach.core.model.WeeklyAvailability
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.bind
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.double
import io.kotest.property.arbitrary.enum
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.orNull
import io.kotest.property.arbitrary.set
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Property-based invariants of the weekly generator (SPORTS_SCIENCE §11.3,
 * T-19): for every generated valid input the plan stays inside the week,
 * weekly aggregates match the sessions, and no dose mixes treadmill regimes.
 * Seed is fixed so any failure reproduces bit-for-bit in CI.
 */
class WeeklyPlanGeneratorPropertyTest {
    private val generator = WeeklyPlanGenerator()
    private val monday: LocalDate = LocalDate.of(2026, 11, 9)

    @Test
    fun `generated plans respect week bounds and aggregate invariants`() {
        runBlocking {
            checkAll(PropTestConfig(seed = SEED, iterations = ITERATIONS), inputArb) { input ->
                val plan = generator.generate(input)

                assertThat(plan.weekStart).isEqualTo(monday)
                assertThat(plan.sessions.map { it.date }).isSortedAccordingTo(compareBy { it })
                assertThat(plan.sessions.map { it.date }).allSatisfy { date ->
                    assertThat(date).isBetween(monday, monday.plusDays(6))
                }
                assertThat(plan.weeklyMinutes).isEqualTo(plan.sessions.sumOf { it.durationMin ?: 0 })
                assertThat(plan.qualityCount).isEqualTo(plan.sessions.count { it.type == WorkoutType.QUALITY })
                assertThat(plan.longRunMinutes)
                    .isEqualTo(plan.sessions.firstOrNull { it.type == WorkoutType.LONG }?.durationMin)
                assertThat(plan.ruleIds).contains("R-PLAN-02")

                val availability = input.profile.weeklyAvailability.minutesByDay
                plan.sessions.filter { it.type != WorkoutType.REST }.forEach { session ->
                    assertThat(session.date.dayOfWeek)
                        .describedAs("training day must be an available day: $session")
                        .isIn(availability.keys)
                    assertThat(session.durationMin).isNotNull()
                    assertThat(session.durationMin).isGreaterThan(0)
                    assertThat(session.durationMin)
                        .describedAs("duration must fit the day availability: $session")
                        .isLessThanOrEqualTo(availability.getValue(session.date.dayOfWeek))
                }
                plan.sessions.forEach { session ->
                    val pace = session.targets.pace
                    if (pace != null) {
                        assertThat(pace.fast.secondsPerKm).isPositive()
                        assertThat(pace.slow.secondsPerKm).isPositive()
                    }
                    val hasSpeed = session.rationale.contains("km/h com inclinação de 1%")
                    val hasInclineRange = session.rationale.contains("inclinação de 5% a 10%")
                    assertThat(hasSpeed && hasInclineRange)
                        .describedAs("treadmill regimes must never mix: ${session.rationale}")
                        .isFalse()
                }
            }
        }
    }

    @Test
    fun `generation is deterministic for the same input`() {
        runBlocking {
            checkAll(PropTestConfig(seed = SEED + 1, iterations = 100), inputArb) { input ->
                assertThat(generator.generate(input)).isEqualTo(generator.generate(input))
            }
        }
    }

    private val availabilityArb = arbitrary {
        val days = Arb.set(Arb.enum<DayOfWeek>(), 1..7).bind()
        WeeklyAvailability(days.associateWith { Arb.int(20..180).bind() })
    }

    private val profileArb = Arb.bind(
        Arb.enum<Experience>(),
        availabilityArb,
        Arb.boolean(),
        Arb.int(45..70),
        Arb.int(170..200),
        Arb.int(300..480).orNull(),
        Arb.int(140..180).orNull(),
    ) { experience, availability, treadmillAccess, resting, maxHr, thresholdSec, lthr ->
        AthleteProfile(
            id = "athlete-1",
            birthDate = LocalDate.of(1988, 1, 1),
            sex = Sex.MALE,
            restingHeartRate = resting,
            maxHeartRateObserved = maxHr,
            lactateThresholdHeartRate = lthr?.takeIf { it in 100..230 },
            thresholdPace = thresholdSec?.let(Pace::fromSecondsPerKm),
            experience = experience,
            timezone = "America/Sao_Paulo",
            weeklyAvailability = availability,
            treadmillAccess = treadmillAccess,
        )
    }

    private val readinessArb = Arb.bind(
        Arb.enum<ReadinessLevel>(),
        Arb.boolean(),
    ) { level, illness ->
        ReadinessResult(
            score = when (level) {
                ReadinessLevel.GREEN -> 80
                ReadinessLevel.AMBER -> 55
                ReadinessLevel.RED -> 20
            },
            level = level,
            confidence = DataConfidence.HIGH,
            components = mapOf(ReadinessComponent.SUBJECTIVE to 80),
            missing = emptySet(),
            flags = if (illness) setOf(ReadinessFlag.ILLNESS_OR_INJURY) else emptySet(),
        )
    }

    private val loadArb = Arb.bind(
        Arb.double(0.5..2.0).orNull(),
        Arb.double(0.5..2.5).orNull(),
        Arb.int(0..28),
    ) { acwr, monotony, daysWithLoad ->
        LoadSnapshot(
            daily = emptyList(),
            ctlSeries = emptyList(),
            atlSeries = emptyList(),
            ctl = 0.0,
            atl = 0.0,
            tsb = 0.0,
            acuteAverage7d = 0.0,
            chronicAverage28d = 0.0,
            acwr = acwr,
            monotony = monotony,
            missingDays = 28 - daysWithLoad,
            coverage = LoadCoverage(
                daysInWindow = 28,
                daysWithLoad = daysWithLoad,
                daysWithoutActivity = 0,
                daysWithoutData = 28 - daysWithLoad,
                lastActivityAt = if (daysWithLoad > 0) java.time.Instant.parse("2026-11-08T10:00:00Z") else null,
                sourceFresh = true,
            ),
        )
    }

    private val distanceArb = arbitrary { RaceDistance.PRESETS[Arb.int(0..3).bind()] }

    private val raceArb = Arb.bind(
        distanceArb,
        Arb.int(14..200),
    ) { distance, daysAhead -> RacePlan("race-1", distance, monday.plusDays(daysAhead.toLong())) }
        .orNull()

    private val inputArb = Arb.bind(profileArb, readinessArb, loadArb.orNull(), raceArb) {
            profile,
            readiness,
            load,
            race,
        ->
        WeeklyPlanInput(
            profile = profile,
            readiness = readiness,
            load = load,
            weekStart = monday,
            today = monday,
            race = race,
        )
    }

    private companion object {
        const val SEED = 20261218L
        const val ITERATIONS = 250
    }
}
