package com.meucoach.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.meucoach.app.importer.ImportStaging
import com.meucoach.app.story.ArtPhotoRecord
import com.meucoach.app.story.ArtPhotoStore
import com.meucoach.app.story.PhotoFilmExportCoordinator
import com.meucoach.app.story.PhotoFilmExportFailureStore
import com.meucoach.app.story.StoryExportCoordinator
import com.meucoach.app.story.StoryExportFailureStore
import com.meucoach.app.time.FakeTimeProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtPhotoRef
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.Sex
import com.meucoach.core.model.Sport
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit

/**
 * Daily purge (ADR 0025) removes the photo/art kept while the activity sat in
 * the trash (ADR 0109), clears export failure markers and cancels leftover
 * unique work for the purged activity.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TrashPurgeWorkerTest {
    private lateinit var context: Context
    private lateinit var database: MeuCoachDatabase
    private lateinit var activities: ActivityRepository
    private lateinit var profiles: ProfileRepository
    private lateinit var artPhotos: ArtPhotoStore
    private lateinit var storyFailures: StoryExportFailureStore
    private lateinit var photoFilmFailures: PhotoFilmExportFailureStore
    private lateinit var cleanup: TrashPurgeCleanup
    private lateinit var workManager: WorkManager
    private lateinit var timeProvider: FakeTimeProvider
    private var nextId = "activity-1"
    private val clock = Clock.fixed(Instant.parse("2026-12-28T12:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        workManager = WorkManager.getInstance(context)
        File(context.filesDir, ArtPhotoStore.DIRECTORY).deleteRecursively()
        artPhotos = ArtPhotoStore(context)
        storyFailures = StoryExportFailureStore(context).also { it.clearAll() }
        photoFilmFailures = PhotoFilmExportFailureStore(context).also { it.clearAll() }
        database =
            Room
                .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        activities = ActivityRepository(
            database = database,
            clock = clock,
            zoneId = ZoneId.of("America/Sao_Paulo"),
            idGenerator = { nextId },
        )
        profiles = ProfileRepository(database = database, clock = clock)
        timeProvider = FakeTimeProvider(clock.instant(), ZoneOffset.UTC)
        cleanup = TrashPurgeCleanup(
            artPhotos = artPhotos,
            staging = ImportStaging(context),
            workManager = workManager,
            storyFailures = storyFailures,
            photoFilmFailures = photoFilmFailures,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `purges expired activity with photo work failures and leaves recent trash alone`(): Unit = runBlocking {
        profiles.saveProfile(
            AthleteProfile(
                id = "athlete-1",
                birthDate = LocalDate.of(1988, 1, 1),
                sex = Sex.MALE,
                timezone = "America/Sao_Paulo",
            ),
        )
        activities.saveImportedActivity(activity(), "sha-expired")
        val expiredPhoto = seedPhoto("activity-1")
        activities.deleteActivity("activity-1", clock.instant().minus(Duration.ofDays(8)))
        storyFailures.save("activity-1", "erro anterior")
        photoFilmFailures.saveFailure("activity-1", "erro da foto viva")
        val filmName = PhotoFilmExportCoordinator.uniqueName("activity-1")
        val storyName = StoryExportCoordinator.uniqueName("activity-1")
        enqueuePendingWork(filmName)
        enqueuePendingWork(storyName)
        assertThat(workManager.getWorkInfosForUniqueWork(filmName).get().single().state)
            .isEqualTo(WorkInfo.State.ENQUEUED)

        val result = worker().doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.success())
        assertThat(database.activityDao().findByIdIncludingDeleted("activity-1")).isNull()
        assertThat(artPhotos.photoFile(expiredPhoto.photoId)).doesNotExist()
        assertThat(artPhotos.metadataFile("activity-1")).doesNotExist()
        assertThat(artPhotos.loadSnapshot("activity-1").record.photo).isNull()
        assertThat(storyFailures.messageFor("activity-1")).isNull()
        assertThat(photoFilmFailures.messageFor("activity-1")).isNull()
        assertThat(workManager.getWorkInfosForUniqueWork(filmName).get())
            .allMatch { it.state == WorkInfo.State.CANCELLED }
        assertThat(workManager.getWorkInfosForUniqueWork(storyName).get())
            .allMatch { it.state == WorkInfo.State.CANCELLED }

        // Recent trash (two days) must keep the activity and its photo/art.
        nextId = "activity-2"
        activities.saveImportedActivity(activity(), "sha-recent")
        val recentPhoto = seedPhoto("activity-2")
        activities.deleteActivity("activity-2", clock.instant().minus(Duration.ofDays(2)))

        worker().doWork()

        assertThat(database.activityDao().findByIdIncludingDeleted("activity-2")).isNotNull
        assertThat(artPhotos.photoFile(recentPhoto.photoId)).exists()
        assertThat(artPhotos.loadSnapshot("activity-2").record.photo).isEqualTo(recentPhoto)
    }

    @Test
    fun `is a no-op without a profile`(): Unit = runBlocking {
        val result = worker().doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.success())
    }

    private suspend fun enqueuePendingWork(uniqueName: String) {
        val request: OneTimeWorkRequest = OneTimeWorkRequestBuilder<DelayWorker>()
            .setInitialDelay(1, TimeUnit.HOURS)
            .build()
        workManager.enqueueUniqueWork(uniqueName, ExistingWorkPolicy.KEEP, request).result.get()
    }

    private fun worker(): TrashPurgeWorker {
        val factory = object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters,
            ): ListenableWorker? = if (workerClassName == TrashPurgeWorker::class.java.name) {
                TrashPurgeWorker(appContext, workerParameters, profiles, activities, timeProvider, cleanup)
            } else {
                null
            }
        }
        return TestListenableWorkerBuilder<TrashPurgeWorker>(context)
            .setWorkerFactory(factory)
            .build()
    }

    private suspend fun seedPhoto(activityId: String): ArtPhotoRef {
        val photoId = java.util.UUID.randomUUID().toString()
        val bitmap = Bitmap.createBitmap(8, 6, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.RED)
        val file = artPhotos.photoFile(photoId)
        file.parentFile?.mkdirs()
        file.outputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output))
        }
        bitmap.recycle()
        val ref = ArtPhotoRef(photoId = photoId, activityId = activityId)
        artPhotos.save(activityId, ArtPhotoRecord(ArtBackgroundMode.PHOTO, ref))
        return ref
    }

    private fun activity() = ImportedActivity(
        source = ActivitySource.FIT,
        sport = Sport.RUNNING,
        startTime = Instant.parse("2026-11-05T10:00:00Z"),
        durationSec = 1_800,
        distanceM = 5_000.0,
    )
}

private class DelayWorker(appContext: Context, params: WorkerParameters) : Worker(appContext, params) {
    override fun doWork(): Result = Result.success()
}
