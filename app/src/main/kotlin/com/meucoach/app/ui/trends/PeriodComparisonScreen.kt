package com.meucoach.app.ui.trends

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McEmptyState
import com.meucoach.core.designsystem.component.McErrorState
import com.meucoach.core.designsystem.component.McSegmentedControl
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McShapes
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import java.time.YearMonth

@Composable
fun PeriodComparisonScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PeriodComparisonViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    PeriodComparisonContent(
        state = state,
        onBack = onBack,
        onSelectPreset = viewModel::selectPreset,
        onSelectPeriodA = viewModel::selectPeriodA,
        onSelectPeriodB = viewModel::selectPeriodB,
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}

/**
 * Second-level Trends screen that compares two calendar months. Every number
 * comes from the pure period-comparison domain; this screen only chooses
 * months and renders rows/charts with neutral deltas and honest gaps.
 */
@Composable
internal fun PeriodComparisonContent(
    state: PeriodComparisonUiState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onSelectPreset: (PeriodComparisonPreset) -> Unit = {},
    onSelectPeriodA: (YearMonth) -> Unit = {},
    onSelectPeriodB: (YearMonth) -> Unit = {},
    onRetry: () -> Unit = {},
) {
    val colors = McTheme.colors
    var pickerSlot by rememberSaveable { mutableStateOf<String?>(null) }
    var helpOpen by remember { mutableStateOf(false) }
    var chartMetricName by rememberSaveable { mutableStateOf(ComparisonChartMetric.DISTANCE.name) }
    val chartMetric = ComparisonChartMetric.valueOf(chartMetricName)
    val comparison = state.comparison
    val monthA = state.periodA
    val monthB = state.periodB
    val errorMessage = state.errorMessage

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            CompareTopBar(onBack = onBack)
            when {
                state.isLoading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .size(24.dp)
                            .testTag("compare-loading"),
                        color = colors.accent,
                        strokeWidth = 2.dp,
                    )
                }

                errorMessage != null && (comparison == null || monthA == null || monthB == null) -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    McErrorState(
                        message = errorMessage,
                        modifier = Modifier.testTag("compare-error-card"),
                        actionLabel = "Tentar de novo",
                        onAction = onRetry,
                        actionModifier = Modifier.testTag("compare-error-retry"),
                    )
                }

                state.profile == null -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    McEmptyState(
                        icon = Icons.AutoMirrored.Outlined.ShowChart,
                        title = "Perfil não configurado",
                        description = "Complete o onboarding para comparar seus períodos.",
                    )
                }

                comparison == null || monthA == null || monthB == null -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    McEmptyState(
                        icon = Icons.AutoMirrored.Outlined.ShowChart,
                        title = "Ainda não há corridas para comparar",
                        description = "Importe corridas de rua ou esteira para ver o que mudou entre meses. " +
                            "Seus dados ficam só neste aparelho.",
                    )
                }

                else -> LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .testTag("compare-list"),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (errorMessage != null) {
                        item {
                            McErrorState(
                                message = errorMessage,
                                modifier = Modifier.testTag("compare-error-card"),
                                actionLabel = "Tentar de novo",
                                onAction = onRetry,
                                actionModifier = Modifier.testTag("compare-error-retry"),
                            )
                        }
                    }
                    item {
                        Column {
                            Text(
                                text = "EVOLUÇÃO",
                                style = McTextStyles.overline,
                                color = colors.textTertiary,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Comparar períodos",
                                style = MaterialTheme.typography.headlineLarge,
                                color = colors.textPrimary,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "O que mudou no seu treino entre dois meses. Números descritivos, sem nota.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }
                    }
                    item {
                        PeriodSelectorCard(
                            state = state,
                            monthA = monthA,
                            monthB = monthB,
                            onEditA = { pickerSlot = SLOT_A },
                            onEditB = { pickerSlot = SLOT_B },
                            onSelectPreset = onSelectPreset,
                        )
                    }
                    item {
                        ComparisonHeroCard(
                            comparison = comparison,
                            monthA = monthA,
                            monthB = monthB,
                        )
                    }
                    if (monthA != monthB) {
                        item {
                            ComparisonSummaryCard(
                                comparison = comparison,
                                monthA = monthA,
                                monthB = monthB,
                            )
                        }
                    }
                    val partialNote = PeriodComparisonFormat.partialNote(comparison, monthA, monthB)
                    if (partialNote != null) {
                        item {
                            PartialNoteCard(note = partialNote)
                        }
                    }
                    item {
                        EvolutionChartCard(
                            trajectory = state.trajectory,
                            monthA = monthA,
                            monthB = monthB,
                            selectedMetric = chartMetric,
                            onMetricSelected = { chartMetricName = it.name },
                            outsideMonth = state.outsideTrajectoryMonth,
                        )
                    }
                    item {
                        VolumeComparisonCard(
                            comparison = comparison,
                            monthA = monthA,
                            monthB = monthB,
                        )
                    }
                    item {
                        IntensityComparisonCard(
                            comparison = comparison,
                            monthA = monthA,
                            monthB = monthB,
                        )
                    }
                    item {
                        EconomyTrendCard(
                            trajectory = state.trajectory,
                            monthA = monthA,
                            monthB = monthB,
                            outsideMonth = state.outsideTrajectoryMonth,
                        )
                    }
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            McTextButton(
                                text = "Como ler estes números",
                                onClick = { helpOpen = true },
                                modifier = Modifier.testTag("compare-help-button"),
                            )
                        }
                    }
                    item {
                        Text(
                            text = "Números descritivos, não uma nota. Sem dados, a diferença não é calculada.",
                            style = McTextStyles.caption,
                            color = colors.textTertiary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("compare-footer"),
                        )
                    }
                }
            }
        }
    }

    val slot = pickerSlot
    if (slot != null && monthA != null && monthB != null) {
        val editingA = slot == SLOT_A
        MonthPickerSheet(
            targetLabel = if (editingA) "período A" else "período B",
            selected = if (editingA) monthA else monthB,
            months = state.availableMonths,
            disabledMonth = if (monthA == monthB) {
                null
            } else if (editingA) {
                monthB
            } else {
                monthA
            },
            disabledLabel = if (editingA) "Período B atual" else "Período A atual",
            runsByMonth = state.runsByMonth,
            onSelect = { month ->
                if (editingA) onSelectPeriodA(month) else onSelectPeriodB(month)
                pickerSlot = null
            },
            onDismiss = { pickerSlot = null },
        )
    }
    if (helpOpen) {
        ComparisonHelpSheet(onDismiss = { helpOpen = false })
    }
}

