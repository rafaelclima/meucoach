package com.meucoach.app.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.meucoach.app.ui.common.DayPreferenceMode
import com.meucoach.app.ui.common.DayPreferencePicker
import com.meucoach.app.ui.replan.ReplanFlowStep
import com.meucoach.app.ui.replan.ReplanReviewPanel
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.SessionDayPreferences
import com.meucoach.core.model.SessionDayRules
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private val PT_BR = Locale.forLanguageTag("pt-BR")

internal fun fullDayLabel(day: DayOfWeek): String =
    day.getDisplayName(TextStyle.FULL, PT_BR).replaceFirstChar { it.uppercaseChar() }

internal fun shortDayLabel(day: DayOfWeek): String =
    day.getDisplayName(TextStyle.SHORT, PT_BR).trimEnd('.').replaceFirstChar { it.uppercaseChar() }

internal fun joinFullDays(days: Collection<DayOfWeek>): String {
    val ordered = days.sortedBy { it.value }.map { fullDayLabel(it).lowercase(PT_BR) }
    return when (ordered.size) {
        0 -> "o app escolhe"
        1 -> ordered.single()
        else -> ordered.dropLast(1).joinToString(", ") + " e " + ordered.last()
    }
}

/** Current week mapping: the LONG day and the QUALITY days planned (any status). */
internal fun currentWeekPreferences(plan: WeeklyPlan): SessionDayPreferences = SessionDayPreferences(
    longRunDay = plan.sessions.firstOrNull { it.type == WorkoutType.LONG }?.date?.dayOfWeek,
    qualityDays = plan.sessions
        .filter { it.type == WorkoutType.QUALITY }
        .map { it.date.dayOfWeek }
        .toSet(),
)

/**
 * Days the sheet disables with a visible reason. Today and the past never move;
 * the day after a strong/long today cannot take a strong session.
 */
internal fun weekDisabledDays(plan: WeeklyPlan, today: LocalDate): Map<DayOfWeek, String> {
    val disabled = mutableMapOf<DayOfWeek, String>()
    DayOfWeek.entries.forEach { day ->
        val date = plan.weekStart.plusDays(day.value - 1L)
        if (date.isEqual(today)) {
            disabled[day] = "é hoje"
        } else if (date.isBefore(today)) {
            disabled[day] = "já passou"
        }
    }
    val todayType = plan.sessions.firstOrNull { it.date == today }?.type
    if (todayType == WorkoutType.QUALITY || todayType == WorkoutType.LONG) {
        val tomorrow = today.plusDays(1)
        if (!tomorrow.isAfter(plan.weekStart.plusDays(6))) {
            disabled.putIfAbsent(tomorrow.dayOfWeek, "ao lado de hoje")
        }
    }
    return disabled
}

/**
 * Group-specific reasons for the week sheet (UX-DIAS-02). The base past/today/
 * tomorrow rules apply to both groups; then each group blocks the long/strong
 * clash from the current selection, so the invalid pair is never tappable and
 * the reason is visible on the chip.
 */
internal fun weekGroupDisabledReasons(
    plan: WeeklyPlan,
    today: LocalDate,
    longRunDay: DayOfWeek?,
    qualityDays: Set<DayOfWeek>,
): Pair<Map<DayOfWeek, String>, Map<DayOfWeek, String>> {
    val base = weekDisabledDays(plan, today)
    val longDisabled = base.toMutableMap()
    val qualityDisabled = base.toMutableMap()
    if (longRunDay != null) {
        qualityDisabled.putIfAbsent(longRunDay, "dia do longão")
        DayOfWeek.entries.forEach { day ->
            if (isAdjacentDay(day, longRunDay)) qualityDisabled.putIfAbsent(day, "ao lado do longão")
        }
    }
    qualityDays.forEach { day ->
        longDisabled.putIfAbsent(day, "dia do forte")
        DayOfWeek.entries.forEach { other ->
            if (isAdjacentDay(other, day)) longDisabled.putIfAbsent(other, "ao lado do forte")
        }
    }
    return longDisabled to qualityDisabled
}

internal fun weekLongUnavailableMessage(plan: WeeklyPlan): String? {
    val long = plan.sessions.firstOrNull { it.type == WorkoutType.LONG }
    return when {
        long == null -> "Esta semana não tem sessão longa."
        long.status != SessionStatus.PLANNED -> "O longão desta semana já foi concluído."
        else -> null
    }
}

