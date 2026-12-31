package com.meucoach.core.domain.replan

import com.meucoach.core.domain.load.LoadCoverage
import com.meucoach.core.domain.load.LoadSnapshot
import com.meucoach.core.domain.prescription.CompletedRace
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionPolicy
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.QualityKind
import com.meucoach.core.domain.prescription.RacePlan
import com.meucoach.core.domain.prescription.RecoveryWindow
import com.meucoach.core.domain.prescription.SessionClosureReason
import com.meucoach.core.domain.prescription.SessionRelocator
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.SessionSwapper
import com.meucoach.core.domain.prescription.SwapResult
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.VolumeReference
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WeeklyPlanGenerator
import com.meucoach.core.domain.prescription.WeeklyPlanInput
import com.meucoach.core.domain.prescription.WorkoutType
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
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

/**
 * R-01 contract: pure, deterministic replanning of the current week's future.
 *
 * Decisions approved for this delivery (A1/A2/A5/A6): keep `createdOn`, touch
 * only strictly future sessions, count eligible past `PLANNED` sessions without
 * closing them, and use 2 as the product threshold for T1.
 */
class PlanReplannerTest {
    private val planner = PlanReplanner()
    private val generator = WeeklyPlanGenerator()
    private val monday = LocalDate.of(2026, 11, 2)
    private val tuesday = monday.plusDays(1)
    private val wednesday = monday.plusDays(2)
    private val thursday = monday.plusDays(3)
    private val friday = monday.plusDays(4)
    private val saturday = monday.plusDays(5)
    private val sunday = monday.plusDays(6)

    // --- T1: missed eligible sessions -------------------------------------

