package com.meucoach.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.meucoach.core.data.db.entity.WeatherSnapshotEntity

@Dao
interface WeatherSnapshotDao {
    @Query(
        "SELECT * FROM weather_snapshots WHERE locationKey = :locationKey " +
            "AND validAtEpochSec BETWEEN :fromEpochSec AND :toEpochSec " +
            "ORDER BY validAtEpochSec",
    )
    suspend fun range(locationKey: String, fromEpochSec: Long, toEpochSec: Long): List<WeatherSnapshotEntity>

    @Query(
        "SELECT * FROM weather_snapshots WHERE locationKey = :locationKey " +
            "AND validAtEpochSec = :validAtEpochSec LIMIT 1",
    )
    suspend fun get(locationKey: String, validAtEpochSec: Long): WeatherSnapshotEntity?

    @Query("SELECT * FROM weather_snapshots ORDER BY locationKey, validAtEpochSec")
    suspend fun getAll(): List<WeatherSnapshotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun replace(rows: List<WeatherSnapshotEntity>)

    @Query("DELETE FROM weather_snapshots WHERE fetchedAtEpochSec < :cutoffEpochSec")
    suspend fun pruneBefore(cutoffEpochSec: Long): Int

    @Query("DELETE FROM weather_snapshots")
    suspend fun deleteAll(): Int
}
