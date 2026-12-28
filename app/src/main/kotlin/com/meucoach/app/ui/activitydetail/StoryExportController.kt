package com.meucoach.app.ui.activitydetail

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.work.WorkInfo
import com.meucoach.app.story.StoryExportWorker
import com.meucoach.app.story.StoryMessages
import com.meucoach.app.story.StoryPalette
import com.meucoach.app.story.StoryPaletteCodec
import com.meucoach.app.story.StoryRecipeCodec
import com.meucoach.app.story.StoryReplayContract
import com.meucoach.app.story.StoryVideoExporter
import com.meucoach.core.domain.story.StoryCameraMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Story video state machine: 3D replay handoff and the background WorkManager
 * export. Keeps the export token, stale-work guard and observer; the state
 * stays in [StoryStudioController].
 */
internal class StoryExportController(
    private val owner: StoryStudioController,
    private val scope: CoroutineScope,
    private val activityId: String,
    private val deps: StoryStudioExportDeps,
) {
    /** Identifies the export currently allowed to enqueue; null after a cancel. */
    private var activeExport: Any? = null

    /** After a cancel, stale work emissions must not resurrect the card. */
    private var blockWorkAdoption = false

    /**
     * Renders the map and hands the export to WorkManager (ADR 0018): the user
     * may close the screen or the app; the worker rebuilds the plan, encodes
     * the video, saves it in the gallery and posts a notification.
     */
    fun generateStory(palette: StoryPalette) {
        val stored = owner.currentActivity() ?: return
        val current = owner.currentStoryExport()
        if (current is StoryExportUiState.Generating || current is StoryExportUiState.PreparingMap) return
        val studio = owner.currentStoryStudio()
        if (studio.saveAsDefault) deps.storyRecipe.save(studio.recipe)
        if (studio.recipe.camera == StoryCameraMode.CHASE) {
            // The live 3D camera needs a visible MapLibre texture, so it runs in
            // its own foreground screen instead of the WorkManager worker.
            if (studio.plan == null) {
                owner.updateStoryExport(StoryExportUiState.Error(StoryMessages.MISSING_GPS))
                return
            }
            owner.updateStudio { it.copy(isOpen = false) }
            owner.publishReplayRequest(
                StoryReplayRequest(
                    activityId = activityId,
                    recipeJson = StoryRecipeCodec.encode(studio.recipe),
                    palette = StoryPaletteCodec.encode(palette).toList(),
                ),
            )
            return
        }
        val token = Any()
        activeExport = token
        blockWorkAdoption = false
        deps.storyFailures.clear(activityId)
        val lthr = owner.currentLthr()
        owner.updateState {
            it.copy(
                storyStudio = it.storyStudio.copy(isOpen = false),
                storyExport = StoryExportUiState.PreparingMap,
            )
        }
        scope.launch {
            val plan = studio.plan ?: owner.calculateStoryPlan(stored, studio.recipe, lthr)
            if (plan == null) {
                if (activeExport === token) {
                    owner.updateStoryExport(StoryExportUiState.Error(StoryMessages.MISSING_GPS))
                }
                return@launch
            }
            // The map needs network; the route-only fallback no longer exists (ADR 0015 §4).
            val map = plan.boundingBox?.let { bounds ->
                runCatching {
                    withTimeoutOrNull(StoryMessages.MAP_TIMEOUT_MS) {
                        deps.mapRenderer.render(
                            bounds,
                            plan.geoPoints,
                            StoryVideoExporter.mapWidth(deps.mapRenderer.lowRam),
                            StoryVideoExporter.mapHeight(deps.mapRenderer.lowRam),
                            studio.recipe.mapStyle,
                        )
                    }
                }.getOrElse { error ->
                    if (error is CancellationException) throw error
                    null
                }
            }
            if (activeExport !== token) {
                // The preview shot was rendered but never staged; release the
                // ~40 MB follow bitmap instead of waiting for the GC (ENC-08).
                map?.let { runCatching { it.bitmap.recycle() } }
                return@launch
            }
            if (map == null) {
                owner.updateStoryExport(StoryExportUiState.Error(StoryMessages.MAP_UNAVAILABLE))
                return@launch
            }
            try {
                val startFailure = runCatching {
                    deps.storyCoordinator.start(
                        activityId = activityId,
                        recipe = studio.recipe,
                        mapBackground = map,
                        palette = palette,
                        isCancelled = { activeExport !== token },
                    )
                }.exceptionOrNull()
                if (startFailure != null) {
                    if (startFailure is CancellationException) throw startFailure
                    Log.w(TAG, "Story start failed: ${startFailure::class.simpleName}")
                    owner.updateStoryExport(StoryExportUiState.Error(StoryMessages.EXPORT_FAILED))
                    return@launch
                }
            } finally {
                // The worker re-reads the staged JPEG from disk; the in-memory
                // preview bitmap is no longer needed after staging (ENC-08).
                runCatching { map.bitmap.recycle() }
            }
            if (activeExport === token) {
                owner.updateStoryExport(StoryExportUiState.Generating(progress = 0f))
            }
        }
    }

    /** The screen opened the 3D renderer; clear the one-shot request. */
    fun consumeReplayRequest() {
        owner.clearReplayRequest()
    }

    /**
     * Result of the foreground 3D renderer. Success reuses the same Done card
     * as the offline export, so share/save behavior is identical; a user
     * cancel returns to Idle and an Activity error stays visible inline.
     */
    fun onReplayResult(resultCode: Int, data: Intent?) {
        if (resultCode == Activity.RESULT_OK) {
            val result = data ?: run {
                owner.updateStoryExport(StoryExportUiState.Error(StoryMessages.EXPORT_FAILED))
                return
            }
            val video = result.getStringExtra(StoryReplayContract.RESULT_VIDEO_URI)
            if (video == null) {
                owner.updateStoryExport(StoryExportUiState.Error(StoryMessages.EXPORT_FAILED))
                return
            }
            owner.updateStoryExport(
                StoryExportUiState.Done(
                    uri = Uri.parse(video),
                    savedToGallery = result.getBooleanExtra(
                        StoryReplayContract.RESULT_SAVED_TO_GALLERY,
                        false,
                    ),
                    coverUri = result.getStringExtra(StoryReplayContract.RESULT_COVER_URI)
                        ?.let { uri -> Uri.parse(uri) },
                    posterUri = result.getStringExtra(StoryReplayContract.RESULT_POSTER_URI)
                        ?.let { uri -> Uri.parse(uri) },
                ),
            )
            return
        }
        val error = data?.getStringExtra(StoryReplayContract.RESULT_ERROR)
        owner.updateStoryExport(
            if (error != null) {
                StoryExportUiState.Error(error)
            } else {
                StoryExportUiState.Idle
            },
        )
    }

    /** Real cancellation (ADR 0018): the WorkManager job stops the codec between frames. */
    fun cancelStory() {
        val current = owner.currentStoryExport()
        if (current is StoryExportUiState.Generating || current is StoryExportUiState.PreparingMap) {
            // Closing the staging window first keeps a cancel during the map
            // snapshot from enqueueing the export right afterwards.
            activeExport = null
            blockWorkAdoption = true
            deps.storyCoordinator.cancel(activityId)
        }
        owner.updateStoryExport(StoryExportUiState.Idle)
    }

    /** Keeps the card in sync with the background WorkManager job (progress, result, failure). */
    fun observeStoryExport() {
        scope.launch {
            try {
                deps.storyCoordinator.observe(activityId).collect { infos ->
                    // REPLACE leaves cancelled predecessors in the list; only the
                    // live work (and its finished successors) may drive the card.
                    applyWorkInfo(infos.lastOrNull { it.state != WorkInfo.State.CANCELLED })
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                // WorkManager unavailable must never take the detail screen down.
                Log.w(TAG, "Story observer failed: ${error::class.simpleName}")
            }
        }
    }

    /**
     * Keeps the card in sync with the background WorkManager job (progress, result, failure).
     * Internal so the state machine can be exercised directly from the tests.
     */
    internal fun applyWorkInfo(workInfo: WorkInfo?) {
        if (workInfo == null) return
        val current = owner.currentStoryExport()
        val adoptable = current is StoryExportUiState.Generating ||
            (current is StoryExportUiState.Idle && !blockWorkAdoption)
        if (!adoptable) return
        when (workInfo.state) {
            WorkInfo.State.RUNNING, WorkInfo.State.ENQUEUED -> {
                val etaSec = workInfo.progress.getInt(StoryExportWorker.KEY_ETA_SEC, -1).takeIf { it >= 0 }
                owner.updateStoryExport(
                    StoryExportUiState.Generating(
                        progress = workInfo.progress.getFloat(StoryExportWorker.KEY_PROGRESS, 0f),
                        etaSec = etaSec,
                    ),
                )
            }

            WorkInfo.State.SUCCEEDED -> {
                val videoUri = workInfo.outputData.getString(StoryExportWorker.KEY_VIDEO_URI) ?: return
                deps.storyFailures.clear(activityId)
                owner.updateStoryExport(
                    StoryExportUiState.Done(
                        uri = Uri.parse(videoUri),
                        savedToGallery = workInfo.outputData.getBoolean(
                            StoryExportWorker.KEY_SAVED_TO_GALLERY,
                            false,
                        ),
                        coverUri = workInfo.outputData
                            .getString(StoryExportWorker.KEY_COVER_URI)
                            ?.let { cover -> Uri.parse(cover) },
                        posterUri = workInfo.outputData
                            .getString(StoryExportWorker.KEY_POSTER_URI)
                            ?.let { poster -> Uri.parse(poster) },
                    ),
                )
            }

            WorkInfo.State.FAILED -> {
                // WorkManager drops the failure outputData; the worker stores
                // the message separately so this state is never silent.
                val message = workInfo.outputData.getString(StoryExportWorker.KEY_ERROR)
                    ?: deps.storyFailures.messageFor(activityId)
                    ?: StoryMessages.EXPORT_FAILED
                owner.updateStoryExport(StoryExportUiState.Error(message))
            }

            WorkInfo.State.CANCELLED -> {
                if (current is StoryExportUiState.Generating) {
                    owner.updateStoryExport(StoryExportUiState.Idle)
                }
            }

            else -> Unit
        }
    }

    private companion object {
        const val TAG = "ActivityDetailVM"
    }
}
