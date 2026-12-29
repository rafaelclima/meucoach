package com.meucoach.app.ui.activitydetail

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meucoach.app.R
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.story.InstagramStoryShare
import com.meucoach.app.story.StoryReplayActivity
import com.meucoach.app.story.StoryReplayContract
import com.meucoach.app.story.toStoryPalette
import com.meucoach.app.ui.calibration.structuredPrefillWarning
import com.meucoach.app.ui.common.ModalitySelector
import com.meucoach.app.ui.common.consequenceLabel
import com.meucoach.app.ui.common.formatDateTime
import com.meucoach.app.ui.common.formatDuration
import com.meucoach.app.ui.common.modalityProvenanceLabel
import com.meucoach.app.ui.common.paceLabel
import com.meucoach.app.ui.common.sourcesLabel
import com.meucoach.app.ui.common.sportLabel
import com.meucoach.app.ui.firstrun.FirstRunTipCard
import com.meucoach.app.ui.today.WorkoutFeedbackSheet
import com.meucoach.core.data.repository.StoredActivity
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McCompactPill
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McEmptyState
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.component.McSectionHeader
import com.meucoach.core.designsystem.component.McStat
import com.meucoach.core.designsystem.component.McStatusLabel
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.calibration.CalibrationCandidate
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtBlock
import com.meucoach.core.domain.story.ArtColor
import com.meucoach.core.domain.story.ArtFont
import com.meucoach.core.domain.story.ArtFormat
import com.meucoach.core.domain.story.ArtPhotoRef
import com.meucoach.core.domain.story.ArtScrimMode
import com.meucoach.core.domain.story.ArtTemplate
import com.meucoach.core.domain.story.RouteData
import com.meucoach.core.domain.story.StoryCameraMode
import com.meucoach.core.domain.story.StoryDuration
import com.meucoach.core.domain.story.StoryExtra
import com.meucoach.core.domain.story.StoryMapStyle
import com.meucoach.core.domain.story.StoryPreset
import com.meucoach.core.domain.story.StoryRecipe
import com.meucoach.core.domain.story.StoryRouteStroke
import com.meucoach.core.model.ActivityModality
import kotlinx.coroutines.flow.StateFlow
import java.time.ZoneId
import kotlin.math.roundToInt

@Composable
fun ActivityDetailScreen(
    onBack: () -> Unit,
    onCalibrate: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ActivityDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val replayRequest by viewModel.replayRequest.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val colors = McTheme.colors
    val mapStyle = state.storyStudio.recipe.mapStyle
    val palette = remember(colors, mapStyle) { colors.toStoryPalette(mapStyle) }
    val shareStory = remember(context) {
        { uri: Uri -> shareMedia(context, uri, "video/mp4", "Compartilhar vídeo") }
    }
    val shareCover = remember(context) {
        { uri: Uri -> shareMedia(context, uri, "image/png", "Compartilhar capa 9:16") }
    }
    val sharePoster = remember(context) {
        { uri: Uri -> shareMedia(context, uri, "image/png", "Compartilhar pôster 4:5") }
    }
    val storyActions = remember(viewModel, context, palette) {
        StoryStudioActions(
            onOpen = viewModel::openStoryStudio,
            onClose = viewModel::closeStoryStudio,
            onPreset = viewModel::selectStoryPreset,
            onToggleExtra = viewModel::toggleStoryExtra,
            onDuration = viewModel::selectStoryDuration,
            onMapStyle = viewModel::selectStoryMapStyle,
            onCamera = viewModel::selectStoryCamera,
            onRouteStroke = viewModel::selectStoryRouteStroke,
            onSaveAsDefault = viewModel::setStorySaveAsDefault,
            onReset = viewModel::resetStoryRecipe,
            onGenerate = { viewModel.generateStory(palette) },
            onRetry = { viewModel.retryStory(palette) },
            onDismissIntro = viewModel::dismissStoryIntro,
            art = ArtStudioActions(
                onFormat = viewModel::selectArtFormat,
                onToggleExtra = viewModel::toggleArtExtra,
                onTextColor = viewModel::selectArtTextColor,
                onRouteColor = viewModel::selectArtRouteColor,
                onRouteStroke = viewModel::selectArtRouteStroke,
                onFont = viewModel::selectArtFont,
                onSaveAsDefault = viewModel::setArtSaveAsDefault,
                onReset = viewModel::resetArtRecipe,
                onShareClick = viewModel::shareArt,
                onShare = { uri -> shareMedia(context, uri, "image/*", "Compartilhar arte") },
                onInstagramShareClick = viewModel::shareArtToInstagram,
                onShareInstagram = { stickerUri, fallbackUri ->
                    shareArtToInstagram(context, stickerUri, fallbackUri)
                },
                onShareConsumed = viewModel::consumeArtShare,
                onSave = viewModel::saveArtPng,
                onRetry = viewModel::retryArtExport,
                onFilmShareClick = viewModel::sharePhotoStory,
                onShareFilm = { uri -> shareMedia(context, uri, "video/mp4", "Compartilhar vídeo") },
                onFilmShareConsumed = viewModel::consumePhotoStoryShare,
                onFilmSave = viewModel::savePhotoStory,
                onFilmRetry = viewModel::retryPhotoStory,
                onFilmCancel = viewModel::cancelPhotoStory,
                onBackground = viewModel::selectBackground,
                onScrim = viewModel::selectArtScrim,
                onTemplate = viewModel::selectTemplate,
                onBlock = viewModel::selectBlock,
                onSelectAllBlocks = viewModel::selectAllBlocks,
                onNudge = viewModel::nudgeBlock,
                onTextScale = viewModel::setTextScale,
                onPickPhoto = viewModel::pickPhoto,
                onRetryPhoto = viewModel::retryPhotoImport,
                onDismissPhotoError = viewModel::dismissPhotoError,
                onDismissMissingPhoto = viewModel::dismissMissingPhotoWarning,
                onOpenCrop = viewModel::openCrop,
                onCropChange = viewModel::updateCrop,
                onCenterCrop = viewModel::centerCropFocus,
                onFrameCrop = viewModel::frameCrop,
                onApplyCrop = viewModel::applyCrop,
                onCancelCrop = viewModel::cancelCrop,
                onRequestRemove = viewModel::requestRemovePhoto,
                onCancelRemove = viewModel::cancelRemovePhoto,
                onRemovePhoto = viewModel::removePhoto,
                onLoadPhoto = viewModel::loadPhotoBitmap,
                onLoadCropSource = viewModel::loadPhotoSource,
            ),
        )
    }

    LifecycleResumeEffect(Unit) {
        viewModel.onScreenResumed()
        onPauseOrDispose { }
    }

    val replayLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        viewModel.onReplayResult(result.resultCode, result.data)
    }
    LaunchedEffect(replayRequest) {
        val request = replayRequest ?: return@LaunchedEffect
        viewModel.consumeReplayRequest()
        replayLauncher.launch(
            Intent(context, StoryReplayActivity::class.java)
                .putExtra(StoryReplayContract.EXTRA_ACTIVITY_ID, request.activityId)
                .putExtra(StoryReplayContract.EXTRA_RECIPE_JSON, request.recipeJson)
                .putExtra(StoryReplayContract.EXTRA_PALETTE, request.palette.toIntArray()),
        )
    }

    LaunchedEffect(state.deleted) {
        if (state.deleted) onBack()
    }

    ActivityDetailContent(
        state = state,
        onBack = onBack,
        onCalibrate = onCalibrate,
        onCancelStory = viewModel::cancelStory,
        onShareStory = shareStory,
        onShareCover = shareCover,
        onSharePoster = sharePoster,
        onDelete = viewModel::deleteActivity,
        onModalityChange = viewModel::updateModality,
        onResetModalitySave = viewModel::resetModalitySave,
        onClearDeleteError = viewModel::clearDeleteError,
        onRetryLoad = viewModel::retryLoad,
        storyActions = storyActions,
        photoFilm = viewModel.photoFilm,
        onConfirmLink = viewModel::confirmSessionLink,
        onUndoLink = viewModel::undoSessionLink,
        onClearLinkError = viewModel::clearSessionLinkError,
        onConsumeCelebration = viewModel::consumeWorkoutFeedbackCelebration,
        onSaveFeedback = viewModel::saveFeedback,
        onResetFeedbackSave = viewModel::resetFeedbackSave,
        modifier = modifier,
    )
}

