package com.meucoach.app.ui.activitydetail

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Typeface
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meucoach.app.story.ArtContrast
import com.meucoach.app.story.InstagramStoryShare
import com.meucoach.app.story.PhotoStoryFrameRenderer
import com.meucoach.app.story.StoryArtRenderer
import com.meucoach.app.story.family
import com.meucoach.app.story.typeface
import com.meucoach.core.designsystem.component.McCallout
import com.meucoach.core.designsystem.component.McCalloutTone
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McPillShape
import com.meucoach.core.designsystem.theme.McShapes
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtBlock
import com.meucoach.core.domain.story.ArtColor
import com.meucoach.core.domain.story.ArtFont
import com.meucoach.core.domain.story.ArtFormat
import com.meucoach.core.domain.story.ArtPhotoRef
import com.meucoach.core.domain.story.ArtRecipe
import com.meucoach.core.domain.story.ArtScrimMode
import com.meucoach.core.domain.story.ArtTemplate
import com.meucoach.core.domain.story.PhotoStoryTimeline
import com.meucoach.core.domain.story.StoryElapsedCalculator
import com.meucoach.core.domain.story.StoryPlan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.Locale

/** Preview bitmap size of the art tab: half of the 1080 export width. */
internal const val ART_PREVIEW_WIDTH = 540
private const val PHOTO_THUMBNAIL_WIDTH = 540

/**
 * Preview bitmap and clock of the foto viva tab: 360×640 at 8 fps. The export
 * stays 1080×1920 at 30 fps; the preview is a small live thumbnail, so the
 * lower resolution and frame rate cut CPU and allocations by ~4× without
 * changing the on-screen art (the same renderer and prepared layout).
 */
private const val FILM_PREVIEW_WIDTH = 360
private const val FILM_PREVIEW_HEIGHT = 640
private const val FILM_PREVIEW_FPS = 8f
private const val FILM_PREVIEW_TICK_MS = 125L

/** Preview box of the foto viva tab: 9:16 at a fixed height inside the scroll. */
private val FILM_PREVIEW_HEIGHT_DP = 240.dp

/** Confirmation of a gallery save, inline and in the snackbar. */
internal const val ART_SAVED_JPG = "JPG salvo em Pictures/MeuCoach."
internal const val ART_SAVED_PNG = "PNG salvo em Pictures/MeuCoach."

/** Stale-export copy, inline and in the snackbar. */
internal const val ART_STALE_COPY = "Receita alterada — gere de novo."

/** Confirmation of a foto viva gallery save, inline and in the snackbar. */
private const val FILM_SAVED_COPY = "Vídeo salvo em Movies/MeuCoach."

/** Stale-export copy of the foto viva, inline and in the snackbar. */
private const val FILM_STALE_COPY = "Receita alterada — grave de novo."

/** Debounce of the art preview render: one render in flight, at most 540 px. */
private const val ART_PREVIEW_DEBOUNCE_MS = 120L

/** Whole-photo source decoded once for the crop editor; zoom crops it visually. */
internal const val CROP_SOURCE_MAX_WIDTH = 1080

internal const val ART_PREVIEW_TAG = "ArtPreview"
private const val FILM_PREVIEW_TAG = "FilmPreview"

/** How close to the scroll viewport a gated preview starts loading (PER-08). */
private val VIEWPORT_PREFETCH_MARGIN = 120.dp

private data class PhotoCacheKey(val photo: ArtPhotoRef, val format: ArtFormat, val targetWidth: Int)

/**
 * Small shared decode cache for the Studio previews (PER-05/PER-08): the fixed
 * art preview, the photo thumbnail and the foto viva share one bitmap per
 * `(photoRef, format, targetWidth)` and concurrent requests for the same key
 * await the same decode. Ownership stays here; callers never recycle the
 * returned bitmap because the thumbnail may still be drawn by Compose.
 * Evicted entries drop their reference for the GC instead of recycling (ADR
 * 0061 §7), and the cache keeps at most two distinct crops (one photo).
 */
internal class ArtPhotoPreviewCache(private val loader: suspend (ArtPhotoRef, ArtFormat, Int) -> Bitmap?) {
    private sealed interface Lookup {
        data class Hit(val bitmap: Bitmap) : Lookup

        data class Pending(val deferred: CompletableDeferred<Bitmap?>, val owner: Boolean, val generation: Int) :
            Lookup
    }

    private val lock = Any()
    private val hits = LinkedHashMap<PhotoCacheKey, Bitmap>()
    private val pending = HashMap<PhotoCacheKey, CompletableDeferred<Bitmap?>>()
    private var generation = 0

    fun clear() {
        synchronized(lock) {
            generation++
            hits.clear()
            pending.values.forEach { it.complete(null) }
            pending.clear()
        }
    }

    suspend fun load(photo: ArtPhotoRef, format: ArtFormat, targetWidth: Int): Bitmap? {
        val key = PhotoCacheKey(photo, format, targetWidth)
        val lookup = synchronized(lock) {
            val hit = hits.remove(key)
            if (hit != null) {
                hits[key] = hit
                Lookup.Hit(hit)
            } else {
                val existing = pending[key]
                if (existing != null) {
                    Lookup.Pending(existing, owner = false, generation = generation)
                } else {
                    val created = CompletableDeferred<Bitmap?>()
                    pending[key] = created
                    Lookup.Pending(created, owner = true, generation = generation)
                }
            }
        }
        when (lookup) {
            is Lookup.Hit -> return lookup.bitmap

            is Lookup.Pending -> {
                if (!lookup.owner) return lookup.deferred.await()
                return loadOwned(key, lookup.deferred, lookup.generation)
            }
        }
    }

