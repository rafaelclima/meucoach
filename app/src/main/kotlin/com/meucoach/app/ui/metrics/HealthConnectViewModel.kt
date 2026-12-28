package com.meucoach.app.ui.metrics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucoach.app.firstrun.FirstActionType
import com.meucoach.app.firstrun.FirstRunMetricsStore
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.app.health.HealthSyncCoordinator
import com.meucoach.app.time.TimeProvider
import com.meucoach.core.data.health.HealthConnectExerciseSyncService
import com.meucoach.core.data.health.HealthConnectStatus
import com.meucoach.core.data.health.HealthDailySource
import com.meucoach.core.data.health.HealthExerciseSource
import com.meucoach.core.data.health.HealthExerciseSyncResult
import com.meucoach.core.data.health.HealthSyncResult
import com.meucoach.core.data.health.HealthSyncStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class HealthConnectUiState(
    val isLoading: Boolean = true,
    val status: HealthConnectStatus = HealthConnectStatus.UNAVAILABLE,
    val requiredPermissions: Set<String> = emptySet(),
    val missingPermissions: Set<String> = emptySet(),
    val isSyncing: Boolean = false,
    val importedDays: Int = 0,
    val lastSyncedAt: Instant? = null,
    val lastError: String? = null,
    val message: String? = null,
    val today: LocalDate? = null,
    val now: Instant? = null,
    val zone: ZoneId = ZoneId.systemDefault(),
    /** One-time tip armed when the authorization first became complete. */
    val showConnectedTip: Boolean = false,
    /** ADR 0105: exercise-session import state (separate opt-in and permissions). */
    val exerciseRequiredPermissions: Set<String> = emptySet(),
    val historyPermission: String = "",
    val exerciseImportEnabled: Boolean = false,
    val exercisePermissionsGranted: Boolean = false,
    val historyGranted: Boolean = false,
    val isSyncingExercises: Boolean = false,
    val exerciseMessage: String? = null,
    val lastExerciseSyncedAt: Instant? = null,
) {
    val hasPermissions: Boolean get() = missingPermissions.isEmpty()
}

