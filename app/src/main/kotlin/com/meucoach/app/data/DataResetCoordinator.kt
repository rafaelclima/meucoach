package com.meucoach.app.data

import android.content.Context
import androidx.work.WorkManager
import com.meucoach.app.application.LowImpactWalkStore
import com.meucoach.app.coach.CoachLivreCloudConsentStore
import com.meucoach.app.coach.CoachLivreRoutingStore
import com.meucoach.app.coach.CoachLocalRuntime
import com.meucoach.app.coach.CoachLocalSettings
import com.meucoach.app.coach.CoachModelDownloadWorker
import com.meucoach.app.coach.CoachModelStore
import com.meucoach.app.firstrun.FirstRunMetricsStore
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.app.health.HealthSyncCoordinator
import com.meucoach.app.health.HealthSyncWorker
import com.meucoach.app.importer.ImportNotifier
import com.meucoach.app.importer.ImportStaging
import com.meucoach.app.importer.ImportWorker
import com.meucoach.app.importer.ImportedRunPromptStore
import com.meucoach.app.importer.RaceAutoCompletionStore
import com.meucoach.app.level.LevelGraduationSuggestionStore
import com.meucoach.app.profile.ProfilePhotoStore
import com.meucoach.app.reminder.ReminderNotifier
import com.meucoach.app.reminder.ReminderWorker
import com.meucoach.app.replan.ProfilePlanEvaluationStore
import com.meucoach.app.replan.ReplanSuggestionStore
import com.meucoach.app.story.ArtPhotoStore
import com.meucoach.app.story.ArtPngExporter
import com.meucoach.app.story.ArtRecipeStore
import com.meucoach.app.story.PhotoFilmExportFailureStore
import com.meucoach.app.story.PhotoFilmExportWorker
import com.meucoach.app.story.PhotoFilmNotifier
import com.meucoach.app.story.StoryExportFailureStore
import com.meucoach.app.story.StoryExportWorker
import com.meucoach.app.story.StoryIntroStore
import com.meucoach.app.story.StoryNotifier
import com.meucoach.app.story.StoryRecipeStore
import com.meucoach.app.ui.tutorial.TutorialStore
import com.meucoach.app.weather.TreadmillHeatOverrideStore
import com.meucoach.app.weather.WeatherOptInStore
import com.meucoach.core.data.epoch.DataEpochStore
import com.meucoach.core.data.epoch.DataWriteMutex
import com.meucoach.core.data.guided.GuidedSessionStore
import com.meucoach.core.data.repository.UserDataDeletion
import com.meucoach.core.data.repository.UserDataRepository
import com.meucoach.core.data.start.StartToRunStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class DataResetResult(
    val deletion: UserDataDeletion,
    val epoch: String,
    val failedCleanups: List<String> = emptyList(),
)

/** Boundary used by the data screen so tests can exercise reset without WorkManager. */
interface DataResetter {
    suspend fun reset(): DataResetResult
}

/**
 * One reset path shared by the UI and (in the future) any other destructive
 * action: rotate the epoch first, cancel work, clear Room, then clear files,
 * caches and preferences. The epoch is the durable barrier against stale
 * workers; cancellation is best effort. Health Connect records are never
 * deleted here — only the local copy and the sync watermark are. The
 * constructor intentionally owns every small store it must clear.
 */
