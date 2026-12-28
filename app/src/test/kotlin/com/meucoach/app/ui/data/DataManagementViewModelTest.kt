package com.meucoach.app.ui.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.meucoach.app.data.DataResetResult
import com.meucoach.app.data.DataResetter
import com.meucoach.app.data.TrashPurgeCleanup
import com.meucoach.app.firstrun.FirstRunMetricsStore
import com.meucoach.app.importer.ImportStaging
import com.meucoach.app.story.ArtPhotoRecord
import com.meucoach.app.story.ArtPhotoStore
import com.meucoach.app.story.PhotoFilmExportFailureStore
import com.meucoach.app.story.StoryExportFailureStore
import com.meucoach.app.time.FakeTimeProvider
import com.meucoach.app.ui.tutorial.TutorialStore
import com.meucoach.app.weather.WeatherOptInStore
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.db.entity.ChatTurnEntity
import com.meucoach.core.data.db.entity.WeatherSnapshotEntity
import com.meucoach.core.data.health.HealthSyncStore
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.UserDataRepository
import com.meucoach.core.data.start.StartToRunStore
import com.meucoach.core.data.weather.WeatherApi
import com.meucoach.core.data.weather.WeatherFetchResult
import com.meucoach.core.data.weather.WeatherRepository
import com.meucoach.core.data.weather.WeatherRequest
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtPhotoRef
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sex
import com.meucoach.core.model.Sport
import com.meucoach.core.model.TriageResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.assertj.core.api.Assertions.assertThat
import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DataManagementViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var database: MeuCoachDatabase
    private lateinit var userData: UserDataRepository
    private lateinit var activities: ActivityRepository
    private lateinit var profiles: ProfileRepository
    private lateinit var weatherOptIn: WeatherOptInStore
    private lateinit var weatherRepository: WeatherRepository
    private lateinit var weatherApi: CountingWeatherApi
    private lateinit var staging: ImportStaging
    private lateinit var artPhotoStore: ArtPhotoStore
    private lateinit var trashCleanup: TrashPurgeCleanup
    private lateinit var firstRunMetrics: FirstRunMetricsStore
    private lateinit var startToRun: StartToRunStore
    private lateinit var tutorial: TutorialStore
    private lateinit var viewModel: DataManagementViewModel
    private val clock = Clock.fixed(Instant.parse("2026-11-03T12:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        context = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        File(context.filesDir, ArtPhotoStore.DIRECTORY).deleteRecursively()
        artPhotoStore = ArtPhotoStore(context)
        database =
            Room
                .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        userData = UserDataRepository(
            database,
            HealthSyncStore(context, prefsName = "data-management-${System.nanoTime()}"),
            clock,
        )
        firstRunMetrics = FirstRunMetricsStore(
            context,
            clock,
            prefsName = "data-management-metrics-${System.nanoTime()}",
        )
        activities = ActivityRepository(
            database = database,
            clock = clock,
            zoneId = ZoneId.of("America/Sao_Paulo"),
            idGenerator = { "activity-1" },
        )
        profiles = ProfileRepository(database, clock)
        weatherOptIn = WeatherOptInStore(context, prefsName = "data-management-weather-${System.nanoTime()}")
        weatherApi = CountingWeatherApi()
        weatherRepository = WeatherRepository(weatherApi, database.weatherSnapshotDao(), weatherOptIn, clock)
        staging = ImportStaging(context)
        trashCleanup = TrashPurgeCleanup(
            artPhotos = artPhotoStore,
            staging = staging,
            workManager = WorkManager.getInstance(context),
            storyFailures = StoryExportFailureStore(context),
            photoFilmFailures = PhotoFilmExportFailureStore(context),
        )
        startToRun = StartToRunStore(context)
        runBlocking { startToRun.reset() }
        tutorial = TutorialStore(
            context,
            clock = clock,
            prefsName = "data-management-tutorial-${System.nanoTime()}",
        )
        viewModel = DataManagementViewModel(
            userData = userData,
            activities = activities,
            profiles = profiles,
            weather = weatherRepository,
            weatherOptIn = weatherOptIn,
            trashCleanup = trashCleanup,
            resetCoordinator = object : DataResetter {
                override suspend fun reset() = DataResetResult(
                    deletion = userData.deleteAllData(),
                    epoch = "epoch-test",
                )
            },
            firstRunMetrics = firstRunMetrics,
            startToRun = startToRun,
            tutorial = tutorial,
            context = context,
            timeProvider = FakeTimeProvider(clock.instant(), ZoneOffset.UTC),
        )
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `exports the backup to the chosen document`(): Unit = runBlocking {
        seedProfileAndActivity()
        val file = File(context.cacheDir, "backup.json").apply { delete() }

        viewModel.export(Uri.fromFile(file))

        val state = viewModel.uiState.first { !it.isExporting }
        assertThat(state.error).isNull()
        assertThat(state.message).contains("Backup exportado")
        val export = JSONObject(file.readText())
        assertThat(export.getJSONArray("activities").length()).isEqualTo(1)
        assertThat(export.getJSONObject("profile").getString("id")).isEqualTo("athlete-1")
        assertThat(export.has("firstRun")).isTrue()
    }

    @Test
    fun `export includes the start phase and local preferences`(): Unit = runBlocking {
        seedProfileAndActivity()
        startToRun.start(LocalDate.of(2026, 11, 2), TriageResult.POSITIVE)
        weatherOptIn.setEnabled(true)
        tutorial.markIntroDone()
        val file = File(context.cacheDir, "backup-local-state.json").apply { delete() }

        viewModel.export(Uri.fromFile(file))

        val state = viewModel.uiState.first { !it.isExporting }
        assertThat(state.error).isNull()
        val localState = JSONObject(file.readText()).getJSONObject("localState")
        val start = localState.getJSONObject("startToRun")
        assertThat(start.getString("stage")).isEqualTo("START_TO_RUN")
        assertThat(start.getInt("week")).isEqualTo(1)
        assertThat(start.getString("weekStartedOn")).isEqualTo("2026-11-02")
        assertThat(start.getString("triageResult")).isEqualTo("POSITIVE")
        assertThat(start.getBoolean("graduated")).isFalse()
        assertThat(start.get("graduatedOn")).isEqualTo(JSONObject.NULL)
        assertThat(localState.getJSONObject("weather").getBoolean("enabled")).isTrue()
        assertThat(localState.getJSONObject("tutorial").getBoolean("introDone")).isTrue()
    }

    @Test
    fun `export includes graduatedOn after graduation`(): Unit = runBlocking {
        seedProfileAndActivity()
        val graduatedOn = LocalDate.of(2026, 11, 30)
        startToRun.start(LocalDate.of(2026, 9, 7), TriageResult.CLEAR)
        startToRun.graduate(graduatedOn)
        val file = File(context.cacheDir, "backup-graduated.json").apply { delete() }

        viewModel.export(Uri.fromFile(file))

        val state = viewModel.uiState.first { !it.isExporting }
        assertThat(state.error).isNull()
        val start = JSONObject(file.readText()).getJSONObject("localState").getJSONObject("startToRun")
        assertThat(start.getBoolean("graduated")).isTrue()
        assertThat(start.getString("graduatedOn")).isEqualTo("2026-11-30")
    }

    @Test
    fun `reports a write failure without crashing`(): Unit = runBlocking {
        seedProfileAndActivity()
        val directory = File(context.cacheDir, "not-a-file").apply { mkdirs() }

        viewModel.export(Uri.fromFile(directory))

        val state = viewModel.uiState.first { !it.isExporting }
        assertThat(state.message).isNull()
        assertThat(state.error).isNotNull()
    }

    @Test
    fun `deletes everything and summarizes what was removed`(): Unit = runBlocking {
        seedProfileAndActivity()

        viewModel.deleteAllData()

        val state = viewModel.uiState.first { !it.isDeleting }
        assertThat(state.message)
            .isEqualTo(
                "Dados apagados deste aparelho: 1 corrida, 0 check-ins, " +
                    "0 dias de métricas e 0 planos. O app volta para a configuração inicial.",
            )
        assertThat(database.activityDao().getAllIncludingDeleted()).isEmpty()
        assertThat(database.profileDao().get()).isNull()
    }

    @Test
    fun `deletion reports the coach memory when it exists`(): Unit = runBlocking {
        seedProfileAndActivity()
        database.chatTurnDao().insert(
            ChatTurnEntity(
                id = "message-1",
                role = "COACH",
                title = "Foco",
                body = "Vamos manter os 30 min.",
                bulletsJson = "[]",
                origin = "EXPLAIN",
                inputsHash = "hash-1",
                weekStart = null,
                createdAt = clock.millis(),
                expiresAt = clock.millis() + 90L * 24 * 60 * 60 * 1000,
            ),
        )

        viewModel.deleteAllData()

        val state = viewModel.uiState.first { !it.isDeleting }
        assertThat(state.message).contains(
            "O histórico do Coach também foi apagado (1 turno).",
        )
        assertThat(database.chatTurnDao().getAll()).isEmpty()
    }

    @Test
    fun `lists, restores and permanently deletes trash items`(): Unit = runBlocking {
        val activityId = seedProfileAndActivity()
        val photo = seedArtPhoto(activityId)
        activities.deleteActivity(activityId)

        val trash = viewModel.uiState.first { it.trash.isNotEmpty() }.trash.single()
        assertThat(trash.id).isEqualTo(activityId)
        assertThat(trash.daysRemaining).isEqualTo(7)
        // ADR 0109: the photo/art stays while the activity is in the trash.
        assertThat(artPhotoStore.photoFile(photo.photoId)).exists()
        assertThat(artPhotoStore.loadSnapshot(activityId).record.photo).isEqualTo(photo)

        viewModel.restoreActivity(activityId)
        viewModel.uiState.first { it.trash.isEmpty() }
        assertThat(database.activityDao().findById(activityId)).isNotNull
        assertThat(artPhotoStore.loadSnapshot(activityId).record.photo).isEqualTo(photo)

        activities.deleteActivity(activityId)
        viewModel.uiState.first { it.trash.isNotEmpty() }
        viewModel.deletePermanently(activityId)
        viewModel.uiState.first {
            it.trash.isEmpty() && it.message == "Atividade apagada definitivamente."
        }

        assertThat(database.activityDao().findByIdIncludingDeleted(activityId)).isNull()
        // The definitive purge removes the photo/art kept during the trash window.
        assertThat(artPhotoStore.photoFile(photo.photoId)).doesNotExist()
        assertThat(artPhotoStore.metadataFile(activityId)).doesNotExist()
        assertThat(artPhotoStore.loadSnapshot(activityId).record.photo).isNull()
    }

    @Test
    fun `permanent delete clears photo film failures for the purged activity`(): Unit = runBlocking {
        val activityId = seedProfileAndActivity()
        seedArtPhoto(activityId)
        val filmFailures = PhotoFilmExportFailureStore(context)
        filmFailures.saveFailure(activityId, "erro")
        activities.deleteActivity(activityId)
        viewModel.uiState.first { it.trash.isNotEmpty() }

        viewModel.deletePermanently(activityId)
        viewModel.uiState.first {
            it.trash.isEmpty() && it.message == "Atividade apagada definitivamente."
        }

        assertThat(filmFailures.messageFor(activityId)).isNull()
    }

    @Test
    fun `trash shows a dash when the activity has no distance`(): Unit = runBlocking {
        val activityId = seedProfileAndActivity(distanceM = null)
        activities.deleteActivity(activityId)

        val trash = viewModel.uiState.first { it.trash.isNotEmpty() }.trash.single()

        assertThat(trash.detail).startsWith("— · 30:00 · apagada em ")
        assertThat(trash.detail).doesNotContain("0,00 km")
    }

    @Test
    fun `default export excludes trash and the toggle includes it`(): Unit = runBlocking {
        val activityId = seedProfileAndActivity()
        activities.deleteActivity(activityId)
        val file = File(context.cacheDir, "backup.json").apply { delete() }

        viewModel.export(Uri.fromFile(file))
        viewModel.uiState.first { !it.isExporting && it.message != null }
        val default = JSONObject(file.readText())
        assertThat(default.getJSONArray("activities").length()).isZero()

        viewModel.toggleIncludeTrash()
        viewModel.export(Uri.fromFile(file))
        viewModel.uiState.first { !it.isExporting && it.message != null }
        val complete = JSONObject(file.readText())
        assertThat(complete.getJSONArray("activities").length()).isEqualTo(1)
    }

    @Test
    fun `weather opt-in is off by default and enabling it never fetches`(): Unit = runBlocking {
        seedProfileAndActivity()
        val ready = viewModel.uiState.first { it.weatherCanEnable }

        assertThat(ready.weatherEnabled).isFalse()
        assertThat(weatherOptIn.isEnabled()).isFalse()

        viewModel.setWeatherEnabled(true)

        assertThat(viewModel.uiState.value.weatherEnabled).isTrue()
        assertThat(weatherOptIn.isEnabled()).isTrue()
        assertThat(weatherApi.calls).isZero()
    }

    @Test
    fun `disabling weather clears the cached forecast`(): Unit = runBlocking {
        seedProfileAndActivity()
        weatherOptIn.setEnabled(true)
        database.weatherSnapshotDao().replace(listOf(weatherEntity()))
        viewModel.uiState.first { it.weatherEnabled && it.weatherCanEnable }

        viewModel.setWeatherEnabled(false)
        val state = viewModel.uiState.first { !it.isWeatherBusy }

        assertThat(state.weatherEnabled).isFalse()
        assertThat(weatherOptIn.isEnabled()).isFalse()
        assertThat(database.weatherSnapshotDao().getAll()).isEmpty()
        assertThat(weatherApi.calls).isZero()
    }

    @Test
    fun `refuses the weather opt-in without a city`(): Unit = runBlocking {
        viewModel.setWeatherEnabled(true)

        assertThat(weatherOptIn.isEnabled()).isFalse()
        assertThat(viewModel.uiState.value.weatherEnabled).isFalse()
        assertThat(weatherApi.calls).isZero()
    }

    private suspend fun seedArtPhoto(activityId: String): ArtPhotoRef {
        val photoId = java.util.UUID.randomUUID().toString()
        val bitmap = Bitmap.createBitmap(8, 6, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.RED)
        val file = artPhotoStore.photoFile(photoId)
        file.parentFile?.mkdirs()
        file.outputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output))
        }
        bitmap.recycle()
        val ref = ArtPhotoRef(photoId = photoId, activityId = activityId)
        artPhotoStore.save(activityId, ArtPhotoRecord(ArtBackgroundMode.PHOTO, ref))
        return ref
    }

    private fun weatherEntity() = WeatherSnapshotEntity(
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
        timezone = "America/Sao_Paulo",
    )

    private class CountingWeatherApi : WeatherApi {
        var calls = 0
            private set

        override suspend fun forecast(request: WeatherRequest): WeatherFetchResult {
            calls += 1
            return WeatherFetchResult.Unavailable
        }
    }

    private suspend fun seedProfileAndActivity(distanceM: Double? = 5_000.0): String {
        ProfileRepository(database, clock).saveProfile(
            AthleteProfile(
                id = "athlete-1",
                birthDate = LocalDate.of(1988, 1, 1),
                sex = Sex.MALE,
                timezone = "America/Sao_Paulo",
                city = "Natal",
            ),
        )
        ActivityRepository(
            database = database,
            clock = clock,
            zoneId = ZoneId.of("America/Sao_Paulo"),
            idGenerator = { "activity-1" },
        ).saveImportedActivity(
            ImportedActivity(
                source = ActivitySource.FIT,
                sport = Sport.RUNNING,
                startTime = Instant.parse("2026-11-02T10:00:00Z"),
                durationSec = 1_800,
                distanceM = distanceM,
                averagePace = distanceM?.let { Pace.fromSecondsPerKm(360) },
            ),
        )
        return "activity-1"
    }
}
