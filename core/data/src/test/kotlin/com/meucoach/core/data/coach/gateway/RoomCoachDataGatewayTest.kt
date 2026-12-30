package com.meucoach.core.data.coach.gateway

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.db.entity.ActivityAlternateEntity
import com.meucoach.core.data.db.entity.ActivityEntity
import com.meucoach.core.data.db.entity.ChatTurnEntity
import com.meucoach.core.data.db.entity.DailyCheckInEntity
import com.meucoach.core.data.db.entity.DailyMetricsEntity
import com.meucoach.core.data.db.entity.ImportJobEntity
import com.meucoach.core.data.db.entity.ImportJobStatus
import com.meucoach.core.data.db.entity.LapEntity
import com.meucoach.core.data.db.entity.SampleBlobEntity
import com.meucoach.core.data.db.entity.SessionExecutionEntity
import com.meucoach.core.data.db.entity.WeatherSnapshotEntity
import com.meucoach.core.data.db.entity.WeeklyPlanRevisionEntity
import com.meucoach.core.data.prescription.PlanJson
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.DailyPrescriptionRepository
import com.meucoach.core.data.repository.NewRaceEvent
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.RaceEventOutcome
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.data.samples.SampleBlobCodec
import com.meucoach.core.domain.coach.gateway.ActivityQuery
import com.meucoach.core.domain.coach.gateway.ActivitySeriesQuery
import com.meucoach.core.domain.coach.gateway.AppStateInput
import com.meucoach.core.domain.coach.gateway.AppStateQuery
import com.meucoach.core.domain.coach.gateway.CalculateKind
import com.meucoach.core.domain.coach.gateway.CalculateQuery
import com.meucoach.core.domain.coach.gateway.ChatHistoryQuery
import com.meucoach.core.domain.coach.gateway.CoachLocalSnapshot
import com.meucoach.core.domain.coach.gateway.CoachModelSnapshot
import com.meucoach.core.domain.coach.gateway.HealthQuery
import com.meucoach.core.domain.coach.gateway.HealthSyncSnapshot
import com.meucoach.core.domain.coach.gateway.KnowledgeQuery
import com.meucoach.core.domain.coach.gateway.PlanQuery
import com.meucoach.core.domain.coach.gateway.ProgressQuery
import com.meucoach.core.domain.coach.gateway.RacesQuery
import com.meucoach.core.domain.coach.gateway.SearchActivitiesQuery
import com.meucoach.core.domain.coach.gateway.SeriesBucket
import com.meucoach.core.domain.coach.gateway.TrainingHistoryQuery
import com.meucoach.core.domain.coach.gateway.TrainingStateQuery
import com.meucoach.core.domain.coach.gateway.WeatherQuery
import com.meucoach.core.domain.prescription.BlockKind
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.HeartRateTarget
import com.meucoach.core.domain.prescription.PaceTarget
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.SessionClosureReason
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.StartToRunState
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutBlock
import com.meucoach.core.domain.prescription.WorkoutStructure
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySample
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DailyMetricsSource
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.ExecutionSource
import com.meucoach.core.model.Experience
import com.meucoach.core.model.GoalType
import com.meucoach.core.model.HeatLevel
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Pace
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.RaceStatus
import com.meucoach.core.model.Sex
import com.meucoach.core.model.Sport
import com.meucoach.core.model.TrainingGoal
import com.meucoach.core.model.TrainingStage
import com.meucoach.core.model.WeeklyAvailability
import com.meucoach.core.model.weatherLocationKey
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
class RoomCoachDataGatewayTest {
    private lateinit var database: MeuCoachDatabase
    private lateinit var gateway: RoomCoachDataGateway
    private val clock = Clock.fixed(Instant.parse("2026-12-23T15:00:00Z"), ZoneOffset.UTC)
    private val today = LocalDate.of(2026, 12, 23)
    private val currentMonday = LocalDate.of(2026, 12, 21)

    @Before
    fun setUp(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room.inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java).allowMainThreadQueries().build()
        gateway = RoomCoachDataGateway(
            database = database,
            clock = clock,
            startToRunProvider = {
                StartToRunState(stage = TrainingStage.START_TO_RUN, week = 3)
            },
        )
        ProfileRepository(database, clock).saveProfile(profile())
        seedHealth()
        seedActivities()
        seedActivityDetails()
        seedImportJobsAndChat()
        seedCurrentWeek()
        seedPreviousWeek()
        seedExecutionsAndRevision()
        seedRaces()
        seedWeather()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `get_profile returns registered fields without denylist`(): Unit = runBlocking {
        val result = gateway.getProfile()
        val dto = result.data

        assertThat(dto).isNotNull
        assertThat(dto?.name).isEqualTo("Atleta Teste")
        assertThat(dto?.city).isEqualTo("Natal")
        assertThat(dto?.timezone).isEqualTo("America/Sao_Paulo")
        assertThat(dto?.weightKg).isEqualTo(70.5)
        assertThat(dto?.heightCm).isEqualTo(175.0)
        assertThat(dto?.hasAvatar).isTrue()
        assertThat(dto?.vdot).isEqualTo(32.5)
        assertThat(dto?.vdotSource).isEqualTo("PERFORMANCE")
        assertThat(dto?.thresholdPaceSecPerKm).isEqualTo(330)
        assertThat(dto?.goalType).isEqualTo("FIVE_K")
        assertThat(dto?.recentRunningProblem).isNull()
        assertThat(dto?.startToRunStage).isEqualTo("START_TO_RUN")
        assertThat(dto?.startToRunWeek).isEqualTo(3)
        assertThat(dto?.weeklyAvailability?.get("MONDAY")).isEqualTo(40)
        assertThat(result.meta.available).isTrue()
    }

    @Test
    fun `get_profile without start provider keeps stage null`(): Unit = runBlocking {
        val bare = RoomCoachDataGateway(database, clock)
        assertThat(bare.getProfile().data?.startToRunStage).isNull()
        assertThat(bare.getProfile().data?.startToRunWeek).isNull()
    }

    @Test
    fun `get_health merges metrics and check-in with nulls and pagination`(): Unit = runBlocking {
        val firstPage = gateway.getHealth(
            HealthQuery(from = "2026-12-19", to = "2026-12-22", limit = 2),
        )
        // Newest first: recent check-ins must be reachable on the first page.
        assertThat(firstPage.data.map { it.date }).containsExactly("2026-12-22", "2026-12-21")
        assertThat(firstPage.meta.truncated).isTrue()
        assertThat(firstPage.meta.nextCursor).isEqualTo("2")
        // 22nd: full data.
        val day22 = firstPage.data[0]
        assertThat(day22.sleepDurationMin).isEqualTo(432)
        assertThat(day22.restingHeartRate).isEqualTo(54.0)
        assertThat(day22.checkIn?.painLevel0to10).isEqualTo(7)
        assertThat(day22.checkIn?.heatLevel).isEqualTo("HOT")
        assertThat(day22.checkIn?.hooperSum).isEqualTo(9)
        // 21st: all-null metrics row stays null; check-in focal fields null.
        val day21 = firstPage.data[1]
        assertThat(day21.sleepDurationMin).isNull()
        assertThat(day21.restingHeartRate).isNull()
        assertThat(day21.hrvRmssdMs).isNull()
        assertThat(day21.checkIn?.gaitAltered).isNull()

        val secondPage = gateway.getHealth(
            HealthQuery(from = "2026-12-19", to = "2026-12-22", limit = 2, cursor = "2"),
        )
        assertThat(secondPage.data.map { it.date }).containsExactly("2026-12-20", "2026-12-19")
        assertThat(secondPage.meta.truncated).isFalse()
        // 20th: metrics only, no check-in.
        assertThat(secondPage.data[0].sleepDurationMin).isEqualTo(400)
        assertThat(secondPage.data[0].checkIn).isNull()
        // 19th: check-in only, every metric null (never 0).
        assertThat(secondPage.data[1].sleepDurationMin).isNull()
        assertThat(secondPage.data[1].checkIn).isNotNull
        assertThat(secondPage.data[1].checkIn?.painLevel0to10).isNull()

        val latest = gateway.getHealth(HealthQuery(limit = 2))
        assertThat(latest.data.map { it.date }).containsExactly("2026-12-22", "2026-12-21")
        assertThat(latest.meta.truncated).isTrue()
    }