    @Test
    fun `suggests a revision when two eligible past sessions were missed`() {
        val current = planOf(
            session(monday, WorkoutType.QUALITY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(saturday, WorkoutType.LONG, 34),
        )

        val result = planner.evaluate(input(current, today = thursday))

        val suggested = result as ReplanResult.Suggest
        assertThat(suggested.suggestion.trigger).isEqualTo(ReplanTrigger.MISSED_SESSIONS)
        assertThat(suggested.suggestion.missedTrainableCount).isEqualTo(2)
        assertThat(suggested.suggestion.expectedVersion).isEqualTo(1)
        assertThat(suggested.candidate.createdOn).isEqualTo(monday)
        assertThat(suggested.candidate.sessions.first { it.date == monday }).isEqualTo(current.sessions[0])
        assertThat(suggested.candidate.sessions.first { it.date == wednesday }).isEqualTo(current.sessions[1])
        assertThat(suggested.candidate.sessions.map { it.date })
            .containsExactly(monday, wednesday, saturday)
        assertThat(suggested.candidate.sessions.first { it.date == saturday }.durationMin).isEqualTo(45)
        assertThat(suggested.candidate.weeklyMinutes).isEqualTo(125)
        assertThat(suggested.candidate.ruleIds).contains("R-PLAN-03")
        assertThat(suggested.candidate.ruleIds).doesNotContain("R-PLAN-09")
        assertThat(suggested.suggestion.ruleIds).isNotEmpty
        assertThat(suggested.suggestion.rationale).contains("sem repor")
    }

    @Test
    fun `one missed session stays below the product threshold`() {
        val current = planOf(
            session(monday, WorkoutType.QUALITY, 40),
            session(
                wednesday,
                WorkoutType.EASY,
                40,
                status = SessionStatus.DONE,
                completionEvidence = CompletionEvidence.ACTIVITY,
                activityId = "activity-wed",
            ),
            session(saturday, WorkoutType.LONG, 34),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = thursday,
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    profile(defaultAvailability()).weeklyAvailability,
                ),
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
        assertThat((result as ReplanResult.NoChange).reason).contains("Nenhum desvio")
    }

    @Test
    fun `uses the configured threshold as a product parameter`() {
        val current = planOf(
            session(monday, WorkoutType.QUALITY, 40),
            session(
                wednesday,
                WorkoutType.EASY,
                40,
                status = SessionStatus.DONE,
                completionEvidence = CompletionEvidence.ACTIVITY,
                activityId = "activity-wed",
            ),
            session(saturday, WorkoutType.LONG, 34),
        )

        val result = planner.evaluate(
            input(current, today = thursday, missedSessionThreshold = 1),
        )

        val suggested = result as ReplanResult.Suggest
        assertThat(suggested.suggestion.missedTrainableCount).isEqualTo(1)
    }

    @Test
    fun `does not count missing days before the plan creation date`() {
        val current = planOf(
            session(monday, WorkoutType.QUALITY, 40),
            session(tuesday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(saturday, WorkoutType.LONG, 34),
            createdOn = wednesday,
        )

        val result = planner.evaluate(input(current, today = thursday))

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
    }

    @Test
    fun `does not count rest days or past dates marked non-trainable`() {
        val current = planOf(
            session(monday, WorkoutType.REST, 0),
            session(wednesday, WorkoutType.EASY, 40),
            session(thursday, WorkoutType.EASY, 40),
            session(saturday, WorkoutType.LONG, 34),
        )

        val result = planner.evaluate(
            input(current, today = friday, nonTrainablePastDates = setOf(thursday)),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
    }

    @Test
    fun `does not count sessions closed as illness`() {
        val current = planOf(
            session(
                monday,
                WorkoutType.QUALITY,
                40,
                status = SessionStatus.CLOSED,
                closureReason = SessionClosureReason.ILLNESS_OR_INJURY,
            ),
            session(
                wednesday,
                WorkoutType.EASY,
                40,
                status = SessionStatus.CLOSED,
                closureReason = SessionClosureReason.ILLNESS_OR_INJURY,
            ),
            session(saturday, WorkoutType.LONG, 34),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = friday,
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    profile(defaultAvailability()).weeklyAvailability,
                ),
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
        assertThat((result as ReplanResult.NoChange).reason).contains("Nenhum desvio")
    }

    // --- T2: availability -------------------------------------------------

    @Test
    fun `availability change replaces only strictly future planned sessions`() {
        val oldAvailability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.THURSDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val newAvailability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val current = planOf(
            session(monday, WorkoutType.QUALITY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(thursday, WorkoutType.EASY, 40),
            session(saturday, WorkoutType.LONG, 51),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = wednesday,
                trigger = ReplanTrigger.AVAILABILITY_CHANGED,
                profile = profile(newAvailability),
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    WeeklyAvailability(oldAvailability),
                ),
            ),
        )

        val suggested = result as ReplanResult.Suggest
        assertThat(suggested.suggestion.trigger).isEqualTo(ReplanTrigger.AVAILABILITY_CHANGED)
        assertThat(suggested.suggestion.expectedAvailabilityHash)
            .isEqualTo(PlanReplanner.availabilityHash(WeeklyAvailability(oldAvailability)))
        assertThat(suggested.suggestion.availabilityHash)
            .isEqualTo(PlanReplanner.availabilityHash(WeeklyAvailability(newAvailability)))
        assertThat(suggested.candidate.sessions.first { it.date == monday })
            .isEqualTo(current.sessions.first { it.date == monday })
        assertThat(suggested.candidate.sessions.first { it.date == wednesday })
            .isEqualTo(current.sessions.first { it.date == wednesday })
        assertThat(suggested.candidate.sessions.map { it.date }).doesNotContain(thursday)
        val fridaySession = suggested.candidate.sessions.first { it.date == friday }
        assertThat(fridaySession.type).isEqualTo(WorkoutType.EASY)
        assertThat(suggested.candidate.sessions.first { it.date == saturday }.durationMin).isEqualTo(45)
    }

    @Test
    fun `unknown availability hash only establishes the baseline`() {
        val newAvailability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.THURSDAY to 40)
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.EASY, 40),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = tuesday,
                trigger = ReplanTrigger.AVAILABILITY_CHANGED,
                profile = profile(newAvailability),
                currentAvailabilityHash = null,
            ),
        )

        val noChange = result as ReplanResult.NoChange
        assertThat(noChange.reason).contains("referência")
        assertThat(noChange.availabilityHash)
            .isEqualTo(PlanReplanner.availabilityHash(WeeklyAvailability(newAvailability)))
    }

    @Test
    fun `equal availability hash does not trigger a revision`() {
        val availability = mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 40, DayOfWeek.SATURDAY to 90)
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(saturday, WorkoutType.LONG, 34),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = tuesday,
                trigger = ReplanTrigger.AVAILABILITY_CHANGED,
                profile = profile(availability),
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    WeeklyAvailability(availability),
                ),
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
        assertThat((result as ReplanResult.NoChange).reason).contains("Nenhum desvio")
    }

    @Test
    fun `does not increase future volume when availability grows`() {
        val oldAvailability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val newAvailability = oldAvailability + (DayOfWeek.THURSDAY to 40)
        val current = planOf(
            session(monday, WorkoutType.QUALITY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(saturday, WorkoutType.LONG, 34),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = wednesday,
                trigger = ReplanTrigger.AVAILABILITY_CHANGED,
                profile = profile(newAvailability),
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    WeeklyAvailability(oldAvailability),
                ),
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
        assertThat((result as ReplanResult.NoChange).reason).contains("volume")
    }

    @Test
    fun `availability change during taper keeps the micro dose revision`() {
        // The generator is allowed to keep one STRIDES_ONLY micro-dose inside the
        // conservative cutoff; the replanner must not reject its own candidate
        // as a normal strong session.
        val raceDay = sunday.plusWeeks(1)
        val oldAvailability = mapOf(
            DayOfWeek.TUESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SUNDAY to 60,
        )
        val newAvailability = mapOf(
            DayOfWeek.MONDAY to 60,
            DayOfWeek.WEDNESDAY to 60,
            DayOfWeek.THURSDAY to 40,
            DayOfWeek.SATURDAY to 60,
        )
        val current = planOf(
            session(tuesday, WorkoutType.EASY, 20),
            session(
                friday,
                WorkoutType.QUALITY,
                25,
                title = "Acelerações curtas",
                qualityKind = QualityKind.STRIDES_ONLY,
            ),
            session(sunday, WorkoutType.LONG, 30),
            createdOn = monday.minusDays(1),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                trigger = ReplanTrigger.AVAILABILITY_CHANGED,
                profile = profile(newAvailability),
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    WeeklyAvailability(oldAvailability),
                ),
                volumeReferences = volumeHistory(),
                race = RacePlan("race-1", RaceDistance.FIVE_K, raceDay),
                eventDates = setOf(raceDay),
            ),
        )

        val suggested = result as ReplanResult.Suggest
        assertThat(suggested.candidate.sessions)
            .anyMatch { it.type == WorkoutType.QUALITY && it.qualityKind == QualityKind.STRIDES_ONLY }
        assertThat(suggested.candidate.sessions.none { it.date == raceDay }).isTrue()
    }

    // --- T3 and semantic equality -----------------------------------------

    @Test
    fun `user request replans when the future changes`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val current = generatedPlan(profile(availability), today = monday)

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile(availability, thresholdPace = 330),
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    WeeklyAvailability(availability),
                ),
            ),
        )

        val suggested = result as ReplanResult.Suggest
        assertThat(suggested.suggestion.trigger).isEqualTo(ReplanTrigger.USER_REQUEST)
        val currentEasy = current.sessions.first { it.date == wednesday }
        val candidateEasy = suggested.candidate.sessions.first { it.date == wednesday }
        assertThat(candidateEasy.type).isEqualTo(currentEasy.type)
        assertThat(candidateEasy.durationMin).isEqualTo(currentEasy.durationMin)
        assertThat(candidateEasy.targets).isNotEqualTo(currentEasy.targets)
    }

    @Test
    fun `user request detects a rule change in future qualities`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SUNDAY to 90,
        )
        val previousWeek = completedPreviousWeek()
        val current = generatedPlan(
            profile(availability),
            today = monday,
            previousWeek = previousWeek,
            race = buildRace(),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile(availability, treadmillAccess = true),
                previousWeek = previousWeek,
                race = buildRace(),
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    WeeklyAvailability(availability),
                ),
            ),
        )

        val suggested = result as ReplanResult.Suggest
        val qualityDate = current.sessions.first { it.type == WorkoutType.QUALITY }.date
        val currentQuality = current.sessions.first {
            it.date == qualityDate && it.type == WorkoutType.QUALITY
        }
        val candidateQuality = suggested.candidate.sessions.first {
            it.date == qualityDate && it.type == WorkoutType.QUALITY
        }
        assertThat(currentQuality.ruleIds).doesNotContain("R-PLAN-08")
        assertThat(candidateQuality.ruleIds).contains("R-PLAN-08")
    }

    @Test
    fun `user request with an identical future returns no change`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val current = generatedPlan(profile(availability), today = monday)

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile(availability),
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    WeeklyAvailability(availability),
                ),
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
        assertThat((result as ReplanResult.NoChange).reason).contains("já está")
    }

    @Test
    fun `a manual swap is replaced by the suggested revision`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val generated = generatedPlan(profile(availability), today = monday)
        val swapped = SessionSwapper.swap(generated, wednesday, saturday, today = monday) as SwapResult.Applied
        assertThat(swapped.plan.sessions.first { it.date == wednesday }.type).isEqualTo(WorkoutType.LONG)

        val result = planner.evaluate(
            input(
                current = swapped.plan,
                today = monday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile(availability),
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    WeeklyAvailability(availability),
                ),
            ),
        )

        val suggested = result as ReplanResult.Suggest
        assertThat(suggested.candidate.sessions.first { it.date == wednesday }.type)
            .isEqualTo(WorkoutType.EASY)
        assertThat(suggested.candidate.sessions.first { it.date == saturday }.type)
            .isEqualTo(WorkoutType.LONG)
    }

    @Test
    fun `does not move a missed quality into the future`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.THURSDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val current = generatedPlan(profile(availability), today = monday, race = buildRace())

        val result = planner.evaluate(
            input(
                current = current,
                today = tuesday,
                profile = profile(availability),
                race = buildRace(),
                missedSessionThreshold = 1,
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    WeeklyAvailability(availability),
                ),
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
        // C4-18: o futuro vigente ficou mais leve (quarta virou strides de 25);
        // o candidato regenerado sem espaço para strides o supera, então a
        // guarda de volume (checada antes, ordem pré-existente) dispara. A
        // invariante segue: nenhuma qualidade movida para o futuro.
        assertThat((result as ReplanResult.NoChange).reason)
            .contains("não pode aumentar o volume futuro")
    }

    @Test
    fun `does not add a future quality beyond the current future intent`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        // Created when load was not trusted: the week had no quality.
        val current = generatedPlan(
            profile(availability),
            today = monday,
            load = null,
            race = buildRace(),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = tuesday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile(availability),
                load = knownLoad(),
                race = buildRace(),
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
        // C4-18: mesmo mecanismo do teste acima — o futuro vigente com strides
        // é mais leve que o candidato regenerado, então a guarda de volume
        // dispara antes da de qualidade. A invariante segue: nada adicionado.
        assertThat((result as ReplanResult.NoChange).reason)
            .contains("não pode aumentar o volume futuro")
    }

    // --- Merged-week guardrails -------------------------------------------

    @Test
    fun `counts completed sessions against the weekly quality limit`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.TUESDAY to 40,
            DayOfWeek.WEDNESDAY to 90,
            DayOfWeek.THURSDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SUNDAY to 40,
        )
        val current = planOf(
            session(
                monday,
                WorkoutType.QUALITY,
                40,
                status = SessionStatus.DONE,
                completionEvidence = CompletionEvidence.ACTIVITY,
                activityId = "activity-mon",
            ),
            session(tuesday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.LONG, 69),
            session(thursday, WorkoutType.EASY, 40),
            session(friday, WorkoutType.QUALITY, 40),
            session(sunday, WorkoutType.EASY, 40),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = tuesday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile(availability),
                previousWeek = completedPreviousWeek(),
                race = buildRace(),
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
        assertThat((result as ReplanResult.NoChange).reason).contains("2 treinos fortes")
    }

    @Test
    fun `rejects a future long run adjacent to a completed quality`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.TUESDAY to 90,
            DayOfWeek.THURSDAY to 40,
            DayOfWeek.SATURDAY to 40,
        )
        val current = planOf(
            session(
                monday,
                WorkoutType.QUALITY,
                40,
                status = SessionStatus.DONE,
                completionEvidence = CompletionEvidence.ACTIVITY,
                activityId = "activity-mon",
            ),
            session(tuesday, WorkoutType.EASY, 40),
            session(thursday, WorkoutType.EASY, 40),
            session(saturday, WorkoutType.EASY, 40),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile(availability),
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
        assertThat((result as ReplanResult.NoChange).reason).contains("nem ao lado")
    }

    @Test
    fun `rejects a future quality adjacent to a completed quality`() {
        val oldAvailability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.TUESDAY to 40,
            DayOfWeek.THURSDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val newAvailability = mapOf(
            DayOfWeek.TUESDAY to 40,
            DayOfWeek.THURSDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val current = planOf(
            session(
                monday,
                WorkoutType.QUALITY,
                40,
                status = SessionStatus.DONE,
                completionEvidence = CompletionEvidence.ACTIVITY,
                activityId = "activity-mon",
            ),
            session(tuesday, WorkoutType.EASY, 40),
            session(thursday, WorkoutType.EASY, 40),
            session(saturday, WorkoutType.LONG, 34),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                trigger = ReplanTrigger.AVAILABILITY_CHANGED,
                profile = profile(newAvailability),
                race = buildRace(),
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    WeeklyAvailability(oldAvailability),
                ),
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
        assertThat((result as ReplanResult.NoChange).reason).contains("dias consecutivos")
    }

    @Test
    fun `done long run does not block the replan with a phantom second long run`() {
        val availability = mapOf(
            DayOfWeek.TUESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SUNDAY to 40,
        )
        val current = planOf(
            session(
                tuesday,
                WorkoutType.LONG,
                34,
                status = SessionStatus.DONE,
                completionEvidence = CompletionEvidence.ACTIVITY,
                activityId = "activity-tue",
            ),
            session(friday, WorkoutType.EASY, 40),
            session(sunday, WorkoutType.EASY, 40),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = thursday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile(availability),
            ),
        )

        if (result is ReplanResult.NoChange) {
            assertThat(result.reason).doesNotContain("único longão")
        } else {
            val candidate = (result as ReplanResult.Suggest).candidate
            assertThat(candidate.sessions.count { it.type == WorkoutType.LONG }).isEqualTo(1)
            assertThat(
                candidate.sessions.filter { it.date.isAfter(thursday) }.none {
                    it.type == WorkoutType.LONG
                },
            ).isTrue()
        }
    }

    @Test
    fun `still rejects when two long runs were already done`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 90,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val current = planOf(
            session(
                monday,
                WorkoutType.LONG,
                90,
                status = SessionStatus.DONE,
                completionEvidence = CompletionEvidence.ACTIVITY,
                activityId = "activity-mon",
            ),
            session(
                wednesday,
                WorkoutType.LONG,
                40,
                status = SessionStatus.DONE,
                completionEvidence = CompletionEvidence.ACTIVITY,
                activityId = "activity-wed",
            ),
            session(saturday, WorkoutType.EASY, 40),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = thursday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile(availability),
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
        assertThat((result as ReplanResult.NoChange).reason).contains("longão")
    }

    @Test
    fun `protects completed and closed future sessions`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val closed = session(
            friday,
            WorkoutType.EASY,
            40,
            status = SessionStatus.CLOSED,
            closureReason = SessionClosureReason.ILLNESS_OR_INJURY,
        )
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            closed,
            session(saturday, WorkoutType.LONG, 40),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = wednesday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile(availability),
            ),
        )

        val suggested = result as ReplanResult.Suggest
        assertThat(suggested.candidate.sessions.first { it.date == friday }).isEqualTo(closed)
        assertThat(suggested.candidate.sessions.first { it.date == saturday }.durationMin)
            .isEqualTo(45)
    }

    @Test
    fun `does not replan a week other than the current one`() {
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            createdOn = monday,
        ).copy(weekStart = monday.minusWeeks(1))

        val result = planner.evaluate(input(current, today = monday, trigger = ReplanTrigger.USER_REQUEST))

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
        assertThat((result as ReplanResult.NoChange).reason).contains("semana vigente")
    }

    @Test
    fun `returns no change when there are no future days`() {
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(saturday, WorkoutType.LONG, 34),
        )

        val result = planner.evaluate(input(current, today = sunday, trigger = ReplanTrigger.USER_REQUEST))

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
        assertThat((result as ReplanResult.NoChange).reason).contains("dias futuros")
    }

    @Test
    fun `returns no change without configured availability`() {
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.EASY, 40),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = tuesday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile(emptyMap()),
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
        assertThat((result as ReplanResult.NoChange).reason).contains("disponibilidade")
    }

    @Test
    fun `returns no change without any planned week`() {
        val current = planOf()

        val result = planner.evaluate(input(current, today = wednesday, trigger = ReplanTrigger.USER_REQUEST))

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
        assertThat((result as ReplanResult.NoChange).reason).contains("dias futuros")
    }

    // --- Determinism and hashes -------------------------------------------

    @Test
    fun `is deterministic and exposes the hashes used by the suggestion`() {
        val current = planOf(
            session(monday, WorkoutType.QUALITY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(saturday, WorkoutType.LONG, 34),
        )
        val replanInput = input(current, today = thursday)

        val first = planner.evaluate(replanInput) as ReplanResult.Suggest
        val second = planner.evaluate(replanInput) as ReplanResult.Suggest

        assertThat(second).isEqualTo(first)
        assertThat(first.suggestion.expectedInputsHash).isEqualTo(PlanReplanner.inputsHash(replanInput))
        assertThat(first.suggestion.expectedInputsHash).isNotBlank()
        assertThat(first.suggestion.availabilityHash)
            .isEqualTo(PlanReplanner.availabilityHash(profile(defaultAvailability()).weeklyAvailability))
    }

    @Test
    fun `availability hash is order independent and changes with the minutes`() {
        val ordered = WeeklyAvailability(
            linkedMapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 40),
        )
        val shuffled = WeeklyAvailability(
            linkedMapOf(DayOfWeek.WEDNESDAY to 40, DayOfWeek.MONDAY to 40),
        )
        val changed = WeeklyAvailability(
            linkedMapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 45),
        )

        assertThat(PlanReplanner.availabilityHash(ordered))
            .isEqualTo(PlanReplanner.availabilityHash(shuffled))
        assertThat(PlanReplanner.availabilityHash(changed))
            .isNotEqualTo(PlanReplanner.availabilityHash(ordered))
    }

    // --- T4: planning fingerprint and temporal context ---------------------

    @Test
    fun `a changed planning profile suggests a revision and cites R-PLAN-09`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SUNDAY to 90,
        )
        val previousWeek = completedPreviousWeek()
        val original = profile(availability)
        val current = generatedPlan(
            original,
            today = monday,
            previousWeek = previousWeek,
            race = buildRace(),
        )
        val changedProfile = profile(availability, treadmillAccess = true)
        val originalFingerprint = PlanningFingerprints.of(original)

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                profile = changedProfile,
                previousWeek = previousWeek,
                race = buildRace(),
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    WeeklyAvailability(availability),
                ),
                currentEvaluatedFingerprintVersion = originalFingerprint.version,
                currentEvaluatedFingerprint = originalFingerprint.hash,
                currentTemporalContextHash = PlanningFingerprints.temporalContextHash(original),
            ),
        )

        val suggested = result as ReplanResult.Suggest
        assertThat(suggested.suggestion.trigger).isEqualTo(ReplanTrigger.PROFILE_CHANGED)
        assertThat(suggested.suggestion.causes).contains(ReplanCause.PROFILE_CHANGED)
        assertThat(suggested.suggestion.ruleIds).contains("R-PLAN-09")
        assertThat(suggested.suggestion.expectedFingerprintVersion)
            .isEqualTo(PlanningFingerprints.VERSION)
        assertThat(suggested.suggestion.expectedFingerprint)
            .isEqualTo(PlanningFingerprints.of(changedProfile).hash)
        assertThat(suggested.suggestion.expectedTemporalContextHash)
            .isEqualTo(PlanningFingerprints.temporalContextHash(changedProfile))
        assertThat(suggested.suggestion.profileSnapshot.treadmillAccess).isTrue()
    }

    @Test
    fun `a profile change keeps the moved session on its day and refreshes its targets`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SUNDAY to 90,
        )
        val originalProfile = profile(availability, thresholdPace = 376).copy(lactateThresholdHeartRate = 185)
        val calibratedProfile = profile(availability, thresholdPace = 396).copy(lactateThresholdHeartRate = 163)
        val previousWeek = completedPreviousWeek()
        val generated = generatedPlan(
            originalProfile,
            today = monday,
            previousWeek = previousWeek,
            race = buildRace(),
        )
        val source = generated.sessions.first { it.date == wednesday }
        val destination = tuesday
        val moved = SessionRelocator.relocate(
            generated,
            source.date,
            destination,
        ) as SessionRelocator.RelocateResult.Applied
        val current = generated.copy(
            sessions = moved.sessions,
            ruleIds = (generated.ruleIds + SessionRelocator.MOVE_RULE_ID).distinct(),
        )
        val originalFingerprint = PlanningFingerprints.of(originalProfile)

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                profile = calibratedProfile,
                previousWeek = previousWeek,
                race = buildRace(),
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    WeeklyAvailability(availability),
                ),
                currentEvaluatedFingerprintVersion = originalFingerprint.version,
                currentEvaluatedFingerprint = originalFingerprint.hash,
                currentTemporalContextHash = PlanningFingerprints.temporalContextHash(originalProfile),
            ),
        )

        val suggested = result as? ReplanResult.Suggest ?: error(
            "Expected suggestion but got ${(result as ReplanResult.NoChange).reason}; " +
                "generated=${generated.sessions.map {
                    it.date to it.type
                }} source=${source.date to source.type} dest=$destination",
        )
        assertThat(suggested.suggestion.trigger).isEqualTo(ReplanTrigger.PROFILE_CHANGED)
        val preserved = suggested.candidate.sessions.firstOrNull { it.date == destination }
            ?: error(
                "Missing moved session on $destination; sessions=${suggested.candidate.sessions.map {
                    it.date to it.type
                }}",
            )
        assertThat(preserved.type).isEqualTo(source.type)
        assertThat(preserved.title).isEqualTo(source.title)
        assertThat(preserved.durationMin).isEqualTo(source.durationMin)
        assertThat(preserved.ruleIds).contains(SessionRelocator.MOVE_RULE_ID)
        assertThat(preserved.targets).isEqualTo(
            PrescriptionPolicy.targets(
                type = preserved.type,
                profile = calibratedProfile,
                durationMin = preserved.durationMin,
                qualityKind = preserved.qualityKind,
                structure = preserved.structure,
            ),
        )
        assertThat(preserved.targets).isNotEqualTo(source.targets)
        assertThat(suggested.candidate.sessions.none { it.date == source.date }).isTrue()
        assertThat(suggested.candidate.ruleIds).contains(SessionRelocator.MOVE_RULE_ID)
        assertThat(suggested.suggestion.ruleIds).contains(SessionRelocator.MOVE_RULE_ID)
    }

    @Test
    fun `an unchanged fingerprint and temporal context do not trigger T4`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val currentProfile = profile(availability)
        val current = generatedPlan(currentProfile, today = monday)
        val fingerprint = PlanningFingerprints.of(currentProfile)

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                profile = currentProfile,
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    WeeklyAvailability(availability),
                ),
                currentEvaluatedFingerprintVersion = fingerprint.version,
                currentEvaluatedFingerprint = fingerprint.hash,
                currentTemporalContextHash = PlanningFingerprints.temporalContextHash(currentProfile),
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
        assertThat((result as ReplanResult.NoChange).reason).contains("Nenhum desvio")
    }

    @Test
    fun `a timezone change alone is registered as the temporal context cause`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val currentProfile = profile(availability)
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(saturday, WorkoutType.LONG, 34),
        )
        val fingerprint = PlanningFingerprints.of(currentProfile)

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                profile = currentProfile.copy(timezone = "America/Recife"),
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    WeeklyAvailability(availability),
                ),
                currentEvaluatedFingerprintVersion = fingerprint.version,
                currentEvaluatedFingerprint = fingerprint.hash,
                currentTemporalContextHash = PlanningFingerprints.temporalContextHash(currentProfile),
            ),
        )

        val suggested = result as ReplanResult.Suggest
        assertThat(suggested.suggestion.trigger).isEqualTo(ReplanTrigger.PROFILE_CHANGED)
        assertThat(suggested.suggestion.causes).containsExactly(ReplanCause.TIMEZONE_CONTEXT_CHANGED)
        assertThat(suggested.suggestion.rationale).contains("fuso")
        assertThat(suggested.suggestion.ruleIds).contains("R-PLAN-09")
    }

    @Test
    fun `multiple concurrent causes are all recorded`() {
        val oldAvailability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.THURSDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val newAvailability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val original = profile(oldAvailability)
        val originalFingerprint = PlanningFingerprints.of(original)
        val current = planOf(
            session(monday, WorkoutType.QUALITY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(thursday, WorkoutType.EASY, 40),
            session(saturday, WorkoutType.LONG, 51),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = wednesday,
                profile = profile(newAvailability, treadmillAccess = true),
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    WeeklyAvailability(oldAvailability),
                ),
                currentEvaluatedFingerprintVersion = originalFingerprint.version,
                currentEvaluatedFingerprint = originalFingerprint.hash,
                currentTemporalContextHash = PlanningFingerprints.temporalContextHash(original),
            ),
        )

        val suggested = result as ReplanResult.Suggest
        assertThat(suggested.suggestion.causes).contains(
            ReplanCause.PROFILE_CHANGED,
            ReplanCause.AVAILABILITY_CHANGED,
        )
        assertThat(suggested.suggestion.rationale).contains("Mais de um motivo")
    }

    @Test
    fun `a legacy checkpoint is not inferred as a profile change`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val currentProfile = profile(availability)
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(saturday, WorkoutType.LONG, 34),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                profile = currentProfile,
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    WeeklyAvailability(availability),
                ),
                currentEvaluatedFingerprintVersion = null,
                currentEvaluatedFingerprint = null,
                currentTemporalContextHash = null,
            ),
        )

        val noChange = result as ReplanResult.NoChange
        assertThat(noChange.reason).contains("Nenhum desvio")
        assertThat(noChange.checkpoint.fingerprint)
            .isEqualTo(PlanningFingerprints.of(currentProfile).hash)
        assertThat(noChange.checkpoint.temporalContextHash)
            .isEqualTo(PlanningFingerprints.temporalContextHash(currentProfile))
    }

    @Test
    fun `a changed race context suggests a RACE_CHANGED revision`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val currentProfile = profile(availability)
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.QUALITY, 40),
            session(saturday, WorkoutType.LONG, 90),
        )
        val race = RacePlan("race-1", RaceDistance.TEN_K, saturday)
        val baseHash = PlanningFingerprints.raceContextHash(null, null, emptySet())
        val newHash = PlanningFingerprints.raceContextHash(race, 3_000, setOf(saturday))

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                profile = currentProfile,
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    WeeklyAvailability(availability),
                ),
                currentEvaluatedRaceContextHash = baseHash,
                race = race,
                raceTargetTimeSec = 3_000,
                eventDates = setOf(saturday),
            ),
        )

        val suggested = result as ReplanResult.Suggest
        assertThat(suggested.suggestion.trigger).isEqualTo(ReplanTrigger.RACE_CHANGED)
        assertThat(suggested.suggestion.causes).containsExactly(ReplanCause.RACE_CHANGED)
        assertThat(suggested.suggestion.rationale).contains("A prova mudou")
        assertThat(suggested.candidate.sessions.none { it.date == saturday }).isTrue()
        assertThat(suggested.suggestion.raceContextHash).isEqualTo(newHash)
        assertThat(suggested.suggestion.ruleIds).doesNotContain("R-PLAN-09")
    }

    @Test
    fun `an unchanged race context does not trigger RACE_CHANGED`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val currentProfile = profile(availability)
        val race = buildRace()
        val current = generatedPlan(currentProfile, today = monday, race = race)
        val hash = PlanningFingerprints.raceContextHash(race, null, emptySet())

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                profile = currentProfile,
                race = race,
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    WeeklyAvailability(availability),
                ),
                currentEvaluatedRaceContextHash = hash,
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
    }

    @Test
    fun `a legacy null race checkpoint captures the baseline without firing`() {
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.QUALITY, 40),
            session(saturday, WorkoutType.LONG, 90),
        )
        val race = RacePlan("race-1", RaceDistance.TEN_K, saturday)

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                race = race,
                eventDates = setOf(saturday),
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    WeeklyAvailability(defaultAvailability()),
                ),
                currentEvaluatedRaceContextHash = null,
            ),
        )

        val noChange = result as ReplanResult.NoChange
        assertThat(noChange.reason).contains("Nenhum desvio")
        assertThat(noChange.checkpoint.raceContextHash)
            .isEqualTo(PlanningFingerprints.raceContextHash(race, null, setOf(saturday)))
    }

    @Test
    fun `race context hash changes with target time and event dates and drives inputsHash`() {
        val current = planOf(session(monday, WorkoutType.EASY, 40))
        val race = RacePlan("race-1", RaceDistance.TEN_K, saturday)
        val base = input(
            current = current,
            today = monday,
            race = race,
            raceTargetTimeSec = 3_000,
            eventDates = setOf(saturday),
        )
        val otherTime = input(
            current = current,
            today = monday,
            race = race,
            raceTargetTimeSec = 2_800,
            eventDates = setOf(saturday),
        )
        val otherDate = input(
            current = current,
            today = monday,
            race = race.copy(targetDate = sunday),
            raceTargetTimeSec = 3_000,
            eventDates = setOf(sunday),
        )
        val otherDistance = input(
            current = current,
            today = monday,
            race = race.copy(distance = RaceDistance.FIVE_K),
            raceTargetTimeSec = 3_000,
            eventDates = setOf(saturday),
        )
        val otherEvents = input(
            current = current,
            today = monday,
            race = race,
            raceTargetTimeSec = 3_000,
            eventDates = setOf(saturday, sunday),
        )

        assertThat(otherTime.raceContextHash).isNotEqualTo(base.raceContextHash)
        assertThat(otherDate.raceContextHash).isNotEqualTo(base.raceContextHash)
        assertThat(otherDistance.raceContextHash).isNotEqualTo(base.raceContextHash)
        assertThat(otherEvents.raceContextHash).isNotEqualTo(base.raceContextHash)
        assertThat(PlanReplanner.inputsHash(otherTime)).isNotEqualTo(PlanReplanner.inputsHash(base))
        assertThat(PlanReplanner.inputsHash(otherDate)).isNotEqualTo(PlanReplanner.inputsHash(base))
        assertThat(PlanReplanner.inputsHash(otherDistance)).isNotEqualTo(PlanReplanner.inputsHash(base))
        assertThat(PlanReplanner.inputsHash(otherEvents)).isNotEqualTo(PlanReplanner.inputsHash(base))
    }

    @Test
    fun `recovery keeps precedence and does not duplicate RACE_CHANGED`() {
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.QUALITY, 40),
            session(saturday, WorkoutType.LONG, 90),
        )
        val raceDate = monday.minusDays(1)
        val oldRace = RacePlan("race-1", RaceDistance.TEN_K, raceDate)
        val oldHash = PlanningFingerprints.raceContextHash(oldRace, null, setOf(raceDate))
        val recovery = RecoveryWindow(CompletedRace("race-1", RaceDistance.TEN_K, raceDate))

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                eventDates = setOf(raceDate),
                recovery = recovery,
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    WeeklyAvailability(defaultAvailability()),
                ),
                currentEvaluatedRaceContextHash = oldHash,
            ),
        )

        val suggested = result as ReplanResult.Suggest
        assertThat(suggested.suggestion.trigger).isEqualTo(ReplanTrigger.RACE_COMPLETED)
        assertThat(suggested.suggestion.causes).containsExactly(ReplanCause.RACE_COMPLETED)
        assertThat(suggested.suggestion.rationale).doesNotContain("Mais de um motivo")
        assertThat(suggested.suggestion.recoveryEventId).isEqualTo("race-1")
    }

    @Test
    fun `rejects a threshold below one`() {
        val current = planOf(session(monday, WorkoutType.EASY, 40), session(saturday, WorkoutType.LONG, 34))

        assertThatThrownBy {
            input(current, today = thursday, missedSessionThreshold = 0)
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    // --- Fixtures ----------------------------------------------------------

    @Test
    fun `never suggests a session on a race date`() {
        val profile = profile(mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 40))
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(monday.plusDays(2), WorkoutType.EASY, 40),
        )

        val result = PlanReplanner().evaluate(
            input(
                current = current,
                today = monday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile,
                eventDates = setOf(monday.plusDays(2)),
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.Suggest::class.java)
        val candidate = (result as ReplanResult.Suggest).candidate
        assertThat(candidate.sessions.map { it.date }).doesNotContain(monday.plusDays(2))
        assertThat(candidate.sessions.none { it.date.isAfter(monday) }).isTrue()
    }

    @Test
    fun `does not count a past session on a race date as missed`() {
        val profile = profile(defaultAvailability())
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(monday.plusDays(1), WorkoutType.EASY, 40),
        )

        val result = PlanReplanner().evaluate(
            input(
                current = current,
                today = monday.plusDays(2),
                profile = profile,
                currentAvailabilityHash = PlanReplanner.availabilityHash(profile.weeklyAvailability),
                eventDates = setOf(monday),
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
        assertThat((result as ReplanResult.NoChange).reason).contains("Nenhum desvio elegível")
    }

    @Test
    fun `removes a legacy quality inside the race week`() {
        val profile = profile(defaultAvailability())
        val current = planOf(
            session(monday.plusDays(2), WorkoutType.QUALITY, 30),
            session(monday.plusDays(5), WorkoutType.LONG, 90),
        )

        val result = PlanReplanner().evaluate(
            input(
                current = current,
                today = monday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile,
                race = RacePlan("race-1", RaceDistance.TEN_K, monday.plusDays(5)),
                eventDates = setOf(monday.plusDays(5)),
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.Suggest::class.java)
        val candidate = (result as ReplanResult.Suggest).candidate
        // ADR 0088: a qualidade normal legada sai; a micro-dose ≤25 min pode
        // ficar no dia seguro futuro (qua, D-3) como última sessão intensa.
        val qualities = candidate.sessions.filter { it.type == WorkoutType.QUALITY }
        assertThat(qualities.none { it.qualityKind != QualityKind.STRIDES_ONLY }).isTrue()
        assertThat(qualities.all { (it.durationMin ?: 0) <= 25 }).isTrue()
        assertThat(candidate.sessions.map { it.date }).doesNotContain(monday.plusDays(5))
    }

    @Test
    fun `inputs hash changes when the race or an event date changes`() {
        val profile = profile(defaultAvailability())
        val current = planOf(session(monday, WorkoutType.EASY, 40))

        val base = PlanReplanner.inputsHash(input(current = current, today = monday, profile = profile))
        val race = PlanReplanner.inputsHash(
            input(
                current = current,
                today = monday,
                profile = profile,
                race = RacePlan("race-1", RaceDistance.TEN_K, monday.plusDays(20)),
            ),
        )
        val event = PlanReplanner.inputsHash(
            input(
                current = current,
                today = monday,
                profile = profile,
                eventDates = setOf(monday.plusDays(3)),
            ),
        )

        assertThat(base).isNotEqualTo(race)
        assertThat(base).isNotEqualTo(event)
    }

    @Test
    fun `inputs hash changes when the completed volume history changes`() {
        val current = planOf(session(monday, WorkoutType.EASY, 40))
        val previous = completedPreviousWeek()
        val older = completedPreviousWeek().let { week ->
            week.copy(
                weekStart = week.weekStart.minusWeeks(1),
                sessions = week.sessions.map { it.copy(date = it.date.minusWeeks(1)) },
            )
        }

        val without = PlanReplanner.inputsHash(input(current = current, today = monday))
        val withPrevious = PlanReplanner.inputsHash(
            input(
                current = current,
                today = monday,
                previousWeek = previous,
                recentWeeks = listOf(previous),
            ),
        )
        val withOlder = PlanReplanner.inputsHash(
            input(
                current = current,
                today = monday,
                previousWeek = previous,
                recentWeeks = listOf(previous, older),
            ),
        )

        assertThat(without).isNotEqualTo(withPrevious)
        assertThat(withPrevious).isNotEqualTo(withOlder)
    }

    @Test
    fun `inputs hash changes when the meso streak changes`() {
        val current = planOf(session(monday, WorkoutType.EASY, 40))
        val oneStrong = completedPreviousWeek()
        val threeStrong = listOf(
            oneStrong.copy(
                weekStart = monday.minusWeeks(3),
                createdOn = monday.minusWeeks(3),
                sessions = oneStrong.sessions.map { it.copy(date = it.date.minusWeeks(2)) },
            ),
            oneStrong.copy(
                weekStart = monday.minusWeeks(2),
                createdOn = monday.minusWeeks(2),
                sessions = oneStrong.sessions.map { it.copy(date = it.date.minusWeeks(1)) },
            ),
            oneStrong,
        )

        val single = PlanReplanner.inputsHash(
            input(current = current, today = monday, previousWeek = oneStrong, recentWeeks = listOf(oneStrong)),
        )
        val triple = PlanReplanner.inputsHash(
            input(current = current, today = monday, previousWeek = oneStrong, recentWeeks = threeStrong),
        )

        // Mesma base de volume, contagem de semanas fortes diferente → fase/contagem no hash.
        assertThat(single).isNotEqualTo(triple)
    }

    @Test
    fun `inputs hash changes when the bridge week advances`() {
        // ADR 0090/T-38: graduatedOn (hence the bridge week) rides the
        // canonical inputs so a suggestion built for bridge week 1 goes
        // stale when the week advances to 2 (or disappears into the legacy).
        val current = planOf(session(monday, WorkoutType.EASY, 40))

        val legacy = PlanReplanner.inputsHash(input(current = current, today = monday))
        val weekOne = PlanReplanner.inputsHash(
            input(current = current, today = monday, graduatedOn = monday),
        )
        val weekTwo = PlanReplanner.inputsHash(
            input(current = current, today = monday, graduatedOn = monday.minusWeeks(1)),
        )

        assertThat(weekOne).isNotEqualTo(legacy)
        assertThat(weekTwo).isNotEqualTo(weekOne)
    }

    @Test
    fun `inputs hash changes when the recent pain trigger appears or clears`() {
        // ADR 0091/T-40: the trigger rides the canonical inputs, so a
        // suggestion evaluated without it goes stale when it appears.
        val current = planOf(session(monday, WorkoutType.EASY, 40))

        val clear = PlanReplanner.inputsHash(input(current = current, today = monday))
        val triggered = PlanReplanner.inputsHash(
            input(current = current, today = monday, recentPainToleranceTriggered = true),
        )

        assertThat(triggered).isNotEqualTo(clear)
    }

    @Test
    fun `the candidate week respects the completed volume base`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 60,
            DayOfWeek.TUESDAY to 60,
            DayOfWeek.WEDNESDAY to 60,
            DayOfWeek.THURSDAY to 60,
            DayOfWeek.FRIDAY to 60,
            DayOfWeek.SATURDAY to 60,
            DayOfWeek.SUNDAY to 120,
        )
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(tuesday, WorkoutType.QUALITY, 45),
            session(wednesday, WorkoutType.EASY, 60),
            session(thursday, WorkoutType.QUALITY, 45),
            session(friday, WorkoutType.EASY, 60),
            session(saturday, WorkoutType.EASY, 60),
            session(sunday, WorkoutType.LONG, 120),
        )
        val history = completedPreviousWeek()

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile(availability),
                previousWeek = history,
                recentWeeks = listOf(history),
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    WeeklyAvailability(availability),
                ),
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.Suggest::class.java)
        val candidate = (result as ReplanResult.Suggest).candidate
        assertThat(candidate.weeklyMinutes).isLessThan(220)
        assertThat(candidate.weeklyMinutes).isGreaterThan(120)
        assertThat(candidate.ruleIds).contains("R-PLAN-01")
    }

    @Test
    fun `suggests a recovery revision when the persisted week still has quality`() {
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.QUALITY, 40),
            session(saturday, WorkoutType.LONG, 90),
        )
        val recovery = RecoveryWindow(
            CompletedRace("race-1", RaceDistance.TEN_K, monday.minusDays(1)),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                recovery = recovery,
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    profile(defaultAvailability()).weeklyAvailability,
                ),
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.Suggest::class.java)
        val suggestion = (result as ReplanResult.Suggest).suggestion
        assertThat(suggestion.trigger).isEqualTo(ReplanTrigger.RACE_COMPLETED)
        assertThat(suggestion.causes).contains(ReplanCause.RACE_COMPLETED)
        assertThat(suggestion.recoveryEventId).isEqualTo("race-1")
        val candidate = result.candidate
        assertThat(candidate.qualityCount).isZero()
        val wednesdaySession = candidate.sessions.first { it.date == wednesday }
        assertThat(wednesdaySession.type).isEqualTo(WorkoutType.EASY)
        assertThat(wednesdaySession.durationMin).isEqualTo(30)
        assertThat(wednesdaySession.ruleIds).contains("R-RACE-04")
    }

    @Test
    fun `does not suggest when the persisted week already respects recovery`() {
        val current = planOf(
            session(monday, WorkoutType.EASY, 30),
            session(wednesday, WorkoutType.EASY, 30),
            session(saturday, WorkoutType.LONG, 30),
        )
        val recovery = RecoveryWindow(
            CompletedRace("race-1", RaceDistance.TEN_K, monday.minusDays(1)),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                recovery = recovery,
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    profile(defaultAvailability()).weeklyAvailability,
                ),
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
        assertThat((result as ReplanResult.NoChange).reason).contains("Nenhum desvio elegível")
    }

    @Test
    fun `does not suggest recovery after the window ended`() {
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.QUALITY, 40),
            session(saturday, WorkoutType.LONG, 90),
        )
        val recovery = RecoveryWindow(
            CompletedRace("race-1", RaceDistance.FIVE_K, monday.minusDays(5)),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                recovery = recovery,
                currentAvailabilityHash = PlanReplanner.availabilityHash(
                    profile(defaultAvailability()).weeklyAvailability,
                ),
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
    }

    // --- ENGINE_UPGRADE / DATA_READY (ADR 0048 §2.2, C4-48) ---

    @Test
    fun `suggests an engine upgrade when the stored version is stale`() {
        val fresh = freshThreeDayWeek()
        assertThat(fresh.sessions.count { it.type == WorkoutType.QUALITY }).isEqualTo(1)
        val stored = downgradedToEasy(fresh).copy(engineVersion = "weekly-plan-v6")

        val result = planner.evaluate(
            input(
                current = stored,
                today = monday,
                profile = profile(threeDayAvailability()),
                load = null,
                volumeReferences = volumeHistory(),
                allowStructuralQualitySlot = true,
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.Suggest::class.java)
        val suggested = result as ReplanResult.Suggest
        assertThat(suggested.suggestion.trigger).isEqualTo(ReplanTrigger.ENGINE_UPGRADE)
        assertThat(suggested.suggestion.causes).containsExactly(ReplanCause.ENGINE_UPGRADE)
        assertThat(suggested.suggestion.rationale)
            .contains("Nova versão do plano")
            .doesNotContain("motor")
        assertThat(suggested.candidate.sessions.count { it.type == WorkoutType.QUALITY }).isEqualTo(1)
        assertThat(suggested.candidate.engineVersion).isEqualTo(WeeklyPlanGenerator.ENGINE_VERSION)
    }

    @Test
    fun `automatically evaluating a moved week does not resurface an engine upgrade`() {
        val fresh = freshThreeDayWeek()
        val stored = downgradedToEasy(fresh).copy(
            engineVersion = "weekly-plan-v6",
            ruleIds = (fresh.ruleIds + SessionRelocator.MOVE_RULE_ID).distinct(),
        )

        val result = planner.evaluate(
            input(
                current = stored,
                today = monday,
                profile = profile(threeDayAvailability()),
                load = null,
                volumeReferences = volumeHistory(),
                allowStructuralQualitySlot = true,
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
    }

    @Test
    fun `explicit replan can still offer the engine upgrade on a moved week`() {
        val fresh = freshThreeDayWeek()
        val stored = downgradedToEasy(fresh).copy(
            engineVersion = "weekly-plan-v6",
            ruleIds = (fresh.ruleIds + SessionRelocator.MOVE_RULE_ID).distinct(),
        )

        val result = planner.evaluate(
            input(
                current = stored,
                today = monday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile(threeDayAvailability()),
                load = null,
                volumeReferences = volumeHistory(),
                allowStructuralQualitySlot = true,
            ),
        )

        val suggested = result as ReplanResult.Suggest
        assertThat(suggested.suggestion.trigger).isEqualTo(ReplanTrigger.ENGINE_UPGRADE)
        assertThat(suggested.suggestion.causes).contains(ReplanCause.ENGINE_UPGRADE)
        assertThat(suggested.candidate.engineVersion).isEqualTo(WeeklyPlanGenerator.ENGINE_VERSION)
    }

    @Test
    fun `automatically evaluating a moved incomplete week waits for explicit replan`() {
        val fresh = freshThreeDayWeek()
        val stored = downgradedToEasy(fresh).copy(
            ruleIds = (fresh.ruleIds + "R-DATA-01" + SessionRelocator.MOVE_RULE_ID).distinct(),
        )

        val automatic = planner.evaluate(
            input(
                current = stored,
                today = monday,
                profile = profile(threeDayAvailability()),
                load = null,
                volumeReferences = volumeHistory(),
                allowStructuralQualitySlot = true,
                dataNowComplete = true,
            ),
        )
        val explicit = planner.evaluate(
            input(
                current = stored,
                today = monday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile(threeDayAvailability()),
                load = null,
                volumeReferences = volumeHistory(),
                allowStructuralQualitySlot = true,
                dataNowComplete = true,
            ),
        )

        assertThat(automatic).isInstanceOf(ReplanResult.NoChange::class.java)
        val suggested = explicit as ReplanResult.Suggest
        assertThat(suggested.suggestion.trigger).isEqualTo(ReplanTrigger.DATA_READY)
    }

    @Test
    fun `engine upgrade without the slot cannot add quality`() {
        val fresh = freshThreeDayWeek()
        val stored = downgradedToEasy(fresh).copy(engineVersion = "weekly-plan-v6")

        val result = planner.evaluate(
            input(
                current = stored,
                today = monday,
                profile = profile(threeDayAvailability()),
                load = null,
                volumeReferences = volumeHistory(),
                allowStructuralQualitySlot = false,
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
        assertThat((result as ReplanResult.NoChange).reason).contains("treino forte")
    }

    @Test
    fun `a stale past week is left alone`() {
        val fresh = freshThreeDayWeek()
        val stored = downgradedToEasy(fresh).copy(
            weekStart = monday.minusWeeks(1),
            engineVersion = "weekly-plan-v6",
        )

        val result = planner.evaluate(
            input(
                current = stored,
                today = monday,
                profile = profile(threeDayAvailability()),
                load = null,
                volumeReferences = volumeHistory(),
                allowStructuralQualitySlot = true,
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
        assertThat((result as ReplanResult.NoChange).reason).contains("semana vigente")
    }

    @Test
    fun `re-evaluates a data-incomplete week when the data arrives`() {
        val fresh = freshThreeDayWeek()
        val stored = downgradedToEasy(fresh).copy(
            ruleIds = (fresh.ruleIds + "R-DATA-01").distinct(),
        )

        val result = planner.evaluate(
            input(
                current = stored,
                today = monday,
                profile = profile(threeDayAvailability()),
                load = null,
                volumeReferences = volumeHistory(),
                allowStructuralQualitySlot = true,
                dataNowComplete = true,
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.Suggest::class.java)
        val suggested = result as ReplanResult.Suggest
        assertThat(suggested.suggestion.trigger).isEqualTo(ReplanTrigger.DATA_READY)
        assertThat(suggested.suggestion.causes).containsExactly(ReplanCause.DATA_READY)
        assertThat(suggested.suggestion.rationale)
            .contains("dados da sincronização")
            .doesNotContain("dados completos")
        assertThat(suggested.candidate.sessions.count { it.type == WorkoutType.QUALITY }).isEqualTo(1)
    }

    @Test
    fun `an incomplete week stays as is while the data is missing`() {
        val fresh = freshThreeDayWeek()
        val stored = downgradedToEasy(fresh).copy(
            ruleIds = (fresh.ruleIds + "R-DATA-01").distinct(),
        )

        val result = planner.evaluate(
            input(
                current = stored,
                today = monday,
                profile = profile(threeDayAvailability()),
                load = null,
                volumeReferences = volumeHistory(),
                allowStructuralQualitySlot = true,
                dataNowComplete = false,
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
    }

    @Test
    fun `a complete week is not re-evaluated when the data arrives`() {
        val fresh = freshThreeDayWeek()
        // A week born with trusted data carries no incomplete marker, even
        // though the content below matches the incomplete one.
        val stored = downgradedToEasy(fresh).copy(
            ruleIds = fresh.ruleIds - DATA_INCOMPLETE_RULE_ID,
        )

        val result = planner.evaluate(
            input(
                current = stored,
                today = monday,
                profile = profile(threeDayAvailability()),
                load = null,
                volumeReferences = volumeHistory(),
                allowStructuralQualitySlot = true,
                dataNowComplete = true,
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
    }

    @Test
    fun `readiness alone never triggers a revision`() {
        val fresh = freshThreeDayWeek()
        val amberWithoutCheckIn = readiness().copy(
            score = 50,
            level = ReadinessLevel.AMBER,
            missing = setOf(ReadinessComponent.SUBJECTIVE),
            flags = setOf(ReadinessFlag.SUBJECTIVE_MISSING),
        )
        val availabilityHash = PlanReplanner.availabilityHash(profile(threeDayAvailability()).weeklyAvailability)

        val green = planner.evaluate(
            input(
                current = fresh,
                today = monday,
                profile = profile(threeDayAvailability()),
                load = null,
                volumeReferences = volumeHistory(),
                currentAvailabilityHash = availabilityHash,
            ),
        )
        val amber = planner.evaluate(
            input(
                current = fresh,
                today = monday,
                profile = profile(threeDayAvailability()),
                readiness = amberWithoutCheckIn,
                load = null,
                volumeReferences = volumeHistory(),
                currentAvailabilityHash = availabilityHash,
            ),
        )

        assertThat(green).isInstanceOf(ReplanResult.NoChange::class.java)
        assertThat(amber).isInstanceOf(ReplanResult.NoChange::class.java)
        assertThat((amber as ReplanResult.NoChange).reason)
            .isEqualTo((green as ReplanResult.NoChange).reason)
    }

    // --- Explicit intent: temporary availability and specific missed slot ---

    @Test
    fun `temporary availability forces a revision and keeps the persisted baseline`() {
        val availability = fridayAvailability()
        val current = planOf(
            session(monday, WorkoutType.QUALITY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(friday, WorkoutType.QUALITY, 40),
            session(saturday, WorkoutType.LONG, 45),
        )
        val baseline = PlanReplanner.availabilityHash(WeeklyAvailability(availability))
        val intent = ReplanIntent(
            temporaryAvailability = listOf(TemporaryAvailability(friday, 20)),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = wednesday,
                profile = profile(availability),
                currentAvailabilityHash = baseline,
                intent = intent,
            ),
        )

        val suggested = result as ReplanResult.Suggest
        assertThat(suggested.suggestion.intent).isEqualTo(intent)
        assertThat(suggested.suggestion.causes).containsExactly(ReplanCause.TEMPORARY_AVAILABILITY)
        assertThat(suggested.suggestion.trigger).isEqualTo(ReplanTrigger.USER_REQUEST)
        // The baseline is the persisted profile, never the effective one.
        assertThat(suggested.suggestion.expectedAvailabilityHash).isEqualTo(baseline)
        assertThat(suggested.suggestion.availabilityHash).isEqualTo(baseline)
        assertThat(suggested.candidate.sessions.first { it.date == friday }.durationMin)
            .isLessThanOrEqualTo(20)
        assertThat(suggested.suggestion.rationale)
            .contains("20 min")
            .contains("sem repor")
    }

    @Test
    fun `temporary availability removes one day and reduces another in the same request`() {
        val availability = fridayAvailability()
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(friday, WorkoutType.QUALITY, 40),
            session(saturday, WorkoutType.LONG, 45),
        )
        val baseline = PlanReplanner.availabilityHash(WeeklyAvailability(availability))
        val intent = ReplanIntent(
            temporaryAvailability = listOf(
                TemporaryAvailability(friday, 0),
                TemporaryAvailability(saturday, 30),
            ),
        )

        val suggested = planner.evaluate(
            input(
                current = current,
                today = wednesday,
                profile = profile(availability),
                currentAvailabilityHash = baseline,
                intent = intent,
            ),
        ) as ReplanResult.Suggest

        assertThat(suggested.suggestion.intent).isEqualTo(intent)
        assertThat(suggested.suggestion.causes).containsExactly(ReplanCause.TEMPORARY_AVAILABILITY)
        assertThat(suggested.candidate.sessions.none { it.date == friday }).isTrue()
        assertThat(
            suggested.candidate.sessions
                .filter { it.date.isAfter(wednesday) }
                .all { (it.durationMin ?: 0) <= 30 },
        ).isTrue()
        assertThat(suggested.suggestion.rationale)
            .contains("sem treino")
            .contains("30 min")
        // The effective profile is generation-only: the persisted hash stays.
        assertThat(suggested.suggestion.availabilityHash).isEqualTo(baseline)
    }

    @Test
    fun `temporary intent canonical ignores entry order`() {
        val first = ReplanIntent(
            temporaryAvailability = listOf(
                TemporaryAvailability(saturday, 30),
                TemporaryAvailability(friday, 0),
            ),
        )
        val second = ReplanIntent(
            temporaryAvailability = listOf(
                TemporaryAvailability(friday, 0),
                TemporaryAvailability(saturday, 30),
            ),
        )

        assertThat(first.canonical).isEqualTo(second.canonical)
    }

    @Test
    fun `empty temporary intent keeps the canonical form with day preferences`() {
        assertThat(ReplanIntent().canonical).isEqualTo(
            "temporary=null;missed=null;dayPreferences=null;sessionMove=null",
        )
    }

    @Test
    fun `repeated temporary days are refused`() {
        assertThatThrownBy {
            ReplanIntent(
                temporaryAvailability = listOf(
                    TemporaryAvailability(friday, 0),
                    TemporaryAvailability(friday, 20),
                ),
            )
        }
    }

    @Test
    fun `a temporary reduction never increases future volume or quality`() {
        val availability = fridayAvailability()
        val current = planOf(
            session(monday, WorkoutType.QUALITY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(friday, WorkoutType.QUALITY, 40),
            session(saturday, WorkoutType.LONG, 45),
        )
        val baseline = PlanReplanner.availabilityHash(WeeklyAvailability(availability))
        val result = planner.evaluate(
            input(
                current = current,
                today = wednesday,
                profile = profile(availability),
                currentAvailabilityHash = baseline,
                intent = ReplanIntent(temporaryAvailability = listOf(TemporaryAvailability(friday, 20))),
            ),
        )

        val suggested = result as ReplanResult.Suggest
        val currentFuture = current.sessions.filter { it.date.isAfter(wednesday) }
        val candidateFuture = suggested.candidate.sessions.filter { it.date.isAfter(wednesday) }
        assertThat(candidateFuture.sumOf { it.durationMin ?: 0 })
            .isLessThanOrEqualTo(currentFuture.sumOf { it.durationMin ?: 0 })
        assertThat(candidateFuture.count { it.type == WorkoutType.QUALITY })
            .isLessThanOrEqualTo(currentFuture.count { it.type == WorkoutType.QUALITY })
    }

    @Test
    fun `inputs hash changes when the temporary availability changes`() {
        val availability = fridayAvailability()
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(friday, WorkoutType.EASY, 40),
        )
        val baseline = PlanReplanner.availabilityHash(WeeklyAvailability(availability))
        val base = input(
            current = current,
            today = wednesday,
            profile = profile(availability),
            currentAvailabilityHash = baseline,
        )

        val withTwenty = base.copy(
            intent = ReplanIntent(temporaryAvailability = listOf(TemporaryAvailability(friday, 20))),
        )
        val withTwentyFive = base.copy(
            intent = ReplanIntent(temporaryAvailability = listOf(TemporaryAvailability(friday, 25))),
        )

        assertThat(PlanReplanner.inputsHash(base)).isNotEqualTo(PlanReplanner.inputsHash(withTwenty))
        assertThat(PlanReplanner.inputsHash(withTwenty))
            .isNotEqualTo(PlanReplanner.inputsHash(withTwentyFive))
    }

    @Test
    fun `an invalid temporary availability is refused with a clear reason`() {
        val availability = fridayAvailability()
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(friday, WorkoutType.EASY, 40),
        )
        val baseline = PlanReplanner.availabilityHash(WeeklyAvailability(availability))

        fun evaluateTemporary(temporary: TemporaryAvailability) = planner.evaluate(
            input(
                current = current,
                today = wednesday,
                profile = profile(availability),
                currentAvailabilityHash = baseline,
                intent = ReplanIntent(temporaryAvailability = listOf(temporary)),
            ),
        )

        val today = evaluateTemporary(TemporaryAvailability(wednesday, 20)) as ReplanResult.NoChange
        assertThat(today.reason).contains("dia futuro")
        val nextWeek = evaluateTemporary(TemporaryAvailability(monday.plusDays(8), 20)) as ReplanResult.NoChange
        assertThat(nextWeek.reason).contains("dia futuro")
        val missingDay = evaluateTemporary(TemporaryAvailability(thursday, 20)) as ReplanResult.NoChange
        assertThat(missingDay.reason).contains("não faz parte")
        val increase = evaluateTemporary(TemporaryAvailability(friday, 40)) as ReplanResult.NoChange
        assertThat(increase.reason).contains("diminuir")
        // Zero now means "remove the day"; only the upper bound is invalid.
        assertThat(TemporaryAvailability(friday, 0).isRemoved).isTrue()
        assertThatThrownBy { TemporaryAvailability(friday, 1_441) }
    }

    @Test
    fun `a specific missed session forces T1 below the threshold without compensation`() {
        val current = planOf(
            session(monday, WorkoutType.QUALITY, 40),
            session(
                wednesday,
                WorkoutType.EASY,
                40,
                status = SessionStatus.DONE,
                completionEvidence = CompletionEvidence.ACTIVITY,
                activityId = "activity-wed",
            ),
            session(saturday, WorkoutType.LONG, 34),
        )
        val baseline = PlanReplanner.availabilityHash(
            WeeklyAvailability(defaultAvailability()),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = thursday,
                currentAvailabilityHash = baseline,
                intent = ReplanIntent(requestedMissedDate = monday),
            ),
        )

        val suggested = result as ReplanResult.Suggest
        assertThat(suggested.suggestion.missedTrainableCount).isEqualTo(1)
        assertThat(suggested.suggestion.causes).containsExactly(ReplanCause.MISSED_SESSIONS)
        assertThat(suggested.suggestion.trigger).isEqualTo(ReplanTrigger.MISSED_SESSIONS)
        assertThat(suggested.candidate.sessions.first { it.date == monday })
            .isEqualTo(current.sessions.first { it.date == monday })
        assertThat(suggested.candidate.sessions.filter { it.date.isAfter(thursday) })
            .noneMatch { it.type == WorkoutType.QUALITY }
        assertThat(suggested.suggestion.rationale)
            .contains("perdido")
            .contains("sem repor")
    }

    @Test
    fun `an ineligible missed date is refused instead of forcing T1`() {
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(friday, WorkoutType.EASY, 40),
            session(saturday, WorkoutType.LONG, 34),
        )
        val baseline = PlanReplanner.availabilityHash(
            WeeklyAvailability(defaultAvailability()),
        )

        val futurePick = planner.evaluate(
            input(
                current = current,
                today = thursday,
                currentAvailabilityHash = baseline,
                intent = ReplanIntent(requestedMissedDate = saturday),
            ),
        ) as ReplanResult.NoChange
        assertThat(futurePick.reason).contains("não está marcado como perdido")

        val illnessPick = planner.evaluate(
            input(
                current = current,
                today = thursday,
                currentAvailabilityHash = baseline,
                nonTrainablePastDates = setOf(wednesday),
                intent = ReplanIntent(requestedMissedDate = wednesday),
            ),
        ) as ReplanResult.NoChange
        assertThat(illnessPick.reason).contains("não está marcado como perdido")
    }

    // --- R-PLAN-12: day preferences in the current week -------------------

    @Test
    fun `day preference intent moves the long run and records the cause`() {
        val availability = mapOf(
            DayOfWeek.TUESDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.THURSDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SATURDAY to 90,
            DayOfWeek.SUNDAY to 60,
        )
        val profile = profile(availability)
        val current = generatedWithHistory(profile)
        assertThat(current.sessions.first { it.type == WorkoutType.LONG }.date).isEqualTo(saturday)
        val intent = ReplanIntent(dayPreferences = SessionDayPreferences(longRunDay = DayOfWeek.SUNDAY))

        val suggested = planner.evaluate(
            input(
                current = current,
                today = monday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile,
                load = null,
                volumeReferences = volumeHistory(),
                intent = intent,
            ),
        ) as ReplanResult.Suggest

        assertThat(suggested.suggestion.intent).isEqualTo(intent)
        assertThat(suggested.suggestion.causes).containsExactly(ReplanCause.DAY_PREFERENCE_CHANGED)
        assertThat(suggested.suggestion.trigger).isEqualTo(ReplanTrigger.USER_REQUEST)
        assertThat(suggested.suggestion.rationale)
            .contains("dias preferidos")
            .contains("desta semana")
            .contains("sem repor carga")
        assertThat(suggested.candidate.sessions.first { it.type == WorkoutType.LONG }.date)
            .isEqualTo(sunday)
        // A revisão nunca repõe volume nem adiciona treino forte.
        assertThat(suggested.candidate.sessions.filter { it.date.isAfter(monday) }.sumOf { it.durationMin ?: 0 })
            .isLessThanOrEqualTo(current.sessions.filter { it.date.isAfter(monday) }.sumOf { it.durationMin ?: 0 })
        assertThat(suggested.candidate.sessions.count { it.type == WorkoutType.QUALITY })
            .isLessThanOrEqualTo(current.sessions.count { it.type == WorkoutType.QUALITY })
    }

    @Test
    fun `quality day preference moves a quality session`() {
        val availability = mapOf(
            DayOfWeek.TUESDAY to 40,
            DayOfWeek.THURSDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SUNDAY to 90,
        )
        val profile = profile(availability)
        val current = generatedWithHistory(profile)
        assertThat(current.sessions.single { it.type == WorkoutType.QUALITY }.date).isEqualTo(tuesday)
        val intent = ReplanIntent(
            dayPreferences = SessionDayPreferences(qualityDays = setOf(DayOfWeek.THURSDAY)),
        )

        val suggested = planner.evaluate(
            input(
                current = current,
                today = monday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile,
                load = null,
                volumeReferences = volumeHistory(),
                intent = intent,
            ),
        ) as ReplanResult.Suggest

        assertThat(suggested.suggestion.causes).containsExactly(ReplanCause.DAY_PREFERENCE_CHANGED)
        assertThat(suggested.candidate.sessions.single { it.type == WorkoutType.QUALITY }.date)
            .isEqualTo(thursday)
        assertThat(suggested.candidate.sessions.sumOf { it.durationMin ?: 0 })
            .isLessThanOrEqualTo(current.sessions.sumOf { it.durationMin ?: 0 })
    }

    @Test
    fun `inputs hash changes when the preference changes`() {
        val profile = profile(defaultAvailability())
        val current = planOf(session(monday, WorkoutType.EASY, 40))
        val base = input(current = current, today = monday, profile = profile)
        val inWeek = base.copy(
            intent = ReplanIntent(
                dayPreferences = SessionDayPreferences(
                    longRunDay = DayOfWeek.SATURDAY,
                    qualityDays = setOf(DayOfWeek.WEDNESDAY),
                ),
            ),
        )
        val persisted = base.copy(
            profile = profile.copy(
                dayPreferences = SessionDayPreferences(longRunDay = DayOfWeek.SATURDAY),
            ),
        )

        assertThat(base.intent.canonical).isEqualTo(
            "temporary=null;missed=null;dayPreferences=null;sessionMove=null",
        )
        assertThat(ReplanIntent(dayPreferences = SessionDayPreferences()).isEmpty).isFalse()
        assertThat(PlanReplanner.inputsHash(base)).isNotEqualTo(PlanReplanner.inputsHash(inWeek))
        assertThat(PlanReplanner.inputsHash(base)).isNotEqualTo(PlanReplanner.inputsHash(persisted))
        assertThat(inWeek.intent.canonical).contains("dayPreferences=longRunDay=SATURDAY;qualityDays=WEDNESDAY")
    }

    @Test
    fun `a preference outside the effective availability is refused`() {
        val profile = profile(
            mapOf(
                DayOfWeek.MONDAY to 40,
                DayOfWeek.WEDNESDAY to 40,
                DayOfWeek.SATURDAY to 90,
            ),
        )
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(saturday, WorkoutType.LONG, 34),
        )

        val long = planner.evaluate(
            input(
                current = current,
                today = monday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile,
                intent = ReplanIntent(
                    dayPreferences = SessionDayPreferences(longRunDay = DayOfWeek.TUESDAY),
                ),
            ),
        ) as ReplanResult.NoChange
        assertThat(long.reason).contains("sessão longa").contains("não faz parte")

        val quality = planner.evaluate(
            input(
                current = current,
                today = monday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile,
                intent = ReplanIntent(
                    dayPreferences = SessionDayPreferences(qualityDays = setOf(DayOfWeek.TUESDAY)),
                ),
            ),
        ) as ReplanResult.NoChange
        assertThat(quality.reason).contains("treino forte").contains("não faz parte")

        // A temporary reduction also shrinks the effective availability the
        // preference must fit into.
        val removed = planner.evaluate(
            input(
                current = current,
                today = monday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile,
                intent = ReplanIntent(
                    temporaryAvailability = listOf(TemporaryAvailability(saturday, 0)),
                    dayPreferences = SessionDayPreferences(longRunDay = DayOfWeek.SATURDAY),
                ),
            ),
        ) as ReplanResult.NoChange
        assertThat(removed.reason).contains("sessão longa").contains("não faz parte")
    }

    @Test
    fun `a preference below the executable minimum is refused with the amount`() {
        val profile = profile(
            mapOf(
                DayOfWeek.MONDAY to 40,
                DayOfWeek.SUNDAY to 20,
            ),
        )
        val current = planOf(session(monday, WorkoutType.EASY, 40))

        val long = planner.evaluate(
            input(
                current = current,
                today = monday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile,
                intent = ReplanIntent(
                    dayPreferences = SessionDayPreferences(longRunDay = DayOfWeek.SUNDAY),
                ),
            ),
        ) as ReplanResult.NoChange
        assertThat(long.reason).contains("sessão longa").contains("30 min").contains("20")

        val quality = planner.evaluate(
            input(
                current = current,
                today = monday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile,
                intent = ReplanIntent(
                    dayPreferences = SessionDayPreferences(qualityDays = setOf(DayOfWeek.SUNDAY)),
                ),
            ),
        ) as ReplanResult.NoChange
        assertThat(quality.reason).contains("treino forte").contains("25 min").contains("20")
    }

    @Test
    fun `a preference for a day with more time cannot grow the week`() {
        val availability = mapOf(
            DayOfWeek.TUESDAY to 40,
            DayOfWeek.THURSDAY to 40,
            DayOfWeek.SATURDAY to 60,
            DayOfWeek.SUNDAY to 90,
        )
        val current = planOf(
            session(tuesday, WorkoutType.EASY, 40),
            session(thursday, WorkoutType.EASY, 40),
            session(saturday, WorkoutType.LONG, 60),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile(availability),
                intent = ReplanIntent(
                    dayPreferences = SessionDayPreferences(longRunDay = DayOfWeek.SUNDAY),
                ),
            ),
        )

        val noChange = result as ReplanResult.NoChange
        assertThat(noChange.reason)
            .contains("mais tempo")
            .contains("o volume não aumenta no meio da semana")
            .contains("próxima")
    }

    @Test
    fun `the current week already following the preference returns no change`() {
        val availability = mapOf(
            DayOfWeek.SATURDAY to 90,
            DayOfWeek.SUNDAY to 90,
        )
        val preferences = SessionDayPreferences(longRunDay = DayOfWeek.SATURDAY)
        val profile = profile(availability).copy(dayPreferences = preferences)
        val current = generatedWithHistory(profile)
        assertThat(current.sessions.first { it.type == WorkoutType.LONG }.date).isEqualTo(saturday)

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile,
                load = null,
                volumeReferences = volumeHistory(),
                intent = ReplanIntent(dayPreferences = preferences),
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
        assertThat((result as ReplanResult.NoChange).reason).contains("já está")
    }

    @Test
    fun `an empty preference hands the week back to the app without touching the profile`() {
        val availability = mapOf(
            DayOfWeek.SATURDAY to 90,
            DayOfWeek.SUNDAY to 90,
        )
        val persisted = SessionDayPreferences(longRunDay = DayOfWeek.SATURDAY)
        val profile = profile(availability).copy(dayPreferences = persisted)
        val current = generatedWithHistory(profile)
        assertThat(current.sessions.first { it.type == WorkoutType.LONG }.date).isEqualTo(saturday)

        val suggested = planner.evaluate(
            input(
                current = current,
                today = monday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile,
                load = null,
                volumeReferences = volumeHistory(),
                intent = ReplanIntent(dayPreferences = SessionDayPreferences()),
            ),
        ) as ReplanResult.Suggest

        assertThat(suggested.suggestion.causes).containsExactly(ReplanCause.DAY_PREFERENCE_CHANGED)
        assertThat(suggested.suggestion.rationale)
            .contains("devolveu a escolha")
            .contains("nesta semana")
        assertThat(suggested.candidate.sessions.first { it.type == WorkoutType.LONG }.date)
            .isEqualTo(sunday)
        // The persisted preference is never touched by the intent.
        assertThat(profile.dayPreferences).isEqualTo(persisted)
        assertThat(suggested.suggestion.intent.dayPreferences).isEqualTo(SessionDayPreferences())
    }

    @Test
    fun `a quality preference tomorrow is refused when today already has a quality`() {
        val availability = mapOf(
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.THURSDAY to 40,
            DayOfWeek.SATURDAY to 90,
            DayOfWeek.SUNDAY to 40,
        )
        val profile = profile(availability)
        val current = generatedWithHistory(profile, today = wednesday)
        assertThat(current.sessions.single { it.type == WorkoutType.QUALITY }.date).isEqualTo(wednesday)

        val result = planner.evaluate(
            input(
                current = current,
                today = wednesday,
                trigger = ReplanTrigger.USER_REQUEST,
                profile = profile,
                load = null,
                volumeReferences = volumeHistory(),
                intent = ReplanIntent(
                    dayPreferences = SessionDayPreferences(qualityDays = setOf(DayOfWeek.THURSDAY)),
                ),
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.NoChange::class.java)
        assertThat((result as ReplanResult.NoChange).reason).contains("dias consecutivos")
    }

    private fun generatedWithHistory(profile: AthleteProfile, today: LocalDate = monday): WeeklyPlan =
        generator.generate(
            WeeklyPlanInput(
                profile = profile,
                readiness = readiness(),
                load = null,
                weekStart = monday,
                today = today,
                volumeReferences = volumeHistory(),
            ),
        )

    private fun fridayAvailability(): Map<DayOfWeek, Int> = mapOf(
        DayOfWeek.MONDAY to 40,
        DayOfWeek.WEDNESDAY to 40,
        DayOfWeek.FRIDAY to 40,
        DayOfWeek.SATURDAY to 90,
    )

    private fun threeDayAvailability(): Map<DayOfWeek, Int> = mapOf(
        DayOfWeek.TUESDAY to 40,
        DayOfWeek.FRIDAY to 40,
        DayOfWeek.SUNDAY to 40,
    )

    private fun volumeHistory(): List<VolumeReference> = listOf(2, 1).map { weeksAgo ->
        VolumeReference(
            weekStart = monday.minusWeeks(weeksAgo.toLong()),
            plannedMinutes = 120,
            executedMinutes = 120,
            strongMinutes = 120,
            strongSessions = 3,
            plannedSessions = 3,
            createdOn = monday.minusWeeks(weeksAgo.toLong()),
            specialWeek = false,
        )
    }

    private fun freshThreeDayWeek(): WeeklyPlan = generator.generate(
        WeeklyPlanInput(
            profile = profile(threeDayAvailability()),
            readiness = readiness(),
            load = null,
            weekStart = monday,
            today = monday,
            volumeReferences = volumeHistory(),
        ),
    )

    private fun downgradedToEasy(plan: WeeklyPlan): WeeklyPlan {
        val sessions = plan.sessions.map { session ->
            if (session.type == WorkoutType.QUALITY) {
                session.copy(
                    type = WorkoutType.EASY,
                    title = "Rodagem",
                    qualityKind = null,
                    planDecision = null,
                    structure = null,
                )
            } else {
                session
            }
        }
        return plan.copy(
            sessions = sessions,
            weeklyMinutes = sessions.sumOf { it.durationMin ?: 0 },
            qualityCount = 0,
        )
    }

    @Suppress("DEPRECATION")
    private fun input(
        current: WeeklyPlan,
        today: LocalDate,
        trigger: ReplanTrigger = ReplanTrigger.MISSED_SESSIONS,
        profile: AthleteProfile = profile(defaultAvailability()),
        readiness: ReadinessResult = readiness(),
        load: LoadSnapshot? = knownLoad(),
        previousWeek: WeeklyPlan? = null,
        recentWeeks: List<WeeklyPlan> = emptyList(),
        volumeReferences: List<VolumeReference>? = null,
        weekNumberInBlock: Int = 1,
        nonTrainablePastDates: Set<LocalDate> = emptySet(),
        missedSessionThreshold: Int = PlanReplanner.PRODUCT_MISSED_SESSION_THRESHOLD,
        currentVersion: Int = 1,
        currentInputsHash: String? = null,
        currentAvailabilityHash: String? = null,
        currentEvaluatedFingerprintVersion: String? = null,
        currentEvaluatedFingerprint: String? = null,
        currentTemporalContextHash: String? = null,
        currentEvaluatedRaceContextHash: String? = null,
        race: RacePlan? = null,
        raceTargetTimeSec: Int? = null,
        eventDates: Set<LocalDate> = emptySet(),
        recovery: RecoveryWindow? = null,
        allowStructuralQualitySlot: Boolean = false,
        dataNowComplete: Boolean = false,
        intent: ReplanIntent = ReplanIntent(),
        graduatedOn: LocalDate? = null,
        recentPainToleranceTriggered: Boolean = false,
    ) = ReplanInput(
        currentPlan = current,
        currentVersion = currentVersion,
        currentInputsHash = currentInputsHash,
        currentAvailabilityHash = currentAvailabilityHash,
        currentEvaluatedFingerprintVersion = currentEvaluatedFingerprintVersion,
        currentEvaluatedFingerprint = currentEvaluatedFingerprint,
        currentTemporalContextHash = currentTemporalContextHash,
        currentEvaluatedRaceContextHash = currentEvaluatedRaceContextHash,
        trigger = trigger,
        profile = profile,
        readiness = readiness,
        load = load,
        previousWeek = previousWeek,
        recentWeeks = recentWeeks,
        volumeReferences = volumeReferences,
        weekNumberInBlock = weekNumberInBlock,
        nonTrainablePastDates = nonTrainablePastDates,
        race = race,
        raceTargetTimeSec = raceTargetTimeSec,
        eventDates = eventDates,
        recovery = recovery,
        missedSessionThreshold = missedSessionThreshold,
        today = today,
        allowStructuralQualitySlot = allowStructuralQualitySlot,
        dataNowComplete = dataNowComplete,
        intent = intent,
        graduatedOn = graduatedOn,
        recentPainToleranceTriggered = recentPainToleranceTriggered,
    )

    private fun generatedPlan(
        profile: AthleteProfile,
        today: LocalDate,
        load: LoadSnapshot? = knownLoad(),
        previousWeek: WeeklyPlan? = null,
        race: RacePlan? = null,
    ) = generator.generate(
        WeeklyPlanInput(
            profile = profile,
            readiness = readiness(),
            load = load,
            weekStart = monday,
            today = today,
            previousWeek = previousWeek,
            race = race,
        ),
    )

    private fun buildRace(): RacePlan = RacePlan("race-1", RaceDistance.FIVE_K, monday.plusDays(34))

    private fun planOf(vararg sessions: PlannedSession, createdOn: LocalDate = monday) = WeeklyPlan(
        weekStart = monday,
        sessions = sessions.toList().sortedBy { it.date },
        weeklyMinutes = sessions.sumOf { it.durationMin ?: 0 },
        longRunMinutes = sessions.firstOrNull { it.type == WorkoutType.LONG }?.durationMin,
        qualityCount = sessions.count { it.type == WorkoutType.QUALITY },
        rationale = "Plano vigente da semana.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-02", "R-PLAN-03"),
        evidenceIds = listOf("EV-SEILER-2010"),
        createdOn = createdOn,
    )

    private fun session(
        date: LocalDate,
        type: WorkoutType,
        durationMin: Int,
        title: String = defaultTitle(type),
        status: SessionStatus = SessionStatus.PLANNED,
        completionEvidence: CompletionEvidence? = null,
        activityId: String? = null,
        closureReason: SessionClosureReason? = null,
        qualityKind: QualityKind? = null,
    ) = PlannedSession(
        date = date,
        type = type,
        title = title,
        durationMin = durationMin,
        rationale = "Conteúdo da sessão.",
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-SEILER-2010"),
        targets = PrescriptionTargets(primary = TargetKind.RPE),
        status = status,
        completionEvidence = completionEvidence,
        activityId = activityId,
        closureReason = closureReason,
        qualityKind = qualityKind,
    )

    private fun defaultTitle(type: WorkoutType): String = when (type) {
        WorkoutType.REST -> "Descanso"
        WorkoutType.EASY -> "Rodagem"
        WorkoutType.LONG -> "Longão"
        WorkoutType.QUALITY -> "Tempo"
    }

    private fun defaultAvailability(): Map<DayOfWeek, Int> = mapOf(
        DayOfWeek.MONDAY to 40,
        DayOfWeek.WEDNESDAY to 40,
        DayOfWeek.SATURDAY to 90,
    )

    private fun completedPreviousWeek(): WeeklyPlan {
        val previousMonday = monday.minusWeeks(1)
        val sessions = (0L..3L).map { offset ->
            PlannedSession(
                date = previousMonday.plusDays(offset),
                type = WorkoutType.EASY,
                title = "Rodagem",
                durationMin = 40,
                rationale = "Base aeróbica.",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
                status = SessionStatus.DONE,
                completionEvidence = CompletionEvidence.ACTIVITY,
                activityId = "previous-$offset",
            )
        }
        return WeeklyPlan(
            weekStart = previousMonday,
            sessions = sessions,
            weeklyMinutes = 160,
            longRunMinutes = null,
            qualityCount = 0,
            rationale = "Semana anterior concluída.",
            confidence = DataConfidence.MEDIUM,
            ruleIds = listOf("R-ZONE-01"),
            evidenceIds = listOf("EV-SEILER-2010"),
        )
    }

    private fun profile(
        availability: Map<DayOfWeek, Int>,
        thresholdPace: Int = 360,
        treadmillAccess: Boolean = false,
    ) = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        restingHeartRate = 58,
        maxHeartRateObserved = 187,
        lactateThresholdHeartRate = 180,
        thresholdPace = Pace.fromSecondsPerKm(thresholdPace),
        experience = Experience.INTERMEDIATE,
        timezone = "America/Sao_Paulo",
        weeklyAvailability = WeeklyAvailability(availability),
        treadmillAccess = treadmillAccess,
    )

    private fun readiness() = ReadinessResult(
        score = 80,
        level = ReadinessLevel.GREEN,
        confidence = DataConfidence.HIGH,
        components = mapOf(ReadinessComponent.SUBJECTIVE to 80),
        missing = emptySet(),
        flags = emptySet<ReadinessFlag>(),
    )

    private fun knownLoad() = LoadSnapshot(
        daily = emptyList(),
        ctlSeries = emptyList(),
        atlSeries = emptyList(),
        ctl = 0.0,
        atl = 0.0,
        tsb = 0.0,
        acuteAverage7d = 0.0,
        chronicAverage28d = 0.0,
        acwr = 1.0,
        monotony = 1.2,
        missingDays = 16,
        coverage = LoadCoverage(
            daysInWindow = 28,
            daysWithLoad = 12,
            daysWithoutActivity = 16,
            daysWithoutData = 0,
            lastActivityAt = Instant.parse("2026-10-30T10:00:00Z"),
            sourceFresh = true,
        ),
        strain = 400.0,
    )
}
