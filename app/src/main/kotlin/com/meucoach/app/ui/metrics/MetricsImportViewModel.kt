package com.meucoach.app.ui.metrics

import android.content.Context
import android.net.Uri
import androidx.annotation.VisibleForTesting
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucoach.app.time.TimeProvider
import com.meucoach.core.data.epoch.DataEpochStore
import com.meucoach.core.data.epoch.DataWriteMutex
import com.meucoach.core.data.repository.DailyMetricsRepository
import com.meucoach.core.data.repository.DailyMetricsSummary
import com.meucoach.core.domain.health.DailyMetricsTrends
import com.meucoach.core.domain.health.DailyMetricsTrendsCalculator
import com.meucoach.core.domain.importer.CsvRowError
import com.meucoach.core.domain.importer.DailyMetricsCsvParser
import com.meucoach.core.model.DailyMetrics
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate
import javax.inject.Inject

data class MetricsImportUiState(
    /** False until the points query emits for the first time; the UI shows no stored-days claim before that. */
    val isLoaded: Boolean = false,
    val isImporting: Boolean = false,
    val importedDays: Int = 0,
    val duplicateDates: Int = 0,
    val errors: List<CsvRowError> = emptyList(),
    val message: String? = null,
    val storedDays: Int = 0,
    val latestMetricDate: java.time.LocalDate? = null,
    val windowDays: Int = DailyMetricsTrendsCalculator.DEFAULT_WINDOW_DAYS,
    val today: LocalDate? = null,
    val trends: DailyMetricsTrends = emptyTrends(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MetricsImportViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: DailyMetricsRepository,
    private val timeProvider: TimeProvider,
    private val epochStore: DataEpochStore,
    private val writeMutex: DataWriteMutex,
) : ViewModel() {
    private val parser = DailyMetricsCsvParser()
    private val trendsCalculator = DailyMetricsTrendsCalculator()

    @VisibleForTesting
    internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO

    /** CPU dispatcher for the pure trends calculation; mirrors [ioDispatcher] so tests can pin it. */
    @VisibleForTesting
    internal var cpuDispatcher: CoroutineDispatcher = Dispatchers.Default

    /** Import-only slice, kept separate so the DB pipeline never re-runs on import state. */
    private data class ImportTransient(
        val isImporting: Boolean = false,
        val importedDays: Int = 0,
        val duplicateDates: Int = 0,
        val errors: List<CsvRowError> = emptyList(),
        val message: String? = null,
    )

    private data class PointsSnapshot(
        val today: LocalDate,
        val rows: List<DailyMetrics>,
        val summary: DailyMetricsSummary,
    )

    private val windowDaysFlow = MutableStateFlow(DailyMetricsTrendsCalculator.DEFAULT_WINDOW_DAYS)
    private val importState = MutableStateFlow(ImportTransient())

    /**
     * Points + honest summary for the current day. The fetch is capped at the
     * widest UI window (60 days ending today) instead of the whole table; a
     * new local day (midnight signal or [refreshToday]) re-derives both.
     */
    private val points: Flow<PointsSnapshot> = timeProvider.today.flatMapLatest { today ->
        combine(
            repository.observeSince(today.minusDays(POINTS_FETCH_DAYS - 1L)),
            repository.observeSummary(today),
        ) { rows, summary -> PointsSnapshot(today = today, rows = rows, summary = summary) }
    }

    val uiState: StateFlow<MetricsImportUiState> = combine(
        points,
        windowDaysFlow,
        importState,
    ) { snapshot, windowDays, transient -> Triple(snapshot, windowDays, transient) }
        .map { (snapshot, windowDays, transient) ->
            // Pure CPU work stays off the Main thread the stateIn collects on.
            val trends = withContext(cpuDispatcher) {
                trendsCalculator.calculate(
                    metrics = snapshot.rows,
                    today = snapshot.today,
                    windowDays = windowDays,
                )
            }
            MetricsImportUiState(
                // This map only runs after the first points+summary emission, so
                // loaded is true by construction; the retained stateIn value keeps
                // it true across WhileSubscribed restarts (never flips back).
                isLoaded = true,
                isImporting = transient.isImporting,
                importedDays = transient.importedDays,
                duplicateDates = transient.duplicateDates,
                errors = transient.errors,
                message = transient.message,
                storedDays = snapshot.summary.storedDays,
                latestMetricDate = snapshot.summary.latestDate,
                windowDays = windowDays,
                today = snapshot.today,
                trends = trends,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = MetricsImportUiState(
                today = timeProvider.currentDate(),
                trends = emptyTrends(timeProvider.currentDate()),
            ),
        )

    /** Re-evaluates the local day when the health screen resumes. */
    fun refreshToday() {
        timeProvider.refresh()
    }

    fun selectWindow(days: Int) {
        require(days > 0) { "Window must be positive" }
        windowDaysFlow.value = days
    }

    fun import(uri: Uri) {
        if (importState.value.isImporting) return
        viewModelScope.launch {
            importState.value = ImportTransient(isImporting = true)
            // Capture the epoch before reading; a reset rotates it, and the
            // recheck under the shared write mutex (same pattern as the sync
            // services) keeps this import from resurrecting deleted metrics.
            val epoch = epochStore.current()
            try {
                val outcome = withContext(ioDispatcher) {
                    val result = parser.parse(read(uri))
                    val saved = writeMutex.mutex.withLock {
                        if (epochStore.current() != epoch) {
                            false
                        } else {
                            repository.saveAll(result.metrics)
                            true
                        }
                    }
                    result to saved
                }
                val (result, saved) = outcome
                // Honest count: only days with a real metric, not future-dated.
                // Date-only CSV rows are persisted but never reported as imported.
                val today = timeProvider.currentDate()
                val validDays = result.metrics.count { it.hasAnyMetric && !it.date.isAfter(today) }
                importState.value = ImportTransient(
                    importedDays = if (saved) validDays else 0,
                    duplicateDates = result.duplicateDates,
                    errors = result.errors,
                    message = when {
                        !saved -> IMPORT_CANCELLED_MESSAGE
                        validDays == 0 -> "Nenhuma linha válida encontrada."
                        else -> "$validDays dias importados."
                    },
                )
            } catch (cancellation: CancellationException) {
                importState.update { it.copy(isImporting = false) }
                throw cancellation
            } catch (error: Exception) {
                importState.update {
                    it.copy(
                        isImporting = false,
                        message = error.message ?: "Não foi possível ler o CSV.",
                    )
                }
            }
        }
    }

    fun consumeMessage() {
        importState.update { it.copy(message = null) }
    }

    private suspend fun read(uri: Uri): String {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Não foi possível abrir o arquivo.")
        return stream.bufferedReader().use { reader ->
            // Stream with a hard cap: never materialize the whole file before
            // validating MAX_CHARS.
            val text = StringBuilder()
            val buffer = CharArray(READ_BUFFER_CHARS)
            while (true) {
                currentCoroutineContext().ensureActive()
                val read = reader.read(buffer)
                if (read < 0) break
                if (text.length + read > MAX_CHARS) throw IOException("CSV muito grande.")
                text.append(buffer, 0, read)
            }
            text.toString()
        }
    }

    private companion object {
        const val MAX_CHARS = 2_000_000
        const val READ_BUFFER_CHARS = 8_192
        const val STOP_TIMEOUT_MILLIS = 5_000L

        /** Widest selectable window (HealthMetricsContent WINDOWS max is 60 days). */
        const val POINTS_FETCH_DAYS = 60L
        const val IMPORT_CANCELLED_MESSAGE =
            "A importação foi cancelada porque os dados foram redefinidos."
    }
}

private fun emptyTrends(today: LocalDate = LocalDate.of(1970, 1, 1)): DailyMetricsTrends = DailyMetricsTrends(
    windowDays = DailyMetricsTrendsCalculator.DEFAULT_WINDOW_DAYS,
    startDate = today.minusDays(DailyMetricsTrendsCalculator.DEFAULT_WINDOW_DAYS - 1L),
    endDate = today,
    days = emptyList(),
    trends = emptyList(),
)
