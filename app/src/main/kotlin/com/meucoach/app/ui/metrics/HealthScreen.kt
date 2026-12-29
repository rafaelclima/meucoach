package com.meucoach.app.ui.metrics

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meucoach.app.R
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.ui.common.healthConnectLastSyncLabel
import com.meucoach.app.ui.common.healthConnectPermissionRows
import com.meucoach.app.ui.common.healthConnectStatusLabel
import com.meucoach.app.ui.common.isHealthConnectConnected
import com.meucoach.app.ui.firstrun.FirstRunTipCard
import com.meucoach.core.data.health.HealthConnectStatus
import com.meucoach.core.designsystem.component.LocalBottomBarClearance
import com.meucoach.core.designsystem.component.McCallout
import com.meucoach.core.designsystem.component.McCalloutTone
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McErrorState
import com.meucoach.core.designsystem.component.McPill
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.component.McSectionHeader
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import java.time.LocalDate

@Composable
fun HealthScreen(
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    viewModel: MetricsImportViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val healthViewModel: HealthConnectViewModel = hiltViewModel()
    val healthState by healthViewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.refreshToday()
        healthViewModel.refresh()
        onPauseOrDispose { }
    }
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let(viewModel::import) },
    )
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract(),
        onResult = { healthViewModel.onPermissionsResult() },
    )
    val exercisePermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract(),
        onResult = { healthViewModel.onExercisePermissionsResult() },
    )

    HealthContent(
        state = state,
        healthState = healthState,
        onPick = { launcher.launch(CSV_MIME_TYPES) },
        onAuthorize = { permissionLauncher.launch(healthState.requiredPermissions) },
        onAuthorizeExercises = { exercisePermissionLauncher.launch(healthState.exerciseRequiredPermissions) },
        onAuthorizeHistory = { exercisePermissionLauncher.launch(setOf(healthState.historyPermission)) },
        onSyncExercises = healthViewModel::syncExercises,
        onExerciseEnabledChange = healthViewModel::setExerciseImportEnabled,
        onSync = healthViewModel::sync,
        onInstallHealthConnect = { openHealthConnectStore(context) },
        onOpenHealthConnect = { openHealthConnectSettings(context) },
        onWindowSelected = viewModel::selectWindow,
        onBack = onBack,
        today = state.today,
        modifier = modifier,
    )
}

