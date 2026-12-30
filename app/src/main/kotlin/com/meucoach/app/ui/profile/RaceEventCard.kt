package com.meucoach.app.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.meucoach.app.ui.common.DateMask
import com.meucoach.app.ui.common.DateVisualTransformation
import com.meucoach.app.ui.common.RaceDistanceInputResult
import com.meucoach.app.ui.common.RacePredictionBlock
import com.meucoach.app.ui.common.RaceTargetProjectionBlock
import com.meucoach.app.ui.common.TargetTimeField
import com.meucoach.app.ui.common.TargetTimeUnit
import com.meucoach.app.ui.common.convert
import com.meucoach.app.ui.common.datePickerUtcMillisToLocalDate
import com.meucoach.app.ui.common.parseRaceDistanceInput
import com.meucoach.app.ui.common.raceDateLabel
import com.meucoach.app.ui.common.raceDistanceInputText
import com.meucoach.app.ui.common.raceDistanceLabel
import com.meucoach.app.ui.common.raceStatusLabel
import com.meucoach.app.ui.common.raceTargetTimeLabel
import com.meucoach.app.ui.common.sanitizeRaceDistanceInput
import com.meucoach.app.ui.common.targetTimeParts
import com.meucoach.app.ui.common.targetTimeUnitFor
import com.meucoach.app.ui.common.toDatePickerUtcMillis
import com.meucoach.app.ui.common.totalSeconds
import com.meucoach.app.ui.today.CycleSummaryRow
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McChoiceChip
import com.meucoach.core.designsystem.component.McDangerButton
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McPill
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.component.McStatusLabel
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McShapes
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.race.RacePredictionResult
import com.meucoach.core.domain.race.RaceTargetProjection
import com.meucoach.core.model.RaceCompletionSource
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.RaceEvent
import com.meucoach.core.model.RaceStatus
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val RECOVERY_UNTIL_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM")
private const val SELECTED_ROW_BORDER_ALPHA = 0.45f

