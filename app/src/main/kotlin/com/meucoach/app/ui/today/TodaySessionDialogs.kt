package com.meucoach.app.ui.today

// Diálogos de sessão da tela Hoje (trocar/repor/concluir), extraídos do TodayScreen.kt (T-17 fatia 3).
// Mesmo pacote e mesma API interna; nenhuma mudança de comportamento.

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meucoach.app.R
import com.meucoach.app.application.ActivitySuggestionUi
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

@Composable
internal fun SwapSessionDialog(
    plan: WeeklyPlan?,
    today: LocalDate,
    raceDates: Set<LocalDate> = emptySet(),
    onDismiss: () -> Unit,
    onSwap: (LocalDate, LocalDate) -> Unit,
) {
    val colors = McTheme.colors
    val week = plan
    val todaySession = week?.sessions?.firstOrNull {
        it.date == today && it.status == SessionStatus.PLANNED
    }
    val candidates = week?.sessions.orEmpty().filter {
        it.date.isAfter(today) &&
            it.status == SessionStatus.PLANNED &&
            it.type != WorkoutType.REST &&
            it.date !in raceDates
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Trocar treino") },
        text = {
            Column(modifier = Modifier.selectableGroup()) {
                if (week == null || todaySession == null) {
                    Text(text = "Hoje não há uma sessão planejada para trocar.")
                } else if (candidates.isEmpty()) {
                    Text(text = "Não há outra sessão planejada nesta semana.")
                } else {
                    Text(
                        text = "Escolha o dia que receberá a sessão de hoje. " +
                            "A sessão do outro dia vem para hoje.",
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    candidates.forEach { candidate ->
                        val result = remember(week, today, candidate.date, raceDates) {
                            SessionSwapper.swap(week, today, candidate.date, today, raceDates)
                        }
                        val enabled = result is SwapResult.Applied
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = false,
                                    enabled = enabled,
                                    onClick = { onSwap(today, candidate.date) },
                                    role = Role.RadioButton,
                                )
                                .testTag("swap-candidate-${candidate.date}")
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = formatPlanDay(candidate.date),
                                    style = McTextStyles.caption,
                                    color = colors.textTertiary,
                                )
                                Text(
                                    text = candidate.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = candidate.durationMin?.let { "$it min" } ?: "—",
                                    style = PlanDurationTextStyle,
                                    color = colors.textSecondary,
                                )
                            }
                            Text(
                                text = if (enabled) "Trocar" else "Indisponível",
                                style = McTextStyles.caption,
                                color = if (enabled) colors.accentText else colors.textTertiary,
                            )
                        }
                        if (result is SwapResult.Rejected) {
                            Text(
                                text = result.reason,
                                style = McTextStyles.caption,
                                color = colors.warning,
                            )
                        }
                        McDivider(modifier = Modifier.padding(vertical = 4.dp))
                    }
                }
            }
        },
        confirmButton = {
            McTextButton(
                text = "Fechar",
                onClick = onDismiss,
                trailingArrow = false,
                contentColor = colors.textSecondary,
                modifier = Modifier.heightIn(min = 48.dp).testTag("swap-close"),
            )
        },
    )
}