@Composable
internal fun HealthContent(
    state: MetricsImportUiState,
    onPick: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    healthState: HealthConnectUiState = HealthConnectUiState(),
    onAuthorize: () -> Unit = {},
    onAuthorizeExercises: () -> Unit = {},
    onAuthorizeHistory: () -> Unit = {},
    onSyncExercises: () -> Unit = {},
    onExerciseEnabledChange: (Boolean) -> Unit = {},
    onSync: () -> Unit = {},
    onInstallHealthConnect: () -> Unit = {},
    onOpenHealthConnect: () -> Unit = {},
    onWindowSelected: (Int) -> Unit = {},
    today: LocalDate? = null,
) {
    val colors = McTheme.colors
    val bottomBarClearance = LocalBottomBarClearance.current
    val effectiveToday = today ?: state.today ?: state.trends.endDate
    val connected = isHealthConnectConnected(healthState.status, healthState.hasPermissions)
    val latestDate = state.latestMetricDate ?: state.trends.latestDate
    val freshnessCaption = healthState.now?.let { now ->
        healthConnectLastSyncLabel(healthState.lastSyncedAt, now, healthState.zone)
    }
    val showFreshnessCallout = connected &&
        (healthState.isSyncing || latestDate?.isBefore(effectiveToday) == true)
    val showFreshnessCaption = !showFreshnessCallout &&
        latestDate == effectiveToday &&
        freshnessCaption != null
    val hasFeedback = healthState.loadError != null ||
        healthState.message != null ||
        healthState.lastError != null ||
        healthState.exerciseMessage != null ||
        state.message != null
    val sourcesFirst = !connected || !state.trends.hasData
    val sourcesCallbacks = HealthSourcesCallbacks(
        onPick = onPick,
        onAuthorize = onAuthorize,
        onAuthorizeExercises = onAuthorizeExercises,
        onAuthorizeHistory = onAuthorizeHistory,
        onSyncExercises = onSyncExercises,
        onExerciseEnabledChange = onExerciseEnabledChange,
        onSync = onSync,
        onInstall = onInstallHealthConnect,
        onOpenHealthConnect = onOpenHealthConnect,
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = if (onBack == null) 20.dp else 8.dp, end = 20.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                onBack?.let { back ->
                    IconButton(onClick = back) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Voltar",
                            tint = colors.textPrimary,
                        )
                    }
                }
                Text(text = "SAÚDE", style = McTextStyles.overline, color = colors.textTertiary)
            }

            LazyColumn(
                modifier = Modifier.testTag("metrics-import-list"),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 8.dp,
                    bottom = 24.dp + bottomBarClearance,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(key = "health-header") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Seus dados de saúde",
                            style = MaterialTheme.typography.headlineLarge,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "Sono, recuperação e oxigenação dos últimos dias. O coach usa " +
                                "esses sinais na prontidão e no treino de hoje.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                }
                if (healthState.showConnectedTip) {
                    item(key = "health-connected-tip") {
                        FirstRunTipCard(
                            tipId = FirstRunTipIds.HEALTH_CONNECTED,
                            title = stringResource(R.string.tour_tip_health_connected_title),
                            body = stringResource(R.string.tour_tip_health_connected_body),
                        )
                    }
                }
                if (hasFeedback) {
                    item(key = "health-feedback") {
                        HealthFeedbackSlot(
                            state = state,
                            healthState = healthState,
                            onSync = onSync,
                            onAuthorize = onAuthorize,
                            onSyncExercises = onSyncExercises,
                        )
                    }
                }
                if (showFreshnessCallout) {
                    item(key = "health-freshness") {
                        HealthFreshnessCallout(
                            syncing = healthState.isSyncing,
                            onSync = onSync,
                        )
                    }
                } else if (showFreshnessCaption) {
                    item(key = "health-freshness-caption") {
                        Text(
                            text = freshnessCaption,
                            style = McTextStyles.caption,
                            color = colors.textTertiary,
                            modifier = Modifier.testTag("health-freshness-caption"),
                        )
                    }
                }
                if (sourcesFirst) {
                    healthSourcesItems(
                        state = state,
                        healthState = healthState,
                        callbacks = sourcesCallbacks,
                    )
                }
                healthMetricsItems(
                    trends = state.trends,
                    windowDays = state.windowDays,
                    onWindowSelected = onWindowSelected,
                    isLoaded = state.isLoaded,
                )
                if (!sourcesFirst) {
                    healthSourcesItems(
                        state = state,
                        healthState = healthState,
                        callbacks = sourcesCallbacks,
                    )
                }
                item(key = "health-saved") {
                    Text(
                        text = if (state.storedDays == 0) {
                            "Nenhum dia salvo ainda."
                        } else {
                            "${state.storedDays} dias de sono e recuperação · última em " +
                                (state.latestMetricDate?.format(DATE_FORMAT) ?: "—")
                        },
                        style = McTextStyles.caption,
                        color = colors.textSecondary,
                        modifier = Modifier.testTag("health-saved-line"),
                    )
                }
            }
        }
    }
}

/**
 * The single feedback slot below the header. Priority: the Health Connect
 * load/sync error (retry re-authorizes when a permission is missing, syncs
 * otherwise), the manual sync message, the last background error, the
 * exercise sync message and finally the CSV import message. Inline copies
 * inside the source cards were removed so each message shows exactly once.
 */
