package com.meucoach.app.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.component.McConfidenceBadge
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.GoalAlignment
import com.meucoach.core.domain.prescription.GoalGap
import com.meucoach.core.domain.prescription.RacePaceResolver
import com.meucoach.core.domain.race.RacePrediction
import com.meucoach.core.domain.race.RacePredictionResult
import com.meucoach.core.domain.race.RacePredictionUnavailable
import com.meucoach.core.model.DataConfidence
import kotlin.math.abs

/**
 * VDOT/Riegel race prediction (ADR 0036).
 *
 * It is a reference next to the declared goal, never a prescribed pace or a
 * promise. The block says why a prediction is absent instead of inventing one.
 * When [goalSec] is present it also shows the explicit gap between the goal and
 * the current prediction (FR-411).
 */
@Composable
internal fun RacePredictionBlock(result: RacePredictionResult, goalSec: Int? = null, modifier: Modifier = Modifier) {
    val colors = McTheme.colors
    Column(modifier = modifier.testTag("race-prediction")) {
        Text(
            text = "PREVISÃO DE REFERÊNCIA",
            style = McTextStyles.overline,
            color = colors.textTertiary,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(6.dp))
        when (result) {
            is RacePredictionResult.Available -> PredictionContent(result.prediction, goalSec)

            is RacePredictionResult.Unavailable -> Text(
                text = unavailableLabel(result.reason),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                modifier = Modifier.testTag("race-prediction-unavailable"),
            )
        }
    }
}

@Composable
private fun PredictionContent(prediction: RacePrediction, goalSec: Int?) {
    val colors = McTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "Tempo previsto",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
        Text(
            text = raceTargetTimeLabel(prediction.predictedSec).orEmpty(),
            style = McTextStyles.metricSmall,
            color = colors.textPrimary,
            modifier = Modifier.testTag("race-prediction-time"),
        )
    }
    Spacer(modifier = Modifier.height(4.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "Faixa estimada",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
        Text(
            text = "${raceTargetTimeLabel(prediction.rangeSec.first)}–" +
                raceTargetTimeLabel(prediction.rangeSec.last),
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = colors.textPrimary,
            modifier = Modifier.testTag("race-prediction-range"),
        )
    }
    val gap = goalSec?.let { RacePaceResolver.goalGap(it, prediction) }
    if (gap != null) {
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Meta × previsão",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                modifier = Modifier.testTag("race-prediction-gap-label"),
            )
            Text(
                text = goalGapLabel(gap),
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = colors.textPrimary,
                textAlign = TextAlign.End,
                modifier = Modifier
                    .weight(1f)
                    .testTag("race-prediction-gap"),
            )
        }
        Text(
            text = "O ritmo do plano usa a previsão, não a meta.",
            style = McTextStyles.caption,
            color = colors.textTertiary,
            modifier = Modifier.testTag("race-prediction-gap-note"),
        )
    }
    Spacer(modifier = Modifier.height(12.dp))
    McConfidenceBadge(
        confidence = prediction.confidence,
        modifier = Modifier.testTag("race-prediction-confidence"),
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = sourceLabel(prediction.confidence),
        style = McTextStyles.caption,
        color = colors.textTertiary,
    )
    if (prediction.usedRiegel) {
        Text(
            text = "A faixa também considera a sua forma recente, não só a meta.",
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
    }
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = "Previsão de referência, não prescrição nem garantia.",
        style = McTextStyles.caption,
        color = colors.textTertiary,
    )
}

private fun goalGapLabel(gap: GoalGap): String {
    val percent = abs(gap.percent)
    return when (gap.alignment) {
        GoalAlignment.AMBITIOUS -> "meta $percent% mais rápida · ambiciosa"

        GoalAlignment.CONSERVATIVE -> "meta $percent% mais lenta"

        GoalAlignment.ALIGNED -> when {
            gap.percent == 0 -> "meta dentro da sua previsão atual"
            gap.percent < 0 -> "meta $percent% mais rápida · alinhada"
            else -> "meta $percent% mais lenta · alinhada"
        }
    }
}

private fun sourceLabel(confidence: DataConfidence): String = when (confidence) {
    DataConfidence.HIGH -> "Baseada na sua prova ou teste recente."
    DataConfidence.MEDIUM -> "Estimativa pelos seus treinos; confirme com um teste de 30 min."
    DataConfidence.LOW -> "Sem calibração recente."
}

private fun unavailableLabel(reason: RacePredictionUnavailable): String = when (reason) {
    RacePredictionUnavailable.NO_VDOT ->
        "Sem previsão: calibre com uma prova, um teste de 30 min ou pelos treinos."

    RacePredictionUnavailable.STALE_CALIBRATION ->
        "Sem previsão: calibração desatualizada; recalibre para atualizar."

    RacePredictionUnavailable.LOW_CONFIDENCE ->
        "Sem previsão: recalibre para registrar a origem da calibração."
}
