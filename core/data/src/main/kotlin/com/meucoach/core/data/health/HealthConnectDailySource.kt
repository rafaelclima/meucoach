package com.meucoach.core.data.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.meucoach.core.domain.health.HealthMetricsAggregator
import com.meucoach.core.domain.health.HealthRawData
import com.meucoach.core.domain.health.HealthSample
import com.meucoach.core.domain.health.HealthSleepSession
import com.meucoach.core.model.DailyMetrics
import kotlinx.coroutines.CancellationException
import java.time.LocalDate
import java.time.ZoneId

enum class HealthConnectStatus {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE,
}

data class HealthConnectReadResult(
    val days: List<DailyMetrics>,
    val missingPermissions: Set<String>,
    val error: String? = null,
    /** Nights dropped because they were implausible, never treated as short. */
    val suspectSleepNights: Int = 0,
    /** Valid nights whose largest block was used instead of summing pieces. */
    val fragmentedSleepNights: Int = 0,
    /** Dates with a suspect night; their stored sleep must be cleared. */
    val suspectSleepDates: Set<LocalDate> = emptySet(),
) {
    init {
        require(suspectSleepNights >= 0) { "Suspect nights must not be negative" }
        require(fragmentedSleepNights >= 0) { "Fragmented nights must not be negative" }
    }
}

/** Platform status plus granted permissions, fetched with a single status check. */
data class HealthAccessSnapshot(val status: HealthConnectStatus, val grantedPermissions: Set<String>)

interface HealthDailySource {
    val requiredPermissions: Set<String>

    suspend fun status(): HealthConnectStatus

    suspend fun grantedPermissions(): Set<String>

    suspend fun statusAndGrantedPermissions(): HealthAccessSnapshot =
        HealthAccessSnapshot(status(), grantedPermissions())

    suspend fun read(from: LocalDate, to: LocalDate, zoneId: ZoneId): HealthConnectReadResult
}

internal enum class DailyMetricKind {
    SLEEP,
    RESTING_HEART_RATE,
    HRV,
    SPO2,
}

/** Pure partial-permissions planner: the kinds whose permission was granted. */
internal fun grantedDailyKinds(
    granted: Set<String>,
    requiredByKind: Map<DailyMetricKind, String>,
): Set<DailyMetricKind> = requiredByKind.filterValues { it in granted }.keys.toSet()

/**
 * Android Health Connect adapter. The pure aggregation lives in core:domain;
 * this class only talks to the platform and maps records to canonical inputs.
 */
class HealthConnectDailySource(context: Context) : HealthDailySource {
    private val appContext = context.applicationContext

