package com.meucoach.core.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.meucoach.core.data.db.entity.DailyMetricsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyMetricsDao {
    @Query("SELECT * FROM daily_metrics WHERE date = :date")
    suspend fun get(date: String): DailyMetricsEntity?

    @Query("SELECT * FROM daily_metrics ORDER BY date")
    fun observeAll(): Flow<List<DailyMetricsEntity>>

    @Query("SELECT * FROM daily_metrics WHERE date >= :from ORDER BY date")
    fun observeSince(from: String): Flow<List<DailyMetricsEntity>>

    @Query("SELECT * FROM daily_metrics ORDER BY date")
    suspend fun getAll(): List<DailyMetricsEntity>

    /**
     * Honest stored-days summary: only rows on or before [today] carrying at
     * least one metric count. A date-only row (possible from CSV) and future
     * rows never inflate the count or the latest date. An aggregate without
     * GROUP BY always yields one row (count 0 / null date when empty).
     */
    @Query(
        "SELECT COUNT(*) AS storedDays, MAX(date) AS latestDate FROM daily_metrics " +
            "WHERE date <= :today AND (" +
            "sleepDurationMin IS NOT NULL OR restingHeartRate IS NOT NULL OR " +
            "hrvRmssdMs IS NOT NULL OR spo2Avg IS NOT NULL)",
    )
    fun observeSummary(today: String): Flow<DailyMetricsSummaryRow>

    @Upsert
    suspend fun upsert(metrics: DailyMetricsEntity)

    @Query("DELETE FROM daily_metrics WHERE date = :date")
    suspend fun delete(date: String): Int

    @Query("DELETE FROM daily_metrics")
    suspend fun deleteAll(): Int
}

/** Aggregate projection for [DailyMetricsDao.observeSummary]; date stays ISO text. */
data class DailyMetricsSummaryRow(val storedDays: Int, val latestDate: String?)
