package com.meucoach.app.ui.activitydetail

import com.meucoach.app.story.ArtPngExport
import com.meucoach.app.story.ArtPngExporter
import com.meucoach.app.story.ArtRecipeStore
import com.meucoach.app.story.StoryMessages
import com.meucoach.core.data.repository.StoredActivity
import com.meucoach.core.domain.story.ArtBackgroundMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * State machine of the transparent art export (ADR 0058 §2.7), extracted from
 * [ActivityDetailViewModel] so the view model stops growing (same split as
 * the Coach narrative loader and the foto viva controller). The view model
 * only delegates its Compartilhar/Salvar entry points.
 */
internal class ArtExportController(
    private val scope: CoroutineScope,
    private val exporter: ArtPngExporter,
    private val artRecipeStore: ArtRecipeStore,
    private val activityId: String,
    private val studio: () -> StoryStudioUiState,
    private val activity: () -> StoredActivity?,
    private val applyStudio: (StoryStudioUiState) -> Unit,
) {
    /** Target of the last art export, so "Tentar novamente" re-runs it. */
    private var lastExport: ArtExportRequest? = null

    fun share(target: ArtShareTarget = ArtShareTarget.GENERIC) {
        export(forShare = true, target = target)
    }

    fun save() {
        export(forShare = false)
    }

    fun retry() {
        lastExport?.let { export(forShare = it.forShare, target = it.target) }
    }

    fun consumeShare() {
        val current = studio()
        val next = consumeShareConfirmation(
            current = current.artExport,
            isShareDone = { it is ArtExportUiState.Done && it.forShare },
            idle = ArtExportUiState.Idle,
        )
        if (next != current.artExport) {
            applyStudio(current.copy(artExport = next))
        }
    }

    /**
     * Every real edit invalidates a previous confirmation or error (P1-4).
     * An export in flight is not cancelled: its completion compares the
     * captured recipe and discards itself if the art changed (P0-3).
     */
    fun onRecipeChanged() {
        val current = studio()
        val next = invalidateExportWhenEdited(
            current = current.artExport,
            isExporting = { it is ArtExportUiState.Exporting },
            idle = ArtExportUiState.Idle,
        )
        applyStudio(current.copy(artExport = next))
    }

    private fun export(forShare: Boolean, target: ArtShareTarget = ArtShareTarget.GENERIC) {
        val stored = activity() ?: return
        val current = studio()
        val plan = current.artPlan ?: return
        if (current.artExport is ArtExportUiState.Exporting || current.artPhotoBusy) return
        val recipe = current.artRecipe
        if (recipe.background == ArtBackgroundMode.PHOTO && recipe.photo == null) return
        // The documented switch persists only the style (format, extras, font,
        // colors, template, offsets, scale); the photo lives per activity and
        // ArtRecipeStore normalizes it out.
        if (current.artSaveAsDefault) artRecipeStore.save(recipe)
        lastExport = ArtExportRequest(forShare, target)
        applyStudio(
            current.copy(
                artExport = ArtExportUiState.Exporting(forShare = forShare, target = target),
            ),
        )
        scope.launch {
            val export = exporter.export(
                plan = plan,
                localDate = stored.localDate,
                recipe = recipe,
                activityId = activityId,
                forShare = forShare,
                currentRecipe = { studio().artRecipe },
            )
            val inFlight = studio()
            val running = inFlight.artExport as? ArtExportUiState.Exporting ?: return@launch
            // Only the request that is still on screen may publish its
            // outcome; a stale response after leaving must not resurrect it.
            if (running.forShare != forShare || running.target != target) return@launch
            // P0-3: the control changed while rendering, so the image on
            // disk no longer matches the recipe the user sees. Discard it.
            val next = if (isArtRecipeStale(captured = recipe, current = inFlight.artRecipe)) {
                ArtExportUiState.Stale
            } else {
                when (export) {
                    is ArtPngExport.Published -> ArtExportUiState.Done(
                        uri = export.uri,
                        savedToGallery = export.savedToGallery,
                        forShare = forShare,
                        reused = export.reused,
                        target = target,
                        shareUri = export.shareUri,
                    )

                    ArtPngExport.Stale -> ArtExportUiState.Stale

                    // The technical detail belongs in the log, never on screen.
                    is ArtPngExport.Failure -> ArtExportUiState.Error(StoryMessages.ART_EXPORT_FAILED)
                }
            }
            applyStudio(inFlight.copy(artExport = next))
        }
    }

    private data class ArtExportRequest(val forShare: Boolean, val target: ArtShareTarget)
}
