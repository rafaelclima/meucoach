package com.meucoach.app.health

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import com.meucoach.core.data.health.HealthSyncResult
import com.meucoach.core.data.health.HealthSyncService
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException

@HiltWorker
class HealthSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val syncService: HealthSyncService,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = try {
        healthSyncWorkResult(syncService.syncIfStale())
    } catch (cancellation: CancellationException) {
        // Cancellation is WorkManager stopping us, not a sync failure to retry.
        throw cancellation
    } catch (_: Exception) {
        Result.retry()
    }

    companion object {
        const val TAG = "meucoach-health-sync"
    }
}

/**
 * WorkManager outcome for one stale-check sync. A null result means the last
 * success is fresh (or a recent failure is still in backoff): nothing to do,
 * so the periodic slot simply succeeds without a full sync. A real error
 * without missing permissions keeps the previous retry classification.
 */
internal fun healthSyncWorkResult(result: HealthSyncResult?): ListenableWorker.Result = when {
    result == null -> ListenableWorker.Result.success()
    result.error != null && result.missingPermissions.isEmpty() -> ListenableWorker.Result.retry()
    else -> ListenableWorker.Result.success()
}