    @Test
    fun `get_training_state computes readiness and load from pure calculators`(): Unit = runBlocking {
        // Readiness floors (Saúde Fatia 2): >=3 RHR days in the last week and
        // >=3 in the prior baseline window [today-37, today-7] (2026-11-16..12-16).
        val metricsDao = database.dailyMetricsDao()
        listOf("2026-12-14", "2026-12-15", "2026-12-16", "2026-12-19").forEach { date ->
            metricsDao.upsert(
                DailyMetricsEntity(date, null, 55.0, null, null, DailyMetricsSource.HEALTH_CONNECT, 1L, 1L),
            )
        }
        val result = gateway.getTrainingState(TrainingStateQuery(date = "2026-12-23"))
        val dto = result.data

        assertThat(dto).isNotNull
        assertThat(dto?.date).isEqualTo("2026-12-23")
        assertThat(dto?.timezone).isEqualTo("America/Sao_Paulo")
        assertThat(dto?.hasCheckIn).isFalse()
        assertThat(dto?.readinessComponents).containsKey("RESTING_HEART_RATE")
        assertThat(dto?.readinessScore).isNotNull
        assertThat(dto?.loadDataState).isIn("INSUFFICIENT", "STALE", "KNOWN")
        assertThat(dto?.loadCoverageDaysWithLoad).isGreaterThanOrEqualTo(2)
        assertThat(dto?.hrZones).isNotNull
        assertThat(dto?.hrZones?.size).isEqualTo(5)
        assertThat(dto?.paceZones).isNotNull
        assertThat(dto?.ruleIds).contains("R-READY-01")
    }

    @Test
    fun `get_training_state without any data keeps numbers null`(): Unit = runBlocking {
        val dto = gateway.getTrainingState(TrainingStateQuery(date = "2026-01-05")).data
        assertThat(dto?.readinessScore).isNull()
        assertThat(dto?.loadCtl).isNull()
        assertThat(dto?.acwr).isNull()
    }

    @Test
    fun `get_plan returns sessions targets structure and today prescription`(): Unit = runBlocking {
        val result = gateway.getPlan(PlanQuery(weekStart = "2026-12-21", date = "2026-12-23"))
        val plan = result.data.plan

        assertThat(plan).isNotNull
        assertThat(plan?.weekStart).isEqualTo("2026-12-21")
        assertThat(plan?.version).isEqualTo(1)
        assertThat(plan?.sessions?.map { it.date }).containsExactly(
            "2026-12-21",
            "2026-12-22",
            "2026-12-23",
        )
        val monday = plan?.sessions?.first()
        assertThat(monday?.status).isEqualTo("DONE")
        assertThat(monday?.completionEvidence).isEqualTo("ACTIVITY")
        assertThat(monday?.activityId).isEqualTo("act-road")
        val tuesday = plan?.sessions?.get(1)
        assertThat(tuesday?.targets?.paceFastSecPerKm).isEqualTo(315)
        assertThat(tuesday?.structure?.totalMin).isEqualTo(45)
        assertThat(tuesday?.structure?.blocks?.first()?.kind).isEqualTo("WORK")

        val prescription = result.data.prescription
        assertThat(prescription).isNotNull
        assertThat(prescription?.prescribedType).isEqualTo("EASY")
        assertThat(prescription?.engineVersion).isEqualTo("daily-prescription-v15")
        assertThat(prescription?.ruleIds).contains("R-PRESC-01")
    }

    @Test
    fun `get_plan for unknown week keeps prescription lookup empty`(): Unit = runBlocking {
        val result = gateway.getPlan(PlanQuery(weekStart = "2026-11-02", date = "2026-11-03"))
        assertThat(result.data.plan).isNull()
        assertThat(result.data.prescription).isNull()
        assertThat(result.meta.available).isFalse()
    }

    @Test
    fun `get_training_history returns executions and revision diffs without snapshots`(): Unit = runBlocking {
        val result = gateway.getTrainingHistory(
            TrainingHistoryQuery(from = "2026-12-20", to = "2026-12-23", limit = 20),
        )

        assertThat(result.data.executions.map { it.id }).contains("exec-road", "exec-manual")
        val trashed = result.data.executions.firstOrNull { it.id == "exec-trash" }
        assertThat(trashed?.activityId).isNull()
        val manual = result.data.executions.first { it.id == "exec-manual" }
        assertThat(manual.date).isEqualTo("2026-12-22")
        assertThat(manual.rpe).isEqualTo(6)
        assertThat(manual.distanceM).isNull()

        assertThat(result.data.revisions).hasSize(1)
        val revision = result.data.revisions.first()
        assertThat(revision.fromVersion).isEqualTo(1)
        assertThat(revision.toVersion).isEqualTo(2)
        assertThat(revision.reason).isEqualTo("Menos tempo hoje")
        assertThat(revision.replacedSessions.map { it.date }).containsExactly("2026-12-22")
        assertThat(revision.toString()).doesNotContain("SECRET")
    }

    @Test
    fun `get_races filters status predicts and keeps custom distance`(): Unit = runBlocking {
        val planned = gateway.getRaces(RacesQuery(status = RaceStatus.PLANNED, limit = 20))
        assertThat(planned.data).hasSize(1)
        assertThat(planned.data[0].distanceMeters).isEqualTo(5000.0)
        assertThat(planned.data[0].predictedTimeSec).isNotNull
        assertThat(planned.data[0].targetPaceSecPerKm).isEqualTo(330)

        val completed = gateway.getRaces(RacesQuery(status = RaceStatus.COMPLETED, limit = 20))
        assertThat(completed.data).hasSize(1)
        assertThat(completed.data[0].distanceMeters).isEqualTo(7000.0)
        assertThat(completed.data[0].distanceLabel).isEqualTo("7 km")
        assertThat(completed.data[0].distanceClass).isEqualTo("TEN_K")
    }

    @Test
    fun `get_races pagination truncates`(): Unit = runBlocking {
        val page = gateway.getRaces(RacesQuery(limit = 1))
        assertThat(page.data).hasSize(1)
        assertThat(page.meta.truncated).isTrue()
        assertThat(page.meta.nextCursor).isEqualTo("1")
    }

    @Test
    fun `get_progress uses profile timezone week boundaries`(): Unit = runBlocking {
        val result = gateway.getProgress(ProgressQuery(weeks = 2))
        assertThat(result.data.weeks.map { it.weekStart }).containsExactly("2026-12-07", "2026-12-14")
        assertThat(result.meta.count).isEqualTo(2)
        val treadmillWeek = result.data.weeks.first { it.weekStart == "2026-12-14" }
        // act-tread starts 2026-12-21T01:00Z = 2026-12-20 22:00 local (America/Sao_Paulo).
        assertThat(treadmillWeek.volume?.executedMin).isEqualTo(45)
        assertThat(treadmillWeek.adherence?.planned).isEqualTo(2)
        assertThat(result.data.summary.availableWeeks).isEqualTo(1)
        assertThat(result.data.summary.easyPercent28d).isNull()
    }

    @Test
    fun `get_progress planned volume uses the same eligible sessions as adherence`(): Unit = runBlocking {
        val raceDay = LocalDate.of(2026, 12, 9)
        // Fixture: prova de uma semana histórica anterior ao dia do relógio.
        val races = RaceEventRepository(database, clock, todayProvider = { LocalDate.of(2026, 12, 9) })
        val plannedRace = requireNotNull(races.getPlanned())
        assertThat(races.update(plannedRace.id, NewRaceEvent(RaceDistance.FIVE_K, raceDay)))
            .isInstanceOf(RaceEventOutcome.Saved::class.java)
        TrainingPlanRepository(database, clock).saveWeek(
            weekPlan(
                weekStart = LocalDate.of(2026, 12, 7),
                plannedSession(LocalDate.of(2026, 12, 7), durationMin = 30),
                plannedSession(
                    LocalDate.of(2026, 12, 8),
                    durationMin = 20,
                    status = SessionStatus.CLOSED,
                    closureReason = SessionClosureReason.ILLNESS_OR_INJURY,
                ),
                plannedSession(raceDay, durationMin = 40),
            ),
        )

        val result = gateway.getProgress(ProgressQuery(weeks = 2))
        val week = result.data.weeks.first { it.weekStart == "2026-12-07" }

        assertThat(week.adherence?.planned).isEqualTo(1)
        assertThat(week.volume?.plannedMin).isEqualTo(30)
    }

