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
import com.meucoach.core.data.repository.DailyPrescriptionRepository
import com.meucoach.core.data.repository.NewRaceEvent
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.RaceEventOutcome
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.data.start.StartToRunStore
import com.meucoach.core.domain.load.ActivitySourceStatus
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WeeklyPlanGenerator
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.replan.PlanReplanner
import com.meucoach.core.domain.replan.PlanUpgrade
import com.meucoach.core.domain.replan.PlanningFingerprints
import com.meucoach.core.domain.replan.ReplanCause
import com.meucoach.core.domain.replan.ReplanIntent
import com.meucoach.core.domain.replan.ReplanSuggestion
import com.meucoach.core.domain.replan.ReplanTrigger
import com.meucoach.core.domain.replan.SessionMove
import com.meucoach.core.domain.replan.TemporaryAvailability
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.SessionDayPreferences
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
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ApplyReplanTest {
    private lateinit var database: MeuCoachDatabase
    private lateinit var profiles: ProfileRepository
    private lateinit var checkIns: CheckInRepository
    private lateinit var metrics: DailyMetricsRepository
    private lateinit var activities: ActivityRepository
    private lateinit var plans: TrainingPlanRepository
    private lateinit var prescriptions: DailyPrescriptionRepository
    private lateinit var getPrescription: GetTodayPrescription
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
        metrics = DailyMetricsRepository(database, clock)
        activities = ActivityRepository(database = database, clock = clock, zoneId = ZoneOffset.UTC)
        plans = TrainingPlanRepository(database, clock)
        prescriptions = DailyPrescriptionRepository(database, clock)
        getPrescription = GetTodayPrescription(prescriptions)
        val contexts = ReplanContextBuilder(
            plans = plans,
            profiles = profiles,
            checkIns = checkIns,
            signals = TrainingSignalSource(
                checkIns = checkIns,
                metrics = metrics,
                activities = activities,
                executions = SessionExecutionRepository(database, clock),
            ),
            raceEvents = RaceEventRepository(database, clock),
            timeProvider = timeProvider,
            startToRunStore = StartToRunStore(ApplicationProvider.getApplicationContext()),
        )
        this.contexts = contexts
        evaluate = EvaluateReplan(contexts, plans)
        apply = ApplyReplan(plans, contexts, evaluate)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `accepts the revision without touching today, the past or protected sessions`(): Unit = runBlocking {
        val plan = replanPlan(
            sessions = listOf(
                easySession(REPLAN_WEEK_START, durationMin = 40),
                easySession(REPLAN_WEEK_START.plusDays(1), durationMin = 35),
                easySession(REPLAN_TODAY, durationMin = 40),
                easySession(
                    REPLAN_WEEK_START.plusDays(3),
                    status = SessionStatus.DONE,
                    evidence = CompletionEvidence.MANUAL,
                ),
                qualitySession(REPLAN_WEEK_START.plusDays(4)),
            ),
        )
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        plans.saveWeek(plan)
        val before = plans.getWeek(REPLAN_WEEK_START)!!
        val beforePrescription = prescriptionFor(before)

        val evaluated = evaluate(explicit = true) as EvaluateReplanResult.Suggestion
        val outcome = apply(
            ApplyReplanRequest(
                suggestion = evaluated.suggestion,
                candidate = evaluated.candidate,
                today = REPLAN_TODAY,
                explicit = true,
            ),
        )

        assertThat(outcome).isInstanceOf(ApplyReplanResult.Applied::class.java)
        assertThat((outcome as ApplyReplanResult.Applied).version).isEqualTo(2)

        val after = plans.getWeek(REPLAN_WEEK_START)!!
        assertThat(after.sessions.filter { !it.date.isAfter(REPLAN_TODAY) })
            .isEqualTo(before.sessions.filter { !it.date.isAfter(REPLAN_TODAY) })
        val protectedBefore = before.sessions.first { it.date == REPLAN_WEEK_START.plusDays(3) }
        val protectedAfter = after.sessions.first { it.date == REPLAN_WEEK_START.plusDays(3) }
        assertThat(protectedAfter).isEqualTo(protectedBefore)
        assertThat(protectedAfter.status).isEqualTo(SessionStatus.DONE)
        assertThat(after.sessions.first { it.date == REPLAN_WEEK_START.plusDays(4) }.title)
            .isEqualTo("Rodagem")

        val afterPrescription = prescriptionFor(after)
        assertThat(afterPrescription.id).isEqualTo(beforePrescription.id)
        assertThat(prescriptions.getVersions(REPLAN_TODAY)).hasSize(1)

        val revision = plans.getLatestRevision(REPLAN_WEEK_START)!!
        assertThat(revision.fromVersion).isEqualTo(1)
        assertThat(revision.toVersion).isEqualTo(2)
        assertThat(revision.replacedSessions.map { it.date })
            .containsExactly(REPLAN_WEEK_START.plusDays(4))
        assertThat(plans.getWeekRecord(REPLAN_WEEK_START)!!.version).isEqualTo(2)
        assertThat(plans.getWeekRecord(REPLAN_WEEK_START)!!.generatedFromFingerprint)
            .isEqualTo(PlanningFingerprints.of(replanProfile()).hash)
        assertThat(plans.getWeekRecord(REPLAN_WEEK_START)!!.generatedFromProfileSnapshotJson)
            .isNotNull()
    }

    @Test
    fun `rejects an outdated suggestion instead of applying it`(): Unit = runBlocking {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        plans.saveWeek(replanPlan())
        val evaluated = evaluate(explicit = true) as EvaluateReplanResult.Suggestion
        val request = ApplyReplanRequest(
            suggestion = evaluated.suggestion,
            candidate = evaluated.candidate,
            today = REPLAN_TODAY,
            explicit = true,
        )
        assertThat(apply(request)).isInstanceOf(ApplyReplanResult.Applied::class.java)

        val stale = apply(request)

        assertThat(stale).isInstanceOf(ApplyReplanResult.Stale::class.java)
        assertThat((stale as ApplyReplanResult.Stale).reevaluated)
            .isInstanceOf(EvaluateReplanResult.NoChange::class.java)
        assertThat(plans.getWeekRecord(REPLAN_WEEK_START)!!.version).isEqualTo(2)
        assertThat(database.weeklyPlanRevisionDao().getAll()).hasSize(1)
    }

    @Test
    fun `re-evaluates when the inputs changed before acceptance`(): Unit = runBlocking {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        plans.saveWeek(replanPlan())
        val evaluated = evaluate(explicit = true) as EvaluateReplanResult.Suggestion

        checkIns.save(replanCheckIn().copy(sleepQuality = 1, fatigue = 5))
        val outcome = apply(
            ApplyReplanRequest(
                suggestion = evaluated.suggestion,
                candidate = evaluated.candidate,
                today = REPLAN_TODAY,
                explicit = true,
            ),
        )

        assertThat(outcome).isInstanceOf(ApplyReplanResult.Stale::class.java)
        val fresh = (outcome as ApplyReplanResult.Stale).reevaluated
        assertThat(fresh).isInstanceOf(EvaluateReplanResult.Suggestion::class.java)
        assertThat((fresh as EvaluateReplanResult.Suggestion).suggestion.expectedInputsHash)
            .isNotEqualTo(evaluated.suggestion.expectedInputsHash)
        assertThat(plans.getWeekRecord(REPLAN_WEEK_START)!!.version).isEqualTo(1)
        assertThat(database.weeklyPlanRevisionDao().getAll()).isEmpty()
    }

    @Test
    fun `re-evaluates when the race context changed before acceptance`(): Unit = runBlocking {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        plans.saveWeek(replanPlan())
        val evaluated = evaluate(explicit = true) as EvaluateReplanResult.Suggestion

        val created = RaceEventRepository(database, clock).create(
            NewRaceEvent(RaceDistance.TEN_K, REPLAN_WEEK_START.plusDays(4), 3_000),
        )
        assertThat(created).isInstanceOf(RaceEventOutcome.Saved::class.java)
        val outcome = apply(
            ApplyReplanRequest(
                suggestion = evaluated.suggestion,
                candidate = evaluated.candidate,
                today = REPLAN_TODAY,
                explicit = true,
            ),
        )

        assertThat(outcome).isInstanceOf(ApplyReplanResult.Stale::class.java)
        val fresh = (outcome as ApplyReplanResult.Stale).reevaluated
        assertThat(fresh).isInstanceOf(EvaluateReplanResult.Suggestion::class.java)
        assertThat((fresh as EvaluateReplanResult.Suggestion).suggestion.causes)
            .contains(ReplanCause.RACE_CHANGED)
        assertThat(plans.getWeekRecord(REPLAN_WEEK_START)!!.version).isEqualTo(1)
        assertThat(database.weeklyPlanRevisionDao().getAll()).isEmpty()
    }

    @Test
    fun `re-evaluates when the profile changed before acceptance`(): Unit = runBlocking {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        plans.saveWeek(replanPlan())
        val evaluated = evaluate(explicit = true) as EvaluateReplanResult.Suggestion

        profiles.saveProfile(replanProfile().copy(experience = com.meucoach.core.model.Experience.ADVANCED))
        val outcome = apply(
            ApplyReplanRequest(
                suggestion = evaluated.suggestion,
                candidate = evaluated.candidate,
                today = REPLAN_TODAY,
                explicit = true,
            ),
        )

        assertThat(outcome).isInstanceOf(ApplyReplanResult.Stale::class.java)
        assertThat(plans.getWeekRecord(REPLAN_WEEK_START)!!.version).isEqualTo(1)
        assertThat(database.weeklyPlanRevisionDao().getAll()).isEmpty()
    }

    @Test
    fun `accepting a day preference revision does not persist it in the profile`(): Unit = runBlocking {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        plans.saveWeek(replanPlan())
        val friday = REPLAN_WEEK_START.plusDays(4)
        val evaluated = evaluate(
            explicit = true,
            intent = ReplanIntent(
                dayPreferences = SessionDayPreferences(longRunDay = DayOfWeek.FRIDAY),
            ),
        ) as EvaluateReplanResult.Suggestion

        val outcome = apply(
            ApplyReplanRequest(
                suggestion = evaluated.suggestion,
                candidate = evaluated.candidate,
                today = REPLAN_TODAY,
                explicit = true,
            ),
        )

        assertThat(outcome).isInstanceOf(ApplyReplanResult.Applied::class.java)
        assertThat(plans.getWeek(REPLAN_WEEK_START)!!.sessions.single { it.date == friday }.type)
            .isEqualTo(WorkoutType.LONG)
        assertThat(profiles.getProfile()!!.dayPreferences).isEqualTo(SessionDayPreferences())
    }

    @Test
    fun `re-evaluates when the day preference changed before acceptance`(): Unit = runBlocking {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        plans.saveWeek(replanPlan())
        val evaluated = evaluate(
            explicit = true,
            intent = ReplanIntent(
                dayPreferences = SessionDayPreferences(longRunDay = DayOfWeek.FRIDAY),
            ),
        ) as EvaluateReplanResult.Suggestion

        // The user changed the profile preference between evaluation and accept.
        profiles.saveProfile(
            replanProfile().copy(
                dayPreferences = SessionDayPreferences(longRunDay = DayOfWeek.MONDAY),
            ),
        )
        val outcome = apply(
            ApplyReplanRequest(
                suggestion = evaluated.suggestion,
                candidate = evaluated.candidate,
                today = REPLAN_TODAY,
                explicit = true,
            ),
        )

        assertThat(outcome).isInstanceOf(ApplyReplanResult.Stale::class.java)
        assertThat(plans.getWeekRecord(REPLAN_WEEK_START)!!.version).isEqualTo(1)
        assertThat(database.weeklyPlanRevisionDao().getAll()).isEmpty()
    }

    @Test
    fun `a deleted week is reported as unavailable without writing`(): Unit = runBlocking {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        plans.saveWeek(replanPlan())
        val evaluated = evaluate(explicit = true) as EvaluateReplanResult.Suggestion
        plans.deleteWeek(REPLAN_WEEK_START)

        val outcome = apply(
            ApplyReplanRequest(
                suggestion = evaluated.suggestion,
                candidate = evaluated.candidate,
                today = REPLAN_TODAY,
                explicit = true,
            ),
        )

        assertThat(outcome).isInstanceOf(ApplyReplanResult.Stale::class.java)
        assertThat((outcome as ApplyReplanResult.Stale).reevaluated)
            .isInstanceOf(EvaluateReplanResult.Unavailable::class.java)
        assertThat(database.weeklyPlanRevisionDao().getAll()).isEmpty()
    }

    @Test
    fun `routes an engine upgrade suggestion to the versioned upgrade`(): Unit = runBlocking {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        val friday = REPLAN_WEEK_START.plusDays(4)
        val stored = replanPlan(
            sessions = listOf(
                easySession(REPLAN_WEEK_START, durationMin = 40),
                easySession(REPLAN_WEEK_START.plusDays(1), durationMin = 35),
                easySession(REPLAN_TODAY, durationMin = 40),
                easySession(friday, durationMin = 30),
            ),
        ).copy(engineVersion = "weekly-plan-v6")
        plans.saveWeek(stored)
        val candidate = stored.copy(
            sessions = stored.sessions.map {
                if (it.date == friday) qualitySession(friday) else it
            },
            qualityCount = 1,
            engineVersion = WeeklyPlanGenerator.ENGINE_VERSION,
        )
        val input = contexts.build(explicit = true)!!.input
        val suggestion = ReplanSuggestion(
            weekStart = REPLAN_WEEK_START,
            trigger = ReplanTrigger.ENGINE_UPGRADE,
            causes = listOf(ReplanCause.ENGINE_UPGRADE),
            missedTrainableCount = 0,
            expectedVersion = 1,
            expectedInputsHash = PlanReplanner.inputsHash(input),
            expectedAvailabilityHash = null,
            availabilityHash = PlanReplanner.availabilityHash(replanProfile().weeklyAvailability),
            expectedFingerprintVersion = PlanningFingerprints.VERSION,
            expectedFingerprint = PlanningFingerprints.of(replanProfile()).hash,
            profileSnapshot = PlanningFingerprints.of(replanProfile()).snapshot,
            expectedTemporalContextHash = PlanningFingerprints.temporalContextHash(replanProfile()),
            rationale = "Nova versão do plano disponível.",
            ruleIds = listOf("R-PLAN-03"),
            evidenceIds = listOf("EV-PFITZINGER-2008"),
            confidence = DataConfidence.MEDIUM,
        )

        val outcome = apply(
            ApplyReplanRequest(
                suggestion = suggestion,
                candidate = candidate,
                today = REPLAN_TODAY,
                explicit = true,
            ),
        )

        assertThat(outcome).isInstanceOf(ApplyReplanResult.Applied::class.java)
        assertThat((outcome as ApplyReplanResult.Applied).version).isEqualTo(2)
        val record = plans.getWeekRecord(REPLAN_WEEK_START)!!
        assertThat(record.generatorVersion).isEqualTo(WeeklyPlanGenerator.ENGINE_VERSION)
        assertThat(record.plan.engineVersion).isEqualTo(WeeklyPlanGenerator.ENGINE_VERSION)
        assertThat(record.plan.sessions.first { it.date == friday }.type)
            .isEqualTo(WorkoutType.QUALITY)
        assertThat(plans.getLatestRevision(REPLAN_WEEK_START)!!.trigger)
            .isEqualTo(PlanUpgrade.ENGINE_UPGRADE_TRIGGER)
    }

    @Test
    fun `accepting a temporary availability revision does not persist the override`(): Unit = runBlocking {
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
        val evaluated = evaluate(
            explicit = true,
            intent = ReplanIntent(temporaryAvailability = listOf(TemporaryAvailability(friday, 20))),
        ) as EvaluateReplanResult.Suggestion

        val outcome = apply(
            ApplyReplanRequest(
                suggestion = evaluated.suggestion,
                candidate = evaluated.candidate,
                today = REPLAN_TODAY,
                explicit = true,
            ),
        )

        assertThat(outcome).isInstanceOf(ApplyReplanResult.Applied::class.java)
        val record = plans.getWeekRecord(REPLAN_WEEK_START)!!
        assertThat(record.availabilityHash).isEqualTo(baseline)
        assertThat(plans.getWeek(REPLAN_WEEK_START)!!.sessions.first { it.date == friday }.durationMin)
            .isLessThanOrEqualTo(20)
        assertThat(profiles.getProfile()!!.weeklyAvailability.minutesOn(DayOfWeek.FRIDAY))
            .isEqualTo(40)
    }

    @Test
    fun `a temporary availability that is no longer valid re-evaluates instead of applying`(): Unit = runBlocking {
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
        plans.captureAvailabilityBaseline(
            REPLAN_WEEK_START,
            PlanReplanner.availabilityHash(profile.weeklyAvailability),
        )
        val evaluated = evaluate(
            explicit = true,
            intent = ReplanIntent(
                temporaryAvailability = listOf(
                    TemporaryAvailability(REPLAN_WEEK_START.plusDays(4), 20),
                ),
            ),
        ) as EvaluateReplanResult.Suggestion
        profiles.saveProfile(replanProfile(fridayMinutes = 15))

        val outcome = apply(
            ApplyReplanRequest(
                suggestion = evaluated.suggestion,
                candidate = evaluated.candidate,
                today = REPLAN_TODAY,
                explicit = true,
            ),
        )

        assertThat(outcome).isInstanceOf(ApplyReplanResult.Stale::class.java)
        val fresh = (outcome as ApplyReplanResult.Stale).reevaluated
        assertThat(fresh).isInstanceOf(EvaluateReplanResult.NoChange::class.java)
        assertThat((fresh as EvaluateReplanResult.NoChange).reason).contains("diminuir")
        assertThat(plans.getWeekRecord(REPLAN_WEEK_START)!!.version).isEqualTo(1)
        assertThat(database.weeklyPlanRevisionDao().getAll()).isEmpty()
    }

    @Test
    fun `applies an anticipation to today and recomputes the day prescription`(): Unit = runBlocking {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        val saturday = REPLAN_WEEK_START.plusDays(5)
        val plan = replanPlan(
            sessions = listOf(
                easySession(REPLAN_WEEK_START, durationMin = 40),
                easySession(REPLAN_WEEK_START.plusDays(1), durationMin = 35),
                qualitySession(saturday, durationMin = 30),
            ),
        )
        plans.saveWeek(plan)
        val before = prescriptionFor(plan)
        assertThat(before.plannedSessionId).isNull()

        val evaluated = evaluate(
            explicit = true,
            intent = ReplanIntent(
                sessionMove = SessionMove(fromDate = saturday, toDate = REPLAN_TODAY),
            ),
        ) as EvaluateReplanResult.Suggestion
        val outcome = apply(
            ApplyReplanRequest(
                suggestion = evaluated.suggestion,
                candidate = evaluated.candidate,
                today = REPLAN_TODAY,
                explicit = true,
            ),
        )

        assertThat(outcome).isInstanceOf(ApplyReplanResult.Applied::class.java)
        val afterPlan = plans.getWeek(REPLAN_WEEK_START)!!
        assertThat(afterPlan.sessions.first { it.date == REPLAN_TODAY }.durationMin).isEqualTo(30)
        assertThat(afterPlan.sessions.any { it.date == saturday }).isFalse()
        assertThat(plans.getLatestRevision(REPLAN_WEEK_START)?.trigger)
            .isEqualTo(TrainingPlanRepository.ANTICIPATION_TRIGGER)

        val after = prescriptionFor(afterPlan)
        assertThat(after.isRest).isFalse()
        assertThat(after.plannedSessionId).isNotNull()
        assertThat(prescriptions.getVersions(REPLAN_TODAY)).hasSize(2)
        assertThat(prescriptions.getLatest(REPLAN_TODAY)?.isRest).isFalse()
    }

    private suspend fun prescriptionFor(plan: WeeklyPlan) = getPrescription(
        TodayPrescriptionRequest(
            date = REPLAN_TODAY,
            profile = replanProfile(),
            readiness = readinessResult(replanCheckIn(), metrics.getAll(), REPLAN_TODAY),
            load = buildLoadSnapshot(
                activities = activities.listActivitySummaries(),
                profile = replanProfile(),
                today = REPLAN_TODAY,
                sourceStatus = ActivitySourceStatus(
                    lastImportedAt = activities.lastImportedAt(),
                    checkedAt = clock.instant(),
                ),
            ),
            plan = plan,
        ),
    )
}