    private val requiredByKind: Map<DailyMetricKind, String> = mapOf(
        DailyMetricKind.SLEEP to HealthPermission.getReadPermission(SleepSessionRecord::class),
        DailyMetricKind.RESTING_HEART_RATE to
            HealthPermission.getReadPermission(RestingHeartRateRecord::class),
        DailyMetricKind.HRV to HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class),
        DailyMetricKind.SPO2 to HealthPermission.getReadPermission(OxygenSaturationRecord::class),
    )

    override val requiredPermissions: Set<String> = requiredByKind.values.toSet()

    override suspend fun status(): HealthConnectStatus = when (HealthConnectClient.getSdkStatus(appContext)) {
        HealthConnectClient.SDK_AVAILABLE -> HealthConnectStatus.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectStatus.UPDATE_REQUIRED
        else -> HealthConnectStatus.UNAVAILABLE
    }

    override suspend fun grantedPermissions(): Set<String> = statusAndGrantedPermissions().grantedPermissions

    override suspend fun statusAndGrantedPermissions(): HealthAccessSnapshot {
        val current = status()
        val granted = if (current == HealthConnectStatus.AVAILABLE) grantedPermissionsFromClient() else emptySet()
        return HealthAccessSnapshot(current, granted)
    }

    private suspend fun grantedPermissionsFromClient(): Set<String> = runCatching {
        HealthConnectClient.getOrCreate(appContext).permissionController.getGrantedPermissions()
    }.getOrElse { error ->
        if (error is CancellationException) throw error
        emptySet()
    }

    override suspend fun read(from: LocalDate, to: LocalDate, zoneId: ZoneId): HealthConnectReadResult {
        if (status() != HealthConnectStatus.AVAILABLE) {
            return HealthConnectReadResult(
                days = emptyList(),
                missingPermissions = requiredPermissions,
                error = "Health Connect indisponível neste aparelho.",
            )
        }
        val client = runCatching { HealthConnectClient.getOrCreate(appContext) }.getOrElse { error ->
            if (error is CancellationException) throw error
            return HealthConnectReadResult(emptyList(), requiredPermissions, "Health Connect indisponível.")
        }
        val granted = runCatching { client.permissionController.getGrantedPermissions() }
            .getOrElse { error ->
                if (error is CancellationException) throw error
                emptySet()
            }
        val missing = requiredPermissions - granted
        // Partial permissions: read only the granted kinds and report the rest
        // as missing alongside the aggregated subset. Nothing granted means
        // no metric read at all.
        val grantedKinds = grantedDailyKinds(granted, requiredByKind)
        if (grantedKinds.isEmpty()) {
            return HealthConnectReadResult(emptyList(), missing)
        }

        val fromInstant = from.atStartOfDay(zoneId).toInstant()
        val toInstant = to.plusDays(1).atStartOfDay(zoneId).toInstant()
        return try {
            val raw = HealthRawData(
                sleepSessions = if (DailyMetricKind.SLEEP in grantedKinds) {
                    client.readAll(
                        ReadRecordsRequest(
                            recordType = SleepSessionRecord::class,
                            timeRangeFilter = TimeRangeFilter.between(fromInstant, toInstant),
                        ),
                    ).map { it.toHealthSleepSession() }
                } else {
                    emptyList()
                },
                restingHeartRates = if (DailyMetricKind.RESTING_HEART_RATE in grantedKinds) {
                    client.readAll(
                        ReadRecordsRequest(
                            recordType = RestingHeartRateRecord::class,
                            timeRangeFilter = TimeRangeFilter.between(fromInstant, toInstant),
                        ),
                    ).map { HealthSample(it.time, it.beatsPerMinute.toDouble()) }
                } else {
                    emptyList()
                },
                hrvRmssd = if (DailyMetricKind.HRV in grantedKinds) {
                    client.readAll(
                        ReadRecordsRequest(
                            recordType = HeartRateVariabilityRmssdRecord::class,
                            timeRangeFilter = TimeRangeFilter.between(fromInstant, toInstant),
                        ),
                    ).map { HealthSample(it.time, it.heartRateVariabilityMillis) }
                } else {
                    emptyList()
                },
                oxygenSaturation = if (DailyMetricKind.SPO2 in grantedKinds) {
                    client.readAll(
                        ReadRecordsRequest(
                            recordType = OxygenSaturationRecord::class,
                            timeRangeFilter = TimeRangeFilter.between(fromInstant, toInstant),
                        ),
                    ).map { HealthSample(it.time, it.percentage.value) }
                } else {
                    emptyList()
                },
            )
            val aggregation = HealthMetricsAggregator.aggregateWithDiagnostics(raw, zoneId, from, to)
            HealthConnectReadResult(
                days = aggregation.days,
                missingPermissions = missing,
                suspectSleepNights = aggregation.suspectSleepNights,
                fragmentedSleepNights = aggregation.fragmentedSleepNights,
                suspectSleepDates = aggregation.suspectSleepDates,
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            HealthConnectReadResult(
                days = emptyList(),
                missingPermissions = missing,
                error = "Não foi possível ler o Health Connect. " +
                    "Verifique as permissões e tente de novo.",
            )
        }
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
                ),
            )
            records += response.records
            token = response.pageToken
            pages++
        } while (!token.isNullOrEmpty() && pages < MAX_PAGES)
        if (!token.isNullOrEmpty()) {
            // Never hand a truncated read back as complete: the caller must
            // surface an error and retry instead of persisting partial days.
            error("Leitura do Health Connect truncada pela paginação.")
        }
        return records
    }

    private companion object {
        const val MAX_PAGES = 100
    }
}

/**
 * Health Connect 1.1.0 exposes optional `stages` (including AWAKE), but the
 * provider's session semantics are unconfirmed; the whole start..end interval
 * stays canonical and stages are not subtracted (ADR 0049 §13, T-29).
 */
internal fun SleepSessionRecord.toHealthSleepSession(): HealthSleepSession = HealthSleepSession(startTime, endTime)
