package com.meucoach.app.coach

import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * WorkManager boundary of the model download. Wi-Fi is the default (PRD §6.5):
 * 584 MB on mobile data is never a silent decision.
 */
@Singleton
class WorkManagerCoachDownloadScheduler @Inject constructor(private val workManager: WorkManager) :
    CoachDownloadScheduler {
    override fun enqueue(model: CoachModel) {
        val request = OneTimeWorkRequestBuilder<CoachModelDownloadWorker>()
            .setConstraints(
                Constraints
                    .Builder()
                    .setRequiredNetworkType(NetworkType.UNMETERED)
                    .build(),
            )
            .setInputData(workDataOf(CoachModelDownloadWorker.KEY_MODEL_ID to model.id))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(CoachModelDownloadWorker.TAG)
            .build()
        workManager.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    override suspend fun activeDownload(model: CoachModel): CoachDownloadProgress? = withContext(Dispatchers.IO) {
        val infos = runCatching { workManager.getWorkInfosForUniqueWork(WORK_NAME).get() }.getOrNull()
        val active = infos?.firstOrNull {
            it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED
        } ?: return@withContext null
        val bytes = active.progress.getLong(CoachModelDownloadWorker.KEY_BYTES, 0L)
        val total = active.progress.getLong(CoachModelDownloadWorker.KEY_TOTAL, model.bytes)
        CoachDownloadProgress(bytes, total)
    }

    override fun cancel() {
        workManager.cancelUniqueWork(WORK_NAME)
    }

    companion object {
        const val WORK_NAME = "coach-model-download"
    }
}
