package com.meucoach.app.ui.activitydetail

import android.graphics.Bitmap
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meucoach.app.story.ArtContrast
import com.meucoach.app.story.family
import com.meucoach.core.designsystem.component.McCallout
import com.meucoach.core.designsystem.component.McCalloutTone
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McChoiceChip
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McShapes
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtBlock
import com.meucoach.core.domain.story.ArtColor
import com.meucoach.core.domain.story.ArtFont
import com.meucoach.core.domain.story.ArtFormat
import com.meucoach.core.domain.story.ArtLayout
import com.meucoach.core.domain.story.ArtPhotoCrop
import com.meucoach.core.domain.story.ArtPhotoRef
import com.meucoach.core.domain.story.ArtRecipe
import com.meucoach.core.domain.story.ArtScrimMode
import com.meucoach.core.domain.story.ArtTemplate
import com.meucoach.core.domain.story.StoryRouteStroke
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

private const val SWATCH_BORDER_CONTRAST = 3.0

/** Summary line and poster-vs-art explanation at the top of the scroll content. */
@Composable
internal fun ArtSummaryHeader(state: StoryStudioUiState) {
    val colors = McTheme.colors
    Text(
        text = state.artRecipe.summaryLine(),
        style = MaterialTheme.typography.bodyMedium,
        color = colors.textSecondary,
        modifier = Modifier.testTag("art-summary"),
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = "Pôster automático: opaco, nasce com o vídeo. " +
            "Arte: transparente (PNG) ou com sua foto (JPG).",
        style = McTextStyles.caption,
        color = colors.textSecondary,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("art-poster-vs-art"),
    )
    Spacer(modifier = Modifier.height(12.dp))
}

/** Background toggle: transparent checker or photo card with scrim and warnings. */
@Composable
internal fun ArtBackgroundSection(
    state: StoryStudioUiState,
    actions: ArtStudioActions,
    controlsEnabled: Boolean,
    isPhoto: Boolean,
    scrimOn: Boolean,
    darkPreview: Boolean,
    onDarkPreviewChange: (Boolean) -> Unit,
    warning: String?,
    photoCache: ArtPhotoPreviewCache,
    viewport: State<Rect?>,
    onPick: () -> Unit,
) {
    val colors = McTheme.colors
    // Fundo: toggle Transparente | Foto + checker or photo card.
    SectionLabel("FUNDO")
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.selectableGroup(),
    ) {
        McChoiceChip(
            text = "Transparente",
            selected = !isPhoto,
            onClick = { actions.onBackground(ArtBackgroundMode.TRANSPARENT) },
            enabled = controlsEnabled,
            showCheck = true,
            modifier = Modifier.testTag("art-background-transparent"),
        )
        McChoiceChip(
            text = "Foto",
            selected = isPhoto,
            onClick = { actions.onBackground(ArtBackgroundMode.PHOTO) },
            enabled = controlsEnabled,
            showCheck = true,
            modifier = Modifier.testTag("art-background-photo"),
        )
    }
    Spacer(modifier = Modifier.height(8.dp))
    if (isPhoto) {
        Text(
            text = "Foto de fundo",
            style = McTextStyles.caption,
            color = colors.textTertiary,
            modifier = Modifier.testTag("art-photo-label"),
        )
        Spacer(modifier = Modifier.height(8.dp))
        ArtPhotoCard(
            state = state,
            actions = actions,
            enabled = controlsEnabled,
            photoCache = photoCache,
            viewport = viewport,
            onPick = onPick,
        )
        Spacer(modifier = Modifier.height(16.dp))
        SectionLabel("MÉTRICAS SOBRE A FOTO")
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.selectableGroup(),
        ) {
            McChoiceChip(
                text = "Com faixa escura",
                selected = scrimOn,
                onClick = { actions.onScrim(ArtScrimMode.ON) },
                enabled = controlsEnabled,
                showCheck = true,
                modifier = Modifier.testTag("art-scrim-on"),
            )
            McChoiceChip(
                text = "Sem faixa escura",
                selected = !scrimOn,
                onClick = { actions.onScrim(ArtScrimMode.OFF) },
                enabled = controlsEnabled,
                showCheck = true,
                modifier = Modifier.testTag("art-scrim-off"),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Sem a faixa, o texto fica direto na foto; confira se está legível.",
            style = McTextStyles.caption,
            color = colors.textTertiary,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("art-scrim-caption"),
        )
    } else {
        Text(
            text = "Fundo transparente",
            style = McTextStyles.caption,
            color = colors.textTertiary,
            modifier = Modifier.testTag("art-transparent-label"),
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.selectableGroup(),
        ) {
            McChoiceChip(
                text = "Fundo escuro",
                selected = darkPreview,
                onClick = { onDarkPreviewChange(true) },
                showCheck = true,
                modifier = Modifier.testTag("art-checker-dark"),
            )
            McChoiceChip(
                text = "Fundo claro",
                selected = !darkPreview,
                onClick = { onDarkPreviewChange(false) },
                showCheck = true,
                modifier = Modifier.testTag("art-checker-light"),
            )
        }
    }
    if (state.artMissingPhotoWarning) {
        Spacer(modifier = Modifier.height(8.dp))
        McCallout(
            title = "Foto não encontrada",
            body = ActivityDetailViewModel.PHOTO_MISSING_WARNING,
            tone = McCalloutTone.WARNING,
            icon = Icons.Outlined.WarningAmber,
            modifier = Modifier.testTag("art-photo-missing"),
            action = {
                McTextButton(
                    text = "Entendi",
                    onClick = { actions.onDismissMissingPhoto() },
                    modifier = Modifier.testTag("art-photo-missing-dismiss"),
                )
            },
        )
    }
    warning?.let { message ->
        Spacer(modifier = Modifier.height(8.dp))
        McCallout(
            title = "Atenção ao contraste",
            body = message,
            tone = McCalloutTone.WARNING,
            icon = Icons.Outlined.WarningAmber,
            modifier = Modifier.testTag("art-contrast-warning"),
        )
    }
}

