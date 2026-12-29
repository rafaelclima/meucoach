package com.meucoach.core.data.health

import com.meucoach.core.data.epoch.DataEpochStore
import com.meucoach.core.data.epoch.DataWriteMutex
import com.meucoach.core.data.repository.DailyMetricsRepository
import com.meucoach.core.data.repository.ProfileRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class HealthSyncResult(
    val importedDays: Int,
    val missingPermissions: Set<String>,
    val error: String? = null,
    val from: LocalDate,
    val to: LocalDate,
    val incremental: Boolean,
    /** No profile or a reset happened; the caller must not retry. */
    val skipped: Boolean = false,
    val cancelledByReset: Boolean = false,
    /** Nights dropped as implausible; the UI may explain the absence. */
    val suspectSleepNights: Int = 0,
    /** Valid fragmented nights where only the largest block was used. */
    val fragmentedSleepNights: Int = 0,
    /** Dates whose previously stored sleep is suspect and must be cleared. */
    val suspectSleepDates: Set<LocalDate> = emptySet(),
) {
    init {
        require(suspectSleepNights >= 0) { "Suspect nights must not be negative" }
        require(fragmentedSleepNights >= 0) { "Fragmented nights must not be negative" }
    }
}

/**
 * Shared Health Connect sync used by the app resume, the profile screen and the
 * periodic worker. The first run reads 30 days; later runs start seven days
 * before the last success to catch late-arriving records, clamped to the same
 * 30-day window because this source never requests the history permission.
 * Complete runs persist the date. Partial runs (some required permission
 * missing) save the granted subset and record an attempt for backoff, but do
 * not advance the watermark, so granting the missing permission later
 * backfills this window. Error runs persist neither and retry the same window.
 */