@Composable
private fun HealthFeedbackSlot(
    state: MetricsImportUiState,
    healthState: HealthConnectUiState,
    onSync: () -> Unit,
    onAuthorize: () -> Unit,
    onSyncExercises: () -> Unit,
) {
    val hcError = healthState.loadError
    val hcMessage = healthState.message
    val hcLastError = healthState.lastError
    val exerciseMessage = healthState.exerciseMessage
    val importMessage = state.message
    val missingPermission = !healthState.hasPermissions
    when {
        hcError != null -> McErrorState(
            message = hcError,
            modifier = Modifier.testTag("health-feedback"),
            actionLabel = if (missingPermission) "Autorizar" else "Tentar de novo",
            onAction = if (missingPermission) onAuthorize else onSync,
            actionModifier = Modifier.testTag("health-feedback-retry"),
        )

        hcMessage != null -> McCallout(
            title = hcMessage,
            tone = McCalloutTone.INFO,
            modifier = Modifier.testTag("health-feedback"),
        )

        hcLastError != null -> McErrorState(
            message = hcLastError,
            modifier = Modifier.testTag("health-feedback"),
            actionLabel = if (missingPermission) "Autorizar" else "Tentar de novo",
            onAction = if (missingPermission) onAuthorize else onSync,
            actionModifier = Modifier.testTag("health-feedback-retry"),
        )

        exerciseMessage != null -> McCallout(
            title = exerciseMessage,
            tone = McCalloutTone.INFO,
            modifier = Modifier.testTag("health-feedback"),
            action = {
                McSecondaryButton(
                    text = "Sincronizar corridas",
                    onClick = onSyncExercises,
                    modifier = Modifier.testTag("health-feedback-sync-exercises"),
                )
            },
        )

        importMessage != null -> McCallout(
            title = importMessage,
            body = if (state.duplicateDates > 0) {
                "${state.duplicateDates} datas duplicadas; a última linha venceu."
            } else {
                null
            },
            tone = if (state.errors.isEmpty()) McCalloutTone.SUCCESS else McCalloutTone.WARNING,
            modifier = Modifier.testTag("health-feedback"),
        )
    }
}

@Composable
private fun HealthFreshnessCallout(syncing: Boolean, onSync: () -> Unit) {
    McCallout(
        title = if (syncing) "Sincronizando..." else "Os dados de hoje ainda não chegaram",
        body = if (syncing) {
            "Buscando os dados mais recentes no Health Connect."
        } else {
            "O app já atualiza sozinho ao abrir. Se o relógio ainda não sincronizou com o " +
                "Health Connect, os dados aparecem na próxima atualização."
        },
        tone = if (syncing) McCalloutTone.INFO else McCalloutTone.WARNING,
        modifier = Modifier.testTag("health-freshness"),
        action = {
            McSecondaryButton(
                text = "Atualizar agora",
                onClick = onSync,
                enabled = !syncing,
                loading = syncing,
                modifier = Modifier.testTag("health-freshness-sync"),
            )
        },
    )
}

private data class HealthSourcesCallbacks(
    val onPick: () -> Unit,
    val onAuthorize: () -> Unit,
    val onAuthorizeExercises: () -> Unit,
    val onAuthorizeHistory: () -> Unit,
    val onSyncExercises: () -> Unit,
    val onExerciseEnabledChange: (Boolean) -> Unit,
    val onSync: () -> Unit,
    val onInstall: () -> Unit,
    val onOpenHealthConnect: () -> Unit,
)

