package com.meucoach.app.application

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.application.TrainingSignalSource
import com.meucoach.app.time.FakeTimeProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.CheckInRepository
import com.meucoach.core.data.repository.DailyMetricsRepository
import com.meucoach.core.data.repository.NewRaceEvent
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.RaceEventOutcome
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.data.start.StartToRunStore
import com.meucoach.core.domain.prescription.CompletedRace
import com.meucoach.core.domain.prescription.RacePlan
import com.meucoach.core.domain.prescription.RecoveryWindow
import com.meucoach.core.domain.prescription.SessionRelocator
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.replan.PlanReplanner
import com.meucoach.core.domain.replan.PlanningFingerprints
import com.meucoach.core.domain.replan.ReplanCause
import com.meucoach.core.domain.replan.ReplanIntent
import com.meucoach.core.domain.replan.ReplanTrigger
import com.meucoach.core.domain.replan.TemporaryAvailability
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.Experience
import com.meucoach.core.model.Pace
import com.meucoach.core.model.RaceCompletionSource
import com.meucoach.core.model.RaceDistance
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EvaluateReplanTest {
    private lateinit var database: MeuCoachDatabase
    private lateinit var profiles: ProfileRepository
    private lateinit var checkIns: CheckInRepository
    private lateinit var plans: TrainingPlanRepository
    private lateinit var raceEvents: RaceEventRepository
    private lateinit var evaluate: EvaluateReplan
    private lateinit var apply: ApplyReplan
    private lateinit var contexts: ReplanContextBuilder
    private val clock = Clock.fixed(Instant.parse("2026-11-04T12:00:00Z"), ZoneOffset.UTC)
    private val timeProvider = FakeTimeProvider(clock.instant(), ZoneOffset.UTC)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room
            .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        profiles = ProfileRepository(database, clock)
        checkIns = CheckInRepository(database, clock)
        val metrics = DailyMetricsRepository(database, clock)
        val activities = ActivityRepository(database = database, clock = clock, zoneId = ZoneOffset.UTC)
        plans = TrainingPlanRepository(database, clock)
        raceEvents = RaceEventRepository(database, clock)
        contexts = ReplanContextBuilder(
            plans = plans,
            profiles = profiles,
            checkIns = checkIns,
            signals = TrainingSignalSource(
                checkIns = checkIns,
                metrics = metrics,
                activities = activities,
                executions = SessionExecutionRepository(database, clock),
            ),
            raceEvents = raceEvents,
            timeProvider = timeProvider,
            startToRunStore = StartToRunStore(ApplicationProvider.getApplicationContext()),
        )
        evaluate = EvaluateReplan(contexts, plans)
        apply = ApplyReplan(plans, contexts, evaluate)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `two missed sessions suggest a revision and preserve today and the past`(): Unit = runBlocking {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        plans.saveWeek(replanPlan())
        val before = plans.getWeek(REPLAN_WEEK_START)!!

        val result = evaluate(explicit = false)

        assertThat(result).isInstanceOf(EvaluateReplanResult.Suggestion::class.java)
        val suggestion = result as EvaluateReplanResult.Suggestion
        assertThat(suggestion.suggestion.trigger).isEqualTo(ReplanTrigger.MISSED_SESSIONS)
        assertThat(suggestion.suggestion.missedTrainableCount).isEqualTo(2)
        assertThat(suggestion.diff).hasSize(1)
        assertThat(suggestion.diff.single().date).isEqualTo(REPLAN_WEEK_START.plusDays(4))
        assertThat(suggestion.diff.single().kind).isEqualTo(ReplanChangeKind.MODIFIED)

        val untouched = before.sessions.filter { !it.date.isAfter(REPLAN_TODAY) }
        assertThat(suggestion.candidate.sessions.filter { !it.date.isAfter(REPLAN_TODAY) })
            .isEqualTo(untouched)
        assertThat(plans.getWeek(REPLAN_WEEK_START)).isEqualTo(before)
        assertThat(plans.getWeekRecord(REPLAN_WEEK_START)!!.version).isEqualTo(1)
    }

    @Test
    fun `derives today and week start from one instant and the persisted profile timezone`(): Unit = runBlocking {
        val instant = Instant.parse("2026-11-09T02:00:00Z")
        val utcProvider = FakeTimeProvider(instant, ZoneOffset.UTC)
        val localContexts = ReplanContextBuilder(
            plans = plans,
            profiles = profiles,
            checkIns = checkIns,
            signals = TrainingSignalSource(
                checkIns = checkIns,
                metrics = DailyMetricsRepository(database, clock),
                activities = ActivityRepository(database = database, clock = clock, zoneId = ZoneOffset.UTC),
                executions = SessionExecutionRepository(database, clock),
            ),
            raceEvents = RaceEventRepository(database, clock),
            timeProvider = utcProvider,
            startToRunStore = StartToRunStore(ApplicationProvider.getApplicationContext()),
        )
        val profile = replanProfile().copy(timezone = "America/Sao_Paulo")
        profiles.saveProfile(profile)
        checkIns.save(replanCheckIn(date = REPLAN_WEEK_START.plusDays(6)))
        plans.saveWeek(replanPlan(createdOn = REPLAN_WEEK_START))

        val context = localContexts.build(explicit = false)!!

        assertThat(context.today).isEqualTo(LocalDate.of(2026, 11, 8))
        assertThat(context.record.plan.weekStart).isEqualTo(REPLAN_WEEK_START)
        assertThat(context.input.temporalContextHash)
            .isEqualTo(PlanningFingerprints.temporalContextHash(profile))
        assertThat(context.input.today).isEqualTo(context.today)
    }

    @Test
    fun `captures the availability baseline without infirming a change`(): Unit = runBlocking {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        plans.saveWeek(replanPlan(createdOn = REPLAN_TODAY))
        assertThat(plans.getWeekRecord(REPLAN_WEEK_START)!!.availabilityHash).isNull()

        val result = evaluate(explicit = false)

        assertThat(result).isInstanceOf(EvaluateReplanResult.NoChange::class.java)
        val stored = plans.getWeekRecord(REPLAN_WEEK_START)!!
        assertThat(stored.availabilityHash).isNotNull()
        assertThat(stored.version).isEqualTo(1)
        assertThat(stored.generatedFromFingerprint).isNull()
        assertThat(stored.lastEvaluatedFingerprint)
            .isEqualTo(PlanningFingerprints.of(replanProfile()).hash)
        assertThat(stored.temporalContextHash)
            .isEqualTo(PlanningFingerprints.temporalContextHash(replanProfile()))
    }

    @Test
    fun `a changed profile triggers T4 without claiming the old plan was generated by it`(): Unit = runBlocking {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        plans.saveWeek(
            replanPlan(
                createdOn = REPLAN_TODAY,
                sessions = listOf(
                    easySession(REPLAN_TODAY, durationMin = 40),
                    qualitySession(REPLAN_WEEK_START.plusDays(4)),
                ),
            ),
        )
        // First evaluation captures the checkpoint for the original profile.
        evaluate(explicit = false)
        val before = plans.getWeekRecord(REPLAN_WEEK_START)!!
        assertThat(before.generatedFromFingerprint).isNull()

        profiles.saveProfile(replanProfile().copy(experience = Experience.BEGINNER))
        val result = evaluate(explicit = false)

        assertThat(result).isInstanceOf(EvaluateReplanResult.Suggestion::class.java)
        val suggestion = result as EvaluateReplanResult.Suggestion
        assertThat(suggestion.suggestion.causes).contains(ReplanCause.PROFILE_CHANGED)
        assertThat(suggestion.suggestion.ruleIds).contains("R-PLAN-09")
        assertThat(suggestion.candidate.qualityCount).isZero()
        assertThat(plans.getWeekRecord(REPLAN_WEEK_START)!!.version).isEqualTo(1)
        assertThat(plans.getWeekRecord(REPLAN_WEEK_START)!!.generatedFromFingerprint).isNull()
        assertThat(plans.getWeekRecord(REPLAN_WEEK_START)!!.lastEvaluatedFingerprint)
            .isEqualTo(PlanningFingerprints.of(replanProfile()).hash)
    }

    @Test
    fun `calibration after a manual move keeps the moved day in the diff`(): Unit = runBlocking {
        val oldProfile = replanProfile().copy(
            lactateThresholdHeartRate = 185,
            thresholdPace = Pace.fromSecondsPerKm(376),
        )
        val calibratedProfile = oldProfile.copy(
            lactateThresholdHeartRate = 163,
            thresholdPace = Pace.fromSecondsPerKm(396),
        )
        val friday = REPLAN_WEEK_START.plusDays(4)
        val thursday = REPLAN_WEEK_START.plusDays(3)
        profiles.saveProfile(oldProfile)
        checkIns.save(replanCheckIn())
        val base = replanPlan(
            createdOn = REPLAN_TODAY,
            sessions = listOf(
                easySession(REPLAN_TODAY, durationMin = 40),
                qualitySession(friday, durationMin = 30),
            ),
        )
        val relocated = SessionRelocator.relocate(base, friday, thursday) as SessionRelocator.RelocateResult.Applied
        plans.saveWeek(
            base.copy(
                sessions = relocated.sessions,
                ruleIds = (base.ruleIds + SessionRelocator.MOVE_RULE_ID).distinct(),
            ),
        )
        // First evaluation captures the checkpoint for the original profile.
        evaluate(explicit = false)

        profiles.saveProfile(calibratedProfile)
        val result = evaluate(explicit = false)

        val suggestion = result as EvaluateReplanResult.Suggestion
        assertThat(suggestion.suggestion.causes).contains(ReplanCause.PROFILE_CHANGED)
        assertThat(suggestion.suggestion.ruleIds).doesNotContain(ReplanCause.PROFILE_CHANGED.name)
        assertThat(suggestion.suggestion.ruleIds).contains(SessionRelocator.MOVE_RULE_ID)
        assertThat(suggestion.suggestion.ruleIds).contains("R-PLAN-09")
        val moved = suggestion.candidate.sessions.first { it.date == thursday }
        assertThat(moved.type).isEqualTo(qualitySession(thursday).type)
        assertThat(moved.ruleIds).contains(SessionRelocator.MOVE_RULE_ID)
        assertThat(suggestion.candidate.sessions.none { it.date == friday }).isTrue()
        val changed = suggestion.diff.single { it.date == thursday }
        assertThat(changed.kind).isEqualTo(ReplanChangeKind.MODIFIED)
        assertThat(suggestion.diff.none { it.date == friday }).isTrue()
    }

    @Test
    fun `a plan with no deviation only reappears when the user asks`(): Unit = runBlocking {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        plans.saveWeek(
            replanPlan(
                createdOn = REPLAN_TODAY,
                sessions = listOf(
                    easySession(REPLAN_TODAY, durationMin = 40),
                    qualitySession(REPLAN_WEEK_START.plusDays(4)),
                ),
            ),
        )
        plans.captureAvailabilityBaseline(
            REPLAN_WEEK_START,
            PlanReplanner.availabilityHash(replanProfile().weeklyAvailability),
        )

        val automatic = evaluate(explicit = false)
        val explicit = evaluate(explicit = true)

        assertThat(automatic).isInstanceOf(EvaluateReplanResult.NoChange::class.java)
        assertThat(explicit).isInstanceOf(EvaluateReplanResult.Suggestion::class.java)
        val suggestion = explicit as EvaluateReplanResult.Suggestion
        assertThat(suggestion.suggestion.trigger).isEqualTo(ReplanTrigger.USER_REQUEST)
        assertThat(suggestion.suggestion.missedTrainableCount).isZero()
    }

    @Test
    fun `an illness check-in never counts as a missed session`(): Unit = runBlocking {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn(REPLAN_WEEK_START, illness = true))
        checkIns.save(replanCheckIn())
        plans.saveWeek(
            replanPlan(
                sessions = listOf(
                    easySession(REPLAN_WEEK_START),
                    easySession(REPLAN_WEEK_START.plusDays(1), durationMin = 35),
                    easySession(REPLAN_TODAY, durationMin = 40),
                    qualitySession(REPLAN_WEEK_START.plusDays(4)),
                ),
            ),
        )
        plans.captureAvailabilityBaseline(
            REPLAN_WEEK_START,
            PlanReplanner.availabilityHash(replanProfile().weeklyAvailability),
        )

        val automatic = evaluate(explicit = false)
        val explicit = evaluate(explicit = true)

        assertThat(automatic).isInstanceOf(EvaluateReplanResult.NoChange::class.java)
        assertThat(explicit).isInstanceOf(EvaluateReplanResult.Suggestion::class.java)
        assertThat((explicit as EvaluateReplanResult.Suggestion).suggestion.missedTrainableCount)
            .isEqualTo(1)
    }

    @Test
    fun `a changed availability triggers a revision without missed sessions`(): Unit = runBlocking {
        val oldProfile = replanProfile(fridayMinutes = 45)
        profiles.saveProfile(oldProfile)
        checkIns.save(replanCheckIn())
        plans.saveWeek(
            replanPlan(
                createdOn = REPLAN_TODAY,
                sessions = listOf(
                    easySession(REPLAN_TODAY, durationMin = 40),
                    qualitySession(REPLAN_WEEK_START.plusDays(4)),
                ),
            ),
        )
        plans.captureAvailabilityBaseline(
            REPLAN_WEEK_START,
            PlanReplanner.availabilityHash(oldProfile.weeklyAvailability),
        )
        profiles.saveProfile(replanProfile(fridayMinutes = 30))

        val result = evaluate(explicit = false)

        assertThat(result).isInstanceOf(EvaluateReplanResult.Suggestion::class.java)
        val suggestion = result as EvaluateReplanResult.Suggestion
        assertThat(suggestion.suggestion.trigger).isEqualTo(ReplanTrigger.AVAILABILITY_CHANGED)
        assertThat(suggestion.suggestion.missedTrainableCount).isZero()
    }

    @Test
    fun `the same input produces the same suggestion and inputs hash`(): Unit = runBlocking {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        plans.saveWeek(replanPlan())
        val first = evaluate(explicit = true) as EvaluateReplanResult.Suggestion

        plans.saveWeek(replanPlan())
        val second = evaluate(explicit = true) as EvaluateReplanResult.Suggestion

        assertThat(second.suggestion.expectedInputsHash)
            .isEqualTo(first.suggestion.expectedInputsHash)
        assertThat(second.candidate).isEqualTo(first.candidate)
        assertThat(second.diff).isEqualTo(first.diff)
    }

    @Test
    fun `reports an unavailable week when only a past week exists`(): Unit = runBlocking {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        val otherWeek = REPLAN_WEEK_START.minusWeeks(1)
        plans.saveWeek(
            replanPlan(
                weekStart = otherWeek,
                createdOn = otherWeek,
                sessions = listOf(
                    easySession(otherWeek, durationMin = 30),
                    qualitySession(otherWeek.plusDays(4)),
                ),
            ),
        )

        val result = evaluate(explicit = true)

        assertThat(result).isInstanceOf(EvaluateReplanResult.Unavailable::class.java)
        assertThat((result as EvaluateReplanResult.Unavailable).reason)
            .contains("semana planejada")
    }

    @Test
    fun `missed candidates lists only eligible past planned sessions`(): Unit = runBlocking {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        plans.saveWeek(
            replanPlan(
                sessions = listOf(
                    easySession(REPLAN_WEEK_START, durationMin = 40),
                    easySession(
                        REPLAN_WEEK_START.plusDays(1),
                        durationMin = 35,
                        status = SessionStatus.DONE,
                        evidence = CompletionEvidence.MANUAL,
                    ),
                    easySession(REPLAN_TODAY, durationMin = 40),
                    qualitySession(REPLAN_WEEK_START.plusDays(4)),
                ),
            ),
        )

        val candidates = evaluate.missedCandidates()

        assertThat(candidates.map { it.date }).containsExactly(REPLAN_WEEK_START)
    }

    @Test
    fun `temporary availability constrains the candidate without changing the profile`(): Unit = runBlocking {
        val profile = replanProfile(fridayMinutes = 40)
        profiles.saveProfile(profile)
        checkIns.save(replanCheckIn())
        plans.saveWeek(
            replanPlan(
                sessions = listOf(
                    easySession(REPLAN_WEEK_START, durationMin = 40),
                    easySession(REPLAN_WEEK_START.plusDays(1), durationMin = 35),
                    easySession(REPLAN_TODAY, durationMin = 40),
                    qualitySession(REPLAN_WEEK_START.plusDays(4), durationMin = 40),
                ),
            ),
        )
        val baseline = PlanReplanner.availabilityHash(profile.weeklyAvailability)
        plans.captureAvailabilityBaseline(REPLAN_WEEK_START, baseline)
        val friday = REPLAN_WEEK_START.plusDays(4)
        val intent = ReplanIntent(temporaryAvailability = listOf(TemporaryAvailability(friday, 20)))

        val context = contexts.build(explicit = true, intent = intent)
        val result = evaluate(explicit = true, intent = intent)

        assertThat(context?.input?.intent).isEqualTo(intent)
        assertThat(context?.input?.profile?.weeklyAvailability?.minutesOn(DayOfWeek.FRIDAY))
            .isEqualTo(40)
        val suggestion = result as EvaluateReplanResult.Suggestion
        assertThat(suggestion.suggestion.intent).isEqualTo(intent)
        assertThat(suggestion.suggestion.expectedAvailabilityHash).isEqualTo(baseline)
        assertThat(suggestion.candidate.sessions.first { it.date == friday }.durationMin)
            .isLessThanOrEqualTo(20)
        assertThat(profiles.getProfile()!!.weeklyAvailability.minutesOn(DayOfWeek.FRIDAY))
            .isEqualTo(40)
    }

    @Test
    fun `the context carries the persisted weeks for volume progression`(): Unit = runBlocking {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        plans.saveWeek(replanPlan())
        val previousStart = REPLAN_WEEK_START.minusWeeks(1)
        plans.saveWeek(
            replanPlan(
                weekStart = previousStart,
                createdOn = previousStart,
                sessions = listOf(
                    easySession(
                        previousStart,
                        durationMin = 40,
                        status = SessionStatus.DONE,
                        evidence = CompletionEvidence.MANUAL,
                    ),
                ),
            ),
        )

        val context = contexts.build(explicit = true)!!

        assertThat(context.input.previousWeek?.weekStart).isEqualTo(previousStart)
        assertThat(context.input.recentWeeks.map { it.weekStart }).containsExactly(previousStart)
        // ADR 0050: the replanner receives the real projection, not a plan-derived fallback.
        assertThat(context.input.volumeReferences).isNotNull
        assertThat(context.input.volumeReferences?.map { it.weekStart }).containsExactly(previousStart)
        assertThat(context.input.volumeReferences?.single()?.strongMinutes).isZero()
    }

    @Test
    fun `history window reads up to twelve weeks without duplicating previous week`(): Unit = runBlocking {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        plans.saveWeek(replanPlan())
        val weekStarts = (1L..13L).map { REPLAN_WEEK_START.minusWeeks(it) }
        weekStarts.forEach { start ->
            plans.saveWeek(replanPlan(weekStart = start, createdOn = start))
        }

        val context = contexts.build(explicit = true)!!

        assertThat(context.input.recentWeeks.map { it.weekStart })
            .containsExactlyElementsOf(weekStarts.take(12))
        assertThat(context.input.previousWeek?.weekStart).isEqualTo(REPLAN_WEEK_START.minusWeeks(1))
        assertThat(context.input.volumeReferences?.map { it.weekStart })
            .containsExactlyElementsOf(weekStarts.take(12).reversed())
        assertThat(context.input.volumeReferences?.map { it.weekStart }).doesNotHaveDuplicates()
    }

    @Test
    fun `adding a race event triggers RACE_CHANGED and accept advances the checkpoint`(): Unit = runBlocking {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        plans.saveWeek(replanPlan(createdOn = REPLAN_TODAY))
        val baseline = evaluate(explicit = false)
        assertThat(baseline).isInstanceOf(EvaluateReplanResult.NoChange::class.java)
        val emptyHash = PlanningFingerprints.raceContextHash(null, null, emptySet())
        assertThat(plans.getWeekRecord(REPLAN_WEEK_START)!!.lastEvaluatedRaceContextHash)
            .isEqualTo(emptyHash)

        val friday = REPLAN_WEEK_START.plusDays(4)
        val created = raceEvents.create(NewRaceEvent(RaceDistance.TEN_K, friday, 3_000))
        val event = (created as RaceEventOutcome.Saved).event
        val activeHash = PlanningFingerprints.raceContextHash(
            race = RacePlan.from(event),
            raceTargetTimeSec = event.targetTimeSec,
            eventDates = setOf(friday),
        )

        val suggested = evaluate(explicit = false) as EvaluateReplanResult.Suggestion

        val suggestion = suggested.suggestion
        assertThat(suggestion.trigger).isEqualTo(ReplanTrigger.RACE_CHANGED)
        assertThat(suggestion.causes).containsExactly(ReplanCause.RACE_CHANGED)
        assertThat(suggestion.raceContextHash).isEqualTo(activeHash)
        assertThat(suggestion.expectedInputsHash).isEqualTo(
            PlanReplanner.inputsHash(contexts.build(explicit = false)!!.input),
        )
        assertThat(plans.getWeekRecord(REPLAN_WEEK_START)!!.lastEvaluatedRaceContextHash)
            .isEqualTo(emptyHash)

        val applied = apply(
            ApplyReplanRequest(
                suggestion = suggestion,
                candidate = suggested.candidate,
                today = REPLAN_TODAY,
                explicit = false,
            ),
        )

        assertThat(applied).isInstanceOf(ApplyReplanResult.Applied::class.java)
        val record = plans.getWeekRecord(REPLAN_WEEK_START)!!
        assertThat(record.version).isEqualTo(2)
        assertThat(record.lastEvaluatedRaceContextHash).isEqualTo(activeHash)
        assertThat(plans.getLatestRevision(REPLAN_WEEK_START)!!.trigger)
            .isEqualTo(ReplanTrigger.RACE_CHANGED.name)
    }

    @Test
    fun `auto-completed race triggers recovery without duplicating RACE_CHANGED`(): Unit = runBlocking {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        plans.saveWeek(replanPlan(createdOn = REPLAN_TODAY))
        val raceDate = REPLAN_TODAY.minusDays(1)
        // Fixture: prova de ontem, criada quando ainda era futuro; evento pode envelhecer.
        val historicalRaces = RaceEventRepository(
            database,
            clock,
            todayProvider = { raceDate.minusDays(1) },
        )
        val created = historicalRaces.create(NewRaceEvent(RaceDistance.TEN_K, raceDate, 3_000))
        val event = (created as RaceEventOutcome.Saved).event
        assertThat(evaluate(explicit = false)).isInstanceOf(EvaluateReplanResult.NoChange::class.java)
        val activeHash = PlanningFingerprints.raceContextHash(
            race = RacePlan.from(event),
            raceTargetTimeSec = event.targetTimeSec,
            eventDates = setOf(raceDate),
        )
        assertThat(plans.getWeekRecord(REPLAN_WEEK_START)!!.lastEvaluatedRaceContextHash)
            .isEqualTo(activeHash)

        // The same status transition performed by AutoCompleteRaceFromActivity.
        val completed = raceEvents.complete(event.id, source = RaceCompletionSource.AUTO_IMPORT)
        assertThat(completed).isInstanceOf(RaceEventOutcome.Saved::class.java)

        val result = evaluate(explicit = false)

        val suggestion = (result as EvaluateReplanResult.Suggestion).suggestion
        assertThat(suggestion.trigger).isEqualTo(ReplanTrigger.RACE_COMPLETED)
        assertThat(suggestion.causes).containsExactly(ReplanCause.RACE_COMPLETED)
        assertThat(suggestion.recoveryEventId).isEqualTo(event.id)
        assertThat(suggestion.rationale).contains("A prova foi concluída")
        assertThat(suggestion.rationale).doesNotContain("Mais de um motivo")
        val recovery = RecoveryWindow(
            CompletedRace(event.id, RaceDistance.TEN_K, raceDate),
        )
        assertThat(suggestion.raceContextHash).isEqualTo(
            PlanningFingerprints.raceContextHash(
                race = null,
                raceTargetTimeSec = null,
                eventDates = setOf(raceDate),
                recovery = recovery,
            ),
        )
    }
}