    private suspend fun loadOwned(
        key: PhotoCacheKey,
        deferred: CompletableDeferred<Bitmap?>,
        startGeneration: Int,
    ): Bitmap? = try {
        val bitmap = loader(key.photo, key.format, key.targetWidth)
        synchronized(lock) {
            if (pending[key] === deferred) pending.remove(key)
            if (bitmap != null && startGeneration == generation) {
                hits[key] = bitmap
                while (hits.size > MAX_ENTRIES) {
                    val oldest = hits.keys.first()
                    hits.remove(oldest)
                }
            }
        }
        deferred.complete(bitmap)
        bitmap
    } catch (error: CancellationException) {
        synchronized(lock) { if (pending[key] === deferred) pending.remove(key) }
        deferred.complete(null)
        throw error
    } catch (error: Exception) {
        synchronized(lock) { if (pending[key] === deferred) pending.remove(key) }
        deferred.completeExceptionally(error)
        throw error
    }

    private companion object {
        const val MAX_ENTRIES = 2
    }
}

@Composable
private fun rememberArtPhotoPreviewCache(
    onLoadPhoto: suspend (ArtPhotoRef, ArtFormat, Int) -> Bitmap?,
): ArtPhotoPreviewCache {
    val loader = rememberUpdatedState(onLoadPhoto)
    val cache = remember {
        ArtPhotoPreviewCache { photo, format, width -> loader.value(photo, format, width) }
    }
    DisposableEffect(cache) {
        onDispose { cache.clear() }
    }
    return cache
}

/**
 * Visibility gate for heavy previews inside the Art tab's scrolling Column.
 * The lightweight cards stay composed for stable layout and tests; only the
 * decode/render producers behind this gate wait until the item is near the
 * scroll viewport (PER-08). The full Column → LazyColumn conversion was left
 * pending because it would rewrite dozens of scroll semantics and goldens
 * while every control below the fold is cheap text/chips.
 */
@Composable
private fun rememberNearViewport(viewport: State<Rect?>): Pair<Modifier, Boolean> {
    val density = LocalDensity.current
    val marginPx = with(density) { VIEWPORT_PREFETCH_MARGIN.toPx() }
    val bounds = remember { mutableStateOf<Rect?>(null) }
    val visible by remember(viewport, marginPx) {
        derivedStateOf {
            val area = viewport.value ?: return@derivedStateOf false
            val item = bounds.value ?: return@derivedStateOf false
            item.bottom >= area.top - marginPx && item.top <= area.bottom + marginPx
        }
    }
    val modifier = Modifier.onGloballyPositioned { coordinates ->
        val position = coordinates.positionInRoot()
        bounds.value = Rect(
            left = position.x,
            top = position.y,
            right = position.x + coordinates.size.width,
            bottom = position.y + coordinates.size.height,
        )
    }
    return modifier to visible
}

/**
 * Art tab of the Story Studio (ADR 0058 §2.8, ADR 0060, photo studio ADR 0061):
 * the preview stays fixed at the top and the controls scroll below it. The
 * effective recipe (style + per-activity photo) lives in the view model; the
 * crop step takes over the tab full-screen while editing.
 */
