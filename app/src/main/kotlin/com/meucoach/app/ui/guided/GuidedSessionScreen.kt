package com.meucoach.app.ui.guided

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meucoach.app.ui.activitydetail.workoutFeedbackUi
import com.meucoach.app.ui.today.RpeChips
import com.meucoach.app.ui.today.WorkoutFeedbackSheet
import com.meucoach.core.data.guided.GuidedPhase
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.WorkoutStep
import com.meucoach.core.model.ActivityModality
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.Locale

/**
 * Start arguments of the guided player (ADR 0100 §2.2), built by the Hoje
 * route from the day prescription and carried to the player as one saveable
 * JSON string in the host (same pattern as the Coach draft in `MeuCoachApp`):
 * the step list does not fit the simple string-route arguments the other
 * destinations use.
 */
data class GuidedStartArgs(
    val plannedSessionId: String,
    val date: LocalDate,
    val steps: List<WorkoutStep>,
    val modality: ActivityModality,
    val totalDurationMin: Int,
)

internal fun guidedStartArgsToJson(args: GuidedStartArgs): String {
    val stepsJson = JSONArray()
    args.steps.forEach { step ->
        stepsJson.put(
            JSONObject()
                .put("label", step.label)
                .put("durationSec", step.durationSec)
                .put("estimated", step.estimated),
        )
    }
    return JSONObject()
        .put("plannedSessionId", args.plannedSessionId)
        .put("date", args.date.toString())
        .put("modality", args.modality.name)
        .put("totalDurationMin", args.totalDurationMin)
        .put("steps", stepsJson)
        .toString()
}

internal fun guidedStartArgsFromJson(raw: String): GuidedStartArgs? = runCatching {
    val json = JSONObject(raw)
    val stepsJson = json.getJSONArray("steps")
    val steps = (0 until stepsJson.length()).map { index ->
        val step = stepsJson.getJSONObject(index)
        WorkoutStep(
            label = step.getString("label"),
            durationSec = step.getInt("durationSec"),
            estimated = step.optBoolean("estimated", false),
        )
    }
    GuidedStartArgs(
        plannedSessionId = json.getString("plannedSessionId"),
        date = LocalDate.parse(json.getString("date")),
        steps = steps,
        modality = ActivityModality.valueOf(json.getString("modality")),
        totalDurationMin = json.getInt("totalDurationMin"),
    )
}.getOrNull()

/**
 * Guided player entry (ADR 0100 §2): starts the session once per [args]
 * (the ViewModel reuses the persisted session when one is already running),
 * wires the stateless player to the ViewModel and pops back to Hoje when
 * the session finishes or the cancel is persisted.
 */