@Suppress("LongParameterList")
@Singleton
class DataResetCoordinator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val userData: UserDataRepository,
    private val epochStore: DataEpochStore,
    private val writeMutex: DataWriteMutex,
    private val workManager: WorkManager,
    private val staging: ImportStaging,
    private val photos: ProfilePhotoStore,
    private val importedRunPrompts: ImportedRunPromptStore,
    private val raceAutoCompletions: RaceAutoCompletionStore,
    private val replanSuggestions: ReplanSuggestionStore,
    private val profilePlanEvaluations: ProfilePlanEvaluationStore,
    private val levelGraduations: LevelGraduationSuggestionStore,
    private val tutorial: TutorialStore,
    private val firstRunMetrics: FirstRunMetricsStore,
    private val firstRunTips: FirstRunTipStore,
    private val storyFailures: StoryExportFailureStore,
    private val photoFilmFailures: PhotoFilmExportFailureStore,
    private val storyIntro: StoryIntroStore,
    private val storyRecipe: StoryRecipeStore,
    private val artRecipe: ArtRecipeStore,
    private val artPhotos: ArtPhotoStore,
    private val artExporter: ArtPngExporter,
    private val healthSync: HealthSyncCoordinator,
    private val reminderNotifier: ReminderNotifier,
    private val importNotifier: ImportNotifier,
    private val storyNotifier: StoryNotifier,
    private val photoFilmNotifier: PhotoFilmNotifier,
    private val weatherOptIn: WeatherOptInStore,
    private val treadmillHeatOverride: TreadmillHeatOverrideStore,
    private val lowImpactWalk: LowImpactWalkStore,
    private val startToRun: StartToRunStore,
    private val coachModelStore: CoachModelStore,
    private val coachLocalRuntime: CoachLocalRuntime,
    private val coachLocalSettings: CoachLocalSettings,
    private val coachCloudConsent: CoachLivreCloudConsentStore,
    private val coachRouting: CoachLivreRoutingStore,
    private val guidedSession: GuidedSessionStore,
) : DataResetter {
    override suspend fun reset(): DataResetResult = withContext(Dispatchers.IO) {
        writeMutex.mutex.withLock {
            // The epoch must be durable before the first destructive step.
            val epoch = epochStore.rotate()
            cancelWork()
            val deletion = userData.deleteAllData()
            val failures = mutableListOf<String>()
            cleanup("staging de importação") { if (!staging.clear()) error("diretório não removido") }
                ?.let(failures::add)
            cleanup("avatar") { if (!photos.clear()) error("diretório não removido") }
                ?.let(failures::add)
            cleanup("oferta de corrida importada") { importedRunPrompts.reset() }?.let(failures::add)
            cleanup("recusa de auto-conclusão de prova") { raceAutoCompletions.reset() }?.let(failures::add)
            cleanup("sugestão de replanejamento") { replanSuggestions.reset() }?.let(failures::add)
            // Legacy Coach prefs files (consent v4 / new-run analysis, removed in
            // CL-08) are still wiped so a reset leaves no orphan store behind.
            cleanup("preferências legadas do Coach") {
                context.getSharedPreferences("meucoach_coach", Context.MODE_PRIVATE)
                    .edit()
                    .clear()
                    .apply()
                context.getSharedPreferences("meucoach_coach_new_run", Context.MODE_PRIVATE)
                    .edit()
                    .clear()
                    .apply()
            }?.let(failures::add)
            cleanup("avaliação de perfil") { profilePlanEvaluations.clear() }?.let(failures::add)
            cleanup("sugestão de graduação de nível") { levelGraduations.reset() }?.let(failures::add)
            cleanup("cache de story") {
                val directory = File(context.cacheDir, "stories")
                if (directory.exists() && !directory.deleteRecursively()) error("cache não removido")
            }?.let(failures::add)
            cleanup("clima local") { weatherOptIn.reset() }?.let(failures::add)
            cleanup("override de esteira") { treadmillHeatOverride.reset() }?.let(failures::add)
            cleanup("caminhada de baixo impacto") { lowImpactWalk.reset() }?.let(failures::add)
            cleanup("Começo") { startToRun.reset() }?.let(failures::add)
            cleanup("sessão guiada em andamento") { guidedSession.clear() }?.let(failures::add)
            cleanup("modelo do Coach offline") {
                coachLocalRuntime.close()
                coachModelStore.delete()
                coachLocalSettings.reset()
            }?.let(failures::add)
            // DP-16 consent and routing preference are Coach Livre stores; reset
            // returns to the safe initial state (not activated, LOCAL only).
            cleanup("consentimento da nuvem do Coach") { coachCloudConsent.revoke() }?.let(failures::add)
            cleanup("preferência de rota do Coach") { coachRouting.reset() }?.let(failures::add)
            cleanup("tutorial") { tutorial.reset() }?.let(failures::add)
            cleanup("métricas de primeiro uso") { firstRunMetrics.reset() }?.let(failures::add)
            cleanup("dicas de primeiro uso") { firstRunTips.reset() }?.let(failures::add)
            cleanup("falhas de story") { storyFailures.clearAll() }?.let(failures::add)
            cleanup("falhas da foto viva") { photoFilmFailures.clearAll() }?.let(failures::add)
            cleanup("aviso de story") { storyIntro.reset() }?.let(failures::add)
            cleanup("receita de story") { storyRecipe.reset() }?.let(failures::add)
            cleanup("receita de arte") { artRecipe.reset() }?.let(failures::add)
            cleanup("foto de arte") {
                if (!artPhotos.clear()) error("diretório não removido")
            }?.let(failures::add)
            cleanup("cache de arte") {
                val directory = File(context.cacheDir, "art")
                if (directory.exists() && !directory.deleteRecursively()) error("cache não removido")
            }?.let(failures::add)
            cleanup("exportador de arte") { artExporter.invalidate() }?.let(failures::add)
            healthSync.resetState()
            reminderNotifier.cancelAll()
            importNotifier.cancel()
            storyNotifier.cancelAll()
            photoFilmNotifier.cancelAll()
            DataResetResult(deletion = deletion, epoch = epoch, failedCleanups = failures)
        }
    }

    private fun cancelWork() {
        listOf(
            ImportWorker.TAG,
            HealthSyncWorker.TAG,
            ReminderWorker.TAG,
            StoryExportWorker.TAG,
            PhotoFilmExportWorker.TAG,
            TrashPurgeWorker.TAG,
            CoachModelDownloadWorker.TAG,
        ).forEach { tag -> runCatching { workManager.cancelAllWorkByTag(tag) } }
    }

    private suspend fun cleanup(label: String, block: suspend () -> Unit): String? = withContext(Dispatchers.IO) {
        try {
            block()
            null
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            "$label: ${error.message ?: "falhou"}"
        }
    }
}