@Composable
internal fun ArtStudioContent(
    state: StoryStudioUiState,
    actions: ArtStudioActions,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    avatar: Bitmap? = null,
    logoLoader: StoryLogoLoader,
    photoFilm: StateFlow<PhotoFilmExportUiState> = IdlePhotoFilmState,
    previewHeight: Dp = 200.dp,
) {
    if (state.artCropEditing) {
        ArtCropEditor(
            state = state,
            actions = actions,
            modifier = modifier,
        )
        return
    }

    val context = LocalContext.current
    val instagramAvailable = remember(context) { InstagramStoryShare.isAvailable(context) }
    val photoCache = rememberArtPhotoPreviewCache(actions.onLoadPhoto)
    val viewportBounds = remember { mutableStateOf<Rect?>(null) }
    val artPlan = state.artPlan
    val hasArtPlan = artPlan != null
    val hasRoute = (artPlan?.route?.points?.size ?: 0) >= 2
    val artOptions = state.extras.filter { it.extra in ArtRecipe.EXTRA_CHOICES }
    var darkPreview by rememberSaveable { mutableStateOf(true) }
    val isPhoto = state.artRecipe.background == ArtBackgroundMode.PHOTO
    val scrimOn = state.artRecipe.scrim == ArtScrimMode.ON
    val bareRoute = state.artRecipe.layout.template == ArtTemplate.POSTER
    val warning = if (isPhoto && scrimOn) {
        ArtContrast.photoWarning(
            state.artRecipe.textColor,
            state.artRecipe.routeColor,
            bareRoute = bareRoute,
        )
    } else {
        ArtContrast.warning(
            state.artRecipe.textColor,
            state.artRecipe.routeColor,
            bareRoute = bareRoute,
        )
    }
    val export = state.artExport
    val inFlight = export as? ArtExportUiState.Exporting
    val exporting = inFlight != null
    val busy = state.artPhotoBusy
    val controlsEnabled = !busy && !exporting
    val photo = state.artRecipe.photo
    val canExport = hasArtPlan && !exporting && !busy && (!isPhoto || photo != null)
    // The save confirmation used to live only below the CTAs, off-screen on
    // small displays: the snackbar repeats it where the user is looking.
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(export) {
        when (export) {
            is ArtExportUiState.Done ->
                if (!export.forShare) {
                    snackbar.showSnackbar(if (isPhoto) ART_SAVED_JPG else ART_SAVED_PNG)
                }

            is ArtExportUiState.Error -> snackbar.showSnackbar(export.message)

            ArtExportUiState.Stale -> snackbar.showSnackbar(ART_STALE_COPY)

            else -> Unit
        }
    }
    PhotoFilmFeedbackEffects(photoFilm = photoFilm, snackbar = snackbar)

    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> actions.onPickPhoto(uri) }

    // The preview height is computed once from the sheet height by the caller,
    // so collapsing the chrome never resizes the preview mid-scroll.
    Column(modifier = modifier.fillMaxSize()) {
        ArtPreviewCard(
            state = state,
            darkPreview = darkPreview,
            artHeight = previewHeight,
            logoLoader = logoLoader,
            photoCache = photoCache,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .onGloballyPositioned { coordinates ->
                    val position = coordinates.positionInRoot()
                    viewportBounds.value = Rect(
                        left = position.x,
                        top = position.y,
                        right = position.x + coordinates.size.width,
                        bottom = position.y + coordinates.size.height,
                    )
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState),
            ) {
                ArtSummaryHeader(state = state)
                ArtBackgroundSection(
                    state = state,
                    actions = actions,
                    controlsEnabled = controlsEnabled,
                    isPhoto = isPhoto,
                    scrimOn = scrimOn,
                    darkPreview = darkPreview,
                    onDarkPreviewChange = { darkPreview = it },
                    warning = warning,
                    photoCache = photoCache,
                    viewport = viewportBounds,
                    onPick = {
                        pickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                )
                Spacer(modifier = Modifier.height(16.dp))
                ArtFormatCard(
                    state = state,
                    actions = actions,
                    controlsEnabled = controlsEnabled,
                )
                Spacer(modifier = Modifier.height(16.dp))
                ArtPositionCard(
                    state = state,
                    actions = actions,
                    enabled = controlsEnabled,
                )
                Spacer(modifier = Modifier.height(16.dp))
                ArtTextScaleCard(
                    state = state,
                    actions = actions,
                    enabled = controlsEnabled,
                )
                Spacer(modifier = Modifier.height(16.dp))
                ArtExtrasCard(
                    state = state,
                    actions = actions,
                    controlsEnabled = controlsEnabled,
                    artOptions = artOptions,
                )
                Spacer(modifier = Modifier.height(16.dp))
                ArtColorsCard(
                    state = state,
                    actions = actions,
                    controlsEnabled = controlsEnabled,
                )
                Spacer(modifier = Modifier.height(16.dp))
                ArtFontCard(
                    state = state,
                    actions = actions,
                    controlsEnabled = controlsEnabled,
                )
                Spacer(modifier = Modifier.height(16.dp))
                StudioSaveDefaultCard(
                    save = state.artSaveAsDefault,
                    onSave = actions.onSaveAsDefault,
                    onReset = actions.onReset,
                    saveTag = "art-save-default",
                    resetTag = "art-reset-recipe",
                    caption = "Salva o estilo ao compartilhar ou salvar. A foto fica salva na atividade.",
                )
                Spacer(modifier = Modifier.height(16.dp))
                ArtExportShareEffects(
                    export = export,
                    photoFilm = photoFilm,
                    actions = actions,
                )
                ArtExportActions(
                    state = state,
                    actions = actions,
                    export = export,
                    isPhoto = isPhoto,
                    hasArtPlan = hasArtPlan,
                    instagramAvailable = instagramAvailable,
                    canExport = canExport,
                    inFlight = inFlight,
                    busy = busy,
                )
                Spacer(modifier = Modifier.height(16.dp))
                PhotoFilmCard(
                    state = state,
                    photoFilm = photoFilm,
                    actions = actions,
                    enabled = controlsEnabled,
                    avatar = avatar,
                    photoCache = photoCache,
                    logoLoader = logoLoader,
                    viewport = viewportBounds,
                )
                ArtFooterHints(
                    hasArtPlan = hasArtPlan,
                    hasRoute = hasRoute,
                    isPhoto = isPhoto,
                    photo = photo,
                )
                // Trailing space so the last CTA can scroll above the
                // snackbar, which overlays the bottom of the scroll area.
                // Without it the snackbar covers the retry CTAs once the
                // chrome collapses and the viewport grows (the retry
                // center lands inside the snackbar bounds).
                Spacer(modifier = Modifier.height(96.dp))
            }
            SnackbarHost(
                hostState = snackbar,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
            )
        }
    }

    if (state.artShowRemoveConfirm) {
        ArtRemovePhotoDialog(actions = actions)
    }
}

