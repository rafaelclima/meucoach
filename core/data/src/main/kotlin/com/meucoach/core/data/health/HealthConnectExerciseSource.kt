package com.meucoach.core.data.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * Exercise-session seam (ADR 0105), mirror of [HealthDailySource]. The
 * exercise permission set is intentionally separate from the daily one: the
 * daily flow is all-or-nothing for sleep/vitals and must not break when the
 * user grants only part of the exercise permissions (or vice versa).
 */
interface HealthExerciseSource {
    /** Read permissions needed to aggregate distance/heart rate per session. */
    val requiredPermissions: Set<String>

    /** Extra permission that lifts the ~30-day read restriction for third-party data. */
    val historyPermission: String

    suspend fun status(): HealthConnectStatus

    suspend fun grantedPermissions(): Set<String>

    suspend fun read(from: LocalDate, to: LocalDate, zoneId: ZoneId): List<HealthExerciseCandidate>
}

/**
 * Android Health Connect adapter for exercise sessions. Aggregates and
 * heart-rate samples are always filtered to the session's own data origin,
 * so two writers of the same run never sum into one session.
 */
class HealthConnectExerciseSource(context: Context) : HealthExerciseSource {
    private val appContext = context.applicationContext

    override val requiredPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
    )

    override val historyPermission: String = HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY

    override suspend fun status(): HealthConnectStatus = when (HealthConnectClient.getSdkStatus(appContext)) {
        HealthConnectClient.SDK_AVAILABLE -> HealthConnectStatus.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectStatus.UPDATE_REQUIRED
        else -> HealthConnectStatus.UNAVAILABLE
    }

    override suspend fun grantedPermissions(): Set<String> {
        if (status() != HealthConnectStatus.AVAILABLE) return emptySet()
        return runCatching {
            HealthConnectClient.getOrCreate(appContext).permissionController.getGrantedPermissions()
        }.getOrElse { emptySet() }
    }

    override suspend fun read(from: LocalDate, to: LocalDate, zoneId: ZoneId): List<HealthExerciseCandidate> {
        if (status() != HealthConnectStatus.AVAILABLE) return emptyList()
        val client = runCatching { HealthConnectClient.getOrCreate(appContext) }.getOrNull() ?: return emptyList()
        val fromInstant = from.atStartOfDay(zoneId).toInstant()
        val toInstant = to.plusDays(1).atStartOfDay(zoneId).toInstant()
        val sessions = client.readAll(
            ReadRecordsRequest(
                recordType = ExerciseSessionRecord::class,
                timeRangeFilter = TimeRangeFilter.between(fromInstant, toInstant),
            ),
        )
        return sessions
            .sortedBy { it.startTime }
            .map { session -> session.toCandidate(client) }
    }

    private suspend fun ExerciseSessionRecord.toCandidate(client: HealthConnectClient): HealthExerciseCandidate {
        val range = TimeRangeFilter.between(startTime, endTime)
        val origin = setOf(metadata.dataOrigin)
        val aggregate = runCatching {
            client.aggregate(
                AggregateRequest(
                    metrics = setOf(
                        DistanceRecord.DISTANCE_TOTAL,
                        HeartRateRecord.BPM_AVG,
                        HeartRateRecord.BPM_MAX,
                        TotalCaloriesBurnedRecord.ENERGY_TOTAL,
                    ),
                    timeRangeFilter = range,
                    dataOriginFilter = origin,
                ),
            )
        }.getOrNull()
        val samples = runCatching {
            client.readAll(
                ReadRecordsRequest(
                    recordType = HeartRateRecord::class,
                    timeRangeFilter = range,
                    dataOriginFilter = origin,
                ),
            )
        }.getOrDefault(emptyList())
            .flatMap { record -> record.samples }
            .filter { it.time >= startTime && it.time <= endTime }
            .map { HealthExerciseHrSample(it.time, it.beatsPerMinute.toInt()) }
        return HealthExerciseCandidate(
            session = this,
            distanceM = aggregate?.get(DistanceRecord.DISTANCE_TOTAL)?.inMeters,
            averageHeartRate = aggregate?.get(HeartRateRecord.BPM_AVG)?.toInt(),
            maxHeartRate = aggregate?.get(HeartRateRecord.BPM_MAX)?.toInt(),
            calories = aggregate?.get(TotalCaloriesBurnedRecord.ENERGY_TOTAL)
                ?.inKilocalories?.roundToInt(),
            heartRateSamples = samples,
        )
    }

    private suspend fun <T : Record> HealthConnectClient.readAll(request: ReadRecordsRequest<T>): List<T> {
        val records = mutableListOf<T>()
        var token: String? = null
        var pages = 0
        do {
            val response = readRecords(
                ReadRecordsRequest(
                    recordType = request.recordType,
                    timeRangeFilter = request.timeRangeFilter,
                    ascendingOrder = request.ascendingOrder,
                    pageSize = request.pageSize,
                    pageToken = token,
                    dataOriginFilter = request.dataOriginFilter,
                ),
            )
            records += response.records
            token = response.pageToken
            pages++
        } while (!token.isNullOrEmpty() && pages < MAX_PAGES)
        return records
    }

    private companion object {
        const val MAX_PAGES = 100
    }
}
