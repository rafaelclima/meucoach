package com.meucoach.app.story

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.Data
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.epoch.DataEpochStore
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtPhotoRef
import com.meucoach.core.domain.story.ArtRecipe
import com.meucoach.core.domain.story.StoryPlan
import com.meucoach.core.domain.story.StoryRecipe
import com.meucoach.core.model.ActivitySample
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.Sport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * WorkManager entry point of the foto viva export (ADR 0108): input validation,
 * outputData, failure/stale stores, notification and cancellation parity with
 * [StoryExportWorker].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PhotoFilmExportWorkerTest {
    private lateinit var context: Context
    private lateinit var database: MeuCoachDatabase
    private lateinit var repository: ActivityRepository
    private lateinit var failures: PhotoFilmExportFailureStore
    private lateinit var epochStore: DataEpochStore
    private lateinit var notifier: PhotoFilmNotifier
    private lateinit var photoStore: ArtPhotoStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        Shadows.shadowOf(context as android.app.Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        database =
            Room
                .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        repository =
            ActivityRepository(
                database = database,
                clock = Clock.fixed(Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC),
                zoneId = ZoneId.of("America/Sao_Paulo"),
                idGenerator = { "activity-1" },
            )
        photoStore = ArtPhotoStore(context)
        failures = PhotoFilmExportFailureStore(context)
        failures.clearAll()
        epochStore = DataEpochStore(context)
        notifier = PhotoFilmNotifier(context)
        notifier.cancelAll()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `fails without input`() = runBlocking<Unit> {
        val result = worker(Data.EMPTY, FakeExporter()).doWork()

        assertThat(result).isInstanceOf(ListenableWorker.Result.Failure::class.java)
    }

    @Test
    fun `fails when the photo record belongs to another activity`() = runBlocking<Unit> {
        val foreign = Data.Builder()
            .putString(PhotoFilmExportWorker.KEY_ACTIVITY_ID, "activity-1")
            .putString(PhotoFilmExportWorker.KEY_STORY_RECIPE_JSON, StoryRecipeCodec.encode(StoryRecipe()))
            .putString(PhotoFilmExportWorker.KEY_ART_RECIPE_JSON, ArtRecipeCodec.encode(ArtRecipe()))
            .putString(
                PhotoFilmExportWorker.KEY_PHOTO_RECORD_JSON,
                ArtPhotoCodec.encode("activity-2", photoRecord()),
            )
            .build()

        val result = worker(foreign, FakeExporter()).doWork()

        assertThat(result).isInstanceOf(ListenableWorker.Result.Failure::class.java)
    }

    @Test
    fun `completes the export and publishes the result data`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        failures.saveFailure("activity-1", "falha antiga")
        val published = PhotoStoryExport.Published(
            uri = Uri.parse("content://media/external/video/42"),
            savedToGallery = true,
            reused = true,
            coverUri = Uri.parse("content://media/external/images/43"),
        )

        val result = worker(inputData(forShare = true), FakeExporter(result = published)).doWork()

        assertThat(result).isEqualTo(
            ListenableWorker.Result.success(
                workDataOf(
                    PhotoFilmExportWorker.KEY_VIDEO_URI to "content://media/external/video/42",
                    PhotoFilmExportWorker.KEY_SAVED_TO_GALLERY to true,
                    PhotoFilmExportWorker.KEY_FOR_SHARE to true,
                    PhotoFilmExportWorker.KEY_REUSED to true,
                    PhotoFilmExportWorker.KEY_COVER_URI to "content://media/external/images/43",
                ),
            ),
        )
        assertThat(failures.messageFor("activity-1")).isNull()
        assertThat(failures.isStale("activity-1")).isFalse()
        val manager = context.getSystemService(NotificationManager::class.java)
        assertThat(Shadows.shadowOf(manager).allNotifications).isNotEmpty()
    }

    @Test
    fun `reports a missing gps plan as a definitive failure`() = runBlocking<Unit> {
        val result = worker(inputData(), FakeExporter()).doWork()

        assertThat(result).isInstanceOf(ListenableWorker.Result.Failure::class.java)
        assertThat(failures.messageFor("activity-1")).isEqualTo(StoryMessages.MISSING_GPS)
        assertThat(failures.isStale("activity-1")).isFalse()
        val manager = context.getSystemService(NotificationManager::class.java)
        assertThat(Shadows.shadowOf(manager).allNotifications).isNotEmpty()
    }

    @Test
    fun `reports a missing photo as a failure with notification`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val input = PhotoFilmExportCoordinator.buildInput(
            activityId = "activity-1",
            storyRecipe = StoryRecipe(),
            artRecipe = ArtRecipe(),
            photoRecord = ArtPhotoRecord(ArtBackgroundMode.TRANSPARENT, null),
            forShare = false,
        )

        val result = worker(input, FakeExporter()).doWork()

        assertThat(result).isInstanceOf(ListenableWorker.Result.Failure::class.java)
        assertThat(failures.messageFor("activity-1")).isEqualTo(StoryMessages.FILM_EXPORT_FAILED)
        val manager = context.getSystemService(NotificationManager::class.java)
        assertThat(Shadows.shadowOf(manager).allNotifications).isNotEmpty()
    }

    @Test
    fun `stores the exporter failure message and notifies`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")

        val result = worker(
            inputData(),
            FakeExporter(result = PhotoStoryExport.Failure("Falha específica do encoder.")),
        ).doWork()

        assertThat(result).isInstanceOf(ListenableWorker.Result.Failure::class.java)
        assertThat(failures.messageFor("activity-1")).isEqualTo("Falha específica do encoder.")
        val manager = context.getSystemService(NotificationManager::class.java)
        assertThat(Shadows.shadowOf(manager).allNotifications).isNotEmpty()
    }

    @Test
    fun `stores stale without posting a failure notification`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val manager = context.getSystemService(NotificationManager::class.java)
        val before = Shadows.shadowOf(manager).allNotifications.size

        val result = worker(inputData(), FakeExporter(result = PhotoStoryExport.Stale)).doWork()

        assertThat(result).isInstanceOf(ListenableWorker.Result.Failure::class.java)
        assertThat(failures.isStale("activity-1")).isTrue()
        assertThat(failures.messageFor("activity-1")).isNull()
        assertThat(Shadows.shadowOf(manager).allNotifications.size).isEqualTo(before)
    }

    @Test
    fun `propagates cancellation without failure or notification`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val manager = context.getSystemService(NotificationManager::class.java)
        val before = Shadows.shadowOf(manager).allNotifications.size

        val thrown = runCatching {
            worker(
                inputData(),
                FakeExporter(error = CancellationException("Foto viva cancelada.")),
            ).doWork()
        }

        assertThat(thrown.exceptionOrNull()).isInstanceOf(CancellationException::class.java)
        assertThat(failures.messageFor("activity-1")).isNull()
        assertThat(failures.isStale("activity-1")).isFalse()
        assertThat(Shadows.shadowOf(manager).allNotifications.size).isEqualTo(before)
    }

    @Test
    fun `ignores a completed export after a data reset`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val manager = context.getSystemService(NotificationManager::class.java)
        val before = Shadows.shadowOf(manager).allNotifications.size

        val result = worker(
            inputData(),
            FakeExporter(
                result = PhotoStoryExport.Published(
                    uri = Uri.parse("content://media/external/video/42"),
                    savedToGallery = true,
                    reused = false,
                ),
                onExport = { epochStore.rotate() },
            ),
        ).doWork()

        // A stale generation must not notify: success, but silent.
        assertThat(result).isEqualTo(ListenableWorker.Result.success())
        assertThat(Shadows.shadowOf(manager).allNotifications.size).isEqualTo(before)
    }

    @Test
    fun `exposes a data sync foreground info best effort`() = runBlocking<Unit> {
        val info = worker(inputData(), FakeExporter()).getForegroundInfo()

        assertThat(info.notificationId).isEqualTo(PhotoFilmNotification.PROGRESS_ID)
        assertThat(info.foregroundServiceType).isEqualTo(ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    private fun inputData(forShare: Boolean = true): Data = PhotoFilmExportCoordinator.buildInput(
        activityId = "activity-1",
        storyRecipe = StoryRecipe(),
        artRecipe = ArtRecipe(),
        photoRecord = photoRecord(),
        forShare = forShare,
    )

    private fun photoRecord(): ArtPhotoRecord = ArtPhotoRecord(
        ArtBackgroundMode.PHOTO,
        ArtPhotoRef("3f2504e0-4f89-41d3-9a0c-0305e82c3301", "activity-1"),
    )

    private fun worker(input: Data, exporter: FakeExporter, attempts: Int = 0): PhotoFilmExportWorker {
        val processor = PhotoFilmExportProcessor(
            planLoader = StoryPlanLoader(
                repository = repository,
                profiles = ProfileRepository(
                    database = database,
                    clock = Clock.fixed(Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC),
                ),
                sessions = StorySessionResolver(
                    TrainingPlanRepository(
                        database = database,
                        clock = Clock.fixed(Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC),
                    ),
                ),
            ),
            exporter = exporter,
            photoStore = photoStore,
        )
        val factory = object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters,
            ): ListenableWorker? = if (workerClassName == PhotoFilmExportWorker::class.java.name) {
                PhotoFilmExportWorker(appContext, workerParameters, processor, notifier, failures, epochStore)
            } else {
                null
            }
        }
        return TestListenableWorkerBuilder<PhotoFilmExportWorker>(context)
            .setWorkerFactory(factory)
            .setInputData(input)
            .setRunAttemptCount(attempts)
            .build()
    }

    private class FakeExporter(
        private val result: PhotoStoryExport? = null,
        private val error: Throwable? = null,
        private val onExport: () -> Unit = {},
    ) : PhotoStoryExporter {
        override suspend fun export(
            plan: StoryPlan,
            localDate: LocalDate?,
            recipe: ArtRecipe,
            activityId: String,
            forShare: Boolean,
            onProgress: suspend (progress: Float) -> Unit,
            currentRecipe: suspend () -> ArtRecipe,
        ): PhotoStoryExport {
            onExport()
            error?.let { throw it }
            onProgress(0.5f)
            onProgress(1f)
            return result ?: PhotoStoryExport.Failure(StoryMessages.FILM_EXPORT_FAILED)
        }

        override suspend fun invalidate() = Unit
    }

    private fun gpsActivity() = ImportedActivity(
        source = ActivitySource.GPX,
        sport = Sport.RUNNING,
        startTime = Instant.parse("2026-10-24T08:17:10Z"),
        durationSec = 720,
        distanceM = 2_000.0,
        calories = 140,
        samples = listOf(
            ActivitySample(offsetSec = 0, latitude = -5.790, longitude = -35.210, heartRate = 145),
            ActivitySample(offsetSec = 360, latitude = -5.781, longitude = -35.210, heartRate = 150),
            ActivitySample(offsetSec = 720, latitude = -5.772, longitude = -35.210, heartRate = 155),
        ),
    )
}