@Composable
private fun ArtPreviewCard(
    state: StoryStudioUiState,
    darkPreview: Boolean,
    artHeight: Dp,
    logoLoader: StoryLogoLoader,
    photoCache: ArtPhotoPreviewCache,
) {
    val colors = McTheme.colors
    var retry by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val recipe = state.artRecipe
    val plan = state.artPlan
    val format = recipe.format
    val previewHeight = (ART_PREVIEW_WIDTH * format.height / format.width)
    val previewDescription = buildString {
        append("Prévia da arte ${formatLabel(format)}")
        append(", texto ${swatchLabel(recipe.textColor)}")
        append(", traçado ${swatchLabel(recipe.routeColor)}")
        append(", fonte ${fontLabel(recipe.font)}")
        if (recipe.extras.isNotEmpty()) {
            append(", extras ${recipe.extras.joinToString(" e ") { it.uiLabel().lowercase(Locale.ROOT) }}")
        }
        if (recipe.background == ArtBackgroundMode.PHOTO) {
            append(", fundo foto")
            append(
                if (recipe.scrim == ArtScrimMode.ON) ", métricas com faixa escura" else ", métricas sem faixa escura",
            )
        } else {
            append(", fundo transparente")
        }
        append(", layout ${templateLabel(recipe.layout.template)}")
        append(", texto ${recipe.layout.textScalePercent}%")
        if (plan != null && plan.route.points.size < 2) {
            append(", sem rota GPS, ícone de corrida")
        }
    }
    val photoRef = recipe.photo
    val isPhoto = recipe.background == ArtBackgroundMode.PHOTO
    val preview by produceState<ArtPreviewState>(
        initialValue = ArtPreviewState.Loading,
        plan,
        recipe,
        retry,
        photoRef,
        photoCache,
    ) {
        when {
            plan == null -> value = ArtPreviewState.Empty

            isPhoto && photoRef == null -> value = ArtPreviewState.PhotoEmpty

            else -> {
                // Debounce: rapid taps render once; the previous preview stays.
                delay(ART_PREVIEW_DEBOUNCE_MS)
                value = withContext(Dispatchers.Default) {
                    try {
                        // P0-1: the typeface is resolved inside the producer, so
                        // it always belongs to the captured recipe.
                        val typeface = recipe.font.typeface(context)
                        val logo = logoLoader.load()
                        val photoBitmap = if (isPhoto && photoRef != null) {
                            try {
                                photoCache.load(photoRef, format, ART_PREVIEW_WIDTH)
                            } catch (error: CancellationException) {
                                throw error
                            } catch (error: Exception) {
                                Log.w(ART_PREVIEW_TAG, "Photo decode failed (${error::class.simpleName})")
                                null
                            }
                        } else {
                            null
                        }
                        if (isPhoto && photoBitmap == null) {
                            ArtPreviewState.PhotoEmpty
                        } else {
                            val bitmap = StoryArtRenderer(recipe, typeface, logo)
                                .render(plan, plan.localDate, ART_PREVIEW_WIDTH, previewHeight, photoBitmap)
                            // The source photo belongs to the shared cache and
                            // must not be recycled here (the thumbnail may still
                            // draw it). The previous preview bitmap is also
                            // never recycled: Compose may still draw it after
                            // the new frame is published (ADR 0061 §7); GC
                            // reclaims the unreachable bitmaps.
                            if (bitmap != null) {
                                ArtPreviewState.Ready(bitmap, recipe.font)
                            } else {
                                ArtPreviewState.Empty
                            }
                        }
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        Log.w(ART_PREVIEW_TAG, "Art preview failed (${error::class.simpleName})")
                        ArtPreviewState.Error
                    }
                }
            }
        }
    }
    Surface(
        shape = McShapes.medium,
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, colors.borderSubtle),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Compact chrome: the fixed preview keeps only the overline and
            // the size badge so the controls retain height at 200%.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "PRÉVIA",
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                )
                Surface(
                    shape = McPillShape,
                    color = colors.studioControlSurface(),
                    border = BorderStroke(1.dp, colors.borderSubtle),
                ) {
                    Text(
                        text = "${format.width}×${format.height}",
                        style = McTextStyles.caption,
                        color = colors.textSecondary,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("art-format-badge"),
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("art-preview"),
                contentAlignment = Alignment.Center,
            ) {
                val isPhotoPreview = recipe.background == ArtBackgroundMode.PHOTO
                // Preview-only transparency board: softened dark neutral derived
                // from the contrast worst-case so white text/route stay legible
                // without the near-black hole of the exported checker constants.
                val checkerBase = if (darkPreview) {
                    Color(ArtContrast.DARK_CHECKER_WORST)
                } else {
                    Color(ArtContrast.LIGHT_CHECKER)
                }
                val checkerAlt = if (darkPreview) {
                    lerp(checkerBase, Color.White, 0.08f)
                } else {
                    Color(ArtContrast.LIGHT_CHECKER_WORST)
                }
                val previewWidth = artHeight * format.width.toFloat() / format.height.toFloat()
                Box(
                    modifier = Modifier
                        .height(artHeight)
                        .width(previewWidth)
                        .clip(McShapes.medium)
                        .background(if (isPhotoPreview) colors.surface else checkerBase)
                        .border(1.dp, colors.borderSubtle, McShapes.medium)
                        .semantics { contentDescription = previewDescription },
                    contentAlignment = Alignment.Center,
                ) {
                    if (!isPhotoPreview) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val cell = 20.dp.toPx()
                            val columns = ceilOf(size.width / cell)
                            val rows = ceilOf(size.height / cell)
                            for (row in 0 until rows) {
                                for (column in 0 until columns) {
                                    if ((row + column) % 2 != 0) {
                                        drawRect(
                                            color = checkerAlt,
                                            topLeft = Offset(column * cell, row * cell),
                                            size = Size(cell, cell),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    when (val preview = preview) {
                        is ArtPreviewState.Ready -> Image(
                            bitmap = preview.bitmap.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier
                                .matchParentSize()
                                .testTag("art-preview-ready-${preview.font.name.lowercase(Locale.ROOT)}"),
                            contentScale = ContentScale.Fit,
                        )

                        ArtPreviewState.Empty -> Text(
                            text = "Sem dados suficientes para a arte",
                            style = McTextStyles.caption,
                            color = colors.textSecondary,
                            modifier = Modifier
                                .padding(16.dp)
                                .testTag("art-preview-empty"),
                        )

                        ArtPreviewState.Error -> ArtPreviewError(onRetry = { retry++ })

                        ArtPreviewState.PhotoEmpty -> Text(
                            text = "Escolha uma foto para o fundo",
                            style = McTextStyles.caption,
                            color = colors.textSecondary,
                            modifier = Modifier
                                .padding(16.dp)
                                .testTag("art-preview-photo-empty"),
                        )

                        // Only the first render reaches Loading; a re-render keeps
                        // the previous bitmap until the new one is ready.
                        ArtPreviewState.Loading -> ArtPreviewLoading()
                    }
                }
            }
        }
    }
}

@Composable
internal fun ArtPreviewLoading(modifier: Modifier = Modifier) {
    val colors = McTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.padding(16.dp),
    ) {
        CircularProgressIndicator(
            modifier = Modifier
                .size(24.dp)
                .semantics { contentDescription = "Carregando prévia da arte" }
                .testTag("art-preview-loading"),
            strokeWidth = 2.dp,
            color = colors.textTertiary,
        )
        Text(
            text = "Carregando prévia…",
            style = McTextStyles.caption,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun ArtPreviewError(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val colors = McTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .padding(16.dp)
            .testTag("art-preview-error"),
    ) {
        Text(
            text = "A prévia falhou.",
            style = McTextStyles.caption,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        McTextButton(
            text = "Recarregar prévia",
            onClick = onRetry,
            modifier = Modifier.testTag("art-retry"),
        )
    }
}

private sealed interface ArtPreviewState {
    data object Loading : ArtPreviewState

    data object Empty : ArtPreviewState

    data object Error : ArtPreviewState

    data object PhotoEmpty : ArtPreviewState

    /** [font] is the family actually used by the renderer, not just the request. */
    data class Ready(val bitmap: Bitmap, val font: ArtFont) : ArtPreviewState
}

@Composable
internal fun ArtPhotoCard(
    state: StoryStudioUiState,
    actions: ArtStudioActions,
    enabled: Boolean,
    photoCache: ArtPhotoPreviewCache,
    viewport: State<Rect?>,
    onPick: () -> Unit,
) {
    val colors = McTheme.colors
    val photo = state.artRecipe.photo
    val busy = state.artPhotoBusy
    val largeFont = LocalDensity.current.fontScale >= 1.5f
    McCard(variant = McCardVariant.ELEVATED) {
        StudioCardHeader(
            overline = "FOTO DE FUNDO",
            title = "Foto de fundo",
            subtitle = "Uma foto por atividade, só no aparelho. Trocar substitui; remover volta ao transparente.",
        )
        Spacer(modifier = Modifier.height(12.dp))
        if (busy) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .size(24.dp)
                        .testTag("art-photo-loading"),
                    strokeWidth = 2.dp,
                    color = colors.textTertiary,
                )
                Text(
                    text = "Processando foto…",
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                )
            }
        }
        if (photo == null) {
            Text(
                text = "Escolha uma foto para o fundo",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                modifier = Modifier.testTag("art-photo-empty"),
            )
            Spacer(modifier = Modifier.height(12.dp))
            McSecondaryButton(
                text = "Escolher foto",
                onClick = onPick,
                enabled = enabled && !busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("art-photo-pick"),
                minHeight = 48.dp,
            )
        } else {
            PhotoThumbnail(
                photo = photo,
                format = state.artRecipe.format,
                photoCache = photoCache,
                viewport = viewport,
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (largeFont) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    McSecondaryButton(
                        text = "Trocar",
                        onClick = onPick,
                        enabled = enabled && !busy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("art-photo-change"),
                        minHeight = 48.dp,
                    )
                    McSecondaryButton(
                        text = "Remover",
                        onClick = { actions.onRequestRemove() },
                        enabled = enabled && !busy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("art-photo-remove"),
                        minHeight = 48.dp,
                    )
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    McSecondaryButton(
                        text = "Trocar",
                        onClick = onPick,
                        enabled = enabled && !busy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("art-photo-change"),
                        minHeight = 48.dp,
                    )
                    McSecondaryButton(
                        text = "Remover",
                        onClick = { actions.onRequestRemove() },
                        enabled = enabled && !busy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("art-photo-remove"),
                        minHeight = 48.dp,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            McSecondaryButton(
                text = "Ajustar enquadramento",
                onClick = { actions.onOpenCrop() },
                enabled = enabled && !busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("art-photo-crop"),
                minHeight = 48.dp,
            )
        }
        state.artPhotoQualityWarning?.let { message ->
            Spacer(modifier = Modifier.height(8.dp))
            McCallout(
                title = "Qualidade da foto",
                body = message,
                tone = McCalloutTone.WARNING,
                icon = Icons.Outlined.WarningAmber,
                modifier = Modifier.testTag("art-photo-quality"),
            )
        }
    }
}

@Composable
private fun PhotoThumbnail(
    photo: ArtPhotoRef,
    format: ArtFormat,
    photoCache: ArtPhotoPreviewCache,
    viewport: State<Rect?>,
) {
    val (gateModifier, visible) = rememberNearViewport(viewport)
    val bitmap by produceState<Bitmap?>(
        initialValue = null,
        photo,
        format,
        visible,
        photoCache,
    ) {
        if (!visible) return@produceState
        value = withContext(Dispatchers.IO) {
            try {
                photoCache.load(photo, format, PHOTO_THUMBNAIL_WIDTH)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(ART_PREVIEW_TAG, "Thumbnail decode failed (${error::class.simpleName})")
                null
            }
        }
    }
    val colors = McTheme.colors
    val image = bitmap
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
            .clip(McShapes.medium)
            .border(1.dp, colors.borderSubtle, McShapes.medium)
            .then(gateModifier),
        contentAlignment = Alignment.Center,
    ) {
        if (image != null) {
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = "Miniatura da foto de fundo",
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("art-photo-thumbnail"),
                contentScale = ContentScale.Crop,
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.studioControlSurface())
                    .testTag("art-photo-thumbnail-placeholder"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Carregando foto…",
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
            }
        }
    }
}

private data class FilmPreviewRenderConfig(val recipe: ArtRecipe, val logo: Bitmap?, val avatar: Bitmap?)

/**
 * Per-composition cache of the foto viva renderer/typeface (PER-01/PER-07):
 * the renderer and its prepared frame survive across preview frames, while
 * typeface/logo decodes run inside the caller's background block.
 */
private class FilmPreviewRenderCache(private val context: Context) {
    private val lock = Any()
    private val typefaces = HashMap<ArtFont, Typeface>()
    private var renderer: PhotoStoryFrameRenderer? = null
    private var rendererConfig: FilmPreviewRenderConfig? = null

    fun renderer(config: FilmPreviewRenderConfig): PhotoStoryFrameRenderer {
        val typeface = typeface(config.recipe.font)
        synchronized(lock) {
            val existing = renderer
            if (existing != null && rendererConfig == config) return existing
            val created = PhotoStoryFrameRenderer(
                recipe = config.recipe.copy(format = ArtFormat.PORTRAIT_9_16),
                typeface = typeface,
                logoBitmap = config.logo,
                avatarBitmap = config.avatar,
            )
            renderer = created
            rendererConfig = config
            return created
        }
    }

    private fun typeface(font: ArtFont): Typeface {
        synchronized(lock) {
            typefaces[font]?.let { return it }
        }
        val loaded = font.typeface(context)
        synchronized(lock) {
            return typefaces.getOrPut(font) { loaded }
        }
    }
}

private sealed interface FilmPhotoState {
    data object Loading : FilmPhotoState

    data class Ready(val photo: ArtPhotoRef, val bitmap: Bitmap) : FilmPhotoState

    data object Failed : FilmPhotoState
}

private sealed interface FilmFrameState {
    data object Loading : FilmFrameState

    data class Ready(val bitmap: Bitmap) : FilmFrameState

    data object Error : FilmFrameState
}

private suspend fun loadFilmPhoto(photoCache: ArtPhotoPreviewCache, photoRef: ArtPhotoRef): FilmPhotoState {
    val loaded = try {
        withContext(Dispatchers.IO) {
            photoCache.load(photoRef, ArtFormat.PORTRAIT_9_16, FILM_PREVIEW_WIDTH)
        }
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Log.w(FILM_PREVIEW_TAG, "Photo decode failed (${error::class.simpleName})")
        null
    }
    return if (loaded != null) FilmPhotoState.Ready(photoRef, loaded) else FilmPhotoState.Failed
}

/** Animated preview of the foto viva: play/pause plus a scrub slider over the film frames. */
@Composable
private fun FilmPreview(
    plan: StoryPlan,
    recipe: ArtRecipe,
    photoRef: ArtPhotoRef,
    avatar: Bitmap?,
    enabled: Boolean,
    logoLoader: StoryLogoLoader,
    photoCache: ArtPhotoPreviewCache,
    viewport: State<Rect?>,
) {
    val colors = McTheme.colors
    val context = LocalContext.current
    val (gateModifier, visible) = rememberNearViewport(viewport)
    val renderCache = remember(context) { FilmPreviewRenderCache(context) }
    val total = PhotoStoryTimeline.totalSecFor(plan.distanceKm)
    var playing by rememberSaveable { mutableStateOf(false) }
    var previewTime by rememberSaveable { mutableFloatStateOf(0f) }
    var frameRetry by rememberSaveable { mutableIntStateOf(0) }
    val frameState = remember { mutableStateOf<FilmFrameState>(FilmFrameState.Loading) }
    LaunchedEffect(recipe, photoRef, plan) {
        playing = false
        previewTime = 0f
    }
    LaunchedEffect(playing, total) {
        if (!playing) return@LaunchedEffect
        while (previewTime < total) {
            delay(FILM_PREVIEW_TICK_MS)
            previewTime = (previewTime + FILM_PREVIEW_TICK_MS / 1000f).coerceAtMost(total)
        }
        playing = false
    }
    // PER-01/PER-07: the renderer lives in the remembered cache, so its
    // prepared layout/path is reused across every preview frame; frames are
    // coalesced by `conflate`, so an obsolete bucket is dropped instead of
    // queued. Typeface/logo decode inside the same background render block.
    val photoState by produceState<FilmPhotoState>(
        initialValue = FilmPhotoState.Loading,
        photoCache,
        photoRef,
        visible,
        frameRetry,
    ) {
        if (!visible) return@produceState
        val current = value
        if (current is FilmPhotoState.Ready && current.photo == photoRef) return@produceState
        value = FilmPhotoState.Loading
        value = loadFilmPhoto(photoCache, photoRef)
    }
    LaunchedEffect(
        plan,
        recipe,
        photoRef,
        photoState,
        avatar,
        logoLoader,
        renderCache,
        visible,
        frameRetry,
    ) {
        if (!visible) return@LaunchedEffect
        val readyPhoto = photoState as? FilmPhotoState.Ready
        if (readyPhoto == null || readyPhoto.photo != photoRef) {
            when {
                photoState is FilmPhotoState.Failed -> frameState.value = FilmFrameState.Error
                frameState.value !is FilmFrameState.Ready -> frameState.value = FilmFrameState.Loading
            }
            return@LaunchedEffect
        }
        if (frameState.value !is FilmFrameState.Ready) frameState.value = FilmFrameState.Loading
        snapshotFlow { (previewTime * FILM_PREVIEW_FPS).toInt() }
            .conflate()
            .collect { bucket ->
                ensureActive()
                val timeSec = bucket / FILM_PREVIEW_FPS
                try {
                    val frame = withContext(Dispatchers.Default) {
                        val renderer = renderCache.renderer(
                            FilmPreviewRenderConfig(recipe, logoLoader.load(), avatar),
                        )
                        renderer.render(
                            plan,
                            plan.localDate,
                            readyPhoto.bitmap,
                            timeSec,
                            FILM_PREVIEW_WIDTH,
                            FILM_PREVIEW_HEIGHT,
                        )
                    }
                    ensureActive()
                    frameState.value = if (frame != null) FilmFrameState.Ready(frame) else FilmFrameState.Error
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    ensureActive()
                    Log.w(FILM_PREVIEW_TAG, "Frame failed (${error::class.simpleName})")
                    frameState.value = FilmFrameState.Error
                }
            }
    }
    val km = PhotoStoryTimeline.currentKmAt(plan, previewTime)
    val elapsed = StoryElapsedCalculator.elapsedSecAt(plan, previewTime)
    val timeLabel = "${formatPreviewMmSs(previewTime)} / ${formatPreviewMmSs(total)}"
    val frameDescription = "Prévia da foto viva em KM $km, tempo ${formatPreviewMmSs(elapsed.toFloat())}"
    val frame = frameState.value
    val frameBitmap = (frame as? FilmFrameState.Ready)?.bitmap
    val frameFailed = frame is FilmFrameState.Error
    Column(modifier = gateModifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = frameDescription },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .height(FILM_PREVIEW_HEIGHT_DP)
                    .aspectRatio(9f / 16f)
                    .clip(McShapes.medium)
                    .background(colors.surface)
                    .border(1.dp, colors.borderSubtle, McShapes.medium)
                    .testTag("photo-film-preview"),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    frameBitmap != null -> Image(
                        bitmap = frameBitmap.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier
                            .matchParentSize()
                            .testTag("photo-film-preview-ready"),
                        contentScale = ContentScale.Crop,
                    )

                    frameFailed -> Unit

                    else -> CircularProgressIndicator(
                        modifier = Modifier
                            .size(24.dp)
                            .semantics { contentDescription = "Carregando prévia da foto viva" },
                        color = colors.accent,
                        strokeWidth = 2.dp,
                    )
                }
            }
        }
        // Loading and error copy live below the fixed 9:16 frame so 200% text
        // wraps instead of being clipped by the preview box.
        if (frameBitmap == null) {
            if (frameFailed) {
                FilmPreviewError(onRetry = { frameRetry++ })
            } else {
                FilmPreviewLoading()
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { playing = !playing },
                enabled = enabled,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("photo-film-play"),
            ) {
                Icon(
                    imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (playing) "Pausar prévia" else "Reproduzir prévia",
                    tint = colors.textPrimary,
                )
            }
            Slider(
                value = previewTime,
                onValueChange = {
                    previewTime = it
                    playing = false
                },
                valueRange = 0f..total,
                enabled = enabled,
                modifier = Modifier
                    .weight(1f)
                    .testTag("photo-film-scrub"),
            )
            Text(
                text = timeLabel,
                style = McTextStyles.caption,
                color = colors.textSecondary,
                modifier = Modifier.testTag("photo-film-time"),
            )
        }
    }
}