    @Test
    fun `get_progress has no plan when every session is excluded`(): Unit = runBlocking {
        val raceDay = LocalDate.of(2026, 12, 9)
        // Fixture: prova de uma semana histórica anterior ao dia do relógio.
        val races = RaceEventRepository(database, clock, todayProvider = { LocalDate.of(2026, 12, 9) })
        val plannedRace = requireNotNull(races.getPlanned())
        assertThat(races.update(plannedRace.id, NewRaceEvent(RaceDistance.FIVE_K, raceDay)))
            .isInstanceOf(RaceEventOutcome.Saved::class.java)
        TrainingPlanRepository(database, clock).saveWeek(
            weekPlan(
                weekStart = LocalDate.of(2026, 12, 7),
                plannedSession(raceDay, durationMin = 45),
            ),
        )

        val result = gateway.getProgress(ProgressQuery(weeks = 2))
        val week = result.data.weeks.first { it.weekStart == "2026-12-07" }

        assertThat(week.adherence).isNull()
        assertThat(week.volume?.plannedMin).isNull()
    }

    @Test
    fun `get_weather returns cache without location key`(): Unit = runBlocking {
        val result = gateway.getWeather(WeatherQuery(from = "2027-01-22", to = "2027-01-22", limit = 20))
        assertThat(result.data).hasSize(2)
        val first = result.data.first()
        assertThat(first.validAt).isEqualTo("2027-01-22T11:00-03:00")
        assertThat(first.temperatureC).isEqualTo(29.0)
        assertThat(first.heat).isEqualTo("HOT")
        assertThat(result.data[1].humidityPct).isNull()
        assertThat(first.toString()).doesNotContain("-5.80")
    }

    @Test
    fun `get_knowledge and calculate delegate to pure domain`(): Unit = runBlocking {
        val knowledge = gateway.getKnowledge(KnowledgeQuery(topic = "acwr"))
        assertThat(knowledge.data.matches.map { it.id }).contains("R-LOAD-03")

        val calc = gateway.calculate(
            CalculateQuery(CalculateKind.PACE_FROM_TIME_DISTANCE, timeSec = 1500, distanceM = 5000.0),
        )
        assertThat(calc.data.pace).isEqualTo("5:00")
    }

    @Test
    fun `search_activities excludes trash filters by sport modality and profile-zone date`(): Unit = runBlocking {
        val all = gateway.searchActivities(SearchActivitiesQuery(limit = 20))
        assertThat(all.data.map { it.id }).containsExactly("act-road", "act-tread", "act-walk", "act-old")
        val road = all.data.first()
        assertThat(road.date).isEqualTo("2026-12-21")
        assertThat(road.timezone).isEqualTo("America/Sao_Paulo")
        assertThat(road.sport).isEqualTo("RUNNING")
        assertThat(road.modality).isEqualTo("OUTDOOR")
        assertThat(road.sourceKind).isEqualTo("FILE")
        assertThat(road.averagePaceSecPerKm).isEqualTo(360)
        assertThat(road.toString()).doesNotContain("serial-act-road", "sha-act-road", "Relogio Teste", "/files/")
        assertThat(road.toString()).doesNotContain("-5.8", "-35.2")

        val treadmill = gateway.searchActivities(SearchActivitiesQuery(sport = Sport.TREADMILL, limit = 20))
        assertThat(treadmill.data.map { it.id }).containsExactly("act-tread")
        val outdoor = gateway.searchActivities(
            SearchActivitiesQuery(modality = ActivityModality.OUTDOOR, limit = 20),
        )
        assertThat(outdoor.data.map { it.id }).containsExactly("act-road", "act-walk", "act-old")

        // act-tread starts 2026-12-21T01:00Z = 2026-12-20 22:00 in the profile zone.
        val localDay = gateway.searchActivities(
            SearchActivitiesQuery(from = "2026-12-20", to = "2026-12-20", limit = 20),
        )
        assertThat(localDay.data.map { it.id }).containsExactly("act-tread")
    }

    @Test
    fun `search_activities paginates with truncated and next cursor`(): Unit = runBlocking {
        val first = gateway.searchActivities(SearchActivitiesQuery(limit = 2))
        assertThat(first.data.map { it.id }).containsExactly("act-road", "act-tread")
        assertThat(first.meta.truncated).isTrue()
        assertThat(first.meta.nextCursor).isEqualTo("2")
        val second = gateway.searchActivities(SearchActivitiesQuery(limit = 2, cursor = "2"))
        assertThat(second.data.map { it.id }).containsExactly("act-walk", "act-old")
        assertThat(second.meta.truncated).isFalse()
        assertThat(second.meta.nextCursor).isNull()
    }

    @Test
    fun `get_activity returns laps splits halves insights alternates and previous without secrets`(): Unit =
        runBlocking {
            val result = gateway.getActivity(ActivityQuery("act-road"))
            val dto = result.data
            assertThat(dto).isNotNull
            assertThat(result.meta.available).isTrue()
            assertThat(dto?.summary?.id).isEqualTo("act-road")
            assertThat(dto?.summary?.sourceKind).isEqualTo("FILE")
            assertThat(dto?.summary?.averagePaceSecPerKm).isEqualTo(360)
            assertThat(dto?.summary?.bestPaceSecPerKm).isEqualTo(360)
            assertThat(dto?.summary?.inclinePercent).isNull()
            assertThat(dto?.laps).hasSize(5)
            assertThat(dto?.laps?.first()?.averageHeartRate).isEqualTo(140)
            assertThat(dto?.laps?.first()?.averagePaceSecPerKm).isEqualTo(360)
            assertThat(dto?.splits).hasSize(5)
            assertThat(dto?.splits?.first()?.paceSecPerKm).isEqualTo(360)
            assertThat(dto?.splits?.first()?.source).isEqualTo("LAP")
            assertThat(dto?.halves).isNotNull
            assertThat(dto?.insights?.map { it.ruleId }).contains("R-ACT-01")
            assertThat(dto?.insights?.first()?.evidenceIds).isNotEmpty
            assertThat(dto?.alternates).hasSize(1)
            assertThat(dto?.alternates?.first()?.sourceKind).isEqualTo("FILE")
            assertThat(dto?.alternates?.first()?.sampleCount).isEqualTo(31)
            assertThat(dto?.hasSamples).isTrue()
            assertThat(dto?.sampleCount).isEqualTo(31)
            assertThat(dto?.previousActivity?.id).isEqualTo("act-tread")
            val text = dto.toString()
            assertThat(text).doesNotContain(
                "serial-act-road",
                "sha-act-road",
                "Relogio Teste",
                "/files/act-road.fit",
                "serial-alt-secret",
                "sha-alt-secret",
                "/secret/alt.tcx",
                "-5.8",
                "-35.2",
            )
        }

    @Test
    fun `activities without distance expose null distance and missing fact instead of zero`(): Unit = runBlocking {
        val noDistance = activity(
            id = "act-no-distance",
            sport = Sport.RUNNING,
            subSport = "street",
            start = Instant.parse("2026-12-22T13:00:00Z"),
            durationSec = 1800,
            distanceM = 0.0,
            avgPace = null,
            avgHr = 150,
            modality = ActivityModality.UNKNOWN,
            hasDistance = false,
        )
        database.activityDao().insert(noDistance)
        database.lapDao().insertAll(
            listOf(
                LapEntity(
                    activityId = "act-no-distance",
                    lapIndex = 0,
                    startTimeUtc = Instant.parse("2026-12-22T13:00:00Z").toEpochMilli(),
                    durationSec = 900,
                    distanceM = 0.0,
                    averageHeartRate = 150,
                    maxHeartRate = 160,
                    averagePaceSecPerKm = null,
                    averageCadenceSpm = null,
                    averagePowerW = null,
                    elevationGainM = null,
                    hasDistance = false,
                ),
            ),
        )

        val search = gateway.searchActivities(SearchActivitiesQuery(limit = 20))
        assertThat(search.data.first { it.id == "act-no-distance" }.distanceM).isNull()
        val dto = gateway.getActivity(ActivityQuery("act-no-distance")).data
        assertThat(dto).isNotNull
        assertThat(dto?.summary?.distanceM).isNull()
        assertThat(dto?.missingFacts).contains("DISTANCE")
        assertThat(dto?.laps?.single()?.distanceM).isNull()
    }

