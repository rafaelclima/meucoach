package com.meucoach.app.coach

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.SystemClock
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException

/**
 * Foreground WorkManager download of the local coach model (L3, ADR 0084).
 *
 * The worker updates [FileCoachModelStore] while it runs, so the settings
 * screen reflects progress even after the activity is recreated. A retry keeps
 * the `.part` file and resumes with `Range`; a permanent integrity failure does
 * not loop forever.
 */
@HiltWorker
class CoachModelDownloadWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val store: FileCoachModelStore,
    private val downloader: CoachModelDownloader,
    private val notifier: CoachModelNotifier,
) : CoroutineWorker(appContext, params) {

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val model = inputData.getString(KEY_MODEL_ID)
            ?.let(CoachModelCatalog::byId)
            ?: CoachModelCatalog.default
        return foregroundInfo(notifier.buildProgress(0L, model.bytes))
    }

    @Suppress("SwallowedException") // Any failure maps to the retry policy; the cause is not user-facing.
    override suspend fun doWork(): Result {
        val modelId = inputData.getString(KEY_MODEL_ID) ?: CoachModelCatalog.default.id
        val model = CoachModelCatalog.byId(modelId) ?: CoachModelCatalog.default
        val partFile = store.partFile(model)
        store.reportDownloading(0L, model.bytes)
        enterForeground(notifier.buildProgress(0L, model.bytes))

        val outcome = try {
            downloader.download(
                model = model,
                partFile = partFile,
                freeBytes = store.freeBytes(),
                onProgress = ::publishProgress,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            CoachModelDownloadResult.NetworkFailure
        }

        return when (outcome) {
            CoachModelDownloadResult.Success -> {
                store.reportVerifying()
                enterForeground(notifier.buildVerifying())
                store.reportInstalled(model, partFile, store.modelFile(model))
                if (store.state.value is CoachModelState.Installed) {
                    notifier.notifyCompleted()
                    Result.success()
                } else {
                    notifier.notifyFailed(INSTALL_FAILED)
                    Result.failure()
                }
            }

            is CoachModelDownloadResult.InsufficientSpace -> {
                val message = "Faltam ${formatMegabytes(outcome.requiredBytes - outcome.freeBytes)} livres " +
                    "para baixar o modelo."
                store.reportInsufficientSpace(outcome.requiredBytes, outcome.freeBytes)
                notifier.notifyFailed(message)
                Result.failure()
            }

            CoachModelDownloadResult.IntegrityMismatch -> {
                store.reportFailed(INTEGRITY_FAILED)
                notifier.notifyFailed(INTEGRITY_FAILED)
                Result.failure()
            }

            CoachModelDownloadResult.NetworkFailure ->
                if (runAttemptCount < MAX_ATTEMPTS) {
                    Result.retry()
                } else {
                    store.reportFailed(NETWORK_FAILED)
                    notifier.notifyFailed(NETWORK_FAILED)
                    Result.failure()
                }
        }
    }

    private suspend fun publishProgress(downloadedBytes: Long, totalBytes: Long) {
        store.reportDownloading(downloadedBytes, totalBytes)
        val now = SystemClock.elapsedRealtime()
        if (
            downloadedBytes >= totalBytes ||
            now - lastProgressMs >= PROGRESS_INTERVAL_MS
        ) {
            lastProgressMs = now
            setProgress(
                workDataOf(
                    KEY_BYTES to downloadedBytes,
                    KEY_TOTAL to totalBytes,
                ),
            )
        }
        if (
            downloadedBytes >= totalBytes ||
            now - lastNotificationMs >= NOTIFICATION_INTERVAL_MS
        ) {
            lastNotificationMs = now
            enterForeground(notifier.buildProgress(downloadedBytes, totalBytes))
        }
    }

    private suspend fun enterForeground(notification: android.app.Notification) {
        // A background start may be refused on Android 12+; the download then
        // continues as a normal worker instead of crashing.
        runCatching { setForeground(foregroundInfo(notification)) }
    }

    private fun foregroundInfo(notification: android.app.Notification): ForegroundInfo = ForegroundInfo(
        CoachModelNotification.PROGRESS_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
    )

    private var lastProgressMs = 0L
    private var lastNotificationMs = 0L

    companion object {
        const val TAG = "coach-model-download"
        const val KEY_MODEL_ID = "modelId"
        const val KEY_BYTES = "bytes"
        const val KEY_TOTAL = "total"

        private const val PROGRESS_INTERVAL_MS = 500L
        private const val NOTIFICATION_INTERVAL_MS = 1_500L
        private const val MAX_ATTEMPTS = 3
        private const val INTEGRITY_FAILED =
            "O arquivo baixado não confere. Tente baixar de novo."
        private const val NETWORK_FAILED =
            "Não foi possível baixar o modelo. Verifique a conexão e tente de novo."
        private const val INSTALL_FAILED = "Não foi possível instalar o modelo baixado."
    }
}