internal fun weekQualityUnavailableMessage(plan: WeeklyPlan): String? = if (plan.qualityCount == 0) {
    "Esta semana não tem treino forte; a preferência de forte vale para a próxima."
} else {
    null
}

/**
 * Sheet pre-check for immediate feedback. The replanner stays the authority;
 * every message here mirrors its own refusal wording.
 */
internal fun validateWeekSelection(
    longRunDay: DayOfWeek?,
    qualityDays: Set<DayOfWeek>,
    availabilityMinutes: Map<DayOfWeek, Int>,
    plan: WeeklyPlan,
    today: LocalDate,
): String? {
    val selected = listOfNotNull(longRunDay) + qualityDays
    val hasPast = selected.any { plan.weekStart.plusDays(it.value - 1L).let { date -> !date.isAfter(today) } }
    val outside = selected.any { it !in availabilityMinutes }
    val longTooShort = longRunDay != null &&
        (availabilityMinutes[longRunDay] ?: 0) < SessionDayRules.MIN_LONG_MINUTES
    val qualityTooShort = qualityDays.any { (availabilityMinutes[it] ?: 0) < SessionDayRules.MIN_QUALITY_MINUTES }
    val tooMany = qualityDays.size > SessionDayPreferences.MAX_QUALITY_DAYS
    val clash = longRunDay != null &&
        (longRunDay in qualityDays || qualityDays.any { isAdjacentDay(longRunDay, it) })
    val todayType = plan.sessions.firstOrNull { it.date == today }?.type
    val strongNextToToday = (todayType == WorkoutType.QUALITY || todayType == WorkoutType.LONG) &&
        tomorrowOf(today, plan)?.dayOfWeek in qualityDays
    return when {
        hasPast -> "Escolha apenas os próximos dias desta semana."
        outside -> "Um dos dias não faz parte da sua disponibilidade."
        longTooShort -> "O dia escolhido para a sessão longa precisa de pelo menos 30 min."
        qualityTooShort -> "O dia escolhido para o treino forte precisa de pelo menos 25 min."
        tooMany -> "Escolha até 2 dias para o treino forte."
        clash -> "O treino forte não pode ficar no dia do longão nem ao lado dele."
        strongNextToToday -> "Amanhã não pode ter treino forte ao lado do treino de hoje."
        else -> null
    }
}

private fun tomorrowOf(today: LocalDate, plan: WeeklyPlan): LocalDate? {
    val tomorrow = today.plusDays(1)
    return tomorrow.takeIf { !it.isAfter(plan.weekStart.plusDays(6)) }
}

internal fun isAdjacentDay(first: DayOfWeek, second: DayOfWeek): Boolean {
    val diff = kotlin.math.abs(first.value - second.value)
    return diff == 1 || diff == 6
}

internal fun longPreviewLine(
    current: DayOfWeek?,
    currentDurationMin: Int?,
    selected: DayOfWeek?,
    availabilityMinutes: Map<DayOfWeek, Int>,
): String? {
    if (selected == null) {
        // current?.let covers both-null too: no current day, no preview line.
        return current?.let { "Longão: ${fullDayLabel(it).lowercase(PT_BR)} → o app escolhe" }
    }
    if (current == null) {
        val minutes = availabilityMinutes[selected] ?: 0
        return "Longão: o app escolhe → ${fullDayLabel(selected).lowercase(PT_BR)} (até $minutes min)"
    }
    if (selected == current) {
        return "Longão: ${fullDayLabel(current).lowercase(PT_BR)} (sem mudança)"
    }
    val currentPart = if (currentDurationMin != null) {
        "${fullDayLabel(current).lowercase(PT_BR)} $currentDurationMin min"
    } else {
        fullDayLabel(current).lowercase(PT_BR)
    }
    val available = availabilityMinutes[selected] ?: 0
    return "Longão: $currentPart → ${fullDayLabel(selected).lowercase(PT_BR)} (até $available min)"
}

internal fun qualityPreviewLine(current: Set<DayOfWeek>, selected: Set<DayOfWeek>): String {
    if (selected == current) return "Treino forte: ${joinFullDays(current)} (sem mudança)"
    val added = selected - current
    val removed = current - selected
    val parts = buildList {
        if (added.isNotEmpty()) add("+ ${joinFullDays(added)}")
        if (removed.isNotEmpty()) add("sem ${joinFullDays(removed)}")
    }
    return "Treino forte: ${parts.joinToString(", ")}"
}