/**
 * Story Studio callbacks grouped so the detail content does not grow one
 * parameter per recipe control. Defaults keep the composable testable.
 */
internal data class StoryStudioActions(
    val onOpen: () -> Unit = {},
    val onClose: () -> Unit = {},
    val onPreset: (StoryPreset) -> Unit = {},
    val onToggleExtra: (StoryExtra) -> Unit = {},
    val onDuration: (StoryDuration) -> Unit = {},
    val onMapStyle: (StoryMapStyle) -> Unit = {},
    val onCamera: (StoryCameraMode) -> Unit = {},
    val onRouteStroke: (StoryRouteStroke) -> Unit = {},
    val onSaveAsDefault: (Boolean) -> Unit = {},
    val onReset: () -> Unit = {},
    val onGenerate: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onDismissIntro: () -> Unit = {},
    /** Callbacks of the transparent route art tab (ADR 0058). */
    val art: ArtStudioActions = ArtStudioActions(),
)

/**
 * Art tab callbacks (ADR 0058 §2.8, photo studio ADR 0061). The VM renders and
 * publishes; the screen only opens the share sheet when the export finishes
 * for Compartilhar. Photo loading goes through the VM so Hilt owns the store;
 * the Studio keeps the returned bitmap and recycles it on change.
 */
internal data class ArtStudioActions(
    val onFormat: (ArtFormat) -> Unit = {},
    val onToggleExtra: (StoryExtra) -> Unit = {},
    val onTextColor: (ArtColor) -> Unit = {},
    val onRouteColor: (ArtColor) -> Unit = {},
    val onRouteStroke: (StoryRouteStroke) -> Unit = {},
    val onFont: (ArtFont) -> Unit = {},
    val onSaveAsDefault: (Boolean) -> Unit = {},
    val onReset: () -> Unit = {},
    /** Starts the render+publish of Compartilhar. */
    val onShareClick: () -> Unit = {},
    /** Opens the share sheet with the published URI when the export is Done. */
    val onShare: (Uri) -> Unit = {},
    /** Starts the export for the direct Instagram Stories sticker hand-off. */
    val onInstagramShareClick: () -> Unit = {},
    /** Opens Instagram with the FileProvider sticker URI, falling back to the share sheet. */
    val onShareInstagram: (Uri?, Uri) -> Unit = { _, _ -> },
    /** Marks the share handoff as delivered so it never replays (P0-2). */
    val onShareConsumed: () -> Unit = {},
    /** Starts the render+publish of Salvar (PNG transparent, JPG photo). */
    val onSave: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onBackground: (ArtBackgroundMode) -> Unit = {},
    val onScrim: (ArtScrimMode) -> Unit = {},
    val onTemplate: (ArtTemplate) -> Unit = {},
    val onBlock: (ArtBlock) -> Unit = {},
    val onSelectAllBlocks: () -> Unit = {},
    val onNudge: (ArtBlock, Float, Float) -> Unit = { _, _, _ -> },
    val onTextScale: (Int) -> Unit = {},
    /** Starts the render+publish of Compartilhar vídeo (foto viva). */
    val onFilmShareClick: () -> Unit = {},
    /** Opens the share sheet with the published MP4 when the export is Done. */
    val onShareFilm: (Uri) -> Unit = {},
    /** Marks the film share handoff as delivered so it never replays. */
    val onFilmShareConsumed: () -> Unit = {},
    /** Starts the render+publish of Salvar vídeo (foto viva). */
    val onFilmSave: () -> Unit = {},
    val onFilmRetry: () -> Unit = {},
    val onFilmCancel: () -> Unit = {},
    /** PhotoPicker result; null is a cancel and stays a no-op. */
    val onPickPhoto: (Uri?) -> Unit = {},
    val onRetryPhoto: () -> Unit = {},
    val onDismissPhotoError: () -> Unit = {},
    val onDismissMissingPhoto: () -> Unit = {},
    val onOpenCrop: () -> Unit = {},
    val onCropChange: (Float, Float, Float) -> Unit = { _, _, _ -> },
    val onCenterCrop: () -> Unit = {},
    val onFrameCrop: () -> Unit = {},
    val onApplyCrop: () -> Unit = {},
    val onCancelCrop: () -> Unit = {},
    val onRequestRemove: () -> Unit = {},
    val onCancelRemove: () -> Unit = {},
    val onRemovePhoto: () -> Unit = {},
    /** Loads the cropped photo at [targetWidth]; the caller owns the bitmap. */
    val onLoadPhoto: (suspend (ArtPhotoRef, ArtFormat, Int) -> Bitmap?) = { _, _, _ -> null },
    /** Loads the whole upright photo once for the crop editor; the caller owns the bitmap. */
    val onLoadCropSource: (suspend (ArtPhotoRef, Int) -> Bitmap?) = { _, _ -> null },
)

