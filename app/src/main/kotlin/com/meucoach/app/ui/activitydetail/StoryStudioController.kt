package com.meucoach.app.ui.activitydetail

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.work.WorkInfo
import com.meucoach.app.profile.ProfilePhotoStore
import com.meucoach.app.story.ArtPhotoImportError
import com.meucoach.app.story.ArtPhotoImporter
import com.meucoach.app.story.ArtPhotoLoader
import com.meucoach.app.story.ArtPhotoStore
import com.meucoach.app.story.ArtPngExporter
import com.meucoach.app.story.ArtRecipeStore
import com.meucoach.app.story.MapBackgroundRenderer
import com.meucoach.app.story.PhotoStoryExporter
import com.meucoach.app.story.StoryExportCoordinator
import com.meucoach.app.story.StoryExportFailureStore
import com.meucoach.app.story.StoryIntroStore
import com.meucoach.app.story.StoryPalette
import com.meucoach.app.story.StoryRecipeStore
import com.meucoach.app.story.StorySessionResolver
import com.meucoach.core.data.repository.StoredActivity
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtBlock
import com.meucoach.core.domain.story.ArtColor
import com.meucoach.core.domain.story.ArtFont
import com.meucoach.core.domain.story.ArtFormat
import com.meucoach.core.domain.story.ArtOffset
import com.meucoach.core.domain.story.ArtPhotoCrop
import com.meucoach.core.domain.story.ArtPhotoRef
import com.meucoach.core.domain.story.ArtRecipe
import com.meucoach.core.domain.story.ArtScrimMode
import com.meucoach.core.domain.story.ArtTemplate
import com.meucoach.core.domain.story.StoryCameraMode
import com.meucoach.core.domain.story.StoryDuration
import com.meucoach.core.domain.story.StoryExtra
import com.meucoach.core.domain.story.StoryMapStyle
import com.meucoach.core.domain.story.StoryMetricCatalog
import com.meucoach.core.domain.story.StoryMetricValues
import com.meucoach.core.domain.story.StoryMetricValuesResolver
import com.meucoach.core.domain.story.StoryPlan
import com.meucoach.core.domain.story.StoryPlanCalculator
import com.meucoach.core.domain.story.StoryPlanInvariants
import com.meucoach.core.domain.story.StoryPreset
import com.meucoach.core.domain.story.StoryRecipe
import com.meucoach.core.domain.story.StoryRouteStroke
import com.meucoach.core.model.AthleteProfile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Session/plan/worker dependencies of the Story Studio (<= 7 constructor params for detekt). */
internal class StoryStudioExportDeps @Inject constructor(
    val sessions: StorySessionResolver,
    val mapRenderer: MapBackgroundRenderer,
    val storyCoordinator: StoryExportCoordinator,
    val storyFailures: StoryExportFailureStore,
    val storyRecipe: StoryRecipeStore,
    val storyIntro: StoryIntroStore,
)

/** Art style, photo store, import/load and export dependencies of the Studio. */
internal class StoryStudioArtDeps @Inject constructor(
    val artRecipeStore: ArtRecipeStore,
    val artPhotoStore: ArtPhotoStore,
    val artPhotoImporter: ArtPhotoImporter,
    val artPhotoLoader: ArtPhotoLoader,
    val artPngExporter: ArtPngExporter,
    val photoStoryExporter: PhotoStoryExporter,
)

/**
 * State holder and operations of the Story Studio, transparent art, photo and
 * live photo export (ADR 0061, ARQ-01). Owns the studio slice of the screen
 * state; the view model mirrors it synchronously into [ActivityDetailUiState]
 * and only keeps detail loading, modality and deletion.
 */
