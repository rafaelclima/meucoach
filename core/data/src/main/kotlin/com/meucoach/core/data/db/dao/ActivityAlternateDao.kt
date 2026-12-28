package com.meucoach.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.meucoach.core.data.db.entity.ActivityAlternateEntity
import com.meucoach.core.model.ActivitySource
import kotlinx.coroutines.flow.Flow

@Dao
interface ActivityAlternateDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(alternate: ActivityAlternateEntity)

    @Query("SELECT * FROM activity_alternates WHERE activityId = :activityId ORDER BY importedAt")
    suspend fun getForActivity(activityId: String): List<ActivityAlternateEntity>

    @Query("SELECT activityId, source FROM activity_alternates ORDER BY importedAt")
    fun observeSources(): Flow<List<ActivitySourceRow>>

    @Query(
        "SELECT alt.activityId AS activityId, alt.source AS source FROM activity_alternates alt " +
            "INNER JOIN activities act ON act.id = alt.activityId " +
            "WHERE act.deletedAt IS NULL AND act.startTimeUtc >= :fromUtc ORDER BY alt.importedAt",
    )
    fun observeSourcesSince(fromUtc: Long): Flow<List<ActivitySourceRow>>

    @Query("SELECT activityId, source FROM activity_alternates WHERE activityId = :activityId ORDER BY importedAt")
    fun observeSourcesForActivity(activityId: String): Flow<List<ActivitySourceRow>>

    @Query("SELECT activityId, source FROM activity_alternates ORDER BY importedAt")
    suspend fun getAllSources(): List<ActivitySourceRow>

    @Query("SELECT * FROM activity_alternates WHERE sourceFileSha256 = :sha256 LIMIT 1")
    suspend fun findBySha256(sha256: String): ActivityAlternateEntity?

    @Query("SELECT * FROM activity_alternates WHERE source = :source AND sourceId = :sourceId LIMIT 1")
    suspend fun findBySourceAndSourceId(source: ActivitySource, sourceId: String): ActivityAlternateEntity?

    @Query("DELETE FROM activity_alternates WHERE activityId = :activityId")
    suspend fun deleteForActivity(activityId: String): Int
}

data class ActivitySourceRow(val activityId: String, val source: ActivitySource)
