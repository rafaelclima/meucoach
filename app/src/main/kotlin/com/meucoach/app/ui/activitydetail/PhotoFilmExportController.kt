package com.meucoach.app.ui.activitydetail

import com.meucoach.app.story.ArtRecipeStore
import com.meucoach.app.story.PhotoStoryExport
import com.meucoach.app.story.PhotoStoryExporter
import com.meucoach.app.story.StoryMessages
import com.meucoach.core.data.repository.StoredActivity
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtRecipe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * State machine of the foto viva export (ADR 0062 §7), extracted from
 * [ActivityDetailViewModel] so the view model stops growing (same split as
 * the Coach narrative loader). The view model only delegates its
 * Compartilhar vídeo/Salvar vídeo entry points; every decision lives here.
 */
internal class PhotoFilmExportController(
    private val scope: CoroutineScope,
    private val exporter: PhotoStoryExporter,
    private val artRecipeStore: ArtRecipeStore,
    private val activityId: String,
    private val studio: () -> StoryStudioUiState,
    private val activity: () -> StoredActivity?,
    private val applyStudio: (StoryStudioUiState) -> Unit,
) {
    /** In-flight foto viva encode; a new request cancels the previous one. */
    private var exportJob: Job? = null

    /** Target of the last Compartilhar vídeo/Salvar vídeo, so retry re-runs it. */
    private var lastExport: Boolean? = null

    /** Last published progress bucket, so the CTA updates at most 1 pp per frame. */
    private var lastProgress = -1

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
        exportJob?.cancel()
        exportJob = null
        val current = studio()
        if (current.photoFilm is PhotoFilmExportUiState.Exporting) {
            applyStudio(current.copy(photoFilm = PhotoFilmExportUiState.Idle))
        }
    }

    fun consumeShare() {
        val current = studio()
        val export = current.photoFilm
        if (export is PhotoFilmExportUiState.Done && export.forShare) {
            applyStudio(current.copy(photoFilm = PhotoFilmExportUiState.Idle))
        }
    }

    /**
     * Every real edit invalidates a previous confirmation or error (P1-4).
     * An export in flight is not cancelled: its completion compares the
     * captured recipe and discards itself if the film changed (P0-3).
     */
    fun onRecipeChanged() {
        val current = studio()
        if (current.photoFilm is PhotoFilmExportUiState.Exporting) return
        applyStudio(current.copy(photoFilm = PhotoFilmExportUiState.Idle))
    }

    private fun export(forShare: Boolean) {
        val stored = activity() ?: return
        val current = studio()
        // The foto viva animates the route: without GPS there is nothing to draw.
        val plan = current.plan ?: return
        if (current.photoFilm is PhotoFilmExportUiState.Exporting || current.artPhotoBusy) return
        val recipe = current.artRecipe
        if (recipe.background != ArtBackgroundMode.PHOTO || recipe.photo == null) return
        // The documented switch persists only the style; the photo lives per
        // activity, mirroring the image export.
        if (current.artSaveAsDefault) artRecipeStore.save(recipe)
        lastExport = forShare
        lastProgress = -1
        applyStudio(current.copy(photoFilm = PhotoFilmExportUiState.Exporting(progress = 0f, forShare = forShare)))
        exportJob?.cancel()
        exportJob = scope.launch {
            try {
                val outcome = exporter.export(
                    plan = plan,
                    localDate = stored.localDate,
                    recipe = recipe,
                    activityId = activityId,
                    forShare = forShare,
                    onProgress = { progress -> reportProgress(progress, forShare) },
                    currentRecipe = { studio().artRecipe },
                )
                publishOutcome(outcome, recipe, forShare)
            } catch (cancellation: CancellationException) {
                // User cancelled from the Studio: back to idle, nothing published.
                val inFlight = studio()
                if (inFlight.photoFilm is PhotoFilmExportUiState.Exporting &&
                    inFlight.photoFilm.forShare == forShare
                ) {
                    applyStudio(inFlight.copy(photoFilm = PhotoFilmExportUiState.Idle))
                }
                throw cancellation
            }
        }
    }

    private fun reportProgress(progress: Float, forShare: Boolean) {
        val bucket = (progress * 100).toInt()
        if (bucket == lastProgress) return
        lastProgress = bucket
        val current = studio()
        val inFlight = current.photoFilm as? PhotoFilmExportUiState.Exporting ?: return
        if (inFlight.forShare != forShare) return
        applyStudio(current.copy(photoFilm = inFlight.copy(progress = progress)))
    }

    private fun publishOutcome(export: PhotoStoryExport, recipe: ArtRecipe, forShare: Boolean) {
        val current = studio()
        val inFlight = current.photoFilm as? PhotoFilmExportUiState.Exporting ?: return
        // Only the request that is still on screen may publish its
        // outcome; a stale response after leaving must not resurrect it.
        if (inFlight.forShare != forShare) return
        // P0-3: the controls changed while rendering, so the video on
        // disk no longer matches the recipe the user sees. Discard it.
        val next = if (current.artRecipe != recipe) {
            PhotoFilmExportUiState.Stale
        } else {
            when (export) {
                is PhotoStoryExport.Published -> PhotoFilmExportUiState.Done(
                    uri = export.uri,
                    savedToGallery = export.savedToGallery,
                    forShare = forShare,
                    reused = export.reused,
                    coverUri = export.coverUri,
                )

                PhotoStoryExport.Stale -> PhotoFilmExportUiState.Stale

                // The technical detail belongs in the log, never on screen.
                is PhotoStoryExport.Failure -> PhotoFilmExportUiState.Error(StoryMessages.FILM_EXPORT_FAILED)
            }
        }
        applyStudio(current.copy(photoFilm = next))
    }
}