@Composable
internal fun ArtFormatCard(state: StoryStudioUiState, actions: ArtStudioActions, controlsEnabled: Boolean) {
    McCard(variant = McCardVariant.ELEVATED) {
        StudioCardHeader(
            overline = "FORMATO",
            title = "Formato do card",
            subtitle = "4:5 é o padrão do feed; 1:1 é compacto; 9:16 é para story.",
        )
        Spacer(modifier = Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.selectableGroup(),
        ) {
            ArtFormat.entries.forEach { format ->
                McChoiceChip(
                    text = formatLabel(format),
                    selected = state.artRecipe.format == format,
                    onClick = { actions.onFormat(format) },
                    enabled = controlsEnabled,
                    showCheck = true,
                    modifier = Modifier.testTag("art-format-${format.name.lowercase(Locale.ROOT)}"),
                )
            }
        }
    }
}

@Composable
internal fun ArtExtrasCard(
    state: StoryStudioUiState,
    actions: ArtStudioActions,
    controlsEnabled: Boolean,
    artOptions: List<StoryExtraOption>,
) {
    val colors = McTheme.colors
    McCard(variant = McCardVariant.ELEVATED) {
        StudioCardHeader(
            overline = "EXTRAS (${state.artRecipe.extras.size}/${ArtRecipe.MAX_EXTRAS})",
            title = "Destaques da arte",
            subtitle = "Até 2 métricas extras além de distância, ritmo e tempo.",
            trailing = {
                ExtrasCounter(
                    selected = state.artRecipe.extras.size,
                    max = ArtRecipe.MAX_EXTRAS,
                )
            },
        )
        Spacer(modifier = Modifier.height(12.dp))
        Column(
            modifier = Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            artOptions.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { option ->
                        val selected = option.extra in state.artRecipe.extras
                        val blocked = !selected && state.artRecipe.extras.size >= ArtRecipe.MAX_EXTRAS
                        ExtraTile(
                            option = option,
                            selected = selected,
                            enabled = (option.isAvailable && !blocked && controlsEnabled) || selected,
                            onClick = { actions.onToggleExtra(option.extra) },
                            modifier = Modifier.weight(1f),
                            tagPrefix = "art-extra",
                            selectionHint = "Na arte",
                            limitReached = blocked,
                        )
                    }
                    if (row.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Sem dado, a métrica fica de fora — nunca vira zero.",
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
    }
}

@Composable
internal fun ArtColorsCard(state: StoryStudioUiState, actions: ArtStudioActions, controlsEnabled: Boolean) {
    val colors = McTheme.colors
    McCard(
        modifier = Modifier.testTag("art-colors"),
        variant = McCardVariant.ELEVATED,
    ) {
        StudioCardHeader(
            overline = "CORES",
            title = "Texto e traçado",
            subtitle = "Escolhidos de forma independente; a arte é transparente.",
        )
        Spacer(modifier = Modifier.height(12.dp))
        SwatchRow(
            title = "Cor do texto",
            selected = state.artRecipe.textColor,
            onSelected = actions.onTextColor,
            tagPrefix = "art-text-color",
            enabled = controlsEnabled,
        )
        Spacer(modifier = Modifier.height(16.dp))
        SwatchRow(
            title = "Cor do traçado",
            selected = state.artRecipe.routeColor,
            onSelected = actions.onRouteColor,
            tagPrefix = "art-route-color",
            enabled = controlsEnabled,
        )
        Spacer(modifier = Modifier.height(16.dp))
        SectionLabel("ESTILO DO TRAÇADO")
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.selectableGroup(),
        ) {
            StoryRouteStroke.entries.forEach { stroke ->
                McChoiceChip(
                    text = routeStrokeLabel(stroke),
                    selected = state.artRecipe.routeStroke == stroke,
                    onClick = { actions.onRouteStroke(stroke) },
                    enabled = controlsEnabled,
                    showCheck = true,
                    modifier = Modifier.testTag(
                        "art-route-stroke-${stroke.name.lowercase(Locale.ROOT)}",
                    ),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = routeStrokeHint(state.artRecipe.routeStroke),
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
    }
}

@Composable
internal fun ArtFontCard(state: StoryStudioUiState, actions: ArtStudioActions, controlsEnabled: Boolean) {
    val colors = McTheme.colors
    McCard(variant = McCardVariant.ELEVATED) {
        StudioCardHeader(
            overline = "FONTE",
            title = "Família da arte",
            subtitle = "Os nomes seguem em Inter; a prévia usa a selecionada.",
        )
        Spacer(modifier = Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.selectableGroup(),
        ) {
            ArtFont.entries.forEach { font ->
                McChoiceChip(
                    text = fontLabel(font),
                    selected = state.artRecipe.font == font,
                    onClick = { actions.onFont(font) },
                    enabled = controlsEnabled,
                    showCheck = true,
                    modifier = Modifier.testTag("art-font-${font.name.lowercase(Locale.ROOT)}"),
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Surface(
            shape = McShapes.medium,
            color = colors.studioControlSurface(),
            border = BorderStroke(1.dp, colors.borderSubtle),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("art-font-preview"),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = fontLabel(state.artRecipe.font),
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "5,12 km · 30:00 · çãá",
                    fontFamily = state.artRecipe.font.family,
                    fontSize = MaterialTheme.typography.headlineSmall.fontSize,
                    color = colors.textPrimary,
                )
            }
        }
    }
}

/** One-shot share handoffs for art and foto viva exports. */
@Composable
internal fun ArtExportShareEffects(
    export: ArtExportUiState,
    photoFilm: StateFlow<PhotoFilmExportUiState>,
    actions: ArtStudioActions,
) {
    val film by photoFilm.collectAsStateWithLifecycle()
    LaunchedEffect(export) {
        val done = export as? ArtExportUiState.Done
        if (done != null && done.forShare) {
            if (done.target == ArtShareTarget.INSTAGRAM) {
                actions.onShareInstagram(done.shareUri, done.uri)
            } else {
                actions.onShare(done.uri)
            }
            // P0-2: the event belongs to the view model; consuming it keeps
            // rotation, tab switches and reopen from replaying the same sheet.
            actions.onShareConsumed()
        }
    }
    LaunchedEffect(film) {
        val done = film as? PhotoFilmExportUiState.Done
        if (done != null && done.forShare) {
            actions.onShareFilm(done.uri)
            actions.onFilmShareConsumed()
        }
    }
}

@Composable
internal fun ArtExportActions(
    state: StoryStudioUiState,
    actions: ArtStudioActions,
    export: ArtExportUiState,
    isPhoto: Boolean,
    hasArtPlan: Boolean,
    instagramAvailable: Boolean,
    canExport: Boolean,
    inFlight: ArtExportUiState.Exporting?,
    busy: Boolean,
) {
    val colors = McTheme.colors
    if (instagramAvailable && !isPhoto && hasArtPlan) {
        McSecondaryButton(
            text = if (inFlight?.target == ArtShareTarget.INSTAGRAM) {
                "Abrindo Instagram…"
            } else {
                "Instagram Story"
            },
            onClick = { actions.onInstagramShareClick() },
            enabled = canExport,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("art-share-instagram"),
            minHeight = 48.dp,
            loading = inFlight?.target == ArtShareTarget.INSTAGRAM,
            loadingTag = "art-share-instagram-progress",
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Abre o Instagram com a arte como figurinha; escolha a foto lá.",
            style = McTextStyles.caption,
            color = colors.textTertiary,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("art-share-instagram-caption"),
        )
        Spacer(modifier = Modifier.height(10.dp))
    }
    val sharingGeneric = inFlight?.forShare == true &&
        inFlight.target == ArtShareTarget.GENERIC
    McPrimaryButton(
        text = if (sharingGeneric) "Compartilhando…" else "Compartilhar",
        onClick = { actions.onShareClick() },
        enabled = canExport,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("art-share"),
        loading = sharingGeneric,
        loadingTag = "art-share-progress",
    )
    Spacer(modifier = Modifier.height(10.dp))
    val saveLabel = if (isPhoto) "Salvar JPG" else "Salvar PNG"
    McSecondaryButton(
        text = if (inFlight != null && !inFlight.forShare) "Salvando…" else saveLabel,
        onClick = { actions.onSave() },
        enabled = canExport,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("art-save"),
        minHeight = 48.dp,
        loading = inFlight != null && !inFlight.forShare,
        loadingTag = "art-save-progress",
    )
    if (busy) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Processando foto…",
            style = McTextStyles.caption,
            color = colors.textSecondary,
            modifier = Modifier
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag("art-photo-busy"),
        )
    }
    if (inFlight != null) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (inFlight.forShare) "Gerando arte…" else "Salvando arte…",
            style = McTextStyles.caption,
            color = colors.textSecondary,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag("art-export-status"),
        )
    }
    state.artPhotoError?.let { message ->
        Spacer(modifier = Modifier.height(8.dp))
        McCallout(
            title = "Não foi possível usar a foto",
            body = message,
            tone = McCalloutTone.DANGER,
            icon = Icons.Outlined.WarningAmber,
            modifier = Modifier
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag("art-photo-error"),
            action = {
                McTextButton(
                    text = "Tentar de novo",
                    onClick = { actions.onRetryPhoto() },
                    modifier = Modifier.testTag("art-photo-retry"),
                )
            },
        )
    }
    when (export) {
        is ArtExportUiState.Done -> {
            if (!export.forShare) {
                Spacer(modifier = Modifier.height(6.dp))
                val confirmation = if (state.artRecipe.background == ArtBackgroundMode.PHOTO) {
                    ART_SAVED_JPG
                } else {
                    ART_SAVED_PNG
                }
                Text(
                    text = confirmation,
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .testTag("art-export-done"),
                )
            }
        }

        is ArtExportUiState.Error -> {
            Spacer(modifier = Modifier.height(8.dp))
            McCallout(
                title = "Não foi possível gerar a arte",
                body = export.message,
                tone = McCalloutTone.DANGER,
                icon = Icons.Outlined.WarningAmber,
                modifier = Modifier
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .testTag("art-export-error"),
                action = {
                    McTextButton(
                        text = "Tentar de novo",
                        onClick = { actions.onRetry() },
                        modifier = Modifier.testTag("art-export-retry"),
                    )
                },
            )
        }

        ArtExportUiState.Stale -> {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = ART_STALE_COPY,
                style = McTextStyles.caption,
                color = colors.textSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .testTag("art-export-stale"),
            )
        }

        else -> Unit
    }
}