/**
 * The explicit race surface of the profile (ADR 0030).
 *
 * `targetTimeSec` is shown as a declared goal and, when present, as an
 * arithmetic reference (pace, band and projected splits, ADR 0032). It is never
 * a prescribed pace or a training target.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RaceEventCard(
    events: List<RaceEvent>,
    activities: List<RaceActivityOption>,
    projection: RaceTargetProjection?,
    prediction: RacePredictionResult?,
    message: String?,
    recovery: RaceRecoveryUi? = null,
    today: LocalDate? = null,
    hasLegacyRaceGoal: Boolean = false,
    isApplying: Boolean = false,
    raceSuccessTick: Long = 0L,
    cycleOverview: com.meucoach.core.domain.cycle.CycleOverview? = null,
    cycleOverviewError: Boolean = false,
    onCycleClick: () -> Unit = {},
    onSave: (RaceDistance, LocalDate, Int?) -> Unit,
    onComplete: (String?) -> Unit,
    onCancel: () -> Unit,
    onNoShow: () -> Unit,
    onUndoAutoCompletion: (String) -> Unit,
    onConsumeMessage: () -> Unit,
) {
    val colors = McTheme.colors
    val planned = events.firstOrNull { it.status == RaceStatus.PLANNED }
    val history = events.filter { it.status != RaceStatus.PLANNED }.sortedByDescending { it.targetDate }
    var formOpen by remember { mutableStateOf(false) }
    var completeOpen by remember { mutableStateOf(false) }
    var cancelOpen by remember { mutableStateOf(false) }
    var noShowOpen by remember { mutableStateOf(false) }

    McCard(variant = McCardVariant.INSET, modifier = Modifier.testTag("race-card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = "PROVA", style = McTextStyles.overline, color = colors.textTertiary)
            planned?.let {
                McPill(
                    text = raceStatusLabel(it.status),
                    containerColor = colors.accentSoft,
                    contentColor = colors.textPrimary,
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (planned == null) {
            val noRaceCopy = if (hasLegacyRaceGoal) {
                "Nenhuma prova planejada ainda. A meta do perfil não vale como prova para o plano — " +
                    "adicione a prova abaixo para o app ajustar volume e dia."
            } else {
                "Nenhuma prova planejada. Ao adicionar, o app reduz o volume nas semanas " +
                    "anteriores e não cria treino no dia da prova."
            }
            Text(
                text = noRaceCopy,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(12.dp))
            McSecondaryButton(
                text = "Adicionar prova",
                onClick = { formOpen = true },
                enabled = !isApplying,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("race-add"),
            )
        } else {
            Text(
                text = raceDistanceLabel(planned.distance),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            SummaryRow("Data", raceDateLabel(planned.targetDate))
            raceTargetTimeLabel(planned.targetTimeSec)?.let { target ->
                SummaryRow("Tempo alvo", target)
            }
            cycleOverview
                ?.takeIf { overview -> overview.race != null }
                ?.let { overview ->
                    Spacer(modifier = Modifier.height(8.dp))
                    CycleSummaryRow(overview = overview, onClick = onCycleClick)
                }
            if (cycleOverviewError && cycleOverview?.race == null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Não foi possível calcular o caminho da prova agora. " +
                        "O card da prova segue valendo.",
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                    modifier = Modifier
                        .clickable { onCycleClick() }
                        .testTag("cycle-error"),
                )
            }
            if (projection != null) {
                Spacer(modifier = Modifier.height(12.dp))
                RaceTargetProjectionBlock(projection = projection)
            }
            prediction?.let {
                Spacer(modifier = Modifier.height(12.dp))
                RacePredictionBlock(result = it, goalSec = planned.targetTimeSec)
            }
            Spacer(modifier = Modifier.height(12.dp))
            McPrimaryButton(
                text = "Concluir prova",
                onClick = { completeOpen = true },
                enabled = !isApplying,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("race-profile-complete"),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                McSecondaryButton(
                    text = "Editar",
                    onClick = { formOpen = true },
                    enabled = !isApplying,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("race-edit"),
                )
                McSecondaryButton(
                    text = "Não compareceu",
                    onClick = { noShowOpen = true },
                    enabled = !isApplying,
                    horizontalPadding = 10.dp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("race-profile-no-show"),
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                McTextButton(
                    text = "Cancelar prova",
                    onClick = { cancelOpen = true },
                    trailingArrow = false,
                    contentColor = colors.textSecondary,
                    enabled = !isApplying,
                    modifier = Modifier.testTag("race-profile-cancel"),
                )
            }
        }
        if (history.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            McDivider()
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = "HISTÓRICO", style = McTextStyles.overline, color = colors.textTertiary)
            history.forEach { event ->
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${raceDistanceLabel(event.distance)} · ${raceDateLabel(event.targetDate)}",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                        )
                        raceTargetTimeLabel(event.targetTimeSec)?.let { target ->
                            Text(
                                text = "Tempo alvo: $target",
                                style = McTextStyles.caption,
                                color = colors.textTertiary,
                            )
                        }
                        if (event.status == RaceStatus.COMPLETED &&
                            event.completionSource == RaceCompletionSource.AUTO_IMPORT
                        ) {
                            Text(
                                text = "Concluída pela corrida importada.",
                                style = McTextStyles.caption,
                                color = colors.textSecondary,
                            )
                            McTextButton(
                                text = "Não era a prova",
                                onClick = { onUndoAutoCompletion(event.id) },
                                trailingArrow = false,
                                enabled = !isApplying,
                                modifier = Modifier.testTag("race-undo-auto-${event.id}"),
                            )
                        }
                        if (event.status == RaceStatus.COMPLETED && recovery?.eventId == event.id) {
                            Text(
                                text = "Recuperação até ${RECOVERY_UNTIL_DATE.format(recovery.until)}",
                                style = McTextStyles.caption,
                                color = colors.textSecondary,
                                modifier = Modifier.testTag("race-recovery-${event.id}"),
                            )
                        }
                    }
                    McStatusLabel(
                        text = raceStatusLabel(event.status),
                        color = colors.textSecondary,
                    )
                }
            }
        }
        message?.let { text ->
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = text,
                style = McTextStyles.caption,
                color = colors.textSecondary,
                modifier = Modifier.testTag("race-message"),
            )
            McTextButton(
                text = "Entendi",
                onClick = onConsumeMessage,
                trailingArrow = false,
                contentColor = colors.textSecondary,
            )
        }
    }

    if (formOpen) {
        RaceEventFormDialog(
            initial = planned,
            today = today,
            isApplying = isApplying,
            raceSuccessTick = raceSuccessTick,
            message = message,
            onConsumeMessage = onConsumeMessage,
            onDismiss = { formOpen = false },
            onSave = onSave,
        )
    }
    if (completeOpen) {
        CompleteRaceProfileDialog(
            activities = activities,
            isApplying = isApplying,
            raceSuccessTick = raceSuccessTick,
            message = message,
            onConsumeMessage = onConsumeMessage,
            onDismiss = { completeOpen = false },
            onConfirm = onComplete,
        )
    }
    if (cancelOpen) {
        ConfirmRaceDialog(
            dialogTag = "race-cancel-dialog",
            title = "Cancelar prova?",
            body = "A prova planejada é encerrada e o plano deixa de considerar o taper e o dia da prova.",
            confirmLabel = "Cancelar prova",
            confirmTag = "race-cancel-confirm",
            dismissTag = "race-cancel-dismiss",
            confirmEnabled = !isApplying,
            onConfirm = {
                cancelOpen = false
                onCancel()
            },
            onDismiss = { cancelOpen = false },
        )
    }
    if (noShowOpen) {
        ConfirmRaceDialog(
            dialogTag = "race-noshow-dialog",
            title = "Registrar que não compareceu?",
            body = "A prova fica no histórico como não comparecida e o plano segue sem taper.",
            confirmLabel = "Registrar não comparecimento",
            confirmTag = "race-noshow-confirm",
            dismissTag = "race-noshow-dismiss",
            confirmEnabled = !isApplying,
            onConfirm = {
                noShowOpen = false
                onNoShow()
            },
            onDismiss = { noShowOpen = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun RaceEventFormDialog(
    initial: RaceEvent?,
    today: LocalDate?,
    isApplying: Boolean,
    raceSuccessTick: Long,
    message: String?,
    onConsumeMessage: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (RaceDistance, LocalDate, Int?) -> Unit,
) {
    val colors = McTheme.colors
    val baselineTick = remember { raceSuccessTick }
    LaunchedEffect(Unit) { onConsumeMessage() }
    LaunchedEffect(raceSuccessTick) {
        if (raceSuccessTick > baselineTick) onDismiss()
    }
    var distanceText by remember {
        mutableStateOf(raceDistanceInputText(initial?.distance ?: RaceDistance.TEN_K))
    }
    var distanceError by remember { mutableStateOf<String?>(null) }
    var dateValue by remember {
        mutableStateOf(TextFieldValue(initial?.targetDate?.let(DateMask::toDigits).orEmpty()))
    }
    var dateError by remember { mutableStateOf<String?>(null) }
    var datePickerOpen by remember { mutableStateOf(false) }
    var targetUnit by remember { mutableStateOf(targetTimeUnitFor(initial?.targetTimeSec)) }
    var targetParts by remember { mutableStateOf(targetTimeParts(initial?.targetTimeSec, targetUnit)) }
    var timeError by remember { mutableStateOf<String?>(null) }
    val dateErrorText = dateError
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .widthIn(max = 560.dp)
            .testTag("race-form"),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(text = if (initial == null) "Adicionar prova" else "Editar prova") },
        text = {
            Column(
                modifier = Modifier
                    .testTag("race-form-content")
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = distanceText,
                        onValueChange = { input ->
                            distanceText = sanitizeRaceDistanceInput(input)
                            distanceError = null
                        },
                        label = { Text(text = "Distância") },
                        suffix = { Text(text = "km") },
                        placeholder = { Text(text = "Ex.: 15") },
                        singleLine = true,
                        isError = distanceError != null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("race-distance"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary,
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.borderStrong,
                            focusedLabelColor = colors.accentText,
                            unfocusedLabelColor = colors.textTertiary,
                            cursorColor = colors.accent,
                            errorBorderColor = colors.danger,
                            errorLabelColor = colors.danger,
                        ),
                    )
                    distanceError?.let { text ->
                        Text(
                            text = text,
                            style = McTextStyles.caption,
                            color = colors.danger,
                            modifier = Modifier
                                .semantics { liveRegion = LiveRegionMode.Polite }
                                .testTag("race-distance-error"),
                        )
                    }
                    val selected = (parseRaceDistanceInput(distanceText) as? RaceDistanceInputResult.Valid)
                        ?.distance
                    FlowRow(
                        modifier = Modifier.selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RaceDistance.PRESETS.forEach { option ->
                            val label = raceDistanceInputText(option)
                            McChoiceChip(
                                text = label,
                                selected = option == selected,
                                onClick = {
                                    distanceText = label
                                    distanceError = null
                                },
                                modifier = Modifier.testTag(
                                    "race-distance-preset-${option.name.lowercase()}",
                                ),
                                showCheck = option == selected,
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = dateValue,
                    onValueChange = { input ->
                        val digits = input.text.filter(Char::isDigit).take(8)
                        dateValue = input.copy(
                            text = digits,
                            selection = TextRange(
                                start = input.selection.start.coerceIn(0, digits.length),
                                end = input.selection.end.coerceIn(0, digits.length),
                            ),
                        )
                        dateError = null
                    },
                    visualTransformation = DateVisualTransformation,
                    label = { Text(text = "Data (dd/mm/aaaa)") },
                    trailingIcon = {
                        IconButton(
                            onClick = { datePickerOpen = true },
                            modifier = Modifier.testTag("race-date-picker-open"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarMonth,
                                contentDescription = "Escolher data no calendário",
                                tint = colors.textSecondary,
                            )
                        }
                    },
                    singleLine = true,
                    isError = dateErrorText != null,
                    supportingText = if (dateErrorText != null) {
                        {
                            Text(
                                text = dateErrorText,
                                style = McTextStyles.caption,
                                color = colors.danger,
                                modifier = Modifier
                                    .semantics { liveRegion = LiveRegionMode.Polite }
                                    .testTag("race-date-error"),
                            )
                        }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("race-date"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.borderStrong,
                        focusedLabelColor = colors.accentText,
                        unfocusedLabelColor = colors.textTertiary,
                        cursorColor = colors.accent,
                        errorBorderColor = colors.danger,
                        errorLabelColor = colors.danger,
                    ),
                )
                TargetTimeField(
                    label = "Tempo alvo (opcional)",
                    parts = targetParts,
                    unit = targetUnit,
                    onPartsChange = { parts ->
                        targetParts = parts
                        timeError = null
                    },
                    onUnitChange = { option ->
                        targetParts = targetParts.convert(targetUnit, option)
                        targetUnit = option
                        timeError = null
                    },
                    tagPrefix = "race-time",
                    error = timeError,
                )
                Text(
                    text = "O tempo alvo é declarado por você. O app mostra só uma referência aritmética de " +
                        "ritmo e passagens (e uma previsão de referência rotulada) — não é prescrição " +
                        "nem garantia.",
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
                message?.let { text ->
                    Text(
                        text = text,
                        style = McTextStyles.caption,
                        color = colors.danger,
                        modifier = Modifier
                            .semantics { liveRegion = LiveRegionMode.Polite }
                            .testTag("race-dialog-error"),
                    )
                }
            }
        },
        confirmButton = {
            McPrimaryButton(
                text = if (isApplying) "Salvando..." else "Salvar",
                onClick = {
                    val parsedDistance = parseRaceDistanceInput(distanceText)
                    if (parsedDistance is RaceDistanceInputResult.Invalid) {
                        distanceError = parsedDistance.message
                        return@McPrimaryButton
                    }
                    val date = DateMask.parse(dateValue.text)
                    if (date == null) {
                        dateError = "Informe uma data válida no formato dd/mm/aaaa."
                        return@McPrimaryButton
                    }
                    if (today != null && !date.isAfter(today)) {
                        dateError = "A prova precisa estar no futuro."
                        return@McPrimaryButton
                    }
                    val time = targetParts.totalSeconds(targetUnit)
                    if (!targetParts.isBlank && (time == null || time <= 0)) {
                        timeError = if (targetUnit == TargetTimeUnit.HOURS) {
                            "Use horas, minutos e segundos (0 a 59), ou deixe vazio."
                        } else {
                            "Use minutos e segundos (0–59), ou deixe vazio."
                        }
                        return@McPrimaryButton
                    }
                    distanceError = null
                    dateError = null
                    timeError = null
                    onSave((parsedDistance as RaceDistanceInputResult.Valid).distance, date, time)
                },
                enabled = !isApplying,
                loading = isApplying,
                modifier = Modifier.testTag("race-save"),
            )
        },
        dismissButton = {
            McTextButton(
                text = "Cancelar",
                onClick = onDismiss,
                trailingArrow = false,
                contentColor = colors.textSecondary,
                modifier = Modifier.heightIn(min = 48.dp).testTag("race-cancel"),
            )
        },
    )

    if (datePickerOpen) {
        val initialDate = DateMask.parse(dateValue.text) ?: today
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialDate?.toDatePickerUtcMillis(),
        )
        DatePickerDialog(
            onDismissRequest = { datePickerOpen = false },
            modifier = Modifier.testTag("race-date-picker-dialog"),
            confirmButton = {
                McTextButton(
                    text = "Confirmar",
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = datePickerUtcMillisToLocalDate(millis)
                            val digits = DateMask.toDigits(picked)
                            dateValue = TextFieldValue(digits, TextRange(digits.length))
                            dateError = null
                        }
                        datePickerOpen = false
                    },
                    trailingArrow = false,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("race-date-picker-confirm"),
                )
            },
            dismissButton = {
                McTextButton(
                    text = "Cancelar",
                    onClick = { datePickerOpen = false },
                    trailingArrow = false,
                    contentColor = colors.textSecondary,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("race-date-picker-cancel"),
                )
            },
        ) {
            DatePicker(
                state = pickerState,
                modifier = Modifier.testTag("race-date-picker"),
            )
        }
    }
}

@Composable
private fun CompleteRaceProfileDialog(
    activities: List<RaceActivityOption>,
    isApplying: Boolean,
    raceSuccessTick: Long,
    message: String?,
    onConsumeMessage: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (String?) -> Unit,
) {
    val colors = McTheme.colors
    val baselineTick = remember { raceSuccessTick }
    LaunchedEffect(Unit) { onConsumeMessage() }
    LaunchedEffect(raceSuccessTick) {
        if (raceSuccessTick > baselineTick) onDismiss()
    }
    var selected by remember { mutableStateOf<String?>(null) }
    val shape = McShapes.small
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("race-profile-complete-dialog"),
        title = { Text(text = "Concluir prova") },
        text = {
            Column {
                Text(
                    text = "A corrida é opcional. Se vincular, ela também conta como atividade normal.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                if (activities.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(text = "CORRIDAS DO DIA", style = McTextStyles.overline, color = colors.textTertiary)
                    activities.forEach { option ->
                        val isSelected = option.id == selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(shape)
                                .background(if (isSelected) colors.accentSoft else Color.Transparent)
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) {
                                        colors.accent.copy(alpha = SELECTED_ROW_BORDER_ALPHA)
                                    } else {
                                        Color.Transparent
                                    },
                                    shape = shape,
                                )
                                .clickable(enabled = !isApplying) {
                                    selected = if (isSelected) null else option.id
                                }
                                .testTag("race-profile-activity-${option.id}")
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = option.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = option.subtitle,
                                    style = McTextStyles.caption,
                                    color = colors.textSecondary,
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = if (isSelected) "Selecionada" else "Vincular",
                                style = McTextStyles.caption,
                                color = if (isSelected) colors.textPrimary else colors.textTertiary,
                            )
                        }
                        McDivider()
                    }
                }
                message?.let { text ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = text,
                        style = McTextStyles.caption,
                        color = colors.danger,
                        modifier = Modifier
                            .semantics { liveRegion = LiveRegionMode.Polite }
                            .testTag("race-dialog-error"),
                    )
                }
            }
        },
        confirmButton = {
            McPrimaryButton(
                text = when {
                    isApplying -> "Salvando..."
                    selected == null -> "Concluir sem corrida"
                    else -> "Concluir com corrida"
                },
                onClick = { onConfirm(selected) },
                enabled = !isApplying,
                loading = isApplying,
                modifier = Modifier.testTag("race-profile-confirm"),
            )
        },
        dismissButton = {
            McTextButton(
                text = "Voltar",
                onClick = onDismiss,
                trailingArrow = false,
                contentColor = colors.textSecondary,
                modifier = Modifier.testTag("race-complete-dismiss"),
            )
        },
    )
}

@Composable
private fun ConfirmRaceDialog(
    dialogTag: String,
    title: String,
    body: String,
    confirmLabel: String,
    confirmTag: String,
    dismissTag: String,
    confirmEnabled: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = McTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(dialogTag),
        title = { Text(text = title) },
        text = {
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        },
        confirmButton = {
            McDangerButton(
                text = confirmLabel,
                onClick = onConfirm,
                enabled = confirmEnabled,
                modifier = Modifier.testTag(confirmTag),
            )
        },
        dismissButton = {
            McTextButton(
                text = "Voltar",
                onClick = onDismiss,
                trailingArrow = false,
                contentColor = colors.textSecondary,
                modifier = Modifier.testTag(dismissTag),
            )
        },
    )
}
