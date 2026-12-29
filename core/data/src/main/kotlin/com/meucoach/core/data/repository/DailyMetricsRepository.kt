package com.meucoach.core.data.repository

import androidx.room.withTransaction
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.db.entity.DailyMetricsEntity
import com.meucoach.core.domain.health.DailyMetricsMerger
import com.meucoach.core.model.DailyMetrics
import com.meucoach.core.model.DailyMetricsSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate

/**
 * Honest count of stored days: rows on or before the queried "today" that
 * carry at least one metric. Date-only rows and future rows are excluded, so
 * the UI never claims stored days it cannot chart.
 */
data class DailyMetricsSummary(val storedDays: Int, val latestDate: LocalDate?)

class DailyMetricsRepository(private val database: MeuCoachDatabase, private val clock: Clock = Clock.systemUTC()) {
    private val dao = database.dailyMetricsDao()

    fun observeAll(): Flow<List<DailyMetrics>> = dao.observeAll().map { rows -> rows.map { it.toModel() } }

    /** Rows on or after [from] (stored as ISO `yyyy-MM-dd` text), oldest first. */
    fun observeSince(from: LocalDate): Flow<List<DailyMetrics>> =
        dao.observeSince(from.toString()).map { rows -> rows.map { it.toModel() } }

    /** Valid-days summary as of [today]; re-emits on any table change (Room invalidation). */
    fun observeSummary(today: LocalDate): Flow<DailyMetricsSummary> = dao.observeSummary(today.toString()).map { row ->
        DailyMetricsSummary(
            storedDays = row.storedDays,
            latestDate = row.latestDate?.let { LocalDate.parse(it) },
        )
    }

    suspend fun getAll(): List<DailyMetrics> = dao.getAll().map { it.toModel() }

    suspend fun get(date: LocalDate): DailyMetrics? = dao.get(date.toString())?.toModel()

    /**
     * Saves the incoming days and, in the same transaction, clears sleep for
     * [clearSleepDates]. A suspect night must remove a value stored by an older
     * sync instead of being silently kept by the merge. Manual sleep still wins:
     * the incoming null does not erase a higher-precedence source.
     */
    suspend fun saveAll(metrics: List<DailyMetrics>, clearSleepDates: Set<LocalDate> = emptySet()): Int =
        database.withTransaction {
            val now = clock.millis()
            clearSleepDates.forEach { date ->
                val existing = dao.get(date.toString()) ?: return@forEach
                if (existing.sleepDurationMin != null && existing.source != DailyMetricsSource.MANUAL) {
                    dao.upsert(existing.copy(sleepDurationMin = null, updatedAt = now))
                }
            }
            metrics.forEach { row ->
                val existing = dao.get(row.date.toString())
                val merged = existing
                    ?.let { DailyMetricsMerger.merge(it.toModel(), row) }
                    ?: row
                dao.upsert(merged.toEntity(createdAt = existing?.createdAt ?: now, updatedAt = now))
            }
            metrics.size
        }

    suspend fun delete(date: LocalDate): Boolean = dao.delete(date.toString()) > 0

    private fun DailyMetricsEntity.toModel() = DailyMetrics(
        date = LocalDate.parse(date),
        sleepDurationMin = sleepDurationMin,
        restingHeartRate = restingHeartRate,
        hrvRmssdMs = hrvRmssdMs,
        spo2Avg = spo2Avg,
        source = source,
    )

    private fun DailyMetrics.toEntity(createdAt: Long, updatedAt: Long) = DailyMetricsEntity(
        date = date.toString(),
        sleepDurationMin = sleepDurationMin,
        restingHeartRate = restingHeartRate,
        hrvRmssdMs = hrvRmssdMs,
        spo2Avg = spo2Avg,
        source = source,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}