    @Test
    fun `get_activity excludes trashed and unknown ids`(): Unit = runBlocking {
        val trashed = gateway.getActivity(ActivityQuery("act-trash"))
        assertThat(trashed.data).isNull()
        assertThat(trashed.meta.available).isFalse()
        assertThat(trashed.meta.count).isEqualTo(0)
        val unknown = gateway.getActivity(ActivityQuery("act-inexistente"))
        assertThat(unknown.data).isNull()
        assertThat(unknown.meta.available).isFalse()
    }

    @Test
    fun `get_activity linked to the fulfilled plan carries the adherence grade`(): Unit = runBlocking {
        seedGradedActivity()

        val grade = gateway.getActivity(ActivityQuery("act-grade")).data?.workoutGrade

        assertThat(grade).isNotNull
        assertThat(grade?.stars).isEqualTo(5)
        assertThat(grade?.notGradedReason).isNull()
        assertThat(grade?.ruleId).isEqualTo("R-FEEDBACK-02")
        assertThat(grade?.confidence).isEqualTo("HIGH")
        assertThat(grade?.reasons).containsExactly(
            "VOLUME_WITHIN_PLAN",
            "TARGET_INTENSITY_WITHIN",
            "PERCEIVED_EFFORT_WITHIN",
        )
    }

    @Test
    fun `get_activity free run carries no grade with the honest reason`(): Unit = runBlocking {
        val grade = gateway.getActivity(ActivityQuery("act-walk")).data?.workoutGrade

        assertThat(grade).isNotNull
        assertThat(grade?.stars).isNull()
        assertThat(grade?.notGradedReason).isEqualTo("FREE_RUN_NO_TARGET")
        assertThat(grade?.ruleId).isEqualTo("R-FEEDBACK-02")
        assertThat(grade?.reasons).containsExactly("NOT_GRADED_FREE_RUN")
    }

    @Test
    fun `get_activity grade never reads the recorded user RPE or note`(): Unit = runBlocking {
        seedGradedActivity()
        val activities = ActivityRepository(database, clock = clock)

        assertThat(activities.updateUserFeedback("act-grade", rpe = 9, note = "nota secreta xyz")).isTrue()
        val first = gateway.getActivity(ActivityQuery("act-grade")).data
        assertThat(first?.workoutGrade?.stars).isEqualTo(5)
        assertThat(first.toString()).doesNotContain("nota secreta xyz", "userRpe", "userNote")

        assertThat(activities.updateUserFeedback("act-grade", rpe = 2, note = "outra nota abc")).isTrue()
        val second = gateway.getActivity(ActivityQuery("act-grade")).data
        assertThat(second?.workoutGrade).isEqualTo(first?.workoutGrade)
        assertThat(second.toString()).doesNotContain("outra nota abc")
    }

    @Test
    fun `get_activity_series aggregates per km with cadence and no coordinates`(): Unit = runBlocking {
        val result = gateway.getActivitySeries(
            ActivitySeriesQuery(activityId = "act-road", bucket = SeriesBucket.KM, limit = 20),
        )
        assertThat(result.data).hasSize(5)
        val first = result.data!!.first()
        assertThat(first.index).isEqualTo(1)
        assertThat(first.paceSecPerKm).isEqualTo(360)
        assertThat(first.averageHeartRate).isEqualTo(140)
        assertThat(first.averageCadenceSpm).isEqualTo(170)
        assertThat(first.elevationGainM).isEqualTo(2.0)
        assertThat(first.sampleCount).isGreaterThan(0)
        assertThat(result.data.toString()).doesNotContain("-5.8", "-35.2")

        val paged = gateway.getActivitySeries(
            ActivitySeriesQuery(activityId = "act-road", bucket = SeriesBucket.KM, limit = 2),
        )
        assertThat(paged.data).hasSize(2)
        assertThat(paged.meta.truncated).isTrue()
        assertThat(paged.meta.nextCursor).isEqualTo("2")
    }

    @Test
    fun `get_activity_series aggregates five minutes with explicit null metrics`(): Unit = runBlocking {
        val road = gateway.getActivitySeries(
            ActivitySeriesQuery(activityId = "act-road", bucket = SeriesBucket.FIVE_MINUTES, limit = 20),
        )
        assertThat(road.data).isNotNull
        val first = road.data!!.first()
        assertThat(first.index).isEqualTo(1)
        assertThat(first.startOffsetSec).isEqualTo(0)
        assertThat(first.averageHeartRate).isNull()
        assertThat(first.averageCadenceSpm).isEqualTo(170)
        assertThat(first.paceSecPerKm).isEqualTo(360)

        val old = gateway.getActivitySeries(
            ActivitySeriesQuery(activityId = "act-old", bucket = SeriesBucket.FIVE_MINUTES, limit = 20),
        )
        assertThat(old.data!!.first().averageHeartRate).isEqualTo(150)
        assertThat(old.data!!.first().paceSecPerKm).isEqualTo(300)
    }

    @Test
    fun `get_activity_series excludes trashed and handles activity without samples`(): Unit = runBlocking {
        val trashed = gateway.getActivitySeries(ActivitySeriesQuery(activityId = "act-trash"))
        assertThat(trashed.data).isNull()
        assertThat(trashed.meta.available).isFalse()

        val treadmill = gateway.getActivitySeries(ActivitySeriesQuery(activityId = "act-tread", limit = 20))
        assertThat(treadmill.data).isEmpty()
        assertThat(treadmill.meta.available).isTrue()
        assertThat(treadmill.meta.count).isEqualTo(0)
    }

    @Test
    fun `get_chat_history searches text filters by profile-zone date and paginates`(): Unit = runBlocking {
        val search = gateway.getChatHistory(ChatHistoryQuery(searchText = "PROVA", limit = 20))
        // Newest first: the Coach answer about the race, then the athlete question.
        assertThat(search.data.map { it.id }).containsExactly("coach-1", "you-1")
        val coach = search.data.first()
        assertThat(coach.role).isEqualTo("COACH")
        assertThat(coach.title).isEqualTo("Próxima prova")
        assertThat(coach.origin).isEqualTo("ANSWER")
        assertThat(coach.bullets).containsExactly("5 km")
        assertThat(coach.transport).isEqualTo("local")
        assertThat(coach.createdAt).isEqualTo("2026-12-20T12:01-03:00")
        assertThat(coach.toString()).doesNotContain("hash-secreto-chat")

        // you-2 was created 2026-12-21T01:30Z = 2026-12-20 22:30 local.
        val day20 = gateway.getChatHistory(
            ChatHistoryQuery(from = "2026-12-20", to = "2026-12-20", limit = 20),
        )
        assertThat(day20.data.map { it.id }).contains("you-2", "you-1", "coach-1")
        assertThat(day20.data.map { it.id }).doesNotContain("coach-2")

        val firstPage = gateway.getChatHistory(ChatHistoryQuery(limit = 2))
        assertThat(firstPage.data).hasSize(2)
        assertThat(firstPage.meta.truncated).isTrue()
        assertThat(firstPage.meta.nextCursor).isEqualTo("2")
        val rest = gateway.getChatHistory(ChatHistoryQuery(limit = 2, cursor = "2"))
        assertThat(rest.data.map { it.id }).containsExactly("coach-1", "you-1")
    }

