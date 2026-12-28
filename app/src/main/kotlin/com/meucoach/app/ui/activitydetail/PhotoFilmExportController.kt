package com.meucoach.app.ui.activitydetail

import android.net.Uri
import android.util.Log
import androidx.work.WorkInfo
import com.meucoach.app.story.ArtPhotoRecord
import com.meucoach.app.story.ArtRecipeStore
import com.meucoach.app.story.PhotoFilmExportCoordinator
import com.meucoach.app.story.PhotoFilmExportFailureStore
import com.meucoach.app.story.PhotoFilmExportWorker
import com.meucoach.app.story.StoryMessages
import com.meucoach.core.data.repository.StoredActivity
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtRecipe
import com.meucoach.core.domain.story.StoryRecipe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/** Dependencies of the background foto viva export (ADR 0108). */
internal class PhotoFilmExportDeps @Inject constructor(
    val coordinator: PhotoFilmExportCoordinator,
    val failures: PhotoFilmExportFailureStore,
    val artRecipeStore: ArtRecipeStore,
)

/**
 * State machine of the foto viva export (ADR 0062 §7, ADR 0108). The render
 * now runs in [PhotoFilmExportWorker] behind WorkManager (foreground service);
 * this controller only validates the request, enqueues unique work, keeps the
 * snapshot of the recipe/photo for stale detection and maps `WorkInfo` back to
 * [PhotoFilmExportUiState].
 *
 * Every export gets a monotonic token and is pinned to its `WorkInfo` id, so
 * progress, cancellation or a late terminal state from an old attempt can
 * never overwrite the current one (ARQ-02). Terminal work ids are remembered so
 * a re-emission of an already handled result (or of a consumed share) does not
 * resurrect it. All state mutations run on the controller scope dispatcher
 * (Main in the view model) through an atomic transform, so concurrent Studio
 * edits are preserved.
 */