internal class StoryStudioController @Inject constructor(
    private val exportDeps: StoryStudioExportDeps,
    private val artDeps: StoryStudioArtDeps,
    private val photoFilmDeps: PhotoFilmExportDeps,
    @ApplicationContext private val appContext: Context,
    private val profilePhotos: ProfilePhotoStore,
) {
    private data class Attachment(
        val scope: CoroutineScope,
        val activityId: String,
        val onStateChanged: (StoryStudioState) -> Unit,
    )

    private val _state = MutableStateFlow(StoryStudioState())
    val state: StateFlow<StoryStudioState> = _state.asStateFlow()

    /** Serializes updateState's read-transform-assign: a recompute completion
     *  resumed off the caller's thread must not publish a stale snapshot over
     *  a recipe edit that landed while it was computing. */
    private val stateLock = Any()

    private val _photoFilm = MutableStateFlow<PhotoFilmExportUiState>(PhotoFilmExportUiState.Idle)

    /** Foto viva progress lives outside the detail state so ticks only touch the Studio card (PER-06). */
    val photoFilm: StateFlow<PhotoFilmExportUiState> = _photoFilm.asStateFlow()

    private val _replayRequest = MutableStateFlow<StoryReplayRequest?>(null)

    /** One-shot request to open the foreground 3D replay renderer. */
    val replayRequest: StateFlow<StoryReplayRequest?> = _replayRequest.asStateFlow()

    private var attachment: Attachment? = null
    private val attached: Attachment
        get() = checkNotNull(attachment) { "StoryStudioController must be attached before use" }

    private var activity: StoredActivity? = null
    private var lthr: Int? = null

    /** Guards the studio plan/availability against out-of-order duration changes. */
    private var studioRevision = 0
    private var recomputeJob: Job? = null

    private class CachedInvariants(
        val stored: StoredActivity,
        val lthr: Int?,
        val current: PlannedSession?,
        val next: PlannedSession?,
        val invariants: StoryPlanInvariants?,
    ) {
        fun matches(stored: StoredActivity, lthr: Int?, current: PlannedSession?, next: PlannedSession?): Boolean =
            this.stored === stored &&
                this.lthr == lthr &&
                this.current == current &&
                this.next == next
    }

    /** PER-09: route/splits/zones/verdict reused across duration/camera edits. */
    @Volatile
    private var cachedInvariants: CachedInvariants? = null

    /** Keeps the decoded avatar only when the profile path actually changed. */
    private var avatarLoaded = false
    private var avatarPath: String? = null

    private lateinit var artExport: ArtExportController
    private lateinit var photoFilmController: PhotoFilmExportController
    private lateinit var photoController: ArtPhotoController
    private lateinit var exportController: StoryExportController

    fun attach(scope: CoroutineScope, activityId: String, onStateChanged: (StoryStudioState) -> Unit) {
        check(attachment == null) { "StoryStudioController is already attached" }
        attachment = Attachment(scope = scope, activityId = activityId, onStateChanged = onStateChanged)
        artExport = ArtExportController(
            scope = scope,
            exporter = artDeps.artPngExporter,
            artRecipeStore = artDeps.artRecipeStore,
            activityId = activityId,
            studio = { currentStoryStudio() },
            activity = { currentActivity() },
            applyStudio = { next -> updateStudio { next } },
        )
        photoFilmController = PhotoFilmExportController(
            scope = scope,
            deps = photoFilmDeps,
            activityId = activityId,
            studio = { currentStoryStudio() },
            activity = { currentActivity() },
            photoFilm = { _photoFilm.value },
            updatePhotoFilm = { transform -> _photoFilm.update(transform) },
        )
        photoFilmController.observe()
        photoController = ArtPhotoController(
            owner = this,
            deps = artDeps,
            scope = scope,
            activityId = activityId,
            appContext = appContext,
        )
        exportController = StoryExportController(
            owner = this,
            scope = scope,
            activityId = activityId,
            deps = exportDeps,
        )
    }

    internal fun currentStoryStudio(): StoryStudioUiState = _state.value.storyStudio

    internal fun currentStoryExport(): StoryExportUiState = _state.value.storyExport

    internal fun currentRecipe(): StoryRecipe = _state.value.storyStudio.recipe

    internal fun currentActivity(): StoredActivity? = activity

    internal fun currentLthr(): Int? = lthr

    internal fun updateState(transform: (StoryStudioState) -> StoryStudioState) {
        synchronized(stateLock) {
            val previous = _state.value
            val next = transform(previous)
            if (next == previous) return
            _state.value = next
            attachment?.onStateChanged?.invoke(next)
        }
    }

    internal fun updateStudio(transform: (StoryStudioUiState) -> StoryStudioUiState) {
        updateState { state ->
            val next = transform(state.storyStudio)
            if (next == state.storyStudio) state else state.copy(storyStudio = next)
        }
    }

    internal fun updateStoryExport(storyExport: StoryExportUiState) {
        updateState { state ->
            if (state.storyExport == storyExport) state else state.copy(storyExport = storyExport)
        }
    }

    internal fun publishReplayRequest(request: StoryReplayRequest) {
        _replayRequest.value = request
    }

    internal fun clearReplayRequest() {
        _replayRequest.value = null
    }

    // ---------------------------------------------------------------------
    // Profile visuals (avatar, sex) and one-time intro
    // ---------------------------------------------------------------------

    suspend fun loadInitialProfile(profile: AthleteProfile?) {
        val pending = prepareProfileVisuals(profile)
        val introSeen = withContext(Dispatchers.IO) { exportDeps.storyIntro.seen() }
        applyProfileVisuals(pending, introSeen)
    }

    suspend fun prepareProfileVisuals(profile: AthleteProfile?): PendingProfileVisuals {
        val newAvatarPath = profile?.avatarPath
        val avatarChanged = !avatarLoaded || newAvatarPath != avatarPath
        val avatar = if (avatarChanged) {
            withContext(Dispatchers.IO) { newAvatarPath?.let { profilePhotos.load(it, maxSize = 256) } }
        } else {
            null
        }
        return PendingProfileVisuals(
            avatarChanged = avatarChanged,
            avatar = avatar,
            sex = profile?.sex,
            avatarPath = newAvatarPath,
        )
    }

    fun applyProfileVisuals(pending: PendingProfileVisuals, introSeen: Boolean? = null) {
        if (pending.avatarChanged) {
            avatarLoaded = true
            avatarPath = pending.avatarPath
        }
        updateState { current ->
            current.copy(
                avatar = if (pending.avatarChanged) pending.avatar else current.avatar,
                sex = pending.sex,
                storyIntroSeen = introSeen ?: current.storyIntroSeen,
            )
        }
    }

    /** First-run explanation of the map/relief download, dismissed by the user. */
    fun dismissStoryIntro() {
        exportDeps.storyIntro.markSeen()
        updateState { it.copy(storyIntroSeen = true) }
    }

    // ---------------------------------------------------------------------
    // Loading and derived state
    // ---------------------------------------------------------------------

    suspend fun loadRecipe(distanceKm: Double?): StoryRecipe = withContext(Dispatchers.IO) {
        sanitizeRecipe(exportDeps.storyRecipe.load(), distanceKm)
    }

    suspend fun loadInitialArt(): ArtStudioLoad {
        val activityId = attached.activityId
        val artStyle = withContext(Dispatchers.IO) { artDeps.artRecipeStore.load() }
        val photoSnapshot = withContext(Dispatchers.IO) { artDeps.artPhotoStore.loadSnapshot(activityId) }
        val artEffective = artEffectiveRecipe(artStyle, photoSnapshot.record)
        val photoSize = photoSnapshot.record.photo?.let { record ->
            withContext(Dispatchers.IO) { artPhotoSourceSize(artDeps.artPhotoStore, record.photoId) }
        }
        val qualityWarning = artQualityWarningFor(
            sourceWidth = photoSize?.first,
            sourceHeight = photoSize?.second,
            format = artEffective.format,
            crop = photoSnapshot.record.photo?.crop,
        )
        return ArtStudioLoad(
            artRecipe = artEffective,
            missingPhotoWarning = photoSnapshot.missingPhoto,
            sourceWidth = photoSize?.first,
            sourceHeight = photoSize?.second,
            qualityWarning = qualityWarning,
            cropDraft = photoSnapshot.record.photo?.crop ?: ArtPhotoCrop(),
        )
    }

    suspend fun calculatePlan(activity: StoredActivity?, recipe: StoryRecipe, lthr: Int?): StoryStudioPlan =
        withContext(Dispatchers.Default) {
            val storyPlan = activity?.let { stored -> calculateStoryPlan(stored, recipe, lthr) }
            val artPlan = activity?.let { stored -> calculateArtPlan(stored, storyPlan) }
            val values = if (activity != null) {
                artPlan?.let { plan -> StoryMetricValuesResolver.from(plan, activity.localDate) }
            } else {
                null
            }
            StoryStudioPlan(
                storyPlan = storyPlan,
                artPlan = artPlan,
                extras = storyExtraOptions(values),
            )
        }

    internal suspend fun calculateStoryPlan(stored: StoredActivity, recipe: StoryRecipe, lthr: Int?): StoryPlan? {
        val planned = exportDeps.sessions.resolve(attached.activityId, stored.localDate)
        val targetSec = recipe.targetDurationSec(stored.imported.distanceM?.let { it / 1_000.0 })
        if (targetSec <= 0) return null
        return withContext(Dispatchers.Default) {
            val invariants = invariantsFor(stored, lthr, planned.current, planned.next)
            invariants?.let { StoryPlanCalculator.calculate(it, targetSec) }?.copy(localDate = stored.localDate)
        }
    }

    private fun invariantsFor(
        stored: StoredActivity,
        lthr: Int?,
        current: PlannedSession?,
        next: PlannedSession?,
    ): StoryPlanInvariants? {
        val cached = cachedInvariants
        if (cached != null && cached.matches(stored, lthr, current, next)) {
            return cached.invariants
        }
        val invariants = StoryPlanCalculator.invariants(
            activity = stored.imported,
            lthrBpm = lthr,
            session = current,
            nextSession = next,
        )
        cachedInvariants = CachedInvariants(stored, lthr, current, next, invariants)
        return invariants
    }

    /**
     * Art-only fallback (ADR 0075 §2.1): a route-based plan is reused when it
     * exists; otherwise the summary plan keeps the card available for indoor
     * activities without GPS. Video/cover/poster continue using [StoryStudioUiState.plan].
     */
    private fun calculateArtPlan(stored: StoredActivity, routePlan: StoryPlan?): StoryPlan? =
        routePlan ?: StoryPlanCalculator.calculateWithoutRoute(stored.imported)
            ?.copy(localDate = stored.localDate)

    private fun storyExtraOptions(values: StoryMetricValues?): List<StoryExtraOption> {
        // Without a plan (no GPS) no per-km value exists either: resolving
        // against empty values keeps every extra disabled with its own reason.
        val resolved = values ?: StoryMetricValues()
        return StoryExtra.entries.map { extra ->
            val availability = StoryMetricCatalog.availability(extra, resolved)
            StoryExtraOption(
                extra = extra,
                label = StoryMetricCatalog.label(extra),
                isAvailable = availability.isAvailable,
                reason = availability.reason?.label,
            )
        }
    }

    fun applyInitial(initial: StoryStudioInitial) {
        activity = initial.activity
        lthr = initial.lthr
        updateStudio { studio ->
            studio.copy(
                recipe = initial.recipe,
                distanceKm = initial.distanceKm,
                plan = initial.plan.storyPlan,
                artPlan = initial.plan.artPlan,
                extras = initial.plan.extras,
                artRecipe = initial.art.artRecipe,
                artMissingPhotoWarning = initial.art.missingPhotoWarning,
                artPhotoSourceWidth = initial.art.sourceWidth,
                artPhotoSourceHeight = initial.art.sourceHeight,
                artPhotoQualityWarning = initial.art.qualityWarning,
                artCropDraft = initial.art.cropDraft,
            )
        }
    }

    fun applyRefresh(
        activity: StoredActivity?,
        lthr: Int?,
        distanceKm: Double?,
        plan: StoryStudioPlan,
        recipe: StoryRecipe,
    ) {
        this.activity = activity
        this.lthr = lthr
        recomputeJob?.cancel()
        studioRevision++
        val current = _state.value.storyStudio
        if (current.recipe == recipe) {
            updateStudio {
                it.copy(
                    distanceKm = distanceKm,
                    plan = plan.storyPlan,
                    artPlan = plan.artPlan,
                    extras = plan.extras,
                )
            }
        }
    }

    fun applyDerived(activity: StoredActivity?, lthr: Int?, distanceKm: Double?, plan: StoryStudioPlan) {
        this.activity = activity
        this.lthr = lthr
        recomputeJob?.cancel()
        studioRevision++
        updateStudio {
            it.copy(
                distanceKm = distanceKm,
                plan = plan.storyPlan,
                artPlan = plan.artPlan,
                extras = plan.extras,
            )
        }
    }

    internal fun recomputeStoryPlan(recipe: StoryRecipe) {
        val stored = activity ?: return
        recomputeJob?.cancel()
        val targetSec = recipe.targetDurationSec(stored.imported.distanceM?.let { it / 1_000.0 })
        val currentPlan = _state.value.storyStudio.plan
        if (currentPlan == null || currentPlan.durationSec == targetSec.toFloat()) {
            studioRevision++
            return
        }
        val revision = ++studioRevision
        recomputeJob = attached.scope.launch {
            val plan = calculatePlan(stored, recipe, lthr)
            if (revision != studioRevision) return@launch
            updateStudio { studio ->
                studio.copy(
                    plan = plan.storyPlan,
                    artPlan = plan.artPlan,
                    extras = plan.extras,
                )
            }
        }
    }

    /**
     * Satellite left the Studio (MAP-08, ADR 0040 §2.4): a default saved by
     * an older build renders the dark style now. The enum value survives only
     * so old WorkManager jobs still decode.
     */
    @Suppress("DEPRECATION")
    private fun sanitizeRecipe(recipe: StoryRecipe, distanceKm: Double?): StoryRecipe {
        val migrated = if (recipe.mapStyle == StoryMapStyle.SATELLITE) {
            recipe.copy(mapStyle = StoryMapStyle.MEUCOACH_DARK)
        } else {
            recipe
        }
        return migrated.normalizedForDistance(distanceKm)
    }

    // ---------------------------------------------------------------------
    // Story Studio (recipe, preview and generation)
    // ---------------------------------------------------------------------

    fun openStoryStudio() {
        val current = _state.value.storyStudio
        val normalized = current.recipe.normalizedForDistance(storyDistanceKm(activity))
        if (normalized != current.recipe) {
            // A default saved before the pacing floor existed must not open
            // showing a frantic duration.
            updateStoryRecipe(normalized)
        }
        updateStudio { studio ->
            // A default saved on another run may carry extras this activity
            // does not have; the Studio only edits what it can show, and the
            // recipe is the source of truth.
            val available: (StoryExtra) -> Boolean = { extra ->
                studio.extras.firstOrNull { it.extra == extra }?.isAvailable == true
            }
            studio.copy(
                isOpen = true,
                recipe = studio.recipe.copy(extras = studio.recipe.extras.filter(available)),
                // The art card offers a smaller set: video-only extras
                // never come back from a saved default (ADR 0058 §2.6).
                artRecipe = studio.artRecipe.copy(
                    extras = studio.artRecipe.extras.filter { extra ->
                        extra in ArtRecipe.EXTRA_CHOICES && available(extra)
                    },
                ),
            )
        }
    }

    fun closeStoryStudio() {
        updateStudio { it.copy(isOpen = false) }
    }

    fun setStorySaveAsDefault(save: Boolean) {
        updateStudio { it.copy(saveAsDefault = save) }
    }

    fun selectStoryPreset(preset: StoryPreset) {
        val studio = _state.value.storyStudio
        val values = storyValues() ?: return
        val recipe = StoryRecipe.fromPreset(
            preset = preset,
            values = values,
            duration = studio.recipe.duration,
            mapStyle = studio.recipe.mapStyle,
            quality = studio.recipe.quality,
            routeStroke = studio.recipe.routeStroke,
            camera = studio.recipe.camera,
        )
        updateStoryRecipe(recipe)
    }

    fun selectStoryCamera(camera: StoryCameraMode) {
        val studio = _state.value.storyStudio
        if (studio.recipe.camera == camera) return
        // The chase flyover needs a calm timeline. The domain resolves the
        // distance-aware floor so pill, summary and export agree.
        updateStoryRecipe(studio.recipe.withCamera(camera, storyDistanceKm(activity)))
    }

    fun toggleStoryExtra(extra: StoryExtra) {
        val studio = _state.value.storyStudio
        val option = studio.extras.firstOrNull { it.extra == extra } ?: return
        val selected = extra in studio.recipe.extras
        if (!option.isAvailable && !selected) return
        if (!selected && studio.recipe.extras.size >= StoryRecipe.MAX_EXTRAS) return
        updateStudio { it.copy(recipe = it.recipe.toggleExtra(extra)) }
    }

    fun selectStoryDuration(duration: StoryDuration) {
        val studio = _state.value.storyStudio
        if (studio.recipe.duration == duration) return
        // The Studio disables illegal pills for chase; a stale tap must not
        // bypass the pacing floor.
        if (!studio.recipe.isDurationAllowed(duration, storyDistanceKm(activity))) return
        updateStoryRecipe(studio.recipe.copy(duration = duration))
    }

    fun selectStoryMapStyle(style: StoryMapStyle) {
        // Satellite is out of the MVP by license (ADR 0040 §2.4); the enum
        // value survives only so old WorkManager jobs still decode.
        if (style == StoryMapStyle.SATELLITE) return
        val studio = _state.value.storyStudio
        if (studio.recipe.mapStyle == style) return
        updateStudio { it.copy(recipe = it.recipe.copy(mapStyle = style)) }
    }

    fun selectStoryRouteStroke(stroke: StoryRouteStroke) {
        val studio = _state.value.storyStudio
        if (studio.recipe.routeStroke == stroke) return
        updateStudio { it.copy(recipe = it.recipe.copy(routeStroke = stroke)) }
    }

    /** Clears the saved default and returns the Studio to the documented recipe. */
    fun resetStoryRecipe() {
        exportDeps.storyRecipe.reset()
        updateStoryRecipe(StoryRecipe())
    }

    private fun updateStoryRecipe(recipe: StoryRecipe) {
        val current = _state.value.storyStudio
        val normalized = recipe.normalizedForDistance(storyDistanceKm(activity))
        if (current.recipe == normalized) return
        val durationChanged = current.recipe.duration != normalized.duration
        val cameraChanged = current.recipe.camera != normalized.camera
        updateStudio { it.copy(recipe = normalized) }
        photoFilmController.onRecipeChanged()
        // The chase floor changes the effective duration even when the pill is
        // AUTO, so a camera switch must rebuild the timeline.
        if (durationChanged || cameraChanged) recomputeStoryPlan(normalized)
    }

    private fun storyValues(): StoryMetricValues? = _state.value.storyStudio.plan?.let { plan ->
        StoryMetricValuesResolver.from(plan, activity?.localDate)
    }

    // ---------------------------------------------------------------------
    // Story Studio — transparent route art (ADR 0058)
    // ---------------------------------------------------------------------

    fun selectArtFormat(format: ArtFormat) {
        updateArtRecipe { it.copy(format = format) }
        refreshPhotoQualityWarning()
    }

    fun toggleArtExtra(extra: StoryExtra) {
        val studio = _state.value.storyStudio
        val option = studio.extras.firstOrNull { it.extra == extra } ?: return
        val selected = extra in studio.artRecipe.extras
        if (extra !in ArtRecipe.EXTRA_CHOICES) return
        if (!option.isAvailable && !selected) return
        updateArtRecipe { it.toggleExtra(extra) }
    }

    fun selectArtTextColor(color: ArtColor) {
        updateArtRecipe { it.copy(textColor = color) }
    }

    fun selectArtRouteColor(color: ArtColor) {
        updateArtRecipe { it.copy(routeColor = color) }
    }

    fun selectArtRouteStroke(stroke: StoryRouteStroke) {
        updateArtRecipe { it.copy(routeStroke = stroke) }
    }

    fun selectArtFont(font: ArtFont) {
        updateArtRecipe { it.copy(font = font) }
    }

    fun setArtSaveAsDefault(save: Boolean) {
        updateStudio { it.copy(artSaveAsDefault = save) }
    }

    /** Clears the saved default and returns the art to the documented recipe. */
    fun resetArtRecipe() {
        if (_state.value.storyStudio.artPhotoBusy) return
        artDeps.artRecipeStore.reset()
        updateStudio { state ->
            state.copy(
                artRecipe = ArtRecipe(),
                artPhotoError = null,
                artMissingPhotoWarning = false,
                artCropEditing = false,
                artCropDraft = ArtPhotoCrop(),
                artPhotoSourceWidth = null,
                artPhotoSourceHeight = null,
                artPhotoQualityWarning = null,
                artShowRemoveConfirm = false,
                artSelectedBlock = ArtBlock.DISTANCE,
                artExport = ArtExportUiState.Idle,
            )
        }
        val activityId = attached.activityId
        attached.scope.launch {
            try {
                withContext(Dispatchers.IO) { artDeps.artPhotoStore.remove(activityId) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Log.w(ART_PHOTO_LOG_TAG, "Art photo reset failed: ${error::class.simpleName}")
                updateStudio {
                    it.copy(artPhotoError = artPhotoErrorMessage(ArtPhotoImportError.STORAGE))
                }
            }
        }
    }

    /**
     * Every real edit invalidates a previous confirmation or error (P1-4).
     * An export in flight is not cancelled: its completion compares the
     * captured recipe and discards itself if the art changed (P0-3).
     */
    internal fun updateArtRecipe(transform: (ArtRecipe) -> ArtRecipe) {
        var changed = false
        updateStudio { state ->
            val current = state.artRecipe
            val next = transform(current)
            if (next == current) return@updateStudio state
            changed = true
            state.copy(artRecipe = next)
        }
        if (changed) {
            artExport.onRecipeChanged()
            photoFilmController.onRecipeChanged()
        }
    }

    internal fun refreshPhotoQualityWarning() {
        photoController.refreshPhotoQualityWarning()
    }

    /** Compartilhar: render + publish, then the share sheet opens on Done. */
    fun shareArt() = artExport.share()

    /** Direct Instagram Stories hand-off with the transparent card as a sticker (ADR 0076). */
    fun shareArtToInstagram() = artExport.share(ArtShareTarget.INSTAGRAM)

    /** Salvar: render + publish without opening the share sheet (JPG in photo, PNG transparent). */
    fun saveArtPng() = artExport.save()

    /** Re-runs the last Compartilhar/Salvar after a failure. */
    fun retryArtExport() = artExport.retry()

    /**
     * Compartilhar vídeo: renders the foto viva (photo + animated route, HUD
     * and avatar pin) and opens the share sheet on Done.
     */
    fun sharePhotoStory() = photoFilmController.share()

    /** Salvar vídeo: renders the foto viva without opening the share sheet. */
    fun savePhotoStory() = photoFilmController.save()

    /** Re-runs the last Compartilhar vídeo/Salvar vídeo after a failure. */
    fun retryPhotoStory() = photoFilmController.retry()

    /** Cancels an in-flight foto viva encode; the Studio goes back to idle. */
    fun cancelPhotoStory() = photoFilmController.cancel()

    /**
     * Marks the film share handoff as delivered: the sheet opens once per
     * Done; rotating, switching tabs or reopening the Studio must not replay
     * the same Uri.
     */
    fun consumePhotoStoryShare() = photoFilmController.consumeShare()

    /**
     * Marks the share handoff as delivered (P0-2): the sheet opens once per
     * Done; rotating, switching tabs or reopening the Studio must not replay
     * the same Uri from the state that lives in the view model.
     */
    fun consumeArtShare() = artExport.consumeShare()

    // ---------------------------------------------------------------------
    // Story video export and 3D replay
    // ---------------------------------------------------------------------

    fun generateStory(palette: StoryPalette) = exportController.generateStory(palette)

    /** Retry from the error card, without asking the user to reopen the Studio. */
    fun retryStory(palette: StoryPalette) = exportController.generateStory(palette)

    /** The screen opened the 3D renderer; clear the one-shot request. */
    fun consumeReplayRequest() = exportController.consumeReplayRequest()

    fun onReplayResult(resultCode: Int, data: Intent?) = exportController.onReplayResult(resultCode, data)

    /** Real cancellation (ADR 0018): the WorkManager job stops the codec between frames. */
    fun cancelStory() = exportController.cancelStory()

    /** Keeps the card in sync with the background WorkManager job (progress, result, failure). */
    fun observeStoryExport() = exportController.observeStoryExport()

    internal fun applyWorkInfo(workInfo: WorkInfo?) = exportController.applyWorkInfo(workInfo)

    // ---------------------------------------------------------------------
    // Art photo and layout actions
    // ---------------------------------------------------------------------

    fun selectBackground(mode: ArtBackgroundMode) = photoController.selectBackground(mode)

    fun selectTemplate(template: ArtTemplate) = photoController.selectTemplate(template)

    fun selectArtScrim(scrim: ArtScrimMode) = photoController.selectArtScrim(scrim)

    fun selectBlock(block: ArtBlock) = photoController.selectBlock(block)

    fun selectAllBlocks() = photoController.selectAllBlocks()

    fun nudgeBlock(block: ArtBlock, dx: Float, dy: Float) = photoController.nudgeBlock(block, dx, dy)

    fun setTextScale(percent: Int) = photoController.setTextScale(percent)

    fun pickPhoto(uri: Uri?) = photoController.pickPhoto(uri)

    fun retryPhotoImport() = photoController.retryPhotoImport()

    fun dismissPhotoError() = photoController.dismissPhotoError()

    fun dismissMissingPhotoWarning() = photoController.dismissMissingPhotoWarning()

    fun openCrop() = photoController.openCrop()

    fun cancelCrop() = photoController.cancelCrop()

    fun updateCrop(focusX: Float, focusY: Float, zoom: Float) = photoController.updateCrop(focusX, focusY, zoom)

    fun centerCropFocus() = photoController.centerCropFocus()

    fun frameCrop() = photoController.frameCrop()

    fun applyCrop() = photoController.applyCrop()

    fun requestRemovePhoto() = photoController.requestRemovePhoto()

    fun cancelRemovePhoto() = photoController.cancelRemovePhoto()

    fun removePhoto() = photoController.removePhoto()

    /** Preview/crop loader for the UI: the caller owns the returned bitmap. */
    suspend fun loadPhotoBitmap(photo: ArtPhotoRef, format: ArtFormat, targetWidth: Int): Bitmap? =
        photoController.loadPhotoBitmap(photo, format, targetWidth)

    /** Whole upright photo for the crop editor: the caller owns the returned bitmap. */
    suspend fun loadPhotoSource(photo: ArtPhotoRef, maxWidth: Int): Bitmap? =
        photoController.loadPhotoSource(photo, maxWidth)

    internal fun effectiveOffsetFor(block: ArtBlock, desired: ArtOffset): ArtOffset? =
        photoController.effectiveOffsetFor(block, desired)

    // ---------------------------------------------------------------------
    // Deletion cleanup (best effort, never fails the activity delete)
    // ---------------------------------------------------------------------

    suspend fun cleanupAfterDelete() {
        val activityId = attached.activityId
        exportDeps.storyCoordinator.cancel(activityId)
        exportDeps.storyFailures.clear(activityId)
        // ADR 0109: soft-delete keeps the photo/art in the trash until the
        // definitive purge (DataManagementViewModel, TrashPurgeWorker or reset).
        // Cancel exports and drop in-memory exporters so a restored activity
        // never reuses a video/image from before the trash.
        photoFilmController.cancel()
        photoFilmDeps.failures.clear(activityId)
        runCatching { artDeps.artPngExporter.invalidate() }
            .onFailure { Log.w(ART_PHOTO_LOG_TAG, "Art exporter invalidate failed: ${it::class.simpleName}") }
        runCatching { artDeps.photoStoryExporter.invalidate() }
            .onFailure { Log.w(ART_PHOTO_LOG_TAG, "Photo story exporter invalidate failed: ${it::class.simpleName}") }
    }

    companion object {
        /** Accessible nudge step: 2% of the canvas per tap (PRD §5.3). */
        const val NUDGE_STEP = StoryStudioLimits.NUDGE_STEP

        /** Crop focus step for the accessible arrows: 2% of the source. */
        const val CROP_FOCUS_STEP = StoryStudioLimits.CROP_FOCUS_STEP

        /** Crop zoom step for the accessible −/+ controls. */
        const val CROP_ZOOM_STEP = StoryStudioLimits.CROP_ZOOM_STEP

        /** Crop side below this allows upscale with a strong warning. */
        const val MIN_CROP_SIDE = StoryStudioLimits.MIN_CROP_SIDE

        /** Crop side below this shows the soft low-resolution warning. */
        const val LOW_RES_SIDE = StoryStudioLimits.LOW_RES_SIDE

        const val PHOTO_LOW_SOFT = StoryStudioLimits.PHOTO_LOW_SOFT
        const val PHOTO_LOW_STRONG = StoryStudioLimits.PHOTO_LOW_STRONG
        const val PHOTO_MISSING_WARNING = StoryStudioLimits.PHOTO_MISSING_WARNING
    }
}
