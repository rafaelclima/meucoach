package com.meucoach.app.ui.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.meucoach.app.ui.replan.ReplanFlowStep
import com.meucoach.app.ui.replan.ReplanReviewPanel
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

private val PT_BR = Locale.forLanguageTag("pt-BR")

internal fun moveOriginLabel(date: LocalDate): String =
    date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, PT_BR).lowercase(PT_BR)

/**
 * Immediate pre-check for the move sheet. The replanner stays the authority;
 * every message here mirrors its own refusal wording.
 */
internal fun moveDestinationReason(
    toDate: LocalDate,
    originDurationMin: Int?,
    originDay: DayOfWeek,
    plan: WeeklyPlan,
    availabilityMinutes: Map<DayOfWeek, Int>,
    eventDates: Set<LocalDate>,
    today: LocalDate? = null,
): String? {
    val destination = plan.sessions.firstOrNull { it.date == toDate }
    val available = availabilityMinutes[toDate.dayOfWeek]
    val destDuration = destination?.takeIf { it.type != WorkoutType.REST }?.durationMin
    val originAvailable = availabilityMinutes[originDay]
    return fixedDestinationReason(toDate, destination, today, eventDates)
        ?: availabilityReason(originDurationMin, available, originAvailable, destination, destDuration)
}

private fun fixedDestinationReason(
    toDate: LocalDate,
    destination: PlannedSession?,
    today: LocalDate?,
    eventDates: Set<LocalDate>,
): String? = when {
    toDate in eventDates -> "dia de prova"

    destination != null && destination.status != SessionStatus.PLANNED -> "já concluído ou encerrado"

    today != null && toDate == today && destination != null && destination.type != WorkoutType.REST ->
        "hoje já tem treino"

    else -> null
}

private fun availabilityReason(
    originDurationMin: Int?,
    available: Int?,
    originAvailable: Int?,
    destination: PlannedSession?,
    destDuration: Int?,
): String? = when {
    originDurationMin == null -> "sem duração para mover"

    available != null && available < originDurationMin -> "tem $available min; precisa de $originDurationMin"

    destination != null && destination.type != WorkoutType.REST && destDuration == null ->
        "sem duração para mover"

    destination != null && destination.type != WorkoutType.REST && originAvailable != null &&
        (destDuration ?: 0) > originAvailable -> "não cabe na origem"

    else -> null
}

internal fun movePreviewLines(
    fromDate: LocalDate,
    originTitle: String?,
    originDurationMin: Int?,
    toDate: LocalDate?,
    destinationTitle: String?,
    destinationDurationMin: Int?,
    today: LocalDate? = null,
): List<String> {
    if (toDate == null) return emptyList()
    val fromDay = dayLabel(fromDate, today).replaceFirstChar { it.uppercaseChar() }
    val toDay = dayLabel(toDate, today).replaceFirstChar { it.uppercaseChar() }
    val movedPart = if (originDurationMin != null) {
        "${originTitle ?: "Treino"} $originDurationMin min"
    } else {
        originTitle ?: "Treino"
    }
    val destCurrent = if (destinationTitle != null && destinationDurationMin != null) {
        "$destinationTitle $destinationDurationMin min"
    } else {
        "descanso"
    }
    val originReceives = if (destinationTitle != null && destinationDurationMin != null) {
        "$destinationTitle $destinationDurationMin min"
    } else {
        "descanso"
    }
    return buildList {
        add("$fromDay: $movedPart → $originReceives")
        add("$toDay: $destCurrent → $movedPart")
        if (today != null && toDate == today) {
            add("O dia de origem vira descanso; se não fizer hoje, hoje conta como treino não realizado.")
        }
    }
}

private fun dayLabel(date: LocalDate, today: LocalDate?): String =
    if (today != null && date == today) "Hoje" else moveOriginLabel(date)