@Composable
internal fun FilmPreviewLoading(modifier: Modifier = Modifier) {
    val colors = McTheme.colors
    Text(
        text = "Carregando prévia…",
        style = McTextStyles.caption,
        color = colors.textSecondary,
        textAlign = TextAlign.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("photo-film-preview-loading"),
    )
}

@Composable
internal fun FilmPreviewError(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    McCallout(
        title = "Não foi possível preparar a prévia.",
        tone = McCalloutTone.DANGER,
        icon = Icons.Outlined.WarningAmber,
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag("photo-film-preview-error"),
        action = {
            McSecondaryButton(
                text = "Tentar prévia de novo",
                onClick = onRetry,
                modifier = Modifier.testTag("photo-film-preview-retry"),
                minHeight = 48.dp,
            )
        },
    )
}

private fun formatPreviewMmSs(totalSec: Float): String = String.format(
    Locale.ROOT,
    "%d:%02d",
    totalSec.toInt() / 60,
    totalSec.toInt() % 60,
)

/** Snackbar feedback for the foto viva export (PER-06: isolated from the Studio body). */
@Composable
private fun PhotoFilmFeedbackEffects(photoFilm: StateFlow<PhotoFilmExportUiState>, snackbar: SnackbarHostState) {
    val film by photoFilm.collectAsStateWithLifecycle()
    LaunchedEffect(film) {
        val current = film
        when (current) {
            is PhotoFilmExportUiState.Done ->
                if (!current.forShare) {
                    snackbar.showSnackbar(FILM_SAVED_COPY)
                }

            is PhotoFilmExportUiState.Error -> snackbar.showSnackbar(current.message)

            PhotoFilmExportUiState.Stale -> snackbar.showSnackbar(FILM_STALE_COPY)

            else -> Unit
        }
    }
}

