package com.meucoach.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ModalitySource

/**
 * A second file that describes an activity already stored in [ActivityEntity].
 *
 * The canonical row keeps the richest source (FIT > TCX > GPX); every other
 * file is recorded here so provenance is not lost when a richer format
 * replaces the aggregate.
 */
@Entity(
    tableName = "activity_alternates",
    foreignKeys = [
        ForeignKey(
            entity = ActivityEntity::class,
            parentColumns = ["id"],
            childColumns = ["activityId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("activityId"),
        Index(value = ["sourceFileSha256"], unique = true),
    ],
)
data class ActivityAlternateEntity(
    @PrimaryKey val id: String,
    val activityId: String,
    val source: ActivitySource,
    val sourceId: String?,
    val sourceFileSha256: String?,
    val rawFilePath: String?,
    val parserVersion: String,
    val importedAt: Long,
    val sampleCount: Int,
    val durationSec: Int,
    val distanceM: Double,
    /** Modality stated by this alternate file (ADR 0085); UNKNOWN when unstated. */
    val modality: ActivityModality = ActivityModality.UNKNOWN,
    val modalitySource: ModalitySource? = null,
    /** False when the alternate file had no distance (ADR 0101); [distanceM] is placeholder zero. */
    @ColumnInfo(defaultValue = "1") val hasDistance: Boolean = true,
)
