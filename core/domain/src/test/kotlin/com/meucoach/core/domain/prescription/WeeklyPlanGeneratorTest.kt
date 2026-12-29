package com.meucoach.core.domain.prescription

import com.meucoach.core.domain.load.LoadCoverage
import com.meucoach.core.domain.load.LoadSnapshot
import com.meucoach.core.domain.readiness.ReadinessComponent
import com.meucoach.core.domain.readiness.ReadinessFlag
import com.meucoach.core.domain.readiness.ReadinessResult
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Experience
import com.meucoach.core.model.Pace
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.ReadinessLevel
import com.meucoach.core.model.SessionDayPreferences
import com.meucoach.core.model.Sex
import com.meucoach.core.model.WeeklyAvailability
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class WeeklyPlanGeneratorTest {
    private val generator = WeeklyPlanGenerator()
    private val monday = LocalDate.of(2026, 11, 2)

    @Test
    fun `generated plan carries the engine version`() {
        val plan = generator.generate(
            input(
                profile = profile(experience = Experience.INTERMEDIATE),
                readiness = readiness(ReadinessLevel.GREEN),
            ),
        )

        assertThat(plan.engineVersion).isEqualTo(WeeklyPlanGenerator.ENGINE_VERSION)
    }

    @Test
    fun `weekly engine version is weekly-plan-v22`() {
        // ADR 0087: the Start-path generator joins the same persisted engine
        // version so the standard upgrade path can detect stale weeks.
        // ADR 0090/T-37: the initial-dose ceiling for NO_HISTORY joins v18.
        // ADR 0090/T-38: the post-Start bridge joins v19.
        // ADR 0103: the imported-history volume seed (R-PLAN-17) joins v21.
        assertThat(WeeklyPlanGenerator.ENGINE_VERSION).isEqualTo("weekly-plan-v22")
    }

    @Test
    fun `dataIncomplete adds an explicit note with R-DATA-01`() {
        val plan = generator.generate(
            input(
                profile = profile(experience = Experience.INTERMEDIATE),
                readiness = readiness(ReadinessLevel.GREEN),
                dataIncomplete = true,
            ),
        )

        assertThat(plan.rationale).contains("sincronização")
        assertThat(plan.rationale).contains("reavaliado")
        assertThat(plan.ruleIds).contains("R-DATA-01")
        assertThat(plan.evidenceIds).contains("EV-IMPELLIZZERI-2020")
    }

    @Test
    fun `builds a conservative beginner week`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.BEGINNER,
                    availability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 40, DayOfWeek.SATURDAY to 90),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
            ),
        )

        assertThat(plan.weekStart).isEqualTo(monday)
        assertThat(plan.sessions).hasSize(3)
        assertThat(plan.qualityCount).isZero()
        assertThat(plan.sessions.map { it.type })
            .containsExactly(WorkoutType.EASY, WorkoutType.EASY, WorkoutType.LONG)
        // Segunda é strides (EASY, 25 min): 25 + 40 + longão de 45 (piso do ADR 0045).
        assertThat(plan.sessions.first { it.date == monday }.title).isEqualTo("Acelerações curtas")
        assertThat(plan.longRunMinutes).isEqualTo(45)
        assertThat(plan.weeklyMinutes).isEqualTo(110)
        assertThat(plan.rationale).contains("iniciante")
        assertThat(plan.confidence).isEqualTo(DataConfidence.LOW)
    }

    @Test
    fun `beginner without history four sixty days lands on the initial ceiling`() {
        // ADR 0090/T-37 (P0-1): NO_HISTORY no longer delivers the availability
        // ceiling (160 min); the initial ceiling is 110 min, fitted through
        // the executable floors (strides/structure 25, easy 20, long 45).
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.BEGINNER,
                    availability = mapOf(
                        DayOfWeek.MONDAY to 60,
                        DayOfWeek.WEDNESDAY to 60,
                        DayOfWeek.FRIDAY to 60,
                        DayOfWeek.SATURDAY to 60,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
            ),
        )

        assertThat(plan.sessions).hasSize(4)
        assertThat(plan.sessions.map { it.durationMin }).containsExactly(25, 20, 20, 45)
        assertThat(plan.weeklyMinutes).isEqualTo(110)
        assertThat(plan.longRunMinutes).isEqualTo(45)
        val strides = plan.sessions.first { it.title == "Acelerações curtas" }
        assertThat(strides.durationMin).isEqualTo(25)
        assertThat(strides.structure).isNotNull()
        assertThat(plan.confidence).isEqualTo(DataConfidence.LOW)
        assertThat(plan.ruleIds).contains("R-PLAN-15")
        assertThat(plan.evidenceIds)
            .contains("EV-ACSM-2018", "EV-INJURY-2015", "EV-RELPH-2023")
        assertThat(plan.rationale).contains("110 min", "teto inicial")
    }

    @Test
    fun `beginner without history six sixty days is a declared minimal week`() {
        // The floors (45 + 25 + 4×20) exceed the 110 ceiling: the week stays
        // at 150 min as a declared minimum week, never at the 250 ceiling and
        // never dropping a day silently (ADR 0090 §2.2).
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.BEGINNER,
                    availability = mapOf(
                        DayOfWeek.MONDAY to 60,
                        DayOfWeek.TUESDAY to 60,
                        DayOfWeek.WEDNESDAY to 60,
                        DayOfWeek.THURSDAY to 60,
                        DayOfWeek.FRIDAY to 60,
                        DayOfWeek.SATURDAY to 60,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
            ),
        )

        assertThat(plan.sessions).hasSize(6)
        assertThat(plan.sessions.map { it.durationMin }).containsExactly(25, 20, 20, 20, 20, 45)
        assertThat(plan.weeklyMinutes).isEqualTo(150)
        assertThat(plan.rationale).contains(
            "Semana mínima",
            "teto inicial de 110 min",
            "pisos executáveis somam 150 min",
        )
        assertThat(plan.ruleIds).contains("R-PLAN-15")
        assertThat(plan.confidence).isEqualTo(DataConfidence.LOW)
    }

    @Test
    fun `initial ceilings for intermediate and advanced without history`() {
        val fourDays = mapOf(
            DayOfWeek.MONDAY to 60,
            DayOfWeek.WEDNESDAY to 60,
            DayOfWeek.FRIDAY to 60,
            DayOfWeek.SATURDAY to 60,
        )
        val sixDays = fourDays.keys.plus(listOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY))
            .associateWith { 60 }

        val intermediateFour = generator.generate(
            input(
                profile = profile(experience = Experience.INTERMEDIATE, availability = fourDays),
                readiness = readiness(ReadinessLevel.GREEN),
            ),
        )
        val intermediateSix = generator.generate(
            input(
                profile = profile(experience = Experience.INTERMEDIATE, availability = sixDays),
                readiness = readiness(ReadinessLevel.GREEN),
            ),
        )
        val advancedFour = generator.generate(
            input(
                profile = profile(experience = Experience.ADVANCED, availability = fourDays),
                readiness = readiness(ReadinessLevel.GREEN),
            ),
        )
        val advancedSix = generator.generate(
            input(
                profile = profile(experience = Experience.ADVANCED, availability = sixDays),
                readiness = readiness(ReadinessLevel.GREEN),
            ),
        )

        assertThat(intermediateFour.weeklyMinutes).isLessThanOrEqualTo(160)
        assertThat(intermediateSix.weeklyMinutes).isLessThanOrEqualTo(160)
        assertThat(advancedFour.weeklyMinutes).isLessThanOrEqualTo(200)
        assertThat(advancedSix.weeklyMinutes).isLessThanOrEqualTo(200)
        assertThat(intermediateSix.sessions).hasSize(6)
        assertThat(advancedSix.sessions).hasSize(6)
    }

    @Test
    fun `availability stays a hard ceiling under the initial dose`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 60,
            DayOfWeek.TUESDAY to 60,
            DayOfWeek.WEDNESDAY to 60,
            DayOfWeek.SATURDAY to 30,
        )
        val plan = generator.generate(
            input(
                profile = profile(experience = Experience.BEGINNER, availability = availability),
                readiness = readiness(ReadinessLevel.GREEN),
            ),
        )

        assertThat(plan.weeklyMinutes).isEqualTo(110)
        plan.sessions.forEach { session ->
            assertThat(session.durationMin)
                .describedAs("session on ${session.date.dayOfWeek}")
                .isLessThanOrEqualTo(availability.getValue(session.date.dayOfWeek))
        }
    }

    @Test
    fun `initial dose does not change with body measures`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 60,
            DayOfWeek.WEDNESDAY to 60,
            DayOfWeek.FRIDAY to 60,
            DayOfWeek.SATURDAY to 60,
        )
        val without = generator.generate(
            input(
                profile = profile(experience = Experience.BEGINNER, availability = availability),
                readiness = readiness(ReadinessLevel.GREEN),
            ),
        )
        val withBody = generator.generate(
            input(
                profile = profile(experience = Experience.BEGINNER, availability = availability)
                    .copy(heightCm = 174.0, weightKg = 97.0),
                readiness = readiness(ReadinessLevel.GREEN),
            ),
        )

        assertThat(withBody).isEqualTo(without)
    }

    @Test
    fun `initial dose yields to a taper week without history`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.BEGINNER,
                    availability = mapOf(
                        DayOfWeek.MONDAY to 60,
                        DayOfWeek.WEDNESDAY to 60,
                        DayOfWeek.FRIDAY to 60,
                        DayOfWeek.SATURDAY to 60,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                race = RacePlan("race-1", RaceDistance.FIVE_K, monday.plusDays(3)),
            ),
        )

        assertThat(plan.ruleIds).doesNotContain("R-PLAN-15")
    }

    @Test
    fun `initial dose does not cap a week with demonstrated history`() {
        val previous = volumeWeek(monday.minusWeeks(1), List(4) { 50 })
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.BEGINNER,
                    availability = mapOf(
                        DayOfWeek.MONDAY to 60,
                        DayOfWeek.WEDNESDAY to 60,
                        DayOfWeek.FRIDAY to 60,
                        DayOfWeek.SATURDAY to 60,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                previousWeek = previous,
                recentWeeks = listOf(previous),
            ),
        )

        // History rules: the maintained/grown base above the 110 ceiling
        // stands (long-run honesty still caps the delivered week at 160),
        // and the progression rule is cited instead of the initial dose.
        assertThat(plan.weeklyMinutes).isGreaterThan(110)
        assertThat(plan.ruleIds).contains("R-PLAN-01")
        assertThat(plan.ruleIds).doesNotContain("R-PLAN-15")
        assertThat(plan.rationale).contains("você fez 200 min")
    }

    @Test
    fun `imported history seeds the first week above the initial ceiling`() {
        // ADR 0103 (fatia 1): eligible imported weeks replace NO_HISTORY on the
        // first plan — maintained at the demonstrated volume, never grown,
        // confidence LOW, cited by R-PLAN-17 instead of the initial dose.
        val sixDays = mapOf(
            DayOfWeek.MONDAY to 60,
            DayOfWeek.TUESDAY to 60,
            DayOfWeek.WEDNESDAY to 60,
            DayOfWeek.THURSDAY to 60,
            DayOfWeek.FRIDAY to 60,
            DayOfWeek.SATURDAY to 60,
        )
        val plan = generator.generate(
            input(
                profile = profile(experience = Experience.ADVANCED, availability = sixDays),
                readiness = readiness(ReadinessLevel.GREEN),
                volumeReferences = listOf(
                    importedVolumeReference(monday.minusWeeks(1), strongMinutes = 300, strongSessions = 4),
                    importedVolumeReference(monday.minusWeeks(2), strongMinutes = 290, strongSessions = 3),
                ),
            ),
        )

        assertThat(plan.weeklyMinutes).isGreaterThan(200)
        assertThat(plan.ruleIds).contains("R-PLAN-17")
        assertThat(plan.ruleIds).doesNotContain("R-PLAN-15", "R-PLAN-01")
        assertThat(plan.confidence).isEqualTo(DataConfidence.LOW)
        assertThat(plan.rationale).contains("histórico importado", "300 min")
    }

    @Test
    fun `imported history seeds a beginner volume without quality`() {
        // ADR 0103 §2.1.8: the seed governs demonstrated minutes for every
        // declared level, but a beginner still never receives QUALITY.
        val availability = mapOf(
            DayOfWeek.MONDAY to 60,
            DayOfWeek.WEDNESDAY to 60,
            DayOfWeek.FRIDAY to 60,
            DayOfWeek.SATURDAY to 60,
        )
        val plan = generator.generate(
            input(
                profile = profile(experience = Experience.BEGINNER, availability = availability),
                readiness = readiness(ReadinessLevel.GREEN),
                volumeReferences = listOf(
                    importedVolumeReference(monday.minusWeeks(1), strongMinutes = 180, strongSessions = 3),
                    importedVolumeReference(monday.minusWeeks(2), strongMinutes = 170, strongSessions = 3),
                ),
            ),
        )

        assertThat(plan.weeklyMinutes).isGreaterThan(110)
        assertThat(plan.weeklyMinutes).isLessThanOrEqualTo(180)
        assertThat(plan.qualityCount).isZero()
        assertThat(plan.sessions.map { it.type }).doesNotContain(WorkoutType.QUALITY)
        assertThat(plan.ruleIds).contains("R-PLAN-17")
        assertThat(plan.ruleIds).doesNotContain("R-PLAN-15")
    }

    // ADR 0103 fatia 3: session caps scale only for ADVANCED athletes whose
    // demonstrated base reaches 300 min/week. The quality dose of work does
    // not grow — extra minutes are declared easy filler in the session copy.

    @Test
    fun `advanced with a demonstrated base of three hundred gets raised session caps`() {
        val previous = volumeWeek(monday.minusWeeks(1), List(4) { 125 })
        val plan = generator.generate(
            input(
                profile = profile(experience = Experience.ADVANCED, availability = sixDaysOf90()),
                readiness = readiness(ReadinessLevel.GREEN),
                race = RacePlan("race-1", RaceDistance.FIVE_K, monday.plusDays(28)),
                previousWeek = previous,
                recentWeeks = listOf(previous),
                volumeReferences = listOf(plannedVolumeReference(monday.minusWeeks(1), strongMinutes = 500)),
            ),
        )

        val quality = plan.sessions.single { it.type == WorkoutType.QUALITY }
        assertThat(quality.durationMin).isEqualTo(60)
        assertThat(quality.structure?.steps().orEmpty().joinToString(" "))
            .contains("min restantes em ritmo leve")
        assertThat(plan.sessions.filter { it.type == WorkoutType.EASY }.mapNotNull { it.durationMin }.max())
            .isEqualTo(75)
        assertThat(plan.longRunMinutes).isLessThanOrEqualTo(210)
    }

    @Test
    fun `advanced below the demonstrated base keeps the standard caps`() {
        val previous = volumeWeek(monday.minusWeeks(1), listOf(74, 75, 75, 75))
        val plan = generator.generate(
            input(
                profile = profile(experience = Experience.ADVANCED, availability = sixDaysOf90()),
                readiness = readiness(ReadinessLevel.GREEN),
                race = RacePlan("race-1", RaceDistance.FIVE_K, monday.plusDays(28)),
                previousWeek = previous,
                recentWeeks = listOf(previous),
                volumeReferences = listOf(plannedVolumeReference(monday.minusWeeks(1), strongMinutes = 299)),
            ),
        )

        assertThat(plan.sessions.filter { it.type == WorkoutType.QUALITY }.mapNotNull { it.durationMin }.max())
            .isLessThanOrEqualTo(45)
        assertThat(plan.sessions.filter { it.type == WorkoutType.EASY }.mapNotNull { it.durationMin }.max())
            .isLessThanOrEqualTo(60)
    }

    @Test
    fun `raised caps do not apply to intermediate athletes`() {
        val previous = volumeWeek(monday.minusWeeks(1), List(4) { 125 })
        val plan = generator.generate(
            input(
                profile = profile(experience = Experience.INTERMEDIATE, availability = sixDaysOf90()),
                readiness = readiness(ReadinessLevel.GREEN),
                race = RacePlan("race-1", RaceDistance.FIVE_K, monday.plusDays(28)),
                previousWeek = previous,
                recentWeeks = listOf(previous),
                volumeReferences = listOf(plannedVolumeReference(monday.minusWeeks(1), strongMinutes = 500)),
            ),
        )

        assertThat(plan.sessions.filter { it.type == WorkoutType.QUALITY }.mapNotNull { it.durationMin }.max())
            .isEqualTo(45)
        assertThat(plan.sessions.filter { it.type == WorkoutType.EASY }.mapNotNull { it.durationMin }.max())
            .isEqualTo(60)
    }

    private fun sixDaysOf90() = mapOf(
        DayOfWeek.MONDAY to 90,
        DayOfWeek.TUESDAY to 90,
        DayOfWeek.WEDNESDAY to 90,
        DayOfWeek.THURSDAY to 90,
        DayOfWeek.FRIDAY to 90,
        DayOfWeek.SATURDAY to 90,
    )

    private fun plannedVolumeReference(weekStart: LocalDate, strongMinutes: Int) = VolumeReference(
        weekStart = weekStart,
        plannedMinutes = strongMinutes,
        executedMinutes = strongMinutes,
        strongMinutes = strongMinutes,
        strongSessions = 4,
        plannedSessions = 4,
        createdOn = weekStart,
        specialWeek = false,
    )

    @Test
    fun `post-start bridge sequences the long run thirty to forty-five over four weeks`() {
        // ADR 0090/T-38: a manual-only graduate (no usable strong reference)
        // enters the bridge at 30 min and grows +5 min/week; the T-37 initial
        // ceiling (110) still caps the week inside the 4x60 agenda.
        val availability = mapOf(
            DayOfWeek.MONDAY to 60,
            DayOfWeek.WEDNESDAY to 60,
            DayOfWeek.FRIDAY to 60,
            DayOfWeek.SATURDAY to 60,
        )
        val longs = (0..3).map { offset ->
            val weekStart = monday.plusWeeks(offset.toLong())
            val plan = generator.generate(
                input(
                    profile = profile(experience = Experience.BEGINNER, availability = availability),
                    readiness = readiness(ReadinessLevel.GREEN),
                    weekStart = weekStart,
                    today = weekStart,
                    volumeReferences = emptyList(),
                    graduatedOn = monday,
                ),
            )
            assertThat(plan.weeklyMinutes).describedAs("week ${offset + 1}").isLessThanOrEqualTo(110)
            assertThat(plan.rationale).contains("ponte")
            assertThat(plan.ruleIds).contains("R-PLAN-03", "R-PLAN-15")
            assertThat(plan.ruleIds).doesNotContain("R-PLAN-14")
            plan.longRunMinutes
        }

        assertThat(longs).containsExactly(30, 35, 40, 45)
    }

    @Test
    fun `midweek graduation keeps the twenty-five minute base for the remaining days`() {
        // Graduation on Wednesday: the civil week of the graduation uses the
        // 25 min base until the Monday anchor; no jump to 45.
        val wednesday = monday.plusDays(2)
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.BEGINNER,
                    availability = mapOf(
                        DayOfWeek.MONDAY to 60,
                        DayOfWeek.WEDNESDAY to 60,
                        DayOfWeek.FRIDAY to 60,
                        DayOfWeek.SATURDAY to 60,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                today = wednesday,
                volumeReferences = emptyList(),
                graduatedOn = wednesday,
            ),
        )

        assertThat(plan.longRunMinutes).isEqualTo(25)
        val long = plan.sessions.first { it.type == WorkoutType.LONG }
        assertThat(long.title).isEqualTo("Corrida mais longa")
        assertThat(long.rationale).contains("25")
        assertThat(plan.rationale).contains("ponte")
    }

    @Test
    fun `legacy graduation without a date does not apply the bridge`() {
        // graduated=true with graduatedOn=null (pre-T-38 graduation) never
        // invents a date: the normal beginner floor and initial ceiling rule.
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.BEGINNER,
                    availability = mapOf(
                        DayOfWeek.MONDAY to 60,
                        DayOfWeek.WEDNESDAY to 60,
                        DayOfWeek.FRIDAY to 60,
                        DayOfWeek.SATURDAY to 60,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                volumeReferences = emptyList(),
                graduatedOn = null,
            ),
        )

        assertThat(plan.longRunMinutes).isEqualTo(45)
        assertThat(plan.weeklyMinutes).isEqualTo(110)
        assertThat(plan.rationale).doesNotContain("ponte")
    }

    @Test
    fun `smaller availability limits the bridge long run with honest copy`() {
        // Bridge week 2 targets 35 min, but the longest day only holds 30:
        // the long run stays at the agenda with honest copy naming the target.
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.BEGINNER,
                    availability = mapOf(
                        DayOfWeek.MONDAY to 30,
                        DayOfWeek.WEDNESDAY to 30,
                        DayOfWeek.FRIDAY to 30,
                        DayOfWeek.SATURDAY to 30,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                volumeReferences = emptyList(),
                graduatedOn = monday.minusWeeks(1),
            ),
        )

        assertThat(plan.longRunMinutes).isEqualTo(30)
        val long = plan.sessions.first { it.type == WorkoutType.LONG }
        assertThat(long.title).isEqualTo("Corrida mais longa")
        assertThat(long.rationale).contains("35", "agenda")
        assertThat(long.rationale).doesNotContain("45 min")
    }

    @Test
    fun `strong imported history follows the normal reference without the bridge`() {
        // With a usable strong reference the bridge must not cap the week:
        // the normal floor/ramp and the demonstrated base rule.
        val previous = volumeWeek(monday.minusWeeks(1), List(4) { 50 })
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.BEGINNER,
                    availability = mapOf(
                        DayOfWeek.MONDAY to 60,
                        DayOfWeek.WEDNESDAY to 60,
                        DayOfWeek.FRIDAY to 60,
                        DayOfWeek.SATURDAY to 60,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                previousWeek = previous,
                recentWeeks = listOf(previous),
                graduatedOn = monday,
            ),
        )

        assertThat(plan.longRunMinutes).isEqualTo(45)
        assertThat(plan.weeklyMinutes).isGreaterThan(110)
        assertThat(plan.rationale).doesNotContain("ponte")
        assertThat(plan.ruleIds).doesNotContain("R-PLAN-14")
    }

    @Test
    fun `after bridge week four the normal ten minute ramp returns`() {
        // Week 5 derives from the last normal long run (the planned bridge
        // long of 45 min) with the usual +10 ramp, never from the bridge cap.
        val previousStart = monday.plusWeeks(3)
        val previous = WeeklyPlan(
            weekStart = previousStart,
            sessions = listOf(
                PlannedSession(
                    date = previousStart,
                    type = WorkoutType.EASY,
                    title = "Fácil",
                    durationMin = 60,
                    rationale = "Base.",
                    ruleIds = listOf("R-ZONE-01"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                    status = SessionStatus.DONE,
                    completionEvidence = CompletionEvidence.ACTIVITY,
                    activityId = "prev-mon",
                ),
                PlannedSession(
                    date = previousStart.plusDays(2),
                    type = WorkoutType.EASY,
                    title = "Fácil",
                    durationMin = 60,
                    rationale = "Base.",
                    ruleIds = listOf("R-ZONE-01"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                    status = SessionStatus.DONE,
                    completionEvidence = CompletionEvidence.ACTIVITY,
                    activityId = "prev-wed",
                ),
                PlannedSession(
                    date = previousStart.plusDays(4),
                    type = WorkoutType.EASY,
                    title = "Fácil",
                    durationMin = 60,
                    rationale = "Base.",
                    ruleIds = listOf("R-ZONE-01"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                    status = SessionStatus.DONE,
                    completionEvidence = CompletionEvidence.ACTIVITY,
                    activityId = "prev-fri",
                ),
                PlannedSession(
                    date = previousStart.plusDays(5),
                    type = WorkoutType.LONG,
                    title = "Longão",
                    durationMin = 45,
                    rationale = "Ponte.",
                    ruleIds = listOf("R-PLAN-03"),
                    evidenceIds = listOf("EV-PFITZINGER-2008"),
                ),
            ),
            weeklyMinutes = 225,
            longRunMinutes = 45,
            qualityCount = 0,
            rationale = "Semana da ponte.",
            confidence = DataConfidence.LOW,
            ruleIds = listOf("R-PLAN-03", "R-PLAN-15"),
            evidenceIds = listOf("EV-SEILER-2010"),
            createdOn = previousStart,
        )
        val reference = VolumeReference(
            weekStart = previousStart,
            plannedMinutes = 225,
            executedMinutes = 180,
            strongMinutes = 180,
            strongSessions = 3,
            plannedSessions = 4,
            createdOn = previousStart,
            specialWeek = false,
        )
        val weekStart = monday.plusWeeks(4)
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.BEGINNER,
                    availability = mapOf(
                        DayOfWeek.MONDAY to 60,
                        DayOfWeek.WEDNESDAY to 60,
                        DayOfWeek.FRIDAY to 60,
                        DayOfWeek.SATURDAY to 60,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                weekStart = weekStart,
                today = weekStart,
                previousWeek = previous,
                recentWeeks = listOf(previous),
                volumeReferences = listOf(reference),
                graduatedOn = monday,
            ),
        )

        assertThat(plan.longRunMinutes).isGreaterThan(45)
        assertThat(plan.rationale).doesNotContain("ponte")
    }

    @Test
    fun `bridge plan does not change with body measures`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 60,
            DayOfWeek.WEDNESDAY to 60,
            DayOfWeek.FRIDAY to 60,
            DayOfWeek.SATURDAY to 60,
        )
        val without = generator.generate(
            input(
                profile = profile(experience = Experience.BEGINNER, availability = availability),
                readiness = readiness(ReadinessLevel.GREEN),
                volumeReferences = emptyList(),
                graduatedOn = monday,
            ),
        )
        val withBody = generator.generate(
            input(
                profile = profile(experience = Experience.BEGINNER, availability = availability)
                    .copy(heightCm = 174.0, weightKg = 97.0),
                readiness = readiness(ReadinessLevel.GREEN),
                volumeReferences = emptyList(),
                graduatedOn = monday,
            ),
        )

        assertThat(withBody).isEqualTo(without)
        assertThat(without.ruleIds).doesNotContain("R-PLAN-14")
    }

    @Test
    fun `keeps low confidence when recovery data is partial`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 40),
                ),
                readiness = readiness(
                    ReadinessLevel.GREEN,
                    confidence = DataConfidence.LOW,
                ),
            ),
        )

        assertThat(plan.confidence).isEqualTo(DataConfidence.LOW)
    }

    @Test
    fun `skips the long run when one was already done this week`() {
        val availability = mapOf(
            DayOfWeek.TUESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SUNDAY to 40,
        )
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = availability,
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0),
            ).copy(longAlreadyDone = true),
        )

        assertThat(plan.sessions.none { it.type == WorkoutType.LONG }).isTrue()
        assertThat(plan.longRunMinutes).isNull()
        assertThat(plan.sessions.map { it.date.dayOfWeek })
            .containsExactly(DayOfWeek.TUESDAY, DayOfWeek.FRIDAY, DayOfWeek.SUNDAY)
    }

    @Test
    fun `allows one quality session away from the long run`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(
                        DayOfWeek.MONDAY to 40,
                        DayOfWeek.WEDNESDAY to 40,
                        DayOfWeek.FRIDAY to 40,
                        DayOfWeek.SATURDAY to 90,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0),
                race = buildRace(),
            ),
        )

        assertThat(plan.qualityCount).isEqualTo(1)
        assertThat(plan.sessions.first { it.type == WorkoutType.QUALITY }.date)
            .isEqualTo(monday)
        // ADR 0045: o share do longão segue os outros reais — com o strides de
        // quarta (25 no lugar de 40), o alvo cai para 45 (C4-18).
        assertThat(plan.longRunMinutes).isEqualTo(45)
        assertThat(plan.sessions.none { it.type == WorkoutType.QUALITY && it.date.dayOfWeek == DayOfWeek.FRIDAY })
            .isTrue()
    }

    @Test
    fun `preferred long day moves the long run and sizes it to that day`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val plan = generator.generate(
            input(
                profile = profile(
                    Experience.INTERMEDIATE,
                    availability,
                    dayPreferences = SessionDayPreferences(longRunDay = DayOfWeek.WEDNESDAY),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0),
                race = buildRace(),
            ),
        )

        val long = plan.sessions.single { it.type == WorkoutType.LONG }
        assertThat(long.date.dayOfWeek).isEqualTo(DayOfWeek.WEDNESDAY)
        assertThat(long.title).isEqualTo("Corrida mais longa")
        assertThat(plan.longRunMinutes).isEqualTo(40)
        assertThat(plan.rationale).contains("Corrida mais longa em quarta-feira como você escolheu.")
        assertThat(plan.ruleIds).contains("R-PLAN-12")
    }

    @Test
    fun `preferred long day outside availability falls back with copy`() {
        val availability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.SATURDAY to 90)
        val base = generator.generate(
            input(
                profile = profile(Experience.INTERMEDIATE, availability),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0),
                race = buildRace(),
            ),
        )
        val plan = generator.generate(
            input(
                profile = profile(
                    Experience.INTERMEDIATE,
                    availability,
                    dayPreferences = SessionDayPreferences(longRunDay = DayOfWeek.TUESDAY),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0),
                race = buildRace(),
            ),
        )

        val long = plan.sessions.single { it.type == WorkoutType.LONG }
        assertThat(long.date.dayOfWeek).isEqualTo(DayOfWeek.SATURDAY)
        assertThat(plan.rationale).contains(
            "Seu dia preferido para a sessão longa (terça-feira) não está na sua agenda; " +
                "ela ficou em sábado.",
        )
        assertThat(plan.longRunMinutes).isEqualTo(base.longRunMinutes)
        assertThat(plan.weeklyMinutes).isEqualTo(base.weeklyMinutes)
        assertThat(plan.ruleIds).contains("R-PLAN-12")
    }

    @Test
    fun `preferred long day with less time shrinks the long run without compensation`() {
        val availability = mapOf(DayOfWeek.MONDAY to 60, DayOfWeek.SATURDAY to 90)
        val base = generator.generate(
            input(
                profile = profile(Experience.INTERMEDIATE, availability),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0),
                race = buildRace(),
            ),
        )
        val plan = generator.generate(
            input(
                profile = profile(
                    Experience.INTERMEDIATE,
                    availability,
                    dayPreferences = SessionDayPreferences(longRunDay = DayOfWeek.MONDAY),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0),
                race = buildRace(),
            ),
        )

        assertThat(base.sessions.single { it.type == WorkoutType.LONG }.date.dayOfWeek)
            .isEqualTo(DayOfWeek.SATURDAY)
        val long = plan.sessions.single { it.type == WorkoutType.LONG }
        assertThat(long.date.dayOfWeek).isEqualTo(DayOfWeek.MONDAY)
        assertThat(plan.longRunMinutes).isLessThan(base.longRunMinutes)
        assertThat(plan.weeklyMinutes).isLessThan(base.weeklyMinutes)
        assertThat(plan.rationale).contains("Longão em segunda-feira como você escolheu.")
    }

    @Test
    fun `preferred quality day moves the quality session`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val plan = generator.generate(
            input(
                profile = profile(
                    Experience.INTERMEDIATE,
                    availability,
                    dayPreferences = SessionDayPreferences(qualityDays = setOf(DayOfWeek.WEDNESDAY)),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0),
                race = buildRace(),
            ),
        )

        assertThat(plan.qualityCount).isEqualTo(1)
        assertThat(plan.sessions.single { it.type == WorkoutType.QUALITY }.date.dayOfWeek)
            .isEqualTo(DayOfWeek.WEDNESDAY)
        assertThat(plan.rationale).contains("Treino forte nos dias que você escolheu.")
        assertThat(plan.ruleIds).contains("R-PLAN-12")
    }

    @Test
    fun `preferred quality day on the long day is skipped for the next safe day`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val plan = generator.generate(
            input(
                profile = profile(
                    Experience.INTERMEDIATE,
                    availability,
                    dayPreferences = SessionDayPreferences(qualityDays = setOf(DayOfWeek.SATURDAY)),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0),
                race = buildRace(),
            ),
        )

        assertThat(plan.qualityCount).isEqualTo(1)
        assertThat(plan.sessions.single { it.type == WorkoutType.QUALITY }.date.dayOfWeek)
            .isEqualTo(DayOfWeek.MONDAY)
        assertThat(plan.rationale).contains(
            "O dia que você escolheu para o treino forte (sábado) é o dia do longão; " +
                "ele ficou em segunda-feira.",
        )
    }

    @Test
    fun `two consecutive preferred quality days keep only one`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.TUESDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val plan = generator.generate(
            input(
                profile = profile(
                    Experience.INTERMEDIATE,
                    availability,
                    dayPreferences = SessionDayPreferences(
                        qualityDays = setOf(DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY),
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0),
                previousWeek = previousWeek(completed = 4, total = 4),
                race = buildRace(),
            ),
        )

        assertThat(plan.qualityCount).isEqualTo(1)
        assertThat(plan.sessions.single { it.type == WorkoutType.QUALITY }.date.dayOfWeek)
            .isEqualTo(DayOfWeek.TUESDAY)
        assertThat(plan.rationale).contains("Treino forte nos dias que você escolheu.")
    }

    @Test
    fun `partially honored quality names both days`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SUNDAY to 90,
        )
        val plan = generator.generate(
            input(
                profile = profile(
                    Experience.INTERMEDIATE,
                    availability,
                    dayPreferences = SessionDayPreferences(qualityDays = setOf(DayOfWeek.WEDNESDAY)),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0),
                previousWeek = previousWeek(completed = 4, total = 4),
                race = buildRace(),
            ),
        )

        assertThat(plan.qualityCount).isEqualTo(2)
        assertThat(plan.sessions.filter { it.type == WorkoutType.QUALITY }.map { it.date.dayOfWeek })
            .containsExactlyInAnyOrder(DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)
        assertThat(plan.rationale).contains(
            "Treino forte em quarta-feira como você escolheu; " +
                "o outro ficou em sexta-feira por segurança.",
        )
    }

    @Test
    fun `preferred quality without a safe day leaves the week without quality`() {
        val availability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.TUESDAY to 40)
        val plan = generator.generate(
            input(
                profile = profile(
                    Experience.INTERMEDIATE,
                    availability,
                    dayPreferences = SessionDayPreferences(qualityDays = setOf(DayOfWeek.MONDAY)),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0),
                race = buildRace(),
            ),
        )

        assertThat(plan.qualityCount).isZero()
        assertThat(plan.rationale).contains("Sem treino forte")
        assertThat(plan.rationale).contains(
            "O dia que você escolheu para o treino forte não era seguro; " +
                "a semana ficou sem treino forte.",
        )
        assertThat(plan.ruleIds).contains("R-PLAN-12")
    }

    @Test
    fun `empty preferences generate the current plan`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val base = generator.generate(
            input(
                profile = profile(Experience.INTERMEDIATE, availability),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0),
                race = buildRace(),
            ),
        )
        val plan = generator.generate(
            input(
                profile = profile(
                    Experience.INTERMEDIATE,
                    availability,
                    dayPreferences = SessionDayPreferences(),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0),
                race = buildRace(),
            ),
        )

        assertThat(plan.sessions.map { it.date to (it.type to it.durationMin) })
            .isEqualTo(base.sessions.map { it.date to (it.type to it.durationMin) })
        assertThat(plan.rationale).isEqualTo(base.rationale)
        assertThat(plan.ruleIds).isEqualTo(base.ruleIds)
        assertThat(plan.ruleIds).doesNotContain("R-PLAN-12")
        assertThat(plan.rationale).doesNotContain("escolheu")
    }

    @Test
    fun `preferred long day already passed waits for next week`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val plan = generator.generate(
            input(
                profile = profile(
                    Experience.INTERMEDIATE,
                    availability,
                    dayPreferences = SessionDayPreferences(longRunDay = DayOfWeek.MONDAY),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0),
                race = buildRace(),
                today = monday.plusDays(2),
            ),
        )

        assertThat(plan.sessions.single { it.type == WorkoutType.LONG }.date.dayOfWeek)
            .isEqualTo(DayOfWeek.SATURDAY)
        assertThat(plan.rationale).contains(
            "Seu dia preferido (segunda-feira) já passou nesta semana; " +
                "a preferência vale a partir da próxima.",
        )
    }

    @Test
    fun `preferred quality day already passed waits for next week`() {
        val availability = mapOf(
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.THURSDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val plan = generator.generate(
            input(
                profile = profile(
                    Experience.INTERMEDIATE,
                    availability,
                    dayPreferences = SessionDayPreferences(qualityDays = setOf(DayOfWeek.MONDAY)),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0),
                race = buildRace(),
                today = monday.plusDays(2),
            ),
        )

        assertThat(plan.sessions.single { it.type == WorkoutType.QUALITY }.date.dayOfWeek)
            .isEqualTo(DayOfWeek.WEDNESDAY)
        assertThat(plan.rationale).contains(
            "Seu dia preferido (segunda-feira) já passou nesta semana; " +
                "a preferência vale a partir da próxima.",
        )
    }

    @Test
    fun `quality preference owns the explanation when sunday long blocks monday`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val plan = generator.generate(
            input(
                profile = profile(
                    Experience.INTERMEDIATE,
                    availability,
                    dayPreferences = SessionDayPreferences(qualityDays = setOf(DayOfWeek.WEDNESDAY)),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                recentWeeks = listOf(sundayLongWeek(monday.minusWeeks(1))),
                race = buildRace(),
            ),
        )

        assertThat(plan.sessions.single { it.type == WorkoutType.QUALITY }.date.dayOfWeek)
            .isEqualTo(DayOfWeek.WEDNESDAY)
        assertThat(plan.rationale).contains("Treino forte nos dias que você escolheu.")
        assertThat(plan.rationale).doesNotContain("ainda pesa na segunda")
    }

    @Test
    fun `keeps the structural opportunity on amber readiness for the day to decide`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 40, DayOfWeek.SATURDAY to 90),
                ),
                readiness = readiness(
                    ReadinessLevel.AMBER,
                    flags = setOf(ReadinessFlag.NO_QUALITY),
                ),
                load = load(acwr = 1.0),
                race = buildRace(),
            ),
        )

        // ADR 0044 §2.1: the plan is structural; Monday's amber readiness is the
        // day gate's input (QualityGate, C4-04), not a generation veto.
        val quality = plan.sessions.single { it.type == WorkoutType.QUALITY }
        assertThat(plan.qualityCount).isEqualTo(1)
        assertThat(quality.planDecision?.reason).isEqualTo(PlanDecisionReason.QUALITY_OPPORTUNITY)
        assertThat(plan.rationale).contains("o dia confirma")
    }

    @Test
    fun `reliable high ACWR keeps the opportunity for the day to decide`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 40, DayOfWeek.SATURDAY to 90),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.6),
                race = buildRace(),
            ),
        )

        // R-LOAD-03 v3: 1.6 blocks progression and is evaluated by the day; the
        // structural opportunity remains so the day can keep or downgrade it.
        assertThat(plan.qualityCount).isEqualTo(1)
        assertThat(plan.sessions.single { it.type == WorkoutType.QUALITY }.planDecision?.reason)
            .isEqualTo(PlanDecisionReason.QUALITY_OPPORTUNITY)
        assertThat(plan.ruleIds).contains("R-LOAD-03")
    }

    @Test
    fun `unreliable high ACWR does not block weekly quality`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 40, DayOfWeek.SATURDAY to 90),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.6, daysWithoutData = 2),
                race = buildRace(),
            ),
        )

        // ADR 0046: without the full 28-day window the ratio may not veto.
        assertThat(plan.qualityCount).isEqualTo(1)
    }

    @Test
    fun `high monotony keeps the opportunity for the day to decide`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 40, DayOfWeek.SATURDAY to 90),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0, monotony = 2.5, strain = 900.0),
                race = buildRace(),
            ),
        )

        assertThat(plan.qualityCount).isEqualTo(1)
        assertThat(plan.sessions.single { it.type == WorkoutType.QUALITY }.planDecision?.reason)
            .isEqualTo(PlanDecisionReason.QUALITY_OPPORTUNITY)
        assertThat(plan.ruleIds).contains("R-LOAD-03")
    }

    @Test
    fun `strain spike keeps the opportunity for the day to decide`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 40, DayOfWeek.SATURDAY to 90),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                // baseline semanal = 50 * 7 = 350 em série real; aqui o snapshot
                // injeta strain alto com crônico positivo via helper abaixo.
                load = load(acwr = 1.0, monotony = 1.5, strain = 900.0).copy(chronicAverage28d = 50.0),
                race = buildRace(),
            ),
        )

        assertThat(plan.qualityCount).isEqualTo(1)
        assertThat(plan.ruleIds).contains("R-LOAD-03")
    }

    @Test
    fun `stale load keeps the structural opportunity and lowers confidence`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 40, DayOfWeek.SATURDAY to 90),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0, sourceFresh = false),
                race = buildRace(),
            ),
        )

        assertThat(plan.qualityCount).isEqualTo(1)
        assertThat(plan.rationale).contains("o dia confirma")
        assertThat(plan.ruleIds).contains("R-DATA-01")
        assertThat(plan.confidence).isEqualTo(DataConfidence.LOW)
    }

    @Test
    fun `insufficient load coverage keeps the structural opportunity`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 40, DayOfWeek.SATURDAY to 90),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = null, daysWithLoad = 7),
                race = buildRace(),
            ),
        )

        assertThat(plan.qualityCount).isEqualTo(1)
        assertThat(plan.ruleIds).contains("R-DATA-01")
        assertThat(plan.confidence).isEqualTo(DataConfidence.LOW)
    }

    @Test
    fun `low ACWR alone does not block weekly quality when monotony and strain are ok`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 40, DayOfWeek.SATURDAY to 90),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 0.79),
                race = buildRace(),
            ),
        )

        // R-LOAD-03 v2: ACWR baixo sozinho apenas mantém volume, não veta qualidade.
        assertThat(plan.qualityCount).isEqualTo(1)
    }

    @Test
    fun `accepts quality across the old ACWR bounds when monotony and strain are ok`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val lower = generator.generate(
            input(
                profile = profile(Experience.INTERMEDIATE, availability),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 0.8),
                race = buildRace(),
            ),
        )
        val upper = generator.generate(
            input(
                profile = profile(Experience.INTERMEDIATE, availability),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.3),
                race = buildRace(),
            ),
        )
        val above = generator.generate(
            input(
                profile = profile(Experience.INTERMEDIATE, availability),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.31),
                race = buildRace(),
            ),
        )

        assertThat(lower.qualityCount).isEqualTo(1)
        assertThat(upper.qualityCount).isEqualTo(1)
        assertThat(above.qualityCount).isEqualTo(1)
    }

    @Test
    fun `illness keeps the structural opportunity for the day to stop`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 40, DayOfWeek.SATURDAY to 90),
                ),
                readiness = readiness(
                    ReadinessLevel.GREEN,
                    flags = setOf(ReadinessFlag.ILLNESS_OR_INJURY, ReadinessFlag.NO_QUALITY),
                ),
                load = load(acwr = 1.0),
                race = buildRace(),
            ),
        )

        // Safety belongs to the day: the plan may hold the opportunity, but
        // DailyPrescriptionEngine returns rest when illness is present.
        assertThat(plan.qualityCount).isEqualTo(1)
        assertThat(plan.rationale).contains("o dia confirma")
    }

    @Test
    fun `returns an explicit empty plan without availability`() {
        val plan = generator.generate(
            input(
                profile = profile(availability = emptyMap()),
                readiness = readiness(ReadinessLevel.GREEN),
            ),
        )

        assertThat(plan.sessions).isEmpty()
        assertThat(plan.weeklyMinutes).isZero()
        assertThat(plan.ruleIds).contains("R-DATA-01")
        assertThat(plan.rationale).contains("disponibilidade")
    }

    @Test
    fun `normalizes the week to Monday`() {
        val plan = generator.generate(
            input(
                profile = profile(availability = mapOf(DayOfWeek.WEDNESDAY to 40)),
                readiness = readiness(ReadinessLevel.GREEN),
                weekStart = LocalDate.of(2026, 11, 4),
            ),
        )

        assertThat(plan.weekStart).isEqualTo(monday)
        assertThat(plan.sessions.single().date).isEqualTo(LocalDate.of(2026, 11, 4))
    }

    @Test
    fun `keeps the long run within thirty percent of the week`() {
        // With demonstrated history the 25–30% share target still applies.
        // (Without history the ADR 0090 initial week is floor-bound — long
        // 45 of 110 min — where the floor wins over the share, §8.5.)
        val previous = volumeWeek(monday.minusWeeks(1), List(4) { 40 })
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.BEGINNER,
                    availability = mapOf(
                        DayOfWeek.TUESDAY to 40,
                        DayOfWeek.THURSDAY to 40,
                        DayOfWeek.SATURDAY to 90,
                        DayOfWeek.SUNDAY to 60,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                previousWeek = previous,
                recentWeeks = listOf(previous),
            ),
        )

        assertThat(plan.weeklyMinutes).isPositive()
        val share = plan.longRunMinutes!!.toDouble() / plan.weeklyMinutes
        assertThat(share).isBetween(0.25, 0.31)
    }

    @Test
    fun `says a race goal without a date has no volume reduction`() {
        val raceProfile = profile(
            experience = Experience.BEGINNER,
            availability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 40, DayOfWeek.SATURDAY to 90),
        ).copy(
            goal = com.meucoach.core.model.TrainingGoal(
                type = com.meucoach.core.model.GoalType.TEN_K,
                targetDate = null,
            ),
        )

        val plan = generator.generate(input(profile = raceProfile, readiness = readiness(ReadinessLevel.GREEN)))

        assertThat(plan.rationale).contains("Sua meta é uma prova, mas está sem data")
        assertThat(plan.ruleIds).contains("R-PLAN-11")
        assertThat(plan.ruleIds).doesNotContain("R-PLAN-05")
    }

    @Test
    fun `does not claim a missing date when general fitness is the goal`() {
        val general = profile(
            experience = Experience.BEGINNER,
            availability = mapOf(DayOfWeek.MONDAY to 40),
        ).copy(
            goal = com.meucoach.core.model.TrainingGoal(type = com.meucoach.core.model.GoalType.GENERAL_FITNESS),
        )

        val plan = generator.generate(input(profile = general, readiness = readiness(ReadinessLevel.GREEN)))

        assertThat(plan.ruleIds).doesNotContain("R-PLAN-11")
        assertThat(plan.rationale).doesNotContain("sem data")
    }

    @Test
    fun `does not claim a missing date when the goal already has one`() {
        val dated = profile(
            experience = Experience.BEGINNER,
            availability = mapOf(DayOfWeek.MONDAY to 40),
        ).copy(
            goal = com.meucoach.core.model.TrainingGoal(
                type = com.meucoach.core.model.GoalType.TEN_K,
                targetDate = monday.plusDays(40),
            ),
        )

        val plan = generator.generate(input(profile = dated, readiness = readiness(ReadinessLevel.GREEN)))

        assertThat(plan.ruleIds).doesNotContain("R-PLAN-11")
    }

    @Test
    fun `reduces volume during taper when the three-week average exists`() {
        val baseProfile = profile(
            experience = Experience.BEGINNER,
            availability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 40, DayOfWeek.SATURDAY to 90),
        )
        val references = listOf(
            volumeReference(monday.minusWeeks(4), 100),
            volumeReference(monday.minusWeeks(3), 120),
            volumeReference(monday.minusWeeks(2), 140),
        )
        val baseline = generator.generate(input(profile = baseProfile, readiness = readiness(ReadinessLevel.GREEN)))
        val taper = generator.generate(
            input(
                profile = baseProfile.copy(
                    goal = com.meucoach.core.model.TrainingGoal(
                        type = com.meucoach.core.model.GoalType.FIVE_K,
                        targetDate = monday.plusDays(10),
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                volumeReferences = references,
            ),
        )

        assertThat(taper.weeklyMinutes).isLessThan(baseline.weeklyMinutes)
        assertThat(taper.rationale).contains("Semana de prova", "média das 3 semanas", "120 min")
        assertThat(taper.ruleIds).contains("R-PLAN-05")
        assertThat(taper.evidenceIds).contains("EV-BOSQUET-2007", "EV-MUJIKA-2003")
    }

    @Test
    fun `applies a deeper cut on race week`() {
        val profile = profile(
            experience = Experience.BEGINNER,
            availability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 40, DayOfWeek.SATURDAY to 90),
        )
        val tenDays = generator.generate(
            input(
                profile = profile.copy(
                    goal = com.meucoach.core.model.TrainingGoal(
                        type = com.meucoach.core.model.GoalType.FIVE_K,
                        targetDate = monday.plusDays(10),
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
            ),
        )
        val raceWeek = generator.generate(
            input(
                profile = profile.copy(
                    goal = com.meucoach.core.model.TrainingGoal(
                        type = com.meucoach.core.model.GoalType.FIVE_K,
                        targetDate = monday.plusDays(3),
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
            ),
        )

        // A semana da prova agora tem EASY curto após a corrida (ADR 0043 §3.3);
        // a intenção do corte profundo vale para o volume PRÉ-prova.
        val raceDate = monday.plusDays(3)
        val preRaceMinutes = raceWeek.sessions
            .filter { it.date < raceDate }
            .sumOf { it.durationMin ?: 0 }
        assertThat(preRaceMinutes).isLessThan(tenDays.weeklyMinutes)
    }

    @Test
    fun `race week never puts a long run in the civil race week`() {
        val raceDay = monday.plusDays(6) // Sunday
        val raceWeekProfile = profile(
            experience = Experience.INTERMEDIATE,
            availability = mapOf(
                DayOfWeek.MONDAY to 60,
                DayOfWeek.WEDNESDAY to 60,
                DayOfWeek.THURSDAY to 40,
                DayOfWeek.SATURDAY to 60,
            ),
        )

        val plan = generator.generate(
            input(
                profile = raceWeekProfile,
                readiness = readiness(ReadinessLevel.GREEN),
                race = RacePlan("race-1", RaceDistance.FIVE_K, raceDay),
                today = monday.minusDays(1),
            ),
        )

        // ADR 0088: no LONG in any day of the civil race week (including D-1).
        assertThat(plan.sessions.none { it.type == WorkoutType.LONG }).isTrue()
        assertThat(plan.sessions.none { it.date == raceDay.minusDays(1) && it.type == WorkoutType.LONG })
            .isTrue()
    }

    @Test
    fun `does not taper a distant race`() {
        val profile = profile(
            experience = Experience.BEGINNER,
            availability = mapOf(DayOfWeek.MONDAY to 40),
        ).copy(
            goal = com.meucoach.core.model.TrainingGoal(
                type = com.meucoach.core.model.GoalType.TEN_K,
                targetDate = monday.plusDays(40),
            ),
        )

        val plan = generator.generate(input(profile, readiness(ReadinessLevel.GREEN)))

        assertThat(plan.rationale).doesNotContain("Semana de prova")
        assertThat(plan.ruleIds).doesNotContain("R-PLAN-05")
    }

    @Test
    fun `names quality sessions by experience`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val intermediate = generator.generate(
            input(
                profile = profile(Experience.INTERMEDIATE, availability),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                race = buildRace(),
            ),
        )
        val advanced = generator.generate(
            input(
                profile = profile(Experience.ADVANCED, availability),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                race = buildRace(),
            ),
        )

        assertThat(intermediate.sessions.first { it.type == WorkoutType.QUALITY }.title)
            .isEqualTo("Ritmo forte")
        assertThat(advanced.sessions.first { it.type == WorkoutType.QUALITY }.title)
            .isEqualTo("Intervalado")
    }

    @Test
    fun `adds a second quality after a fully completed week`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SUNDAY to 90,
        )
        val plan = generator.generate(
            input(
                profile = profile(Experience.INTERMEDIATE, availability),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                previousWeek = previousWeek(completed = 4, total = 4),
                race = buildRace(),
            ),
        )

        assertThat(plan.qualityCount).isEqualTo(2)
        assertThat(plan.rationale).contains("concluiu pelo menos 80%")
        val qualityDates = plan.sessions.filter { it.type == WorkoutType.QUALITY }.map { it.date.dayOfWeek }
        assertThat(qualityDates).doesNotContain(DayOfWeek.SUNDAY)
        assertThat(qualityDates.zipWithNext().none { (a, b) -> adjacent(a, b) }).isTrue()
    }

    @Test
    fun `keeps one quality when completion is below eighty percent`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SUNDAY to 90,
        )
        val plan = generator.generate(
            input(
                profile = profile(Experience.INTERMEDIATE, availability),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                previousWeek = previousWeek(completed = 2, total = 4),
                race = buildRace(),
            ),
        )

        assertThat(plan.qualityCount).isEqualTo(1)
        assertThat(plan.rationale).contains("Sem progressão")
    }

    @Test
    fun `keeps one quality without a previous week or with a reliable high ACWR`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SUNDAY to 90,
        )
        val withoutHistory = generator.generate(
            input(
                profile = profile(Experience.INTERMEDIATE, availability),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                race = buildRace(),
            ),
        )
        val highAcwr = generator.generate(
            input(
                profile = profile(Experience.INTERMEDIATE, availability),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.6),
                previousWeek = previousWeek(completed = 4, total = 4),
                race = buildRace(),
            ),
        )

        // ADR 0044/0046: a reliable 1.6 blocks progression (the second slot) but
        // not the structural opportunity; the day evaluates the kept one.
        assertThat(withoutHistory.qualityCount).isEqualTo(1)
        assertThat(highAcwr.qualityCount).isEqualTo(1)
        assertThat(highAcwr.sessions.single { it.type == WorkoutType.QUALITY }.planDecision?.reason)
            .isEqualTo(PlanDecisionReason.QUALITY_OPPORTUNITY)
    }

    @Test
    fun `blocked second quality by unreliable load states calibration not history`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SUNDAY to 90,
        )
        val previous = previousWeek(completed = 4, total = 4)
        val plan = generator.generate(
            input(
                profile = profile(Experience.INTERMEDIATE, availability),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0, daysWithoutData = 2),
                previousWeek = previous,
                recentWeeks = listOf(previous),
                race = buildRace(),
            ),
        )

        // C4-06/FR-412: history exists (4/4), so the copy must name the real
        // blocker (calibration), never "até existir histórico".
        assertThat(plan.qualityCount).isEqualTo(1)
        assertThat(plan.rationale).contains("Sem progressão")
        assertThat(plan.rationale).contains("calibração")
        assertThat(plan.rationale).doesNotContain("até existir histórico")
    }

    @Test
    fun `blocked second quality by high ACWR states the value not history`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SUNDAY to 90,
        )
        val previous = previousWeek(completed = 4, total = 4)
        val plan = generator.generate(
            input(
                profile = profile(Experience.INTERMEDIATE, availability),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.6),
                previousWeek = previous,
                recentWeeks = listOf(previous),
                race = buildRace(),
            ),
        )

        // C4-06/P-12: with 4/4 history, "até existir histórico" contradicts
        // the facts; the copy must carry the failing ACWR value.
        assertThat(plan.qualityCount).isEqualTo(1)
        assertThat(plan.rationale).contains("Sem progressão")
        assertThat(plan.rationale).contains("fora da faixa segura", "0,8 a 1,3")
        assertThat(plan.rationale).doesNotContain("até existir histórico")
    }

    @Test
    fun `released progression names the single safe slot without a volume claim`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.TUESDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.THURSDAY to 40,
        )
        val previous = previousWeek(completed = 4, total = 4)
        val plan = generator.generate(
            input(
                profile = profile(Experience.INTERMEDIATE, availability),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                previousWeek = previous,
                recentWeeks = listOf(previous),
                race = buildRace(),
            ),
        )

        // C4-59/FR-412: the progression gate is open, but Monday→Thursday has no
        // second day away from the Thursday long run. The copy must name the
        // agenda limit instead of implying a second quality.
        assertThat(plan.qualityCount).isEqualTo(1)
        assertThat(plan.rationale).contains(
            "Progressão liberada",
            "a agenda não tem outro dia seguro separado do longão",
            "a semana tem 1 oportunidade",
        )
        assertThat(plan.rationale).doesNotContain("O volume segue limitado pela disponibilidade")
    }

    @Test
    fun `released progression names a one-stimulus base catalog`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SUNDAY to 90,
        )
        val previous = previousWeek(completed = 4, total = 4)
        val plan = generator.generate(
            input(
                profile = profile(Experience.INTERMEDIATE, availability),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                previousWeek = previous,
                recentWeeks = listOf(previous),
                race = RacePlan("race-1", RaceDistance.FIVE_K, monday.plusDays(56)),
            ),
        )

        // C4-59/FR-412: the second half of BASE has only the light fartlek.
        // The open progression gate must say that, not imply a second quality.
        assertThat(plan.qualityCount).isEqualTo(1)
        assertThat(plan.rationale).contains(
            "Progressão liberada",
            "o catálogo desta fase tem 1 estímulo",
            "a semana tem 1 oportunidade",
        )
    }

    @Test
    fun `deload progression copy does not blame availability for the volume`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SUNDAY to 90,
        )
        val history = listOf(
            volumeWeek(monday.minusWeeks(3), List(5) { 40 }),
            volumeWeek(monday.minusWeeks(2), List(5) { 40 }),
            volumeWeek(monday.minusWeeks(1), List(5) { 40 }),
        )
        val plan = generator.generate(
            input(
                profile = profile(Experience.INTERMEDIATE, availability),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                previousWeek = history.last(),
                recentWeeks = history,
                race = buildRace(),
            ),
        )

        // C4-59/FR-412: a deload week has two opportunities but the volume was
        // limited by the deload, not by availability. The old generic sentence
        // contradicted the line right above it.
        assertThat(plan.qualityCount).isEqualTo(2)
        assertThat(plan.rationale).contains(
            "Semana de descarga",
            "sem aumento (descarga)",
            "Progressão liberada",
        )
        assertThat(plan.rationale).doesNotContain("O volume segue limitado pela disponibilidade")
    }

    @Test
    fun `does not claim a high monotony when it cannot be calculated`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SUNDAY to 90,
        )
        val previous = previousWeek(completed = 4, total = 4)
        val plan = generator.generate(
            input(
                profile = profile(Experience.INTERMEDIATE, availability),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0, monotony = null),
                previousWeek = previous,
                recentWeeks = listOf(previous),
                race = buildRace(),
            ),
        )

        // C4-59/FR-412: null monotony blocks conservatively, but it is not
        // evidence that the week crossed the 2.0 threshold.
        assertThat(plan.qualityCount).isEqualTo(1)
        assertThat(plan.rationale).contains("não dá para medir a variedade")
        assertThat(plan.rationale).doesNotContain("todos os dias com esforço parecido")
    }

    @Test
    fun `distinguishes strong completion from a completed week with manual evidence`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SUNDAY to 90,
        )
        val previous = previousWeek(completed = 4, total = 4, evidence = CompletionEvidence.MANUAL)
        val plan = generator.generate(
            input(
                profile = profile(Experience.INTERMEDIATE, availability),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                previousWeek = previous,
                recentWeeks = listOf(previous),
                race = buildRace(),
            ),
        )

        // C4-59/FR-412: the week was completed 4/4, but MANUAL is not strong
        // evidence. The copy must not say the week itself had 0% completion.
        assertThat(plan.qualityCount).isEqualTo(1)
        assertThat(plan.rationale).contains("0% de conclusão com evidência")
        assertThat(plan.rationale).doesNotContain("0% de conclusão (abaixo")
    }

    @Test
    fun `omits the progression line without a structural opportunity`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.BEGINNER,
                    availability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 40, DayOfWeek.SATURDAY to 90),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
            ),
        )

        // C4-06: without a first opportunity there is no second slot to
        // discuss; the "Sem treino forte" reason already explains the week.
        assertThat(plan.qualityCount).isZero()
        assertThat(plan.rationale).contains("iniciante")
        assertThat(plan.rationale).doesNotContain("Sem progressão")
        assertThat(plan.rationale).doesNotContain("Progressão liberada")
    }

    @Test
    fun `cites R-PER-03 when the week has a quality opportunity`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 40, DayOfWeek.SATURDAY to 90),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                race = buildRace(),
            ),
        )

        // C4-06/FR-412: the opportunity copy ("o dia confirma") must be backed
        // by its rule id, and every emitted id must be catalogued.
        assertThat(plan.qualityCount).isEqualTo(1)
        assertThat(plan.rationale).contains("o dia confirma")
        assertThat(plan.ruleIds).contains("R-PER-03")
        assertThat(ExplanationCatalog.hasRule("R-PER-03")).isTrue()
        (plan.ruleIds + plan.sessions.flatMap { it.ruleIds }).forEach { id ->
            assertThat(ExplanationCatalog.hasRule(id)).describedAs(id).isTrue()
        }
        (plan.evidenceIds + plan.sessions.flatMap { it.evidenceIds }).forEach { id ->
            assertThat(ExplanationCatalog.hasEvidence(id)).describedAs(id).isTrue()
        }
    }

    @Test
    fun `treadmill access adds a heat-proof quality option with one regime`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val plan = generator.generate(
            input(
                profile = profile(Experience.INTERMEDIATE, availability, treadmillAccess = true),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                race = buildRace(),
            ),
        )

        val quality = plan.sessions.first { it.type == WorkoutType.QUALITY }
        assertThat(quality.rationale).contains("Na esteira, se preferir")
        assertOneTreadmillRegime(quality.rationale)
        assertThat(quality.ruleIds).contains("R-PLAN-08")
        assertThat(quality.evidenceIds).contains("EV-ELY-2007")
    }

    @Test
    fun `interval quality on the treadmill uses I speed and ramp copy`() {
        val weekStart = LocalDate.of(2026, 11, 23)
        val race = RacePlan("race-1", RaceDistance.FIVE_K, LocalDate.of(2026, 12, 20))
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(
                        DayOfWeek.TUESDAY to 40,
                        DayOfWeek.FRIDAY to 40,
                        DayOfWeek.SUNDAY to 40,
                    ),
                    treadmillAccess = true,
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0),
                weekStart = weekStart,
                race = race,
            ),
        )

        val quality = plan.sessions.first { it.type == WorkoutType.QUALITY }
        assertThat(quality.qualityKind).isEqualTo(QualityKind.INTERVALS)
        assertThat(quality.rationale).contains(
            "10,5–10,9 km/h com inclinação de 1%",
            "Antecipe a troca de velocidade",
        )
        assertThat(quality.rationale).doesNotContain("5% a 10%")
    }

    @Test
    fun `taper micro-dose stays off the treadmill hint`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(
                        DayOfWeek.MONDAY to 40,
                        DayOfWeek.WEDNESDAY to 40,
                        DayOfWeek.SATURDAY to 90,
                    ),
                    treadmillAccess = true,
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                race = RacePlan("race-1", RaceDistance.TEN_K, monday.plusDays(12)),
            ),
        )

        val quality = plan.sessions.first { it.type == WorkoutType.QUALITY }
        assertThat(quality.qualityKind).isEqualTo(QualityKind.STRIDES_ONLY)
        assertThat(quality.rationale).doesNotContain("esteira", "km/h")
    }

    @Test
    fun `treadmill protocol works without a calibrated threshold pace`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val plan = generator.generate(
            input(
                profile = profile(Experience.INTERMEDIATE, availability, treadmillAccess = true)
                    .copy(thresholdPace = null),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                race = buildRace(),
            ),
        )

        val quality = plan.sessions.first { it.type == WorkoutType.QUALITY }
        assertThat(quality.rationale).contains("esforço 8 de 10")
        assertThat(quality.rationale).doesNotContain("km/h")
    }

    @Test
    fun `without treadmill access the quality session stays outdoor only`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val plan = generator.generate(
            input(
                profile = profile(Experience.INTERMEDIATE, availability),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                race = buildRace(),
            ),
        )

        val quality = plan.sessions.first { it.type == WorkoutType.QUALITY }
        assertThat(quality.rationale).doesNotContain("esteira")
        assertThat(quality.ruleIds).doesNotContain("R-PLAN-08")
    }

    @Test
    fun `deloads after three consecutive load weeks from history`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val twoLoads = listOf(
            volumeWeek(monday.minusWeeks(2), List(4) { 30 }),
            volumeWeek(monday.minusWeeks(1), List(4) { 30 }),
        )
        val threeLoads = listOf(
            volumeWeek(monday.minusWeeks(3), List(4) { 30 }),
            volumeWeek(monday.minusWeeks(2), List(4) { 30 }),
            volumeWeek(monday.minusWeeks(1), List(4) { 30 }),
        )
        val baseline = generator.generate(
            input(
                profile = profile(Experience.BEGINNER, availability),
                readiness = readiness(ReadinessLevel.GREEN),
                previousWeek = twoLoads.last(),
                recentWeeks = twoLoads,
            ),
        )
        val deload = generator.generate(
            input(
                profile = profile(Experience.BEGINNER, availability),
                readiness = readiness(ReadinessLevel.GREEN),
                previousWeek = threeLoads.last(),
                recentWeeks = threeLoads,
            ),
        )

        // Segunda é strides (EASY, 25 min): base 110 com piso de 45 (ADR 0045);
        // sem longão normal de referência, o primeiro longão da descarga usa o
        // piso reduzido de 30 (ADR 0067) e a semana fica em 80 min.
        assertThat(baseline.weeklyMinutes).isEqualTo(110)
        assertThat(deload.weeklyMinutes).isEqualTo(80)
        assertThat(deload.rationale).contains("Semana de descarga após 3 semanas", "−25%", "Etapa: Base")
        assertThat(deload.ruleIds).contains("R-PLAN-04")
        assertThat(deload.evidenceIds).contains("EV-ISSURIN-2010")
        assertThat(baseline.ruleIds).doesNotContain("R-PLAN-04")
    }

    @Test
    fun `falls back to the legacy counter without history for one release`() {
        @Suppress("DEPRECATION")
        val deload = generator.generate(
            WeeklyPlanInput(
                profile = profile(
                    Experience.BEGINNER,
                    mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 40, DayOfWeek.SATURDAY to 90),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                weekStart = monday,
                today = monday,
                weekNumberInBlock = 4,
            ),
        )

        assertThat(deload.ruleIds).contains("R-PLAN-04")
        assertThat(deload.rationale).contains("Ainda não há histórico", "Etapa: Base")
    }

    @Test
    fun `deload keeps the quality type and reduces its dose`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val history = listOf(
            volumeWeek(monday.minusWeeks(3), List(5) { 40 }),
            volumeWeek(monday.minusWeeks(2), List(5) { 40 }),
            volumeWeek(monday.minusWeeks(1), List(5) { 40 }),
        )
        val plan = generator.generate(
            input(
                profile = profile(Experience.INTERMEDIATE, availability),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                recentWeeks = history,
            ),
        )

        val quality = plan.sessions.first { it.type == WorkoutType.QUALITY }
        assertThat(plan.qualityCount).isEqualTo(1)
        assertThat(quality.durationMin).isEqualTo(30)
        assertThat(quality.title).isEqualTo("Fartlek leve")
        assertThat(quality.qualityKind).isEqualTo(QualityKind.FARTLEK)
        assertThat(quality.structure?.plannedSeconds).isLessThanOrEqualTo(30L * 60L)
        assertThat(quality.rationale)
            .contains("Semana de descarga: bloco mais curto, mesmo esforço.")
        assertThat(plan.ruleIds).contains("R-PLAN-04")
    }

    @Test
    fun `taper takes precedence over deload`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val history = listOf(
            volumeWeek(monday.minusWeeks(3), List(4) { 30 }),
            volumeWeek(monday.minusWeeks(2), List(4) { 30 }),
            volumeWeek(monday.minusWeeks(1), List(4) { 30 }),
        )
        val plan = generator.generate(
            input(
                profile = profile(Experience.BEGINNER, availability).copy(
                    goal = com.meucoach.core.model.TrainingGoal(
                        type = com.meucoach.core.model.GoalType.FIVE_K,
                        targetDate = monday.plusDays(10),
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                previousWeek = history.last(),
                recentWeeks = history,
            ),
        )

        assertThat(plan.rationale).contains("Semana de prova")
        assertThat(plan.rationale).doesNotContain("Semana de descarga")
        assertThat(plan.ruleIds).contains("R-PLAN-05")
        assertThat(plan.ruleIds).doesNotContain("R-PLAN-04")
    }

    @Test
    fun `a plan created midweek starts today and records its creation date`() {
        val thursday = monday.plusDays(3)
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(
                        DayOfWeek.MONDAY to 40,
                        DayOfWeek.THURSDAY to 40,
                        DayOfWeek.SATURDAY to 90,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0),
                weekStart = monday,
                today = thursday,
            ),
        )

        assertThat(plan.weekStart).isEqualTo(monday)
        assertThat(plan.createdOn).isEqualTo(thursday)
        assertThat(plan.sessions.map { it.date })
            .containsExactly(thursday, monday.plusDays(5))
        assertThat(plan.sessions).noneMatch { it.date.isBefore(thursday) }
        assertThat(plan.rationale).contains("Plano criado hoje")
    }

    @Test
    fun `planned sessions carry zone and calibrated targets`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(
                        DayOfWeek.MONDAY to 40,
                        DayOfWeek.WEDNESDAY to 40,
                        DayOfWeek.SATURDAY to 90,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0),
                previousWeek = previousWeek(completed = 4, total = 4),
                race = buildRace(),
            ),
        )

        val easy = plan.sessions.first { it.type == WorkoutType.EASY }
        assertThat(easy.targets.zone).isEqualTo("Fácil (Z2)")
        assertThat(easy.targets.pace).isNotNull
        assertThat(easy.targets.heartRate).isNotNull
        assertThat(easy.targets.distanceKm).isNotNull
        assertThat(easy.targets.rpe).isNull()

        val longRun = plan.sessions.first { it.type == WorkoutType.LONG }
        assertThat(longRun.targets.zone).isEqualTo("Fácil (Z2)")
        assertThat(longRun.targets.pace).isNotNull

        val quality = plan.sessions.first { it.type == WorkoutType.QUALITY }
        assertThat(quality.targets.zone).isEqualTo("Moderado a forte (Z3–Z4)")
        assertThat(quality.targets.pace).isNotNull
        assertThat(quality.targets.heartRate).isNotNull
    }

    @Test
    fun `interval quality carries I pace and Z5 instead of the generic T target`() {
        val weekStart = LocalDate.of(2026, 11, 23)
        val race = RacePlan("race-1", RaceDistance.FIVE_K, LocalDate.of(2026, 12, 20))
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(
                        DayOfWeek.TUESDAY to 40,
                        DayOfWeek.FRIDAY to 40,
                        DayOfWeek.SUNDAY to 40,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0),
                weekStart = weekStart,
                race = race,
            ),
        )

        val quality = plan.sessions.first { it.type == WorkoutType.QUALITY }
        assertThat(quality.qualityKind).isEqualTo(QualityKind.INTERVALS)
        assertThat(quality.targets.primary).isEqualTo(TargetKind.PACE)
        assertThat(quality.targets.zone).isEqualTo("Forte (Z5)")
        assertThat(quality.targets.pace?.fast?.secondsPerKm).isEqualTo(331)
        assertThat(quality.targets.pace?.slow?.secondsPerKm).isEqualTo(342)
        assertThat(quality.targets.heartRate?.minBpm).isEqualTo(180)
        assertThat(quality.targets.heartRate?.maxBpm).isNull()
    }

    @Test
    fun `planned sessions keep RPE when the profile is not calibrated`() {
        val uncalibrated = profile(
            experience = Experience.INTERMEDIATE,
            availability = mapOf(
                DayOfWeek.MONDAY to 40,
                DayOfWeek.WEDNESDAY to 40,
                DayOfWeek.SATURDAY to 90,
            ),
        ).copy(thresholdPace = null, lactateThresholdHeartRate = null)

        val plan = generator.generate(
            input(
                profile = uncalibrated,
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0),
            ),
        )

        val easy = plan.sessions.first { it.type == WorkoutType.EASY }
        assertThat(easy.targets.pace).isNull()
        assertThat(easy.targets.heartRate).isNull()
        assertThat(easy.targets.rpe).isEqualTo(4)
        assertThat(easy.targets.distanceKm).isNull()
    }

    // --- Volume progression (ADR 0038, FR-004) -------------------------------

    @Test
    fun `subjective-only load conserves volume and never grows it (ADR 0039)`() {
        val profile = profile(
            experience = Experience.INTERMEDIATE,
            availability = mapOf(
                DayOfWeek.MONDAY to 40,
                DayOfWeek.WEDNESDAY to 40,
                DayOfWeek.FRIDAY to 40,
                DayOfWeek.SUNDAY to 90,
            ),
        )
        val previous = previousWeek(completed = 4, total = 4)
        val plan = generator.generate(
            input(
                profile = profile,
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0, subjectiveDaysInWindow = 12),
                previousWeek = previous,
                recentWeeks = listOf(previous),
            ),
        )

        // D5: sRPE conserves — the base week is kept, never accelerated.
        // D2: the fit keeps every day; the week lands exactly on the target.
        assertThat(plan.weeklyMinutes).isEqualTo(120)
        assertThat(plan.sessions).hasSize(4)
        assertThat(plan.rationale).doesNotContain("+6%")
        assertThat(plan.rationale).contains("dados de carga insuficientes", "Esta semana: 120 min")
        assertThat(plan.ruleIds).contains("R-LOAD-04")
        assertThat(ExplanationCatalog.hasRule("R-LOAD-04")).isTrue()
    }

    @Test
    fun `an unreliable acwr maintains volume instead of growing`() {
        val profile = profile(
            experience = Experience.INTERMEDIATE,
            availability = mapOf(
                DayOfWeek.MONDAY to 40,
                DayOfWeek.WEDNESDAY to 40,
                DayOfWeek.FRIDAY to 40,
                DayOfWeek.SUNDAY to 90,
            ),
        )
        val previous = previousWeek(completed = 4, total = 4)
        val plan = generator.generate(
            input(
                profile = profile,
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0, daysWithoutData = 2),
                previousWeek = previous,
                recentWeeks = listOf(previous),
            ),
        )

        // ADR 0046: progression needs a reliable 28-day baseline.
        // D2: the fit keeps every day; the week lands exactly on the target.
        assertThat(plan.weeklyMinutes).isEqualTo(120)
        assertThat(plan.sessions).hasSize(4)
        assertThat(plan.rationale).contains("em calibração", "Esta semana: 120 min")
        assertThat(plan.rationale).doesNotContain("+6%")
        assertThat(plan.ruleIds).contains("R-PLAN-01")
    }

    @Test
    fun `grows six percent over the completed week instead of the availability`() {
        val profile = profile(
            experience = Experience.INTERMEDIATE,
            availability = mapOf(
                DayOfWeek.MONDAY to 40,
                DayOfWeek.WEDNESDAY to 40,
                DayOfWeek.FRIDAY to 40,
                DayOfWeek.SUNDAY to 90,
            ),
        )
        val previous = previousWeek(completed = 4, total = 4)
        val plan = generator.generate(
            input(
                profile = profile,
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                previousWeek = previous,
                recentWeeks = listOf(previous),
                race = buildRace(),
            ),
        )

        assertThat(plan.weeklyMinutes).isEqualTo(127)
        assertThat(plan.rationale).contains(
            "você fez 120 min",
            "+6%",
            "Esta semana: 127 min",
            "alvo de 127 min",
        )
        assertThat(plan.ruleIds).contains("R-PLAN-01")
        assertThat(plan.evidenceIds).contains("EV-GABBETT-2016")
        val quality = plan.sessions.first { it.type == WorkoutType.QUALITY }
        // O piso de 45 do longão ancora o corte; o restante cabe em 82 min.
        assertThat(quality.durationMin).isEqualTo(27)
        assertThat(quality.targets).isEqualTo(
            PrescriptionPolicy.targets(
                WorkoutType.QUALITY,
                profile,
                quality.durationMin,
                qualityKind = quality.qualityKind,
                structure = quality.structure,
            ),
        )
    }

    @Test
    fun `does not jump to the new availability`() {
        val availability = DayOfWeek.entries
            .filter { it != DayOfWeek.SUNDAY }
            .associateWith { 60 }
        val previous = previousWeek(completed = 4, total = 4)
        val plan = generator.generate(
            input(
                profile = profile(Experience.INTERMEDIATE, availability),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                previousWeek = previous,
                recentWeeks = listOf(previous),
                race = buildRace(),
            ),
        )

        // D2: no day is dropped to fit 127; the floors anchor the week at 155,
        // still far below the new 360 min availability.
        assertThat(plan.weeklyMinutes).isEqualTo(155)
        assertThat(plan.sessions).hasSize(6)
        assertThat(plan.rationale).contains(
            "você fez 120 min",
            "alvo de 127 min",
            "Semana mínima",
            "Esta semana: 155 min",
        )
        assertThat(plan.rationale).doesNotContain("permite mais dias")
    }

    @Test
    fun `maintains volume when the previous week is below eighty percent`() {
        val previous = previousWeek(completed = 2, total = 4)
        val plan = generator.generate(
            input(
                profile = profile(
                    Experience.INTERMEDIATE,
                    mapOf(
                        DayOfWeek.MONDAY to 40,
                        DayOfWeek.WEDNESDAY to 40,
                        DayOfWeek.FRIDAY to 40,
                        DayOfWeek.SUNDAY to 90,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                previousWeek = previous,
                recentWeeks = listOf(previous),
                race = buildRace(),
            ),
        )

        // Base 60 (2 de 4 sessões fortes), alvo mantido em 60; os pisos somam
        // 110 e a copy declara a semana mínima, sem prometer progressão (D2).
        assertThat(plan.weeklyMinutes).isEqualTo(110)
        assertThat(plan.rationale).contains(
            "alvo mantido em 60 min",
            "abaixo de 80%",
            "Esta semana: 110 min",
            "Semana mínima",
        )
        assertThat(plan.rationale).doesNotContain("+6%")
    }

    @Test
    fun `keeps the availability volume without a completed week`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    Experience.INTERMEDIATE,
                    mapOf(
                        DayOfWeek.MONDAY to 40,
                        DayOfWeek.WEDNESDAY to 40,
                        DayOfWeek.FRIDAY to 40,
                        DayOfWeek.SUNDAY to 90,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
            ),
        )

        // Semana sem histórico: 40 + 25 strides + 40 + 45 = 150 (C4-18).
        assertThat(plan.weeklyMinutes).isEqualTo(150)
        assertThat(plan.rationale).contains("ainda não há semana concluída")
        assertThat(plan.ruleIds).doesNotContain("R-PLAN-01")
        assertThat(plan.confidence).isEqualTo(DataConfidence.LOW)
    }

    @Test
    fun `does not grow during a deload week`() {
        val history = listOf(
            volumeWeek(monday.minusWeeks(3), List(4) { 30 }),
            volumeWeek(monday.minusWeeks(2), List(4) { 30 }),
            volumeWeek(monday.minusWeeks(1), List(4) { 30 }),
        )
        val previous = history.last()
        val plan = generator.generate(
            input(
                profile = profile(
                    Experience.INTERMEDIATE,
                    mapOf(
                        DayOfWeek.MONDAY to 40,
                        DayOfWeek.WEDNESDAY to 40,
                        DayOfWeek.FRIDAY to 40,
                        DayOfWeek.SUNDAY to 90,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                previousWeek = previous,
                recentWeeks = history,
            ),
        )

        assertThat(plan.weeklyMinutes).isLessThan(128)
        assertThat(plan.rationale).contains("sem aumento (descarga)")
        assertThat(plan.rationale).doesNotContain("+6%")
    }

    @Test
    fun `does not grow during the race week or the taper`() {
        val profile = profile(
            Experience.INTERMEDIATE,
            mapOf(
                DayOfWeek.MONDAY to 40,
                DayOfWeek.WEDNESDAY to 40,
                DayOfWeek.FRIDAY to 40,
                DayOfWeek.SUNDAY to 90,
            ),
        )
        val previous = previousWeek(completed = 4, total = 4)
        val raceWeek = generator.generate(
            input(
                profile = profile,
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                previousWeek = previous,
                recentWeeks = listOf(previous),
                race = RacePlan("race-1", RaceDistance.TEN_K, monday.plusDays(5)),
            ),
        )
        val taper = generator.generate(
            input(
                profile = profile,
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                previousWeek = previous,
                recentWeeks = listOf(previous),
                race = RacePlan("race-1", RaceDistance.TEN_K, monday.plusDays(10)),
            ),
        )

        assertThat(raceWeek.rationale).contains("sem aumento (prova)")
        assertThat(taper.rationale).contains("sem aumento (prova)")
        assertThat(raceWeek.rationale).doesNotContain("+6%")
        assertThat(taper.rationale).doesNotContain("+6%")
    }

    @Test
    fun `does not grow during post-race recovery`() {
        val previous = previousWeek(completed = 4, total = 4)
        val plan = generator.generate(
            input(
                profile = profile(
                    Experience.INTERMEDIATE,
                    mapOf(
                        DayOfWeek.MONDAY to 40,
                        DayOfWeek.WEDNESDAY to 40,
                        DayOfWeek.FRIDAY to 40,
                        DayOfWeek.SUNDAY to 90,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                previousWeek = previous,
                recentWeeks = listOf(previous),
                recovery = recovery(RaceDistance.TEN_K),
            ),
        )

        assertThat(plan.rationale).contains("sem aumento (recuperação após a prova)")
        assertThat(plan.rationale).doesNotContain("+6%")
    }

    @Test
    fun `does not grow with amber readiness`() {
        val previous = previousWeek(completed = 4, total = 4)
        val plan = generator.generate(
            input(
                profile = profile(
                    Experience.INTERMEDIATE,
                    mapOf(
                        DayOfWeek.MONDAY to 40,
                        DayOfWeek.WEDNESDAY to 40,
                        DayOfWeek.FRIDAY to 40,
                        DayOfWeek.SUNDAY to 90,
                    ),
                ),
                readiness = readiness(ReadinessLevel.AMBER, setOf(ReadinessFlag.NO_QUALITY)),
                load = load(1.0),
                previousWeek = previous,
                recentWeeks = listOf(previous),
            ),
        )

        // D2: the fit keeps every day and lands exactly on the maintained target.
        assertThat(plan.weeklyMinutes).isEqualTo(120)
        assertThat(plan.sessions).hasSize(4)
        assertThat(plan.rationale).contains("alvo mantido em 120 min", "prontidão não está alta")
    }

    @Test
    fun `does not grow with high ACWR or stale load`() {
        val previous = previousWeek(completed = 4, total = 4)
        val highAcwr = generator.generate(
            input(
                profile = profile(
                    Experience.INTERMEDIATE,
                    mapOf(
                        DayOfWeek.MONDAY to 40,
                        DayOfWeek.WEDNESDAY to 40,
                        DayOfWeek.FRIDAY to 40,
                        DayOfWeek.SUNDAY to 90,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.6),
                previousWeek = previous,
                recentWeeks = listOf(previous),
            ),
        )
        val staleLoad = generator.generate(
            input(
                profile = profile(
                    Experience.INTERMEDIATE,
                    mapOf(
                        DayOfWeek.MONDAY to 40,
                        DayOfWeek.WEDNESDAY to 40,
                        DayOfWeek.FRIDAY to 40,
                        DayOfWeek.SUNDAY to 90,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0, sourceFresh = false),
                previousWeek = previous,
                recentWeeks = listOf(previous),
            ),
        )

        assertThat(highAcwr.rationale).contains("carga recente fora da faixa")
        assertThat(staleLoad.rationale).contains("dados de carga insuficientes")
        // D2: no day is dropped; both weeks land exactly on the target.
        assertThat(highAcwr.weeklyMinutes).isEqualTo(120)
        assertThat(staleLoad.weeklyMinutes).isEqualTo(120)
        assertThat(highAcwr.sessions).hasSize(4)
        assertThat(staleLoad.sessions).hasSize(4)
    }

    @Test
    fun `caps the volume at the availability ceiling`() {
        val previous = previousWeek(completed = 4, total = 4)
        val plan = generator.generate(
            input(
                profile = profile(
                    Experience.INTERMEDIATE,
                    mapOf(
                        DayOfWeek.MONDAY to 30,
                        DayOfWeek.WEDNESDAY to 30,
                        DayOfWeek.SATURDAY to 40,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                previousWeek = previous,
                recentWeeks = listOf(previous),
            ),
        )

        // O longão de 40 é o mais longo que a agenda permite (piso 45 não cabe):
        // 25 strides + 30 fácil + 40 = 95, o teto real da disponibilidade (C4-18).
        assertThat(plan.weeklyMinutes).isEqualTo(95)
        assertThat(plan.rationale).contains("limitado pela sua disponibilidade em 95 min")
        assertThat(plan.ruleIds).contains("R-PLAN-01")
    }

    @Test
    fun `an older completed week sets a bounded base`() {
        val previous = previousWeek(completed = 2, total = 4)
        val older = volumeWeek(monday.minusWeeks(2), List(5) { 40 })
        val plan = generator.generate(
            input(
                profile = profile(
                    Experience.INTERMEDIATE,
                    mapOf(
                        DayOfWeek.MONDAY to 40,
                        DayOfWeek.WEDNESDAY to 40,
                        DayOfWeek.FRIDAY to 40,
                        DayOfWeek.SUNDAY to 90,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                previousWeek = previous,
                recentWeeks = listOf(previous, older),
            ),
        )

        assertThat(plan.rationale).contains("você fez 200 min")
        // C4-18: o teto agora é a disponibilidade com o longão de 45 e o
        // strides de 25 no lugar de um fácil 40: 40 + 25 + 40 + 45 = 150 min.
        assertThat(plan.weeklyMinutes).isEqualTo(150)
        assertThat(plan.rationale).contains("limitado pela sua disponibilidade em 150 min")
    }

    private fun volumeReference(weekStart: LocalDate, strongMinutes: Int) = VolumeReference(
        weekStart = weekStart,
        plannedMinutes = strongMinutes,
        executedMinutes = strongMinutes,
        strongMinutes = strongMinutes,
        strongSessions = 4,
        plannedSessions = 4,
        createdOn = weekStart,
        specialWeek = false,
    )

    /** ADR 0103: a week known only through imported activities, before any app plan. */
    private fun importedVolumeReference(weekStart: LocalDate, strongMinutes: Int, strongSessions: Int) =
        VolumeReference(
            weekStart = weekStart,
            plannedMinutes = null,
            executedMinutes = strongMinutes,
            strongMinutes = strongMinutes,
            strongSessions = strongSessions,
            plannedSessions = 0,
            createdOn = null,
            specialWeek = false,
        )

    private fun volumeWeek(weekStart: LocalDate, durations: List<Int>): WeeklyPlan {
        val sessions = durations.mapIndexed { index, minutes ->
            PlannedSession(
                date = weekStart.plusDays(index.toLong()),
                type = WorkoutType.EASY,
                title = "Fácil",
                durationMin = minutes,
                rationale = "Base.",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
                status = SessionStatus.DONE,
                completionEvidence = CompletionEvidence.ACTIVITY,
                activityId = "previous-$index",
            )
        }
        return WeeklyPlan(
            weekStart = weekStart,
            sessions = sessions,
            weeklyMinutes = durations.sum(),
            longRunMinutes = null,
            qualityCount = 0,
            rationale = "Semana anterior.",
            confidence = DataConfidence.MEDIUM,
            ruleIds = listOf("R-ZONE-01"),
            evidenceIds = listOf("EV-SEILER-2010"),
        )
    }

    private fun previousWeek(
        completed: Int,
        total: Int,
        evidence: CompletionEvidence = CompletionEvidence.ACTIVITY,
    ): WeeklyPlan {
        val previousMonday = monday.minusWeeks(1)
        val sessions = (0 until total).map { index ->
            val done = index < completed
            PlannedSession(
                date = previousMonday.plusDays(index.toLong()),
                type = WorkoutType.EASY,
                title = "Fácil",
                durationMin = 30,
                rationale = "Base.",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
                status = if (done) SessionStatus.DONE else SessionStatus.PLANNED,
                completionEvidence = if (done) evidence else null,
                activityId = if (done && evidence == CompletionEvidence.ACTIVITY) "previous-$index" else null,
            )
        }
        return WeeklyPlan(
            weekStart = previousMonday,
            sessions = sessions,
            weeklyMinutes = sessions.sumOf { it.durationMin ?: 0 },
            longRunMinutes = null,
            qualityCount = 0,
            rationale = "Semana anterior.",
            confidence = DataConfidence.MEDIUM,
            ruleIds = listOf("R-ZONE-01"),
            evidenceIds = listOf("EV-SEILER-2010"),
        )
    }

    private fun adjacent(a: DayOfWeek, b: DayOfWeek): Boolean {
        val diff = kotlin.math.abs(a.value - b.value)
        return diff == 1 || diff == 6
    }

    private fun sundayLongWeek(weekStart: LocalDate): WeeklyPlan {
        val sessions = listOf(
            PlannedSession(
                date = weekStart,
                type = WorkoutType.EASY,
                title = "Rodagem",
                durationMin = 30,
                rationale = "Base.",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
            ),
            PlannedSession(
                date = weekStart.plusDays(6),
                type = WorkoutType.LONG,
                title = "Longão",
                durationMin = 60,
                rationale = "Longão em ritmo fácil.",
                ruleIds = listOf("R-PLAN-03"),
                evidenceIds = listOf("EV-PFITZINGER-2008"),
                status = SessionStatus.DONE,
                completionEvidence = CompletionEvidence.ACTIVITY,
                activityId = "long-$weekStart",
            ),
        )
        return WeeklyPlan(
            weekStart = weekStart,
            sessions = sessions,
            weeklyMinutes = 90,
            longRunMinutes = 60,
            qualityCount = 0,
            rationale = "Semana anterior.",
            confidence = DataConfidence.MEDIUM,
            ruleIds = listOf("R-PLAN-03"),
            evidenceIds = listOf("EV-PFITZINGER-2008"),
        )
    }

    @Test
    fun `never creates a session on or after the race date in the same week`() {
        val profile = profile(
            experience = Experience.BEGINNER,
            availability = mapOf(
                DayOfWeek.MONDAY to 40,
                DayOfWeek.WEDNESDAY to 40,
                DayOfWeek.SATURDAY to 90,
            ),
        )
        val plan = generator.generate(
            input(
                profile = profile,
                readiness = readiness(ReadinessLevel.GREEN),
                race = RacePlan("race-1", RaceDistance.TEN_K, monday.plusDays(5)),
            ),
        )

        assertThat(plan.sessions.map { it.date }).containsExactly(monday, monday.plusDays(2))
        assertThat(plan.sessions).noneMatch { it.date.isAfter(monday.plusDays(4)) }
        assertThat(plan.rationale).contains("Dias de prova não recebem sessão de treino")
        assertThat(plan.ruleIds).contains("R-PLAN-05", "R-PLAN-10")
    }

    @Test
    fun `keeps a micro-dose inside the cutoff instead of zero quality in the race week`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val profile = profile(Experience.INTERMEDIATE, availability)
        val outsideCutoff = generator.generate(
            input(
                profile = profile,
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                race = RacePlan("race-1", RaceDistance.TEN_K, monday.plusDays(12)),
            ),
        )
        val insideCutoff = generator.generate(
            input(
                profile = profile,
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                race = RacePlan("race-1", RaceDistance.TEN_K, monday.plusDays(10)),
            ),
        )

        assertThat(outsideCutoff.sessions.filter { it.type == WorkoutType.QUALITY }).isNotEmpty
        // R-PLAN-05/10 v2: dentro do corte vale 1 micro-dose ≤25 min, nunca zero.
        val micro = insideCutoff.sessions.filter { it.type == WorkoutType.QUALITY }
        assertThat(micro).hasSize(1)
        assertThat(micro.single().title).isEqualTo("Acelerações curtas")
        assertThat(micro.single().durationMin).isEqualTo(25)
        assertThat(insideCutoff.ruleIds).contains("R-PLAN-05", "R-PLAN-10")
    }

    @Test
    fun `a full taper week without history keeps the reduced floor`() {
        val profile = profile(
            experience = Experience.BEGINNER,
            availability = mapOf(DayOfWeek.MONDAY to 40),
        )
        val plan = generator.generate(
            input(
                profile = profile,
                readiness = readiness(ReadinessLevel.GREEN),
                race = RacePlan("race-1", RaceDistance.TEN_K, monday.plusDays(14)),
            ),
        )

        // Monday is D-14 (inside taper, outside the 10-day cutoff): the long
        // run keeps the reduced floor of 30 min and says the floor is reduced.
        val mondaySession = plan.sessions.single()
        assertThat(mondaySession.type).isEqualTo(WorkoutType.LONG)
        assertThat(mondaySession.durationMin).isEqualTo(30)
        assertThat(mondaySession.title).isEqualTo("Corrida mais longa")
        assertThat(mondaySession.rationale)
            .contains("semana reduzida encurta a sessão para 30 min", "piso de 45 min volta")
        assertThat(plan.rationale).contains("Semana de prova sem histórico")
        assertThat(plan.rationale).doesNotContain("média das 3 semanas")
    }

    @Test
    fun `quality copy fits a 25 minute session and avoids zone codes`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(
                        DayOfWeek.MONDAY to 25,
                        DayOfWeek.WEDNESDAY to 40,
                        DayOfWeek.SATURDAY to 90,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                race = buildRace(),
            ),
        )

        val quality = plan.sessions.first { it.type == WorkoutType.QUALITY }
        assertThat(quality.durationMin).isEqualTo(25)
        assertThat(quality.title).isEqualTo("Ritmo forte")
        assertThat(quality.rationale).contains("Aqueça 10 min em ritmo leve")
        assertThat(quality.rationale).contains("Corra 10 min em ritmo forte sustentado")
        assertThat(quality.rationale).contains("Termine com 5 min em ritmo leve")
        assertThat(quality.rationale).doesNotContain("20 min")
        assertThat(quality.rationale).doesNotContain("Z3–Z4")
    }

    @Test
    fun `quality copy fits a 45 minute session`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(
                        DayOfWeek.MONDAY to 45,
                        DayOfWeek.WEDNESDAY to 40,
                        DayOfWeek.SATURDAY to 90,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                race = buildRace(),
            ),
        )

        val quality = plan.sessions.first { it.type == WorkoutType.QUALITY }
        assertThat(quality.durationMin).isEqualTo(45)
        assertThat(quality.rationale).contains("Corra 20 min em ritmo forte sustentado")
        assertThat(quality.rationale).contains("Complete os 10 min restantes em ritmo leve")
    }

    @Test
    fun `advanced quality scales repetitions with the session duration`() {
        fun qualityFor(minutes: Int): PlannedSession {
            val plan = generator.generate(
                input(
                    profile = profile(
                        experience = Experience.ADVANCED,
                        availability = mapOf(
                            DayOfWeek.MONDAY to minutes,
                            DayOfWeek.WEDNESDAY to 40,
                            DayOfWeek.SATURDAY to 90,
                        ),
                    ),
                    readiness = readiness(ReadinessLevel.GREEN),
                    load = load(1.0),
                    race = buildRace(),
                ),
            )
            return plan.sessions.first { it.type == WorkoutType.QUALITY }
        }

        val short = qualityFor(25)
        val long = qualityFor(45)

        assertThat(short.title).isEqualTo("Intervalado")
        assertThat(short.rationale).contains("Faça 2 × 3 min em ritmo de intervalado")
        assertThat(long.rationale).contains("Faça 6 × 3 min em ritmo de intervalado")
        assertThat(short.rationale).doesNotContain("trote")
    }

    @Test
    fun `tapered quality is shorter and explains the reduction`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(
                        DayOfWeek.MONDAY to 40,
                        DayOfWeek.WEDNESDAY to 40,
                        DayOfWeek.SATURDAY to 90,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                race = RacePlan("race-1", RaceDistance.TEN_K, monday.plusDays(12)),
            ),
        )

        val quality = plan.sessions.first { it.type == WorkoutType.QUALITY }
        assertThat(quality.durationMin).isEqualTo(25)
        assertThat(quality.title).isEqualTo("Acelerações curtas")
        assertThat(quality.qualityKind).isEqualTo(QualityKind.STRIDES_ONLY)
        assertThat(quality.rationale).contains("dose pequena", "Faça 6 × 20 s")
        assertThat(quality.ruleIds).contains("R-PLAN-05")
        // The taper micro-dose is effort-led; the old T/Z3–Z4 target was the
        // generic quality fallback, not a strides prescription.
        assertThat(quality.targets.zone).isNull()
        assertThat(quality.targets.rpe).isEqualTo(8)
        assertThat(quality.targets.primary).isEqualTo(TargetKind.RPE)
    }

    @Test
    fun `tapered quality that cannot shrink does not claim a reduction`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(
                        DayOfWeek.MONDAY to 25,
                        DayOfWeek.WEDNESDAY to 40,
                        DayOfWeek.SATURDAY to 90,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                race = RacePlan("race-1", RaceDistance.TEN_K, monday.plusDays(12)),
            ),
        )

        val quality = plan.sessions.first { it.type == WorkoutType.QUALITY }
        assertThat(quality.durationMin).isEqualTo(25)
        assertThat(quality.title).isEqualTo("Acelerações curtas")
        assertThat(quality.qualityKind).isEqualTo(QualityKind.STRIDES_ONLY)
        assertThat(quality.rationale).doesNotContain("bloco mais curto")
        assertThat(quality.rationale).contains("dose pequena", "Faça 6 × 20 s")
        assertThat(quality.ruleIds).contains("R-PLAN-05")
    }

    @Test
    fun `treadmill quality copy explains the option without zone codes`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(
                        DayOfWeek.MONDAY to 40,
                        DayOfWeek.WEDNESDAY to 40,
                        DayOfWeek.SATURDAY to 90,
                    ),
                    treadmillAccess = true,
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(1.0),
                race = buildRace(),
            ),
        )

        val quality = plan.sessions.first { it.type == WorkoutType.QUALITY }
        assertThat(quality.rationale).contains("Na esteira, se preferir")
        assertOneTreadmillRegime(quality.rationale)
        assertThat(quality.rationale).doesNotContain("Z3–Z4")
    }

    @Test
    fun `uses the 21 day marathon window`() {
        val profile = profile(
            experience = Experience.BEGINNER,
            availability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 60),
        )
        val target = monday.plusDays(20)
        val marathon = generator.generate(
            input(
                profile = profile,
                readiness = readiness(ReadinessLevel.GREEN),
                race = RacePlan("race-1", RaceDistance.MARATHON, target),
            ),
        )
        val tenK = generator.generate(
            input(
                profile = profile,
                readiness = readiness(ReadinessLevel.GREEN),
                race = RacePlan("race-2", RaceDistance.TEN_K, target),
            ),
        )

        // ADR 0066: without a three-week baseline the taper does not invent a
        // percentage; ADR 0067 keeps the first long run at the reduced floor
        // (30 min), which also caps the other sessions.
        assertThat(marathon.sessions.first { it.date == monday }.durationMin).isEqualTo(30)
        assertThat(tenK.sessions.first { it.date == monday }.durationMin).isEqualTo(40)
        assertThat(marathon.rationale).contains("Semana de prova sem histórico")
        assertThat(tenK.rationale).doesNotContain("Semana de prova sem histórico")
        assertThat(marathon.ruleIds).contains("R-PLAN-05")
        assertThat(tenK.ruleIds).doesNotContain("R-PLAN-05")
    }

    @Test
    fun `skips any other event date without a taper`() {
        val profile = profile(
            experience = Experience.BEGINNER,
            availability = mapOf(
                DayOfWeek.MONDAY to 40,
                DayOfWeek.TUESDAY to 40,
                DayOfWeek.THURSDAY to 90,
            ),
        )
        val plan = generator.generate(
            input(
                profile = profile,
                readiness = readiness(ReadinessLevel.GREEN),
                eventDates = setOf(monday.plusDays(2)),
            ),
        )

        assertThat(plan.sessions.map { it.date }).containsExactly(monday, monday.plusDays(1), monday.plusDays(3))
        // Segunda é o dia de strides do iniciante (EASY, 25 min, sem taper).
        assertThat(plan.sessions.first { it.date == monday }.durationMin).isEqualTo(25)
        assertThat(plan.sessions.first { it.date == monday }.title).isEqualTo("Acelerações curtas")
        assertThat(plan.ruleIds).doesNotContain("R-PLAN-05")
    }

    @Test
    fun `a persisted event stops the legacy goal from planning`() {
        val profile = profile(
            experience = Experience.BEGINNER,
            availability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 40),
        ).copy(
            goal = com.meucoach.core.model.TrainingGoal(
                type = com.meucoach.core.model.GoalType.FIVE_K,
                targetDate = monday.plusDays(10),
                targetDistanceM = 5_000.0,
            ),
        )
        val legacyPlan = generator.generate(
            input(
                profile = profile,
                readiness = readiness(ReadinessLevel.GREEN),
            ),
        )
        val eventPlan = generator.generate(
            input(
                profile = profile,
                readiness = readiness(ReadinessLevel.GREEN),
                eventDates = setOf(monday.plusDays(2)),
            ),
        )

        assertThat(legacyPlan.ruleIds).contains("R-PLAN-05")
        assertThat(eventPlan.ruleIds).doesNotContain("R-PLAN-05")
        assertThat(legacyPlan.rationale).contains("Semana de prova sem histórico")
        assertThat(eventPlan.rationale).doesNotContain("Semana de prova sem histórico")
    }

    @Test
    fun `post-race recovery blocks quality and the long run`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(
                        DayOfWeek.MONDAY to 50,
                        DayOfWeek.WEDNESDAY to 50,
                        DayOfWeek.FRIDAY to 50,
                        DayOfWeek.SATURDAY to 90,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0),
                recovery = recovery(RaceDistance.MARATHON),
            ),
        )

        assertThat(plan.qualityCount).isZero()
        assertThat(plan.longRunMinutes).isNull()
        assertThat(plan.sessions.map { it.type }).containsOnly(WorkoutType.EASY)
        assertThat(plan.rationale).contains("Recuperação após a prova: sessões curtas")
        assertThat(plan.ruleIds).contains("R-RACE-04")
    }

    @Test
    fun `caps easy sessions by recovery phase`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(
                        DayOfWeek.MONDAY to 50,
                        DayOfWeek.TUESDAY to 50,
                        DayOfWeek.WEDNESDAY to 50,
                        DayOfWeek.THURSDAY to 50,
                        DayOfWeek.FRIDAY to 50,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                recovery = recovery(RaceDistance.HALF_MARATHON),
            ),
        )

        assertThat(plan.sessions.map { it.durationMin }).containsExactly(30, 30, 30, 30, 30)
        assertThat(plan.sessions.map { it.title }).containsOnly("Recuperação: fácil e curto")
        assertThat(plan.sessions.all { "R-RACE-04" in it.ruleIds }).isTrue()
    }

    @Test
    fun `skips the long run when every available day is recovery`() {
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.TUESDAY to 40),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                recovery = recovery(RaceDistance.FIVE_K),
            ),
        )

        assertThat(plan.sessions.map { it.type }).containsExactly(WorkoutType.EASY, WorkoutType.EASY)
        assertThat(plan.longRunMinutes).isNull()
        assertThat(plan.weeklyMinutes).isEqualTo(60)
    }

    @Test
    fun `returns to normal training after the recovery window`() {
        // 5k agora tem janela de 3 dias: prova no sábado → seg/ter/qua em
        // recuperação, qui/sex livres. Qui recebe qualidade, sábado o longão.
        val postRace = RecoveryWindow(CompletedRace("race-1", RaceDistance.FIVE_K, monday.minusDays(2)))
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(
                        DayOfWeek.MONDAY to 40,
                        DayOfWeek.WEDNESDAY to 40,
                        DayOfWeek.THURSDAY to 40,
                        DayOfWeek.SATURDAY to 90,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0),
                recovery = postRace,
                race = buildRace(),
            ),
        )

        val mondaySession = plan.sessions.first { it.date == monday }
        assertThat(mondaySession.title).isEqualTo("Recuperação: fácil e curto")
        assertThat(mondaySession.durationMin).isEqualTo(30)
        assertThat(plan.sessions.none { it.date == monday.plusDays(1) }).isTrue()
        assertThat(plan.qualityCount).isEqualTo(1)
        // ADR 0045: o sábado de 90 recebe o piso de 45; a recuperação limita
        // segunda/terça e a qualidade cai na quarta.
        assertThat(plan.longRunMinutes).isEqualTo(45)
        assertThat(plan.rationale).contains("em parte da semana")
    }

    @Test
    fun `first week after a recovery week maintains volume without progression`() {
        // Semana anterior com R-RACE-04 terminou domingo; a semana alvo começa
        // segunda (gap 1 dia) → pós-recovery: mantém, sem +6%. A base vem da
        // semana útil anterior (recovery não é referência, ADR 0038).
        val recoveryWeek = previousWeek(completed = 4, total = 4).copy(
            ruleIds = listOf("R-ZONE-01", "R-RACE-04"),
        )
        val baseWeek = previousWeek(completed = 4, total = 4).copy(
            weekStart = monday.minusWeeks(2),
            createdOn = monday.minusWeeks(2),
            sessions = previousWeek(completed = 4, total = 4).sessions.map {
                it.copy(date = it.date.minusWeeks(1))
            },
        )
        val plan = generator.generate(
            input(
                profile = profile(
                    experience = Experience.INTERMEDIATE,
                    availability = mapOf(
                        DayOfWeek.MONDAY to 40,
                        DayOfWeek.TUESDAY to 40,
                        DayOfWeek.WEDNESDAY to 40,
                        DayOfWeek.THURSDAY to 40,
                        DayOfWeek.FRIDAY to 40,
                        DayOfWeek.SATURDAY to 90,
                    ),
                ),
                readiness = readiness(ReadinessLevel.GREEN),
                load = load(acwr = 1.0),
                previousWeek = recoveryWeek,
                recentWeeks = listOf(recoveryWeek, baseWeek),
            ),
        )

        assertThat(plan.ruleIds).contains("R-PLAN-01")
        assertThat(plan.rationale).contains("recuperação após a prova")
        assertThat(plan.rationale).doesNotContain("+6%")
    }

    private fun recovery(distance: RaceDistance): RecoveryWindow =
        RecoveryWindow(CompletedRace("race-1", distance, monday.minusDays(1)))

    @Suppress("DEPRECATION")
    private fun input(
        profile: AthleteProfile,
        readiness: ReadinessResult,
        load: LoadSnapshot? = null,
        weekStart: LocalDate = monday,
        today: LocalDate = weekStart,
        previousWeek: WeeklyPlan? = null,
        recentWeeks: List<WeeklyPlan> = emptyList(),
        race: RacePlan? = null,
        eventDates: Set<LocalDate> = emptySet(),
        recovery: RecoveryWindow? = null,
        dataIncomplete: Boolean = false,
        volumeReferences: List<VolumeReference>? = null,
        graduatedOn: LocalDate? = null,
    ) = WeeklyPlanInput(
        profile = profile,
        readiness = readiness,
        load = load,
        weekStart = weekStart,
        today = today,
        previousWeek = previousWeek,
        recentWeeks = recentWeeks,
        race = race,
        eventDates = eventDates,
        recovery = recovery,
        dataIncomplete = dataIncomplete,
        volumeReferences = volumeReferences,
        graduatedOn = graduatedOn,
    )

    private fun readiness(
        level: ReadinessLevel,
        flags: Set<ReadinessFlag> = emptySet(),
        confidence: DataConfidence = DataConfidence.HIGH,
    ) = ReadinessResult(
        score = when (level) {
            ReadinessLevel.GREEN -> 80
            ReadinessLevel.AMBER -> 55
            ReadinessLevel.RED -> 20
        },
        level = level,
        confidence = confidence,
        components = mapOf(ReadinessComponent.SUBJECTIVE to 80),
        missing = emptySet(),
        flags = flags,
    )

    /** ADR 0085 §2.4: speed at 1% XOR the RPE/incline range — never both. */
    private fun assertOneTreadmillRegime(rationale: String) {
        val hasSpeed = rationale.contains("km/h com inclinação de 1%")
        val hasInclineRange = rationale.contains("inclinação de 5% a 10%")
        assertThat(hasSpeed != hasInclineRange)
            .describedAs("exactly one treadmill regime in: $rationale")
            .isTrue()
    }

    private fun profile(
        experience: Experience = Experience.BEGINNER,
        availability: Map<DayOfWeek, Int> = mapOf(DayOfWeek.MONDAY to 40),
        treadmillAccess: Boolean = false,
        dayPreferences: SessionDayPreferences = SessionDayPreferences(),
    ) = AthleteProfile(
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
        dayPreferences = dayPreferences,
        treadmillAccess = treadmillAccess,
    )

    private fun load(
        acwr: Double?,
        daysWithLoad: Int = 12,
        sourceFresh: Boolean = true,
        subjectiveDaysInWindow: Int = 0,
        monotony: Double? = 1.2,
        strain: Double? = 400.0,
        daysWithoutData: Int = 0,
    ) = LoadSnapshot(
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
        coverage = coverage(
            daysWithLoad = daysWithLoad,
            sourceFresh = sourceFresh,
            daysWithoutData = daysWithoutData,
        ),
        subjectiveDaysInWindow = subjectiveDaysInWindow,
        strain = strain,
    )

    private fun buildRace(): RacePlan = RacePlan("race-1", RaceDistance.FIVE_K, monday.plusDays(34))

    private fun coverage(daysWithLoad: Int, sourceFresh: Boolean = true, daysWithoutData: Int = 0): LoadCoverage {
        val daysInWindow = 28
        val withoutData = if (sourceFresh) daysWithoutData else daysInWindow - daysWithLoad
        val daysWithoutActivity = if (sourceFresh) daysInWindow - daysWithLoad - withoutData else 0
        return LoadCoverage(
            daysInWindow = daysInWindow,
            daysWithLoad = daysWithLoad,
            daysWithoutActivity = daysWithoutActivity,
            daysWithoutData = withoutData,
            lastActivityAt = if (daysWithLoad > 0) java.time.Instant.parse("2026-10-30T10:00:00Z") else null,
            sourceFresh = sourceFresh,
        )
    }
}