@Composable
internal fun ReplaceSessionDialog(
    suggestions: List<ActivitySuggestionUi>,
    onDismiss: () -> Unit,
    onReplace: (String) -> Unit,
) {
    val colors = McTheme.colors
    var selectedActivityId by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("replace-dialog"),
        title = { Text(text = "Corrigir registro") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).selectableGroup(),
            ) {
                Text(
                    text = "Escolha a corrida que deve substituir o registro manual. A duração e o " +
                        "RPE informados à mão serão descartados.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(12.dp))
                suggestions.forEach { suggestion ->
                    val selected = selectedActivityId == suggestion.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("replace-suggestion-${suggestion.id}")
                            .clip(RoundedCornerShape(8.dp))
                            .border(
                                width = if (selected) 1.dp else 0.dp,
                                color = if (selected) colors.accentText else Color.Transparent,
                                shape = RoundedCornerShape(8.dp),
                            )
                            .selectable(
                                selected = selected,
                                onClick = { selectedActivityId = suggestion.id },
                                role = Role.RadioButton,
                            )
                            .semantics {
                                if (selected) {
                                    stateDescription = "Selecionada"
                                }
                            }
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = suggestion.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = "${suggestion.subtitle} · ${suggestion.duration} · " +
                                    suggestion.distance,
                                style = McTextStyles.caption,
                                color = colors.textSecondary,
                            )
                        }
                        Text(
                            text = if (selected) "Selecionada" else "Selecionar",
                            style = McTextStyles.caption,
                            color = if (selected) colors.accentText else colors.textTertiary,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                McTextButton(
                    text = "Usar esta corrida",
                    onClick = { selectedActivityId?.let(onReplace) },
                    trailingArrow = false,
                    enabled = selectedActivityId != null,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("replace-activity"),
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            McTextButton(
                text = "Cancelar",
                onClick = onDismiss,
                trailingArrow = false,
                contentColor = colors.textSecondary,
                modifier = Modifier.heightIn(min = 48.dp).testTag("replace-cancel"),
            )
        },
    )
}

