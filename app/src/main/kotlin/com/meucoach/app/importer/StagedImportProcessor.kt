package com.meucoach.app.importer

import com.meucoach.app.application.AutoCompleteRaceFromActivity
import com.meucoach.app.application.OfferImportedRun
import com.meucoach.app.firstrun.FirstActionType
import com.meucoach.app.firstrun.FirstRunMetricsStore
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.core.data.epoch.DataEpochStore
import com.meucoach.core.data.importer.ImportRequest
import com.meucoach.core.data.importer.ImportResult
import com.meucoach.core.data.importer.ImportService
import com.meucoach.core.data.repository.ProfileRepository
import javax.inject.Inject

/** Reads one staged file, imports it and removes the staged copy when done. */
class StagedImportProcessor @Inject constructor(
    private val staging: ImportStaging,
    private val importService: ImportService,
    private val profiles: ProfileRepository? = null,
    private val epochStore: DataEpochStore? = null,
    private val offerImportedRun: OfferImportedRun? = null,
    private val autoCompleteRaceFromActivity: AutoCompleteRaceFromActivity? = null,
    private val firstRunMetrics: FirstRunMetricsStore? = null,
    private val firstRunTips: FirstRunTipStore? = null,
) {
    suspend fun process(relativePath: String, displayName: String, mime: String?): ImportResult {
        // A reset may have removed the profile and the staging directory while
        // this job was queued; do not recreate anything or retry the missing file.
        if (profiles != null && profiles.getProfile() == null) {
            runCatching { staging.delete(relativePath) }
            return ImportResult.Skipped
        }
        val epoch = epochStore?.current()
        if (epochStore != null && epochStore.current() != epoch) {
            runCatching { staging.delete(relativePath) }
            return ImportResult.Skipped
        }
        val bytes = staging.read(relativePath)
        val result = importService.import(
            ImportRequest(
                bytes = bytes,
                fileName = displayName,
                mime = mime,
                rawFilePath = relativePath,
            ),
        )
        // BV-07: only a new activity counts; duplicate, failed and skipped
        // imports never become the first action. Picker and share intent both
        // reach this processor.
        if (result is ImportResult.Imported) {
            runCatching { firstRunMetrics?.markFirstAction(FirstActionType.IMPORT) }
            // Same success arms the one-time tip shown at the top of Corridas.
            runCatching { firstRunTips?.markPending(FirstRunTipIds.FIRST_IMPORT) }
        }
        // A prompt must never turn a successful import into a failed job. The
        // race is completed first: on a race day the run must not be offered as
        // an ordinary workout anyway.
        runCatching {
            when (result) {
                is ImportResult.Imported -> {
                    autoCompleteRaceFromActivity?.evaluate(result.activityId)
                    offerImportedRun?.evaluate(result.activityId)
                }

                is ImportResult.Duplicate -> {
                    autoCompleteRaceFromActivity?.evaluate(result.activityId)
                    offerImportedRun?.evaluate(result.activityId)
                }

                else -> Unit
            }
        }
        // Cleanup must not turn a successful import into a failed job.
        runCatching { staging.delete(relativePath) }
        if (epochStore != null && epochStore.current() != epoch) return ImportResult.Skipped
        return result
    }
}
