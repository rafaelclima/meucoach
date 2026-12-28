package com.meucoach.app.data

import android.util.Log
import androidx.work.WorkManager
import com.meucoach.app.importer.ImportStaging
import com.meucoach.app.story.ArtPhotoStore
import com.meucoach.app.story.PhotoFilmExportCoordinator
import com.meucoach.app.story.PhotoFilmExportFailureStore
import com.meucoach.app.story.StoryExportCoordinator
import com.meucoach.app.story.StoryExportFailureStore
import com.meucoach.core.data.repository.PurgedActivity
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

/**
 * Best-effort cleanup after an activity leaves the trash for good (ADR 0109):
 * the photo/art kept during the seven-day trash window is removed here, along
 * with any export work/failure marker of that activity. The database purge
 * already succeeded, so a file failure is logged and never fails the purge.
 */
class TrashPurgeCleanup @Inject constructor(
    private val artPhotos: ArtPhotoStore,
    private val staging: ImportStaging,
    private val workManager: WorkManager,
    private val storyFailures: StoryExportFailureStore,
    private val photoFilmFailures: PhotoFilmExportFailureStore,
) {
    suspend fun purge(item: PurgedActivity) {
        item.rawFilePath?.let { path -> runCatching { staging.delete(path) } }
        try {
            artPhotos.remove(item.id)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.w(TAG, "Art photo purge failed: ${error::class.simpleName}")
        }
        runCatching { workManager.cancelUniqueWork(PhotoFilmExportCoordinator.uniqueName(item.id)) }
            .onFailure { Log.w(TAG, "Photo film cancel failed: ${it::class.simpleName}") }
        runCatching { workManager.cancelUniqueWork(StoryExportCoordinator.uniqueName(item.id)) }
            .onFailure { Log.w(TAG, "Story cancel failed: ${it::class.simpleName}") }
        photoFilmFailures.clear(item.id)
        storyFailures.clear(item.id)
    }

    private companion object {
        const val TAG = "TrashPurgeCleanup"
    }
}
