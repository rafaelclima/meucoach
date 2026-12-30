package com.meucoach.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.meucoach.core.domain.prescription.SessionClosureReason
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DataConfidence
import java.time.LocalDate

@Entity(tableName = "weekly_plans")
data class WeeklyPlanEntity(
    @PrimaryKey val weekStart: String,
    val createdAt: Long,
    val createdOn: String,
    val confidence: DataConfidence,
    val rationale: String,
    val weeklyMinutes: Int,
    val longRunMinutes: Int?,
    val qualityCount: Int,
    val ruleIdsJson: String,
    val evidenceIdsJson: String,
    /** Monotonic plan version; every accepted revision increments it (ADR 0028). */
    @ColumnInfo(defaultValue = "1") val version: Int = 1,
    /** Reason of the last accepted revision; null for the original version. */
    val revisionReason: String? = null,
    /** Epoch millis of the last accepted revision; null for the original version. */
    val revisedAt: Long? = null,
    /** Hash of the inputs that produced this version; null when unknown (legacy v12). */
    val inputsHash: String? = null,
    /** Availability baseline of this version; null when unknown (legacy v12). */
    val availabilityHash: String? = null,
    /** Version of the planning fingerprint that generated this version; null for legacy rows. */
    val generatedFromFingerprintVersion: String? = null,
    /** Planning fingerprint that generated this version; null for legacy rows. */
    val generatedFromFingerprint: String? = null,
    /** Minimal JSON snapshot (allowlist) of the profile that generated this version. */
    val generatedFromProfileSnapshotJson: String? = null,
    /** Version of the last evaluated planning fingerprint; advances on `NoChange` too. */
    val lastEvaluatedFingerprintVersion: String? = null,
    /** Last evaluated planning fingerprint; distinct from provenance (ADR 0031). */
    val lastEvaluatedFingerprint: String? = null,
    /** Hash of the timezone that defined today/week start at the last evaluation. */
    val temporalContextHash: String? = null,
    /** Last evaluated race event context; advances on NoChange too; null for legacy rows. */
    val lastEvaluatedRaceContextHash: String? = null,
    /**
     * Engine version that generated this plan (ADR 0048 §2.3). Rows migrated
     * from v17 predate the column and read the v6 default.
     */
    @ColumnInfo(defaultValue = "'weekly-plan-v6'") val generatorVersion: String = "weekly-plan-v6",
)

@Entity(
    tableName = "planned_sessions",
    foreignKeys = [
        ForeignKey(
            entity = WeeklyPlanEntity::class,
            parentColumns = ["weekStart"],
            childColumns = ["weekStart"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("weekStart"),
        Index("date"),
        // ADR 0024: one activity can be linked to at most one session.
        Index(value = ["activityId"], unique = true),
    ],
)
data class PlannedSessionEntity(
    @PrimaryKey val id: String,
    val weekStart: String,
    val date: String,
    val type: WorkoutType,
    val title: String,
    val durationMin: Int?,
    val rationale: String,
    val ruleIdsJson: String,
    val evidenceIdsJson: String,
    val targetsJson: String,
    val status: SessionStatus,
    val skipReason: String?,
    val completedAt: Long?,
    val completionEvidence: CompletionEvidence? = null,
    val executionId: String? = null,
    val activityId: String? = null,
    val closureReason: SessionClosureReason? = null,
    val closedAt: Long? = null,
    /**
     * Executable structure as versioned JSON (ADR 0047 §2.1, ADR 0048 §2.3).
     * Null for legacy rows and sessions without a prescription; malformed or
     * unknown payloads decode as null, never as a partial structure.
     */
    val structureJson: String? = null,
    /** Nature of the strong stimulus; null for legacy rows and non-quality sessions. */
    val qualityKind: String? = null,
    /** Why the plan created or withheld the opportunity; null for legacy rows. */
    val planDecisionCode: String? = null,
    /** Human-readable cause of the plan decision; null for legacy rows. */
    val planDecisionDetail: String? = null,
)

fun plannedSessionId(weekStart: LocalDate, date: LocalDate): String = "$weekStart-$date"
