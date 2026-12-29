package com.meucoach.app.ui.activitydetail

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.meucoach.app.story.ArtPhotoImportError
import com.meucoach.app.story.ArtPhotoImportResult
import com.meucoach.app.story.ArtPhotoRecord
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtBlock
import com.meucoach.core.domain.story.ArtColor
import com.meucoach.core.domain.story.ArtFont
import com.meucoach.core.domain.story.ArtFormat
import com.meucoach.core.domain.story.ArtLayout
import com.meucoach.core.domain.story.ArtOffset
import com.meucoach.core.domain.story.ArtPhotoCrop
import com.meucoach.core.domain.story.ArtPhotoRef
import com.meucoach.core.domain.story.ArtScrimMode
import com.meucoach.core.domain.story.ArtTemplate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Photo studio actions extracted from the detail ViewModel (ADR 0061 F5):
 * import, toggle, crop, removal, nudge and the accessible effective-offset
 * clamp. Keeps the state in [StoryStudioController]; this collaborator only
 * holds the photo-store dependencies and in-flight picker URI.
 */
internal class ArtPhotoController(
    private val owner: StoryStudioController,
    private val deps: StoryStudioArtDeps,
    private val scope: CoroutineScope,
    private val activityId: String,
    private val appContext: Context,
) {
    /** Last picker URI, so an import failure can retry without reopening the picker. */
    private var lastPhotoUri: Uri? = null

    fun selectBackground(mode: ArtBackgroundMode) {
        val studio = owner.currentStoryStudio()
        if (studio.artRecipe.background == mode) return
        if (studio.artPhotoBusy || studio.artExport is ArtExportUiState.Exporting) return
        val photo = studio.artRecipe.photo
        if (mode == ArtBackgroundMode.PHOTO && photo == null) {
            // Transient photo-less state: not persisted (the record requires a
            // file), the CTA stays disabled until a photo is chosen.
            owner.updateArtRecipe { it.copy(background = ArtBackgroundMode.PHOTO, photo = null) }
            return
        }
        owner.updateStudio { it.copy(artPhotoBusy = true, artPhotoError = null) }
        scope.launch {
            try {
                val record = ArtPhotoRecord(background = mode, photo = photo)
                withContext(Dispatchers.IO) { deps.artPhotoStore.save(activityId, record) }
                owner.updateStudio { state ->
                    state.copy(
                        artRecipe = state.artRecipe.copy(
                            background = mode,
                            photo = photo,
                        ),
                        artPhotoBusy = false,
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Log.w(ART_PHOTO_LOG_TAG, "Art photo store failed: ${error::class.simpleName}")
                owner.updateStudio {
                    it.copy(
                        artPhotoBusy = false,
                        artPhotoError = artPhotoErrorMessage(ArtPhotoImportError.STORAGE),
                    )
                }
            }
        }
    }

    /**
     * Selects the layout model. [ArtTemplate.POSTER] also applies the poster
     * preset (Geist, white text, coral route, no scrim) in the same recipe
     * update, preserving format, extras, background, photo, offsets and text
     * scale; the preset remains editable afterwards. Any other model changes
     * only the template and never reverts the current style.
     */
    fun selectTemplate(template: ArtTemplate) {
        if (template == ArtTemplate.POSTER) {
            owner.updateArtRecipe { recipe ->
                recipe.copy(
                    font = ArtFont.GEIST,
                    textColor = ArtColor.WHITE,
                    routeColor = ArtColor.CORAL,
                    scrim = ArtScrimMode.OFF,
                    layout = recipe.layout.copy(template = ArtTemplate.POSTER),
                )
            }
            return
        }
        owner.updateArtRecipe { it.copy(layout = it.layout.copy(template = template)) }
    }

    /** Photo-mode metrics backdrop (ADR 0075 §2.4); transparent mode ignores it. */
    fun selectArtScrim(scrim: ArtScrimMode) {
        owner.updateArtRecipe { it.copy(scrim = scrim) }
    }

    fun selectBlock(block: ArtBlock) {
        owner.updateStudio { it.copy(artSelectedBlock = block, artMoveAllBlocks = false) }
    }

    fun selectAllBlocks() {
        owner.updateStudio { it.copy(artMoveAllBlocks = true) }
    }

    /**
     * Accessible nudge: [dx]/[dy] are fractions of the canvas (step 0.02).
     * The persisted offset is the effective one after the box-aware clamp, so
     * the renderer never corrects silently (PRD §5.3). When [artMoveAllBlocks]
     * is on, all five blocks move together by the same delta.
     */
    fun nudgeBlock(block: ArtBlock, dx: Float, dy: Float) {
        val studio = owner.currentStoryStudio()
        if (studio.artPhotoBusy || studio.artExport is ArtExportUiState.Exporting) return
        if (studio.artMoveAllBlocks) {
            var nextLayout = studio.artRecipe.layout
            var changed = false
            ArtBlock.entries.forEach { each ->
                val current = studio.artRecipe.layout.offset(each)
                val desired = ArtOffset(
                    dx = (current.dx + dx).coerceIn(ArtOffset.MIN, ArtOffset.MAX),
                    dy = (current.dy + dy).coerceIn(ArtOffset.MIN, ArtOffset.MAX),
                )
                val effective = effectiveOffsetFor(each, desired) ?: desired
                if (effective != current) {
                    nextLayout = nextLayout.withOffset(each, effective)
                    changed = true
                }
            }
            if (!changed) return
            val finalLayout = nextLayout
            owner.updateArtRecipe { recipe ->
                recipe.copy(layout = finalLayout)
            }
            return
        }
        val current = studio.artRecipe.layout.offset(block)
        val desired = ArtOffset(
            dx = (current.dx + dx).coerceIn(ArtOffset.MIN, ArtOffset.MAX),
            dy = (current.dy + dy).coerceIn(ArtOffset.MIN, ArtOffset.MAX),
        )
        val effective = effectiveOffsetFor(block, desired) ?: desired
        if (effective == current) return
        owner.updateArtRecipe { recipe ->
            recipe.copy(layout = recipe.layout.withOffset(block, effective))
        }
    }

    fun setTextScale(percent: Int) {
        if (percent !in ArtLayout.MIN_TEXT_SCALE_PERCENT..ArtLayout.MAX_TEXT_SCALE_PERCENT) return
        owner.updateArtRecipe { it.copy(layout = it.layout.copy(textScalePercent = percent)) }
    }

    /** PhotoPicker result: null is a cancel and stays a no-op. */
    fun pickPhoto(uri: Uri?) {
        if (uri == null) return
        val studio = owner.currentStoryStudio()
        if (studio.artPhotoBusy || studio.artExport is ArtExportUiState.Exporting) return
        lastPhotoUri = uri
        owner.updateStudio { it.copy(artPhotoBusy = true, artPhotoError = null) }
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                // The importer holds the store mutex, so concurrent imports,
                // toggles and removals serialize (PRD §5.2).
                deps.artPhotoImporter.import(activityId, uri)
            }
            when (result) {
                is ArtPhotoImportResult.Success -> {
                    val size = withContext(Dispatchers.IO) {
                        artPhotoSourceSize(deps.artPhotoStore, result.photo.photoId)
                    }
                    val warning = artQualityWarningFor(
                        sourceWidth = size?.first,
                        sourceHeight = size?.second,
                        format = owner.currentStoryStudio().artRecipe.format,
                        crop = result.photo.crop,
                    )
                    owner.updateStudio { state ->
                        state.copy(
                            artRecipe = state.artRecipe.copy(
                                background = ArtBackgroundMode.PHOTO,
                                photo = result.photo,
                            ),
                            artPhotoBusy = false,
                            artPhotoError = null,
                            artPhotoSourceWidth = size?.first,
                            artPhotoSourceHeight = size?.second,
                            artPhotoQualityWarning = warning,
                            artCropDraft = result.photo.crop,
                        )
                    }
                }

                is ArtPhotoImportResult.Failure -> {
                    owner.updateStudio {
                        it.copy(
                            artPhotoBusy = false,
                            artPhotoError = artPhotoErrorMessage(result.error),
                        )
                    }
                }
            }
        }
    }

    fun retryPhotoImport() {
        val uri = lastPhotoUri ?: return
        if (owner.currentStoryStudio().artPhotoBusy) return
        pickPhoto(uri)
    }

    fun dismissPhotoError() {
        owner.updateStudio { it.copy(artPhotoError = null) }
    }

    fun dismissMissingPhotoWarning() {
        owner.updateStudio { it.copy(artMissingPhotoWarning = false) }
    }

    fun openCrop() {
        val photo = owner.currentStoryStudio().artRecipe.photo ?: return
        owner.updateStudio {
            it.copy(
                artCropEditing = true,
                artCropDraft = photo.crop,
            )
        }
        refreshPhotoQualityWarning()
    }

    fun cancelCrop() {
        val photo = owner.currentStoryStudio().artRecipe.photo
        owner.updateStudio {
            it.copy(
                artCropEditing = false,
                artCropDraft = photo?.crop ?: ArtPhotoCrop(),
            )
        }
    }

    fun updateCrop(focusX: Float, focusY: Float, zoom: Float) {
        val studio = owner.currentStoryStudio()
        if (!studio.artCropEditing) return
        val maxZoom = artMaxZoomFor(
            sourceWidth = studio.artPhotoSourceWidth,
            sourceHeight = studio.artPhotoSourceHeight,
            format = studio.artRecipe.format,
        )
        val draft = ArtPhotoCrop(
            focusX = focusX.coerceIn(0f, 1f),
            focusY = focusY.coerceIn(0f, 1f),
            zoom = zoom.coerceIn(ArtPhotoCrop.MIN_ZOOM, maxZoom),
        )
        val warning = artQualityWarningFor(
            sourceWidth = studio.artPhotoSourceWidth,
            sourceHeight = studio.artPhotoSourceHeight,
            format = studio.artRecipe.format,
            crop = draft,
        )
        owner.updateStudio {
            it.copy(
                artCropDraft = draft,
                artPhotoQualityWarning = warning,
            )
        }
    }

    fun centerCropFocus() {
        val draft = owner.currentStoryStudio().artCropDraft
        updateCrop(focusX = 0.5f, focusY = 0.5f, zoom = draft.zoom)
    }

    fun frameCrop() {
        updateCrop(focusX = 0.5f, focusY = 0.5f, zoom = ArtPhotoCrop.MIN_ZOOM)
    }

    fun applyCrop() {
        val studio = owner.currentStoryStudio()
        val photo = studio.artRecipe.photo ?: return
        if (!studio.artCropEditing) return
        if (studio.artPhotoBusy) return
        val draft = studio.artCropDraft
        owner.updateStudio { it.copy(artPhotoBusy = true, artPhotoError = null) }
        scope.launch {
            try {
                val updated = photo.copy(crop = draft)
                val record = ArtPhotoRecord(
                    background = studio.artRecipe.background,
                    photo = updated,
                )
                withContext(Dispatchers.IO) { deps.artPhotoStore.save(activityId, record) }
                val warning = artQualityWarningFor(
                    sourceWidth = owner.currentStoryStudio().artPhotoSourceWidth,
                    sourceHeight = owner.currentStoryStudio().artPhotoSourceHeight,
                    format = owner.currentStoryStudio().artRecipe.format,
                    crop = draft,
                )
                owner.updateStudio { state ->
                    state.copy(
                        artRecipe = state.artRecipe.copy(photo = updated),
                        artPhotoBusy = false,
                        artCropEditing = false,
                        artPhotoQualityWarning = warning,
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Log.w(ART_PHOTO_LOG_TAG, "Art photo store failed: ${error::class.simpleName}")
                owner.updateStudio {
                    it.copy(
                        artPhotoBusy = false,
                        artPhotoError = artPhotoErrorMessage(ArtPhotoImportError.STORAGE),
                    )
                }
            }
        }
    }

    fun requestRemovePhoto() {
        if (owner.currentStoryStudio().artRecipe.photo == null) return
        owner.updateStudio { it.copy(artShowRemoveConfirm = true) }
    }

    fun cancelRemovePhoto() {
        owner.updateStudio { it.copy(artShowRemoveConfirm = false) }
    }

    /** Confirmed removal: back to transparent, file deleted (F7 owns reset/delete). */
    fun removePhoto() {
        val studio = owner.currentStoryStudio()
        if (studio.artPhotoBusy) return
        owner.updateStudio {
            it.copy(
                artPhotoBusy = true,
                artPhotoError = null,
                artShowRemoveConfirm = false,
            )
        }
        scope.launch {
            try {
                withContext(Dispatchers.IO) { deps.artPhotoStore.remove(activityId) }
                owner.updateStudio { state ->
                    state.copy(
                        artRecipe = state.artRecipe.copy(
                            background = ArtBackgroundMode.TRANSPARENT,
                            photo = null,
                        ),
                        artPhotoBusy = false,
                        artCropEditing = false,
                        artCropDraft = ArtPhotoCrop(),
                        artPhotoSourceWidth = null,
                        artPhotoSourceHeight = null,
                        artPhotoQualityWarning = null,
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Log.w(ART_PHOTO_LOG_TAG, "Art photo store failed: ${error::class.simpleName}")
                owner.updateStudio {
                    it.copy(
                        artPhotoBusy = false,
                        artPhotoError = artPhotoErrorMessage(ArtPhotoImportError.STORAGE),
                    )
                }
            }
        }
    }

    /** Preview/crop loader for the UI: the caller owns the returned bitmap. */
    suspend fun loadPhotoBitmap(photo: ArtPhotoRef, format: ArtFormat, targetWidth: Int): Bitmap? =
        deps.artPhotoLoader.load(photo, format, targetWidth)

    /** Whole upright photo for the crop editor: the caller owns the returned bitmap. */
    suspend fun loadPhotoSource(photo: ArtPhotoRef, maxWidth: Int): Bitmap? =
        deps.artPhotoLoader.loadSource(photo, maxWidth)

    fun effectiveOffsetFor(block: ArtBlock, desired: ArtOffset): ArtOffset? =
        effectiveArtOffsetFor(appContext, owner.currentStoryStudio(), block, desired)

    fun refreshPhotoQualityWarning() {
        val studio = owner.currentStoryStudio()
        val warning = artQualityWarningFor(
            sourceWidth = studio.artPhotoSourceWidth,
            sourceHeight = studio.artPhotoSourceHeight,
            format = studio.artRecipe.format,
            crop = if (studio.artCropEditing) studio.artCropDraft else studio.artRecipe.photo?.crop,
        )
        // Keep the draft-agnostic warning only when it changed; the crop editor
        // already updates it on every keystroke.
        if (warning != studio.artPhotoQualityWarning) {
            owner.updateStudio { it.copy(artPhotoQualityWarning = warning) }
        }
    }
}
