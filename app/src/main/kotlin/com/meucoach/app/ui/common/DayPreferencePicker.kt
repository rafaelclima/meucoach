package com.meucoach.app.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.model.SessionDayPreferences
import com.meucoach.core.model.SessionDayRules
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

private val PT_BR = Locale.forLanguageTag("pt-BR")

enum class DayPreferenceMode {
    PROFILE,
    WEEK,
}

/**
 * Shared day-preference chips for onboarding/profile (PROFILE) and the future
 * week sheet (WEEK). PROFILE owns the copy used in A4a; WEEK reuses the same
 * layout with the current week sessions appended to the chip label.
 *
 * The picker never decides: it only emits the selection. Validation lives in
 * [com.meucoach.app.ui.onboarding.OnboardingValidator] and in the replanner.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayPreferencePicker(
    availableMinutes: Map<DayOfWeek, Int>,
    longRunDay: DayOfWeek?,
    qualityDays: Set<DayOfWeek>,
    onLongRunDay: (DayOfWeek?) -> Unit,
    onQualityDay: (DayOfWeek) -> Unit,
    onClearLongRun: () -> Unit,
    onClearQuality: () -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    isBeginner: Boolean = false,
    mode: DayPreferenceMode = DayPreferenceMode.PROFILE,
    /**
     * Week-only overrides (A4b). The reason is shown on the chip and read by
     * TalkBack. Each group has its own map because the long/strong clash is
     * asymmetric. PROFILE callers keep the default empty maps.
     */
    longDisabledReasons: Map<DayOfWeek, String> = emptyMap(),
    qualityDisabledReasons: Map<DayOfWeek, String> = emptyMap(),
    /**
     * Week-only group overrides (A4b). When non-null, the group shows the
     * message instead of chips (ex.: no quality planned this week). PROFILE
     * callers keep the default null.
     */
    longUnavailableMessage: String? = null,
    qualityUnavailableMessage: String? = null,
    /** Disables interaction while an explicit request is being evaluated. */
    enabled: Boolean = true,
) {
    val colors = McTheme.colors
    val orderedDays = DayOfWeek.entries.sortedBy { it.value }
    val longCandidates = orderedDays.filter { it in availableMinutes }
    val hasLongCandidate = longCandidates.any { (availableMinutes[it] ?: 0) >= SessionDayRules.MIN_LONG_MINUTES }
    val hasQualityCandidate =
        longCandidates.any { (availableMinutes[it] ?: 0) >= SessionDayRules.MIN_QUALITY_MINUTES }
    val maxQuality = SessionDayPreferences.MAX_QUALITY_DAYS

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Longão",
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            modifier = Modifier
                .padding(top = 12.dp)
                .semantics { heading() },
        )
        Text(
            text = "O longão é a sessão mais longa da semana. Escolha o dia que costuma caber melhor.",
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
        if (!hasLongCandidate) {
            Text(
                text = "Nenhum dia tem 30 min ou mais para a sessão longa.",
                style = McTextStyles.caption,
                color = colors.textSecondary,
            )
        } else if (longUnavailableMessage != null) {
            Text(
                text = longUnavailableMessage,
                style = McTextStyles.caption,
                color = colors.textSecondary,
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val clearSelected = longRunDay == null
                val clearDescription = if (clearSelected) {
                    "Deixar o app escolher o dia do longão, selecionado"
                } else {
                    "Deixar o app escolher o dia do longão, não selecionado"
                }
                FilterChip(
                    selected = clearSelected,
                    onClick = onClearLongRun,
                    enabled = enabled,
                    leadingIcon = selectedCheck(clearSelected),
                    label = { Text(text = "Deixar o app escolher") },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("day-pref-clear-long")
                        .semantics { contentDescription = clearDescription },
                    shape = RoundedCornerShape(10.dp),
                    colors = preferenceChipColors(),
                    border = preferenceChipBorder(selected = clearSelected),
                )
                longCandidates.forEach { day ->
                    val minutes = availableMinutes[day] ?: 0
                    val overrideReason = longDisabledReasons[day]
                    val availableForLong = minutes >= SessionDayRules.MIN_LONG_MINUTES && overrideReason == null
                    val chipEnabled = enabled && availableForLong
                    val selected = day == longRunDay
                    val short = shortDayLabel(day)
                    val label = if (overrideReason != null) {
                        "$short · $overrideReason"
                    } else {
                        "$short · $minutes min livres"
                    }
                    val full = fullDayLabel(day)
                    val description = when {
                        overrideReason != null ->
                            "$full, $minutes minutos livres, não disponível, $overrideReason"

                        !availableForLong ->
                            "$full, $minutes minutos livres, não disponível para o longão, precisa de 30 min"

                        selected -> "$full, $minutes minutos livres, selecionado para o longão"

                        else -> "$full, $minutes minutos livres, não selecionado para o longão"
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { if (chipEnabled) onLongRunDay(day) },
                        enabled = chipEnabled,
                        leadingIcon = selectedCheck(selected),
                        label = { Text(text = label) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("day-pref-long-${day.name}")
                            .semantics { contentDescription = description },
                        shape = RoundedCornerShape(10.dp),
                        colors = preferenceChipColors(),
                        border = preferenceChipBorder(selected = selected),
                    )
                }
            }
            val selectedMinutes = longRunDay?.let { availableMinutes[it] }
            if (selectedMinutes != null && selectedMinutes in SessionDayRules.MIN_LONG_MINUTES..44) {
                Text(
                    text = "Esse dia pode deixar a sessão longa mais curta; o app avisa.",
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
            }
            if (longCandidates.any { (availableMinutes[it] ?: 0) < SessionDayRules.MIN_LONG_MINUTES }) {
                Text(
                    text = "Dias com menos de 30 min ficam de fora do longão.",
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
            }
        }

        McDivider()

        Text(
            text = "Treino forte",
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            modifier = Modifier
                .padding(top = 12.dp)
                .semantics { heading() },
        )
        Text(
            text = "Escolha até 2 dias. O app não coloca o treino forte no dia do longão nem ao lado dele.",
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
        if (!hasQualityCandidate) {
            Text(
                text = "Nenhum dia tem 25 min ou mais para treino forte.",
                style = McTextStyles.caption,
                color = colors.textSecondary,
            )
        } else if (qualityUnavailableMessage != null) {
            Text(
                text = qualityUnavailableMessage,
                style = McTextStyles.caption,
                color = colors.textSecondary,
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val clearSelected = qualityDays.isEmpty()
                val clearDescription = if (clearSelected) {
                    "Deixar o app escolher o treino forte, selecionado"
                } else {
                    "Deixar o app escolher o treino forte, não selecionado"
                }
                FilterChip(
                    selected = clearSelected,
                    onClick = onClearQuality,
                    enabled = enabled,
                    leadingIcon = selectedCheck(clearSelected),
                    label = { Text(text = "Deixar o app escolher") },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("day-pref-clear-quality")
                        .semantics { contentDescription = clearDescription },
                    shape = RoundedCornerShape(10.dp),
                    colors = preferenceChipColors(),
                    border = preferenceChipBorder(selected = clearSelected),
                )
                longCandidates.forEach { day ->
                    val minutes = availableMinutes[day] ?: 0
                    val meetsMinimum = minutes >= SessionDayRules.MIN_QUALITY_MINUTES
                    val overrideReason = qualityDisabledReasons[day]
                    val selected = day in qualityDays
                    val fullSelection = qualityDays.size >= maxQuality && !selected
                    val availableForQuality = meetsMinimum && !fullSelection && overrideReason == null
                    val chipEnabled = enabled && availableForQuality
                    val short = shortDayLabel(day)
                    val label = when {
                        overrideReason != null -> "$short · $overrideReason"
                        fullSelection -> "$short · máx. 2 dias"
                        else -> "$short · $minutes min livres"
                    }
                    val full = fullDayLabel(day)
                    val description = when {
                        overrideReason != null ->
                            "$full, $minutes minutos livres, não disponível, $overrideReason"

                        !meetsMinimum ->
                            "$full, $minutes minutos livres, não disponível para treino forte, precisa de 25 min"

                        fullSelection ->
                            "$full, $minutes minutos livres, não disponível, já escolheu 2 dias para treino forte"

                        selected ->
                            "$full, $minutes minutos livres, selecionado para treino forte"

                        else ->
                            "$full, $minutes minutos livres, não selecionado para treino forte"
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { if (chipEnabled) onQualityDay(day) },
                        enabled = chipEnabled,
                        leadingIcon = selectedCheck(selected),
                        label = { Text(text = label) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("day-pref-quality-${day.name}")
                            .semantics { contentDescription = description },
                        shape = RoundedCornerShape(10.dp),
                        colors = preferenceChipColors(),
                        border = preferenceChipBorder(selected = selected),
                    )
                }
            }
            if (longCandidates.any { (availableMinutes[it] ?: 0) < SessionDayRules.MIN_QUALITY_MINUTES }) {
                Text(
                    text = "Dias com menos de 25 min ficam de fora do treino forte.",
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
            }
            if (isBeginner) {
                Text(
                    text = "No seu nível, a semana pode não ter treino forte; " +
                        "a preferência fica guardada para quando houver.",
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
            }
        }

        if (mode == DayPreferenceMode.WEEK) {
            Spacer(modifier = Modifier.height(0.dp))
        }

        error?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.danger,
                modifier = Modifier
                    .testTag("day-pref-error")
                    .semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite },
            )
        }
    }
}

/** Non-color cue for the selected chip (WCAG 1.4.1); mirrors MoveSession's check. */
private fun selectedCheck(selected: Boolean): (@Composable () -> Unit)? = if (selected) {
    {
        Icon(
            imageVector = Icons.Filled.Check,
            contentDescription = null,
            modifier = Modifier.size(FilterChipDefaults.IconSize),
        )
    }
} else {
    null
}

@Composable
private fun preferenceChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = McTheme.colors.surfaceInset,
    labelColor = McTheme.colors.textSecondary,
    selectedContainerColor = McTheme.colors.accentSoft,
    selectedLabelColor = McTheme.colors.accentText,
    disabledContainerColor = McTheme.colors.surfaceInset,
    disabledLabelColor = McTheme.colors.textTertiary,
)

@Composable
private fun preferenceChipBorder(selected: Boolean) = FilterChipDefaults.filterChipBorder(
    enabled = true,
    selected = selected,
    borderColor = McTheme.colors.borderSubtle,
    selectedBorderColor = McTheme.colors.accent.copy(alpha = 0.5f),
    disabledBorderColor = McTheme.colors.borderSubtle,
    disabledSelectedBorderColor = McTheme.colors.borderSubtle,
)

private fun shortDayLabel(day: DayOfWeek): String =
    day.getDisplayName(TextStyle.SHORT, PT_BR).trimEnd('.').replaceFirstChar { it.uppercaseChar() }

private fun fullDayLabel(day: DayOfWeek): String =
    day.getDisplayName(TextStyle.FULL, PT_BR).replaceFirstChar { it.uppercaseChar() }