@Composable
internal fun ActivityDetailContent(
    state: ActivityDetailUiState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onCalibrate: (String) -> Unit = {},
    onCancelStory: () -> Unit = {},
    onShareStory: (Uri) -> Unit = {},
    onShareCover: (Uri) -> Unit = {},
    onSharePoster: (Uri) -> Unit = {},
    onDelete: () -> Unit = {},
    onModalityChange: (com.meucoach.core.model.ActivityModality, Double?) -> Unit = { _, _ -> },
    onResetModalitySave: () -> Unit = {},
    onClearDeleteError: () -> Unit = {},
    onRetryLoad: () -> Unit = {},
    storyActions: StoryStudioActions = StoryStudioActions(),
    photoFilm: StateFlow<PhotoFilmExportUiState> = IdlePhotoFilmState,
    onConfirmLink: () -> Unit = {},
    onUndoLink: () -> Unit = {},
    onClearLinkError: () -> Unit = {},
    onConsumeCelebration: () -> Unit = {},
    onSaveFeedback: (Int?, String?) -> Unit = { _, _ -> },
    onResetFeedbackSave: () -> Unit = {},
) {
    var confirmDelete by remember { mutableStateOf(false) }
    var linkDialogOpen by remember { mutableStateOf(false) }
    LaunchedEffect(state.deleteError) {
        if (state.deleteError != null) confirmDelete = false
    }
    LaunchedEffect(state.sessionLinkCandidate) {
        if (state.sessionLinkCandidate == null) linkDialogOpen = false
    }
    val activity = state.activity
    val activityId = activity?.id
    val comparison = state.comparison
    val insights = state.insights
    val laps = activity?.imported?.laps
    val nextPlanStep = state.nextPlanStep
    val workoutFeedback = state.workoutFeedback
    val feedbackUi = remember(activityId, workoutFeedback, comparison, activity?.imported?.modality) {
        workoutFeedback?.let { feedback ->
            workoutFeedbackUi(
                feedback = feedback,
                comparison = comparison,
                isTreadmill = activity?.imported?.modality == ActivityModality.TREADMILL,
            )
        }
    }
    val readingLines = remember(activityId, comparison, insights, laps, nextPlanStep) {
        if (activityId == null) {
            emptyList()
        } else {
            activityReadingLines(
                comparison = comparison,
                insights = insights,
                laps = laps.orEmpty(),
                nextPlanStep = nextPlanStep,
            )
        }
    }
    val calibrateActivity: () -> Unit = remember(activityId, onCalibrate) {
        {
            if (activityId != null) {
                onCalibrate(activityId)
            }
        }
    }
    val importWarnings = state.importWarnings
    val modalitySave = state.modalitySave
    val chart = state.chartData
    val route = state.routeData
    val hrZones = state.hrZones
    val lthr = state.lthr
    val calibrationCandidate = state.calibrationCandidate
    val hasHeartRateSamples = state.hasHeartRateSamples

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(McTheme.colors.background),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("activity-detail-list"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                DetailHeader(
                    onBack = onBack,
                    canDelete = activity != null && !state.isLoading,
                    isDeleting = state.isDeleting,
                    onDeleteRequest = { confirmDelete = true },
                )
            }
            when {
                // PER-02: hero and metrics are usable before the derived
                // sections finish; derived cards wait for isLoading=false so
                // genuine missing states are never flashed as placeholders.
                activity != null && (state.isLoading || state.loadError != null) -> {
                    item { HeroCard(activity) }
                    item { MetricsCard(activity) }
                    if (importWarnings.isNotEmpty()) {
                        item { ImportWarningsCard(importWarnings) }
                    }
                    if (state.loadError != null) {
                        item {
                            DetailLoadErrorCard(
                                message = state.loadError,
                                onRetry = onRetryLoad,
                            )
                        }
                    } else {
                        item { LoadingRow() }
                    }
                }

                state.isLoading -> item { LoadingRow() }

                state.loadError != null -> item {
                    DetailLoadErrorCard(
                        message = state.loadError,
                        onRetry = onRetryLoad,
                    )
                }

                state.notFound -> item {
                    McEmptyState(
                        icon = Icons.AutoMirrored.Outlined.DirectionsRun,
                        title = "Corrida não encontrada",
                        description = "Ela pode ter sido apagada. Volte para a lista de corridas.",
                        actionLabel = "Voltar",
                        onAction = onBack,
                    )
                }

                activity != null -> {
                    if (state.showStoryTip) {
                        item {
                            FirstRunTipCard(
                                tipId = FirstRunTipIds.RUN_DETAIL_STORY,
                                title = stringResource(R.string.tour_tip_run_detail_story_title),
                                body = stringResource(R.string.tour_tip_run_detail_story_body),
                            )
                        }
                    }
                    item { HeroCard(activity) }
                    item { MetricsCard(activity) }
                    feedbackUi?.takeIf { it.showStarsCard }?.let { feedback ->
                        item { WorkoutFeedbackCard(feedback = feedback) }
                    }
                    item {
                        ActivityFeedbackCard(
                            activity = activity,
                            feedbackSave = state.feedbackSave,
                            onSave = onSaveFeedback,
                            onResetSave = onResetFeedbackSave,
                        )
                    }
                    if (readingLines.isNotEmpty()) {
                        item { ActivityReadingCard(readingLines) }
                    }
                    if (importWarnings.isNotEmpty()) {
                        item { ImportWarningsCard(importWarnings) }
                    }
                    item {
                        ModalityCard(
                            activity = activity,
                            modalitySave = modalitySave,
                            onSave = onModalityChange,
                            onResetModalitySave = onResetModalitySave,
                        )
                    }
                    comparison?.let { current ->
                        item {
                            ActivityComparisonCard(
                                comparison = current,
                                linkCandidate = state.sessionLinkCandidate,
                                onLinkClick = {
                                    onClearLinkError()
                                    linkDialogOpen = true
                                },
                            )
                        }
                    }
                    val linkReceipt = state.sessionLinkReceipt
                    val linkFeedback = state.sessionLinkFeedback
                    if (linkFeedback != null || linkReceipt != null) {
                        val notice = linkFeedback
                            ?: "Corrida vinculada ao treino “${linkReceipt?.sessionTitle.orEmpty()}”."
                        item {
                            SessionLinkNoticeCard(
                                feedback = notice,
                                canUndo = linkReceipt != null,
                                busy = state.sessionLinkBusy,
                                onUndo = onUndoLink,
                            )
                        }
                    }
                    if (state.sessionLinkError != null && !linkDialogOpen) {
                        item {
                            SessionLinkErrorCard(
                                message = state.sessionLinkError,
                                onDismiss = onClearLinkError,
                            )
                        }
                    }
                    val sampleWarning = activity.sampleWarning
                    if (sampleWarning != null) {
                        item { SampleWarningCard(sampleWarning) }
                    }
                    if (chart != null) {
                        item { ActivityChartCard(data = chart) }
                    } else if (sampleWarning == null) {
                        val body = if (activity.imported.samples.size < 2) {
                            "Este arquivo não trouxe amostras suficientes para o gráfico."
                        } else {
                            "Este arquivo não trouxe ritmo ou FC suficientes para o gráfico."
                        }
                        item {
                            MissingSectionCard(
                                title = "Gráfico indisponível",
                                body = body,
                                testTag = "activity-chart-missing",
                            )
                        }
                    }
                    when {
                        lthr != null && hrZones != null -> {
                            item { HrZonesCard(distribution = hrZones, lthr = lthr) }
                        }

                        lthr == null -> {
                            val body = if (hasHeartRateSamples) {
                                "Falta seu limite de FC para calcular as zonas desta corrida."
                            } else {
                                "Este arquivo não trouxe amostras de FC e ainda falta seu limite de FC " +
                                    "para calcular zonas."
                            }
                            item {
                                MissingSectionCard(
                                    title = "Zonas de FC",
                                    body = body,
                                    testTag = "activity-zones-missing",
                                    actionLabel = "Calcular FC no limite",
                                    actionTag = "activity-zones-calibrate",
                                    onAction = calibrateActivity,
                                )
                            }
                        }

                        else -> {
                            item {
                                MissingSectionCard(
                                    title = "Zonas de FC",
                                    body = "Este arquivo não trouxe FC suficiente para calcular as zonas.",
                                    testTag = "activity-zones-missing",
                                )
                            }
                        }
                    }
                    calibrationCandidate?.let { candidate ->
                        item {
                            CalibrationCandidateCard(
                                candidate = candidate,
                                onCalibrate = calibrateActivity,
                            )
                        }
                    }
                    item {
                        McSectionHeader(
                            title = "Trechos",
                            modifier = Modifier.semantics(mergeDescendants = true) { heading() },
                        )
                    }
                    if (activity.imported.laps.isNotEmpty()) {
                        item { SplitsCard(activity) }
                    } else {
                        item {
                            MissingSectionCard(
                                title = "Sem trechos",
                                body = "Este arquivo não trouxe voltas/trechos.",
                                testTag = "activity-splits-missing",
                            )
                        }
                    }
                    route?.let { data ->
                        item {
                            ActivityRouteCard(
                                route = data,
                                elevationGainM = activity.imported.elevationGainM,
                            )
                        }
                    }
                    // Vídeo e mapa exigem plano de rota; a arte usa o plano
                    // resumido (ADR 0075) e fica disponível sem rota.
                    if (state.storyStudio.plan != null || state.storyStudio.artPlan != null) {
                        item {
                            StoryCard(
                                hasStoryPlan = state.storyStudio.plan != null,
                                route = route,
                                distanceM = activity.imported.distanceM,
                                recipe = state.storyStudio.recipe,
                                storyExport = state.storyExport,
                                onOpenStudio = storyActions.onOpen,
                                onGenerate = storyActions.onGenerate,
                                onCancelStory = onCancelStory,
                                onRetryStory = storyActions.onRetry,
                                onShareStory = onShareStory,
                                onShareCover = onShareCover,
                                onSharePoster = onSharePoster,
                            )
                        }
                    }
                }
            }
        }
    }

    // One-shot link celebration (ADR 0111): the sheet over the detail
    // assumes the link feedback; dismissing clears only the event, the
    // feedback card below stays. Already on the run, so no open action.
    state.workoutFeedbackCelebration?.let { celebration ->
        val celebrationUi = remember(celebration, activityId, comparison, activity?.imported?.modality) {
            workoutFeedbackUi(
                feedback = celebration,
                comparison = comparison,
                isTreadmill = activity?.imported?.modality == ActivityModality.TREADMILL,
            )
        }
        if (celebrationUi.showStarsCard) {
            WorkoutFeedbackSheet(
                feedback = celebrationUi,
                onDismiss = onConsumeCelebration,
            )
        }
    }

    if (state.storyStudio.isOpen) {
        StoryStudioSheet(
            state = state.storyStudio,
            avatar = state.avatar,
            sex = state.sex,
            introSeen = state.storyIntroSeen,
            onDismiss = storyActions.onClose,
            onDismissIntro = storyActions.onDismissIntro,
            onPreset = storyActions.onPreset,
            onToggleExtra = storyActions.onToggleExtra,
            onDuration = storyActions.onDuration,
            onMapStyle = storyActions.onMapStyle,
            onCamera = storyActions.onCamera,
            onRouteStroke = storyActions.onRouteStroke,
            onSaveAsDefault = storyActions.onSaveAsDefault,
            onReset = storyActions.onReset,
            onGenerate = storyActions.onGenerate,
            artActions = storyActions.art,
            photoFilm = photoFilm,
        )
    }

    if (confirmDelete && state.deleteError == null) {
        val colors = McTheme.colors
        AlertDialog(
            onDismissRequest = { if (!state.isDeleting) confirmDelete = false },
            title = { Text(text = "Apagar corrida?") },
            text = {
                Text(
                    text = "A corrida vai para a lixeira por 7 dias. Enquanto isso, sai do histórico, " +
                        "das tendências e da carga. Dá para restaurar em Perfil › Dados e serviços › " +
                        "Lixeira. A foto e a arte ficam guardadas enquanto a corrida estiver na " +
                        "lixeira e só são apagadas de vez no expurgo automático, ao apagar " +
                        "definitivamente ou em “Apagar tudo”.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { onDelete() },
                    enabled = !state.isDeleting,
                    modifier = Modifier.testTag("activity-delete-confirm"),
                ) {
                    Text(
                        text = if (state.isDeleting) "Apagando..." else "Apagar",
                        color = colors.danger,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmDelete = false },
                    enabled = !state.isDeleting,
                    modifier = Modifier.testTag("activity-delete-cancel"),
                ) {
                    Text(text = "Cancelar", color = colors.textPrimary)
                }
            },
            containerColor = colors.surface,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
        )
    }

    state.deleteError?.let { message ->
        val colors = McTheme.colors
        AlertDialog(
            onDismissRequest = onClearDeleteError,
            title = { Text(text = "Não foi possível apagar") },
            text = { Text(text = message) },
            confirmButton = {
                TextButton(onClick = onClearDeleteError) {
                    Text(text = "Fechar", color = colors.textPrimary)
                }
            },
            containerColor = colors.surface,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
        )
    }

    val linkCandidate = state.sessionLinkCandidate
    if (linkDialogOpen && linkCandidate != null && activity != null) {
        ActivityLinkSessionDialog(
            candidate = linkCandidate,
            zoneId = ZoneId.of(activity.zoneId),
            busy = state.sessionLinkBusy,
            error = state.sessionLinkError,
            onConfirm = onConfirmLink,
            onDismiss = {
                linkDialogOpen = false
                onClearLinkError()
            },
        )
    }
}

