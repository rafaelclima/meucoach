package com.meucoach.core.data.health

import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import com.meucoach.core.data.epoch.DataEpochStore
import com.meucoach.core.data.epoch.DataWriteMutex
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.SaveActivityResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class HealthExerciseSyncResult(
    val imported: Int = 0,
    val duplicated: Int = 0,
    val replaced: Int = 0,
    val trashConflicts: Int = 0,
    val skippedNonRunning: Int = 0,
    val skippedNoDistance: Int = 0,
    val skippedInvalid: Int = 0,
    val skippedFuture: Int = 0,
    val missingPermissions: Set<String> = emptySet(),
    val error: String? = null,
    val from: LocalDate,
    val to: LocalDate,
    val historyGranted: Boolean = false,
    /** No profile or a reset happened; the caller must not retry blindly. */
    val skipped: Boolean = false,
    val cancelledByReset: Boolean = false,
)

/**
 * Exercise-session counterpart of [HealthSyncService] (ADR 0105): own
 * watermark, monthly chunks on the first backfill, per-session writes under
 * the same write mutex + epoch guard as file imports. The (source, sourceId)
 * identity guard in the repository makes re-reads idempotent.
 */
class HealthConnectExerciseSyncService(
    private val source: HealthExerciseSource,
    private val activityRepository: ActivityRepository,
    private val profileRepository: ProfileRepository,
    private val syncStore: HealthSyncStore,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val epochStore: DataEpochStore? = null,
    private val writeMutex: DataWriteMutex? = null,
) {
    private val mutex = Mutex()

    suspend fun sync(): HealthExerciseSyncResult = mutex.withLock { syncLocked() }

    private sealed interface Prepared {
        data class Ready(
            val zone: ZoneId,
            val today: LocalDate,
            val from: LocalDate,
            val historyGranted: Boolean,
            val epoch: String?,
            /** Distance/heart-rate permissions still missing; empty on a complete run. */
            val missingPermissions: Set<String> = emptySet(),
        ) : Prepared

        data class Done(val result: HealthExerciseSyncResult) : Prepared
    }

    private class Counters {
        var imported: Int = 0
        var duplicated: Int = 0
        var replaced: Int = 0
        var trashConflicts: Int = 0
        var skippedNonRunning: Int = 0
        var skippedNoDistance: Int = 0
        var skippedInvalid: Int = 0
        var skippedFuture: Int = 0
        var mapped: Int = 0
        var capReached: Boolean = false

        fun skip(reason: HealthExerciseSkip) {
            when (reason) {
                HealthExerciseSkip.NON_RUNNING -> skippedNonRunning++
                HealthExerciseSkip.NO_DISTANCE -> skippedNoDistance++
                HealthExerciseSkip.INVALID_DURATION -> skippedInvalid++
                HealthExerciseSkip.FUTURE -> skippedFuture++
            }
        }

        fun tally(outcome: SaveActivityResult) {
            when (outcome) {
                is SaveActivityResult.Saved,
                is SaveActivityResult.Restored,
                -> imported++

                is SaveActivityResult.Duplicate -> duplicated++

                is SaveActivityResult.Replaced -> replaced++

                is SaveActivityResult.ConflictingTrash -> trashConflicts++
            }
        }
    }

    private sealed interface ChunkOutcome {
        data object Completed : ChunkOutcome

        data object Cancelled : ChunkOutcome
    }

    private suspend fun prepare(now: Instant): Prepared {
        // Capture the epoch before the first suspension (profile/status/
        // permissions below): a reset during any of them must invalidate
        // every write and watermark this run may still attempt.
        val epoch = epochStore?.current()
        val profile = profileRepository.getProfile()
        val zone = profile
            ?.let { runCatching { ZoneId.of(it.timezone) }.getOrNull() }
            ?: ZoneId.systemDefault()
        val today = now.atZone(zone).toLocalDate()
        if (profile == null) {
            return Prepared.Done(HealthExerciseSyncResult(from = today, to = today, skipped = true))
        }
        if (source.status() != HealthConnectStatus.AVAILABLE) {
            return Prepared.Done(
                HealthExerciseSyncResult(
                    missingPermissions = source.requiredPermissions,
                    error = "Health Connect indisponível neste aparelho.",
                    from = today,
                    to = today,
                ),
            )
        }
        val granted = runCatching { source.grantedPermissions() }.getOrElse { error ->
            if (error is CancellationException) throw error
            emptySet()
        }
        val missing = source.requiredPermissions - granted
        val historyGranted = source.historyPermission in granted
        // Without the exercise-session permission there is nothing to read.
        // A missing distance/heart-rate permission is only partial: proceed
        // and carry `missing` into the result, without advancing the watermark.
        if (READ_EXERCISE_PERMISSION in missing) {
            return Prepared.Done(
                HealthExerciseSyncResult(
                    missingPermissions = missing,
                    from = today,
                    to = today,
                    historyGranted = historyGranted,
                ),
            )
        }
        val lastSynced = syncStore.lastExerciseSyncDate()
        // Without the history permission Health Connect only serves ~30 days:
        // clamp the incremental start to that window (7-day overlap for late
        // records). With history, keep the full window.
        val from = if (historyGranted) {
            lastSynced?.minusDays(1) ?: today.minusDays(HISTORY_WINDOW_DAYS - 1)
        } else {
            val earliest = today.minusDays(INITIAL_WINDOW_DAYS - 1)
            lastSynced
                ?.minusDays(INCREMENTAL_OVERLAP_DAYS)
                ?.let { overlap -> if (overlap.isBefore(earliest)) earliest else overlap }
                ?: earliest
        }
        return Prepared.Ready(
            zone = zone,
            today = today,
            from = if (from.isAfter(today)) today else from,
            historyGranted = historyGranted,
            epoch = epoch,
            missingPermissions = missing,
        )
    }

    private sealed interface ChunkRun {
        data class Completed(val completedThrough: LocalDate?, val error: String?) : ChunkRun

        data class Cancelled(val completedThrough: LocalDate?) : ChunkRun
    }

    private sealed interface ChunkStep {
        data class Ready(val candidates: List<HealthExerciseCandidate>, val chunkEnd: LocalDate) : ChunkStep

        data object Failed : ChunkStep

        data object Cancelled : ChunkStep
    }

    private suspend fun syncLocked(): HealthExerciseSyncResult {
        val now = clock.instant()
        val ready = when (val prepared = prepare(now)) {
            is Prepared.Done -> return prepared.result
            is Prepared.Ready -> prepared
        }
        val counters = Counters()
        val run = runChunks(ready, now, counters)
        val completedThrough = when (run) {
            is ChunkRun.Completed -> run.completedThrough
            is ChunkRun.Cancelled -> run.completedThrough
        }
        // Mark only after rechecking the epoch, inside the write mutex, so a
        // reset between the last chunk and this point cannot resurrect a
        // watermark for chunks the reset just wiped. Graceful failures keep
        // the chunks completed before the failing one (same epoch). A partial
        // run (missing distance/heart-rate) never marks: only the epoch check
        // below decides the cancelled-by-reset outcome, so a later grant
        // re-reads the same window.
        val markedCurrent = if (ready.missingPermissions.isNotEmpty()) {
            epochStore == null || epochStore.current() == ready.epoch
        } else {
            completedThrough?.let { through ->
                markExerciseSyncedIfEpochCurrent(now, through, ready.epoch)
            } ?: (epochStore == null || epochStore.current() == ready.epoch)
        }
        val epochChanged = !markedCurrent || (epochStore != null && epochStore.current() != ready.epoch)
        if (run is ChunkRun.Cancelled || epochChanged) {
            return HealthExerciseSyncResult(
                from = ready.from,
                to = ready.today,
                historyGranted = ready.historyGranted,
                skipped = true,
                cancelledByReset = true,
            )
        }
        val runError = (run as ChunkRun.Completed).error
        return HealthExerciseSyncResult(
            imported = counters.imported,
            duplicated = counters.duplicated,
            replaced = counters.replaced,
            trashConflicts = counters.trashConflicts,
            skippedNonRunning = counters.skippedNonRunning,
            skippedNoDistance = counters.skippedNoDistance,
            skippedInvalid = counters.skippedInvalid,
            skippedFuture = counters.skippedFuture,
            missingPermissions = ready.missingPermissions,
            error = runError ?: if (counters.capReached) CAP_ERROR_MESSAGE else null,
            from = ready.from,
            to = ready.today,
            historyGranted = ready.historyGranted,
        )
    }

    /** False (and no mark) when a reset rotated the epoch before the watermark could be written. */
    private suspend fun markExerciseSyncedIfEpochCurrent(now: Instant, through: LocalDate, epoch: String?): Boolean {
        val guard = writeMutex
        return if (guard != null) {
            guard.mutex.withLock {
                if (epochStore != null && epochStore.current() != epoch) {
                    false
                } else {
                    syncStore.markExerciseSynced(now, through)
                    true
                }
            }
        } else if (epochStore != null && epochStore.current() != epoch) {
            false
        } else {
            syncStore.markExerciseSynced(now, through)
            true
        }
    }

    private data class ChunkAdvance(val run: ChunkRun, val completedThrough: LocalDate?, val nextStart: LocalDate)

    private suspend fun runChunks(ready: Prepared.Ready, now: Instant, counters: Counters): ChunkRun {
        var completedThrough: LocalDate? = null
        var chunkStart = ready.from
        var run: ChunkRun = ChunkRun.Completed(completedThrough = null, error = null)
        while (run is ChunkRun.Completed && run.error == null && !counters.capReached) {
            val chunkEnd = minOf(chunkStart.plusDays(CHUNK_DAYS - 1), ready.today)
            if (chunkStart.isAfter(ready.today)) break
            val step = readChunk(chunkStart, chunkEnd, ready)
            val advance = advanceAfterStep(step, chunkEnd, now, ready, counters, completedThrough)
            run = advance.run
            completedThrough = advance.completedThrough
            chunkStart = advance.nextStart
        }
        return run
    }

    private suspend fun advanceAfterStep(
        step: ChunkStep,
        chunkEnd: LocalDate,
        now: Instant,
        ready: Prepared.Ready,
        counters: Counters,
        completedThrough: LocalDate?,
    ): ChunkAdvance {
        val afterLast = chunkEnd.plusDays(1)
        return when (step) {
            ChunkStep.Failed -> ChunkAdvance(
                ChunkRun.Completed(completedThrough, READ_ERROR_MESSAGE),
                completedThrough,
                afterLast,
            )

            ChunkStep.Cancelled -> ChunkAdvance(
                ChunkRun.Cancelled(completedThrough),
                completedThrough,
                afterLast,
            )

            is ChunkStep.Ready -> when (processChunk(step.candidates, now, ready.epoch, counters)) {
                ChunkOutcome.Cancelled -> ChunkAdvance(
                    ChunkRun.Cancelled(completedThrough),
                    completedThrough,
                    afterLast,
                )

                ChunkOutcome.Completed -> {
                    val through = if (counters.capReached) completedThrough else chunkEnd
                    ChunkAdvance(ChunkRun.Completed(through, null), through, afterLast)
                }
            }
        }
    }

    private suspend fun readChunk(chunkStart: LocalDate, chunkEnd: LocalDate, ready: Prepared.Ready): ChunkStep {
        val candidates = try {
            source.read(from = chunkStart, to = chunkEnd, zoneId = ready.zone)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            return ChunkStep.Failed
        }
        if (epochStore != null && epochStore.current() != ready.epoch) {
            return ChunkStep.Cancelled
        }
        return ChunkStep.Ready(candidates, chunkEnd)
    }

    private suspend fun processChunk(
        candidates: List<HealthExerciseCandidate>,
        now: Instant,
        epoch: String?,
        counters: Counters,
    ): ChunkOutcome {
        for (candidate in candidates.sortedBy { it.session.startTime }) {
            when (val mapping = HealthConnectExerciseMapper.map(candidate, now)) {
                // Skipped and duplicate candidates never consume the cap: they
                // write nothing new, so excluding them lets a sync walk past
                // a long prefix of them instead of re-hitting the cap on the
                // same prefix every retry and never reaching the new runs.
                is HealthExerciseMapping.Skipped -> counters.skip(mapping.reason)

                is HealthExerciseMapping.Mapped -> {
                    if (counters.mapped >= MAX_SESSIONS_PER_SYNC) {
                        counters.capReached = true
                        break
                    }
                    val outcome = saveMapped(mapping, epoch) ?: return ChunkOutcome.Cancelled
                    if (outcome !is SaveActivityResult.Duplicate) {
                        counters.mapped++
                    }
                    counters.tally(outcome)
                }
            }
        }
        return ChunkOutcome.Completed
    }

    /** Null when a reset rotated the epoch before the write could happen. */
    private suspend fun saveMapped(mapping: HealthExerciseMapping.Mapped, epoch: String?): SaveActivityResult? {
        val guard = writeMutex
        return if (guard != null) {
            guard.mutex.withLock {
                if (epochStore != null && epochStore.current() != epoch) {
                    null
                } else {
                    activityRepository.saveImportedActivity(mapping.activity)
                }
            }
        } else if (epochStore != null && epochStore.current() != epoch) {
            null
        } else {
            activityRepository.saveImportedActivity(mapping.activity)
        }
    }

    private companion object {
        val READ_EXERCISE_PERMISSION: String =
            HealthPermission.getReadPermission(ExerciseSessionRecord::class)
        const val INITIAL_WINDOW_DAYS = 30L
        const val HISTORY_WINDOW_DAYS = 365L
        const val INCREMENTAL_OVERLAP_DAYS = 7L
        const val CHUNK_DAYS = 30L
        const val MAX_SESSIONS_PER_SYNC = 1_000
        const val READ_ERROR_MESSAGE =
            "Não foi possível ler as corridas do Health Connect. Verifique as permissões e tente de novo."
        const val CAP_ERROR_MESSAGE =
            "Limite de corridas por sincronização atingido; sincronize de novo para continuar."
    }
}
