package com.meucoach.app.ui.activities

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.app.importer.ImportCoordinator
import com.meucoach.app.importer.importEnqueueMessage
import com.meucoach.app.time.TimeProvider
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.ImportJobSummary
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.model.ActivitySummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class ActivitiesViewModel @Inject constructor(
    private val repository: ActivityRepository,
    private val coordinator: ImportCoordinator,
    private val sessionExecutions: SessionExecutionRepository,
    private val timeProvider: TimeProvider,
    private val firstRunTips: FirstRunTipStore? = null,
) : ViewModel() {
    private val message = MutableStateFlow<String?>(null)
    private val importing = MutableStateFlow(false)
    private val filter = MutableStateFlow(ActivityHistoryFilter())
    private val showFirstImportTip = MutableStateFlow(
        firstRunTips?.isDue(FirstRunTipIds.FIRST_IMPORT) == true,
    )
    private val retry = MutableStateFlow(0)

    val uiState: StateFlow<ActivitiesUiState> = activitiesStateFlow(
        retry = retry,
        load = ::loadState,
        onFailure = { error ->
            Log.w(TAG, "Activities flow failed: ${error::class.simpleName}")
        },
    ).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = ActivitiesUiState(),
    )

    fun import(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            importing.value = true
            try {
                message.value = importEnqueueMessage(coordinator.enqueue(uris))
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Log.w(TAG, "Import enqueue failed: ${error::class.simpleName}")
                message.value = IMPORT_FAILED_MESSAGE
            } finally {
                importing.value = false
            }
        }
    }

    fun consumeMessage() {
        message.value = null
    }

    /** Replaces the whole history filter (search query + facets). */
    fun setFilter(newFilter: ActivityHistoryFilter) {
        filter.value = newFilter
    }

    fun updateFilter(transform: (ActivityHistoryFilter) -> ActivityHistoryFilter) {
        filter.value = transform(filter.value)
    }

    /** Restores the unfiltered library. */
    fun clearFilters() {
        filter.value = ActivityHistoryFilter()
    }

    /** Re-subscribes after a library read failure. */
    fun retryLoad() {
        retry.value += 1
    }

    /** Removes the import audit card only; the imported activity stays untouched. */
    fun dismissImportJob(jobId: String) {
        viewModelScope.launch {
            try {
                repository.dismissImportJob(jobId)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                message.value = DISMISS_FAILED_MESSAGE
            }
        }
    }

    private fun refreshFirstImportTip() {
        val due = firstRunTips?.isDue(FirstRunTipIds.FIRST_IMPORT) == true
        if (showFirstImportTip.value != due) {
            showFirstImportTip.value = due
        }
    }

    private fun loadState(): Flow<ActivitiesUiState> {
        val library = combine(
            repository.observeActivitySummaries().onEach { refreshFirstImportTip() },
            repository.observeImportJobs()
                .onEach { refreshFirstImportTip() }
                .map { jobs -> recentImportsForDisplay(jobs) },
            sessionExecutions.observeLinkedActivityIds(),
        ) { activities, recentImports, linkedIds ->
            LibraryData(
                activities = activities,
                recentImports = recentImports,
                linkedActivityIds = linkedIds,
            )
        }
        val transient = combine(message, importing) { currentMessage, isImporting ->
            TransientState(message = currentMessage, isImporting = isImporting)
        }
        val filterSelection = combine(
            filter,
            timeProvider.today,
            timeProvider.zoneId,
        ) { currentFilter, today, zoneId ->
            FilterSelection(filter = currentFilter, today = today, zoneId = zoneId)
        }
        val controls = combine(transient, showFirstImportTip, filterSelection) { state, showTip, selection ->
            ControlsState(
                transient = state,
                showFirstImportTip = showTip,
                selection = selection,
            )
        }
        return combine(library, controls) { libraryData, control ->
            val selection = control.selection
            ActivitiesUiState(
                isLoading = false,
                activities = filterActivities(
                    activities = libraryData.activities,
                    filter = selection.filter,
                    today = selection.today,
                    zoneId = selection.zoneId,
                ),
                totalActivityCount = libraryData.activities.size,
                filter = selection.filter,
                recentImports = libraryData.recentImports,
                isImporting = control.transient.isImporting,
                message = control.transient.message,
                showFirstImportTip = control.showFirstImportTip,
                linkedActivityIds = libraryData.linkedActivityIds,
            )
        }
    }

    private data class LibraryData(
        val activities: List<ActivitySummary>,
        val recentImports: List<ImportJobSummary>,
        val linkedActivityIds: Set<String>,
    )

    private data class TransientState(val message: String?, val isImporting: Boolean)

    private data class FilterSelection(val filter: ActivityHistoryFilter, val today: LocalDate, val zoneId: ZoneId)

    private data class ControlsState(
        val transient: TransientState,
        val showFirstImportTip: Boolean,
        val selection: FilterSelection,
    )

    private companion object {
        const val TAG = "ActivitiesVM"
        const val STOP_TIMEOUT_MILLIS = 5_000L
        const val DISMISS_FAILED_MESSAGE = "Não foi possível dispensar agora."
        const val IMPORT_FAILED_MESSAGE = "Não foi possível iniciar a importação. Tente de novo."
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun activitiesStateFlow(
    retry: Flow<Int>,
    onFailure: (Throwable) -> Unit = {},
    load: () -> Flow<ActivitiesUiState>,
): Flow<ActivitiesUiState> = retry.flatMapLatest {
    load().catch { error ->
        if (error is CancellationException) throw error
        onFailure(error)
        emit(
            ActivitiesUiState(
                isLoading = false,
                loadError = LOAD_ERROR_MESSAGE,
            ),
        )
    }
}

private const val LOAD_ERROR_MESSAGE = "Não foi possível carregar as corridas."
private const val RECENT_IMPORT_LIMIT = 5
private const val MAX_DISPLAYED_IMPORTS = 8

/**
 * Keeps the five newest jobs plus any older job still needing attention, so a
 * failure or in-flight import cannot vanish before the user acknowledges it.
 */
internal fun recentImportsForDisplay(
    jobs: List<ImportJobSummary>,
    limit: Int = RECENT_IMPORT_LIMIT,
    maxTotal: Int = MAX_DISPLAYED_IMPORTS,
): List<ImportJobSummary> {
    val newest = jobs.take(limit)
    val olderAttention = jobs.drop(limit).filter { it.status.needsAttention() }
    if (olderAttention.isEmpty() || newest.size >= maxTotal) return newest
    return newest + olderAttention.take(maxTotal - newest.size)
}
