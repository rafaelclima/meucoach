package com.meucoach.app.ui.activitydetail

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import com.meucoach.app.application.GetSessionComparison
import com.meucoach.app.application.GradeWorkoutUseCase
import com.meucoach.app.application.LinkImportedActivityToSession
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.app.story.StoryPalette
import com.meucoach.app.time.TimeProvider
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.StoredActivity
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtBlock
import com.meucoach.core.domain.story.ArtColor
import com.meucoach.core.domain.story.ArtFont
import com.meucoach.core.domain.story.ArtFormat
import com.meucoach.core.domain.story.ArtOffset
import com.meucoach.core.domain.story.ArtPhotoRef
import com.meucoach.core.domain.story.ArtScrimMode
import com.meucoach.core.domain.story.ArtTemplate
import com.meucoach.core.domain.story.StoryCameraMode
import com.meucoach.core.domain.story.StoryDuration
import com.meucoach.core.domain.story.StoryExtra
import com.meucoach.core.domain.story.StoryMapStyle
import com.meucoach.core.domain.story.StoryPreset
import com.meucoach.core.domain.story.StoryRouteStroke
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ModalitySource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@Suppress("LongParameterList")
@HiltViewModel
class ActivityDetailViewModel @Inject internal constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ActivityRepository,
    private val profileRepository: ProfileRepository,
    private val timeProvider: TimeProvider,
    private val comparisons: GetSessionComparison,
    private val plans: TrainingPlanRepository,
    private val sessionLinks: LinkImportedActivityToSession,
    private val studio: StoryStudioController,
    private val firstRunTips: FirstRunTipStore? = null,
    gradeWorkout: GradeWorkoutUseCase? = null,
) : ViewModel() {
    internal val activityId: String = checkNotNull(savedStateHandle[ARG_ACTIVITY_ID]) {
        "Activity detail requires an activityId"
    }
    private val _uiState = MutableStateFlow(ActivityDetailUiState())
    val uiState: StateFlow<ActivityDetailUiState> = _uiState.asStateFlow()

    /** One-shot request to open the foreground 3D replay renderer. */
    val replayRequest: StateFlow<StoryReplayRequest?> = studio.replayRequest

    /** Foto viva progress isolated from [uiState] so ticks only recompose its Studio card (PER-06). */
    val photoFilm: StateFlow<PhotoFilmExportUiState> = studio.photoFilm

    private val deriver = ActivityDetailDeriver(
        comparisons = comparisons,
        plans = plans,
        sessionLinks = sessionLinks,
        timeProvider = timeProvider,
        calculateStudioPlan = studio::calculatePlan,
        gradeWorkout = gradeWorkout,
    )

    private val linkFeedback = ActivityDetailLinkFeedbackController(
        scope = viewModelScope,
        activityId = activityId,
        deps = ActivityDetailLinkFeedbackDeps(
            repository = repository,
            sessionLinks = sessionLinks,
            timeProvider = timeProvider,
        ),
        currentState = { _uiState.value },
        updateState = { transform -> _uiState.update(transform) },
        refreshDerived = ::refreshDerivedAfterChange,
    )

    /** First resume belongs to the initial composition; the init load already ran. */
    private var firstResumeHandled = false

    /** Guards refresh loads against newer refreshes and concurrent modality saves. */
    private var loadRevision = 0
    private var modalityEpoch = 0

    private var initialLoadJob: Job? = null

    init {
        studio.attach(
            scope = viewModelScope,
            activityId = activityId,
            onStateChanged = ::applyStudioState,
        )
        initialLoadJob = viewModelScope.launch {
            loadInitialDetail()
        }
        studio.observeStoryExport()
    }

    private fun applyStudioState(state: StoryStudioState) {
        _uiState.update {
            it.copy(
                storyExport = state.storyExport,
                storyStudio = state.storyStudio,
                storyIntroSeen = state.storyIntroSeen,
                avatar = state.avatar,
                sex = state.sex,
            )
        }
    }

    /**
     * Lifecycle hook: the first resume is the initial composition (the init
     * load already covered it); later resumes reload profile/activity and
     * recompute derived state without touching Studio or modality save state.
     */
    fun onScreenResumed() {
        if (!firstResumeHandled) {
            firstResumeHandled = true
            return
        }
        if (_uiState.value.deleted) return
        val revision = ++loadRevision
        viewModelScope.launch {
            initialLoadJob?.join()
            if (revision != loadRevision) return@launch
            refreshDetail(revision)
        }
    }

    private suspend fun openActivityForDetail(): StoredActivity? =
        // Legacy UNKNOWN imports with a real route heal to outdoor on open
        // (ADR 0085), without decoding the sample blob twice.
        repository.openActivityWithModalityHeal(activityId)

    /** Recomputes derived detail after an in-place activity edit (link/undo/feedback). */
    private suspend fun refreshDerivedAfterChange(activity: StoredActivity?) {
        val state = _uiState.value
        val derived = deriver.derive(activity, studio.currentRecipe(), state.lthr)
        studio.applyDerived(
            activity = activity,
            lthr = state.lthr,
            distanceKm = activity?.imported?.distanceM?.let { it / 1_000.0 },
            plan = derived.studioPlan,
        )
        _uiState.update { current ->
            val updated = if (activity != null) current.copy(activity = activity) else current
            updated.withDerived(derived)
        }
    }

    private fun ActivityDetailUiState.withDerived(derived: DetailDerived): ActivityDetailUiState = copy(
        insights = derived.insights,
        hrZones = derived.hrZones,
        calibrationCandidate = derived.calibrationCandidate,
        comparison = derived.comparison,
        workoutFeedback = derived.workoutFeedback,
        chartData = derived.chartData,
        routeData = derived.routeData,
        hasHeartRateSamples = derived.hasHeartRateSamples,
        sessionLinkCandidate = derived.sessionLinkCandidate,
        nextPlanStep = derived.nextPlanStep,
    )

    fun retryLoad() {
        val state = _uiState.value
        if (state.activity == null && state.isLoading && state.loadError == null) return
        loadRevision++
        initialLoadJob?.cancel()
        initialLoadJob = null
        _uiState.update {
            it.copy(
                isLoading = true,
                loadError = null,
                notFound = false,
            )
        }
        initialLoadJob = viewModelScope.launch {
            loadInitialDetail()
        }
    }

    /**
     * PER-02: emits the activity/hero as soon as the run opens, then loads
     * profile, recipe, art and derived projections in parallel. `isLoading`
     * stays true until the derived sections are ready, so the UI shows only
     * the real base data and never flashes "missing" placeholders.
     */
    private suspend fun loadInitialDetail() {
        val epochAtStart = modalityEpoch
        try {
            val activity = openActivityForDetail()
            val distanceKm = activity?.imported?.distanceM?.let { it / 1_000.0 }
            _uiState.update { current ->
                current.copy(
                    isLoading = true,
                    activity = activity,
                    notFound = false,
                    loadError = null,
                    importWarnings = activity?.importWarnings.orEmpty(),
                )
            }
            coroutineScope {
                val profileDeferred = async { profileRepository.getProfile() }
                val recipeDeferred = async { studio.loadRecipe(distanceKm) }
                val artDeferred = async { studio.loadInitialArt() }
                val profile = profileDeferred.await()
                val lthr = profile?.lactateThresholdHeartRate
                val profileVisualsDeferred = async { studio.loadInitialProfile(profile) }
                val recipe = recipeDeferred.await()
                val derived = deriver.derive(activity, recipe, lthr)
                // A modality edit during the progressive load mutates the
                // activity under us; recompute from the latest state.
                val latestActivity = if (epochAtStart != modalityEpoch) _uiState.value.activity else activity
                val finalDerived = if (latestActivity !== activity) {
                    deriver.derive(latestActivity, recipe, lthr)
                } else {
                    derived
                }
                // The first detail opening with a route plan arms the one-time
                // Story tip; an art-only detail never learns about it.
                val hasStoryPlan = finalDerived.studioPlan.storyPlan != null
                val tipDeferred = async {
                    if (hasStoryPlan) {
                        withContext(Dispatchers.IO) {
                            runCatching { firstRunTips?.markPending(FirstRunTipIds.RUN_DETAIL_STORY) }
                            firstRunTips?.isDue(FirstRunTipIds.RUN_DETAIL_STORY) == true
                        }
                    } else {
                        false
                    }
                }
                val art = artDeferred.await()
                profileVisualsDeferred.await()
                val showStoryTip = tipDeferred.await()
                studio.applyInitial(
                    StoryStudioInitial(
                        activity = latestActivity,
                        lthr = lthr,
                        distanceKm = latestActivity?.imported?.distanceM?.let { it / 1_000.0 },
                        recipe = recipe,
                        plan = finalDerived.studioPlan,
                        art = art,
                    ),
                )
                // update(), not a fresh state: the WorkManager observer may have
                // restored a Generating/Done story while this load was running.
                _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        activity = latestActivity,
                        notFound = latestActivity == null,
                        loadError = null,
                        lthr = lthr,
                        importWarnings = latestActivity?.importWarnings.orEmpty(),
                        showStoryTip = showStoryTip,
                    ).withDerived(finalDerived).let { updated ->
                        linkFeedback.withoutStaleReceipt(updated, latestActivity?.id, finalDerived.comparison)
                    }
                }
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.w(TAG, "Initial detail load failed: ${error::class.simpleName}")
            _uiState.update {
                it.copy(
                    isLoading = false,
                    loadError = LOAD_ERROR_MESSAGE,
                )
            }
        }
    }

    private suspend fun refreshDetail(revision: Int) {
        try {
            val epochAtStart = modalityEpoch
            val activity = openActivityForDetail()
            val profile = profileRepository.getProfile()
            val lthr = profile?.lactateThresholdHeartRate
            val pendingProfile = studio.prepareProfileVisuals(profile)
            val recipe = studio.currentRecipe()
            val derived = deriver.derive(activity, recipe, lthr)
            if (revision != loadRevision || epochAtStart != modalityEpoch) return
            studio.applyProfileVisuals(pendingProfile)
            val distanceKm = activity?.imported?.distanceM?.let { it / 1_000.0 }
            studio.applyRefresh(
                activity = activity,
                lthr = lthr,
                distanceKm = distanceKm,
                plan = derived.studioPlan,
                recipe = recipe,
            )
            _uiState.update { current ->
                current.copy(
                    isLoading = false,
                    activity = activity,
                    notFound = activity == null,
                    loadError = null,
                    lthr = lthr,
                    importWarnings = activity?.importWarnings.orEmpty(),
                ).withDerived(derived).let { updated ->
                    linkFeedback.withoutStaleReceipt(updated, activity?.id, derived.comparison)
                }
            }
            val latestRecipe = studio.currentRecipe()
            if (latestRecipe != recipe) studio.recomputeStoryPlan(latestRecipe)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            // Keep the last good state on a refresh failure; the next resume
            // retries without blanking the screen.
            Log.w(TAG, "Detail refresh failed: ${error::class.simpleName}")
        }
    }

    /** User correction of where the workout happened (ADR 0085). */
    fun updateModality(modality: ActivityModality, inclinePercent: Double? = null) {
        if (_uiState.value.modalitySave is ModalitySaveUiState.Saving) return
        val base = _uiState.value.activity
        modalityEpoch++
        if (base == null) {
            _uiState.update { it.copy(modalitySave = ModalitySaveUiState.Error(MODALITY_SAVE_FAILED)) }
            return
        }
        _uiState.update { it.copy(modalitySave = ModalitySaveUiState.Saving) }
        viewModelScope.launch {
            try {
                val updated = repository.updateModality(activityId, modality, inclinePercent)
                if (!updated) {
                    modalityEpoch++
                    _uiState.update {
                        it.copy(modalitySave = ModalitySaveUiState.Error(MODALITY_SAVE_FAILED))
                    }
                    return@launch
                }
                val latest = _uiState.value.activity ?: base
                val stored = latest.copy(
                    imported = latest.imported.copy(
                        modality = modality,
                        modalitySource = if (modality == ActivityModality.UNKNOWN) {
                            null
                        } else {
                            ModalitySource.USER
                        },
                        inclinePercent = if (modality == ActivityModality.TREADMILL) inclinePercent else null,
                    ),
                )
                val state = _uiState.value
                val derived = deriver.derive(stored, studio.currentRecipe(), state.lthr)
                studio.applyDerived(
                    activity = stored,
                    lthr = state.lthr,
                    distanceKm = stored.imported.distanceM?.let { distance -> distance / 1_000.0 },
                    plan = derived.studioPlan,
                )
                modalityEpoch++
                _uiState.update {
                    it.copy(
                        activity = stored,
                        importWarnings = stored.importWarnings,
                        modalitySave = ModalitySaveUiState.Saved,
                    ).withDerived(derived)
                }
            } catch (cancellation: CancellationException) {
                modalityEpoch++
                throw cancellation
            } catch (error: Exception) {
                Log.w(TAG, "Modality update failed: ${error::class.simpleName}")
                modalityEpoch++
                _uiState.update {
                    it.copy(modalitySave = ModalitySaveUiState.Error(MODALITY_SAVE_FAILED))
                }
            }
        }
    }

    /** Clears a previous confirmation/error as soon as the user edits the card. */
    fun resetModalitySave() {
        _uiState.update { state ->
            if (state.modalitySave is ModalitySaveUiState.Saving) {
                state
            } else {
                state.copy(modalitySave = ModalitySaveUiState.Idle)
            }
        }
    }

    /** Records the user's RPE/note for this run (ADR 0107); never feeds load. */
    fun saveFeedback(rpe: Int?, note: String?) = linkFeedback.saveFeedback(rpe, note)

    /** Clears a previous confirmation/error as soon as the user edits the feedback card. */
    fun resetFeedbackSave() = linkFeedback.resetFeedbackSave()

    /** Links this free run to the same-day planned session shown in the preview (ADR 0106). */
    fun confirmSessionLink() = linkFeedback.confirmSessionLink()

    /** Undoes the last link created in this screen; rejects stale receipts safely. */
    fun undoSessionLink() = linkFeedback.undoSessionLink()

    fun clearSessionLinkError() = linkFeedback.clearSessionLinkError()

    fun consumeSessionLinkFeedback() = linkFeedback.consumeSessionLinkFeedback()

    /** Clears the one-shot link celebration; the feedback card stays (ADR 0111). */
    fun consumeWorkoutFeedbackCelebration() = linkFeedback.consumeWorkoutFeedbackCelebration()

    fun deleteActivity() {
        val current = _uiState.value
        if (current.isDeleting || current.activity == null) return
        _uiState.update { it.copy(isDeleting = true, deleteError = null) }
        viewModelScope.launch {
            val deleted = runCatching { repository.deleteActivity(activityId) }
                .getOrElse { error ->
                    if (error is CancellationException) throw error
                    false
                }
            if (deleted) {
                studio.cleanupAfterDelete()
            }
            _uiState.update {
                if (deleted) {
                    it.copy(isDeleting = false, deleted = true)
                } else {
                    it.copy(
                        isDeleting = false,
                        deleteError = "Não foi possível apagar a corrida. Tente de novo.",
                    )
                }
            }
        }
    }

    fun clearDeleteError() {
        _uiState.update { it.copy(deleteError = null) }
    }

    // ---------------------------------------------------------------------
    // Story Studio / art / photo / export delegation (ARQ-01)
    // ---------------------------------------------------------------------

    fun openStoryStudio() = studio.openStoryStudio()

    fun closeStoryStudio() = studio.closeStoryStudio()

    fun setStorySaveAsDefault(save: Boolean) = studio.setStorySaveAsDefault(save)

    fun selectStoryPreset(preset: StoryPreset) = studio.selectStoryPreset(preset)

    fun selectStoryCamera(camera: StoryCameraMode) = studio.selectStoryCamera(camera)

    fun toggleStoryExtra(extra: StoryExtra) = studio.toggleStoryExtra(extra)

    fun selectStoryDuration(duration: StoryDuration) = studio.selectStoryDuration(duration)

    fun selectStoryMapStyle(style: StoryMapStyle) = studio.selectStoryMapStyle(style)

    fun selectStoryRouteStroke(stroke: StoryRouteStroke) = studio.selectStoryRouteStroke(stroke)

    fun resetStoryRecipe() = studio.resetStoryRecipe()

    fun selectArtFormat(format: ArtFormat) = studio.selectArtFormat(format)

    fun toggleArtExtra(extra: StoryExtra) = studio.toggleArtExtra(extra)

    fun selectArtTextColor(color: ArtColor) = studio.selectArtTextColor(color)

    fun selectArtRouteColor(color: ArtColor) = studio.selectArtRouteColor(color)

    fun selectArtRouteStroke(stroke: StoryRouteStroke) = studio.selectArtRouteStroke(stroke)

    fun selectArtFont(font: ArtFont) = studio.selectArtFont(font)

    fun setArtSaveAsDefault(save: Boolean) = studio.setArtSaveAsDefault(save)

    fun resetArtRecipe() = studio.resetArtRecipe()

    fun shareArt() = studio.shareArt()

    fun shareArtToInstagram() = studio.shareArtToInstagram()

    fun saveArtPng() = studio.saveArtPng()

    fun retryArtExport() = studio.retryArtExport()

    fun sharePhotoStory() = studio.sharePhotoStory()

    fun savePhotoStory() = studio.savePhotoStory()

    fun retryPhotoStory() = studio.retryPhotoStory()

    fun cancelPhotoStory() = studio.cancelPhotoStory()

    fun consumePhotoStoryShare() = studio.consumePhotoStoryShare()

    fun consumeArtShare() = studio.consumeArtShare()

    fun generateStory(palette: StoryPalette) = studio.generateStory(palette)

    fun retryStory(palette: StoryPalette) = studio.retryStory(palette)

    fun consumeReplayRequest() = studio.consumeReplayRequest()

    fun onReplayResult(resultCode: Int, data: Intent?) = studio.onReplayResult(resultCode, data)

    fun dismissStoryIntro() = studio.dismissStoryIntro()

    fun cancelStory() = studio.cancelStory()

    fun selectBackground(mode: ArtBackgroundMode) = studio.selectBackground(mode)

    fun nudgeBlock(block: ArtBlock, dx: Float, dy: Float) = studio.nudgeBlock(block, dx, dy)

    fun setTextScale(percent: Int) = studio.setTextScale(percent)

    fun selectTemplate(template: ArtTemplate) = studio.selectTemplate(template)

    fun selectArtScrim(scrim: ArtScrimMode) = studio.selectArtScrim(scrim)

    fun selectBlock(block: ArtBlock) = studio.selectBlock(block)

    fun selectAllBlocks() = studio.selectAllBlocks()

    fun pickPhoto(uri: Uri?) = studio.pickPhoto(uri)

    fun retryPhotoImport() = studio.retryPhotoImport()

    fun dismissPhotoError() = studio.dismissPhotoError()

    fun dismissMissingPhotoWarning() = studio.dismissMissingPhotoWarning()

    fun openCrop() = studio.openCrop()

    fun updateCrop(focusX: Float, focusY: Float, zoom: Float) = studio.updateCrop(focusX, focusY, zoom)

    fun centerCropFocus() = studio.centerCropFocus()

    fun frameCrop() = studio.frameCrop()

    fun applyCrop() = studio.applyCrop()

    fun cancelCrop() = studio.cancelCrop()

    fun requestRemovePhoto() = studio.requestRemovePhoto()

    fun cancelRemovePhoto() = studio.cancelRemovePhoto()

    fun removePhoto() = studio.removePhoto()

    suspend fun loadPhotoBitmap(photo: ArtPhotoRef, format: ArtFormat, targetWidth: Int): Bitmap? =
        studio.loadPhotoBitmap(photo, format, targetWidth)

    /** Whole upright photo for the crop editor: the caller owns the returned bitmap. */
    suspend fun loadPhotoSource(photo: ArtPhotoRef, maxWidth: Int): Bitmap? = studio.loadPhotoSource(photo, maxWidth)

    internal fun effectiveOffsetFor(block: ArtBlock, desired: ArtOffset): ArtOffset? =
        studio.effectiveOffsetFor(block, desired)

    /** Internal so the state machine can be exercised directly from the tests. */
    internal fun applyWorkInfo(workInfo: WorkInfo?) = studio.applyWorkInfo(workInfo)

    companion object {
        const val ARG_ACTIVITY_ID = "activityId"
        private const val TAG = "ActivityDetailVM"

        /** Accessible nudge step: 2% of the canvas per tap (PRD §5.3). */
        const val NUDGE_STEP = StoryStudioController.NUDGE_STEP

        /** Crop focus step for the accessible arrows: 2% of the source. */
        const val CROP_FOCUS_STEP = StoryStudioController.CROP_FOCUS_STEP

        /** Crop zoom step for the accessible −/+ controls. */
        const val CROP_ZOOM_STEP = StoryStudioController.CROP_ZOOM_STEP

        /** Crop side below this allows upscale with a strong warning. */
        const val MIN_CROP_SIDE = StoryStudioController.MIN_CROP_SIDE

        /** Crop side below this shows the soft low-resolution warning. */
        const val LOW_RES_SIDE = StoryStudioController.LOW_RES_SIDE

        const val PHOTO_LOW_SOFT = StoryStudioController.PHOTO_LOW_SOFT
        const val PHOTO_LOW_STRONG = StoryStudioController.PHOTO_LOW_STRONG
        const val PHOTO_MISSING_WARNING = StoryStudioController.PHOTO_MISSING_WARNING
        const val MODALITY_SAVE_FAILED = "Não foi possível salvar. Tente de novo."
        const val FEEDBACK_SAVE_FAILED = ActivityDetailLinkFeedbackController.FEEDBACK_SAVE_FAILED
        const val SESSION_LINK_FAILED = ActivityDetailLinkFeedbackController.SESSION_LINK_FAILED
        const val SESSION_UNLINK_FAILED = ActivityDetailLinkFeedbackController.SESSION_UNLINK_FAILED
        const val LOAD_ERROR_MESSAGE = "Não foi possível carregar a corrida."
        const val MAX_FEEDBACK_NOTE_LENGTH = ActivityDetailLinkFeedbackController.MAX_FEEDBACK_NOTE_LENGTH
    }
}