private fun LazyListScope.healthSourcesItems(
    state: MetricsImportUiState,
    healthState: HealthConnectUiState,
    callbacks: HealthSourcesCallbacks,
) {
    item(key = "health-sources-header") {
        McSectionHeader(title = "Fontes de dados")
    }
    item(key = "health-connect") {
        HealthConnectContent(
            state = healthState,
            storedDays = state.storedDays,
            onAuthorize = callbacks.onAuthorize,
            onSync = callbacks.onSync,
            onInstall = callbacks.onInstall,
            onOpenHealthConnect = callbacks.onOpenHealthConnect,
        )
    }
    item(key = "health-exercises") {
        ExerciseImportCard(
            state = healthState,
            onEnabledChange = callbacks.onExerciseEnabledChange,
            onAuthorizeExercises = callbacks.onAuthorizeExercises,
            onAuthorizeHistory = callbacks.onAuthorizeHistory,
            onSyncExercises = callbacks.onSyncExercises,
        )
    }
    item(key = "health-csv") {
        CsvImportCard(state = state, onPick = callbacks.onPick)
    }
}

@Composable
private fun CsvImportCard(state: MetricsImportUiState, onPick: () -> Unit) {
    val colors = McTheme.colors
    var showCsvFormat by remember { mutableStateOf(false) }
    var showCsvErrors by remember { mutableStateOf(false) }
    McCard(variant = McCardVariant.INSET, modifier = Modifier.testTag("health-csv-card")) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Sem Health Connect? Use um CSV",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
            )
            Text(
                text = "Uma planilha com data, sono, FC de repouso, variabilidade " +
                    "cardíaca e oxigenação. Só a data é obrigatória.",
                style = McTextStyles.caption,
                color = colors.textSecondary,
            )
            McTextButton(
                text = if (showCsvFormat) "Ocultar formato" else "Ver formato do CSV",
                onClick = { showCsvFormat = !showCsvFormat },
                trailingArrow = false,
                modifier = Modifier.testTag("csv-format-toggle"),
            )
            if (showCsvFormat) {
                Text(
                    text = "date,sleep_minutes,resting_heart_rate,hrv_rmssd,spo2\n" +
                        "2026-10-30,450,58,60,97",
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                )
                Text(
                    text = "Datas ISO ou dd/mm/aaaa. Campos vazios continuam ausentes.",
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
            }
            McSecondaryButton(
                text = "Escolher CSV",
                onClick = onPick,
                enabled = !state.isImporting,
                loading = state.isImporting,
                modifier = Modifier.fillMaxWidth(),
            )
            if (state.errors.isNotEmpty()) {
                McTextButton(
                    text = if (showCsvErrors) {
                        "Ocultar linhas ignoradas"
                    } else {
                        "Linhas ignoradas (${state.errors.size})"
                    },
                    onClick = { showCsvErrors = !showCsvErrors },
                    trailingArrow = false,
                    contentColor = colors.warning,
                    modifier = Modifier.testTag("csv-errors-toggle"),
                )
                if (showCsvErrors) {
                    state.errors.take(10).forEach { error ->
                        Text(
                            text = "Linha ${error.line}: ${error.message}",
                            style = McTextStyles.caption,
                            color = colors.textSecondary,
                        )
                    }
                }
            }
        }
    }
}

/**
 * ADR 0105: opt-in import of exercise sessions written by other apps into the
 * Health Connect (Zepp, Samsung Health…). Separate permission set and toggle
 * from the daily sleep/vitals connection above: granting exercise never
 * changes the daily flow, and the >30-day history permission is its own
 * explicit step. Rendered as numbered steps (toggle, authorize, optional
 * history, sync), mirroring the step-badge idiom of the workout cards.
 */
