package com.meucoach.core.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.db.entity.ActivityAlternateEntity
import com.meucoach.core.data.db.entity.ChatTurnEntity
import com.meucoach.core.data.db.entity.WeatherSnapshotEntity
import com.meucoach.core.data.health.HealthSyncStore
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DailyCheckIn
import com.meucoach.core.model.DailyMetrics
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.HeatLevel
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.Pace
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.Sex
import com.meucoach.core.model.Sport
import com.meucoach.core.model.WeeklyAvailability
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UserDataRepositoryTest {
    private lateinit var database: MeuCoachDatabase
    private lateinit var userData: UserDataRepository
    private lateinit var healthStore: HealthSyncStore
    private lateinit var activities: ActivityRepository
    private lateinit var profiles: ProfileRepository
    private lateinit var checkIns: CheckInRepository
    private lateinit var metrics: DailyMetricsRepository
    private lateinit var plans: TrainingPlanRepository
    private lateinit var prescriptions: DailyPrescriptionRepository
    private lateinit var events: RaceEventRepository
    private val clock = Clock.fixed(Instant.parse("2026-11-02T13:00:00Z"), ZoneOffset.UTC)
    private val monday = LocalDate.of(2026, 11, 2)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room
                .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        healthStore = HealthSyncStore(context, prefsName = "health-sync-${System.nanoTime()}")
        userData = UserDataRepository(database, healthStore, clock)
        activities = ActivityRepository(
            database = database,
            clock = clock,
            zoneId = ZoneId.of("America/Sao_Paulo"),
            idGenerator = { "activity-1" },
        )
        profiles = ProfileRepository(database, clock)
        checkIns = CheckInRepository(database, clock)
        metrics = DailyMetricsRepository(database, clock)
        plans = TrainingPlanRepository(database, clock)
        prescriptions = DailyPrescriptionRepository(database, clock)
        events = RaceEventRepository(database, clock)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `exports every table as json`(): Unit = runBlocking {
        seedEverything()

        val export = JSONObject(userData.exportJson())

        assertThat(export.getInt("schemaVersion")).isEqualTo(MeuCoachDatabase.VERSION)
        assertThat(export.getString("exportedAt")).isEqualTo(clock.instant().toString())
        assertThat(export.getJSONObject("profile").getString("timezone")).isEqualTo("America/Sao_Paulo")
        assertThat(export.getJSONObject("profile").getJSONObject("weeklyAvailability").getInt("MONDAY"))
            .isEqualTo(40)
        assertThat(export.getJSONObject("profile").getJSONObject("goal").getString("type"))
            .isEqualTo("GENERAL_FITNESS")
        assertThat(export.getJSONObject("profile").isNull("dayPreferences")).isTrue()
        assertThat(export.getJSONObject("profile").isNull("recentRunningProblem")).isTrue()
        assertThat(export.getJSONArray("checkIns").getJSONObject(0).getInt("sleepQuality")).isEqualTo(4)
        assertThat(export.getJSONArray("checkIns").getJSONObject(0).isNull("painLevel0to10")).isTrue()
        assertThat(export.getJSONArray("checkIns").getJSONObject(0).isNull("gaitAltered")).isTrue()
        assertThat(export.getJSONArray("checkIns").getJSONObject(0).isNull("painWorseNextDay")).isTrue()
        assertThat(export.getJSONArray("dailyMetrics").getJSONObject(0).getInt("sleepDurationMin"))
            .isEqualTo(450)
        val plan = export.getJSONArray("weeklyPlans").getJSONObject(0)
        assertThat(plan.getString("weekStart")).isEqualTo(monday.toString())
        assertThat(plan.getJSONArray("ruleIds").getString(0)).isEqualTo("R-PLAN-03")
        assertThat(plan.getJSONArray("sessions").length()).isEqualTo(2)
        assertThat(plan.getInt("version")).isEqualTo(1)
        assertThat(plan.isNull("inputsHash")).isTrue()
        assertThat(plan.isNull("availabilityHash")).isTrue()
        assertThat(plan.isNull("generatedFromFingerprintVersion")).isTrue()
        assertThat(plan.isNull("generatedFromFingerprint")).isTrue()
        assertThat(plan.isNull("generatedFromProfileSnapshotJson")).isTrue()
        assertThat(plan.isNull("lastEvaluatedFingerprintVersion")).isTrue()
        assertThat(plan.isNull("lastEvaluatedFingerprint")).isTrue()
        assertThat(plan.isNull("temporalContextHash")).isTrue()
        assertThat(plan.isNull("lastEvaluatedRaceContextHash")).isTrue()
        val revision = export.getJSONArray("weeklyPlanRevisions").getJSONObject(0)
        assertThat(revision.getInt("fromVersion")).isEqualTo(1)
        assertThat(revision.getInt("toVersion")).isEqualTo(2)
        assertThat(revision.getString("trigger")).isEqualTo("USER_REQUEST")
        assertThat(revision.isNull("fromFingerprint")).isTrue()
        assertThat(revision.isNull("toFingerprint")).isTrue()
        assertThat(revision.getJSONObject("previousPlan").getInt("version")).isEqualTo(1)
        assertThat(revision.getJSONArray("replacedSessions").length()).isEqualTo(2)
        val activity = export.getJSONArray("activities").getJSONObject(0)
        assertThat(activity.getDouble("distanceM")).isEqualTo(5_000.0)
        assertThat(activity.getBoolean("hasDistance")).isTrue()
        assertThat(activity.getInt("sampleCount")).isEqualTo(0)
        assertThat(activity.isNull("sourceId")).isTrue()
        assertThat(activity.isNull("sourceFileSha256")).isTrue()
        assertThat(activity.isNull("deviceName")).isTrue()
        assertThat(activity.isNull("rawFilePath")).isTrue()
        assertThat(activity.getJSONArray("importWarnings").getString(0))
            .isEqualTo("O arquivo não trouxe a identificação do relógio.")
        assertThat(activity.isNull("userRpe")).isTrue()
        assertThat(activity.isNull("userNote")).isTrue()
        assertThat(activity.isNull("userFeedbackAt")).isTrue()
        assertThat(activity.isNull("userFeedbackProvenance")).isTrue()
        val job = export.getJSONArray("importJobs").getJSONObject(0)
        assertThat(job.isNull("fileName")).isTrue()
        assertThat(job.isNull("sha256")).isTrue()
        assertThat(export.getJSONArray("importJobs").length()).isEqualTo(1)
        val prescription = export.getJSONArray("dailyPrescriptions").getJSONObject(0)
        assertThat(prescription.getString("date")).isEqualTo(monday.toString())
        assertThat(prescription.getString("adjustment")).isEqualTo("KEEP")
        assertThat(prescription.isNull("heatSource")).isTrue()
        assertThat(prescription.isNull("heatValidAtEpochSec")).isTrue()
        assertThat(prescription.isNull("heatFetchedAtEpochSec")).isTrue()
        assertThat(prescription.isNull("heatTemperatureC")).isTrue()
        assertThat(prescription.isNull("heatDewPointC")).isTrue()
        val execution = export.getJSONArray("sessionExecutions").getJSONObject(0)
        assertThat(execution.getString("plannedSessionId")).isEqualTo("2026-11-02-2026-11-02")
        assertThat(execution.getString("source")).isEqualTo("ACTIVITY")
        assertThat(execution.getBoolean("lowImpact")).isFalse()
        val doneSession = plan.getJSONArray("sessions").getJSONObject(0)
        assertThat(doneSession.getString("status")).isEqualTo("DONE")
        assertThat(doneSession.getString("completionEvidence")).isEqualTo("ACTIVITY")
        val race = export.getJSONArray("raceEvents").getJSONObject(0)
        assertThat(race.getString("distance")).isEqualTo("TEN_K")
        assertThat(race.getDouble("distanceMeters")).isEqualTo(10_000.0)
        assertThat(race.getString("targetDate")).isEqualTo(monday.plusDays(20).toString())
        assertThat(race.getString("status")).isEqualTo("CANCELLED")
        assertThat(race.isNull("activityId")).isTrue()
        assertThat(race.has("completionSource")).isTrue()
        assertThat(race.isNull("completionSource")).isTrue()
        assertThat(race.getString("resolvedAt")).isEqualTo(clock.instant().toString())
        val turn = export.getJSONArray("coachTurns").getJSONObject(0)
        assertThat(turn.getString("origin")).isEqualTo("EXPLAIN")
        assertThat(turn.getString("inputsHash")).isEqualTo("coach-hash")
        assertThat(turn.getString("title")).isEqualTo("Foco")
        assertThat(turn.getJSONArray("bullets").getString(0)).isEqualTo("Base")
        assertThat(turn.has("traceJson")).isTrue()
        assertThat(turn.isNull("traceJson")).isTrue()
        val weather = export.getJSONArray("weatherSnapshots").getJSONObject(0)
        assertThat(weather.getString("locationKey")).isEqualTo("-5.79,-35.21")
        assertThat(weather.getString("validAt")).isEqualTo(clock.instant().toString())
        assertThat(weather.getString("fetchedAt")).isEqualTo(clock.instant().toString())
        assertThat(weather.getDouble("temperatureC")).isEqualTo(31.0)
        assertThat(weather.getDouble("dewPointC")).isEqualTo(23.0)
        assertThat(weather.getString("source")).isEqualTo("OPEN_METEO")
        assertThat(weather.getString("timezone")).isEqualTo("America/Fortaleza")
        assertThat(turn.isNull("weekStart")).isTrue()
    }

    @Test
    fun `export redacts identifiers and exports null distance and warnings honestly`(): Unit = runBlocking {
        val noDistance = ImportedActivity(
            source = ActivitySource.GPX,
            sport = Sport.RUNNING,
            startTime = Instant.parse("2026-11-02T10:00:00Z"),
            durationSec = 1_800,
            distanceM = null,
            sourceId = "gpx-source",
            deviceName = "Test Watch",
            laps = listOf(
                com.meucoach.core.model.ActivityLap(index = 0, durationSec = 900, distanceM = null),
            ),
            samples = emptyList(),
        )
        val saved = activities.saveImportedActivity(
            noDistance,
            sourceFileSha256 = "file-sha",
            rawFilePath = "imports/private.gpx",
            warnings = listOf("O arquivo não trouxe o resumo da sessão; alguns dados podem faltar."),
        ) as SaveActivityResult.Saved
        database.activityAlternateDao().insert(
            ActivityAlternateEntity(
                id = "alternate-1",
                activityId = saved.id,
                source = ActivitySource.TCX,
                sourceId = "tcx-source",
                sourceFileSha256 = "alt-sha",
                rawFilePath = "imports/private.tcx",
                parserVersion = "1.0.0",
                importedAt = clock.millis(),
                sampleCount = 0,
                durationSec = 1_800,
                distanceM = 0.0,
                hasDistance = false,
            ),
        )

        val export = JSONObject(userData.exportJson())
        val activity = export.getJSONArray("activities").getJSONObject(0)

        assertThat(activity.isNull("sourceId")).isTrue()
        assertThat(activity.isNull("sourceFileSha256")).isTrue()
        assertThat(activity.isNull("deviceName")).isTrue()
        assertThat(activity.isNull("rawFilePath")).isTrue()
        assertThat(activity.isNull("distanceM")).isTrue()
        assertThat(activity.getBoolean("hasDistance")).isFalse()
        assertThat(activity.getJSONArray("importWarnings").getString(0))
            .isEqualTo("O arquivo não trouxe o resumo da sessão; alguns dados podem faltar.")
        val lap = activity.getJSONArray("laps").getJSONObject(0)
        assertThat(lap.isNull("distanceM")).isTrue()
        assertThat(lap.getBoolean("hasDistance")).isFalse()
        val alternate = activity.getJSONArray("alternates").getJSONObject(0)
        assertThat(alternate.isNull("sourceId")).isTrue()
        assertThat(alternate.isNull("sourceFileSha256")).isTrue()
        assertThat(alternate.isNull("rawFilePath")).isTrue()
        assertThat(alternate.isNull("distanceM")).isTrue()
        assertThat(alternate.getBoolean("hasDistance")).isFalse()
    }

    @Test
    fun `export includes user feedback and USER provenance only when present`(): Unit = runBlocking {
        val saved = activities.saveImportedActivity(activity(), "sha-feedback-1") as SaveActivityResult.Saved
        val recordedAt = Instant.parse("2026-11-02T14:00:00Z")

        val exportedBefore = JSONObject(userData.exportJson()).getJSONArray("activities").getJSONObject(0)
        assertThat(exportedBefore.isNull("userRpe")).isTrue()
        assertThat(exportedBefore.isNull("userNote")).isTrue()
        assertThat(exportedBefore.isNull("userFeedbackAt")).isTrue()
        assertThat(exportedBefore.isNull("userFeedbackProvenance")).isTrue()

        activities.updateUserFeedback(saved.id, rpe = 6, note = "  forte no fim  ", recordedAt = recordedAt)
        val withFeedback = JSONObject(userData.exportJson()).getJSONArray("activities").getJSONObject(0)

        assertThat(withFeedback.getInt("userRpe")).isEqualTo(6)
        assertThat(withFeedback.getString("userNote")).isEqualTo("forte no fim")
        assertThat(withFeedback.getString("userFeedbackAt")).isEqualTo(recordedAt.toString())
        assertThat(withFeedback.getString("userFeedbackProvenance")).isEqualTo("USER")

        activities.updateUserFeedback(saved.id, rpe = null, note = null)
        val cleared = JSONObject(userData.exportJson()).getJSONArray("activities").getJSONObject(0)
        assertThat(cleared.isNull("userRpe")).isTrue()
        assertThat(cleared.isNull("userNote")).isTrue()
        assertThat(cleared.isNull("userFeedbackAt")).isTrue()
        assertThat(cleared.isNull("userFeedbackProvenance")).isTrue()
    }

    @Test
    fun `export carries the plan and day quality decisions`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        plans.saveWeek(qualityPlan())
        prescriptions.append(downgradedPrescription())

        val export = JSONObject(userData.exportJson())

        val session = export.getJSONArray("weeklyPlans").getJSONObject(0)
            .getJSONArray("sessions").getJSONObject(0)
        assertThat(session.getString("qualityKind")).isEqualTo("FARTLEK")
        assertThat(session.getString("planDecisionCode")).isEqualTo("QUALITY_OPPORTUNITY")
        assertThat(session.getString("planDecisionDetail"))
            .isEqualTo("Oportunidade estrutural da semana.")
        assertThat(session.getJSONObject("structure").getInt("totalMin")).isEqualTo(40)

        val prescription = export.getJSONArray("dailyPrescriptions").getJSONObject(0)
        assertThat(prescription.getString("qualityBlockReason")).isEqualTo("SUBJECTIVE_MISSING")
        assertThat(prescription.getString("decisionDetail"))
            .isEqualTo("check-in subjetivo de hoje ainda não foi respondido")
        assertThat(prescription.getString("unlockHint"))
            .isEqualTo("Faça o check-in de hoje para liberar o treino forte.")
    }

    @Test
    fun `export includes the completion source of an inferred race`(): Unit = runBlocking {
        val saved = events.create(
            NewRaceEvent(RaceDistance.TEN_K, monday.plusDays(20)),
        ) as RaceEventOutcome.Saved
        events.complete(
            saved.event.id,
            source = com.meucoach.core.model.RaceCompletionSource.AUTO_IMPORT,
        )

        val race = JSONObject(userData.exportJson()).getJSONArray("raceEvents").getJSONObject(0)

        assertThat(race.getString("status")).isEqualTo("COMPLETED")
        assertThat(race.getString("completionSource")).isEqualTo("AUTO_IMPORT")
    }

    @Test
    fun `default export excludes the trash and its import jobs`(): Unit = runBlocking {
        seedEverything()
        val saved = database.activityDao().getAll().single()
        activities.deleteActivity(saved.id)

        val default = JSONObject(userData.exportJson())
        val complete = JSONObject(userData.exportJson(includeTrash = true))

        assertThat(default.getJSONArray("activities").length()).isZero()
        assertThat(default.getJSONArray("importJobs").length()).isZero()
        assertThat(complete.getJSONArray("activities").length()).isEqualTo(1)
        assertThat(complete.getJSONArray("importJobs").length()).isEqualTo(1)
    }

    @Test
    fun `export includes local state only when provided`(): Unit = runBlocking {
        val localState = JSONObject().put(
            "startToRun",
            JSONObject().put("stage", "START_TO_RUN").put("week", 3),
        )

        val withState = JSONObject(userData.exportJson(localState = localState))
        assertThat(
            withState.getJSONObject("localState").getJSONObject("startToRun").getInt("week"),
        ).isEqualTo(3)

        // Legacy shape is unchanged when the caller provides nothing.
        val legacy = JSONObject(userData.exportJson())
        assertThat(legacy.has("localState")).isFalse()
    }

    @Test
    fun `export includes you turns with null origin`(): Unit = runBlocking {
        database.chatTurnDao().insert(
            ChatTurnEntity(
                id = "you-1",
                role = "YOU",
                title = "",
                body = "perdi o treino",
                bulletsJson = "[]",
                origin = null,
                inputsHash = null,
                weekStart = null,
                createdAt = clock.millis(),
                expiresAt = clock.millis() + 90L * 24 * 60 * 60 * 1000,
            ),
        )

        val turn = JSONObject(userData.exportJson()).getJSONArray("coachTurns").getJSONObject(0)

        assertThat(turn.getString("role")).isEqualTo("YOU")
        assertThat(turn.getString("body")).isEqualTo("perdi o treino")
        assertThat(turn.isNull("origin")).isTrue()
        assertThat(turn.isNull("inputsHash")).isTrue()
    }

    @Test
    fun `deleteAllData erases you turns`(): Unit = runBlocking {
        database.chatTurnDao().insert(
            ChatTurnEntity(
                id = "you-1",
                role = "YOU",
                title = "",
                body = "perdi o treino",
                bulletsJson = "[]",
                origin = null,
                inputsHash = null,
                weekStart = null,
                createdAt = clock.millis(),
                expiresAt = clock.millis() + 90L * 24 * 60 * 60 * 1000,
            ),
        )

        val deletion = userData.deleteAllData()

        assertThat(deletion.coachTurns).isEqualTo(1)
        assertThat(database.chatTurnDao().getAll()).isEmpty()
    }

    @Test
    fun `export includes livre chat turns with traceJson and deleteAllData erases them`(): Unit = runBlocking {
        database.chatTurnDao().insert(
            ChatTurnEntity(
                id = "chat-1",
                role = "COACH",
                title = "",
                body = "Resposta livre sobre ritmo.",
                bulletsJson = "[]",
                origin = "CHAT",
                inputsHash = null,
                weekStart = null,
                createdAt = clock.millis(),
                expiresAt = Long.MAX_VALUE,
                traceJson = """[{"tool":"get_health","count":3,"period":"2026-11"}]""",
            ),
        )

        val exported = JSONObject(userData.exportJson()).getJSONArray("coachTurns").getJSONObject(0)

        assertThat(exported.getString("role")).isEqualTo("COACH")
        assertThat(exported.getString("origin")).isEqualTo("CHAT")
        assertThat(exported.getString("body")).isEqualTo("Resposta livre sobre ritmo.")
        assertThat(exported.getString("traceJson"))
            .isEqualTo("""[{"tool":"get_health","count":3,"period":"2026-11"}]""")
        assertThat(exported.getString("expiresAt"))
            .isEqualTo(Instant.ofEpochMilli(Long.MAX_VALUE).toString())

        val deletion = userData.deleteAllData()

        assertThat(deletion.coachTurns).isEqualTo(1)
        assertThat(database.chatTurnDao().getAll()).isEmpty()
        assertThat(JSONObject(userData.exportJson()).getJSONArray("coachTurns").length()).isZero()
    }

    @Test
    fun `deletes activities, profile, check-ins, metrics and plans`(): Unit = runBlocking {
        seedEverything()

        val deletion = userData.deleteAllData()

        assertThat(deletion.activities).isEqualTo(1)
        assertThat(deletion.checkIns).isEqualTo(1)
        assertThat(deletion.metrics).isEqualTo(1)
        assertThat(deletion.plans).isEqualTo(1)
        assertThat(deletion.prescriptions).isEqualTo(1)
        assertThat(deletion.executions).isEqualTo(1)
        assertThat(deletion.planRevisions).isEqualTo(1)
        assertThat(deletion.raceEvents).isEqualTo(1)
        assertThat(deletion.coachTurns).isEqualTo(1)
        assertThat(deletion.profileDeleted).isTrue()
        assertThat(deletion.removedAnything).isTrue()
        assertThat(database.activityDao().getAllIncludingDeleted()).isEmpty()
        assertThat(database.importJobDao().getAll()).isEmpty()
        assertThat(database.profileDao().get()).isNull()
        assertThat(database.dailyCheckInDao().getAll()).isEmpty()
        assertThat(database.dailyMetricsDao().getAll()).isEmpty()
        assertThat(database.trainingPlanDao().getAllPlans()).isEmpty()
        assertThat(database.trainingPlanDao().getAllSessions()).isEmpty()
        assertThat(database.weeklyPlanRevisionDao().getAll()).isEmpty()
        assertThat(database.sessionExecutionDao().getAll()).isEmpty()
        assertThat(database.dailyPrescriptionDao().getAll()).isEmpty()
        assertThat(database.raceEventDao().getAll()).isEmpty()
        assertThat(database.chatTurnDao().getAll()).isEmpty()
    }

    @Test
    fun `export keeps missing weather values as null`(): Unit = runBlocking {
        val validAt = Instant.parse("2026-11-02T15:00:00Z")
        database.weatherSnapshotDao().replace(
            listOf(
                WeatherSnapshotEntity(
                    locationKey = "-5.79,-35.21",
                    validAtEpochSec = validAt.epochSecond,
                    fetchedAtEpochSec = clock.instant().epochSecond,
                    temperatureC = null,
                    dewPointC = null,
                    apparentTemperatureC = null,
                    relativeHumidityPct = null,
                    precipitationProbabilityPct = null,
                    weatherCode = null,
                    windSpeedKph = null,
                    source = "OPEN_METEO",
                    timezone = "America/Fortaleza",
                ),
            ),
        )

        val weather = JSONObject(userData.exportJson()).getJSONArray("weatherSnapshots").getJSONObject(0)

        assertThat(weather.getString("validAt")).isEqualTo(validAt.toString())
        assertThat(weather.isNull("temperatureC")).isTrue()
        assertThat(weather.isNull("dewPointC")).isTrue()
        assertThat(weather.isNull("apparentTemperatureC")).isTrue()
        assertThat(weather.isNull("relativeHumidityPct")).isTrue()
        assertThat(weather.isNull("precipitationProbabilityPct")).isTrue()
        assertThat(weather.isNull("weatherCode")).isTrue()
        assertThat(weather.isNull("windSpeedKph")).isTrue()
    }

    @Test
    fun `export contains day preferences`(): Unit = runBlocking {
        profiles.saveProfile(
            profile().copy(
                dayPreferences = com.meucoach.core.model.SessionDayPreferences(
                    longRunDay = java.time.DayOfWeek.MONDAY,
                    qualityDays = setOf(java.time.DayOfWeek.WEDNESDAY),
                ),
                recentRunningProblem = true,
            ),
        )

        val exported = JSONObject(userData.exportJson()).getJSONObject("profile")
        val prefs = exported.getJSONObject("dayPreferences")

        assertThat(prefs.getString("longRunDay")).isEqualTo("MONDAY")
        assertThat(prefs.getJSONArray("qualityDays").getString(0)).isEqualTo("WEDNESDAY")
        assertThat(exported.getBoolean("recentRunningProblem")).isTrue()
    }

    @Test
    fun `deleteAllData erases the weather cache`(): Unit = runBlocking {
        database.weatherSnapshotDao().replace(
            listOf(
                WeatherSnapshotEntity(
                    locationKey = "-5.79,-35.21",
                    validAtEpochSec = clock.instant().epochSecond,
                    fetchedAtEpochSec = clock.instant().epochSecond,
                    temperatureC = 31.0,
                    dewPointC = 23.0,
                    apparentTemperatureC = 35.0,
                    relativeHumidityPct = 70.0,
                    precipitationProbabilityPct = 10.0,
                    weatherCode = 1,
                    windSpeedKph = 12.0,
                    source = "OPEN_METEO",
                    timezone = "America/Fortaleza",
                ),
            ),
        )

        val deletion = userData.deleteAllData()

        assertThat(deletion.weatherSnapshots).isEqualTo(1)
        assertThat(deletion.removedAnything).isTrue()
        assertThat(database.weatherSnapshotDao().getAll()).isEmpty()
    }

    @Test
    fun `resets the health connect watermark when deleting everything`(): Unit = runBlocking {
        healthStore.markSynced(Instant.parse("2026-11-02T12:00:00Z"), LocalDate.of(2026, 11, 2))
        seedEverything()

        userData.deleteAllData()

        assertThat(healthStore.lastSyncedDate()).isNull()
    }

    @Test
    fun `export carries the answered pain report and reset removes it`(): Unit = runBlocking {
        checkIns.save(
            DailyCheckIn(
                date = monday,
                sleepQuality = 4,
                fatigue = 2,
                soreness = 2,
                stress = 2,
                painLevel0to10 = 7,
                gaitAltered = true,
                painWorseNextDay = false,
            ),
        )

        val exported = JSONObject(userData.exportJson())
            .getJSONArray("checkIns").getJSONObject(0)
        assertThat(exported.getInt("painLevel0to10")).isEqualTo(7)
        assertThat(exported.getBoolean("gaitAltered")).isTrue()
        assertThat(exported.getBoolean("painWorseNextDay")).isFalse()

        val deletion = userData.deleteAllData()
        assertThat(deletion.checkIns).isEqualTo(1)
        assertThat(JSONObject(userData.exportJson()).getJSONArray("checkIns").length()).isZero()
    }

    @Test
    fun `reports an empty deletion when there is nothing stored`(): Unit = runBlocking {
        val deletion = userData.deleteAllData()

        assertThat(deletion.removedAnything).isFalse()
        assertThat(JSONObject(userData.exportJson()).getJSONArray("activities").length()).isZero()
    }

    private suspend fun seedEverything() {
        profiles.saveProfile(profile())
        checkIns.save(
            DailyCheckIn(
                date = monday,
                sleepQuality = 4,
                fatigue = 2,
                soreness = 2,
                stress = 2,
                heatLevel = HeatLevel.HOT,
            ),
        )
        metrics.saveAll(
            listOf(
                DailyMetrics(
                    date = monday,
                    sleepDurationMin = 450,
                    restingHeartRate = 58.0,
                    hrvRmssdMs = 62.0,
                    spo2Avg = 97.0,
                ),
            ),
        )
        plans.saveWeek(plan())
        database.weeklyPlanRevisionDao().insert(planRevision())
        prescriptions.append(prescription())
        val saved = activities.saveImportedActivity(
            activity().copy(sourceId = "serial-123", deviceName = "Amazfit Balance"),
            sourceFileSha256 = "file-sha",
            rawFilePath = "imports/activity.fit",
            warnings = listOf("O arquivo não trouxe a identificação do relógio."),
        ) as SaveActivityResult.Saved
        database.importJobDao().insert(com.meucoach.core.data.db.testJob(saved.id))
        SessionExecutionRepository(database, clock).recordActivityExecution(
            plannedSessionId = "2026-11-02-2026-11-02",
            activityId = saved.id,
            startedAt = Instant.parse("2026-11-02T10:00:00Z"),
            durationSec = 1_800,
            distanceM = 5_000.0,
        )
        val race = events.create(
            NewRaceEvent(
                distance = RaceDistance.TEN_K,
                targetDate = monday.plusDays(20),
                targetTimeSec = 3_600,
            ),
        ) as RaceEventOutcome.Saved
        events.cancel(race.event.id)
        database.chatTurnDao().insert(
            ChatTurnEntity(
                id = "message-message-1",
                role = "COACH",
                title = "Foco",
                body = "Vamos manter os 30 min.",
                bulletsJson = "[\"Base\"]",
                origin = "EXPLAIN",
                inputsHash = "coach-hash",
                weekStart = null,
                createdAt = clock.millis(),
                expiresAt = clock.millis() + 90L * 24 * 60 * 60 * 1000,
            ),
        )
        database.weatherSnapshotDao().replace(
            listOf(
                WeatherSnapshotEntity(
                    locationKey = "-5.79,-35.21",
                    validAtEpochSec = clock.instant().epochSecond,
                    fetchedAtEpochSec = clock.instant().epochSecond,
                    temperatureC = 31.0,
                    dewPointC = 23.0,
                    apparentTemperatureC = 35.0,
                    relativeHumidityPct = 70.0,
                    precipitationProbabilityPct = 10.0,
                    weatherCode = 1,
                    windSpeedKph = 12.0,
                    source = "OPEN_METEO",
                    timezone = "America/Fortaleza",
                ),
            ),
        )
    }

    private fun planRevision() = com.meucoach.core.data.db.entity.WeeklyPlanRevisionEntity(
        id = "2026-11-02-v2",
        weekStart = monday.toString(),
        fromVersion = 1,
        toVersion = 2,
        fromInputsHash = null,
        toInputsHash = "inputs-2",
        fromAvailabilityHash = null,
        toAvailabilityHash = "availability-2",
        generatorVersion = "weekly-plan-v1",
        previousPlanJson = JSONObject().put("version", 1).toString(),
        replacedSessionsJson = JSONArray().put(JSONObject()).put(JSONObject()).toString(),
        trigger = "USER_REQUEST",
        reason = "Revisão pedida por você.",
        ruleIdsJson = "[\"R-PLAN-03\"]",
        evidenceIdsJson = "[\"EV-PFITZINGER-2008\"]",
        confidence = DataConfidence.MEDIUM,
        createdAt = clock.millis(),
    )

    private fun profile() = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        restingHeartRate = 58,
        maxHeartRateObserved = 187,
        thresholdPace = Pace.fromSecondsPerKm(360),
        timezone = "America/Sao_Paulo",
        weeklyAvailability = WeeklyAvailability(
            mapOf(
                java.time.DayOfWeek.MONDAY to 40,
                java.time.DayOfWeek.WEDNESDAY to 50,
            ),
        ),
        goal = com.meucoach.core.model.TrainingGoal(
            type = com.meucoach.core.model.GoalType.GENERAL_FITNESS,
        ),
    )

    private fun activity() = ImportedActivity(
        source = ActivitySource.FIT,
        sport = Sport.RUNNING,
        startTime = Instant.parse("2026-11-02T10:00:00Z"),
        durationSec = 1_800,
        distanceM = 5_000.0,
        averageHeartRate = 150,
        averagePace = Pace.fromSecondsPerKm(360),
    )

    private fun prescription() = com.meucoach.core.domain.prescription.DailyPrescription(
        date = monday,
        plannedSessionId = "2026-11-02-2026-11-02",
        plannedType = WorkoutType.EASY,
        plannedTitle = "Rodagem",
        plannedDurationMin = 40,
        prescribedType = WorkoutType.EASY,
        title = "Rodagem",
        prescribedDurationMin = 40,
        targets = com.meucoach.core.domain.prescription.PrescriptionTargets(
            zone = "Z2",
            rpe = 4,
            primary = com.meucoach.core.domain.prescription.TargetKind.RPE,
        ),
        adjustment = com.meucoach.core.domain.prescription.PrescriptionAdjustment.KEEP,
        rationale = "Plano mantido.",
        ruleIds = listOf("R-ZONE-01", "R-PRESC-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
        confidence = DataConfidence.MEDIUM,
        engineVersion = "daily-prescription-v1",
        inputsHash = "hash-1",
    )

    private fun qualityPlan() = WeeklyPlan(
        weekStart = monday,
        sessions = listOf(
            PlannedSession(
                date = monday,
                type = WorkoutType.QUALITY,
                title = "Fartlek leve",
                durationMin = 40,
                rationale = "Oportunidade estrutural; o dia confirma.",
                ruleIds = listOf("R-PLAN-02", "R-PER-03"),
                evidenceIds = listOf("EV-SEILER-2010", "EV-DANIELS-2014"),
                qualityKind = com.meucoach.core.domain.prescription.QualityKind.FARTLEK,
                planDecision = com.meucoach.core.domain.prescription.PlanDecision(
                    reason = com.meucoach.core.domain.prescription.PlanDecisionReason.QUALITY_OPPORTUNITY,
                    detail = "Oportunidade estrutural da semana.",
                ),
                structure = com.meucoach.core.domain.prescription.WorkoutStructure(
                    version = 1,
                    warmupMin = 10,
                    blocks = listOf(
                        com.meucoach.core.domain.prescription.WorkoutBlock(
                            kind = com.meucoach.core.domain.prescription.BlockKind.WORK,
                            repetitions = 5,
                            workSec = 180,
                            recoverySec = 120,
                            target = "I",
                        ),
                    ),
                    cooldownMin = 5,
                    totalMin = 40,
                ),
            ),
        ),
        weeklyMinutes = 40,
        longRunMinutes = null,
        qualityCount = 1,
        rationale = "Qualidade planejada; o dia confirma.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-02", "R-PER-03"),
        evidenceIds = listOf("EV-SEILER-2010", "EV-DANIELS-2014"),
    )

    private fun downgradedPrescription() = com.meucoach.core.domain.prescription.DailyPrescription(
        date = monday,
        plannedSessionId = "2026-11-02-2026-11-02",
        plannedType = WorkoutType.QUALITY,
        plannedTitle = "Fartlek leve",
        plannedDurationMin = 40,
        prescribedType = WorkoutType.EASY,
        title = "Rodagem leve",
        prescribedDurationMin = 30,
        targets = com.meucoach.core.domain.prescription.PrescriptionTargets(
            primary = com.meucoach.core.domain.prescription.TargetKind.RPE,
        ),
        adjustment = com.meucoach.core.domain.prescription.PrescriptionAdjustment.DOWNGRADE,
        rationale = "Planejado: Fartlek leve (40 min). Hoje: fácil.",
        ruleIds = listOf("R-PRESC-02", "R-READY-06"),
        evidenceIds = listOf("EV-SAW-2016"),
        confidence = DataConfidence.MEDIUM,
        engineVersion = "daily-prescription-v1",
        inputsHash = "hash-2",
        qualityBlockReason = com.meucoach.core.domain.prescription.QualityBlockReason.SUBJECTIVE_MISSING,
        decisionDetail = "check-in subjetivo de hoje ainda não foi respondido",
        unlockHint = "Faça o check-in de hoje para liberar o treino forte.",
    )

    private fun plan() = WeeklyPlan(
        weekStart = monday,
        sessions = listOf(
            PlannedSession(
                date = monday,
                type = WorkoutType.EASY,
                title = "Rodagem",
                durationMin = 40,
                rationale = "Base.",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
            ),
            PlannedSession(
                date = monday.plusDays(5),
                type = WorkoutType.LONG,
                title = "Longão",
                durationMin = 60,
                rationale = "Longo.",
                ruleIds = listOf("R-PLAN-03"),
                evidenceIds = listOf("EV-PFITZINGER-2008"),
            ),
        ),
        weeklyMinutes = 100,
        longRunMinutes = 60,
        qualityCount = 0,
        rationale = "Sem progressão até existir histórico.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-03"),
        evidenceIds = listOf("EV-PFITZINGER-2008"),
    )
}