    @Test
    fun `get_chat_history reads a persisted livre chat turn without leaking its trace`(): Unit = runBlocking {
        database.chatTurnDao().insert(
            ChatTurnEntity(
                id = "chat-1",
                role = "COACH",
                title = "",
                body = "Conversa livre sobre a prova.",
                bulletsJson = "[]",
                origin = "CHAT",
                weekStart = null,
                createdAt = Instant.parse("2026-12-20T16:00:00Z").toEpochMilli(),
                expiresAt = Long.MAX_VALUE,
                inputsHash = null,
                traceJson = """[{"tool":"get_races","count":1,"period":null}]""",
            ),
        )

        val history = gateway.getChatHistory(ChatHistoryQuery(searchText = "conversa livre", limit = 20))

        val chat = history.data.single()
        assertThat(chat.id).isEqualTo("chat-1")
        assertThat(chat.role).isEqualTo("COACH")
        assertThat(chat.origin).isEqualTo("CHAT")
        assertThat(chat.body).isEqualTo("Conversa livre sobre a prova.")
        assertThat(chat.toString()).doesNotContain("get_races")
        assertThat(chat.toString()).doesNotContain("traceJson")
    }

    @Test
    fun `get_app_state summarizes named stores and import aggregates without secrets`(): Unit = runBlocking {
        val withStores = RoomCoachDataGateway(
            database = database,
            clock = clock,
            startToRunProvider = { StartToRunState(stage = TrainingStage.START_TO_RUN, week = 3, graduated = false) },
            appStateProvider = {
                AppStateInput(
                    healthSync = HealthSyncSnapshot(
                        lastSyncedDate = "2026-12-23",
                        lastSyncedAt = "2026-12-23T12:00:00Z",
                        lastAttemptAt = "2026-12-23T11:00:00Z",
                    ),
                    treadmillOverrideDate = "2026-12-23",
                    lowImpactWalkDate = "2026-12-22",
                    coachModel = CoachModelSnapshot(
                        installed = true,
                        selectedModelId = "gemma-test",
                        state = "Installed",
                    ),
                    coachLocal = CoachLocalSnapshot(enabled = true, licenseAccepted = true),
                )
            },
        )
        val dto = withStores.getAppState(AppStateQuery()).data
        assertThat(dto.date).isEqualTo("2026-12-23")
        assertThat(dto.timezone).isEqualTo("America/Sao_Paulo")
        assertThat(dto.startToRunStage).isEqualTo("START_TO_RUN")
        assertThat(dto.startToRunWeek).isEqualTo(3)
        assertThat(dto.startToRunGraduated).isFalse()
        assertThat(dto.healthLastSyncedDate).isEqualTo("2026-12-23")
        assertThat(dto.healthLastSyncedAt).isEqualTo("2026-12-23T12:00:00Z")
        assertThat(dto.treadmillOverrideToday).isTrue()
        assertThat(dto.lowImpactWalkAcceptedToday).isFalse()
        assertThat(dto.coachLocalEnabled).isTrue()
        assertThat(dto.coachLicenseAccepted).isTrue()
        assertThat(dto.coachModelInstalled).isTrue()
        assertThat(dto.coachModelId).isEqualTo("gemma-test")
        assertThat(dto.lastImportAt).isEqualTo("2026-12-21T11:00-03:00")
        assertThat(dto.lastImportSourceKind).isEqualTo("FILE")
        assertThat(dto.activityCount).isEqualTo(4)
        assertThat(dto.importJobsByStatus).containsEntry("DONE", 1).containsEntry("FAILED", 1)
        assertThat(dto.excludedStores).contains("DATA_EPOCH", "TOUR", "STORY", "TIPS")
        assertThat(dto.toString()).doesNotContain(
            "segredo.fit",
            "sha-job-secret",
            "/secret/falha.fit",
            "PARSE_ERROR",
        )
    }

    @Test
    fun `get_app_state without providers keeps store fields null`(): Unit = runBlocking {
        val dto = gateway.getAppState(AppStateQuery()).data
        assertThat(dto.startToRunStage).isEqualTo("START_TO_RUN")
        assertThat(dto.healthLastSyncedDate).isNull()
        assertThat(dto.treadmillOverrideToday).isNull()
        assertThat(dto.lowImpactWalkAcceptedToday).isNull()
        assertThat(dto.coachModelInstalled).isNull()
        assertThat(dto.coachLocalEnabled).isNull()
        // Room-derived aggregates still work without any provider.
        assertThat(dto.activityCount).isEqualTo(4)
        assertThat(dto.importJobsByStatus).containsEntry("DONE", 1)
    }

    @Test
    fun `unknown profile yields explicit unavailable results`(): Unit = runBlocking {
        val emptyDatabase =
            Room.inMemoryDatabaseBuilder(
                ApplicationProvider.getApplicationContext<Context>(),
                MeuCoachDatabase::class.java,
            ).allowMainThreadQueries().build()
        try {
            val bare = RoomCoachDataGateway(emptyDatabase, clock)
            assertThat(bare.getProfile().data).isNull()
            assertThat(bare.getProfile().meta.available).isFalse()
            assertThat(bare.getTrainingState(TrainingStateQuery()).data).isNull()
            assertThat(bare.getWeather(WeatherQuery(limit = 5)).data).isEmpty()
        } finally {
            emptyDatabase.close()
        }
    }

    // --- seeds (synthetic only) ---

