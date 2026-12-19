package com.meucoach.app.ui.calibration

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meucoach.app.ui.common.DateMask
import com.meucoach.app.ui.common.DateVisualTransformation
import com.meucoach.app.ui.common.TargetTimeField
import com.meucoach.app.ui.common.convert
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.component.McStat
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.calibration.CalibrationCalculator
import com.meucoach.core.domain.calibration.CalibrationResult
import com.meucoach.core.domain.calibration.CalibrationTier
import com.meucoach.core.domain.calibration.CalibrationWarning
import com.meucoach.core.domain.prescription.InitialExperienceSuggester
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Experience
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu")

@Composable
fun CalibrationScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CalibrationViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.isSaved) {
        if (state.isSaved) {
            viewModel.consumeSaved()
            onSaved()
        }
    }

    CalibrationContent(
        state = state,
        onUpdate = viewModel::update,
        onCalculate = viewModel::calculate,
        onSave = viewModel::save,
        onEstimate = viewModel::estimateFromTraining,
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
internal fun CalibrationContent(
    state: CalibrationUiState,
    onUpdate: ((CalibrationForm) -> CalibrationForm) -> Unit,
    onCalculate: () -> Unit,
    onSave: () -> Unit,
    onEstimate: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        if (state.isLoading) {
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(24.dp),
                color = colors.accent,
                strokeWidth = 2.dp,
            )
            return@Box
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 20.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Voltar",
                        tint = colors.textPrimary,
                    )
                }
                Text(text = "CALIBRAÇÃO", style = McTextStyles.overline, color = colors.textTertiary)
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .testTag("calibration-list"),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (state.isStartToRun) {
                    item {
                        McCard(
                            variant = McCardVariant.INSET,
                            modifier = Modifier.testTag("calibration-start-gate"),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "A calibração vem depois do Começo",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = "Por enquanto, o esforço e o tempo são o seu alvo; não há " +
                                        "pace ou FC inventados. O teste de 30 min só entra depois da " +
                                        "formatura (25 min contínuos ou 12 semanas).",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary,
                                )
                                McSecondaryButton(
                                    text = "Voltar",
                                    onClick = onBack,
                                    modifier = Modifier.height(48.dp),
                                )
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Seu limite de esforço",
                            style = MaterialTheme.typography.headlineLarge,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "Use uma prova ou um teste de 30 min recente. " +
                                "Sem isso, o app estima pelos seus treinos — e não inventa resultado " +
                                "quando não há dados.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                        if (state.outdoorEfforts > 0) {
                            val label = if (state.outdoorEfforts == 1) {
                                "1 treino recente na rua"
                            } else {
                                "${state.outdoorEfforts} treinos recentes na rua"
                            }
                            Text(
                                text = "$label com FC e ritmo disponíveis para a estimativa.",
                                style = McTextStyles.caption,
                                color = colors.textTertiary,
                            )
                        }
                        modalityExclusionText(
                            treadmill = state.excludedTreadmillEfforts,
                            unknown = state.excludedUnknownEfforts,
                        )?.let { exclusion ->
                            Text(
                                text = exclusion,
                                style = McTextStyles.caption,
                                color = colors.textTertiary,
                            )
                        }
                        structuredExclusionText(state.excludedStructuredEfforts)?.let { exclusion ->
                            Text(
                                text = exclusion,
                                style = McTextStyles.caption,
                                color = colors.textTertiary,
                                modifier = Modifier.testTag("calibration-structured-exclusions"),
                            )
                        }
                    }
                }
                state.prefilledFrom?.let { candidate ->
                    item {
                        McCard(
                            variant = McCardVariant.INSET,
                            modifier = Modifier.testTag("calibration-prefill"),
                        ) {
                            Text(
                                text = "Dados da corrida",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                            )
                            structuredPrefillWarning(candidate.linkedSession)?.let { warning ->
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = warning,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.warning,
                                    modifier = Modifier.testTag("calibration-prefill-structured"),
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Preenchido com a corrida de " +
                                    "${candidate.date.format(DATE)} · " +
                                    "${CalibrationFormValidator.formatTime(candidate.durationSec)} · " +
                                    "${candidate.averageHeartRate} bpm de FC média.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Confirme se foi um esforço máximo e contínuo de 25 a 35 min. " +
                                    "Se foi um treino leve ou com pausas, não salve: o valor sairia subestimado.",
                                style = McTextStyles.caption,
                                color = colors.textTertiary,
                            )
                        }
                    }
                }
                item {
                    McCard {
                        CalibrationField(
                            label = "Distância",
                            value = state.form.distanceKm,
                            onValueChange = { value -> onUpdate { it.copy(distanceKm = value) } },
                            suffix = "km",
                            keyboardType = KeyboardType.Decimal,
                            error = state.errors.distance,
                        )
                        TargetTimeField(
                            label = "Tempo",
                            parts = state.form.timeParts,
                            unit = state.form.timeUnit,
                            onPartsChange = { parts -> onUpdate { it.copy(timeParts = parts) } },
                            onUnitChange = { unit ->
                                onUpdate {
                                    it.copy(
                                        timeParts = it.timeParts.convert(it.timeUnit, unit),
                                        timeUnit = unit,
                                    )
                                }
                            },
                            tagPrefix = "calibration-time",
                            error = state.errors.time,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                        CalibrationField(
                            label = "Data",
                            value = state.form.date,
                            onValueChange = { value -> onUpdate { it.copy(date = DateMask.digits(value)) } },
                            placeholder = "dd/mm/aaaa",
                            keyboardType = KeyboardType.Number,
                            visualTransformation = DateVisualTransformation,
                            error = state.errors.date,
                            testTag = "calibration-date",
                        )
                        CalibrationField(
                            label = "FC média do esforço (opcional)",
                            value = state.form.averageHeartRate,
                            onValueChange = { value -> onUpdate { it.copy(averageHeartRate = value) } },
                            suffix = "bpm",
                            keyboardType = KeyboardType.Number,
                            error = state.errors.heartRate,
                        )
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        McPrimaryButton(
                            text = "Calcular",
                            onClick = onCalculate,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (state.outdoorEfforts >= CalibrationCalculator.MIN_TIER_B_EFFORTS) {
                            McSecondaryButton(
                                text = "Estimar pelos meus treinos",
                                onClick = onEstimate,
                                enabled = !state.isSaving,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("calibration-estimate"),
                            )
                            Text(
                                text = "Sem prova recente, a estimativa usa seu melhor treino sustentado " +
                                    "de 20–35 min com FC e ritmo — só da rua; esteira e treinos sem " +
                                    "modalidade ficam de fora.",
                                style = McTextStyles.caption,
                                color = colors.textTertiary,
                            )
                        }
                    }
                }
                state.result?.let { result ->
                    item { CalibrationResultCard(result) }
                    levelSuggestion(state)?.let { suggestion ->
                        item {
                            McCard(
                                variant = McCardVariant.INSET,
                                modifier = Modifier.testTag("calibration-level-suggestion"),
                            ) {
                                Text(
                                    text = "Nível sugerido: Intermediário",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = suggestion.reason +
                                        " Troque em Perfil quando quiser; a mudança participa da revisão da semana.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary,
                                )
                            }
                        }
                    }
                    item {
                        val canSave = result.vdot != null || result.lthr != null || result.thresholdPace != null
                        if (canSave) {
                            McPrimaryButton(
                                text = if (state.isSaving) "Salvando..." else "Salvar no perfil",
                                onClick = onSave,
                                enabled = !state.isSaving,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("calibration-save"),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalibrationResultCard(result: CalibrationResult) {
    val colors = McTheme.colors
    McCard(variant = McCardVariant.ELEVATED) {
        Text(
            text = tierLabel(result),
            style = McTextStyles.overline,
            color = colors.accentText,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Resultado",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = confidenceLabel(result.confidence),
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
        if (result.tier == CalibrationTier.B && result.hasEstimate) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Estimativa pelo seu melhor treino sustentado; " +
                    "confirme com um teste de 30 min.",
                style = McTextStyles.caption,
                color = colors.textTertiary,
            )
        }
        structuredExclusionText(result.excludedStructuredEfforts)?.let { exclusion ->
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = exclusion,
                style = McTextStyles.caption,
                color = colors.textTertiary,
                modifier = Modifier.testTag("calibration-result-structured-exclusions"),
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            McStat(
                label = "Aptidão",
                value = result.vdot?.let { String.format(PT_BR, "%.1f", it) } ?: "—",
                modifier = Modifier.weight(1f),
            )
            McStat(
                label = "FC no limite",
                value = result.lthr?.toString() ?: "—",
                unit = if (result.lthr != null) "bpm" else null,
                modifier = Modifier.weight(1f),
            )
            McStat(
                label = "Ritmo",
                value = result.thresholdPace?.format() ?: "—",
                unit = if (result.thresholdPace != null) "/km" else null,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = result.recommendation,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
        result.warnings.forEach { warning ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "• ${warningLabel(warning)}",
                style = McTextStyles.caption,
                color = if (warning == CalibrationWarning.MAX_HEART_RATE_INCONSISTENT) {
                    colors.warning
                } else {
                    colors.textTertiary
                },
            )
        }
    }
}

@Composable
private fun CalibrationField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    suffix: String? = null,
    keyboardType: KeyboardType = KeyboardType.Ascii,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    error: String? = null,
    testTag: String? = null,
) {
    val colors = McTheme.colors
    Column(modifier = modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
            label = { Text(text = label) },
            placeholder = if (placeholder != null) {
                { Text(text = placeholder) }
            } else {
                null
            },
            suffix = if (suffix != null) {
                { Text(text = suffix) }
            } else {
                null
            },
            singleLine = true,
            isError = error != null,
            visualTransformation = visualTransformation,
            supportingText = if (error != null) {
                { Text(text = error) }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.accent,
                unfocusedBorderColor = colors.borderStrong,
                focusedLabelColor = colors.accentText,
                unfocusedLabelColor = colors.textTertiary,
                cursorColor = colors.accent,
                errorBorderColor = colors.danger,
                errorLabelColor = colors.danger,
                errorSupportingTextColor = colors.danger,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
            ),
        )
    }
}

private fun tierLabel(result: CalibrationResult): String = when (result.tier) {
    CalibrationTier.A -> "CALIBRAÇÃO POR PROVA RECENTE"

    CalibrationTier.B -> if (result.hasEstimate) {
        "ESTIMATIVA PELOS SEUS TREINOS"
    } else {
        "TREINOS RECENTES SEM ESTIMATIVA"
    }

    CalibrationTier.C -> "BASE INICIAL"
}

private val CalibrationResult.hasEstimate: Boolean
    get() = vdot != null || lthr != null || thresholdPace != null

private fun confidenceLabel(confidence: DataConfidence): String = when (confidence) {
    DataConfidence.HIGH -> "Confiança alta"
    DataConfidence.MEDIUM -> "Confiança média"
    DataConfidence.LOW -> "Confiança baixa"
}

private fun warningLabel(warning: CalibrationWarning): String = when (warning) {
    CalibrationWarning.MAX_HEART_RATE_INCONSISTENT ->
        "A FC máxima informada parece baixa para este esforço; priorize a FC no limite."

    CalibrationWarning.NO_RECENT_PERFORMANCE ->
        "Sem performance recente. Faça um teste de 30 min para calibrar."

    CalibrationWarning.NO_EFFORT_HEART_RATE ->
        "Sem FC média do esforço, a FC no limite não foi estimada."

    CalibrationWarning.PERFORMANCE_DURATION_OUT_OF_RANGE ->
        "A performance está fora da faixa válida (1–100 km, 8–180 min)."

    CalibrationWarning.NO_SUSTAINED_EFFORT ->
        "Nenhum treino contínuo recente de 20–35 min com FC pôde estimar o limite; " +
            "treinos planejados de qualidade ou longão ficam fora. Faça um teste de 30 min."

    CalibrationWarning.EFFORT_PACE_OUT_OF_RANGE ->
        "O treino sustentado tem ritmo fora da faixa válida; nada foi estimado."
}

private val PT_BR = Locale.forLanguageTag("pt-BR")

internal fun levelSuggestion(state: CalibrationUiState): InitialExperienceSuggester.Suggestion? {
    val result = state.result ?: return null
    val profile = state.profile ?: return null
    if (profile.experience != Experience.BEGINNER) return null
    val hasVdot = result.vdot != null
    if (!hasVdot) return null
    if (result.tier != CalibrationTier.A && result.tier != CalibrationTier.B) return null
    return InitialExperienceSuggester.suggest(profile.experience, coldStartValid = true)
}