/** Foto viva card (ADR 0062 §7): the photo with the animated route as a 9:16 MP4. */
@Composable
private fun PhotoFilmCard(
    state: StoryStudioUiState,
    photoFilm: StateFlow<PhotoFilmExportUiState>,
    actions: ArtStudioActions,
    enabled: Boolean,
    avatar: Bitmap?,
    photoCache: ArtPhotoPreviewCache,
    logoLoader: StoryLogoLoader,
    viewport: State<Rect?>,
) {
    val isPhoto = state.artRecipe.background == ArtBackgroundMode.PHOTO
    val photo = state.artRecipe.photo
    val hasFilmPlan = state.plan != null
    McCard(variant = McCardVariant.ELEVATED) {
        StudioCardHeader(
            overline = "VÍDEO 9:16",
            title = "Foto viva",
            subtitle = "A foto com a rota se desenhando, KM e tempo. Para Stories e Reels.",
        )
        Spacer(modifier = Modifier.height(12.dp))
        when {
            !hasFilmPlan -> McCallout(
                title = "A foto viva precisa de rota GPS.",
                tone = McCalloutTone.INFO,
                icon = Icons.Outlined.Info,
                modifier = Modifier.testTag("photo-film-no-gps"),
            )

            !isPhoto || photo == null -> McCallout(
                title = "Troque o fundo para Foto e escolha uma imagem.",
                tone = McCalloutTone.INFO,
                icon = Icons.Outlined.Info,
                modifier = Modifier.testTag("photo-film-no-photo"),
            )

            else -> {
                val filmPlan = checkNotNull(state.plan)
                PhotoFilmPreview(
                    plan = filmPlan,
                    recipe = state.artRecipe,
                    photoRef = photo,
                    avatar = avatar,
                    enabled = enabled,
                    photoFilm = photoFilm,
                    logoLoader = logoLoader,
                    photoCache = photoCache,
                    viewport = viewport,
                )
                Spacer(modifier = Modifier.height(12.dp))
                // One lime primary per tab: the art "Compartilhar" keeps the
                // primary CTA; the Foto viva actions are both secondary.
                PhotoFilmActions(
                    state = state,
                    photoFilm = photoFilm,
                    actions = actions,
                    enabled = enabled,
                )
            }
        }
    }
}