    private fun profile() = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1990, 5, 10),
        sex = Sex.MALE,
        heightCm = 175.0,
        weightKg = 70.5,
        restingHeartRate = 55,
        maxHeartRateObserved = 185,
        lactateThresholdHeartRate = 165,
        thresholdPace = Pace.fromSecondsPerKm(330),
        vdot = 32.5,
        vdotSource = com.meucoach.core.model.VdotSource.PERFORMANCE,
        vdotCalibratedAt = LocalDate.of(2026, 12, 1),
        vdotReferenceDistanceM = 5000.0,
        vdotReferenceDurationSec = 1500,
        experience = Experience.INTERMEDIATE,
        timezone = "America/Sao_Paulo",
        weeklyAvailability = WeeklyAvailability(
            mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 40, DayOfWeek.SATURDAY to 90),
        ),
        goal = TrainingGoal(
            type = GoalType.FIVE_K,
            targetDate = LocalDate.of(2027, 1, 22),
            targetDistanceM = 5000.0,
            targetTimeSec = 1650,
        ),
        city = "Natal",
        latitude = -5.8,
        longitude = -35.2,
        treadmillAccess = true,
        recentRunningProblem = null,
        name = "Atleta Teste",
        avatarPath = "/files/avatar.jpg",
    )

    private suspend fun seedHealth() {
        val checkIns = database.dailyCheckInDao()
        checkIns.upsert(
            DailyCheckInEntity(
                date = "2026-12-19",
                sleepQuality = 3,
                fatigue = 3,
                soreness = 3,
                stress = 3,
                illnessOrInjury = false,
                heatLevel = HeatLevel.NONE,
                createdAt = 1L,
                updatedAt = 1L,
            ),
        )
        checkIns.upsert(
            DailyCheckInEntity(
                date = "2026-12-21",
                sleepQuality = 4,
                fatigue = 2,
                soreness = 2,
                stress = 2,
                illnessOrInjury = false,
                heatLevel = HeatLevel.NONE,
                createdAt = 1L,
                updatedAt = 1L,
            ),
        )
        checkIns.upsert(
            DailyCheckInEntity(
                date = "2026-12-22",
                sleepQuality = 4,
                fatigue = 3,
                soreness = 2,
                stress = 2,
                illnessOrInjury = false,
                heatLevel = HeatLevel.HOT,
                createdAt = 1L,
                updatedAt = 1L,
                painLevel0to10 = 7,
                gaitAltered = true,
                painWorseNextDay = false,
            ),
        )
        val metrics = database.dailyMetricsDao()
        metrics.upsert(
            DailyMetricsEntity("2026-12-20", 400, 56.0, 40.0, 97.0, DailyMetricsSource.HEALTH_CONNECT, 1L, 1L),
        )
        metrics.upsert(
            DailyMetricsEntity("2026-12-21", null, null, null, null, DailyMetricsSource.HEALTH_CONNECT, 1L, 1L),
        )
        metrics.upsert(
            DailyMetricsEntity("2026-12-22", 432, 54.0, 42.0, 98.0, DailyMetricsSource.HEALTH_CONNECT, 1L, 1L),
        )
    }

    private suspend fun seedActivities() {
        val dao = database.activityDao()
        dao.insert(
            activity(
                id = "act-road",
                sport = Sport.RUNNING,
                subSport = "street",
                start = Instant.parse("2026-12-21T13:00:00Z"),
                durationSec = 1800,
                distanceM = 5000.0,
                avgPace = 360.0,
                avgHr = 150,
                modality = ActivityModality.OUTDOOR,
            ),
        )
        // 01:00Z on 21/12 is still 22:00 on 20/12 in America/Sao_Paulo.
        dao.insert(
            activity(
                id = "act-tread",
                sport = Sport.TREADMILL,
                subSport = "treadmill",
                start = Instant.parse("2026-12-21T01:00:00Z"),
                durationSec = 2700,
                distanceM = 8000.0,
                avgPace = 337.5,
                avgHr = 145,
                modality = ActivityModality.TREADMILL,
            ),
        )
        dao.insert(
            activity(
                id = "act-trash",
                sport = Sport.RUNNING,
                subSport = "street",
                start = Instant.parse("2026-12-19T13:00:00Z"),
                durationSec = 1500,
                distanceM = 4000.0,
                avgPace = 375.0,
                avgHr = 148,
                modality = ActivityModality.OUTDOOR,
                deletedAt = Instant.parse("2026-12-22T12:00:00Z").toEpochMilli(),
            ),
        )
    }

    private suspend fun seedActivityDetails() {
        val dao = database.activityDao()
        dao.insert(
            activity(
                id = "act-walk",
                sport = Sport.WALKING,
                subSport = "walking",
                start = Instant.parse("2026-12-08T13:00:00Z"),
                durationSec = 1800,
                distanceM = 3000.0,
                avgPace = 600.0,
                avgHr = 110,
                modality = ActivityModality.OUTDOOR,
            ),
        )
        // Outside the 28-day intensity window from 2026-12-23 (starts 2026-11-26),
        // so get_progress keeps its existing null expectation.
        dao.insert(
            activity(
                id = "act-old",
                sport = Sport.RUNNING,
                subSport = "street",
                start = Instant.parse("2026-10-26T13:00:00Z"),
                durationSec = 1200,
                distanceM = 4000.0,
                avgPace = 300.0,
                avgHr = 150,
                modality = ActivityModality.OUTDOOR,
            ),
        )
        val roadStart = Instant.parse("2026-12-21T13:00:00Z")
        database.lapDao().insertAll(
            (0..4).map { index ->
                LapEntity(
                    activityId = "act-road",
                    lapIndex = index,
                    startTimeUtc = roadStart.plusSeconds(index * 360L).toEpochMilli(),
                    durationSec = 360,
                    distanceM = 1000.0,
                    averageHeartRate = 140 + index * 2,
                    maxHeartRate = 150 + index,
                    averagePaceSecPerKm = 360.0,
                    averageCadenceSpm = 170 + index,
                    averagePowerW = null,
                    elevationGainM = 2.0,
                )
            },
        )
        val codec = SampleBlobCodec()
        database.sampleBlobDao().upsert(
            SampleBlobEntity(
                activityId = "act-road",
                version = SampleBlobCodec.VERSION,
                encoding = SampleBlobCodec.ENCODING,
                bytes = codec.encode(
                    (0..30).map { step ->
                        ActivitySample(
                            offsetSec = step * 60,
                            latitude = -5.8,
                            longitude = -35.2,
                            altitudeM = step * 0.1,
                            speedMps = 1000.0 / 360.0,
                            heartRate = null,
                            cadenceSpm = 170,
                        )
                    },
                ),
                sampleCount = 31,
                startTimeUtc = roadStart.toEpochMilli(),
            ),
        )
        val oldStart = Instant.parse("2026-10-26T13:00:00Z")
        database.sampleBlobDao().upsert(
            SampleBlobEntity(
                activityId = "act-old",
                version = SampleBlobCodec.VERSION,
                encoding = SampleBlobCodec.ENCODING,
                bytes = codec.encode(
                    (0..20).map { step ->
                        ActivitySample(
                            offsetSec = step * 60,
                            speedMps = 1000.0 / 300.0,
                            heartRate = 150,
                            cadenceSpm = 175,
                        )
                    },
                ),
                sampleCount = 21,
                startTimeUtc = oldStart.toEpochMilli(),
            ),
        )
        database.activityAlternateDao().insert(
            ActivityAlternateEntity(
                id = "alt-road",
                activityId = "act-road",
                source = ActivitySource.TCX,
                sourceId = "serial-alt-secret",
                sourceFileSha256 = "sha-alt-secret",
                rawFilePath = "/secret/alt.tcx",
                parserVersion = "1.0.0",
                importedAt = Instant.parse("2026-12-21T14:00:00Z").toEpochMilli(),
                sampleCount = 31,
                durationSec = 1800,
                distanceM = 5000.0,
                modality = ActivityModality.OUTDOOR,
                modalitySource = ModalitySource.PARSER,
            ),
        )
    }

    private suspend fun seedImportJobsAndChat() {
        val jobs = database.importJobDao()
        jobs.insert(
            ImportJobEntity(
                id = "job-done",
                fileName = "segredo.fit",
                sha256 = "sha-job-secret",
                mime = "application/fit-done",
                sizeBytes = 123L,
                status = ImportJobStatus.DONE,
                parserVersion = "1.0.0",
                activityId = "act-road",
                errorCode = null,
                errorMessage = null,
                createdAt = Instant.parse("2026-12-21T14:00:00Z").toEpochMilli(),
                finishedAt = Instant.parse("2026-12-21T14:01:00Z").toEpochMilli(),
            ),
        )
        jobs.insert(
            ImportJobEntity(
                id = "job-failed",
                fileName = "falha.fit",
                sha256 = "sha-job-failed",
                mime = "application/fit-failed",
                sizeBytes = 456L,
                status = ImportJobStatus.FAILED,
                parserVersion = "1.0.0",
                activityId = null,
                errorCode = "PARSE_ERROR",
                errorMessage = "/secret/falha.fit quebrou",
                createdAt = Instant.parse("2026-12-22T14:00:00Z").toEpochMilli(),
                finishedAt = Instant.parse("2026-12-22T14:01:00Z").toEpochMilli(),
            ),
        )
        val turns = database.chatTurnDao()
        fun turn(
            id: String,
            role: String,
            title: String,
            body: String,
            bulletsJson: String,
            origin: String?,
            createdAtUtc: String,
            inputsHash: String? = null,
            transport: String? = null,
            model: String? = null,
        ) = ChatTurnEntity(
            id = id,
            role = role,
            title = title,
            body = body,
            bulletsJson = bulletsJson,
            origin = origin,
            weekStart = null,
            createdAt = Instant.parse(createdAtUtc).toEpochMilli(),
            expiresAt = Instant.parse("2027-06-23T00:00:00Z").toEpochMilli(),
            inputsHash = inputsHash,
            transport = transport,
            model = model,
        )
        turns.insert(turn("you-1", "YOU", "", "Quando é minha prova?", "[]", null, "2026-12-20T15:00:00Z"))
        turns.insert(
            turn(
                "coach-1",
                "COACH",
                "Próxima prova",
                "Sua prova de 5 km é em 22 de janeiro.",
                "[\"5 km\"]",
                "ANSWER",
                "2026-12-20T15:01:00Z",
                inputsHash = "hash-secreto-chat",
                transport = "local",
                model = "gemma-test",
            ),
        )
        turns.insert(
            turn("you-2", "YOU", "", "corrida de madrugada", "[]", null, "2026-12-21T01:30:00Z"),
        )
        turns.insert(
            turn(
                "coach-2",
                "COACH",
                "Tiro",
                "Treino de tiro na terça.",
                "[]",
                "EXPLAIN",
                "2026-12-22T15:00:00Z",
                inputsHash = "hash-2",
            ),
        )
    }

    private fun activity(
        id: String,
        sport: Sport,
        subSport: String,
        start: Instant,
        durationSec: Int,
        distanceM: Double,
        avgPace: Double?,
        avgHr: Int,
        modality: ActivityModality,
        deletedAt: Long? = null,
        hasDistance: Boolean = true,
    ) = ActivityEntity(
        id = id,
        source = ActivitySource.FIT,
        sourceId = "serial-$id",
        sourceFileSha256 = "sha-$id",
        sport = sport,
        subSport = subSport,
        startTimeUtc = start.toEpochMilli(),
        zoneId = "America/Sao_Paulo",
        localDate = start.atZone(java.time.ZoneId.of("America/Sao_Paulo")).toLocalDate().toString(),
        durationSec = durationSec,
        movingTimeSec = durationSec,
        distanceM = distanceM,
        averagePaceSecPerKm = avgPace,
        bestPaceSecPerKm = avgPace,
        averageHeartRate = avgHr,
        maxHeartRate = avgHr + 20,
        averageCadenceSpm = 170,
        maxCadenceSpm = 180,
        averagePowerW = null,
        maxPowerW = null,
        averageStepLengthM = 1.1,
        elevationGainM = 10.0,
        elevationLossM = 10.0,
        calories = 300,
        trainingEffectAerobic = 3.0,
        trainingEffectAnaerobic = 0.5,
        trainingLoadPeak = 100.0,
        deviceName = "Relogio Teste",
        rawFilePath = "/files/$id.fit",
        parserVersion = "1.0.0",
        importedAt = Instant.parse("2026-12-21T14:00:00Z").toEpochMilli(),
        deletedAt = deletedAt,
        modality = modality,
        modalitySource = ModalitySource.PARSER,
        hasDistance = hasDistance,
    )

    private suspend fun seedCurrentWeek() {
        val structure = WorkoutStructure(
            warmupMin = 5,
            blocks = listOf(
                WorkoutBlock(kind = BlockKind.WORK, workSec = 1800, target = "pace"),
            ),
            cooldownMin = 5,
            totalMin = 45,
        )
        val plan = WeeklyPlan(
            weekStart = currentMonday,
            sessions = listOf(
                PlannedSession(
                    date = currentMonday,
                    type = WorkoutType.EASY,
                    title = "Rodagem leve",
                    durationMin = 30,
                    rationale = "Base.",
                    ruleIds = listOf("R-PLAN-01"),
                    evidenceIds = listOf("EV-ACSM-2018"),
                    status = SessionStatus.DONE,
                    completionEvidence = CompletionEvidence.ACTIVITY,
                    executionId = "exec-road",
                    activityId = "act-road",
                ),
                PlannedSession(
                    date = currentMonday.plusDays(1),
                    type = WorkoutType.QUALITY,
                    title = "Intervalado",
                    durationMin = 45,
                    rationale = "Qualidade.",
                    ruleIds = listOf("R-PLAN-02"),
                    evidenceIds = listOf("EV-DANIELS-2014"),
                    targets = PrescriptionTargets(
                        pace = com.meucoach.core.domain.prescription.PaceTarget(
                            fast = Pace.fromSecondsPerKm(315),
                            slow = Pace.fromSecondsPerKm(330),
                        ),
                        primary = TargetKind.PACE,
                    ),
                    structure = structure,
                ),
                PlannedSession(
                    date = currentMonday.plusDays(2),
                    type = WorkoutType.EASY,
                    title = "Rodagem",
                    durationMin = 30,
                    rationale = "Base.",
                    ruleIds = listOf("R-PLAN-01"),
                    evidenceIds = listOf("EV-ACSM-2018"),
                ),
            ),
            weeklyMinutes = 105,
            longRunMinutes = null,
            qualityCount = 1,
            rationale = "Semana base.",
            confidence = DataConfidence.MEDIUM,
            ruleIds = listOf("R-PLAN-01"),
            evidenceIds = listOf("EV-ACSM-2018"),
            createdOn = currentMonday,
        )
        TrainingPlanRepository(database, clock).saveWeek(plan)

        DailyPrescriptionRepository(database, clock).append(
            DailyPrescription(
                date = today,
                plannedSessionId = "2026-12-21-2026-12-23",
                plannedType = WorkoutType.EASY,
                plannedTitle = "Rodagem",
                plannedDurationMin = 30,
                prescribedType = WorkoutType.EASY,
                title = "Rodagem leve",
                prescribedDurationMin = 30,
                targets = PrescriptionTargets(primary = TargetKind.RPE, rpe = 4),
                adjustment = PrescriptionAdjustment.KEEP,
                rationale = "Dia mantido.",
                ruleIds = listOf("R-PRESC-01"),
                evidenceIds = listOf("EV-ACSM-2018"),
                confidence = DataConfidence.HIGH,
                engineVersion = "daily-prescription-v15",
                inputsHash = "hash-sintetico",
            ),
        )
    }

    private suspend fun seedPreviousWeek() {
        val monday = LocalDate.of(2026, 12, 14)
        val plan = WeeklyPlan(
            weekStart = monday,
            sessions = listOf(
                PlannedSession(
                    date = monday,
                    type = WorkoutType.EASY,
                    title = "Rodagem",
                    durationMin = 30,
                    rationale = "Base.",
                    ruleIds = listOf("R-PLAN-01"),
                    evidenceIds = listOf("EV-ACSM-2018"),
                    status = SessionStatus.DONE,
                    completionEvidence = CompletionEvidence.ACTIVITY,
                    activityId = "act-tread",
                ),
                PlannedSession(
                    date = monday.plusDays(2),
                    type = WorkoutType.EASY,
                    title = "Rodagem",
                    durationMin = 30,
                    rationale = "Base.",
                    ruleIds = listOf("R-PLAN-01"),
                    evidenceIds = listOf("EV-ACSM-2018"),
                    status = SessionStatus.CLOSED,
                    closureReason = com.meucoach.core.domain.prescription.SessionClosureReason.USER_SKIPPED,
                ),
            ),
            weeklyMinutes = 60,
            longRunMinutes = null,
            qualityCount = 0,
            rationale = "Base.",
            confidence = DataConfidence.MEDIUM,
            ruleIds = listOf("R-PLAN-01"),
            evidenceIds = listOf("EV-ACSM-2018"),
            createdOn = monday,
        )
        TrainingPlanRepository(database, clock).saveWeek(plan)
    }

    private suspend fun seedExecutionsAndRevision() {
        val dao = database.sessionExecutionDao()
        dao.insert(
            SessionExecutionEntity(
                id = "exec-road",
                plannedSessionId = "2026-12-21-2026-12-21",
                activityId = "act-road",
                startedAt = Instant.parse("2026-12-21T13:00:00Z").toEpochMilli(),
                endedAt = Instant.parse("2026-12-21T13:30:00Z").toEpochMilli(),
                pausesJson = "[]",
                durationSec = 1800,
                distanceM = 5000.0,
                rpe = null,
                source = ExecutionSource.ACTIVITY,
                createdAt = Instant.parse("2026-12-21T14:00:00Z").toEpochMilli(),
                modality = ActivityModality.OUTDOOR,
            ),
        )
        dao.insert(
            SessionExecutionEntity(
                id = "exec-manual",
                plannedSessionId = "2026-12-21-2026-12-22",
                activityId = null,
                startedAt = null,
                endedAt = null,
                pausesJson = "[]",
                durationSec = 1800,
                distanceM = null,
                rpe = 6,
                source = ExecutionSource.MANUAL,
                createdAt = Instant.parse("2026-12-22T12:00:00Z").toEpochMilli(),
            ),
        )
        dao.insert(
            SessionExecutionEntity(
                id = "exec-trash",
                plannedSessionId = null,
                activityId = "act-trash",
                startedAt = Instant.parse("2026-12-19T13:00:00Z").toEpochMilli(),
                endedAt = Instant.parse("2026-12-19T13:25:00Z").toEpochMilli(),
                pausesJson = "[]",
                durationSec = 1500,
                distanceM = 4000.0,
                rpe = null,
                source = ExecutionSource.ACTIVITY,
                createdAt = Instant.parse("2026-12-19T14:00:00Z").toEpochMilli(),
            ),
        )

        val replaced = com.meucoach.core.data.db.entity.PlannedSessionEntity(
            id = "2026-12-21-2026-12-22",
            weekStart = "2026-12-21",
            date = "2026-12-22",
            type = WorkoutType.QUALITY,
            title = "Intervalado antigo",
            durationMin = 45,
            rationale = "Antigo.",
            ruleIdsJson = "[\"R-PLAN-02\"]",
            evidenceIdsJson = "[\"EV-DANIELS-2014\"]",
            targetsJson = "{}",
            status = SessionStatus.PLANNED,
            skipReason = null,
            completedAt = null,
        )
        database.weeklyPlanRevisionDao().insert(
            WeeklyPlanRevisionEntity(
                id = "2026-12-21-v2",
                weekStart = "2026-12-21",
                fromVersion = 1,
                toVersion = 2,
                fromInputsHash = "hash-from",
                toInputsHash = "hash-to",
                fromAvailabilityHash = "avail-from",
                toAvailabilityHash = "avail-to",
                fromProfileSnapshotJson = "SECRET-FROM",
                toProfileSnapshotJson = "SECRET-TO",
                generatorVersion = "weekly-plan-v20",
                previousPlanJson = """{"generatedFromProfileSnapshotJson":"SECRET-SNAPSHOT"}""",
                replacedSessionsJson = PlanJson.sessionsToJson(listOf(replaced)),
                trigger = "USER_REQUEST",
                reason = "Menos tempo hoje",
                ruleIdsJson = "[\"R-PLAN-09\"]",
                evidenceIdsJson = "[]",
                confidence = DataConfidence.MEDIUM,
                createdAt = Instant.parse("2026-12-22T12:00:00Z").toEpochMilli(),
            ),
        )
    }

    // Linked easy day fully inside every target (pace 375 in 360–390,
    // HR 148 in 140–155, 40 min/6.4 km vs 40 min/6.5 km, execution RPE 4 =
    // target 4) so the deterministic grade is five stars.
    private suspend fun seedGradedActivity() {
        val gradeDate = LocalDate.of(2026, 10, 19)
        val gradeTargets = PrescriptionTargets(
            pace = PaceTarget(fast = Pace.fromSecondsPerKm(360), slow = Pace.fromSecondsPerKm(390)),
            heartRate = HeartRateTarget(140, 155),
            zone = "Z2",
            distanceKm = 6.5,
            rpe = 4,
            primary = TargetKind.HEART_RATE,
        )
        database.activityDao().insert(
            activity(
                id = "act-grade",
                sport = Sport.RUNNING,
                subSport = "street",
                start = Instant.parse("2026-10-19T15:00:00Z"),
                durationSec = 2400,
                distanceM = 6400.0,
                avgPace = 375.0,
                avgHr = 148,
                modality = ActivityModality.OUTDOOR,
            ),
        )
        TrainingPlanRepository(database, clock).saveWeek(
            weekPlan(
                gradeDate,
                PlannedSession(
                    date = gradeDate,
                    type = WorkoutType.EASY,
                    title = "Rodagem leve",
                    durationMin = 40,
                    rationale = "Base.",
                    ruleIds = listOf("R-PLAN-01"),
                    evidenceIds = listOf("EV-ACSM-2018"),
                    targets = gradeTargets,
                    status = SessionStatus.DONE,
                    completionEvidence = CompletionEvidence.ACTIVITY,
                    executionId = "exec-grade",
                    activityId = "act-grade",
                ),
            ),
        )
        DailyPrescriptionRepository(database, clock).append(
            DailyPrescription(
                date = gradeDate,
                plannedSessionId = "2026-10-19-2026-10-19",
                plannedType = WorkoutType.EASY,
                plannedTitle = "Rodagem leve",
                plannedDurationMin = 40,
                prescribedType = WorkoutType.EASY,
                title = "Rodagem leve",
                prescribedDurationMin = 40,
                targets = gradeTargets,
                adjustment = PrescriptionAdjustment.KEEP,
                rationale = "Dia mantido.",
                ruleIds = listOf("R-PRESC-01"),
                evidenceIds = listOf("EV-ACSM-2018"),
                confidence = DataConfidence.HIGH,
                engineVersion = "daily-prescription-v15",
                inputsHash = "hash-grade",
            ),
        )
        database.sessionExecutionDao().insert(
            SessionExecutionEntity(
                id = "exec-grade",
                plannedSessionId = "2026-10-19-2026-10-19",
                activityId = "act-grade",
                startedAt = Instant.parse("2026-10-19T15:00:00Z").toEpochMilli(),
                endedAt = Instant.parse("2026-10-19T15:40:00Z").toEpochMilli(),
                pausesJson = "[]",
                durationSec = 2400,
                distanceM = 6400.0,
                rpe = 4,
                source = ExecutionSource.ACTIVITY,
                createdAt = Instant.parse("2026-10-19T16:00:00Z").toEpochMilli(),
                modality = ActivityModality.OUTDOOR,
            ),
        )
    }

    private suspend fun seedRaces() {
        // Fixture: prova encerrada histórica (06/12) anterior ao dia do relógio (23/12).
        val races = RaceEventRepository(database, clock, todayProvider = { LocalDate.of(2026, 12, 1) })
        val custom = (
            races.create(
                com.meucoach.core.data.repository.NewRaceEvent(
                    RaceDistance(7000.0),
                    LocalDate.of(2026, 12, 6),
                    targetTimeSec = 2520,
                ),
            ) as com.meucoach.core.data.repository.RaceEventOutcome.Saved
            ).event
        races.complete(custom.id)
        val planned = (
            races.create(
                com.meucoach.core.data.repository.NewRaceEvent(
                    RaceDistance.FIVE_K,
                    LocalDate.of(2027, 1, 22),
                    targetTimeSec = 1650,
                ),
            ) as com.meucoach.core.data.repository.RaceEventOutcome.Saved
            ).event
        assertThat(planned.status).isEqualTo(RaceStatus.PLANNED)
    }

    private fun plannedSession(
        date: LocalDate,
        durationMin: Int,
        status: SessionStatus = SessionStatus.PLANNED,
        closureReason: SessionClosureReason? = null,
    ) = PlannedSession(
        date = date,
        type = WorkoutType.EASY,
        title = "Rodagem",
        durationMin = durationMin,
        rationale = "Base.",
        ruleIds = listOf("R-PLAN-01"),
        evidenceIds = listOf("EV-ACSM-2018"),
        status = status,
        closureReason = closureReason,
        closedAt = if (status == SessionStatus.CLOSED) Instant.EPOCH else null,
    )

    private fun weekPlan(weekStart: LocalDate, vararg sessions: PlannedSession) = WeeklyPlan(
        weekStart = weekStart,
        sessions = sessions.toList(),
        weeklyMinutes = sessions.sumOf { it.durationMin ?: 0 },
        longRunMinutes = null,
        qualityCount = 0,
        rationale = "Base.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-01"),
        evidenceIds = listOf("EV-ACSM-2018"),
        createdOn = weekStart,
    )

    private suspend fun seedWeather() {
        val key = weatherLocationKey(-5.8, -35.2)
        val at11 = Instant.parse("2027-01-22T14:00:00Z").epochSecond
        val at12 = Instant.parse("2027-01-22T15:00:00Z").epochSecond
        database.weatherSnapshotDao().replace(
            listOf(
                WeatherSnapshotEntity(
                    locationKey = key,
                    validAtEpochSec = at11,
                    fetchedAtEpochSec = at11 - 3600,
                    temperatureC = 29.0,
                    dewPointC = 21.0,
                    apparentTemperatureC = 32.0,
                    relativeHumidityPct = 70.0,
                    precipitationProbabilityPct = 10.0,
                    weatherCode = 0,
                    windSpeedKph = 12.0,
                    source = "OPEN_METEO",
                    timezone = "America/Sao_Paulo",
                ),
                WeatherSnapshotEntity(
                    locationKey = key,
                    validAtEpochSec = at12,
                    fetchedAtEpochSec = at11 - 3600,
                    temperatureC = 30.0,
                    dewPointC = 20.0,
                    apparentTemperatureC = 33.0,
                    relativeHumidityPct = null,
                    precipitationProbabilityPct = null,
                    weatherCode = 1,
                    windSpeedKph = 10.0,
                    source = "OPEN_METEO",
                    timezone = "America/Sao_Paulo",
                ),
            ),
        )
    }
}