@Composable
private fun DetailHeader(onBack: () -> Unit, canDelete: Boolean, isDeleting: Boolean, onDeleteRequest: () -> Unit) {
    val colors = McTheme.colors
    var menuOpen by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Voltar",
                tint = colors.textPrimary,
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = "CORRIDA",
            style = McTextStyles.overline,
            color = colors.textTertiary,
            modifier = Modifier.weight(1f),
        )
        if (canDelete) {
            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    enabled = !isDeleting,
                    modifier = Modifier.testTag("activity-menu"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "Mais opções",
                        tint = colors.textPrimary,
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = colors.surface,
                ) {
                    DropdownMenuItem(
                        text = { Text(text = "Apagar corrida", color = colors.danger) },
                        onClick = {
                            menuOpen = false
                            onDeleteRequest()
                        },
                        modifier = Modifier.testTag("activity-delete-menu"),
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadingRow() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            modifier = Modifier
                .size(24.dp)
                .testTag("activity-detail-loading")
                .semantics { contentDescription = "Carregando corrida" },
            color = McTheme.colors.accent,
            strokeWidth = 2.dp,
        )
    }
}

@Composable
private fun DetailLoadErrorCard(message: String, onRetry: () -> Unit) {
    val colors = McTheme.colors
    McCard(
        variant = McCardVariant.INSET,
        modifier = Modifier.testTag("activity-detail-error"),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(12.dp))
        McSecondaryButton(
            text = "Tentar novamente",
            onClick = onRetry,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("activity-detail-retry"),
            minHeight = 48.dp,
        )
    }
}

