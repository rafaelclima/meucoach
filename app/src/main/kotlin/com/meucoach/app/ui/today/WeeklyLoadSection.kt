package com.meucoach.app.ui.today

// Seção de carga semanal da tela Hoje, extraída do TodayScreen.kt (T-17 fatia 2).
// Mesmo pacote e mesma API interna; nenhuma mudança de comportamento.

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingFlat
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meucoach.app.R
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.ui.common.ProfileAvatar
import com.meucoach.app.ui.common.readinessLabel
import com.meucoach.app.ui.firstrun.FirstRunTipCard
import com.meucoach.app.ui.replan.ReplanChangesSheet
import com.meucoach.app.ui.replan.ReplanMessageCard
import com.meucoach.app.ui.replan.ReplanRequestSheet
import com.meucoach.app.ui.replan.ReplanSuggestionCard
import com.meucoach.app.ui.replan.ReplanUiState
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McCompactPill
import com.meucoach.core.designsystem.component.McConfidenceBadge
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McGauge
import com.meucoach.core.designsystem.component.McPill
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.component.McSignalDot
import com.meucoach.core.designsystem.component.McStat
import com.meucoach.core.designsystem.component.McStatusLabel
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McColors
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.load.LoadDataState
import com.meucoach.core.domain.load.LoadMetric
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.SessionSwapper
import com.meucoach.core.domain.prescription.SwapResult
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.SessionDayPreferences
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlin.math.round

private val LoadDeltaTextStyle = McTextStyles.caption.copy(fontFeatureSettings = "tnum")

/** Bar values use tabular figures so day columns align numerically. */
private val LoadChartValueStyle = McTextStyles.caption.copy(fontFeatureSettings = "tnum")