@Composable
internal fun CompleteSessionDialog(
    date: LocalDate,
    suggestions: List<ActivitySuggestionUi>,
    prescribedDurationMin: Int?,
    onDismiss: () -> Unit,
    onLinkActivity: (String, Int?) -> Unit,
    onManual: (Int, Int, com.meucoach.core.model.ActivityModality) -> Unit,
    initialModality: com.meucoach.core.model.ActivityModality =
        com.meucoach.core.model.ActivityModality.UNKNOWN,
) {
    val colors = McTheme.colors
    var selectedActivityId by remember { mutableStateOf<String?>(null) }
    var durationInput by remember {
        mutableStateOf(prescribedDurationMin?.toString().orEmpty())
    }
    var rpe by remember { mutableStateOf<Int?>(null) }
    var manualModality by remember { mutableStateOf(initialModality) }
    var linkedRpe by remember { mutableStateOf<Int?>(null) }
    val duration = durationInput.toIntOrNull()
    val manualValid = duration != null && duration > 0 && rpe != null

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("completion-dialog"),
        title = { Text(text = "Concluir treino") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = "Concluir exige evidência. Vincule a corrida importada ou registre " +
                        "sem registro.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "CORRIDA IMPORTADA · ${formatPlanDay(date)}",
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (suggestions.isEmpty()) {
                    Text(
                        text = "Nenhuma corrida compatível com este treino foi encontrada hoje. " +
                            "Importe a corrida ou use o registro manual abaixo.",
                        style = McTextStyles.caption,
                        color = colors.textSecondary,
                    )
                } else {
                    Column(modifier = Modifier.selectableGroup()) {
                        suggestions.forEach { suggestion ->
                            val selected = selectedActivityId == suggestion.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("suggestion-${suggestion.id}")
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(
                                        width = if (selected) 1.dp else 0.dp,
                                        color = if (selected) colors.accentText else Color.Transparent,
                                        shape = RoundedCornerShape(8.dp),
                                    )
                                    .selectable(
                                        selected = selected,
                                        onClick = { selectedActivityId = suggestion.id },
                                        role = Role.RadioButton,
                                    )
                                    .semantics {
                                        if (selected) {
                                            stateDescription = "Selecionada"
                                        }
                                    }
                                    .padding(vertical = 8.dp, horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = suggestion.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.textPrimary,
                                    )
                                    Text(
                                        text = "${suggestion.subtitle} · ${suggestion.duration} · " +
                                            suggestion.distance,
                                        style = McTextStyles.caption,
                                        color = colors.textSecondary,
                                    )
                                }
                                Text(
                                    text = if (selected) "Selecionada" else "Selecionar",
                                    style = McTextStyles.caption,
                                    color = if (selected) colors.accentText else colors.textTertiary,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    if (selectedActivityId != null) {
                        Text(
                            text = "Como foi o esforço? (opcional)",
                            style = McTextStyles.caption,
                            color = colors.textSecondary,
                        )
                        Text(
                            text = "Se a corrida não tiver FC ou ritmo, seu relato vira a carga do dia. " +
                                "Se não souber, deixe em branco.",
                            style = McTextStyles.caption,
                            color = colors.textTertiary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        RpeChips(
                            selected = linkedRpe,
                            onSelect = { value -> linkedRpe = if (value == linkedRpe) null else value },
                            tagPrefix = "linked-rpe",
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    McTextButton(
                        text = "Vincular corrida",
                        onClick = { selectedActivityId?.let { onLinkActivity(it, linkedRpe) } },
                        trailingArrow = false,
                        enabled = selectedActivityId != null,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("link-activity"),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                McDivider()
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "FIZ SEM REGISTRO",
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                androidx.compose.material3.OutlinedTextField(
                    value = durationInput,
                    onValueChange = { value -> durationInput = value.filter(Char::isDigit) },
                    label = { Text(text = "Duração (min)") },
                    singleLine = true,
                    modifier = Modifier.testTag("manual-duration"),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Esforço percebido (RPE)",
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                RpeChips(
                    selected = rpe,
                    onSelect = { value -> rpe = if (value == rpe) null else value },
                    tagPrefix = "rpe",
                )
                Text(
                    text = "Onde foi este treino?",
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                com.meucoach.app.ui.common.ModalitySelector(
                    selected = manualModality,
                    onSelect = { manualModality = it },
                    modifier = Modifier.fillMaxWidth(),
                    tagPrefix = "manual-modality",
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Treino manual entra como esforço percebido (fadiga estimada), " +
                        "sem distância, ritmo ou zonas.",
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                McTextButton(
                    text = "Salvar sem registro",
                    onClick = {
                        if (manualValid) {
                            onManual(requireNotNull(duration), requireNotNull(rpe), manualModality)
                        }
                    },
                    trailingArrow = false,
                    enabled = manualValid,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("manual-save"),
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            McTextButton(
                text = "Cancelar",
                onClick = onDismiss,
                trailingArrow = false,
                contentColor = colors.textSecondary,
                modifier = Modifier.heightIn(min = 48.dp).testTag("completion-cancel"),
            )
        },
    )
}

@Composable
internal fun CorrectNoPlanManualDialog(
    initialDurationMin: Int?,
    initialRpe: Int?,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit,
) {
    val colors = McTheme.colors
    var durationInput by remember { mutableStateOf(initialDurationMin?.toString().orEmpty()) }
    var rpe by remember { mutableStateOf(initialRpe) }
    val duration = durationInput.toIntOrNull()
    val valid = duration != null && duration > 0 && rpe != null

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("correct-noplan-dialog"),
        title = { Text(text = "Corrigir registro") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = "Ajuste a duração e o esforço do registro manual de hoje. " +
                        "Ele continua sem distância, ritmo ou zonas.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(14.dp))
                androidx.compose.material3.OutlinedTextField(
                    value = durationInput,
                    onValueChange = { value -> durationInput = value.filter(Char::isDigit) },
                    label = { Text(text = "Duração (min)") },
                    singleLine = true,
                    modifier = Modifier.testTag("correct-noplan-duration"),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Esforço percebido (RPE)",
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                RpeChips(
                    selected = rpe,
                    onSelect = { value -> rpe = if (value == rpe) null else value },
                    tagPrefix = "correct-noplan-rpe",
                )
                Spacer(modifier = Modifier.height(6.dp))
                McTextButton(
                    text = "Salvar correção",
                    onClick = {
                        if (valid) {
                            onConfirm(requireNotNull(duration), requireNotNull(rpe))
                        }
                    },
                    trailingArrow = false,
                    enabled = valid,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("correct-noplan-save"),
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            McTextButton(
                text = "Cancelar",
                onClick = onDismiss,
                trailingArrow = false,
                contentColor = colors.textSecondary,
                modifier = Modifier.heightIn(min = 48.dp).testTag("correct-noplan-cancel"),
            )
        },
    )
}

@Composable
internal fun RpeChips(selected: Int?, onSelect: (Int) -> Unit, tagPrefix: String) {
    val colors = McTheme.colors
    Column(modifier = Modifier.selectableGroup()) {
        (1..10).chunked(5).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { value ->
                    val isSelected = selected == value
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("$tagPrefix-$value")
                            .semantics {
                                contentDescription = "Esforço $value de 10, ${rpeAnchor(value)}"
                            }
                            .clip(CircleShape)
                            .background(if (isSelected) colors.accent else colors.surfaceInset)
                            .selectable(
                                selected = isSelected,
                                onClick = { onSelect(value) },
                                role = Role.RadioButton,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = value.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) colors.onAccent else colors.textSecondary,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
        Text(
            text = selected?.let { "$it/10 · ${rpeAnchor(it)}" }
                ?: "Âncoras: 3–4 conversa completa · 7–8 forte · 9–10 máximo",
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
    }
}

private fun rpeAnchor(value: Int): String = when (value) {
    1, 2 -> "muito leve"
    3, 4 -> "leve, conversa completa"
    5, 6 -> "moderado"
    7, 8 -> "forte"
    else -> "máximo"
}

@Composable
internal fun WorkoutSessionDialog(
    workout: WorkoutUi,
    hasPlannedSession: Boolean,
    onDismiss: () -> Unit,
    onFinish: () -> Unit,
) {
    val colors = McTheme.colors
    var running by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableIntStateOf(0) }
    LaunchedEffect(running) {
        while (running) {
            delay(1_000)
            elapsedSec += 1
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = workout.title) },
        text = {
            Column {
                Text(
                    text = if (hasPlannedSession) "Prévia da sessão" else "Sem sessão planejada hoje",
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = workout.rationale,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                if (hasPlannedSession) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "O cronômetro é uma prévia e não fica salvo. " +
                            "Para concluir, vincule a corrida ou registre sem registro.",
                        style = McTextStyles.caption,
                        color = colors.textTertiary,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "${workout.duration} min · ${workout.pace} /km · ${workout.heartRate} bpm",
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = colors.textPrimary,
                )
                if (hasPlannedSession) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = formatElapsed(elapsedSec),
                        style = McTextStyles.metric,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "Tempo decorrido",
                        style = McTextStyles.caption,
                        color = colors.textTertiary,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    McSecondaryButton(
                        text = if (running) "Pausar" else "Começar",
                        onClick = { running = !running },
                    )
                } else {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Ajuste a disponibilidade no perfil ou faça o treino livre.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                }
            }
        },
        confirmButton = {
            if (hasPlannedSession) {
                McTextButton(
                    text = "Encerrar treino",
                    onClick = onFinish,
                    trailingArrow = false,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("workout-finish"),
                )
            } else {
                McTextButton(
                    text = "Fechar",
                    onClick = onDismiss,
                    trailingArrow = false,
                    contentColor = colors.textSecondary,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("workout-close"),
                )
            }
        },
        dismissButton = if (hasPlannedSession) {
            {
                McTextButton(
                    text = "Fechar",
                    onClick = onDismiss,
                    trailingArrow = false,
                    contentColor = colors.textSecondary,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("workout-close-dismiss"),
                )
            }
        } else {
            null
        },
    )
}

private fun formatElapsed(seconds: Int): String {
    val hours = seconds / 3_600
    val minutes = (seconds % 3_600) / 60
    val remaining = seconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, remaining)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, remaining)
    }
}