@Composable
private fun HeroCard(activity: StoredActivity) {
    val colors = McTheme.colors
    val imported = activity.imported
    val largeText = LocalDensity.current.fontScale >= 1.5f
    val sources = sourcesLabel(activitySources(activity))
    McCard(variant = McCardVariant.ELEVATED) {
        if (largeText) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = sportLabel(imported.sport),
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { heading() },
                )
                Spacer(modifier = Modifier.height(8.dp))
                McCompactPill(text = sources)
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = sportLabel(imported.sport),
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
                Spacer(modifier = Modifier.width(12.dp))
                McCompactPill(text = sources)
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = formatDateTime(imported.startTime, ZoneId.of(activity.zoneId)),
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
        Spacer(modifier = Modifier.height(20.dp))
        val distanceM = imported.distanceM
        if (distanceM != null) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = formatDistanceMeters(distanceM),
                    style = if (largeText) McTextStyles.metric else McTextStyles.metricHero,
                    color = colors.textPrimary,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "km",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(bottom = if (largeText) 4.dp else 8.dp),
                )
            }
        } else {
            Text(
                text = "—",
                style = if (largeText) McTextStyles.metric else McTextStyles.metricHero,
                color = colors.textPrimary,
                modifier = Modifier.semantics { contentDescription = "Distância não informada" },
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Distância não informada neste arquivo.",
                style = McTextStyles.caption,
                color = colors.textTertiary,
                modifier = Modifier.testTag("activity-distance-missing"),
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        if (largeText) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                McStat(
                    label = if (imported.movingTimeSec == null) "Tempo total" else "Tempo",
                    value = formatDuration(imported.durationSec),
                    modifier = Modifier.fillMaxWidth(),
                )
                McStat(
                    label = "Ritmo médio",
                    value = paceLabel(imported.averagePace),
                    unit = if (imported.averagePace != null) "/km" else null,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                McStat(
                    label = if (imported.movingTimeSec == null) "Tempo total" else "Tempo",
                    value = formatDuration(imported.durationSec),
                    modifier = Modifier.weight(1f),
                )
                McStat(
                    label = "Ritmo médio",
                    value = paceLabel(imported.averagePace),
                    unit = if (imported.averagePace != null) "/km" else null,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (imported.movingTimeSec == null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Tempo total, incluindo pausas. O ritmo médio usa esse tempo e não é " +
                    "apresentado como pace de corrida em movimento.",
                style = McTextStyles.caption,
                color = colors.textTertiary,
                modifier = Modifier.testTag("activity-total-time-note"),
            )
        }
    }
}

@Composable
private fun MetricsCard(activity: StoredActivity) {
    val metrics = detailMetrics(activity.imported)
    if (metrics.isEmpty()) return
    val largeText = LocalDensity.current.fontScale >= 1.5f
    McCard {
        if (largeText) {
            Column(
                modifier = Modifier.testTag("activity-metrics-large-text"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                metrics.forEach { metric ->
                    McStat(
                        label = metric.label,
                        value = metric.value,
                        unit = metric.unit,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        } else {
            metrics.chunked(2).forEachIndexed { index, row ->
                if (index > 0) Spacer(modifier = Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    row.forEach { metric ->
                        McStat(
                            label = metric.label,
                            value = metric.value,
                            unit = metric.unit,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ImportWarningsCard(warnings: List<String>) {
    val colors = McTheme.colors
    McCard(
        variant = McCardVariant.INSET,
        modifier = Modifier.testTag("activity-import-warnings"),
    ) {
        Text(
            text = "Sobre este arquivo",
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(8.dp))
        warnings.forEachIndexed { index, warning ->
            if (index > 0) Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = warning,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
    }
}

@Composable
private fun ModalityCard(
    activity: StoredActivity,
    modalitySave: ModalitySaveUiState,
    onSave: (ActivityModality, Double?) -> Unit,
    onResetModalitySave: () -> Unit,
) {
    val colors = McTheme.colors
    val imported = activity.imported
    val known = imported.modality != ActivityModality.UNKNOWN
    var expanded by remember(activity.id) { mutableStateOf(!known) }
    var selected by remember(activity.id, imported.modality, imported.modalitySource) {
        mutableStateOf(imported.modality)
    }
    var inclineText by remember(activity.id, imported.inclinePercent) {
        mutableStateOf(imported.inclinePercent?.toString()?.replace('.', ',').orEmpty())
    }
    val saving = modalitySave is ModalitySaveUiState.Saving
    val parsedIncline = inclineText.replace(',', '.').toDoubleOrNull()
    val inclineInvalid = selected == ActivityModality.TREADMILL &&
        inclineText.isNotBlank() &&
        (parsedIncline == null || parsedIncline !in 0.0..30.0)
    val saveEnabled = !inclineInvalid &&
        (
            selected != imported.modality ||
                (
                    selected == ActivityModality.TREADMILL &&
                        parsedIncline?.takeIf { it in 0.0..30.0 } != imported.inclinePercent
                    )
            )
    McCard(modifier = Modifier.testTag("activity-modality-card")) {
        if (!expanded) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = modalitySummaryLabel(imported),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                        modifier = Modifier
                            .testTag("activity-modality-summary")
                            .semantics { heading() },
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = modalityProvenanceLabel(imported.modality, imported.modalitySource),
                        style = McTextStyles.caption,
                        color = colors.textTertiary,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                McTextButton(
                    text = "Corrigir",
                    onClick = {
                        onResetModalitySave()
                        expanded = true
                    },
                    trailingArrow = false,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("activity-modality-edit"),
                )
            }
        } else {
            Text(
                text = "Onde foi esta corrida?",
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = modalityProvenanceLabel(imported.modality, imported.modalitySource),
                style = McTextStyles.caption,
                color = colors.textTertiary,
            )
            Spacer(modifier = Modifier.height(10.dp))
            ModalitySelector(
                selected = selected,
                onSelect = { modality ->
                    if (modality != selected) {
                        selected = modality
                        onResetModalitySave()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = selected.consequenceLabel(),
                style = McTextStyles.caption,
                color = colors.textTertiary,
            )
            if (selected == ActivityModality.TREADMILL) {
                Spacer(modifier = Modifier.height(10.dp))
                androidx.compose.material3.OutlinedTextField(
                    value = inclineText,
                    onValueChange = { value ->
                        val filtered = value.filter { it.isDigit() || it == ',' || it == '.' }
                        if (filtered != inclineText) {
                            inclineText = filtered
                            onResetModalitySave()
                        }
                    },
                    label = { Text(text = "Inclinação média — opcional") },
                    suffix = { Text(text = "%") },
                    singleLine = true,
                    isError = inclineInvalid,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                    ),
                    supportingText = {
                        Text(
                            text = if (inclineInvalid) {
                                "Use um valor entre 0 e 30."
                            } else {
                                "Opcional: a inclinação média, se você souber."
                            },
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("activity-modality-incline"),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            McTextButton(
                text = if (saving) "Salvando..." else "Salvar onde foi",
                onClick = {
                    onSave(
                        selected,
                        if (selected == ActivityModality.TREADMILL) {
                            parsedIncline?.takeIf { it in 0.0..30.0 }
                        } else {
                            null
                        },
                    )
                },
                trailingArrow = false,
                enabled = saveEnabled && !saving,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("activity-modality-save"),
            )
            when (modalitySave) {
                ModalitySaveUiState.Saved -> {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .testTag("activity-modality-saved")
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = colors.success,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Salvo.",
                            style = McTextStyles.caption,
                            color = colors.success,
                        )
                    }
                }

                is ModalitySaveUiState.Error -> {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = modalitySave.message,
                        style = McTextStyles.caption,
                        color = colors.danger,
                        modifier = Modifier
                            .testTag("activity-modality-error")
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }

                ModalitySaveUiState.Idle -> if (!saveEnabled && !inclineInvalid) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Nada mudou para salvar.",
                        style = McTextStyles.caption,
                        color = colors.textTertiary,
                    )
                }

                ModalitySaveUiState.Saving -> Unit
            }
            Spacer(modifier = Modifier.height(4.dp))
            McTextButton(
                text = "Fechar",
                onClick = { expanded = false },
                trailingArrow = false,
                enabled = !saving,
                contentColor = colors.textSecondary,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("activity-modality-close"),
            )
        }
    }
}

@Composable
private fun SplitsCard(activity: StoredActivity) {
    val colors = McTheme.colors
    val laps = activity.imported.laps
    val largeText = LocalDensity.current.fontScale >= 1.5f
    val highlights = remember(laps) { splitHighlights(laps) }
    val summary = remember(laps, highlights) { splitSummary(laps, highlights) }
    val tabularBody = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
    McCard(modifier = Modifier.testTag("activity-splits-card")) {
        if (largeText) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("activity-splits-large-text"),
            ) {
                laps.forEachIndexed { index, lap ->
                    if (index > 0) {
                        Spacer(modifier = Modifier.height(12.dp))
                        McDivider()
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                    Text(
                        text = "#${lap.index + 1} · ${lapDistanceLabel(lap)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                    )
                    SplitHighlightLabels(
                        index = index,
                        highlights = highlights,
                        fastestColor = colors.success,
                        slowestColor = colors.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Ritmo ${paceLabelWithUnit(lapPace(lap))}\n" +
                            "Tempo ${formatDuration(lap.durationSec)}\n" +
                            "FC ${lap.averageHeartRate?.toString() ?: "—"}",
                        style = tabularBody,
                        color = colors.textSecondary,
                    )
                }
                SplitsSummary(summary)
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "TRECHO",
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                    modifier = Modifier.weight(1.3f),
                )
                Text(
                    text = "RITMO /km",
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1.15f),
                )
                Text(
                    text = "TEMPO",
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.95f),
                )
                Text(
                    text = "FC",
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.8f),
                )
            }
            laps.forEachIndexed { index, lap ->
                if (index > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    McDivider()
                    Spacer(modifier = Modifier.height(10.dp))
                } else {
                    Spacer(modifier = Modifier.height(12.dp))
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1.3f)) {
                        Text(
                            text = "#${lap.index + 1}",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = lapDistanceLabel(lap),
                            style = McTextStyles.caption,
                            color = colors.textTertiary,
                        )
                        SplitHighlightLabels(
                            index = index,
                            highlights = highlights,
                            fastestColor = colors.success,
                            slowestColor = colors.textSecondary,
                        )
                    }
                    Text(
                        text = paceLabel(lapPace(lap)),
                        style = McTextStyles.metricSmall,
                        color = colors.textPrimary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1.15f),
                    )
                    Text(
                        text = formatDuration(lap.durationSec),
                        style = tabularBody,
                        color = colors.textSecondary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.95f),
                    )
                    Text(
                        text = lap.averageHeartRate?.toString() ?: "—",
                        style = tabularBody,
                        color = colors.textSecondary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.8f),
                    )
                }
            }
            SplitsSummary(summary)
        }
    }
}

@Composable
private fun SplitHighlightLabels(index: Int, highlights: SplitHighlights?, fastestColor: Color, slowestColor: Color) {
    if (highlights?.fastestIndex == index) {
        Spacer(modifier = Modifier.height(2.dp))
        SplitHighlightLabel(
            text = "Mais rápido",
            color = fastestColor,
            tag = "activity-split-fastest-$index",
        )
    }
    if (highlights?.slowestIndex == index) {
        Spacer(modifier = Modifier.height(2.dp))
        SplitHighlightLabel(
            text = "Mais lento",
            color = slowestColor,
            tag = "activity-split-slowest-$index",
        )
    }
}

@Composable
private fun SplitHighlightLabel(text: String, color: Color, tag: String) {
    McStatusLabel(
        text = text,
        color = color,
        modifier = Modifier
            .testTag(tag)
            .semantics(mergeDescendants = true) {},
    )
}

@Composable
private fun SplitsSummary(summary: String?) {
    if (summary == null) return
    Spacer(modifier = Modifier.height(12.dp))
    Text(
        text = summary,
        style = McTextStyles.caption.copy(fontFeatureSettings = "tnum"),
        color = McTheme.colors.textSecondary,
        modifier = Modifier.testTag("activity-splits-summary"),
    )
}

@Composable
private fun CalibrationCandidateCard(candidate: CalibrationCandidate, onCalibrate: () -> Unit) {
    val colors = McTheme.colors
    McCard(variant = McCardVariant.INSET) {
        Text(
            text = "Esta corrida pode calibrar seu limite",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "${formatDuration(candidate.durationSec)} com FC média de " +
                "${candidate.averageHeartRate} bpm. Se foi um esforço máximo e contínuo, " +
                "use os dados para atualizar sua FC no limite. Nada é salvo sem sua confirmação.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
        structuredPrefillWarning(candidate.linkedSession)?.let { warning ->
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = warning,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.warning,
                modifier = Modifier.testTag("activity-calibration-structured"),
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        McSecondaryButton(
            text = "Usar esta corrida para calibrar",
            onClick = onCalibrate,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("activity-calibrate"),
        )
    }
}

@Composable
private fun StoryCard(
    hasStoryPlan: Boolean,
    route: RouteData?,
    distanceM: Double?,
    recipe: StoryRecipe,
    storyExport: StoryExportUiState,
    onOpenStudio: () -> Unit,
    onGenerate: () -> Unit,
    onCancelStory: () -> Unit,
    onRetryStory: () -> Unit,
    onShareStory: (Uri) -> Unit,
    onShareCover: (Uri) -> Unit,
    onSharePoster: (Uri) -> Unit,
) {
    val colors = McTheme.colors
    McCard(modifier = Modifier.testTag("activity-story-card")) {
        Text(
            text = if (hasStoryPlan) "Story da corrida" else "Arte da corrida",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(4.dp))
        if (!hasStoryPlan) {
            Text(
                text = "Este arquivo não trouxe rota GPS. A Arte usa distância, ritmo e tempo (ou sua foto).",
                style = McTextStyles.caption,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(12.dp))
            McPrimaryButton(
                text = "Abrir Arte",
                onClick = onOpenStudio,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("story-studio-open"),
                minHeight = 48.dp,
            )
            return@McCard
        }
        Text(
            text = "Vídeo 9:16 com rota, km e encerramento. O mapa usa OpenFreeMap/OpenStreetMap " +
                "(região aproximada da rota).",
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(10.dp))
        if (storyExport is StoryExportUiState.Idle) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StoryMiniPreview(route = route, distanceM = distanceM, recipe = recipe)
                Text(
                    text = recipe.summaryLine(),
                    style = McTextStyles.caption,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        } else {
            Text(
                text = recipe.summaryLine(),
                style = McTextStyles.caption,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(14.dp))
        }
        when (val story = storyExport) {
            StoryExportUiState.Idle -> {
                McPrimaryButton(
                    text = "Gerar e compartilhar",
                    onClick = onGenerate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("story-generate-share"),
                    minHeight = 48.dp,
                )
                Spacer(modifier = Modifier.height(4.dp))
                McTextButton(
                    text = "Personalizar",
                    onClick = onOpenStudio,
                    trailingArrow = false,
                    contentColor = colors.textSecondary,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("story-studio-open"),
                )
            }

            StoryExportUiState.PreparingMap -> {
                Text(
                    text = "Baixando o mapa público…",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    modifier = Modifier
                        .testTag("story-progress-status")
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
                Spacer(modifier = Modifier.height(10.dp))
                McSecondaryButton(
                    text = "Cancelar",
                    onClick = onCancelStory,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("story-cancel"),
                )
            }

            is StoryExportUiState.Generating -> {
                val progress = story.progress.coerceIn(0f, 1f)
                Text(
                    text = if (story.progress <= 0f) {
                        "Preparando o vídeo…"
                    } else {
                        "Gerando vídeo… ${(story.progress * 100).roundToInt()}%"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    modifier = Modifier
                        .testTag("story-progress-status")
                        .semantics {
                            liveRegion = LiveRegionMode.Polite
                            progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                        },
                )
                if (story.etaSec != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Cerca de ${story.etaSec} s restantes",
                        style = McTextStyles.caption,
                        color = colors.textSecondary,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Pode sair da tela: avisamos quando ficar pronto.",
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
                Spacer(modifier = Modifier.height(10.dp))
                McSecondaryButton(
                    text = "Cancelar",
                    onClick = onCancelStory,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("story-cancel"),
                )
            }

            is StoryExportUiState.Done -> {
                val cover = story.coverUri
                val poster = story.posterUri
                Text(
                    text = when {
                        story.savedToGallery && cover != null && poster != null ->
                            "Vídeo, capa 9:16 e pôster 4:5 salvos na galeria."

                        story.savedToGallery && cover != null && poster == null ->
                            "Vídeo e capa 9:16 salvos na galeria."

                        story.savedToGallery && cover == null && poster != null ->
                            "Vídeo e pôster 4:5 salvos na galeria."

                        story.savedToGallery -> "Vídeo salvo na galeria."

                        else -> "Vídeo pronto para compartilhar."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.success,
                )
                if (poster == null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "O pôster 4:5 não pôde ser gerado; o vídeo está pronto.",
                        style = McTextStyles.caption,
                        color = colors.textSecondary,
                    )
                }
                if (cover != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "A capa 9:16 é o frame final, para stories. O pôster 4:5 é a capa do feed.",
                        style = McTextStyles.caption,
                        color = colors.textSecondary,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                McPrimaryButton(
                    text = "Compartilhar vídeo",
                    onClick = { onShareStory(story.uri) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("story-share-video"),
                )
                if (poster != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    McSecondaryButton(
                        text = "Compartilhar pôster 4:5",
                        onClick = { onSharePoster(poster) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("story-share-poster"),
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (cover != null) {
                        McTextButton(
                            text = "Compartilhar capa 9:16",
                            onClick = { onShareCover(cover) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("story-share-cover"),
                        )
                    }
                    McTextButton(
                        text = "Gerar outro",
                        onClick = onOpenStudio,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("story-generate-again"),
                    )
                }
            }

            is StoryExportUiState.Error -> {
                Text(
                    text = story.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.warning,
                )
                Spacer(modifier = Modifier.height(10.dp))
                McSecondaryButton(
                    text = "Tentar novamente",
                    onClick = onRetryStory,
                    modifier = Modifier.testTag("story-retry"),
                )
            }
        }
    }
}

@Composable
private fun StoryMiniPreview(route: RouteData?, distanceM: Double?, recipe: StoryRecipe) {
    val colors = McTheme.colors
    val density = LocalDensity.current
    val shape = RoundedCornerShape(12.dp)
    val background = when (recipe.mapStyle) {
        StoryMapStyle.MEUCOACH_LIGHT -> colors.surfaceElevated
        else -> colors.surfaceInset
    }
    CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1f)) {
        Box(
            modifier = Modifier
                .width(64.dp)
                .height(112.dp)
                .clip(shape)
                .background(background)
                .border(1.dp, colors.borderSubtle, shape)
                .testTag("story-card-preview")
                .semantics(mergeDescendants = true) { contentDescription = "Prévia do story da corrida" },
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                val points = route?.points.orEmpty()
                if (points.size >= 2) {
                    val path = Path()
                    points.forEachIndexed { index, point ->
                        val px = point.x * size.width
                        val py = point.y * size.height
                        if (index == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    drawPath(
                        path = path,
                        color = colors.accent,
                        style = Stroke(
                            width = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                    val last = points.last()
                    drawCircle(
                        color = colors.coral,
                        radius = 2.5.dp.toPx(),
                        center = Offset(last.x * size.width, last.y * size.height),
                    )
                }
            }
            distanceM?.let { meters ->
                Text(
                    text = "${formatDistanceMeters(meters)} km",
                    style = McTextStyles.caption,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.surface.copy(alpha = 0.82f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                        .testTag("story-card-preview-distance"),
                )
            }
        }
    }
}

@Composable
private fun MissingSectionCard(
    title: String,
    body: String,
    testTag: String,
    actionLabel: String? = null,
    actionTag: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = McTheme.colors
    McCard(
        variant = McCardVariant.INSET,
        modifier = Modifier.testTag(testTag),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = body,
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(10.dp))
            McSecondaryButton(
                text = actionLabel,
                onClick = onAction,
                minHeight = 48.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (actionTag != null) Modifier.testTag(actionTag) else Modifier),
            )
        }
    }
}

@Composable
private fun SampleWarningCard(warning: String) {
    val colors = McTheme.colors
    McCard(
        variant = McCardVariant.INSET,
        modifier = Modifier.testTag("activity-sample-warning"),
    ) {
        Text(
            text = "Gráficos indisponíveis",
            style = MaterialTheme.typography.titleSmall,
            color = colors.warning,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = warning,
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
    }
}

/**
 * Shares one exported file. The video, the 9:16 cover and the 4:5 poster stay
 * separate on purpose: each destination expects a different aspect ratio, so
 * there is no "send everything" action that would be rejected by most apps.
 */
private fun shareMedia(context: Context, uri: Uri, mimeType: String, title: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = android.content.ClipData.newRawUri("story", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, title))
}

/**
 * Direct Instagram Stories sticker hand-off (ADR 0076). Falls back to the
 * Android chooser when the app is missing, the App ID is not configured or the
 * FileProvider URI is unavailable, so the CTA never dead-ends.
 */
private fun shareArtToInstagram(context: Context, stickerUri: Uri?, fallbackUri: Uri) {
    val intent = stickerUri?.let { InstagramStoryShare.createStickerIntent(context, it) }
    if (intent != null) {
        runCatching { InstagramStoryShare.grantRead(context, checkNotNull(stickerUri)) }
        runCatching { context.startActivity(intent) }
            .onFailure { shareMedia(context, fallbackUri, "image/png", "Compartilhar arte") }
    } else {
        shareMedia(context, fallbackUri, "image/png", "Compartilhar arte")
    }
}
