package com.meucoach.app.coach

import kotlinx.coroutines.flow.StateFlow

/** Installed model metadata persisted next to the weights (PRD §6.5). */
data class CoachModelInfo(
    val id: String,
    val version: String,
    val sha256: String,
    val bytes: Long,
    val path: String,
    val license: CoachModelLicense,
)

/** UI-facing state of the one downloadable model. */
sealed interface CoachModelState {
    /** Reading disk / WorkManager; the first paint must not block. */
    data object Checking : CoachModelState

    data object NotInstalled : CoachModelState

    data class Downloading(val downloadedBytes: Long, val totalBytes: Long) : CoachModelState {
        val progress: Float
            get() = if (totalBytes <= 0L) 0f else (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
    }

    data object Verifying : CoachModelState

    data class Installed(val info: CoachModelInfo) : CoachModelState

    data class InsufficientSpace(val requiredBytes: Long, val freeBytes: Long) : CoachModelState

    data class Failed(val message: String) : CoachModelState
}

/** Progress reported by WorkManager when the process is recreated. */
data class CoachDownloadProgress(val downloadedBytes: Long, val totalBytes: Long)

/**
 * Enqueues and observes the background download. The store owns state; this
 * boundary keeps WorkManager out of the store's tests and of the UI.
 */
interface CoachDownloadScheduler {
    fun enqueue(model: CoachModel)

    suspend fun activeDownload(model: CoachModel): CoachDownloadProgress?

    fun cancel()
}

/**
 * Local model lifecycle (PRD_IA_LOCAL §6.5). The model is a removable data
 * file under `filesDir`, never an APK asset and never backed up.
 */
interface CoachModelStore {
    val state: StateFlow<CoachModelState>

    /** The model currently selected for download/use. */
    fun selectedModel(): CoachModel

    /** Selects the model shown in the offline screen; does not download it. */
    fun chooseModel(model: CoachModel)

    /** Metadata of the selected model, or null when it is not installed. */
    suspend fun installed(): CoachModelInfo?

    /** Metadata of [model], independent of the current selection. */
    suspend fun installed(model: CoachModel): CoachModelInfo?

    /** Recomputes [state] from disk and WorkManager without blocking the UI. */
    suspend fun refresh()

    /** Checks free space, marks [CoachModelState.Downloading] and enqueues. */
    suspend fun download(model: CoachModel = CoachModelCatalog.default): Boolean

    /** Deletes every installed model; used by the full data reset. */
    suspend fun delete()

    /** Deletes only [model], preserving any other installed model. */
    suspend fun delete(model: CoachModel)

    fun cancelDownload()

    fun freeBytes(): Long
}
