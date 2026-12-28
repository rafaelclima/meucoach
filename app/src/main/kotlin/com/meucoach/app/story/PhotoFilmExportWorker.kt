package com.meucoach.app.story

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.SystemClock
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.meucoach.core.data.epoch.DataEpochStore
import com.meucoach.core.domain.story.ArtRecipe
import com.meucoach.core.domain.story.StoryRecipe
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException

/**
 * WorkManager entry point for the foto viva export (ADR 0108). The plan and the
 * photo record are always resolved from inside the worker, so the export
 * survives the detail screen being closed and the process being killed.
 *
 * The worker runs as a data-sync foreground service: without it Android/Samsung
 * stops the job a few seconds after the app leaves the foreground and the
 * export never finishes.
 */
@HiltWorker
class PhotoFilmExportWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val processor: PhotoFilmExportProcessor,
    private val notifier: PhotoFilmNotifier,
    private val failures: PhotoFilmExportFailureStore,
    private val epochStore: DataEpochStore,
) : CoroutineWorker(appContext, params) {
    override suspend fun getForegroundInfo(): ForegroundInfo = foregroundInfo(
        activityId = inputData.getString(KEY_ACTIVITY_ID).orEmpty(),
        progress = 0f,
        etaSec = null,
    )

    override suspend fun doWork(): Result {
        val input = decodeInput() ?: return Result.failure()
        val epoch = epochStore.current()
        failures.clear(input.activityId)
        enterForeground(input.activityId)

        val outcome = try {
            processor.export(
                activityId = input.activityId,
                storyRecipe = input.storyRecipe,
                artStyle = input.artStyle,
                photoRecord = input.photoRecord,
                forShare = input.forShare,
                onProgress = { fraction, etaSec -> publishProgress(fraction, etaSec, input.forShare) },
            )
        } catch (cancellation: CancellationException) {
            // Cancellation is not a failure: the user cancelled or replaced the export.
            throw cancellation
        } catch (error: Throwable) {
            Log.w(TAG, "Photo film export failed: ${error::class.simpleName}")
            PhotoFilmExportOutcome.Failed(StoryMessages.FILM_EXPORT_FAILED)
        }

        // A reset happened while the film was rendering: do not notify or
        // publish a result that belongs to the previous data generation.
        if (epochStore.current() != epoch) return Result.success()

        return when (outcome) {
            is PhotoFilmExportOutcome.Completed -> {
                notifier.notifyCompleted(input.activityId)
                Result.success(outputData(outcome.result, input.forShare))
            }

            PhotoFilmExportOutcome.Stale -> {
                // Logical cancellation: no failure notification, but the screen
                // needs to know the result was discarded (ADR 0108).
                failures.saveStale(input.activityId)
                Result.failure()
            }

            is PhotoFilmExportOutcome.Failed -> fail(input.activityId, outcome.message)
        }
    }

    private fun decodeInput(): PhotoFilmInput? {
        val raw = listOf(
            inputData.getString(KEY_ACTIVITY_ID)?.takeIf { it.isNotBlank() },
            inputData.getString(KEY_STORY_RECIPE_JSON),
            inputData.getString(KEY_ART_RECIPE_JSON),
            inputData.getString(KEY_PHOTO_RECORD_JSON),
        )
        if (raw.any { it.isNullOrBlank() }) return null
        val activityId = raw[0].orEmpty()
        val photoMetadata = ArtPhotoCodec.decode(raw[3])
            ?.takeIf { it.activityId == activityId }
            ?: return null
        return PhotoFilmInput(
            activityId = activityId,
            storyRecipe = StoryRecipeCodec.decode(raw[1]),
            artStyle = ArtRecipeCodec.decode(raw[2]),
            photoRecord = photoMetadata.record,
            forShare = inputData.getBoolean(KEY_FOR_SHARE, false),
        )
    }

    private data class PhotoFilmInput(
        val activityId: String,
        val storyRecipe: StoryRecipe,
        val artStyle: ArtRecipe,
        val photoRecord: ArtPhotoRecord,
        val forShare: Boolean,
    )

    private fun fail(activityId: String, message: String): Result {
        // FAILED work does not carry outputData to WorkInfo; persist the
        // message so the detail screen can explain what happened.
        failures.saveFailure(activityId, message)
        notifier.notifyFailed(activityId, message)
        return Result.failure()
    }

    private suspend fun enterForeground(activityId: String) {
        // Android 12+ may refuse a background foreground-service start; the
        // export then behaves like before instead of crashing the worker.
        runCatching { setForeground(foregroundInfo(activityId, progress = 0f, etaSec = null)) }
            .onFailure { error -> Log.w(TAG, "Foreground service indisponível: ${error::class.simpleName}") }
    }

    private fun foregroundInfo(activityId: String, progress: Float, etaSec: Int?): ForegroundInfo {
        val notification = notifier.buildProgress(activityId, progress, etaSec)
        return ForegroundInfo(
            PhotoFilmNotification.PROGRESS_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
    }

    /** Throttled coarse progress + notification; WorkManager persists each write. */
    private suspend fun publishProgress(fraction: Float, etaSec: Int?, forShare: Boolean) {
        val activityId = inputData.getString(KEY_ACTIVITY_ID).orEmpty()
        val now = SystemClock.elapsedRealtime()
        if (now - lastProgressMs >= PROGRESS_INTERVAL_MS || fraction >= 1f) {
            lastProgressMs = now
            setProgress(
                workDataOf(
                    KEY_PROGRESS to fraction,
                    KEY_ETA_SEC to (etaSec ?: -1),
                    KEY_FOR_SHARE to forShare,
                ),
            )
        }
        if (now - lastNotificationMs >= NOTIFICATION_INTERVAL_MS || fraction <= 0f || fraction >= 1f) {
            lastNotificationMs = now
            // WorkManager owns the foreground notification: update it through
            // setForeground. Posting our own notification with the same id
            // replaces the FGS notification and Android stops the worker.
            runCatching { setForeground(foregroundInfo(activityId, fraction, etaSec)) }
        }
    }

    private var lastProgressMs = 0L
    private var lastNotificationMs = 0L

    private fun outputData(result: PhotoStoryExport.Published, forShare: Boolean): Data = workDataOf(
        KEY_VIDEO_URI to result.uri.toString(),
        KEY_SAVED_TO_GALLERY to result.savedToGallery,
        KEY_FOR_SHARE to forShare,
        KEY_REUSED to result.reused,
        KEY_COVER_URI to result.coverUri?.toString(),
    )

    companion object {
        const val TAG = "meucoach-photo-film"

        const val KEY_ACTIVITY_ID = "activityId"
        const val KEY_STORY_RECIPE_JSON = "storyRecipeJson"
        const val KEY_ART_RECIPE_JSON = "artRecipeJson"
        const val KEY_PHOTO_RECORD_JSON = "photoRecordJson"
        const val KEY_FOR_SHARE = "forShare"

        const val KEY_PROGRESS = "progress"
        const val KEY_ETA_SEC = "etaSec"

        const val KEY_VIDEO_URI = "videoUri"
        const val KEY_SAVED_TO_GALLERY = "savedToGallery"
        const val KEY_REUSED = "reused"
        const val KEY_COVER_URI = "coverUri"

        private const val PROGRESS_INTERVAL_MS = 600L
        private const val NOTIFICATION_INTERVAL_MS = 1_500L
    }
}
