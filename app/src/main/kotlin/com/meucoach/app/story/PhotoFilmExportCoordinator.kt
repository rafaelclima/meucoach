package com.meucoach.app.story

import androidx.work.BackoffPolicy
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.meucoach.core.domain.story.ArtRecipe
import com.meucoach.core.domain.story.StoryRecipe
import kotlinx.coroutines.flow.Flow
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * Boundary between the detail screen and the background foto viva export
 * (ADR 0108, same seam as [StoryExportCoordinator]).
 */
interface PhotoFilmExportCoordinator {
    /**
     * Enqueues the export as unique per-activity work. REPLACE so a new request
     * with a fresh recipe/photo cannot run behind a stale one.
     */
    fun enqueue(
        activityId: String,
        storyRecipe: StoryRecipe,
        artRecipe: ArtRecipe,
        photoRecord: ArtPhotoRecord,
        forShare: Boolean,
    )

    fun observe(activityId: String): Flow<List<WorkInfo>>

    fun cancel(activityId: String)

    companion object {
        fun uniqueName(activityId: String): String = "photo-film-export-$activityId"

        /**
         * Work input as a pure function: WorkInfo does not expose it for tests.
         * The style recipe travels without background/photo (`ArtRecipeCodec`
         * owns only style); the per-activity record travels in its own codec.
         */
        internal fun buildInput(
            activityId: String,
            storyRecipe: StoryRecipe,
            artRecipe: ArtRecipe,
            photoRecord: ArtPhotoRecord,
            forShare: Boolean,
        ): Data = Data.Builder()
            .putString(PhotoFilmExportWorker.KEY_ACTIVITY_ID, activityId)
            .putString(PhotoFilmExportWorker.KEY_STORY_RECIPE_JSON, StoryRecipeCodec.encode(storyRecipe))
            .putString(PhotoFilmExportWorker.KEY_ART_RECIPE_JSON, ArtRecipeCodec.encode(artRecipe))
            .putString(
                PhotoFilmExportWorker.KEY_PHOTO_RECORD_JSON,
                ArtPhotoCodec.encode(activityId, photoRecord),
            )
            .putBoolean(PhotoFilmExportWorker.KEY_FOR_SHARE, forShare)
            .build()
    }
}

/** WorkManager-backed coordinator (ADR 0108). */
class WorkManagerPhotoFilmExportCoordinator @Inject constructor(private val workManager: WorkManager) :
    PhotoFilmExportCoordinator {
    override fun enqueue(
        activityId: String,
        storyRecipe: StoryRecipe,
        artRecipe: ArtRecipe,
        photoRecord: ArtPhotoRecord,
        forShare: Boolean,
    ) {
        val request = OneTimeWorkRequestBuilder<PhotoFilmExportWorker>()
            .setInputData(
                PhotoFilmExportCoordinator.buildInput(
                    activityId = activityId,
                    storyRecipe = storyRecipe,
                    artRecipe = artRecipe,
                    photoRecord = photoRecord,
                    forShare = forShare,
                ),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_MS, TimeUnit.MILLISECONDS)
            .addTag(PhotoFilmExportWorker.TAG)
            .build()
        workManager.enqueueUniqueWork(
            PhotoFilmExportCoordinator.uniqueName(activityId),
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    override fun observe(activityId: String): Flow<List<WorkInfo>> =
        workManager.getWorkInfosForUniqueWorkFlow(PhotoFilmExportCoordinator.uniqueName(activityId))

    override fun cancel(activityId: String) {
        workManager.cancelUniqueWork(PhotoFilmExportCoordinator.uniqueName(activityId))
    }

    private companion object {
        const val BACKOFF_MS = 5_000L
    }
}