@Composable
private fun CompareTopBar(onBack: () -> Unit) {
    val colors = McTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .heightIn(min = 56.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("compare-back"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Voltar",
                tint = colors.textPrimary,
            )
        }
        Text(
            text = "Tendências",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun PeriodSelectorCard(
    state: PeriodComparisonUiState,
    monthA: YearMonth,
    monthB: YearMonth,
    onEditA: () -> Unit,
    onEditB: () -> Unit,
    onSelectPreset: (PeriodComparisonPreset) -> Unit,
) {
    val colors = McTheme.colors
    val highlightA = periodHighlightA(colors)
    val highlightB = periodHighlightB(colors)
    val comparison = state.comparison
    val largeText = LocalDensity.current.fontScale >= 1.5f
    // A custom month pair leaves preset null: neither segment may look selected.
    val presetOptions: List<PeriodComparisonPreset?> = listOf(
        PeriodComparisonPreset.SINCE_START,
        PeriodComparisonPreset.MONTH_TO_MONTH,
    )
    McCard(modifier = Modifier.testTag("compare-periods-card")) {
        if (largeText) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PeriodSlotCard(
                    slot = "A",
                    month = monthA,
                    status = comparison?.let { PeriodComparisonFormat.periodStatus(it.a) }.orEmpty(),
                    accent = highlightA,
                    onClick = onEditA,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("compare-period-a"),
                )
                PeriodSlotCard(
                    slot = "B",
                    month = monthB,
                    status = comparison?.let { PeriodComparisonFormat.periodStatus(it.b) }.orEmpty(),
                    accent = highlightB,
                    onClick = onEditB,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("compare-period-b"),
                )
            }
        } else {
            Row(
                modifier = Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PeriodSlotCard(
                    slot = "A",
                    month = monthA,
                    status = comparison?.let { PeriodComparisonFormat.periodStatus(it.a) }.orEmpty(),
                    accent = highlightA,
                    onClick = onEditA,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("compare-period-a"),
                )
                PeriodSlotCard(
                    slot = "B",
                    month = monthB,
                    status = comparison?.let { PeriodComparisonFormat.periodStatus(it.b) }.orEmpty(),
                    accent = highlightB,
                    onClick = onEditB,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("compare-period-b"),
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        McSegmentedControl(
            options = presetOptions,
            selected = state.preset,
            onSelect = { preset -> if (preset != null) onSelectPreset(preset) },
            label = { preset ->
                when (preset) {
                    PeriodComparisonPreset.SINCE_START -> "1º mês × atual"
                    PeriodComparisonPreset.MONTH_TO_MONTH -> "Mês a mês"
                    null -> ""
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = { preset ->
                preset != PeriodComparisonPreset.MONTH_TO_MONTH || state.availableMonths.size > 2
            },
            optionModifier = { preset ->
                Modifier.testTag(
                    if (preset == PeriodComparisonPreset.MONTH_TO_MONTH) {
                        "compare-preset-month"
                    } else {
                        "compare-preset-start"
                    },
                )
            },
            role = Role.RadioButton,
        )
        if (state.availableMonths.size <= 1) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Só há um mês de corridas registrado; compare quando houver outro.",
                style = McTextStyles.caption,
                color = colors.textTertiary,
            )
        }
    }
}

@Composable
private fun PartialNoteCard(note: String, modifier: Modifier = Modifier) {
    val colors = McTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(McShapes.small)
            .background(colors.surfaceInset)
            .padding(10.dp)
            .testTag("compare-partial-note"),
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(15.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = note,
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun PeriodSlotCard(
    slot: String,
    month: YearMonth,
    status: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 72.dp),
        shape = McShapes.medium,
        color = colors.surfaceInset,
        contentColor = colors.textPrimary,
        border = BorderStroke(1.dp, colors.borderSubtle),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 14.dp, height = 3.dp)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(accent),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "PERÍODO $slot",
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = colors.textTertiary,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = PeriodComparisonFormat.monthName(month),
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            val details = if (status.isBlank()) month.year.toString() else "${month.year} · $status"
            Text(
                text = details,
                style = McTextStyles.caption,
                color = colors.textSecondary,
            )
        }
    }
}

private const val SLOT_A = "A"
private const val SLOT_B = "B"
