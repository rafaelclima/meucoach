package com.meucoach.app.ui.today

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme

/**
 * Hourly forecast for the target local day (ADR 0079, read-only context).
 *
 * The sheet never changes the prescription: the highlighted row is the hour
 * the card and the engine already use. Missing values render as "—".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherHourlySheet(forecast: TodayWeatherUi.Forecast, onDismiss: () -> Unit) {
    val colors = McTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        modifier = Modifier.testTag("today-weather-hourly-sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "Previsão hora a hora",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = "Destaque na hora do treino (${forecast.targetHourLabel}). " +
                    "Só contexto: outro horário não muda o treino.",
                style = McTextStyles.caption,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            if (forecast.hours.isEmpty()) {
                Text(
                    text = "Sem horas para este dia.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.testTag("today-weather-hourly-empty"),
                )
            } else {
                forecast.hours.forEach { hour ->
                    WeatherHourRow(hour = hour)
                    McDivider()
                }
            }
            Text(
                text = forecast.sourceLine,
                style = McTextStyles.caption,
                color = colors.textSecondary,
                modifier = Modifier.testTag("today-weather-hourly-source"),
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun WeatherHourRow(hour: WeatherHourUi) {
    val colors = McTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("today-weather-hour-row-${hour.hourLabel}")
            .semantics(mergeDescendants = true) {
                contentDescription = hour.rowAccessibilityLabel
            },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = hour.hourLabel,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            modifier = Modifier.weight(0.7f),
        )
        Text(
            text = hour.line.substringAfter(" · ", hour.line),
            style = MaterialTheme.typography.bodyMedium,
            color = if (hour.isTarget) colors.textPrimary else colors.textSecondary,
            modifier = Modifier.weight(2f),
        )
        if (hour.isTarget) {
            Text(
                text = "treino",
                style = McTextStyles.caption,
                color = colors.accentText,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}
