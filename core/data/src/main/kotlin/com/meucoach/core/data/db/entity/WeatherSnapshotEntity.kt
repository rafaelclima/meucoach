package com.meucoach.core.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Cached hourly weather for one city centroid (ADR 0079).
 *
 * One row per location/hour: a newer forecast replaces the previous value for
 * the same `(locationKey, validAtEpochSec)`. Applied provenance is a separate
 * concern for P2-07b, so the cache can be refreshed without rewriting a past
 * decision.
 */
@Entity(
    tableName = "weather_snapshots",
    indices = [
        Index(value = ["locationKey", "validAtEpochSec"], unique = true),
        Index("fetchedAtEpochSec"),
    ],
)
data class WeatherSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val locationKey: String,
    val validAtEpochSec: Long,
    val fetchedAtEpochSec: Long,
    val temperatureC: Double?,
    val dewPointC: Double?,
    val apparentTemperatureC: Double?,
    val relativeHumidityPct: Double?,
    val precipitationProbabilityPct: Double?,
    val weatherCode: Int?,
    val windSpeedKph: Double?,
    val source: String,
    val timezone: String,
)