internal class PhotoFilmExportController(
    private val scope: CoroutineScope,
    private val deps: PhotoFilmExportDeps,
    private val activityId: String,
    private val studio: () -> StoryStudioUiState,
    private val activity: () -> StoredActivity?,
    private val updateStudio: ((StoryStudioUiState) -> StoryStudioUiState) -> Unit,
) {
    /** Immutable snapshot of one enqueued request; compared on success (P0-3). */
    private data class ActiveRequest(
        val token: Long,
        val storyRecipe: StoryRecipe,
        val artRecipe: ArtRecipe,
        val photoRecord: ArtPhotoRecord,
        val forShare: Boolean,
    )

    /** Target of the last Compartilhar vídeo/Salvar vídeo, so retry re-runs it. */
    private var lastExport: Boolean? = null

    /** Monotonic id of the current export; stale work compares against it. */
    private var activeToken = 0L

    /** Enqueued request awaiting progress/result from WorkManager. */
    private var activeRequest: ActiveRequest? = null

    /** WorkInfo id of the attempt currently tracked (active or restored). */
    private var activeWorkId: UUID? = null

    /** Terminal ids already applied or intentionally abandoned. */
    private val handledWorkIds = mutableSetOf<UUID>()

    /** After a cancel/edit, stale WorkInfo emissions must not resurrect the card. */
    private var blockWorkAdoption = false

    private var observeJob: Job? = null

    fun share() {
        export(forShare = true)
    }

    fun save() {
        export(forShare = false)
    }

    fun retry() {
        lastExport?.let { export(forShare = it) }
    }

    fun cancel() {
        activeToken += 1
        activeRequest = null
        abandonActiveWork()
        blockWorkAdoption = true
        deps.coordinator.cancel(activityId)
        updateStudio { studio -> studio.copy(photoFilm = PhotoFilmExportUiState.Idle) }
    }

    fun consumeShare() {
        updateStudio { studio ->
            val next = consumeShareConfirmation(
                current = studio.photoFilm,
                isShareDone = { it is PhotoFilmExportUiState.Done && it.forShare },
                idle = PhotoFilmExportUiState.Idle,
            )
            if (next == studio.photoFilm) studio else studio.copy(photoFilm = next)
        }
    }

    /**
     * Every real edit invalidates a previous confirmation or error (P1-4).
     * An export in flight is cancelled for real and marked stale (P0-3/ADR 0108):
     * the video would no longer match what the screen shows.
     */
    fun onRecipeChanged() {
        if (studio().photoFilm is PhotoFilmExportUiState.Exporting) {
            activeToken += 1
            activeRequest = null
            abandonActiveWork()
            blockWorkAdoption = true
            deps.coordinator.cancel(activityId)
            updateStudio { studio -> studio.copy(photoFilm = PhotoFilmExportUiState.Stale) }
            return
        }
        updateStudio { studio ->
            val next = invalidateExportWhenEdited(
                current = studio.photoFilm,
                isExporting = { it is PhotoFilmExportUiState.Exporting },
                idle = PhotoFilmExportUiState.Idle,
            )
            if (next == studio.photoFilm) studio else studio.copy(photoFilm = next)
        }
    }

    /**
     * Collects the unique work for this activity. WorkManager keeps the work
     * after the process dies, so reopening the detail restores an in-flight or
     * finished export (ADR 0018 parity).
     */
    fun observe() {
        if (observeJob?.isActive == true) return
        observeJob = scope.launch {
            try {
                deps.coordinator.observe(activityId).collect { infos -> applyWorkInfos(infos) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                // WorkManager unavailable must never take the detail screen down.
                Log.w(TAG, "Photo film observer failed: ${error::class.simpleName}")
            }
        }
    }

    /** REPLACE leaves cancelled predecessors in the list; only the live work drives the card. */
    internal fun applyWorkInfos(infos: List<WorkInfo>) {
        applyWorkInfo(infos.lastOrNull { it.state != WorkInfo.State.CANCELLED })
    }

    /**
     * Keeps the card in sync with the background work. Internal so the state
     * machine can be exercised directly from the tests.
     */
    internal fun applyWorkInfo(workInfo: WorkInfo?) {
        if (workInfo == null || workInfo.id in handledWorkIds) return
        val active = activeRequest
        if (active != null) {
            val boundToAttempt = activeWorkId == null || activeWorkId == workInfo.id
            if (active.token == activeToken && boundToAttempt) applyActive(workInfo, active)
            return
        }
        when (studio().photoFilm) {
            is PhotoFilmExportUiState.Exporting -> applyRestoredInFlight(workInfo)

            is PhotoFilmExportUiState.Idle -> {
                val adoptable = !blockWorkAdoption && (activeWorkId == null || activeWorkId == workInfo.id)
                if (adoptable) applyRestored(workInfo)
            }

            // Done/Error/Stale are terminal on screen; only a new request moves on.
            else -> Unit
        }
    }

    private fun applyActive(workInfo: WorkInfo, active: ActiveRequest) {
        when (workInfo.state) {
            WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING -> {
                activeWorkId = workInfo.id
                updateExporting(
                    progress = workInfo.progress.getFloat(PhotoFilmExportWorker.KEY_PROGRESS, 0f),
                    forShare = active.forShare,
                )
            }

            WorkInfo.State.SUCCEEDED -> {
                handledWorkIds += workInfo.id
                activeRequest = null
                activeWorkId = null
                applySuccess(workInfo, active)
            }

            WorkInfo.State.FAILED -> {
                handledWorkIds += workInfo.id
                activeRequest = null
                activeWorkId = null
                applyFailure(workInfo, active)
            }

            WorkInfo.State.CANCELLED -> {
                // Before the new request is bound, a cancelled predecessor is not this export.
                if (activeWorkId == null) return
                handledWorkIds += workInfo.id
                activeRequest = null
                activeWorkId = null
                updateStudio { studio -> studio.copy(photoFilm = PhotoFilmExportUiState.Idle) }
            }

            else -> Unit
        }
    }

    private fun applyRestoredInFlight(workInfo: WorkInfo) {
        if (activeWorkId != workInfo.id) return
        when (workInfo.state) {
            WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING -> {
                val forShare = progressForShare(workInfo, lastExport ?: false)
                lastExport = forShare
                updateExporting(
                    progress = workInfo.progress.getFloat(PhotoFilmExportWorker.KEY_PROGRESS, 0f),
                    forShare = forShare,
                )
            }

            WorkInfo.State.SUCCEEDED -> {
                handledWorkIds += workInfo.id
                activeWorkId = null
                applySuccess(workInfo, active = null)
            }

            WorkInfo.State.FAILED -> {
                handledWorkIds += workInfo.id
                activeWorkId = null
                applyFailure(workInfo, active = null)
            }

            WorkInfo.State.CANCELLED -> {
                handledWorkIds += workInfo.id
                activeWorkId = null
                updateStudio { studio -> studio.copy(photoFilm = PhotoFilmExportUiState.Idle) }
            }

            else -> Unit
        }
    }

    private fun applyRestored(workInfo: WorkInfo) {
        when (workInfo.state) {
            WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING -> {
                activeWorkId = workInfo.id
                val forShare = progressForShare(workInfo, lastExport ?: false)
                lastExport = forShare
                updateExporting(
                    progress = workInfo.progress.getFloat(PhotoFilmExportWorker.KEY_PROGRESS, 0f),
                    forShare = forShare,
                )
            }

            WorkInfo.State.SUCCEEDED -> {
                handledWorkIds += workInfo.id
                applySuccess(workInfo, active = null)
            }

            WorkInfo.State.FAILED -> {
                handledWorkIds += workInfo.id
                applyFailure(workInfo, active = null)
            }

            else -> Unit
        }
    }

    private fun applySuccess(workInfo: WorkInfo, active: ActiveRequest?) {
        if (active != null && requestStale(active, studio())) {
            deps.failures.saveStale(activityId)
            updateStudio { studio -> studio.copy(photoFilm = PhotoFilmExportUiState.Stale) }
            return
        }
        if (active == null && deps.failures.isStale(activityId)) {
            updateStudio { studio -> studio.copy(photoFilm = PhotoFilmExportUiState.Stale) }
            return
        }
        val output = workInfo.outputData
        val videoUri = output.getString(PhotoFilmExportWorker.KEY_VIDEO_URI)
        if (videoUri == null) {
            deps.failures.saveFailure(activityId, StoryMessages.FILM_EXPORT_FAILED)
            updateStudio { studio ->
                studio.copy(photoFilm = PhotoFilmExportUiState.Error(StoryMessages.FILM_EXPORT_FAILED))
            }
            return
        }
        val forShare = output.getBoolean(
            PhotoFilmExportWorker.KEY_FOR_SHARE,
            active?.forShare ?: lastExport ?: false,
        )
        lastExport = forShare
        deps.failures.clear(activityId)
        val done = PhotoFilmExportUiState.Done(
            uri = Uri.parse(videoUri),
            savedToGallery = output.getBoolean(PhotoFilmExportWorker.KEY_SAVED_TO_GALLERY, false),
            forShare = forShare,
            reused = output.getBoolean(PhotoFilmExportWorker.KEY_REUSED, false),
            coverUri = output.getString(PhotoFilmExportWorker.KEY_COVER_URI)?.let(Uri::parse),
        )
        updateStudio { studio -> studio.copy(photoFilm = done) }
    }

    private fun applyFailure(workInfo: WorkInfo, active: ActiveRequest?) {
        lastExport = active?.forShare ?: progressForShare(workInfo, lastExport ?: false)
        val next = if (deps.failures.isStale(activityId)) {
            PhotoFilmExportUiState.Stale
        } else {
            PhotoFilmExportUiState.Error(
                deps.failures.messageFor(activityId) ?: StoryMessages.FILM_EXPORT_FAILED,
            )
        }
        updateStudio { studio -> studio.copy(photoFilm = next) }
    }

    private fun requestStale(active: ActiveRequest, current: StoryStudioUiState): Boolean {
        val recipe = current.artRecipe
        return isArtRecipeStale(captured = active.artRecipe, current = recipe) ||
            active.photoRecord.background != recipe.background ||
            active.photoRecord.photo != recipe.photo ||
            active.storyRecipe != current.recipe
    }

    private fun progressForShare(workInfo: WorkInfo, fallback: Boolean): Boolean =
        (workInfo.progress.keyValueMap[PhotoFilmExportWorker.KEY_FOR_SHARE] as? Boolean) ?: fallback

    private fun updateExporting(progress: Float, forShare: Boolean) {
        updateStudio { studio ->
            val latest = studio.photoFilm
            val next = if (latest is PhotoFilmExportUiState.Exporting) {
                latest.copy(progress = progress)
            } else {
                PhotoFilmExportUiState.Exporting(progress = progress, forShare = forShare)
            }
            if (next == latest) studio else studio.copy(photoFilm = next)
        }
    }

    private fun abandonActiveWork() {
        activeWorkId?.let { handledWorkIds += it }
        activeWorkId = null
    }

    private fun export(forShare: Boolean) {
        activity() ?: return
        val current = studio()
        // The foto viva animates the route: without GPS there is nothing to draw.
        if (current.plan == null || current.artPhotoBusy) return
        val recipe = current.artRecipe
        if (recipe.background != ArtBackgroundMode.PHOTO || recipe.photo == null) return
        // The documented switch persists only the style; the photo lives per
        // activity, mirroring the image export.
        if (current.artSaveAsDefault) deps.artRecipeStore.save(recipe)
        lastExport = forShare
        val request = ActiveRequest(
            token = ++activeToken,
            storyRecipe = current.recipe,
            artRecipe = recipe,
            photoRecord = ArtPhotoRecord(recipe.background, recipe.photo),
            forShare = forShare,
        )
        abandonActiveWork()
        activeRequest = request
        blockWorkAdoption = false
        deps.failures.clear(activityId)
        updateStudio { studio ->
            studio.copy(photoFilm = PhotoFilmExportUiState.Exporting(progress = 0f, forShare = forShare))
        }
        try {
            deps.coordinator.enqueue(
                activityId = activityId,
                storyRecipe = request.storyRecipe,
                artRecipe = request.artRecipe,
                photoRecord = request.photoRecord,
                forShare = forShare,
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.w(TAG, "Photo film enqueue failed: ${error::class.simpleName}")
            activeRequest = null
            deps.failures.saveFailure(activityId, StoryMessages.FILM_EXPORT_FAILED)
            updateStudio { studio ->
                if (studio.photoFilm is PhotoFilmExportUiState.Exporting) {
                    studio.copy(photoFilm = PhotoFilmExportUiState.Error(StoryMessages.FILM_EXPORT_FAILED))
                } else {
                    studio
                }
            }
        }
    }

    private companion object {
        const val TAG = "PhotoFilmExport"
    }
}