@Composable
internal fun ArtFooterHints(hasArtPlan: Boolean, hasRoute: Boolean, isPhoto: Boolean, photo: ArtPhotoRef?) {
    val colors = McTheme.colors
    if (!hasArtPlan) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Sem distância e tempo suficientes para a arte.",
            style = McTextStyles.caption,
            color = colors.textSecondary,
            modifier = Modifier.testTag("art-no-data"),
        )
    } else if (!hasRoute) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Sem rota GPS: a arte usa o ícone de corrida no lugar do traçado.",
            style = McTextStyles.caption,
            color = colors.textSecondary,
            modifier = Modifier.testTag("art-no-route"),
        )
    } else if (isPhoto && photo == null) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Escolha uma foto para o fundo",
            style = McTextStyles.caption,
            color = colors.textSecondary,
            modifier = Modifier.testTag("art-photo-required"),
        )
    }
}

@Composable
internal fun ArtRemovePhotoDialog(actions: ArtStudioActions) {
    val colors = McTheme.colors
    AlertDialog(
        onDismissRequest = { actions.onCancelRemove() },
        title = { Text(text = "Remover a foto?") },
        text = { Text(text = "A arte volta ao fundo transparente.") },
        confirmButton = {
            TextButton(
                onClick = { actions.onRemovePhoto() },
                modifier = Modifier.testTag("art-photo-confirm-remove"),
            ) {
                Text(text = "Remover", color = colors.danger)
            }
        },
        dismissButton = {
            TextButton(
                onClick = { actions.onCancelRemove() },
                modifier = Modifier.testTag("art-photo-cancel-remove"),
            ) {
                Text(text = "Cancelar", color = colors.textPrimary)
            }
        },
        containerColor = colors.surfaceElevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
    )
}

