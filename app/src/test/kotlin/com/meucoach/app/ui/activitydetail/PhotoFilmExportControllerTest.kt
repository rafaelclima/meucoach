package com.meucoach.app.ui.activitydetail

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.work.Data
import androidx.work.WorkInfo
import androidx.work.workDataOf
import com.meucoach.app.story.ArtPhotoRecord
import com.meucoach.app.story.ArtRecipeStore
import com.meucoach.app.story.PhotoFilmExportCoordinator
import com.meucoach.app.story.PhotoFilmExportFailureStore
import com.meucoach.app.story.PhotoFilmExportWorker
import com.meucoach.app.story.StoryMessages
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtPhotoRef
import com.meucoach.core.domain.story.ArtRecipe
import com.meucoach.core.domain.story.StoryExtra
import com.meucoach.core.domain.story.StoryPlanCalculator
import com.meucoach.core.domain.story.StoryRecipe
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PhotoFilmExportControllerTest {
    private lateinit var executor: ExecutorService
    private lateinit var mainDispatcher: CoroutineDispatcher
    private lateinit var scope: CoroutineScope
    private lateinit var coordinator: FakeCoordinator
    private lateinit var failures: PhotoFilmExportFailureStore
    private lateinit var artRecipeStore: ArtRecipeStore
    private lateinit var state: MutableStateFlow<ActivityDetailUiState>
    private lateinit var controller: PhotoFilmExportController
    private lateinit var updateThread: AtomicReference<String?>

    @Before
    fun setUp() {
        executor = Executors.newSingleThreadExecutor { runnable -> Thread(runnable, "film-main") }
        mainDispatcher = executor.asCoroutineDispatcher()
        scope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("meucoach_art", Context.MODE_PRIVATE).edit().clear().commit()
        val stored = ActivityDetailTestData.activity()
        val plan = checkNotNull(StoryPlanCalculator.calculate(stored.imported))
            .copy(localDate = stored.localDate)
        val recipe = ArtRecipe(
            background = ArtBackgroundMode.PHOTO,
            photo = ArtPhotoRef(
                photoId = "123e4567-e89b-12d3-a456-426614174000",
                activityId = "activity-1",
            ),
        )
        state = MutableStateFlow(
            ActivityDetailUiState(
                isLoading = false,
                activity = stored,
                storyStudio = StoryStudioUiState(
                    recipe = StoryRecipe(),
                    distanceKm = stored.imported.distanceM?.let { it / 1_000.0 },
                    plan = plan,
                    artRecipe = recipe,
                    artSaveAsDefault = false,
                ),
            ),
        )
        updateThread = AtomicReference(null)
        coordinator = FakeCoordinator()
        failures = PhotoFilmExportFailureStore(context).also { it.clearAll() }
        artRecipeStore = ArtRecipeStore(context)
        controller = newController()
        controller.observe()
    }

    @After
    fun tearDown() {
        scope.cancel()
        executor.shutdownNow()
    }

    @Test
    fun `enqueue captures a snapshot of recipes photo and share target`() = runBlocking<Unit> {
        onMain { controller.share() }
        onMain { }

        val request = coordinator.enqueued.single()
        assertThat(request.activityId).isEqualTo("activity-1")
        assertThat(request.forShare).isTrue()
        assertThat(request.storyRecipe).isEqualTo(state.value.storyStudio.recipe)
        assertThat(request.artRecipe).isEqualTo(state.value.storyStudio.artRecipe)
        assertThat(request.photoRecord)
            .isEqualTo(ArtPhotoRecord(ArtBackgroundMode.PHOTO, state.value.storyStudio.artRecipe.photo))
        assertThat(state.value.storyStudio.photoFilm)
            .isEqualTo(PhotoFilmExportUiState.Exporting(progress = 0f, forShare = true))
    }

    @Test
    fun `cancelling then starting a new export keeps the new one alive`() = runBlocking<Unit> {
        val oldId = UUID.randomUUID()
        onMain { controller.share() }
        emit(
            workInfo(
                state = WorkInfo.State.RUNNING,
                id = oldId,
                progress = workDataOf(PhotoFilmExportWorker.KEY_PROGRESS to 0.2f),
            ),
        )
        awaitFilm { (it as? PhotoFilmExportUiState.Exporting)?.progress == 0.2f }

        onMain { controller.cancel() }
        assertThat(coordinator.cancelled).contains("activity-1")
        assertThat(state.value.storyStudio.photoFilm).isEqualTo(PhotoFilmExportUiState.Idle)

        onMain { controller.share() }
        assertThat(coordinator.enqueued).hasSize(2)
        assertThat(state.value.storyStudio.photoFilm)
            .isEqualTo(PhotoFilmExportUiState.Exporting(progress = 0f, forShare = true))

        // Late progress/result of the cancelled attempt must not touch the new one.
        emit(
            workInfo(
                state = WorkInfo.State.RUNNING,
                id = oldId,
                progress = workDataOf(PhotoFilmExportWorker.KEY_PROGRESS to 0.9f),
            ),
        )
        emit(
            workInfo(
                state = WorkInfo.State.SUCCEEDED,
                id = oldId,
                outputData = publishedData("content://video/1", forShare = true),
            ),
        )
        onMain { }
        assertThat(state.value.storyStudio.photoFilm)
            .isEqualTo(PhotoFilmExportUiState.Exporting(progress = 0f, forShare = true))

        val newId = UUID.randomUUID()
        emit(
            workInfo(
                state = WorkInfo.State.RUNNING,
                id = newId,
                progress = workDataOf(PhotoFilmExportWorker.KEY_PROGRESS to 0.4f),
            ),
        )
        awaitFilm { (it as? PhotoFilmExportUiState.Exporting)?.progress == 0.4f }
        emit(
            workInfo(
                state = WorkInfo.State.SUCCEEDED,
                id = newId,
                outputData = publishedData("content://video/2", forShare = true),
            ),
        )
        val done = awaitFilm { it is PhotoFilmExportUiState.Done } as PhotoFilmExportUiState.Done
        assertThat(done.uri).isEqualTo(Uri.parse("content://video/2"))

        emit(
            workInfo(
                state = WorkInfo.State.SUCCEEDED,
                id = oldId,
                outputData = publishedData("content://video/1", forShare = true),
            ),
        )
        onMain { }
        assertThat(state.value.storyStudio.photoFilm).isEqualTo(done)
    }

    @Test
    fun `starting a new export replaces the previous one and publishes the latest`() = runBlocking<Unit> {
        val firstId = UUID.randomUUID()
        onMain { controller.share() }
        emit(
            workInfo(
                state = WorkInfo.State.RUNNING,
                id = firstId,
                progress = workDataOf(PhotoFilmExportWorker.KEY_PROGRESS to 0.1f),
            ),
        )
        awaitFilm { (it as? PhotoFilmExportUiState.Exporting)?.progress == 0.1f }

        onMain { controller.save() }
        assertThat(coordinator.enqueued.map { it.forShare }).containsExactly(true, false)
        val inFlight = state.value.storyStudio.photoFilm as PhotoFilmExportUiState.Exporting
        assertThat(inFlight.forShare).isFalse()

        val secondId = UUID.randomUUID()
        emit(
            workInfo(
                state = WorkInfo.State.RUNNING,
                id = secondId,
                progress = workDataOf(PhotoFilmExportWorker.KEY_PROGRESS to 0.3f),
            ),
        )
        awaitFilm { (it as? PhotoFilmExportUiState.Exporting)?.progress == 0.3f }
        emit(
            workInfo(
                state = WorkInfo.State.SUCCEEDED,
                id = secondId,
                outputData = publishedData("content://video/2", forShare = false),
            ),
        )
        val done = awaitFilm { it is PhotoFilmExportUiState.Done } as PhotoFilmExportUiState.Done
        assertThat(done.forShare).isFalse()
        assertThat(done.uri).isEqualTo(Uri.parse("content://video/2"))

        emit(
            workInfo(
                state = WorkInfo.State.SUCCEEDED,
                id = firstId,
                outputData = publishedData("content://video/1", forShare = true),
            ),
        )
        onMain { }
        assertThat(state.value.storyStudio.photoFilm).isEqualTo(done)
    }

    @Test
    fun `cancel returns to idle and ignores late progress and outcome`() = runBlocking<Unit> {
        val id = UUID.randomUUID()
        onMain { controller.share() }
        emit(
            workInfo(
                state = WorkInfo.State.RUNNING,
                id = id,
                progress = workDataOf(PhotoFilmExportWorker.KEY_PROGRESS to 0.4f),
            ),
        )
        awaitFilm { (it as? PhotoFilmExportUiState.Exporting)?.progress == 0.4f }

        onMain { controller.cancel() }
        assertThat(coordinator.cancelled).contains("activity-1")
        assertThat(state.value.storyStudio.photoFilm).isEqualTo(PhotoFilmExportUiState.Idle)

        emit(
            workInfo(
                state = WorkInfo.State.RUNNING,
                id = id,
                progress = workDataOf(PhotoFilmExportWorker.KEY_PROGRESS to 0.8f),
            ),
        )
        emit(
            workInfo(
                state = WorkInfo.State.SUCCEEDED,
                id = id,
                outputData = publishedData("content://video/1", forShare = true),
            ),
        )
        emit(workInfo(state = WorkInfo.State.CANCELLED, id = id))
        onMain { }
        assertThat(state.value.storyStudio.photoFilm).isEqualTo(PhotoFilmExportUiState.Idle)
    }

    @Test
    fun `progress from a background thread applies on main and preserves concurrent edits`() = runBlocking<Unit> {
        val id = UUID.randomUUID()
        onMain { controller.share() }
        updateThread.set(null)

        withContext(Dispatchers.Default) {
            coordinator.infos.value = listOf(
                workInfo(
                    state = WorkInfo.State.RUNNING,
                    id = id,
                    progress = workDataOf(PhotoFilmExportWorker.KEY_PROGRESS to 0.25f),
                ),
            )
        }
        awaitFilm { (it as? PhotoFilmExportUiState.Exporting)?.progress == 0.25f }
        assertThat(updateThread.get()).startsWith("film-main")

        onMain {
            state.update {
                it.copy(
                    storyStudio = it.storyStudio.copy(
                        artRecipe = it.storyStudio.artRecipe.copy(extras = listOf(StoryExtra.AVG_HR)),
                    ),
                )
            }
        }
        emit(
            workInfo(
                state = WorkInfo.State.RUNNING,
                id = id,
                progress = workDataOf(PhotoFilmExportWorker.KEY_PROGRESS to 0.5f),
            ),
        )
        awaitFilm { (it as? PhotoFilmExportUiState.Exporting)?.progress == 0.5f }
        val studio = state.value.storyStudio
        assertThat(studio.artRecipe.extras).containsExactly(StoryExtra.AVG_HR)
        assertThat((studio.photoFilm as PhotoFilmExportUiState.Exporting).progress).isEqualTo(0.5f)

        emit(
            workInfo(
                state = WorkInfo.State.SUCCEEDED,
                id = id,
                outputData = publishedData("content://video/1", forShare = true),
            ),
        )
        assertThat(awaitFilm { it is PhotoFilmExportUiState.Stale }).isEqualTo(PhotoFilmExportUiState.Stale)
        assertThat(failures.isStale("activity-1")).isTrue()
    }

    @Test
    fun `retry re-runs the last share target`() = runBlocking<Unit> {
        val firstId = UUID.randomUUID()
        onMain { controller.share() }
        failures.saveFailure("activity-1", StoryMessages.FILM_EXPORT_FAILED)
        emit(workInfo(state = WorkInfo.State.FAILED, id = firstId))
        val error = awaitFilm { it is PhotoFilmExportUiState.Error }
        assertThat(error).isEqualTo(PhotoFilmExportUiState.Error(StoryMessages.FILM_EXPORT_FAILED))

        onMain { controller.retry() }
        assertThat(coordinator.enqueued).hasSize(2)
        assertThat(coordinator.enqueued.last().forShare).isTrue()
        val secondId = UUID.randomUUID()
        emit(
            workInfo(
                state = WorkInfo.State.SUCCEEDED,
                id = secondId,
                outputData = publishedData("content://video/retry", forShare = true),
            ),
        )
        val done = awaitFilm { it is PhotoFilmExportUiState.Done } as PhotoFilmExportUiState.Done
        assertThat(done.forShare).isTrue()
        assertThat(done.uri).isEqualTo(Uri.parse("content://video/retry"))
    }

    @Test
    fun `retry keeps the save target`() = runBlocking<Unit> {
        val firstId = UUID.randomUUID()
        onMain { controller.save() }
        failures.saveFailure("activity-1", StoryMessages.FILM_EXPORT_FAILED)
        emit(workInfo(state = WorkInfo.State.FAILED, id = firstId))
        awaitFilm { it is PhotoFilmExportUiState.Error }

        onMain { controller.retry() }
        assertThat(coordinator.enqueued.map { it.forShare }).containsExactly(false, false)
        val secondId = UUID.randomUUID()
        emit(
            workInfo(
                state = WorkInfo.State.SUCCEEDED,
                id = secondId,
                outputData = publishedData("content://video/save", forShare = false),
            ),
        )
        val done = awaitFilm { it is PhotoFilmExportUiState.Done } as PhotoFilmExportUiState.Done
        assertThat(done.forShare).isFalse()
        assertThat(done.uri).isEqualTo(Uri.parse("content://video/save"))
    }

    @Test
    fun `editing the recipe in flight cancels the work and marks stale`() = runBlocking<Unit> {
        val id = UUID.randomUUID()
        onMain { controller.share() }
        emit(
            workInfo(
                state = WorkInfo.State.RUNNING,
                id = id,
                progress = workDataOf(PhotoFilmExportWorker.KEY_PROGRESS to 0.3f),
            ),
        )
        awaitFilm { (it as? PhotoFilmExportUiState.Exporting)?.progress == 0.3f }

        onMain { controller.onRecipeChanged() }

        assertThat(coordinator.cancelled).contains("activity-1")
        assertThat(state.value.storyStudio.photoFilm).isEqualTo(PhotoFilmExportUiState.Stale)
        emit(
            workInfo(
                state = WorkInfo.State.RUNNING,
                id = id,
                progress = workDataOf(PhotoFilmExportWorker.KEY_PROGRESS to 0.8f),
            ),
        )
        emit(
            workInfo(
                state = WorkInfo.State.SUCCEEDED,
                id = id,
                outputData = publishedData("content://video/1", forShare = true),
            ),
        )
        emit(workInfo(state = WorkInfo.State.CANCELLED, id = id))
        onMain { }
        assertThat(state.value.storyStudio.photoFilm).isEqualTo(PhotoFilmExportUiState.Stale)
    }

    @Test
    fun `editing while idle clears a previous confirmation`() = runBlocking<Unit> {
        val id = UUID.randomUUID()
        onMain { controller.share() }
        emit(
            workInfo(
                state = WorkInfo.State.SUCCEEDED,
                id = id,
                outputData = publishedData("content://video/1", forShare = true),
            ),
        )
        awaitFilm { it is PhotoFilmExportUiState.Done }

        onMain { controller.onRecipeChanged() }

        assertThat(state.value.storyStudio.photoFilm).isEqualTo(PhotoFilmExportUiState.Idle)
        assertThat(coordinator.cancelled).isEmpty()
    }

    @Test
    fun `restores in-flight and completed work from WorkManager on reopen`() = runBlocking<Unit> {
        val id = UUID.randomUUID()
        emit(
            workInfo(
                state = WorkInfo.State.RUNNING,
                id = id,
                progress = workDataOf(
                    PhotoFilmExportWorker.KEY_PROGRESS to 0.42f,
                    PhotoFilmExportWorker.KEY_FOR_SHARE to true,
                ),
            ),
        )
        val restored = awaitFilm { it is PhotoFilmExportUiState.Exporting } as PhotoFilmExportUiState.Exporting
        assertThat(restored.progress).isEqualTo(0.42f)
        assertThat(restored.forShare).isTrue()

        emit(
            workInfo(
                state = WorkInfo.State.SUCCEEDED,
                id = id,
                outputData = publishedData(
                    "content://video/9",
                    forShare = true,
                    reused = true,
                    coverUri = "content://image/8",
                ),
            ),
        )
        val done = awaitFilm { it is PhotoFilmExportUiState.Done } as PhotoFilmExportUiState.Done
        assertThat(done.uri).isEqualTo(Uri.parse("content://video/9"))
        assertThat(done.savedToGallery).isTrue()
        assertThat(done.forShare).isTrue()
        assertThat(done.reused).isTrue()
        assertThat(done.coverUri).isEqualTo(Uri.parse("content://image/8"))

        onMain { controller.consumeShare() }
        assertThat(state.value.storyStudio.photoFilm).isEqualTo(PhotoFilmExportUiState.Idle)
        // Re-emitting the same finished work must not reopen the share sheet.
        emit(
            workInfo(
                state = WorkInfo.State.SUCCEEDED,
                id = id,
                outputData = publishedData("content://video/9", forShare = true),
            ),
        )
        onMain { }
        assertThat(state.value.storyStudio.photoFilm).isEqualTo(PhotoFilmExportUiState.Idle)
    }

    @Test
    fun `restores a stale failed work as stale`() = runBlocking<Unit> {
        failures.saveStale("activity-1")

        emit(workInfo(state = WorkInfo.State.FAILED, id = UUID.randomUUID()))

        assertThat(awaitFilm { it is PhotoFilmExportUiState.Stale }).isEqualTo(PhotoFilmExportUiState.Stale)
    }

    @Test
    fun `restores a stored failure message as error`() = runBlocking<Unit> {
        failures.saveFailure("activity-1", "Falha guardada.")

        emit(workInfo(state = WorkInfo.State.FAILED, id = UUID.randomUUID()))

        val error = awaitFilm { it is PhotoFilmExportUiState.Error }
        assertThat(error).isEqualTo(PhotoFilmExportUiState.Error("Falha guardada."))
    }

    @Test
    fun `falls back to the generic message when no failure was stored`() = runBlocking<Unit> {
        emit(workInfo(state = WorkInfo.State.FAILED, id = UUID.randomUUID()))

        val error = awaitFilm { it is PhotoFilmExportUiState.Error }
        assertThat(error).isEqualTo(PhotoFilmExportUiState.Error(StoryMessages.FILM_EXPORT_FAILED))
    }

    @Test
    fun `fails gracefully when the coordinator refuses the enqueue`() = runBlocking<Unit> {
        coordinator.enqueueError = IllegalStateException("sem WorkManager")
        onMain { controller.share() }

        assertThat(state.value.storyStudio.photoFilm)
            .isEqualTo(PhotoFilmExportUiState.Error(StoryMessages.FILM_EXPORT_FAILED))
        assertThat(failures.messageFor("activity-1")).isEqualTo(StoryMessages.FILM_EXPORT_FAILED)
    }

    private fun newController(): PhotoFilmExportController = PhotoFilmExportController(
        scope = scope,
        deps = PhotoFilmExportDeps(
            coordinator = coordinator,
            failures = failures,
            artRecipeStore = artRecipeStore,
        ),
        activityId = "activity-1",
        studio = { state.value.storyStudio },
        activity = { state.value.activity },
        updateStudio = { transform ->
            updateThread.set(Thread.currentThread().name)
            state.update { it.copy(storyStudio = transform(it.storyStudio)) }
        },
    )

    private suspend fun emit(vararg infos: WorkInfo) {
        withContext(mainDispatcher) {
            coordinator.infos.value = infos.toList()
        }
    }

    private fun workInfo(
        state: WorkInfo.State,
        id: UUID = UUID.randomUUID(),
        progress: Data = Data.EMPTY,
        outputData: Data = Data.EMPTY,
    ): WorkInfo = WorkInfo(
        id = id,
        state = state,
        tags = setOf(PhotoFilmExportWorker.TAG),
        progress = progress,
        outputData = outputData,
        runAttemptCount = 0,
        generation = 0,
    )

    private fun publishedData(
        uri: String,
        forShare: Boolean,
        savedToGallery: Boolean = true,
        reused: Boolean = false,
        coverUri: String? = null,
    ): Data {
        val builder = Data.Builder()
            .putString(PhotoFilmExportWorker.KEY_VIDEO_URI, uri)
            .putBoolean(PhotoFilmExportWorker.KEY_SAVED_TO_GALLERY, savedToGallery)
            .putBoolean(PhotoFilmExportWorker.KEY_FOR_SHARE, forShare)
            .putBoolean(PhotoFilmExportWorker.KEY_REUSED, reused)
        if (coverUri != null) builder.putString(PhotoFilmExportWorker.KEY_COVER_URI, coverUri)
        return builder.build()
    }

    private suspend fun onMain(block: () -> Unit) {
        withContext(mainDispatcher) { block() }
    }

    private suspend fun awaitFilm(predicate: (PhotoFilmExportUiState) -> Boolean): PhotoFilmExportUiState =
        withTimeout(5_000) {
            var film = state.value.storyStudio.photoFilm
            while (!predicate(film)) {
                delay(5)
                film = state.value.storyStudio.photoFilm
            }
            film
        }

    private class FakeCoordinator : PhotoFilmExportCoordinator {
        data class Request(
            val activityId: String,
            val storyRecipe: StoryRecipe,
            val artRecipe: ArtRecipe,
            val photoRecord: ArtPhotoRecord,
            val forShare: Boolean,
        )

        val infos = MutableStateFlow<List<WorkInfo>>(emptyList())
        val enqueued = CopyOnWriteArrayList<Request>()
        val cancelled = CopyOnWriteArrayList<String>()
        var enqueueError: Throwable? = null

        override fun enqueue(
            activityId: String,
            storyRecipe: StoryRecipe,
            artRecipe: ArtRecipe,
            photoRecord: ArtPhotoRecord,
            forShare: Boolean,
        ) {
            enqueueError?.let { throw it }
            enqueued += Request(activityId, storyRecipe, artRecipe, photoRecord, forShare)
        }

        override fun observe(activityId: String) = infos

        override fun cancel(activityId: String) {
            cancelled += activityId
        }
    }
}
