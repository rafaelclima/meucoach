package com.meucoach.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Sport

/**
 * Persisted activity aggregate. Samples live in [SampleBlobEntity]; laps are
 * stored separately to keep list queries cheap.
 */
@Entity(
    tableName = "activities",
    indices = [
        Index("startTimeUtc"),
        Index("sport", "startTimeUtc"),
        Index(value = ["sourceFileSha256"], unique = true),
    ],
)
data class ActivityEntity(
    @PrimaryKey val id: String,
    val source: ActivitySource,
    val sourceId: String?,
    val sourceFileSha256: String?,
    val sport: Sport,
    val subSport: String?,
    val startTimeUtc: Long,
    val zoneId: String,
    val localDate: String,
    val durationSec: Int,
    val movingTimeSec: Int?,
    val distanceM: Double,
    val averagePaceSecPerKm: Double?,
    val bestPaceSecPerKm: Double?,
    val averageHeartRate: Int?,
    val maxHeartRate: Int?,
    val averageCadenceSpm: Int?,
    val maxCadenceSpm: Int?,
    val averagePowerW: Int?,
    val maxPowerW: Int?,
    val averageStepLengthM: Double?,
    val elevationGainM: Double?,
    val elevationLossM: Double?,
    val calories: Int?,
    val trainingEffectAerobic: Double?,
    val trainingEffectAnaerobic: Double?,
    val trainingLoadPeak: Double?,
    val deviceName: String?,
    val rawFilePath: String?,
    val parserVersion: String,
    val importedAt: Long,
    val deletedAt: Long? = null,
    /** Where it happened (ADR 0085); UNKNOWN until stated by parser or user. */
    val modality: ActivityModality = ActivityModality.UNKNOWN,
    val modalitySource: ModalitySource? = null,
    /** Declared average treadmill incline %; null when unknown (never 0). */
    val inclinePercent: Double? = null,
    /**
     * False when the file had no distance (ADR 0101). [distanceM] is then the
     * zero placeholder and must not be read as a measurement.
     */
    @ColumnInfo(defaultValue = "1") val hasDistance: Boolean = true,
    /** Parser warnings in pt-BR as a JSON array; null/legacy means no warnings. */
    val importWarnings: String? = null,
    /** User-recorded perceived effort (1–10) for this run; record-only, never load (ADR 0107). */
    val userRpe: Int? = null,
    /** User note about the run (trimmed, max 200 chars); record-only, never load (ADR 0107). */
    val userNote: String? = null,
    /** Epoch ms when the user recorded RPE/note; null unless one of them exists (ADR 0107). */
    val userFeedbackAt: Long? = null,
)