@Composable
private fun PhotoFilmPreview(
    plan: StoryPlan,
    recipe: ArtRecipe,
    photoRef: ArtPhotoRef,
    avatar: Bitmap?,
    enabled: Boolean,
    photoFilm: StateFlow<PhotoFilmExportUiState>,
    logoLoader: StoryLogoLoader,
    photoCache: ArtPhotoPreviewCache,
    viewport: State<Rect?>,
) {
    val exporting by remember(photoFilm) {
        photoFilm.map { it is PhotoFilmExportUiState.Exporting }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = false)
    FilmPreview(
        plan = plan,
        recipe = recipe,
        photoRef = photoRef,
        avatar = avatar,
        enabled = enabled && !exporting,
        logoLoader = logoLoader,
        photoCache = photoCache,
        viewport = viewport,
    )
}

@Composable
private fun PhotoFilmActions(
    state: StoryStudioUiState,
    photoFilm: StateFlow<PhotoFilmExportUiState>,
    actions: ArtStudioActions,
    enabled: Boolean,
) {
    val colors = McTheme.colors
    val film by photoFilm.collectAsStateWithLifecycle()
    val currentFilm = film
    val exporting = currentFilm as? PhotoFilmExportUiState.Exporting
    val isPhoto = state.artRecipe.background == ArtBackgroundMode.PHOTO
    val photo = state.artRecipe.photo
    val hasFilmPlan = state.plan != null
    val canFilm = hasFilmPlan && isPhoto && photo != null && exporting == null && enabled
    val sharing = exporting?.forShare == true
    McSecondaryButton(
        text = if (sharing) "Compartilhando vídeo…" else "Compartilhar vídeo",
        onClick = { actions.onFilmShareClick() },
        enabled = canFilm,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("photo-film-share"),
        minHeight = 48.dp,
        loading = sharing,
        loadingTag = "photo-film-share-progress",
    )
    Spacer(modifier = Modifier.height(10.dp))
    McSecondaryButton(
        text = if (exporting != null && !exporting.forShare) "Salvando vídeo…" else "Salvar vídeo",
        onClick = { actions.onFilmSave() },
        enabled = canFilm,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("photo-film-save"),
        minHeight = 48.dp,
        loading = exporting != null && !exporting.forShare,
        loadingTag = "photo-film-save-progress",
    )
    exporting?.let { inFlight ->
        Spacer(modifier = Modifier.height(6.dp))
        val progress = inFlight.progress.coerceIn(0f, 1f)
        Text(
            text = "Gerando vídeo… ${(progress * 100).toInt()}%",
            style = McTextStyles.caption,
            color = colors.textSecondary,
            modifier = Modifier
                .semantics {
                    liveRegion = LiveRegionMode.Polite
                    progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                }
                .testTag("photo-film-progress"),
        )
        McTextButton(
            text = "Cancelar",
            onClick = { actions.onFilmCancel() },
            modifier = Modifier.testTag("photo-film-cancel"),
        )
    }
    when (currentFilm) {
        is PhotoFilmExportUiState.Done -> {
            if (!currentFilm.forShare) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = FILM_SAVED_COPY,
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .testTag("photo-film-done"),
                )
            }
        }

        is PhotoFilmExportUiState.Error -> {
            Spacer(modifier = Modifier.height(8.dp))
            McCallout(
                title = "Não foi possível gerar o vídeo",
                body = currentFilm.message,
                tone = McCalloutTone.DANGER,
                icon = Icons.Outlined.WarningAmber,
                modifier = Modifier
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .testTag("photo-film-error"),
                action = {
                    McTextButton(
                        text = "Tentar de novo",
                        onClick = { actions.onFilmRetry() },
                        modifier = Modifier.testTag("photo-film-retry"),
                    )
                },
            )
        }

        PhotoFilmExportUiState.Stale -> {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = FILM_STALE_COPY,
                style = McTextStyles.caption,
                color = colors.textSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .testTag("photo-film-stale"),
            )
        }

        else -> Unit
    }
}

