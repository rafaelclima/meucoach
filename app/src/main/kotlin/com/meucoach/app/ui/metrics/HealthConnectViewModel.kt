package com.meucoach.app.ui.metrics

import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucoach.app.firstrun.FirstActionType
import com.meucoach.app.firstrun.FirstRunMetricsStore
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.app.health.HealthSyncCoordinator
import com.meucoach.app.time.TimeProvider
import com.meucoach.app.ui.common.healthPermissionLabels
import com.meucoach.core.data.health.HealthConnectExerciseSyncService
import com.meucoach.core.data.health.HealthConnectStatus
import com.meucoach.core.data.health.HealthDailySource
import com.meucoach.core.data.health.HealthExerciseSource
import com.meucoach.core.data.health.HealthExerciseSyncResult
import com.meucoach.core.data.health.HealthSyncResult
import com.meucoach.core.data.health.HealthSyncStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    /** Partial permissions: READ_EXERCISE alone already allows a (subset) sync. */
    val exerciseReadGranted: Boolean = false,
    val historyGranted: Boolean = false,
    val isSyncingExercises: Boolean = false,
    val exerciseMessage: String? = null,
    val lastExerciseSyncedAt: Instant? = null,
    /** Generic pt-BR copy when the platform access check itself failed (no payload). */
    val loadError: String? = null,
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
        val exerciseReadGranted: Boolean = false,
        val historyGranted: Boolean = false,
        val isSyncingExercises: Boolean = false,
        val exerciseMessage: String? = null,
        val lastExerciseSyncedAt: Instant? = null,
        val loadError: String? = null,
        /** Cached in [loadAccessIntoState]; the combine never re-reads the tip store. */
        val showConnectedTip: Boolean = false,
    ) {
        val isAuthorized: Boolean
            get() = !isLoading &&
                status == HealthConnectStatus.AVAILABLE &&
                missingPermissions.isEmpty()
    }

    private val access = MutableStateFlow(Access())

    /** Serializes init/resume/dialog refreshes so a slow stale read cannot win. */
    private val refreshMutex = Mutex()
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
            // coordinator.state already carries the store's last success; re-reading
            // syncStore here would hit SharedPreferences on every combine emission.
            lastSyncedAt = sync.lastSyncedAt,
            lastError = sync.lastError,
            message = message,
            today = today,
            now = timeProvider.now(),
            zone = timeProvider.zoneId.value,
            showConnectedTip = access.showConnectedTip,
            exerciseRequiredPermissions = exerciseSource.requiredPermissions,
            historyPermission = exerciseSource.historyPermission,
            exerciseImportEnabled = access.exerciseImportEnabled,
            exercisePermissionsGranted = access.exercisePermissionsGranted,
            exerciseReadGranted = access.exerciseReadGranted,
            historyGranted = access.historyGranted,
            isSyncingExercises = access.isSyncingExercises,
            exerciseMessage = access.exerciseMessage,
            lastExerciseSyncedAt = access.lastExerciseSyncedAt,
            loadError = access.loadError,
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

    private suspend fun loadAccessIntoState() = refreshMutex.withLock {
        try {
            val snapshot = source.statusAndGrantedPermissions()
            val status = snapshot.status
            val granted = snapshot.grantedPermissions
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
                exerciseReadGranted = status == HealthConnectStatus.AVAILABLE &&
                    EXERCISE_READ_PERMISSION in exerciseGranted,
                historyGranted = exerciseSource.historyPermission in exerciseGranted,
                lastExerciseSyncedAt = syncStore.lastExerciseSyncedAt(),
                loadError = null,
            )
            val previous = access.value
            // BV-07: authorization counts when it becomes complete after a real
            // refresh (dialog result, resume, manual sync), never on first open.
            if (!previous.isLoading && !previous.isAuthorized && next.isAuthorized) {
                runCatching { firstRunMetrics.markFirstAction(FirstActionType.HEALTH) }
                // Same real success arms the one-time tip at the top of Saúde.
                runCatching { firstRunTips?.markPending(FirstRunTipIds.HEALTH_CONNECTED) }
            }
            // Cache the tip decision here (after a possible markPending above) so
            // the combine emits it without touching the tip store per emission.
            access.value = next.copy(
                showConnectedTip = runCatching {
                    firstRunTips?.isDue(FirstRunTipIds.HEALTH_CONNECTED) == true
                }.getOrDefault(previous.showConnectedTip),
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            // Never an infinite loading screen: settle with generic, payload-free copy.
            access.value = access.value.copy(isLoading = false, loadError = LOAD_ERROR_MESSAGE)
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
            try {
                val result = coordinator.syncNow()
                importedDays.value = result.importedDays
                manualMessage.value = dailySyncMessage(result) + sleepDiagnostic(result)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                manualMessage.value = error.message ?: "Não foi possível sincronizar agora."
            }
        }
    }

    fun consumeMessage() {
        manualMessage.value = null
    }

    /** ADR 0105: opt-in toggle persisted in the sync store; enabling with grants syncs now. */
    fun setExerciseImportEnabled(enabled: Boolean) {
        syncStore.setExerciseImportEnabled(enabled)
        access.value = access.value.copy(exerciseImportEnabled = enabled, exerciseMessage = null)
        if (enabled && (access.value.exercisePermissionsGranted || access.value.exerciseReadGranted)) {
            syncExercises()
        }
    }

    fun onExercisePermissionsResult() {
        viewModelScope.launch {
            loadAccessIntoState()
            if (access.value.exerciseImportEnabled &&
                (access.value.exercisePermissionsGranted || access.value.exerciseReadGranted)
            ) {
                syncExercises()
            }
        }
    }

    fun syncExercises() {
        if (access.value.isSyncingExercises) return
        viewModelScope.launch {
            access.value = access.value.copy(isSyncingExercises = true, exerciseMessage = null)
            val message = try {
                exerciseSyncMessage(exerciseSyncService.sync())
            } catch (cancellation: CancellationException) {
                access.value = access.value.copy(isSyncingExercises = false)
                throw cancellation
            } catch (error: Exception) {
                error.message ?: "Não foi possível sincronizar as corridas agora."
            }
            access.value = access.value.copy(
                isSyncingExercises = false,
                exerciseMessage = message,
                lastExerciseSyncedAt = syncStore.lastExerciseSyncedAt(),
            )
        }
    }

    /**
     * Partial syncs (some days saved, some permissions still missing) report
     * both facts: the gate never settles Ready on a partial result (see
     * `HealthSyncCoordinator.settleGate`), but the saved days are real.
     */
    private fun dailySyncMessage(result: HealthSyncResult): String {
        val missing = result.missingPermissions
        val labels = healthPermissionLabels(missing).joinToString(", ")
        val error = result.error
        return when {
            error != null -> error

            result.importedDays > 0 && missing.isNotEmpty() ->
                "${dayCountLabel(result)} Faltando permissão de: $labels."

            missing.isNotEmpty() -> "Autorize a leitura de: $labels."

            result.importedDays == 0 -> "Nenhum dado novo encontrado."

            else -> dayCountLabel(result)
        }
    }

    private fun dayCountLabel(result: HealthSyncResult): String = when {
        result.incremental && result.importedDays == 1 ->
            "1 dia atualizado do Health Connect."

        result.incremental -> "${result.importedDays} dias atualizados do Health Connect."

        result.importedDays == 1 -> "1 dia importado do Health Connect."

        else -> "${result.importedDays} dias importados do Health Connect."
    }

    private fun exerciseSyncMessage(result: HealthExerciseSyncResult): String {
        val error = result.error
        val missing = result.missingPermissions
        val labels = healthPermissionLabels(missing).joinToString(", ")
        return when {
            error != null -> error

            result.imported > 0 && missing.isNotEmpty() ->
                "${runCountLabel(result.imported)} Faltando permissão de: $labels."

            missing.isNotEmpty() ->
                "Autorize a leitura de corridas no Health Connect. Faltando permissão de: $labels."

            result.imported > 0 -> runCountLabel(result.imported)

            else -> "Nenhuma corrida nova encontrada no Health Connect."
        }
    }

    private fun runCountLabel(imported: Int): String = if (imported == 1) {
        "1 corrida importada do Health Connect."
    } else {
        "$imported corridas importadas do Health Connect."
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
        val EXERCISE_READ_PERMISSION: String =
            HealthPermission.getReadPermission(ExerciseSessionRecord::class)

        const val STOP_TIMEOUT_MILLIS = 5_000L
        const val LOAD_ERROR_MESSAGE = "Não foi possível verificar o acesso ao Health Connect."
    }
}