class HealthSyncService(
    private val source: HealthDailySource,
    private val metricsRepository: DailyMetricsRepository,
    private val profileRepository: ProfileRepository,
    private val syncStore: HealthSyncStore,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val epochStore: DataEpochStore? = null,
    private val writeMutex: DataWriteMutex? = null,
) {
    private val mutex = Mutex()

    /** Manual/worker sync. Bypasses the freshness window on purpose. */
    suspend fun sync(): HealthSyncResult = mutex.withLock { syncLocked() }

    /**
     * Automatic sync used when the app resumes. Returns null when the last
     * success is fresh enough or a recent failure is still in backoff, so the
     * caller does not need to know the policy.
     */
    suspend fun syncIfStale(
        maxAge: Duration = STALE_AFTER,
        retryBackoff: Duration = RETRY_BACKOFF,
    ): HealthSyncResult? = mutex.withLock {
        val now = clock.instant()
        val lastSyncedAt = syncStore.lastSyncedAt()
        if (lastSyncedAt != null && Duration.between(lastSyncedAt, now) < maxAge) {
            return@withLock null
        }
        val lastAttemptAt = syncStore.lastAttemptAt()
        if (lastAttemptAt != null && Duration.between(lastAttemptAt, now) < retryBackoff) {
            return@withLock null
        }
        syncLocked(now)
    }

    private suspend fun syncLocked(now: Instant = clock.instant()): HealthSyncResult {
        // Capture the epoch before the first suspension: a reset during the
        // profile load must invalidate everything this run writes.
        val epoch = epochStore?.current()
        val profile = profileRepository.getProfile()
        val zone = profile
            ?.let { runCatching { ZoneId.of(it.timezone) }.getOrNull() }
            ?: ZoneId.systemDefault()
        val today = now.atZone(zone).toLocalDate()
        // Without a profile there is nothing to attach metrics to and no reason
        // to schedule a retry; this is also the state right after a reset.
        if (profile == null) {
            return HealthSyncResult(
                importedDays = 0,
                missingPermissions = emptySet(),
                from = today,
                to = today,
                incremental = false,
                skipped = true,
            )
        }
        if (source.status() != HealthConnectStatus.AVAILABLE) {
            return HealthSyncResult(
                importedDays = 0,
                missingPermissions = source.requiredPermissions,
                error = "Health Connect indisponível neste aparelho.",
                from = today,
                to = today,
                incremental = false,
            )
        }

        val lastSynced = syncStore.lastSyncedDate()
        // The daily source never asks for READ_HEALTH_DATA_HISTORY, so older
        // reads come back empty: clamp the incremental start to the 30-day
        // window, keeping a 7-day overlap for late-arriving records.
        val earliest = today.minusDays(WINDOW_DAYS - 1L)
        val from = lastSynced
            ?.minusDays(INCREMENTAL_OVERLAP_DAYS)
            ?.let { overlap -> if (overlap.isBefore(earliest)) earliest else overlap }
            ?: earliest
        val safeFrom = if (from.isAfter(today)) today else from
        val result = source.read(from = safeFrom, to = today, zoneId = zone)
        if (result.error != null) {
            syncStore.markAttempt(now)
            return HealthSyncResult(
                importedDays = result.days.size,
                missingPermissions = result.missingPermissions,
                error = result.error,
                from = safeFrom,
                to = today,
                incremental = lastSynced != null,
                suspectSleepNights = result.suspectSleepNights,
                fragmentedSleepNights = result.fragmentedSleepNights,
                suspectSleepDates = result.suspectSleepDates,
            )
        }
        // Partial permissions fall through: the granted subset is saved below,
        // but the watermark only advances on a complete run (see marking).
        val partial = result.missingPermissions.isNotEmpty()

        val cancelled = epochStore != null && epochStore.current() != epoch
        if (cancelled) return cancelledByReset(safeFrom, today, lastSynced != null)

        if (result.days.isNotEmpty() || result.suspectSleepDates.isNotEmpty()) {
            val saved = writeMutex?.let { guard ->
                guard.mutex.withLock {
                    if (epochStore != null && epochStore.current() != epoch) {
                        false
                    } else {
                        metricsRepository.saveAll(result.days, clearSleepDates = result.suspectSleepDates)
                        true
                    }
                }
            } ?: run {
                if (epochStore != null && epochStore.current() != epoch) {
                    false
                } else {
                    metricsRepository.saveAll(result.days, clearSleepDates = result.suspectSleepDates)
                    true
                }
            }
            if (!saved) return cancelledByReset(safeFrom, today, lastSynced != null)
        }
        // Recheck the epoch and mark inside the write mutex: a reset holding
        // the same mutex cannot rotate the epoch between the check and the
        // mark, so a stale run never resurrects its watermark. A partial run
        // records only the attempt (retry backoff); the watermark stays put
        // so a later grant backfills the same window.
        val marked = writeMutex?.let { guard ->
            guard.mutex.withLock {
                if (epochStore != null && epochStore.current() != epoch) {
                    false
                } else {
                    if (partial) syncStore.markAttempt(now) else syncStore.markSynced(now, today)
                    true
                }
            }
        } ?: run {
            if (epochStore != null && epochStore.current() != epoch) {
                false
            } else {
                if (partial) syncStore.markAttempt(now) else syncStore.markSynced(now, today)
                true
            }
        }
        if (!marked) return cancelledByReset(safeFrom, today, lastSynced != null)
        return HealthSyncResult(
            importedDays = result.days.size,
            missingPermissions = result.missingPermissions,
            error = null,
            from = safeFrom,
            to = today,
            incremental = lastSynced != null,
            suspectSleepNights = result.suspectSleepNights,
            fragmentedSleepNights = result.fragmentedSleepNights,
            suspectSleepDates = result.suspectSleepDates,
        )
    }

    private fun cancelledByReset(from: LocalDate, to: LocalDate, incremental: Boolean) = HealthSyncResult(
        importedDays = 0,
        missingPermissions = emptySet(),
        error = null,
        from = from,
        to = to,
        incremental = incremental,
        skipped = true,
        cancelledByReset = true,
    )

    companion object {
        const val WINDOW_DAYS = 30L
        const val INCREMENTAL_OVERLAP_DAYS = 7L
        val STALE_AFTER: Duration = Duration.ofHours(6)
        val RETRY_BACKOFF: Duration = Duration.ofMinutes(15)
    }
}