/**
 * Sheet to move one future session to another day of the same week (R-PLAN-13).
 * It never writes the profile. The sheet stays open through the request: [step]
 * switches from the picker to loading, then to the suggestion review or to an
 * inline failure while preserving the selected destination.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveSessionSheet(
    plan: WeeklyPlan,
    fromDate: LocalDate,
    availabilityMinutes: Map<DayOfWeek, Int>,
    today: LocalDate,
    eventDates: Set<LocalDate> = emptySet(),
    step: ReplanFlowStep = ReplanFlowStep.Choosing,
    onDismiss: () -> Unit,
    onSubmit: (toDate: LocalDate, targetMinutes: Int?) -> Unit,
    onAccept: () -> Unit = {},
    onDecline: () -> Unit = {},
    onEditSelection: () -> Unit = {},
    onSelectionChanged: () -> Unit = {},
) {
    val colors = McTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val origin = remember(plan, fromDate) { plan.sessions.firstOrNull { it.date == fromDate } }
    val originDuration = origin?.durationMin
    var selected by remember(fromDate) { mutableStateOf<LocalDate?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val isLoading = step == ReplanFlowStep.Loading
    val review = step as? ReplanFlowStep.Review
    val flowError = (step as? ReplanFlowStep.Failed)?.message

    val dates = remember(plan, today) {
        (0L..6L).map { plan.weekStart.plusDays(it) }
            .filter { !it.isBefore(today) && it != fromDate }
    }
    val isRaceWeek = remember(plan) {
        "R-PLAN-05" in plan.ruleIds || "R-PLAN-10" in plan.ruleIds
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
                modifier = Modifier.testTag("move-session-review"),
            )
            return@ModalBottomSheet
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp)
                .testTag("move-session-sheet"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Mudar treino de dia",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = "Vale só para esta semana. O treino mantém o mesmo tempo.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            if (origin != null && originDuration != null) {
                Text(
                    text = "Treino: ${fullDayLabel(fromDate.dayOfWeek)} · ${origin.title} · " +
                        "$originDuration min",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.testTag("move-session-origin"),
                )
            } else {
                Text(
                    text = "Treino de origem não encontrado.",
                    style = McTextStyles.caption,
                    color = colors.danger,
                    modifier = Modifier.testTag("move-session-error"),
                )
            }
            if (isRaceWeek) {
                Text(
                    text = "Semana de prova: o app pode recusar treino forte ou longão.",
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                    modifier = Modifier.testTag("move-session-race-note"),
                )
            }
            dates.forEachIndexed { index, date ->
                if (index > 0) {
                    McDivider(modifier = Modifier.fillMaxWidth())
                }
                val dest = plan.sessions.firstOrNull { it.date == date }
                val reason = moveDestinationReason(
                    toDate = date,
                    originDurationMin = originDuration,
                    originDay = fromDate.dayOfWeek,
                    plan = plan,
                    availabilityMinutes = availabilityMinutes,
                    eventDates = eventDates,
                    today = today,
                )
                val enabled = reason == null && origin != null
                val isSelected = selected == date
                val dayMinutes = availabilityMinutes[date.dayOfWeek]
                val dayName = dayLabel(date, today)
                val topLine = if (dayMinutes != null) {
                    "${dayName.replaceFirstChar { it.uppercaseChar() }} · $dayMinutes min livres"
                } else {
                    "${dayName.replaceFirstChar { it.uppercaseChar() }} · fora da rotina"
                }
                val bottomLine = when {
                    dest == null || dest.type == WorkoutType.REST ->
                        if (dayMinutes == null && originDuration != null) {
                            "Descanso · vai usar $originDuration min"
                        } else {
                            "Descanso"
                        }

                    else -> "Atual: ${dest.title} · ${dest.durationMin?.let { "$it min" } ?: "—"}"
                }
                val stateLabel = when {
                    !enabled -> "indisponível: $reason"
                    isSelected -> "selecionado"
                    else -> "toque para escolher"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("move-session-dest-$date")
                        .semantics(mergeDescendants = true) {
                            contentDescription = "$topLine. $bottomLine. $stateLabel."
                        }
                        .clickable(enabled = enabled && !isLoading) {
                            error = null
                            onSelectionChanged()
                            selected = date
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = topLine,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (enabled) colors.textPrimary else colors.textTertiary,
                            textAlign = TextAlign.Start,
                        )
                        Text(
                            text = bottomLine,
                            style = McTextStyles.caption,
                            color = if (enabled) colors.textSecondary else colors.textTertiary,
                            textAlign = TextAlign.Start,
                        )
                        if (!enabled && reason != null) {
                            Text(
                                text = reason,
                                style = McTextStyles.caption,
                                color = colors.textTertiary,
                                textAlign = TextAlign.Start,
                            )
                        }
                    }
                    Box(modifier = Modifier.padding(start = 12.dp)) {
                        Text(
                            text = if (isSelected) "✓" else "",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.accentText,
                        )
                    }
                }
            }
            val preview = if (origin != null && selected != null) {
                val dest = plan.sessions.firstOrNull { it.date == selected }
                movePreviewLines(
                    fromDate = fromDate,
                    originTitle = origin.title,
                    originDurationMin = originDuration,
                    toDate = selected,
                    destinationTitle = dest?.takeIf { it.type != WorkoutType.REST }?.title,
                    destinationDurationMin = dest?.takeIf { it.type != WorkoutType.REST }?.durationMin,
                    today = today,
                )
            } else {
                emptyList()
            }
            if (selected == null) {
                Text(
                    text = "Escolha um dia acima para continuar.",
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                    modifier = Modifier.testTag("move-session-hint"),
                )
            }
            if (preview.isNotEmpty()) {
                Column(
                    modifier = Modifier.testTag("move-session-preview"),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    preview.forEach { line ->
                        Text(text = line, style = McTextStyles.caption, color = colors.textSecondary)
                    }
                    Text(
                        text = "O app confirma o dia e o volume na sugestão.",
                        style = McTextStyles.caption,
                        color = colors.textTertiary,
                    )
                }
            }
            if (isLoading) {
                Text(
                    text = "Gerando sugestão…",
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                    modifier = Modifier
                        .testTag("move-session-loading-status")
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            val errorText = error ?: flowError
            if (errorText != null) {
                Text(
                    text = errorText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.danger,
                    modifier = Modifier
                        .testTag("move-session-error")
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            McPrimaryButton(
                text = if (isLoading) "Gerando sugestão…" else "Ver sugestão",
                onClick = {
                    val toDate = selected
                    if (origin == null || originDuration == null) {
                        error = "Treino de origem não encontrado."
                    } else if (toDate == null) {
                        error = "Escolha o novo dia."
                    } else {
                        val reason = moveDestinationReason(
                            toDate = toDate,
                            originDurationMin = originDuration,
                            originDay = fromDate.dayOfWeek,
                            plan = plan,
                            availabilityMinutes = availabilityMinutes,
                            eventDates = eventDates,
                            today = today,
                        )
                        if (reason != null) {
                            error = "Esse dia não pode receber o treino: $reason."
                        } else {
                            val outside = toDate.dayOfWeek !in availabilityMinutes
                            onSubmit(toDate, if (outside) originDuration else null)
                        }
                    }
                },
                enabled = origin != null && selected != null && !isLoading,
                loading = isLoading,
                loadingTag = "move-session-loading",
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("move-session-apply"),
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
            Spacer(modifier = Modifier.navigationBarsPadding())
        }
    }
}
