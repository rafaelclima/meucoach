package com.meucoach.app.ui.coach

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucoach.app.coach.CoachSources
import com.meucoach.app.coach.litert.CoachLivreAnswerEngine
import com.meucoach.app.di.ApplicationScope
import com.meucoach.app.replan.ReplanControllerFactory
import com.meucoach.app.time.TimeProvider
import com.meucoach.app.ui.replan.LessTimeChange
import com.meucoach.app.ui.replan.ReplanUiState
import com.meucoach.core.data.coach.CoachMemoryRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.domain.coach.CoachProgressSummary
import com.meucoach.core.domain.coach.CoachProvenance
import com.meucoach.core.domain.coach.CoachStageContext
import com.meucoach.core.model.AthleteProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * Narrative of the closed-week review. `Fallback` keeps the deterministic review
 * on screen: the AI only rewrites text, so an unavailable model is not an error
 * state for the athlete.
 */
sealed interface CoachReviewState {
    data object Unavailable : CoachReviewState

    data object Loading : CoachReviewState

    data class Ready(
        val title: String,
        val body: String,
        val bullets: List<String>,
        val provenance: CoachProvenance? = null,
    ) : CoachReviewState

    data class Fallback(val reason: String) : CoachReviewState
}

/**
 * Four-week rollup for the Coach tab (PRD evolução, F4).
 *
 * Local and always rendered. `Ready` carries the pure rollup of the last
 * closed weeks plus the profile for the VDOT line; weeks without data surface
 * as a quiet empty card instead of an error.
 */
sealed interface CoachProgressUiState {
    data object Hidden : CoachProgressUiState

    data object Loading : CoachProgressUiState

    data class Ready(
        val summary: CoachProgressSummary,
        val totalWeeks: Int,
        val profile: AthleteProfile?,
        val today: LocalDate,
        val stage: CoachStageContext = CoachStageContext.STANDARD,
    ) : CoachProgressUiState

    data class Error(val reason: String) : CoachProgressUiState
}

@Suppress("LongParameterList", "LargeClass") // Livre conversation + replan; split later.
@HiltViewModel
class CoachViewModel @Inject constructor(
    private val sources: CoachSources,
    private val memory: CoachMemoryRepository,
    private val timeProvider: TimeProvider,
    @ApplicationScope private val appScope: CoroutineScope,
    replanFactory: ReplanControllerFactory,
    private val firstRunTips: com.meucoach.app.firstrun.FirstRunTipStore? = null,
    private val livreEngine: CoachLivreAnswerEngine? = null,
    private val profiles: ProfileRepository? = null,
) : ViewModel() {
    /** One-time tip armed by the first opening of this tab. */
    private val _showFirstOpenTip = MutableStateFlow(false)
    val showFirstOpenTip: StateFlow<Boolean> = _showFirstOpenTip

    private val replanController = replanFactory.create(viewModelScope)

    /** Same acceptance machine as Today/Perfil; the Coach tab never duplicates it. */
    val replan: StateFlow<ReplanUiState> = replanController.uiState

    private val stage: StateFlow<CoachStageContext> = sources.stage.stage.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = CoachStageContext.STANDARD,
    )

    /**
     * Coach Livre conversation controller (CL-05), the single Coach path
     * after the CL-08 local cleanup: free text goes to the answer engine
     * (local two-pass today, ADR 0099 interface) with no parser gate and no
     * consent gate. The engine/profiles are absent in test constructions that
     * do not exercise the conversation.
     */
    private val livreController: CoachLivreChatController? =
        if (livreEngine != null && profiles != null) {
            CoachLivreChatController(
                engine = livreEngine,
                memory = memory,
                profiles = profiles,
                timeProvider = timeProvider,
                stage = stage,
                scope = viewModelScope,
                // CL-06: deterministic attachments are produced from the same
                // read-only sources as the deterministic cards.
                attachmentLoader = CoachLivreAttachmentLoader(
                    plans = sources.plans,
                    reviews = sources.reviews,
                    lastRun = sources.lastRun,
                    todayWorkout = sources.todayWorkout,
                    progress = sources.progress,
                ),
            )
        } else {
            null
        }

    /** Reactive continuous conversation of the Coach Livre. */
    val livreState: StateFlow<CoachLivreUiState> =
        livreController?.state ?: MutableStateFlow(CoachLivreUiState())

    /** True while the Coach Livre conversation controller is active. */
    val livreActive: Boolean get() = livreController != null

    /** Profile day and zone for grouping; the feed never uses UTC directly. */
    val today: StateFlow<java.time.LocalDate> = timeProvider.today
    val zoneId: StateFlow<java.time.ZoneId> = timeProvider.zoneId

    init {
        // Opening the Coach tab is the success that arms its one-time tip;
        // consumed tips never rearm (the store keeps them shown).
        runCatching {
            firstRunTips?.markPending(com.meucoach.app.firstrun.FirstRunTipIds.COACH_FIRST_OPEN)
        }
        _showFirstOpenTip.value =
            firstRunTips?.isDue(com.meucoach.app.firstrun.FirstRunTipIds.COACH_FIRST_OPEN) == true
        viewModelScope.launch {
            runCatching { memory.pruneExpired() }
                .onFailure {
                    android.util.Log.d("Coach", "memory prune failed: ${it.javaClass.simpleName}")
                }
        }
    }

    /** Erases the whole conversation; training data is untouched. */
    fun clearHistory() {
        livreController?.cancelAndReset()
        appScope.launch {
            runCatching { memory.clearAll() }
                .onFailure {
                    android.util.Log.d("Coach", "history clear failed: ${it.javaClass.simpleName}")
                }
        }
    }

    /** Cooperative cancel of the running Coach Livre answer. */
    fun cancelLivreAnswer() = livreController?.cancel()

    /** Retries the last Coach Livre question as a new inference (no new YOU row). */
    fun retryLivreAnswer() = livreController?.retry()

    /** Free send of the Coach Livre path; blank text does not persist nor infer. */
    fun sendLivreText(text: String) {
        livreController?.send(text)
    }

    /** Composer send alias kept for call-site compatibility; delegates to the Livre controller. */
    fun sendFreeText(text: String) {
        livreController?.send(text)
    }

    /** Reloads a failed/empty deterministic attachment (CL-06); never re-infers. */
    fun retryLivreAttachment() {
        livreController?.retryAttachment()
    }

    /**
     * Quick actions on the Coach tab evaluate T3 explicitly. "Ajustar a semana"
     * is the plain request; the other two open a picker and evaluate with an
     * explicit intent (3.3-B).
     */
    fun requestReplan() = replanController.replanNow()

    fun requestMissedSession() = replanController.requestMissedSession()

    fun replanMissed(date: LocalDate) = replanController.replanMissed(date)

    fun requestLessTime() = replanController.requestLessTime()

    fun replanLessTime(changes: List<LessTimeChange>) = replanController.replanLessTime(changes)

    fun dismissReplanIntent() = replanController.dismissIntent()

    fun acceptReplan() = replanController.accept()

    fun declineReplan() = replanController.decline()

    fun suppressReplan() = replanController.suppress()

    fun dismissReplanSuggestion() = replanController.dismissSuggestion()

    fun undoReplan() = replanController.undo()

    fun cancelAnticipation() = replanController.cancelAnticipation()

    fun consumeReplanMessage() = replanController.consumeMessage()
}