@Composable
fun GuidedRoute(
    args: GuidedStartArgs?,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GuidedSessionViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var cancelRequested by remember { mutableStateOf(false) }
    var popped by remember { mutableStateOf(false) }

    // The foreground keep-alive notification is the only reason to ask here:
    // once per entry into the player (API 33+), and a denial never blocks it.
    val notificationsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { /* granted or denied, the player runs the same way */ }
    LaunchedEffect(Unit) {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(args) {
        args?.let { start ->
            viewModel.start(
                plannedSessionId = start.plannedSessionId,
                date = start.date,
                steps = start.steps,
                modality = start.modality,
                totalDurationMin = start.totalDurationMin,
            )
        }
    }
    LaunchedEffect(state, cancelRequested) {
        // A Finished carrying a celebration grade holds the exit until the
        // sheet is dismissed (one-shot, ADR 0111); without a grade the pop
        // happens exactly as before.
        val finishedState = state as? GuidedUiState.Finished
        val finished = finishedState != null && finishedState.celebration == null
        // Cancel pops only once the ViewModel publishes Idle, which happens
        // after the store is cleared — never race the exit against the write.
        val cancelled = cancelRequested && state is GuidedUiState.Idle
        if ((finished || cancelled) && !popped) {
            popped = true
            onFinished()
        }
    }

    GuidedPlayerScreen(
        state = state,
        onPause = viewModel::pause,
        onResume = viewModel::resume,
        onFinishRequest = viewModel::finish,
        onDismissCelebration = {
            if (!popped) {
                popped = true
                onFinished()
            }
        },
        onCancel = {
            viewModel.cancel()
            cancelRequested = true
        },
        cuesEnabled = (state as? GuidedUiState.Active)?.snapshot?.cuesEnabled ?: false,
        onCuesEnabledChange = viewModel::setCuesEnabled,
        modifier = modifier,
    )
}

/**
 * Stateless guided player (ADR 0100 §2.4): current step, net time, step
 * remaining, pause/resume, finish (RPE dialog) and cancel (confirmation).
 * No GPS is measured here — the caption says so honestly (ADR 0100 §2.4).
 */
@Composable
fun GuidedPlayerScreen(
    state: GuidedUiState,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinishRequest: (Int) -> Unit,
    onCancel: () -> Unit,
    onDismissCelebration: () -> Unit = {},
    cuesEnabled: Boolean = false,
    onCuesEnabledChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    when (state) {
        GuidedUiState.Idle -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(colors.background)
                    .statusBarsPadding()
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Nenhuma sessão guiada em andamento.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.testTag("guided-idle"),
                )
            }
        }

        is GuidedUiState.Finished -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(colors.background)
                    .statusBarsPadding()
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Sessão concluída.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.testTag("guided-finished"),
                )
            }
            // One-shot celebration (ADR 0111): the grade arrives armed in
            // the Finished state; dismissing the sheet is the exit the
            // host performs (GuidedRoute), so a recomposition never re-arms
            // it and a guided execution has no run to open.
            state.celebration?.let { celebration ->
                val celebrationUi = remember(celebration, state.execution.modality) {
                    workoutFeedbackUi(
                        feedback = celebration,
                        isTreadmill = state.execution.modality == ActivityModality.TREADMILL,
                    )
                }
                if (celebrationUi.showStarsCard) {
                    WorkoutFeedbackSheet(
                        feedback = celebrationUi,
                        onDismiss = onDismissCelebration,
                    )
                } else {
                    // A grade with no card to show must never hold the exit.
                    LaunchedEffect(celebration) { onDismissCelebration() }
                }
            }
        }

        is GuidedUiState.Active -> {
            val currentStep = state.steps.getOrNull(state.currentStepIndex)
            val stepDurationSec = currentStep?.durationSec ?: 0
            val stepProgressPercent = if (stepDurationSec > 0) {
                (state.stepElapsedSec * 100 / stepDurationSec).coerceIn(0, 100)
            } else {
                0
            }
            var finishOpen by remember { mutableStateOf(false) }
            var cancelOpen by remember { mutableStateOf(false) }
            var selectedRpe by remember { mutableStateOf<Int?>(null) }

            Column(
                modifier = modifier
                    .fillMaxSize()
                    .background(colors.background)
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = if (state.phase == GuidedPhase.RUNNING) "Em andamento" else "Pausado",
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                    modifier = Modifier.testTag("guided-phase"),
                )
                Text(
                    text = currentStep?.label ?: "Sessão guiada",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                    modifier = Modifier.testTag("guided-step-label"),
                )
                if (currentStep?.estimated == true) {
                    Text(
                        text = "Tempo estimado — guie-se pela distância do relógio ou da esteira.",
                        style = McTextStyles.caption,
                        color = colors.textTertiary,
                        modifier = Modifier.testTag("guided-step-estimated"),
                    )
                }
                Text(
                    text = formatGuidedTime(state.netElapsedSec),
                    style = McTextStyles.metricHero,
                    color = colors.textPrimary,
                    modifier = Modifier.testTag("guided-net-time"),
                )
                Text(
                    text = "Restam ${formatGuidedTime(state.stepRemainingSec)} no passo atual",
                    style = McTextStyles.metricSmall,
                    color = colors.textSecondary,
                    modifier = Modifier.testTag("guided-step-remaining"),
                )
                Text(
                    text = "Passo ${state.currentStepIndex + 1} de ${state.steps.size} " +
                        "· $stepProgressPercent% do passo",
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                    modifier = Modifier.testTag("guided-step-progress"),
                )
                Text(
                    text = "Sem GPS — distância não medida.",
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                    modifier = Modifier.testTag("guided-no-gps"),
                )
                GuidedCuesToggle(
                    checked = cuesEnabled,
                    onCheckedChange = onCuesEnabledChange,
                )
                state.errorMessage?.let { message ->
                    Text(
                        text = message,
                        style = McTextStyles.caption,
                        color = colors.danger,
                        modifier = Modifier.testTag("guided-error"),
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (state.phase == GuidedPhase.RUNNING) {
                    McPrimaryButton(
                        text = "Pausar",
                        onClick = onPause,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guided-pause"),
                    )
                } else {
                    McPrimaryButton(
                        text = "Retomar",
                        onClick = onResume,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guided-resume"),
                    )
                }
                McSecondaryButton(
                    text = "Encerrar",
                    onClick = { finishOpen = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("guided-finish"),
                )
                McTextButton(
                    text = "Cancelar",
                    onClick = { cancelOpen = true },
                    trailingArrow = false,
                    contentColor = colors.textSecondary,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("guided-cancel"),
                )
            }

            if (finishOpen) {
                AlertDialog(
                    onDismissRequest = { finishOpen = false },
                    modifier = Modifier.testTag("guided-finish-dialog"),
                    title = { Text(text = "Encerrar treino") },
                    text = {
                        Column {
                            Text(
                                text = "Como foi o esforço percebido?",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            RpeChips(
                                selected = selectedRpe,
                                onSelect = { value -> selectedRpe = value },
                                tagPrefix = "guided-rpe",
                            )
                        }
                    },
                    confirmButton = {
                        McTextButton(
                            text = "Concluir",
                            onClick = {
                                selectedRpe?.let { rpe ->
                                    finishOpen = false
                                    onFinishRequest(rpe)
                                }
                            },
                            trailingArrow = false,
                            enabled = selectedRpe != null,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("guided-rpe-confirm"),
                        )
                    },
                    dismissButton = {
                        McTextButton(
                            text = "Voltar",
                            onClick = { finishOpen = false },
                            trailingArrow = false,
                            contentColor = colors.textSecondary,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("guided-rpe-dismiss"),
                        )
                    },
                )
            }

            if (cancelOpen) {
                AlertDialog(
                    onDismissRequest = { cancelOpen = false },
                    modifier = Modifier.testTag("guided-cancel-dialog"),
                    title = { Text(text = "Cancelar sessão guiada?") },
                    text = {
                        Text(
                            text = "Cancelar descarta o tempo já decorrido e não conclui " +
                                "nenhum treino. A sessão continua planejada.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    },
                    confirmButton = {
                        McTextButton(
                            text = "Cancelar sessão",
                            onClick = {
                                cancelOpen = false
                                onCancel()
                            },
                            trailingArrow = false,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("guided-cancel-confirm"),
                        )
                    },
                    dismissButton = {
                        McTextButton(
                            text = "Voltar",
                            onClick = { cancelOpen = false },
                            trailingArrow = false,
                            contentColor = colors.textSecondary,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("guided-cancel-dismiss"),
                        )
                    },
                )
            }
        }
    }
}

/**
 * Same switch pattern as the treadmill toggle of `NextWorkoutCard`:
 * merged semantics, `Role.Switch`, 48 dp target, accent track.
 */
@Composable
private fun GuidedCuesToggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = McTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .semantics(mergeDescendants = true) {}
            .testTag("guided-cues-toggle")
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Cues táteis ao trocar de passo",
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Um pulso curto na virada de passo e ao concluir a sessão.",
                style = McTextStyles.caption,
                color = colors.textSecondary,
                modifier = Modifier.testTag("guided-cues-helper"),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onAccent,
                checkedTrackColor = colors.accent,
                uncheckedThumbColor = colors.textTertiary,
                uncheckedTrackColor = colors.surfaceInset,
            ),
        )
    }
}

private fun formatGuidedTime(totalSec: Int): String {
    val seconds = totalSec.coerceAtLeast(0)
    val hours = seconds / 3_600
    val minutes = seconds % 3_600 / 60
    val remaining = seconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, remaining)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, remaining)
    }
}
