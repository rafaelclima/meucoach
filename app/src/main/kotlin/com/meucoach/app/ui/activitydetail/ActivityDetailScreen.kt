package com.meucoach.app.ui.activitydetail

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meucoach.app.R
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.story.InstagramStoryShare
import com.meucoach.app.story.StoryReplayActivity
import com.meucoach.app.story.StoryReplayContract
import com.meucoach.app.story.toStoryPalette
import com.meucoach.app.ui.activities.formatDateTime
import com.meucoach.app.ui.activities.formatDuration
import com.meucoach.app.ui.activities.paceLabel
import com.meucoach.app.ui.activities.sourcesLabel
import com.meucoach.app.ui.activities.sportLabel
import com.meucoach.app.ui.common.ModalitySelector
import com.meucoach.app.ui.common.consequenceLabel
import com.meucoach.app.ui.common.modalityProvenanceLabel
import com.meucoach.app.ui.firstrun.FirstRunTipCard
import com.meucoach.core.data.repository.StoredActivity
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McEmptyState
import com.meucoach.core.designsystem.component.McPill
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.component.McSectionHeader
import com.meucoach.core.designsystem.component.McStat
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.calibration.CalibrationCandidate
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtBlock
import com.meucoach.core.domain.story.ArtColor
import com.meucoach.core.domain.story.ArtFont
import com.meucoach.core.domain.story.ArtFormat
import com.meucoach.core.domain.story.ArtPhotoCrop
import com.meucoach.core.domain.story.ArtPhotoRef
import com.meucoach.core.domain.story.ArtScrimMode
import com.meucoach.core.domain.story.ArtTemplate
import com.meucoach.core.domain.story.StoryCameraMode
import com.meucoach.core.domain.story.StoryDuration
import com.meucoach.core.domain.story.StoryExtra
import com.meucoach.core.domain.story.StoryMapStyle
import com.meucoach.core.domain.story.StoryPreset
import com.meucoach.core.domain.story.StoryRouteStroke
import com.meucoach.core.domain.story.StoryVerdict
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
    val palette = McTheme.colors.toStoryPalette(state.storyStudio.recipe.mapStyle)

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
        onShareStory = { uri -> shareMedia(context, uri, "video/mp4", "Compartilhar vídeo") },
        onShareCover = { uri -> shareMedia(context, uri, "image/png", "Compartilhar capa 9:16") },
        onSharePoster = { uri -> shareMedia(context, uri, "image/png", "Compartilhar pôster 4:5") },
        onDelete = viewModel::deleteActivity,
        onModalityChange = viewModel::updateModality,
        onClearDeleteError = viewModel::clearDeleteError,
        storyActions = StoryStudioActions(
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
            ),
        ),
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
    onClearDeleteError: () -> Unit = {},
    storyActions: StoryStudioActions = StoryStudioActions(),
) {
    var confirmDelete by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(McTheme.colors.background),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .testTag("activity-detail-list"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                DetailHeader(
                    onBack = onBack,
                    canDelete = state.activity != null,
                    isDeleting = state.isDeleting,
                    onDeleteRequest = { confirmDelete = true },
                )
            }
            when {
                state.isLoading -> item { LoadingRow() }

                state.notFound -> item {
                    McEmptyState(
                        icon = Icons.AutoMirrored.Outlined.DirectionsRun,
                        title = "Atividade não encontrada",
                        description = "Ela pode ter sido apagada. Volte para a lista de corridas.",
                        actionLabel = "Voltar",
                        onAction = onBack,
                    )
                }

                state.activity != null -> {
                    if (state.showStoryTip) {
                        item {
                            FirstRunTipCard(
                                tipId = FirstRunTipIds.RUN_DETAIL_STORY,
                                title = stringResource(R.string.tour_tip_run_detail_story_title),
                                body = stringResource(R.string.tour_tip_run_detail_story_body),
                            )
                        }
                    }
                    item { HeroCard(state.activity) }
                    item { MetricsCard(state.activity) }
                    item {
                        ModalityCard(
                            activity = state.activity,
                            onSave = onModalityChange,
                        )
                    }
                    state.comparison?.let { comparison ->
                        item { ActivityComparisonCard(comparison) }
                    }
                    state.coachVerdict?.let { verdict ->
                        item { CoachReadingCard(verdict) }
                    }
                    if (state.activity.imported.samples.size >= 2) {
                        item { ActivityChartCard(samples = state.activity.imported.samples) }
                    }
                    state.hrZones?.let { zones ->
                        state.lthr?.let { lthr ->
                            item { HrZonesCard(distribution = zones, lthr = lthr) }
                        }
                    }
                    state.calibrationCandidate?.let { candidate ->
                        item {
                            CalibrationCandidateCard(
                                candidate = candidate,
                                onCalibrate = { onCalibrate(state.activity.id) },
                            )
                        }
                    }
                    if (state.activity.imported.laps.isNotEmpty()) {
                        item { McSectionHeader(title = "Trechos") }
                        item { SplitsCard(state.activity) }
                    }
                    if (state.activity.imported.samples.any { it.latitude != null && it.longitude != null }) {
                        item { ActivityRouteCard(samples = state.activity.imported.samples) }
                    }
                    // Vídeo e mapa exigem GPS; a arte usa o plano resumido
                    // (ADR 0075) e fica disponível sem rota.
                    if (state.activity.imported.samples.any { it.latitude != null && it.longitude != null } ||
                        state.storyStudio.artPlan != null
                    ) {
                        item {
                            StoryCard(
                                state = state,
                                hasGps = state.activity.imported.samples.any {
                                    it.latitude != null && it.longitude != null
                                },
                                onOpenStudio = storyActions.onOpen,
                                onCancelStory = onCancelStory,
                                onRetryStory = storyActions.onRetry,
                                onShareStory = onShareStory,
                                onShareCover = onShareCover,
                                onSharePoster = onSharePoster,
                            )
                        }
                    }
                    if (state.insights.isNotEmpty()) {
                        item { ActivityInsightsCard(insights = state.insights) }
                    }
                    state.activity.sampleWarning?.let { warning ->
                        item { SampleWarningCard(warning) }
                    }
                }
            }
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
        )
    }

    if (confirmDelete) {
        val colors = McTheme.colors
        AlertDialog(
            onDismissRequest = { if (!state.isDeleting) confirmDelete = false },
            title = { Text(text = "Apagar esta atividade?") },
            text = {
                Text(
                    text = "Ela sai do histórico, das tendências e do cálculo de carga. " +
                        "Essa ação não pode ser desfeita.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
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
            text = "ATIVIDADE",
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
                        text = { Text(text = "Apagar atividade", color = colors.danger) },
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
                .testTag("activity-detail-loading"),
            color = McTheme.colors.accent,
            strokeWidth = 2.dp,
        )
    }
}

@Composable
private fun HeroCard(activity: StoredActivity) {
    val colors = McTheme.colors
    val imported = activity.imported
    McCard(variant = McCardVariant.ELEVATED) {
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
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(12.dp))
            McPill(text = sourcesLabel(activitySources(activity)))
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = formatDateTime(imported.startTime, ZoneId.of(activity.zoneId)),
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = formatDistanceMeters(imported.distanceM),
                style = McTextStyles.metricHero,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "km",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textSecondary,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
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
private fun ModalityCard(
    activity: StoredActivity,
    onSave: (com.meucoach.core.model.ActivityModality, Double?) -> Unit,
) {
    val colors = McTheme.colors
    val imported = activity.imported
    var selected by remember(activity.id, imported.modality, imported.modalitySource) {
        mutableStateOf(imported.modality)
    }
    var inclineText by remember(activity.id, imported.inclinePercent) {
        mutableStateOf(imported.inclinePercent?.toString()?.replace('.', ',').orEmpty())
    }
    var justSaved by remember(activity.id) { mutableStateOf(false) }
    val parsedIncline = inclineText.replace(',', '.').toDoubleOrNull()
    val inclineInvalid = selected == com.meucoach.core.model.ActivityModality.TREADMILL &&
        inclineText.isNotBlank() &&
        (parsedIncline == null || parsedIncline !in 0.0..30.0)
    val saveEnabled = !inclineInvalid &&
        (
            selected != imported.modality ||
                (
                    selected == com.meucoach.core.model.ActivityModality.TREADMILL &&
                        parsedIncline?.takeIf { it in 0.0..30.0 } != imported.inclinePercent
                    )
            )
    McCard(modifier = Modifier.testTag("activity-modality-card")) {
        Text(
            text = "Onde foi este treino?",
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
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
                selected = modality
                justSaved = false
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = selected.consequenceLabel(),
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
        if (selected == com.meucoach.core.model.ActivityModality.TREADMILL) {
            Spacer(modifier = Modifier.height(10.dp))
            androidx.compose.material3.OutlinedTextField(
                value = inclineText,
                onValueChange = { value ->
                    inclineText = value.filter { it.isDigit() || it == ',' || it == '.' }
                    justSaved = false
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
            text = "Salvar onde foi",
            onClick = {
                onSave(
                    selected,
                    if (selected == com.meucoach.core.model.ActivityModality.TREADMILL) {
                        parsedIncline?.takeIf { it in 0.0..30.0 }
                    } else {
                        null
                    },
                )
                justSaved = true
            },
            trailingArrow = false,
            enabled = saveEnabled,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("activity-modality-save"),
        )
        when {
            justSaved -> {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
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

            !saveEnabled && !inclineInvalid -> {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Nada mudou para salvar.",
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
            }
        }
    }
}

@Composable
private fun SplitsCard(activity: StoredActivity) {
    val colors = McTheme.colors
    val laps = activity.imported.laps
    val largeText = LocalDensity.current.fontScale >= 1.5f
    McCard {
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
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Ritmo ${paceLabel(lapPace(lap))}\n" +
                            "Tempo ${formatDuration(lap.durationSec)}\n" +
                            "FC ${lap.averageHeartRate?.toString() ?: "—"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "TRECHO",
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                    modifier = Modifier.weight(1.4f),
                )
                Text(
                    text = "RITMO",
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "TEMPO",
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f),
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
                    Column(modifier = Modifier.weight(1.4f)) {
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
                    }
                    Text(
                        text = paceLabel(lapPace(lap)),
                        style = McTextStyles.metricSmall,
                        color = colors.textPrimary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = formatDuration(lap.durationSec),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = lap.averageHeartRate?.toString() ?: "—",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.8f),
                    )
                }
            }
        }
    }
}

@Composable
private fun CalibrationCandidateCard(candidate: CalibrationCandidate, onCalibrate: () -> Unit) {
    val colors = McTheme.colors
    McCard(variant = McCardVariant.INSET) {
        Text(
            text = "Esta corrida pode calibrar seu limite",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "${formatDuration(candidate.durationSec)} com FC média de " +
                "${candidate.averageHeartRate} bpm. Se foi um esforço máximo e contínuo, " +
                "use os dados para atualizar sua FC no limite. Nada é salvo sem sua confirmação.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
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
    state: ActivityDetailUiState,
    hasGps: Boolean,
    onOpenStudio: () -> Unit,
    onCancelStory: () -> Unit,
    onRetryStory: () -> Unit,
    onShareStory: (Uri) -> Unit,
    onShareCover: (Uri) -> Unit,
    onSharePoster: (Uri) -> Unit,
) {
    val colors = McTheme.colors
    McCard {
        Text(
            text = if (hasGps) "Story do treino" else "Arte do treino",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (hasGps) {
                "Vídeo 9:16 com a rota colorida pela FC, um card por km e um encerramento com distância, " +
                    "ritmo médio e tempo total. O mapa é baixado de uma fonte pública de mapas; " +
                    "nenhuma coordenada exata é enviada."
            } else {
                "Card transparente (PNG) ou com sua foto (JPG) com distância, ritmo e tempo. " +
                    "Sem rota GPS, a arte usa o ícone de corrida no lugar do traçado."
            },
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = state.storyStudio.recipe.summaryLine(),
            style = McTextStyles.caption,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(14.dp))
        when (val story = state.storyExport) {
            StoryExportUiState.Idle -> McPrimaryButton(
                text = if (hasGps) "Story Studio" else "Arte Studio",
                onClick = onOpenStudio,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("story-studio-open"),
                minHeight = 48.dp,
            )

            StoryExportUiState.PreparingMap -> {
                Text(
                    text = "Baixando o mapa do OpenStreetMap…",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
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
                Text(
                    text = if (story.progress <= 0f) {
                        "Preparando o vídeo…"
                    } else {
                        "Gerando vídeo… ${(story.progress * 100).roundToInt()}%"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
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
                            text = "Capa 9:16",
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
private fun CoachReadingCard(verdict: StoryVerdict) {
    val colors = McTheme.colors
    McCard(variant = McCardVariant.INSET) {
        Text(
            text = "LEITURA DO COACH",
            style = McTextStyles.overline,
            color = colors.textTertiary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = verdict.headline,
            style = MaterialTheme.typography.titleMedium,
            color = colors.accentText,
        )
        verdict.proof?.let { proof ->
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = proof,
                style = McTextStyles.caption,
                color = colors.textSecondary,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = verdict.coachLine,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun SampleWarningCard(warning: String) {
    val colors = McTheme.colors
    McCard(variant = McCardVariant.INSET) {
        Text(
            text = "Gráficos indisponíveis",
            style = MaterialTheme.typography.titleSmall,
            color = colors.warning,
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