internal fun templateLabel(template: ArtTemplate): String = when (template) {
    ArtTemplate.TOP -> "Topo"
    ArtTemplate.CENTER -> "Centro"
    ArtTemplate.BOTTOM -> "Base"
    ArtTemplate.STACK -> "Empilhado"
    ArtTemplate.POSTER -> "Pôster"
}

internal fun blockLabel(block: ArtBlock): String = when (block) {
    ArtBlock.DISTANCE -> "Distância"
    ArtBlock.PACE_TIME -> "Ritmo/tempo"
    ArtBlock.EXTRAS -> "Extras"
    ArtBlock.ROUTE -> "Rota"
    ArtBlock.BRAND -> "Logo"
}

private fun ceilOf(value: Float): Int = Math.ceil(value.toDouble()).toInt().coerceAtLeast(1)

internal fun formatLabel(format: ArtFormat): String = when (format) {
    ArtFormat.PORTRAIT_4_5 -> "4:5"
    ArtFormat.SQUARE -> "1:1"
    ArtFormat.PORTRAIT_9_16 -> "9:16"
}

internal fun fontLabel(font: ArtFont): String = when (font) {
    ArtFont.INTER -> "Inter"
    ArtFont.GEIST -> "Geist"
    ArtFont.BEBAS_NEUE -> "Bebas Neue"
    ArtFont.ANTON -> "Anton"
    ArtFont.OSWALD -> "Oswald"
    ArtFont.ARCHIVO_BLACK -> "Archivo Black"
}

internal fun swatchLabel(color: ArtColor): String = when (color) {
    ArtColor.LIME -> "lima"
    ArtColor.CORAL -> "coral"
    ArtColor.WHITE -> "branco"
    ArtColor.BLACK -> "preto"
    ArtColor.GRAY_LIGHT -> "cinza claro"
    ArtColor.GRAY_DARK -> "cinza escuro"
    ArtColor.CYAN -> "ciano"
    ArtColor.BLUE -> "azul"
}

/** Check tint that wins the WCAG ratio against the swatch fill (≥3:1 for the 8 colors). */
internal fun checkTint(color: ArtColor): Color {
    val white = 0xFFFFFFFF.toInt()
    val black = 0xFF000000.toInt()
    return if (ArtContrast.ratio(white, color.argb) >= ArtContrast.ratio(black, color.argb)) {
        Color.White
    } else {
        Color.Black
    }
}

internal fun ArtRecipe.summaryLine(): String = "${formatLabel(
    format,
)} · ${fontLabel(font)} · texto ${swatchLabel(textColor)} · traçado ${swatchLabel(routeColor)}."