@Composable
internal fun WeeklyLoadCard(state: TodayUiState, onTrendsClick: () -> Unit) {
    val colors = McTheme.colors
    val hasLoad = state.load.ctl != null
    val hasDistance = (state.load.weeklyLoadKm ?: 0.0) > 0.0
    McCard(modifier = Modifier.testTag("today-load-card")) {
        Text(text = "CARGA DA SEMANA", style = McTextStyles.overline, color = colors.textTertiary)
        if (state.load.loadMetric == LoadMetric.SRPE) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Hoje: carga estimada pelo esforço que você sentiu.",
                style = McTextStyles.caption,
                color = colors.textSecondary,
                modifier = Modifier.testTag("load-subjective-note"),
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        if (!hasLoad && !hasDistance) {
            val stale = state.load.loadDataState == LoadDataState.STALE
            Text(
                text = when (state.load.loadDataState) {
                    LoadDataState.STALE -> "Dados de carga desatualizados"
                    LoadDataState.INSUFFICIENT -> "Dados de carga insuficientes"
                    else -> "Nenhuma corrida nesta semana"
                },
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (stale) {
                    "Importe atividades recentes para atualizar a carga. " +
                        "Sem isso, o app não libera treino forte."
                } else {
                    "Importe uma corrida com FC ou ritmo para ver carga e recuperação. " +
                        "São necessários pelo menos 8 dias com carga em 28."
                },
                style = McTextStyles.caption,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                McTextButton(
                    text = "Ver tendências",
                    onClick = onTrendsClick,
                    trailingArrow = true,
                    contentColor = colors.textSecondary,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("today-trends-empty"),
                )
            }
            return@McCard
        }
        if (hasDistance || state.load.acwr != null) {
            WeeklyLoadHeader(
                weeklyLoadKm = state.load.weeklyLoadKm,
                acwr = state.load.acwr,
                acwrReliable = state.load.acwrReliable,
            )
        }
        if (state.load.days.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            WeeklyLoadChart(days = state.load.days)
        }
        if (hasLoad) {
            Spacer(modifier = Modifier.height(12.dp))
            McDivider()
            Spacer(modifier = Modifier.height(12.dp))
            // UX-HOJE-12: três colunas equilibradas com divisores; unidade explícita em linha
            // própria ("carga") para não espremer valor e unidade lado a lado em 200%; hints
            // curtos com espaço inquebrável entre número e "d", de modo que a unidade nunca
            // quebre de linha. Rótulos e hints têm maxLines definido.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .testTag("load-metrics"),
            ) {
                McStat(
                    label = "Base",
                    value = state.load.ctl?.toString() ?: NO_VALUE,
                    unitBelowValue = "carga",
                    hint = "média 42\u00A0d",
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    labelMaxLines = 2,
                    hintMaxLines = 2,
                )
                VerticalDivider(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(vertical = 4.dp)
                        .testTag("load-metrics-divider"),
                    color = colors.borderSubtle,
                )
                McStat(
                    label = "Fadiga",
                    value = state.load.atl?.toString() ?: NO_VALUE,
                    unitBelowValue = "carga",
                    hint = "média 7\u00A0d",
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    labelMaxLines = 2,
                    hintMaxLines = 2,
                )
                VerticalDivider(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(vertical = 4.dp)
                        .testTag("load-metrics-divider"),
                    color = colors.borderSubtle,
                )
                McStat(
                    label = "Balanço",
                    value = state.load.tsb?.toString() ?: NO_VALUE,
                    unitBelowValue = "carga",
                    hint = "base − fadiga",
                    modifier = Modifier.weight(1f),
                    // UX-HOJE-13: warning só para atenção (balanço negativo = descanso, não força).
                    valueColor = loadBalanceColor(state.load.tsb, normal = colors.textPrimary, alert = colors.warning),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    labelMaxLines = 2,
                    hintMaxLines = 2,
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            McTextButton(
                text = "Ver tendências",
                onClick = onTrendsClick,
                trailingArrow = true,
                contentColor = colors.textSecondary,
                modifier = Modifier.heightIn(min = 48.dp).testTag("today-trends-link"),
            )
        }
    }
}

@Composable
private fun WeeklyLoadHeader(weeklyLoadKm: Double?, acwr: Double?, acwrReliable: Boolean) {
    val colors = McTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("today-load-header"),
    ) {
        weeklyLoadKm?.let { weeklyKm ->
            Row {
                Text(
                    text = formatDecimal(weeklyKm),
                    style = McTextStyles.metric,
                    color = colors.textPrimary,
                    modifier = Modifier
                        .alignByBaseline()
                        .testTag("today-load-value"),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "km",
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                    modifier = Modifier
                        .alignByBaseline()
                        .testTag("today-load-unit"),
                )
            }
        }
        acwr?.let { ratio ->
            Spacer(modifier = Modifier.height(8.dp))
            if (acwrReliable) {
                val delta = loadDeltaCopy(ratio)
                McCompactPill(
                    text = delta.label,
                    contentDescription = delta.description,
                    leadingIcon = when (delta.direction) {
                        LoadDeltaDirection.UP -> Icons.AutoMirrored.Outlined.TrendingUp
                        LoadDeltaDirection.DOWN -> Icons.AutoMirrored.Outlined.TrendingDown
                        LoadDeltaDirection.FLAT -> Icons.AutoMirrored.Outlined.TrendingFlat
                    },
                    textStyle = LoadDeltaTextStyle,
                    modifier = Modifier.testTag("today-load-delta"),
                )
            } else {
                // ADR 0046 §2.4: an unreliable ratio is "em calibração",
                // never a "carga subiu rápido" verdict.
                McCompactPill(
                    text = "Carga em calibração",
                    contentDescription = "Carga em calibração: histórico de 28 dias ainda insuficiente.",
                    textStyle = LoadDeltaTextStyle,
                    modifier = Modifier.testTag("today-load-delta"),
                )
            }
        }
    }
}

internal enum class LoadDeltaDirection {
    UP,
    DOWN,
    FLAT,
}

internal data class LoadDeltaCopy(val label: String, val description: String, val direction: LoadDeltaDirection)

/**
 * D4 option C: the load delta is data, not a verdict. The ratio and direction
 * are always neutral; success/warning colours never say that an increase is good.
 * The full comparison lives in the accessible description.
 */
internal fun loadDeltaCopy(acwr: Double): LoadDeltaCopy {
    val rounded = round(acwr * 100) / 100
    val direction = when {
        rounded > 1.0 -> LoadDeltaDirection.UP
        rounded < 1.0 -> LoadDeltaDirection.DOWN
        else -> LoadDeltaDirection.FLAT
    }
    val ratio = formatTwoDecimals(rounded)
    return LoadDeltaCopy(
        label = "$ratio× vs. 4 sem",
        description = when (direction) {
            LoadDeltaDirection.UP ->
                "Carga dos últimos 7 dias: $ratio vezes a média das 4 semanas anteriores."

            LoadDeltaDirection.DOWN ->
                "Carga dos últimos 7 dias: $ratio vez a média das 4 semanas anteriores."

            LoadDeltaDirection.FLAT ->
                "Carga dos últimos 7 dias: igual à média das 4 semanas anteriores."
        },
        direction = direction,
    )
}

