package com.meucoach.app.ui.coach

import com.meucoach.app.coach.CoachTodayWorkoutSource
import com.meucoach.core.data.coach.CoachApi
import com.meucoach.core.data.coach.CoachMemoryRepository
import com.meucoach.core.domain.coach.CoachRecentTurn
import com.meucoach.core.domain.coach.CoachResponse
import com.meucoach.core.domain.coach.FreeInputParse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** ViewModel callbacks the apply card uses to settle the thread. */
internal data class CoachApplyWorkoutHost(
    val settle: (String, FreeAnswerUiState) -> Unit,
    val answerLocal: suspend (String, String, String) -> Unit,
    val recentTurns: suspend (String) -> List<CoachRecentTurn>,
)

/**
 * State machine of the “how to apply” answer (ADR 0081).
 *
 * Keeping it outside `CoachViewModel` preserves the split used by the run
 * analysis: the ViewModel routes the question, the coordinator owns the card,
 * the cache and revoke behavior. The deterministic briefing is always
 * published before the model narrative.
 */
internal class CoachApplyWorkoutCoordinator(
    private val consent: StateFlow<Boolean>,
    private val source: CoachTodayWorkoutSource,
    private val api: CoachApi,
    private val memory: CoachMemoryRepository,
    private val scope: CoroutineScope,
    private val host: CoachApplyWorkoutHost,
) {
    private val cache = mutableMapOf<String, CoachResponse>()
    private val mutex = Mutex()
    private val _state = MutableStateFlow<CoachApplyWorkoutUiState>(CoachApplyWorkoutUiState.Hidden)
    val state: StateFlow<CoachApplyWorkoutUiState> = _state

    private val flow = CoachApplyWorkoutFlow(
        source = source,
        api = api,
        memory = memory,
        cache = cache,
        callbacks = CoachApplyWorkoutCallbacks(
            isConsented = { consent.value },
            recentTurns = host.recentTurns,
            onMissing = ::onMissing,
            onDeterministic = ::onDeterministic,
            onNarrative = ::onNarrative,
            onError = ::onError,
        ),
    )

    suspend fun analyze(parsed: FreeInputParse, exchangeId: String) {
        _state.value = CoachApplyWorkoutUiState.Loading(exchangeId)
        mutex.withLock { flow.analyze(parsed, exchangeId) }
    }

    /** Retries only the narrative of the card on screen; the briefing never changes. */
    fun retry(exchangeId: String?) {
        val current = _state.value as? CoachApplyWorkoutUiState.Ready ?: return
        if (current.narrative is CoachApplyWorkoutNarrative.Ready) return
        val targetId = exchangeId ?: current.exchangeId ?: return
        _state.value = current.copy(narrative = CoachApplyWorkoutNarrative.Loading)
        scope.launch {
            mutex.withLock {
                flow.retry(current.toCardData(), targetId)
            }
        }
    }

    /** Revoking clears the card and the cache; late callbacks are ignored. */
    fun revoke() {
        _state.value = CoachApplyWorkoutUiState.Hidden
        cache.clear()
    }

    private suspend fun onMissing(exchangeId: String, hash: String) {
        if (!consent.value) return
        _state.value = CoachApplyWorkoutUiState.Hidden
        host.answerLocal(exchangeId, APPLY_NO_TODAY, hash)
    }

    private fun onDeterministic(exchangeId: String, data: CoachApplyWorkoutCardData) {
        if (!consent.value) return
        _state.value = CoachApplyWorkoutUiState.Ready(
            briefing = data.briefing,
            reference = data.reference,
            facts = data.facts,
            narrative = CoachApplyWorkoutNarrative.Loading,
            inputsHash = data.inputsHash,
            question = data.question,
            exchangeId = exchangeId,
            stage = data.stage,
        )
        host.settle(exchangeId, FreeAnswerUiState.Attached)
    }

    private fun onNarrative(exchangeId: String, inputsHash: String, narrative: CoachApplyWorkoutNarrative) {
        if (!consent.value) return
        val current = _state.value as? CoachApplyWorkoutUiState.Ready ?: return
        if (current.inputsHash != inputsHash) return
        _state.value = current.copy(
            narrative = narrative,
            exchangeId = exchangeId,
        )
    }

    private fun onError(exchangeId: String, copy: String) {
        if (!consent.value) return
        _state.value = CoachApplyWorkoutUiState.Error(copy = copy, exchangeId = exchangeId)
        host.settle(exchangeId, FreeAnswerUiState.Attached)
    }

    private fun CoachApplyWorkoutUiState.Ready.toCardData() = CoachApplyWorkoutCardData(
        briefing = briefing,
        reference = reference,
        facts = facts,
        inputsHash = inputsHash,
        question = question,
        stage = stage,
    )
}