@HiltViewModel
class HealthConnectViewModel @Inject constructor(
    private val source: HealthDailySource,
    private val coordinator: HealthSyncCoordinator,
    private val syncStore: HealthSyncStore,
    private val timeProvider: TimeProvider,
    private val firstRunMetrics: FirstRunMetricsStore,
    private val firstRunTips: FirstRunTipStore? = null,
    private val exerciseSource: HealthExerciseSource,
    private val exerciseSyncService: HealthConnectExerciseSyncService,
) : ViewModel() {
    private data class Access(
        val isLoading: Boolean = true,
        val status: HealthConnectStatus = HealthConnectStatus.UNAVAILABLE,
        val missingPermissions: Set<String> = emptySet(),
        val exerciseImportEnabled: Boolean = false,
        val exercisePermissionsGranted: Boolean = false,
        val historyGranted: Boolean = false,
        val isSyncingExercises: Boolean = false,
        val exerciseMessage: String? = null,
        val lastExerciseSyncedAt: Instant? = null,
    ) {
        val isAuthorized: Boolean
            get() = !isLoading &&
                status == HealthConnectStatus.AVAILABLE &&
                missingPermissions.isEmpty()
    }

    private val access = MutableStateFlow(Access())
    private val manualMessage = MutableStateFlow<String?>(null)
    private val importedDays = MutableStateFlow(0)

    val uiState: StateFlow<HealthConnectUiState> = combine(
        access,
        coordinator.state,
        manualMessage,
        importedDays,
        timeProvider.today,
    ) { access, sync, message, days, today ->
        HealthConnectUiState(
            isLoading = access.isLoading,
            status = access.status,
            requiredPermissions = source.requiredPermissions,
            missingPermissions = access.missingPermissions,
            isSyncing = sync.isSyncing,
            importedDays = days,
            lastSyncedAt = syncStore.lastSyncedAt() ?: sync.lastSyncedAt,
            lastError = sync.lastError,
            message = message,
            today = today,
            now = timeProvider.now(),
            zone = timeProvider.zoneId.value,
            showConnectedTip = firstRunTips?.isDue(FirstRunTipIds.HEALTH_CONNECTED) == true,
            exerciseRequiredPermissions = exerciseSource.requiredPermissions,
            historyPermission = exerciseSource.historyPermission,
            exerciseImportEnabled = access.exerciseImportEnabled,
            exercisePermissionsGranted = access.exercisePermissionsGranted,
            historyGranted = access.historyGranted,
            isSyncingExercises = access.isSyncingExercises,
            exerciseMessage = access.exerciseMessage,
            lastExerciseSyncedAt = access.lastExerciseSyncedAt,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = HealthConnectUiState(),
    )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch { loadAccessIntoState() }
    }

    private suspend fun loadAccessIntoState() {
        val status = source.status()
        val granted = source.grantedPermissions()
        val exerciseGranted = exerciseSource.grantedPermissions()
        val next = access.value.copy(
            isLoading = false,
            status = status,
            missingPermissions = if (status == HealthConnectStatus.AVAILABLE) {
                source.requiredPermissions - granted
            } else {
                source.requiredPermissions
            },
            exerciseImportEnabled = syncStore.exerciseImportEnabled(),
            exercisePermissionsGranted = status == HealthConnectStatus.AVAILABLE &&
                exerciseSource.requiredPermissions.all { it in exerciseGranted },
            historyGranted = exerciseSource.historyPermission in exerciseGranted,
            lastExerciseSyncedAt = syncStore.lastExerciseSyncedAt(),
        )
        val previous = access.value
        access.value = next
        // BV-07: authorization counts when it becomes complete after a real
        // refresh (dialog result, resume, manual sync), never on first open.
        if (!previous.isLoading && !previous.isAuthorized && next.isAuthorized) {
            runCatching { firstRunMetrics.markFirstAction(FirstActionType.HEALTH) }
            // Same real success arms the one-time tip at the top of Saúde.
            runCatching { firstRunTips?.markPending(FirstRunTipIds.HEALTH_CONNECTED) }
        }
    }

    fun onPermissionsResult() {
        refresh()
        sync()
    }

    fun sync() {
        if (coordinator.state.value.isSyncing) return
        viewModelScope.launch {
            manualMessage.value = null
            runCatching { coordinator.syncNow() }.fold(
                onSuccess = { result ->
                    importedDays.value = result.importedDays
                    val message = when {
                        result.error != null -> result.error

                        result.missingPermissions.isNotEmpty() ->
                            "Autorize a leitura de sono, FC de repouso, variabilidade cardíaca " +
                                "(HRV) e oxigenação (SpO₂)."

                        result.importedDays == 0 -> "Nenhum dado novo encontrado."

                        result.incremental ->
                            "${result.importedDays} dias atualizados do Health Connect."

                        else -> "${result.importedDays} dias importados do Health Connect."
                    }
                    manualMessage.value = message + sleepDiagnostic(result)
                },
                onFailure = { error ->
                    manualMessage.value = error.message ?: "Não foi possível sincronizar agora."
                },
            )
        }
    }

    fun consumeMessage() {
        manualMessage.value = null
    }

    /** ADR 0105: opt-in toggle persisted in the sync store; enabling with grants syncs now. */
    fun setExerciseImportEnabled(enabled: Boolean) {
        syncStore.setExerciseImportEnabled(enabled)
        access.value = access.value.copy(exerciseImportEnabled = enabled, exerciseMessage = null)
        if (enabled && access.value.exercisePermissionsGranted) {
            syncExercises()
        }
    }

    fun onExercisePermissionsResult() {
        viewModelScope.launch {
            loadAccessIntoState()
            if (access.value.exerciseImportEnabled && access.value.exercisePermissionsGranted) {
                syncExercises()
            }
        }
    }

    fun syncExercises() {
        if (access.value.isSyncingExercises) return
        viewModelScope.launch {
            access.value = access.value.copy(isSyncingExercises = true, exerciseMessage = null)
            val message = runCatching { exerciseSyncService.sync() }.fold(
                onSuccess = { result -> exerciseSyncMessage(result) },
                onFailure = { error -> error.message ?: "Não foi possível sincronizar as corridas agora." },
            )
            access.value = access.value.copy(
                isSyncingExercises = false,
                exerciseMessage = message,
                lastExerciseSyncedAt = syncStore.lastExerciseSyncedAt(),
            )
        }
    }

    private fun exerciseSyncMessage(result: HealthExerciseSyncResult): String {
        val error = result.error
        return when {
            error != null -> error

            result.missingPermissions.isNotEmpty() ->
                "Autorize a leitura de corridas (exercício, distância e FC) no Health Connect."

            result.imported > 0 ->
                "${result.imported} corridas importadas do Health Connect."

            else -> "Nenhuma corrida nova encontrada no Health Connect."
        }
    }

    /**
     * ADR 0049 §2.4: a suspect night is explained as absent data, without
     * showing its raw duration or turning it into a short-night alert.
     */
    private fun sleepDiagnostic(result: HealthSyncResult): String {
        val notes = buildList {
            if (result.suspectSleepNights > 0) {
                add(
                    nightLabel(result.suspectSleepNights, "ignorada", "ignoradas") +
                        " por dados implausíveis de sono.",
                )
            }
            if (result.fragmentedSleepNights > 0) {
                add(
                    nightLabel(result.fragmentedSleepNights, "fragmentada", "fragmentadas") +
                        ": usei o maior bloco.",
                )
            }
        }
        return if (notes.isEmpty()) "" else " " + notes.joinToString(" ")
    }

    private fun nightLabel(count: Int, singular: String, plural: String): String =
        if (count == 1) "1 noite $singular" else "$count noites $plural"

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