@Composable
private fun ExerciseImportCard(
    state: HealthConnectUiState,
    onEnabledChange: (Boolean) -> Unit,
    onAuthorizeExercises: () -> Unit,
    onAuthorizeHistory: () -> Unit,
    onSyncExercises: () -> Unit,
) {
    val colors = McTheme.colors
    McCard(variant = McCardVariant.INSET, modifier = Modifier.testTag("exercise-import-card")) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Corridas do Health Connect",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
            )
            Text(
                text = "Importa as corridas que outros apps registraram (Zepp, Samsung Health…) " +
                    "sem precisar exportar arquivos. Só entram corridas; sono e recuperação " +
                    "continuam na conexão acima.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            if (state.status != HealthConnectStatus.AVAILABLE) {
                Text(
                    text = "Health Connect indisponível neste aparelho.",
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                )
            } else {
                ExerciseStep(number = 1, title = "Importar corridas do Health Connect") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Ler as corridas gravadas por outros apps.",
                            style = McTextStyles.caption,
                            color = colors.textSecondary,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = state.exerciseImportEnabled,
                            onCheckedChange = onEnabledChange,
                            colors = SwitchDefaults.colors(checkedTrackColor = colors.accent),
                            modifier = Modifier
                                .testTag("exercise-import-toggle")
                                .semantics { contentDescription = "Importar corridas do Health Connect" },
                        )
                    }
                }
                ExerciseStep(number = 2, title = "Autorizar leitura de corridas") {
                    if (state.exercisePermissionsGranted) {
                        Text(
                            text = "Leitura de corridas autorizada.",
                            style = McTextStyles.caption,
                            color = colors.textSecondary,
                        )
                    } else {
                        if (state.exerciseReadGranted) {
                            Text(
                                text = "Leitura parcial autorizada: dá para sincronizar o " +
                                    "que já foi concedido; faltam permissões para importar tudo.",
                                style = McTextStyles.caption,
                                color = colors.textSecondary,
                            )
                        }
                        McSecondaryButton(
                            text = "Permitir leitura de corridas",
                            onClick = onAuthorizeExercises,
                            enabled = state.exerciseImportEnabled,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("exercise-authorize"),
                        )
                    }
                }
                ExerciseStep(number = 3, title = "Histórico completo (opcional)") {
                    if (state.historyGranted) {
                        Text(
                            text = "Histórico completo autorizado.",
                            style = McTextStyles.caption,
                            color = colors.textSecondary,
                        )
                    } else {
                        Text(
                            text = "Sem o histórico completo, a leitura alcança só os últimos 30 dias.",
                            style = McTextStyles.caption,
                            color = colors.textSecondary,
                        )
                        McSecondaryButton(
                            text = "Importar histórico completo",
                            onClick = onAuthorizeHistory,
                            enabled = state.exerciseImportEnabled,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("exercise-history-authorize"),
                        )
                    }
                }
                ExerciseStep(number = 4, title = "Sincronizar corridas") {
                    if (state.exercisePermissionsGranted || state.exerciseReadGranted) {
                        McSecondaryButton(
                            text = "Sincronizar corridas agora",
                            onClick = onSyncExercises,
                            enabled = state.exerciseImportEnabled && !state.isSyncingExercises,
                            loading = state.isSyncingExercises,
                            loadingTag = "exercise-sync-loading",
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("exercise-sync"),
                        )
                    } else {
                        Text(
                            text = "Autorize a leitura no passo 2 para sincronizar.",
                            style = McTextStyles.caption,
                            color = colors.textSecondary,
                        )
                    }
                }
                val now = state.now
                if (now != null) {
                    healthConnectLastSyncLabel(state.lastExerciseSyncedAt, now, state.zone)?.let { label ->
                        Text(
                            text = "Última sincronização: $label",
                            style = McTextStyles.caption,
                            color = colors.textTertiary,
                            modifier = Modifier.testTag("exercise-last-sync"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExerciseStep(number: Int, title: String, content: @Composable () -> Unit) {
    val colors = McTheme.colors
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .border(1.dp, colors.borderStrong, CircleShape)
                .background(colors.surface, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "$number",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = colors.textPrimary,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
            )
            content()
        }
    }
}

@Composable
internal fun HealthConnectContent(
    state: HealthConnectUiState,
    onAuthorize: () -> Unit,
    onSync: () -> Unit,
    storedDays: Int = 0,
    onInstall: () -> Unit = {},
    onOpenHealthConnect: () -> Unit = {},
) {
    val colors = McTheme.colors
    val available = state.status == HealthConnectStatus.AVAILABLE
    val connected = isHealthConnectConnected(state.status, state.hasPermissions)
    McCard(
        variant = McCardVariant.INSET,
        modifier = Modifier.testTag("health-connect-card"),
    ) {
        Text(
            text = "Health Connect",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        McPill(
            text = if (state.isLoading) {
                "Verificando..."
            } else {
                healthConnectStatusLabel(
                    status = state.status,
                    hasPermissions = state.hasPermissions,
                    storedDays = storedDays,
                    compact = true,
                )
            },
            containerColor = if (connected) colors.accentSoft else colors.surface,
            contentColor = if (connected) colors.accentText else colors.textSecondary,
            modifier = Modifier.testTag("health-connect-status"),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "É o app de saúde do Android. Reúne o que seu relógio (Zepp, Garmin, " +
                "Samsung) e outros apps registram.",
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
        if (available) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "O MeuCoach só lê, nunca escreve.",
                style = McTextStyles.caption,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                healthConnectPermissionRows(state.requiredPermissions, state.missingPermissions)
                    .forEach { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("health-permission-${row.key}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(
                                        color = if (row.granted) colors.accent else colors.surfaceInset,
                                        shape = CircleShape,
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (row.granted) colors.accent else colors.borderStrong,
                                        shape = CircleShape,
                                    ),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = row.label,
                                style = McTextStyles.caption,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = if (row.granted) "Concedida" else "Pendente",
                                style = McTextStyles.caption,
                                color = if (row.granted) colors.textSecondary else colors.warning,
                            )
                        }
                    }
            }
        }
        val now = state.now
        if (now != null) {
            healthConnectLastSyncLabel(state.lastSyncedAt, now, state.zone)?.let { label ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = label, style = McTextStyles.caption, color = colors.textTertiary)
            }
        }
        if (!state.isLoading) {
            Spacer(modifier = Modifier.height(12.dp))
            when {
                available && state.hasPermissions -> McPrimaryButton(
                    text = "Atualizar agora",
                    onClick = onSync,
                    enabled = !state.isSyncing,
                    loading = state.isSyncing,
                    loadingTag = "health-connect-sync-loading",
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("health-connect-sync"),
                )

                available -> McPrimaryButton(
                    text = "Conectar Health Connect",
                    onClick = onAuthorize,
                    enabled = !state.isSyncing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("health-connect-authorize"),
                )

                else -> McSecondaryButton(
                    text = if (state.status == HealthConnectStatus.UPDATE_REQUIRED) {
                        "Atualizar o Health Connect"
                    } else {
                        "Instalar o Health Connect"
                    },
                    onClick = onInstall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("health-connect-install"),
                )
            }
            if (available) {
                Spacer(modifier = Modifier.height(2.dp))
                McTextButton(
                    text = "Abrir Health Connect",
                    onClick = onOpenHealthConnect,
                    contentColor = colors.textSecondary,
                    modifier = Modifier.testTag("health-connect-open"),
                )
            }
            if (!available) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Grátis, do Google. No Android 14 ou mais novo, já vem no sistema.",
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
            }
        }
    }
}

private fun openHealthConnectStore(context: Context) {
    val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$HEALTH_CONNECT_PACKAGE"))
    val web = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("https://play.google.com/store/apps/details?id=$HEALTH_CONNECT_PACKAGE"),
    )
    runCatching { context.startActivity(market) }.onFailure {
        runCatching { context.startActivity(web) }
    }
}

private fun openHealthConnectSettings(context: Context) {
    runCatching {
        context.startActivity(HealthConnectClient.getHealthConnectManageDataIntent(context))
    }.onFailure {
        openHealthConnectStore(context)
    }
}

private const val HEALTH_CONNECT_PACKAGE = "com.google.android.apps.healthdata"
private val CSV_MIME_TYPES = arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*")
private val DATE_FORMAT = java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu")
