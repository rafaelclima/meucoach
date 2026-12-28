package com.meucoach.app.story

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.WorkManagerTestInitHelper
import com.google.common.util.concurrent.ListenableFuture
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtColor
import com.meucoach.core.domain.story.ArtFont
import com.meucoach.core.domain.story.ArtFormat
import com.meucoach.core.domain.story.ArtLayout
import com.meucoach.core.domain.story.ArtPhotoCrop
import com.meucoach.core.domain.story.ArtPhotoRef
import com.meucoach.core.domain.story.ArtRecipe
import com.meucoach.core.domain.story.ArtScrimMode
import com.meucoach.core.domain.story.ArtTemplate
import com.meucoach.core.domain.story.StoryDuration
import com.meucoach.core.domain.story.StoryExtra
import com.meucoach.core.domain.story.StoryRecipe
import com.meucoach.core.domain.story.StoryRouteStroke
import org.assertj.core.api.Assertions.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * WorkManager wiring for the background foto viva export (ADR 0108). Worker
 * execution is covered by [PhotoFilmExportProcessorTest]/[PhotoFilmExportWorkerTest];
 * here only the request contract and the unique work policy are checked.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PhotoFilmExportCoordinatorTest {
    private lateinit var context: Context
    private lateinit var workManager: WorkManager
    private lateinit var coordinator: WorkManagerPhotoFilmExportCoordinator

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val direct = Executor { command -> command.run() }
        val configuration = Configuration.Builder()
            .setExecutor(direct)
            .setTaskExecutor(direct)
            .setWorkerFactory(PendingWorkerFactory())
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, configuration)
        workManager = WorkManager.getInstance(context)
        coordinator = WorkManagerPhotoFilmExportCoordinator(workManager)
    }

    @Test
    fun `names the work uniquely per activity`() {
        assertThat(PhotoFilmExportCoordinator.uniqueName("activity-1"))
            .isEqualTo("photo-film-export-activity-1")
        assertThat(PhotoFilmExportCoordinator.uniqueName("activity-2"))
            .isEqualTo("photo-film-export-activity-2")
    }

    @Test
    fun `builds the input with recipes photo record and share target`() {
        val storyRecipe = StoryRecipe(
            extras = listOf(StoryExtra.DATE),
            duration = StoryDuration.SEC_45,
            routeStroke = StoryRouteStroke.NEON,
        )
        val artStyle = ArtRecipe(
            format = ArtFormat.SQUARE,
            extras = listOf(StoryExtra.AVG_HR),
            font = ArtFont.ANTON,
            textColor = ArtColor.CYAN,
            routeColor = ArtColor.CORAL,
            routeStroke = StoryRouteStroke.DASHED,
            scrim = ArtScrimMode.OFF,
            layout = ArtLayout(template = ArtTemplate.BOTTOM, textScalePercent = 110),
        )
        val photo = ArtPhotoRef(
            photoId = "3f2504e0-4f89-41d3-9a0c-0305e82c3301",
            activityId = "activity-1",
            crop = ArtPhotoCrop(focusX = 0.25f, focusY = 0.75f, zoom = 2f),
        )
        val record = ArtPhotoRecord(ArtBackgroundMode.PHOTO, photo)

        val input = PhotoFilmExportCoordinator.buildInput(
            activityId = "activity-1",
            storyRecipe = storyRecipe,
            artRecipe = artStyle,
            photoRecord = record,
            forShare = true,
        )

        assertThat(input.getString(PhotoFilmExportWorker.KEY_ACTIVITY_ID)).isEqualTo("activity-1")
        assertThat(input.getBoolean(PhotoFilmExportWorker.KEY_FOR_SHARE, false)).isTrue()
        val storyJson = checkNotNull(input.getString(PhotoFilmExportWorker.KEY_STORY_RECIPE_JSON))
        val artJson = checkNotNull(input.getString(PhotoFilmExportWorker.KEY_ART_RECIPE_JSON))
        val recordJson = checkNotNull(input.getString(PhotoFilmExportWorker.KEY_PHOTO_RECORD_JSON))
        assertThat(StoryRecipeCodec.decode(storyJson)).isEqualTo(storyRecipe)
        assertThat(artJson.toByteArray().size).isLessThanOrEqualTo(StoryRecipeCodec.MAX_PAYLOAD_BYTES)
        // The style codec intentionally drops background/photo; the photo record carries them.
        assertThat(ArtRecipeCodec.decode(artJson)).isEqualTo(artStyle)
        assertThat(ArtPhotoCodec.decode(recordJson))
            .isEqualTo(ArtPhotoMetadata(activityId = "activity-1", record = record))
        assertThat(ArtPhotoCodec.decode(recordJson)?.record?.photo?.crop?.zoom).isEqualTo(2f)
    }

    @Test
    fun `enqueues tagged unique work`() {
        coordinator.enqueue(
            activityId = "activity-1",
            storyRecipe = StoryRecipe(),
            artRecipe = ArtRecipe(),
            photoRecord = photoRecord(),
            forShare = true,
        )

        val work = workManager
            .getWorkInfosForUniqueWork(PhotoFilmExportCoordinator.uniqueName("activity-1"))
            .get()
        assertThat(work).isNotEmpty
        assertThat(work.first().tags).contains(PhotoFilmExportWorker.TAG)
        assertThat(work.first().state).isIn(
            WorkInfo.State.ENQUEUED,
            WorkInfo.State.RUNNING,
            WorkInfo.State.SUCCEEDED,
            WorkInfo.State.FAILED,
        )
    }

    @Test
    fun `replaces the previous work and cancels the whole unique work`() {
        coordinator.enqueue("activity-1", StoryRecipe(), ArtRecipe(), photoRecord(), forShare = true)
        val name = PhotoFilmExportCoordinator.uniqueName("activity-1")
        val first = workManager.getWorkInfosForUniqueWork(name).get().single()
        assertThat(first.state).isIn(WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING)

        coordinator.enqueue("activity-1", StoryRecipe(), ArtRecipe(), photoRecord(), forShare = false)
        val work = workManager.getWorkInfosForUniqueWork(name).get()
        val current = work.last()
        assertThat(current.id).isNotEqualTo(first.id)
        assertThat(current.state).isIn(WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING)
        assertThat(work.filter { it.id == first.id }).allMatch { it.state == WorkInfo.State.CANCELLED }
        assertThat(work).allMatch { PhotoFilmExportWorker.TAG in it.tags }

        coordinator.cancel("activity-1")

        val cancelled = workManager.getWorkInfosForUniqueWork(name).get()
        assertThat(cancelled).allMatch { it.state == WorkInfo.State.CANCELLED }
    }

    private fun photoRecord(): ArtPhotoRecord = ArtPhotoRecord(
        ArtBackgroundMode.PHOTO,
        ArtPhotoRef(photoId = "3f2504e0-4f89-41d3-9a0c-0305e82c3301", activityId = "activity-1"),
    )

    /** Keeps the work pending so REPLACE/cancel can be asserted deterministically. */
    private class PendingWorkerFactory : WorkerFactory() {
        override fun createWorker(
            appContext: Context,
            workerClassName: String,
            workerParameters: WorkerParameters,
        ): ListenableWorker? = if (workerClassName == PhotoFilmExportWorker::class.java.name) {
            PendingWorker(appContext, workerParameters)
        } else {
            null
        }
    }

    private class PendingWorker(appContext: Context, params: WorkerParameters) : ListenableWorker(appContext, params) {
        override fun startWork(): ListenableFuture<Result> = PendingFuture()
    }

    private class PendingFuture : ListenableFuture<ListenableWorker.Result> {
        override fun addListener(listener: Runnable, executor: Executor) = Unit

        override fun cancel(mayInterruptIfRunning: Boolean): Boolean = false

        override fun isCancelled(): Boolean = false

        override fun isDone(): Boolean = false

        override fun get(): ListenableWorker.Result = throw TimeoutException("pending")

        override fun get(timeout: Long, unit: TimeUnit): ListenableWorker.Result = throw TimeoutException("pending")
    }
}
