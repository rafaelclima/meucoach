package com.meucoach.app.story

import android.os.SystemClock
import android.util.Log
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtRecipe
import com.meucoach.core.domain.story.StoryRecipe
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

/** Result of one background foto viva export attempt (ADR 0108). */
sealed interface PhotoFilmExportOutcome {
    data class Completed(val result: PhotoStoryExport.Published) : PhotoFilmExportOutcome

    /** The recipe or photo changed while rendering; nothing was published. */
    data object Stale : PhotoFilmExportOutcome

    /** Definitive failure: reported on the screen and by notification. */
    data class Failed(val message: String) : PhotoFilmExportOutcome
}

/**
 * The whole background foto viva export in one testable unit, without Android
 * WorkManager plumbing: reloads the plan deterministically, rebuilds the
 * effective art recipe from the style + photo record and runs the exporter
 * (ADR 0108).
 */
class PhotoFilmExportProcessor @Inject constructor(
    private val planLoader: StoryPlanLoader,
    private val exporter: PhotoStoryExporter,
    private val photoStore: ArtPhotoStore,
) {
    /**
     * [atMs] is the wall clock used by the ETA estimator; the worker keeps the
     * default, tests inject a deterministic one.
     */
    suspend fun export(
        activityId: String,
        storyRecipe: StoryRecipe,
        artStyle: ArtRecipe,
        photoRecord: ArtPhotoRecord,
        forShare: Boolean,
        onProgress: suspend (fraction: Float, etaSec: Int?) -> Unit,
        atMs: () -> Long = { SystemClock.elapsedRealtime() },
    ): PhotoFilmExportOutcome {
        val recordPhoto = photoRecord.photo
        if (photoRecord.background != ArtBackgroundMode.PHOTO || recordPhoto == null) {
            return PhotoFilmExportOutcome.Failed(StoryMessages.FILM_EXPORT_FAILED)
        }
        if (recordPhoto.activityId != activityId) {
            return PhotoFilmExportOutcome.Failed(StoryMessages.FILM_EXPORT_FAILED)
        }
        val plan = planLoader.load(activityId, storyRecipe)
            ?: return PhotoFilmExportOutcome.Failed(StoryMessages.MISSING_GPS)
        val effective = artStyle.copy(
            background = photoRecord.background,
            photo = recordPhoto,
        )
        val eta = StoryEtaEstimator()
        val outcome = try {
            exporter.export(
                plan = plan,
                localDate = plan.localDate,
                recipe = effective,
                activityId = activityId,
                forShare = forShare,
                onProgress = { fraction ->
                    // Progress is periodic; keep it inside the bar contract.
                    val current = fraction.coerceIn(0f, 1f)
                    onProgress(current, eta.remainingSec(current, atMs()))
                },
                currentRecipe = { currentEffectiveRecipe(activityId, artStyle) },
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Throwable) {
            Log.w(TAG, "Photo film processor failed: ${error::class.simpleName}")
            PhotoStoryExport.Failure(StoryMessages.FILM_EXPORT_FAILED)
        }
        return when (outcome) {
            is PhotoStoryExport.Published -> PhotoFilmExportOutcome.Completed(outcome)
            PhotoStoryExport.Stale -> PhotoFilmExportOutcome.Stale
            is PhotoStoryExport.Failure -> PhotoFilmExportOutcome.Failed(outcome.message)
        }
    }

    /**
     * Rebuilds the effective recipe from the style of the job and the *current*
     * photo record at publish time, so a photo swapped or removed while the
     * video rendered makes the exporter discard it as stale instead of
     * publishing an obsolete file (ADR 0108).
     */
    private suspend fun currentEffectiveRecipe(activityId: String, style: ArtRecipe): ArtRecipe {
        val current = photoStore.loadSnapshot(activityId).record
        return style.copy(background = current.background, photo = current.photo)
    }

    private companion object {
        const val TAG = "PhotoFilmExportProcessor"
    }
}
