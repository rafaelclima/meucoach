package com.meucoach.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.meucoach.core.data.db.entity.PlannedSessionEntity
import com.meucoach.core.data.db.entity.WeeklyPlanEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TrainingPlanDao {
    @Query("SELECT * FROM weekly_plans WHERE weekStart = :weekStart")
    suspend fun getPlan(weekStart: String): WeeklyPlanEntity?

    @Query("SELECT * FROM weekly_plans WHERE weekStart = :weekStart")
    fun observePlan(weekStart: String): Flow<WeeklyPlanEntity?>

    @Query("SELECT * FROM weekly_plans WHERE weekStart IN (:weekStarts)")
    suspend fun getPlans(weekStarts: List<String>): List<WeeklyPlanEntity>

    @Query("SELECT * FROM weekly_plans WHERE weekStart IN (:weekStarts)")
    fun observePlans(weekStarts: List<String>): Flow<List<WeeklyPlanEntity>>

    @Query("SELECT * FROM planned_sessions WHERE id = :id")
    suspend fun getSession(id: String): PlannedSessionEntity?

    @Query("SELECT * FROM planned_sessions WHERE weekStart = :weekStart ORDER BY date")
    suspend fun getSessions(weekStart: String): List<PlannedSessionEntity>

    @Query("SELECT * FROM planned_sessions WHERE weekStart IN (:weekStarts) ORDER BY weekStart, date")
    suspend fun getSessionsForWeeks(weekStarts: List<String>): List<PlannedSessionEntity>

    @Query("SELECT * FROM planned_sessions WHERE activityId = :activityId LIMIT 1")
    suspend fun getSessionByActivityId(activityId: String): PlannedSessionEntity?

    @Query("SELECT * FROM planned_sessions WHERE activityId IN (:activityIds)")
    suspend fun getSessionsByActivityIds(activityIds: List<String>): List<PlannedSessionEntity>

    @Query("SELECT activityId FROM planned_sessions WHERE activityId IS NOT NULL")
    fun observeLinkedActivityIds(): Flow<List<String>>

    @Query("SELECT activityId FROM planned_sessions WHERE activityId IS NOT NULL AND date >= :fromDate")
    fun observeLinkedActivityIdsSince(fromDate: String): Flow<List<String>>

    @Query("SELECT * FROM planned_sessions WHERE weekStart = :weekStart ORDER BY date")
    fun observeSessions(weekStart: String): Flow<List<PlannedSessionEntity>>

    @Query("SELECT * FROM planned_sessions WHERE weekStart IN (:weekStarts) ORDER BY weekStart, date")
    fun observeSessionsForWeeks(weekStarts: List<String>): Flow<List<PlannedSessionEntity>>

    @Query("SELECT weekStart FROM weekly_plans WHERE weekStart < :weekStart ORDER BY weekStart DESC")
    suspend fun getPlanWeeksBefore(weekStart: String): List<String>

    @Query("SELECT * FROM weekly_plans ORDER BY weekStart")
    suspend fun getAllPlans(): List<WeeklyPlanEntity>

    @Query("SELECT * FROM planned_sessions ORDER BY weekStart, date")
    suspend fun getAllSessions(): List<PlannedSessionEntity>

    @Upsert
    suspend fun upsertPlan(plan: WeeklyPlanEntity)

    @Update
    suspend fun updatePlan(plan: WeeklyPlanEntity): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(sessions: List<PlannedSessionEntity>)

    /**
     * Revision insert: a deterministic ID colliding with a protected row must
     * abort the whole transaction instead of replacing it (ADR 0028).
     */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRevisionSessions(sessions: List<PlannedSessionEntity>)

    /** Only the strictly future `PLANNED` rows may be replaced by a revision. */
    @Query(
        "DELETE FROM planned_sessions WHERE weekStart = :weekStart " +
            "AND date > :afterDate AND status = 'PLANNED'",
    )
    suspend fun deletePlannedSessionsAfter(weekStart: String, afterDate: String): Int

    /**
     * Removes one `PLANNED` row for an explicit move/anticipation. A row that
     * changed status concurrently is protected and returns 0 (ADR 0086).
     */
    @Query("DELETE FROM planned_sessions WHERE id = :id AND status = 'PLANNED'")
    suspend fun deletePlannedSession(id: String): Int

    /**
     * Content revision that also carries the quality decision trail (ADR 0048).
     * The caller loads the row first so status, evidence and timestamps stay
     * untouched; only the content columns below are replaced.
     */
    @Update
    suspend fun updateSession(session: PlannedSessionEntity): Int

    @Query("DELETE FROM planned_sessions WHERE weekStart = :weekStart")
    suspend fun deleteSessions(weekStart: String): Int

    @Query("DELETE FROM planned_sessions")
    suspend fun deleteAllSessions(): Int

    @Query("DELETE FROM weekly_plans WHERE weekStart = :weekStart")
    suspend fun deletePlan(weekStart: String): Int

    @Query("DELETE FROM weekly_plans")
    suspend fun deleteAllPlans(): Int

    @Query(
        "UPDATE planned_sessions SET status = 'DONE', completionEvidence = :evidence, " +
            "executionId = :executionId, activityId = :activityId, completedAt = :completedAt, " +
            "closureReason = NULL, closedAt = NULL, skipReason = NULL " +
            "WHERE id = :id AND status != 'DONE'",
    )
    suspend fun markDone(
        id: String,
        evidence: String,
        executionId: String?,
        activityId: String?,
        completedAt: Long,
    ): Int

    /**
     * Corrects an explicit manual declaration by attaching the real activity.
     * Only a DONE/MANUAL row can be upgraded; status and completion time stay.
     */
    @Query(
        "UPDATE planned_sessions SET completionEvidence = :evidence, executionId = :executionId, " +
            "activityId = :activityId, completedAt = :completedAt " +
            "WHERE id = :id AND status = 'DONE' AND completionEvidence = 'MANUAL'",
    )
    suspend fun replaceManualEvidence(
        id: String,
        evidence: String,
        executionId: String?,
        activityId: String?,
        completedAt: Long,
    ): Int

    /**
     * Repairs a same-day legacy completion by attaching the imported run. Only
     * a DONE/LEGACY_UNVERIFIED row without any link can be repaired; older
     * migrated history is never matched by the use case (ADR 0050 §2.4).
     */
    @Query(
        "UPDATE planned_sessions SET status = 'DONE', completionEvidence = 'ACTIVITY', " +
            "executionId = :executionId, activityId = :activityId, completedAt = :completedAt " +
            "WHERE id = :id AND status = 'DONE' AND completionEvidence = 'LEGACY_UNVERIFIED' " +
            "AND activityId IS NULL AND executionId IS NULL",
    )
    suspend fun repairLegacyEvidence(id: String, executionId: String, activityId: String, completedAt: Long): Int

    /**
     * Reverts a historical activity link (ADR 0106): only the exact
     * DONE/ACTIVITY row whose execution and activity still match returns to
     * PLANNED, clearing the completion fields. Plan version/revisions stay
     * untouched. Returns 0 when the session changed concurrently.
     */
    @Query(
        "UPDATE planned_sessions SET status = 'PLANNED', completionEvidence = NULL, " +
            "executionId = NULL, activityId = NULL, completedAt = NULL " +
            "WHERE id = :id AND status = 'DONE' AND completionEvidence = 'ACTIVITY' " +
            "AND executionId = :executionId AND activityId = :activityId",
    )
    suspend fun undoActivityCompletion(id: String, executionId: String, activityId: String): Int

    @Query(
        "UPDATE planned_sessions SET status = 'CLOSED', closureReason = :reason, " +
            "skipReason = :note, closedAt = :closedAt, completedAt = NULL, " +
            "completionEvidence = NULL, executionId = NULL, activityId = NULL " +
            "WHERE id = :id AND status = 'PLANNED'",
    )
    suspend fun close(id: String, reason: String, note: String?, closedAt: Long): Int

    /** ADR 0025: a trashed activity cannot keep proving a session. */
    @Query(
        "UPDATE planned_sessions SET completionEvidence = 'LEGACY_UNVERIFIED' " +
            "WHERE activityId = :activityId AND status = 'DONE' AND completionEvidence = 'ACTIVITY'",
    )
    suspend fun suspendActivityEvidence(activityId: String): Int

    @Query(
        "UPDATE planned_sessions SET completionEvidence = 'ACTIVITY' " +
            "WHERE activityId = :activityId AND status = 'DONE' " +
            "AND completionEvidence = 'LEGACY_UNVERIFIED'",
    )
    suspend fun restoreActivityEvidence(activityId: String): Int

    /** Purge removes the link but keeps an honest, unverified historical record. */
    @Query(
        "UPDATE planned_sessions SET activityId = NULL, executionId = NULL, " +
            "completionEvidence = 'LEGACY_UNVERIFIED' " +
            "WHERE activityId = :activityId AND status = 'DONE'",
    )
    suspend fun purgeActivityLink(activityId: String): Int
}