@Composable
internal fun SwatchRow(
    title: String,
    selected: ArtColor,
    onSelected: (ArtColor) -> Unit,
    tagPrefix: String,
    enabled: Boolean = true,
) {
    val colors = McTheme.colors
    val surfaceArgb = colors.surfaceElevated.toArgb()
    Text(
        text = title,
        style = McTextStyles.caption,
        color = colors.textTertiary,
        modifier = Modifier
            .semantics(mergeDescendants = true) {
                heading()
            },
    )
    Spacer(modifier = Modifier.height(8.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.selectableGroup(),
    ) {
        ArtColor.entries.forEach { color ->
            val isSelected = color == selected
            // A white swatch on the light surface (1.08:1) and a black one on
            // the dark surface need a border that is visible by itself; the
            // swatch fill (the art value) never changes.
            val needsContrastBorder = ArtContrast.ratio(color.argb, surfaceArgb) < SWATCH_BORDER_CONTRAST
            Surface(
                shape = CircleShape,
                color = Color(color.argb),
                border = when {
                    isSelected -> BorderStroke(2.dp, colors.textPrimary)
                    needsContrastBorder -> BorderStroke(1.5.dp, colors.textSecondary)
                    else -> BorderStroke(1.dp, colors.borderSubtle)
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .selectable(
                        selected = isSelected,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = { onSelected(color) },
                    )
                    .semantics {
                        contentDescription = "$title: ${swatchLabel(color)}"
                    }
                    .testTag("$tagPrefix-${color.name.lowercase(Locale.ROOT)}"),
            ) {
                if (isSelected) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            tint = checkTint(color),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = "Selecionada: ${swatchLabel(selected)}",
        style = McTextStyles.caption,
        color = colors.textTertiary,
        modifier = Modifier.testTag("$tagPrefix-selected"),
    )
}

@Composable
internal fun ArtPositionCard(state: StoryStudioUiState, actions: ArtStudioActions, enabled: Boolean) {
    val layout = state.artRecipe.layout
    McCard(
        variant = McCardVariant.ELEVATED,
        modifier = Modifier.testTag("art-position-card"),
    ) {
        StudioCardHeader(
            overline = "POSIÇÃO",
            title = "Posição dos blocos",
            subtitle = "Presets mudam o arranjo; o ajuste fino move o bloco selecionado em passos de 2%. " +
                "Tudo move os 5 blocos juntos.",
        )
        Spacer(modifier = Modifier.height(12.dp))
        SectionLabel("Modelo")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.selectableGroup(),
        ) {
            ArtTemplate.entries.forEach { template ->
                val selected = layout.template == template
                McChoiceChip(
                    text = templateLabel(template),
                    selected = selected,
                    onClick = { actions.onTemplate(template) },
                    enabled = enabled,
                    showCheck = true,
                    modifier = Modifier.testTag("art-template-${template.name.lowercase(Locale.ROOT)}"),
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        SectionLabel("Bloco")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.selectableGroup(),
        ) {
            ArtBlock.entries.forEach { block ->
                val selected = !state.artMoveAllBlocks && state.artSelectedBlock == block
                McChoiceChip(
                    text = blockLabel(block),
                    selected = selected,
                    onClick = { actions.onBlock(block) },
                    enabled = enabled,
                    showCheck = true,
                    modifier = Modifier.testTag("art-block-${block.name.lowercase(Locale.ROOT)}"),
                )
            }
            McChoiceChip(
                text = "Tudo",
                selected = state.artMoveAllBlocks,
                onClick = { actions.onSelectAllBlocks() },
                enabled = enabled,
                showCheck = true,
                modifier = Modifier.testTag("art-block-all"),
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        SectionLabel("Ajuste fino")
        val block = state.artSelectedBlock
        val movingAll = state.artMoveAllBlocks
        val blockName = blockLabel(block).lowercase(Locale.ROOT)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NudgeButton(
                description = if (movingAll) {
                    "Mover todos os blocos para a esquerda"
                } else {
                    "Mover $blockName para a esquerda"
                },
                tag = "art-nudge-left",
                enabled = enabled,
                onClick = { actions.onNudge(block, -ActivityDetailViewModel.NUDGE_STEP, 0f) },
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
            )
            NudgeButton(
                description = if (movingAll) {
                    "Mover todos os blocos para a direita"
                } else {
                    "Mover $blockName para a direita"
                },
                tag = "art-nudge-right",
                enabled = enabled,
                onClick = { actions.onNudge(block, ActivityDetailViewModel.NUDGE_STEP, 0f) },
                icon = Icons.AutoMirrored.Outlined.ArrowForward,
            )
            NudgeButton(
                description = if (movingAll) {
                    "Mover todos os blocos para cima"
                } else {
                    "Mover $blockName para cima"
                },
                tag = "art-nudge-up",
                enabled = enabled,
                onClick = { actions.onNudge(block, 0f, -ActivityDetailViewModel.NUDGE_STEP) },
                icon = Icons.Outlined.ArrowUpward,
            )
            NudgeButton(
                description = if (movingAll) {
                    "Mover todos os blocos para baixo"
                } else {
                    "Mover $blockName para baixo"
                },
                tag = "art-nudge-down",
                enabled = enabled,
                onClick = { actions.onNudge(block, 0f, ActivityDetailViewModel.NUDGE_STEP) },
                icon = Icons.Outlined.ArrowDownward,
            )
        }
    }
}

@Composable
private fun NudgeButton(
    description: String,
    tag: String,
    enabled: Boolean,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
) {
    val colors = McTheme.colors
    Surface(
        shape = McShapes.small,
        color = colors.studioControlSurface(),
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = Modifier
            .size(48.dp)
            .clip(McShapes.small),
    ) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier
                .fillMaxSize()
                .testTag(tag)
                .semantics { contentDescription = description },
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) colors.textPrimary else colors.textTertiary,
            )
        }
    }
}

@Composable
internal fun ArtTextScaleCard(state: StoryStudioUiState, actions: ArtStudioActions, enabled: Boolean) {
    val colors = McTheme.colors
    val scale = state.artRecipe.layout.textScalePercent
    McCard(
        variant = McCardVariant.ELEVATED,
        modifier = Modifier.testTag("art-text-scale-card"),
    ) {
        StudioCardHeader(
            overline = "TAMANHO DO TEXTO",
            title = "Tamanho do texto",
            subtitle = "80% a 130%, em passos de 5%. A marca e a rota não mudam.",
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            McSecondaryButton(
                text = "−",
                onClick = { actions.onTextScale((scale - 5).coerceAtLeast(ArtLayout.MIN_TEXT_SCALE_PERCENT)) },
                enabled = enabled && scale > ArtLayout.MIN_TEXT_SCALE_PERCENT,
                modifier = Modifier
                    .testTag("art-text-scale-minus")
                    .semantics { contentDescription = "Diminuir tamanho do texto" },
                minHeight = 48.dp,
            )
            Text(
                text = "Tamanho do texto: $scale%",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "Tamanho do texto: $scale por cento" }
                    .testTag("art-text-scale-value"),
            )
            McSecondaryButton(
                text = "+",
                onClick = { actions.onTextScale((scale + 5).coerceAtMost(ArtLayout.MAX_TEXT_SCALE_PERCENT)) },
                enabled = enabled && scale < ArtLayout.MAX_TEXT_SCALE_PERCENT,
                modifier = Modifier
                    .testTag("art-text-scale-plus")
                    .semantics { contentDescription = "Aumentar tamanho do texto" },
                minHeight = 48.dp,
            )
        }
    }
}

@Composable
internal fun ArtCropEditor(state: StoryStudioUiState, actions: ArtStudioActions, modifier: Modifier = Modifier) {
    val colors = McTheme.colors
    val draft = state.artCropDraft
    val photo = state.artRecipe.photo
    val busy = state.artPhotoBusy
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(4.dp),
    ) {
        Text(
            text = "AJUSTAR FOTO",
            style = McTextStyles.overline,
            color = colors.textTertiary,
            modifier = Modifier.testTag("art-crop-title"),
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (photo != null) {
            // Decode the whole source once per photoId; focus/zoom only change
            // the Canvas crop (same ArtPhotoCrop.resolve as the exporter). The
            // replaced bitmap is left to the GC and never recycled in place
            // while a frame may still draw it (ADR 0061 §7).
            val loadSource by rememberUpdatedState(actions.onLoadCropSource)
            var source by remember(photo.photoId) { mutableStateOf<Bitmap?>(null) }
            LaunchedEffect(photo.photoId) {
                source = withContext(Dispatchers.Default) {
                    try {
                        loadSource(photo, CROP_SOURCE_MAX_WIDTH)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        Log.w(ART_PREVIEW_TAG, "Crop source load failed (${error::class.simpleName})")
                        null
                    }
                }
            }
            val image = source
            val crop = image?.let { draft.resolve(state.artRecipe.format, it.width, it.height) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
                    .clip(McShapes.medium)
                    .background(colors.surface)
                    .border(1.dp, colors.borderSubtle, McShapes.medium)
                    .testTag("art-crop-preview")
                    .then(
                        if (image != null && crop != null) {
                            Modifier.semantics { contentDescription = "Prévia do enquadramento" }
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (image != null && crop != null) {
                    val srcLeft = floor(crop.left * image.width).toInt().coerceIn(0, image.width - 1)
                    val srcTop = floor(crop.top * image.height).toInt().coerceIn(0, image.height - 1)
                    val srcRight = ceil(crop.right * image.width).toInt().coerceIn(srcLeft + 1, image.width)
                    val srcBottom = ceil(crop.bottom * image.height).toInt().coerceIn(srcTop + 1, image.height)
                    val srcWidth = srcRight - srcLeft
                    val srcHeight = srcBottom - srcTop
                    val imageBitmap = remember(image) { image.asImageBitmap() }
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Keep the previous ContentScale.Crop framing of the
                        // resolved crop inside the 320 dp preview box.
                        val scale = maxOf(size.width / srcWidth, size.height / srcHeight)
                        val dstWidth = srcWidth * scale
                        val dstHeight = srcHeight * scale
                        val dstLeft = (size.width - dstWidth) / 2f
                        val dstTop = (size.height - dstHeight) / 2f
                        clipRect {
                            drawImage(
                                image = imageBitmap,
                                srcOffset = IntOffset(srcLeft, srcTop),
                                srcSize = IntSize(srcWidth, srcHeight),
                                dstOffset = IntOffset(dstLeft.roundToInt(), dstTop.roundToInt()),
                                dstSize = IntSize(dstWidth.roundToInt(), dstHeight.roundToInt()),
                                filterQuality = FilterQuality.Medium,
                            )
                        }
                    }
                } else {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .size(24.dp)
                            .semantics { contentDescription = "Carregando prévia do enquadramento" },
                        strokeWidth = 2.dp,
                        color = colors.textTertiary,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        state.artPhotoQualityWarning?.let { message ->
            McCallout(
                title = "Qualidade da foto",
                body = message,
                tone = McCalloutTone.WARNING,
                icon = Icons.Outlined.WarningAmber,
                modifier = Modifier.testTag("art-crop-quality"),
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        Text(
            text = "Foco",
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NudgeButton(
                description = "Mover foco para a esquerda",
                tag = "art-crop-left",
                enabled = !busy,
                onClick = {
                    actions.onCropChange(
                        (draft.focusX - ActivityDetailViewModel.CROP_FOCUS_STEP).coerceIn(0f, 1f),
                        draft.focusY,
                        draft.zoom,
                    )
                },
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
            )
            NudgeButton(
                description = "Mover foco para a direita",
                tag = "art-crop-right",
                enabled = !busy,
                onClick = {
                    actions.onCropChange(
                        (draft.focusX + ActivityDetailViewModel.CROP_FOCUS_STEP).coerceIn(0f, 1f),
                        draft.focusY,
                        draft.zoom,
                    )
                },
                icon = Icons.AutoMirrored.Outlined.ArrowForward,
            )
            NudgeButton(
                description = "Mover foco para cima",
                tag = "art-crop-up",
                enabled = !busy,
                onClick = {
                    actions.onCropChange(
                        draft.focusX,
                        (draft.focusY - ActivityDetailViewModel.CROP_FOCUS_STEP).coerceIn(0f, 1f),
                        draft.zoom,
                    )
                },
                icon = Icons.Outlined.ArrowUpward,
            )
            NudgeButton(
                description = "Mover foco para baixo",
                tag = "art-crop-down",
                enabled = !busy,
                onClick = {
                    actions.onCropChange(
                        draft.focusX,
                        (draft.focusY + ActivityDetailViewModel.CROP_FOCUS_STEP).coerceIn(0f, 1f),
                        draft.zoom,
                    )
                },
                icon = Icons.Outlined.ArrowDownward,
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(text = "Zoom", style = McTextStyles.caption, color = colors.textTertiary)
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            McSecondaryButton(
                text = "−",
                onClick = {
                    actions.onCropChange(
                        draft.focusX,
                        draft.focusY,
                        (draft.zoom - ActivityDetailViewModel.CROP_ZOOM_STEP).coerceAtLeast(
                            ArtPhotoCrop.MIN_ZOOM,
                        ),
                    )
                },
                enabled = !busy && draft.zoom > ArtPhotoCrop.MIN_ZOOM,
                modifier = Modifier
                    .testTag("art-crop-zoom-out")
                    .semantics { contentDescription = "Afastar zoom" },
                minHeight = 48.dp,
            )
            Text(
                text = "Zoom ${((draft.zoom * 10).toInt() / 10f)}x",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
                modifier = Modifier
                    .weight(1f)
                    .testTag("art-crop-zoom-value"),
            )
            McSecondaryButton(
                text = "+",
                onClick = {
                    actions.onCropChange(
                        draft.focusX,
                        draft.focusY,
                        (draft.zoom + ActivityDetailViewModel.CROP_ZOOM_STEP).coerceAtMost(ArtPhotoCrop.MAX_ZOOM),
                    )
                },
                enabled = !busy && draft.zoom < ArtPhotoCrop.MAX_ZOOM,
                modifier = Modifier
                    .testTag("art-crop-zoom-in")
                    .semantics { contentDescription = "Aproximar zoom" },
                minHeight = 48.dp,
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        val largeFont = LocalDensity.current.fontScale >= 1.5f
        if (largeFont) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                McSecondaryButton(
                    text = "Centralizar",
                    onClick = { actions.onCenterCrop() },
                    enabled = !busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("art-crop-center"),
                    minHeight = 48.dp,
                )
                McSecondaryButton(
                    text = "Enquadrar",
                    onClick = { actions.onFrameCrop() },
                    enabled = !busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("art-crop-frame"),
                    minHeight = 48.dp,
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                McSecondaryButton(
                    text = "Centralizar",
                    onClick = { actions.onCenterCrop() },
                    enabled = !busy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("art-crop-center"),
                    minHeight = 48.dp,
                )
                McSecondaryButton(
                    text = "Enquadrar",
                    onClick = { actions.onFrameCrop() },
                    enabled = !busy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("art-crop-frame"),
                    minHeight = 48.dp,
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        if (largeFont) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                McSecondaryButton(
                    text = "Cancelar",
                    onClick = { actions.onCancelCrop() },
                    enabled = !busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("art-crop-cancel"),
                    minHeight = 48.dp,
                )
                McPrimaryButton(
                    text = if (busy) "Aplicando…" else "Aplicar",
                    onClick = { actions.onApplyCrop() },
                    enabled = !busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("art-crop-apply"),
                    minHeight = 48.dp,
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                McSecondaryButton(
                    text = "Cancelar",
                    onClick = { actions.onCancelCrop() },
                    enabled = !busy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("art-crop-cancel"),
                    minHeight = 48.dp,
                )
                McPrimaryButton(
                    text = if (busy) "Aplicando…" else "Aplicar",
                    onClick = { actions.onApplyCrop() },
                    enabled = !busy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("art-crop-apply"),
                    minHeight = 48.dp,
                )
            }
        }
        state.artPhotoError?.let { message ->
            Spacer(modifier = Modifier.height(8.dp))
            McCallout(
                title = "Não foi possível usar a foto",
                body = message,
                tone = McCalloutTone.DANGER,
                icon = Icons.Outlined.WarningAmber,
                modifier = Modifier
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .testTag("art-crop-error"),
            )
        }
    }
}