/**
 * Weekly-load chart (UX-HOJE-04). It answers one question: how the load is
 * distributed across the week. Direct km labels carry the unit, a day without
 * load keeps its reserved slot instead of a tick-like bar, and "Hoje" is a
 * label marker separate from the data, never a coloured dash.
 */
@Composable
private fun WeeklyLoadChart(days: List<DayLoadUi>) {
    val colors = McTheme.colors
    val maxLoad = days.maxOf { it.loadKm }.coerceAtLeast(1.0)
    val hasAnyLoad = days.any { it.loadKm > 0.0 }
    // Labels must fit the ~35 dp slot of a 360 dp screen at any font scale, so
    // their visual size grows with fontScale only up to ~15 sp ("Hoje", the
    // widest label, needs ~2.2 em). The full values stay in the chart
    // description for TalkBack.
    val fontScale = LocalDensity.current.fontScale
    val valueFontSize = minOf(12f, 15f / fontScale)
    val valueStyle = LoadChartValueStyle.copy(
        fontSize = valueFontSize.sp,
        lineHeight = (valueFontSize * 16f / 12f).sp,
    )
    val dayLabelFontSize = minOf(11f, 14f / fontScale)
    val dayLabelStyle = MaterialTheme.typography.labelSmall.copy(
        fontSize = dayLabelFontSize.sp,
        lineHeight = (dayLabelFontSize * 14f / 11f).sp,
    )
    // The value label sits inside the chart area, so the tallest bar shrinks at
    // large font scales instead of clipping against the card.
    val labelLineHeight = with(LocalDensity.current) { valueStyle.lineHeight.toDp() }
    val barMaxHeight = (ChartHeight - labelLineHeight - 6.dp).coerceAtMost(64.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("today-load-chart")
            .semantics(mergeDescendants = true) {
                contentDescription = loadChartDescription(days)
            },
    ) {
        Text(
            text = "Carga por dia da semana, em km.",
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Box(modifier = Modifier.fillMaxWidth().height(ChartHeight)) {
            if (hasAnyLoad) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    days.forEach { day ->
                        LoadDayBars(
                            day = day,
                            maxLoad = maxLoad,
                            barMaxHeight = barMaxHeight,
                            isMax = day.loadKm == maxLoad,
                            valueStyle = valueStyle,
                        )
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Sem corridas nesta semana.",
                        style = McTextStyles.caption,
                        color = colors.textTertiary,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.borderSubtle),
        )
        Spacer(modifier = Modifier.height(4.dp))
        val dayLabelLineHeight = with(LocalDensity.current) { dayLabelStyle.lineHeight.toDp() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(dayLabelLineHeight),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            days.forEach { day ->
                Text(
                    text = if (day.isToday) "Hoje" else day.label,
                    style = dayLabelStyle,
                    color = if (day.isToday) colors.textPrimary else colors.textTertiary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f)
                        .then(if (day.isToday) Modifier.testTag("today-load-today-label") else Modifier),
                )
            }
        }
    }
}

@Composable
private fun RowScope.LoadDayBars(
    day: DayLoadUi,
    maxLoad: Double,
    barMaxHeight: Dp,
    isMax: Boolean,
    valueStyle: TextStyle,
) {
    val colors = McTheme.colors
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        if (day.loadKm > 0.0) {
            val barHeight = barMaxHeight * (day.loadKm / maxLoad).toFloat()
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = formatDecimal(day.loadKm),
                    style = valueStyle,
                    color = if (isMax) colors.textPrimary else colors.textSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .width(16.dp)
                        .height(barHeight)
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                        .background(if (day.isToday) colors.accent else colors.borderStrong)
                        .testTag("today-load-bar"),
                )
            }
        }
    }
}

internal fun loadChartDescription(days: List<DayLoadUi>): String {
    if (days.isEmpty()) return "Carga por dia da semana, em km."
    val perDay = days.joinToString(separator = ". ") { day ->
        val name = if (day.isToday) "hoje (${day.label})" else day.label
        if (day.loadKm > 0.0) "$name: ${formatDecimal(day.loadKm)} km" else "$name: sem corrida"
    }
    return "Carga por dia da semana, em km. $perDay."
}

private val ChartHeight = 88.dp

private fun formatDecimal(value: Double): String = String.format(Locale.forLanguageTag("pt-BR"), "%.1f", value)

private fun formatTwoDecimals(value: Double): String = String.format(Locale.forLanguageTag("pt-BR"), "%.2f", value)

private const val NO_VALUE = "—"