/** True when a chosen day has more minutes than the session it would replace. */
internal fun showsWeekVolumeNote(
    currentLong: DayOfWeek?,
    currentLongDurationMin: Int?,
    currentQualityDays: Set<DayOfWeek>,
    currentQualityDurationMax: Int?,
    selectedLong: DayOfWeek?,
    selectedQualityDays: Set<DayOfWeek>,
    availabilityMinutes: Map<DayOfWeek, Int>,
): Boolean {
    if (selectedLong != null && selectedLong != currentLong &&
        (availabilityMinutes[selectedLong] ?: 0) > (currentLongDurationMin ?: 0)
    ) {
        return true
    }
    val longestQuality = currentQualityDurationMax ?: 0
    return selectedQualityDays.any { day ->
        day !in currentQualityDays && (availabilityMinutes[day] ?: 0) > longestQuality
    }
}

/**
 * Week-only adjustment sheet (A4b). It never writes the profile; [onSubmit]
 * hands a [SessionDayPreferences] to the replan flow. The sheet stays open
 * through [step] so loading, failure and the suggestion review happen in place.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeekDayPreferenceSheet(
    plan: WeeklyPlan,
    availabilityMinutes: Map<DayOfWeek, Int>,
    today: LocalDate,
    initialPreferences: SessionDayPreferences,
    onDismiss: () -> Unit,
    onSubmit: (SessionDayPreferences) -> Unit,
    onChangeDefault: () -> Unit = {},
    step: ReplanFlowStep = ReplanFlowStep.Choosing,
    onAccept: () -> Unit = {},
    onDecline: () -> Unit = {},
    onEditSelection: () -> Unit = {},
    onSelectionChanged: () -> Unit = {},
) {
    val colors = McTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var longRunDay by remember(initialPreferences) { mutableStateOf(initialPreferences.longRunDay) }
    var qualityDays by remember(initialPreferences) { mutableStateOf(initialPreferences.qualityDays) }
    var error by remember { mutableStateOf<String?>(null) }
    val isLoading = step == ReplanFlowStep.Loading
    val review = step as? ReplanFlowStep.Review
    val flowError = (step as? ReplanFlowStep.Failed)?.message

    val (longDisabled, qualityDisabled) = remember(plan, today, longRunDay, qualityDays) {
        weekGroupDisabledReasons(plan, today, longRunDay, qualityDays)
    }
    val currentLong = remember(plan) { plan.sessions.firstOrNull { it.type == WorkoutType.LONG } }
    val currentQualities = remember(plan) { plan.sessions.filter { it.type == WorkoutType.QUALITY } }
    val current = remember(plan) { currentWeekPreferences(plan) }
    val longMessage = remember(plan) { weekLongUnavailableMessage(plan) }
    val qualityMessage = remember(plan) { weekQualityUnavailableMessage(plan) }
    // "Already like this" means matching the week as planned, not the opening
    // selection: a stale initial must never block a real change.
    val unchanged = longRunDay == current.longRunDay && qualityDays == current.qualityDays
    val volumeNote = remember(longRunDay, qualityDays, availabilityMinutes, plan) {
        showsWeekVolumeNote(
            currentLong = currentLong?.date?.dayOfWeek,
            currentLongDurationMin = currentLong?.durationMin,
            currentQualityDays = currentQualities.map { it.date.dayOfWeek }.toSet(),
            currentQualityDurationMax = currentQualities.mapNotNull { it.durationMin }.maxOrNull(),
            selectedLong = longRunDay,
            selectedQualityDays = qualityDays,
            availabilityMinutes = availabilityMinutes,
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
    ) {
        if (review != null) {
            ReplanReviewPanel(
                state = review.state,
                onAccept = onAccept,
                onDecline = onDecline,
                onEditSelection = {
                    error = null
                    onEditSelection()
                },
                modifier = Modifier.testTag("week-day-pref-review"),
            )
            return@ModalBottomSheet
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, bottom = 12.dp)
                    .testTag("week-day-pref-sheet"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Dias desta semana",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = "Vale só para esta semana. Só aparecem os dias da sua disponibilidade.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                McTextButton(
                    text = "Mudar o padrão",
                    onClick = onChangeDefault,
                    trailingArrow = true,
                    enabled = !isLoading,
                    contentColor = colors.textSecondary,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("week-day-pref-default"),
                )
                Text(
                    text = "Os minutos indicam o tempo livre no dia; a sessão pode ser mais curta.",
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
                DayPreferencePicker(
                    availableMinutes = availabilityMinutes,
                    longRunDay = longRunDay,
                    qualityDays = qualityDays,
                    onLongRunDay = { day ->
                        error = null
                        onSelectionChanged()
                        longRunDay = day
                    },
                    onQualityDay = { day ->
                        error = null
                        onSelectionChanged()
                        qualityDays = if (day in qualityDays) {
                            qualityDays - day
                        } else if (qualityDays.size >= SessionDayPreferences.MAX_QUALITY_DAYS) {
                            qualityDays
                        } else {
                            qualityDays + day
                        }
                    },
                    onClearLongRun = {
                        error = null
                        onSelectionChanged()
                        longRunDay = null
                    },
                    onClearQuality = {
                        error = null
                        onSelectionChanged()
                        qualityDays = emptySet()
                    },
                    error = error,
                    mode = DayPreferenceMode.WEEK,
                    longDisabledReasons = longDisabled,
                    qualityDisabledReasons = qualityDisabled,
                    longUnavailableMessage = longMessage,
                    qualityUnavailableMessage = qualityMessage,
                    enabled = !isLoading,
                )
                if (longMessage == null && qualityMessage == null) {
                    Column(
                        modifier = Modifier.testTag("week-day-pref-preview"),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        longPreviewLine(
                            current = currentLong?.date?.dayOfWeek,
                            currentDurationMin = currentLong?.durationMin,
                            selected = longRunDay,
                            availabilityMinutes = availabilityMinutes,
                        )?.let { line ->
                            Text(text = line, style = McTextStyles.caption, color = colors.textSecondary)
                        }
                        Text(
                            text = qualityPreviewLine(
                                current = currentQualities.map { it.date.dayOfWeek }.toSet(),
                                selected = qualityDays,
                            ),
                            style = McTextStyles.caption,
                            color = colors.textSecondary,
                        )
                        Text(
                            text = "Nada é aplicado antes de você confirmar.",
                            style = McTextStyles.caption,
                            color = colors.textTertiary,
                        )
                    }
                }
                if (volumeNote && error == null) {
                    Text(
                        text = "Esse dia tem mais tempo, mas o app não aumenta o volume no meio da semana. " +
                            "A preferência vale para a próxima.",
                        style = McTextStyles.caption,
                        color = colors.textSecondary,
                    )
                }
            }
            // Sticky actions: the primary and the dismissal stay visible while
            // the two day lists scroll (UX-DIAS-01).
            McDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp)
                    .testTag("week-day-pref-actions"),
            ) {
                if (isLoading) {
                    Text(
                        text = "Gerando sugestão…",
                        style = McTextStyles.caption,
                        color = colors.textSecondary,
                        modifier = Modifier
                            .padding(bottom = 8.dp)
                            .testTag("week-day-pref-loading-status")
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                if (flowError != null) {
                    Text(
                        text = flowError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.danger,
                        modifier = Modifier
                            .padding(bottom = 8.dp)
                            .testTag("week-day-pref-flow-error")
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                if (unchanged && !isLoading && flowError == null) {
                    Text(
                        text = "A semana já está assim.",
                        style = McTextStyles.caption,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                McPrimaryButton(
                    text = if (isLoading) "Gerando sugestão…" else "Ver sugestão",
                    onClick = {
                        error = null
                        val failure = validateWeekSelection(
                            longRunDay = longRunDay,
                            qualityDays = qualityDays,
                            availabilityMinutes = availabilityMinutes,
                            plan = plan,
                            today = today,
                        )
                        if (failure != null) {
                            error = failure
                        } else {
                            onSubmit(SessionDayPreferences(longRunDay = longRunDay, qualityDays = qualityDays))
                        }
                    },
                    enabled = !unchanged && !isLoading,
                    loading = isLoading,
                    loadingTag = "week-day-pref-loading",
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("week-day-pref-apply"),
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    McTextButton(
                        text = "Cancelar",
                        onClick = onDismiss,
                        trailingArrow = false,
                        contentColor = colors.textSecondary,
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }
    }
}
