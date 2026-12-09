package com.meucoach.app.ui.coach

import com.meucoach.app.coach.CoachLastRunData
import com.meucoach.app.coach.CoachLastRunSource
import com.meucoach.app.coach.CoachNewRunStore
import com.meucoach.app.time.TimeProvider
import com.meucoach.core.coach.contract.CoachSystemPrompts
import com.meucoach.core.data.coach.CoachApi
import com.meucoach.core.data.coach.CoachMemoryRepository
import com.meucoach.core.domain.coach.CoachResponse
import com.meucoach.core.domain.coach.FreeInputIntent
import com.meucoach.core.domain.coach.FreeInputParse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** ViewModel callbacks the deterministic card uses to settle the thread. */
internal data class CoachRunAnalysisHost(
    val settle: (String, FreeAnswerUiState) -> Unit,
    val answerLocal: suspend (String, String, String) -> Unit,
    val recentTurns: suspend (String) -> List<com.meucoach.core.domain.coach.CoachRecentTurn>,
)

/** Read/persist ports of the run analysis, grouped to keep the constructor small. */
internal data class CoachRunAnalysisIo(
    val lastRun: CoachLastRunSource,
    val api: CoachApi,
    val memory: CoachMemoryRepository,
)

/**
 * Proactive and explicit run analysis (ADR 0078 §6.2, §8).
 *
 * Keeping this state machine outside `CoachViewModel` preserves the existing
 * split used by `CoachNarrativeLoader`: the ViewModel routes the conversation,
 * the coordinator owns the run card, the cache, the automatic ceiling and the
 * new-run offer. The deterministic card is always published before the model
 * narrative; the model can only replace the narrative half.
 */
internal class CoachRunAnalysisCoordinator(
    private val consent: StateFlow<Boolean>,
    private val io: CoachRunAnalysisIo,
    private val store: CoachNewRunStore,
    private val timeProvider: TimeProvider,
    private val scope: CoroutineScope,
    private val host: CoachRunAnalysisHost,
) {
    private val cache = mutableMapOf<String, CoachResponse>()
    private val mutex = Mutex()
    private var startedWithConsent = false

    private val _analysis = MutableStateFlow<CoachRunAnalysisUiState>(CoachRunAnalysisUiState.Hidden)
    val analysis: StateFlow<CoachRunAnalysisUiState> = _analysis

    private val _offer = MutableStateFlow<CoachRunAnalysisOffer?>(null)
    val offer: StateFlow<CoachRunAnalysisOffer?> = _offer

    private val _autoAnalyzeRuns = MutableStateFlow(store.autoAnalyzeRuns())
    val autoAnalyzeRuns: StateFlow<Boolean> = _autoAnalyzeRuns

    private val flow = CoachRunAnalysisFlow(
        lastRun = io.lastRun,
        api = io.api,
        memory = io.memory,
        cache = cache,
        callbacks = CoachRunAnalysisCallbacks(
            isConsented = { consent.value },
            recentTurns = host.recentTurns,
            onMissing = ::onMissing,
            onDeterministic = ::onDeterministic,
            onNarrative = ::onNarrative,
            onError = ::onError,
        ),
    )

    /**
     * Checks the latest finished run once per tab opening. A run the athlete
     * already analyzed stays quiet; a new one either starts the narrative
     * (toggle on + consent v4 + daily ceiling) or leaves the offer card. No
     * worker, no call while the app is closed (ADR 0078 §6.2).
     */
    fun refresh(autoWhenAllowed: Boolean = false) {
        scope.launch {
            val data = runCatching { io.lastRun.load() }.getOrNull()
            if (data == null) {
                if (_analysis.value is CoachRunAnalysisUiState.Hidden) _offer.value = null
                return@launch
            }
            val activityId = data.activity.id
            if (store.lastAnalyzedActivityId() == activityId) {
                _offer.value = null
                return@launch
            }
            val current = _analysis.value
            if (current is CoachRunAnalysisUiState.Ready && current.analysis.activityId == activityId) {
                return@launch
            }
            if (current is CoachRunAnalysisUiState.Loading) return@launch
            val isNew = store.lastSeenActivityId() != activityId
            store.markSeen(activityId)
            val today = timeProvider.currentDate()
            val canAuto = consent.value &&
                store.canAutoAnalyze(today) &&
                (isNew || autoWhenAllowed)
            if (canAuto) {
                store.recordAutomaticAnalysis(today)
                start(parsed = null, exchangeId = null, automatic = true)
            } else {
                _offer.value = offerOf(data)
            }
        }
    }

    /** CTA of the new-run offer: deterministic card first, narrative only with consent. */
    fun analyzeOffered() {
        if (_offer.value == null) return
        scope.launch { start(parsed = null, exchangeId = null, automatic = false) }
    }

    /** Toggle of the automatic narrative in "Como funciona" (ADR 0078 §2.7). */
    fun setAutoAnalyze(enabled: Boolean) {
        store.setAutoAnalyzeRuns(enabled)
        _autoAnalyzeRuns.value = enabled
        if (!enabled) return
        val today = timeProvider.currentDate()
        if (_offer.value != null && consent.value && store.canAutoAnalyze(today)) {
            store.recordAutomaticAnalysis(today)
            scope.launch { start(parsed = null, exchangeId = null, automatic = true) }
        } else if (_analysis.value is CoachRunAnalysisUiState.Hidden) {
            refresh(autoWhenAllowed = true)
        }
    }

    /** Explicit typed intent. Serialized with the automatic path to avoid a second call. */
    suspend fun analyze(parsed: FreeInputParse, exchangeId: String) {
        start(parsed = parsed, exchangeId = exchangeId, automatic = false)
    }

    /** Retry of the narrative or of a source failure; it never invents numbers. */
    fun retry() {
        when (val state = _analysis.value) {
            is CoachRunAnalysisUiState.Ready -> {
                if (state.narrative is CoachRunAnalysisNarrative.Ready) return
                val data = CoachRunAnalysisCardData(
                    analysis = state.analysis,
                    facts = state.facts,
                    inputsHash = state.inputsHash,
                    question = state.question,
                    automatic = state.automatic,
                )
                _analysis.value = state.copy(narrative = CoachRunAnalysisNarrative.Loading)
                scope.launch {
                    startedWithConsent = consent.value
                    mutex.withLock { flow.retryNarrative(data, state.exchangeId) }
                }
            }

            is CoachRunAnalysisUiState.Error -> {
                val automatic = state.automatic
                val exchangeId = state.exchangeId
                scope.launch { start(parsed = null, exchangeId = exchangeId, automatic = automatic) }
            }

            else -> Unit
        }
    }

    /** Revoking clears everything the Coach said or offered about a run. */
    fun revoke() {
        _analysis.value = CoachRunAnalysisUiState.Hidden
        _offer.value = null
        startedWithConsent = false
        cache.clear()
    }

    private suspend fun start(parsed: FreeInputParse?, exchangeId: String?, automatic: Boolean) {
        if (automatic && !consent.value) return
        startedWithConsent = consent.value
        _offer.value = null
        _analysis.value = CoachRunAnalysisUiState.Loading(automatic)
        mutex.withLock {
            flow.analyze(
                parsed = parsed,
                exchangeId = exchangeId,
                noRunHash = localHash(),
                automatic = automatic,
            )
        }
    }

    private suspend fun onMissing(exchangeId: String?, noRunHash: String, automatic: Boolean) {
        _offer.value = null
        if (exchangeId != null) {
            _analysis.value = CoachRunAnalysisUiState.Hidden
            host.answerLocal(exchangeId, FreeAnswerCopy.NO_LAST_RUN, noRunHash)
            return
        }
        _analysis.value = if (automatic) {
            CoachRunAnalysisUiState.Hidden
        } else {
            CoachRunAnalysisUiState.Error(FreeAnswerCopy.NO_LAST_RUN)
        }
    }

    private fun onDeterministic(exchangeId: String?, data: CoachRunAnalysisCardData) {
        if (startedWithConsent && !consent.value) return
        _offer.value = null
        _analysis.value = CoachRunAnalysisUiState.Ready(
            analysis = data.analysis,
            facts = data.facts,
            narrative = CoachRunAnalysisNarrative.Loading,
            inputsHash = data.inputsHash,
            question = data.question,
            automatic = data.automatic,
            exchangeId = exchangeId,
        )
        if (exchangeId != null) host.settle(exchangeId, FreeAnswerUiState.Attached)
    }

    private fun onNarrative(exchangeId: String?, inputsHash: String, narrative: CoachRunAnalysisNarrative) {
        if (startedWithConsent && !consent.value) return
        val current = _analysis.value as? CoachRunAnalysisUiState.Ready ?: return
        if (current.inputsHash != inputsHash) return
        _analysis.value = current.copy(
            narrative = narrative,
            exchangeId = exchangeId ?: current.exchangeId,
        )
        if (narrative is CoachRunAnalysisNarrative.Ready) {
            store.markAnalyzed(current.analysis.activityId)
            _offer.value = null
        }
    }

    private fun onError(exchangeId: String?, copy: String, automatic: Boolean) {
        if (startedWithConsent && !consent.value) return
        _offer.value = null
        _analysis.value = CoachRunAnalysisUiState.Error(
            copy = copy,
            automatic = automatic,
            exchangeId = exchangeId,
        )
        if (exchangeId != null) host.settle(exchangeId, FreeAnswerUiState.Attached)
    }

    private fun offerOf(data: CoachLastRunData): CoachRunAnalysisOffer {
        val distanceKm = data.summary.distance.meters / 1_000.0
        return CoachRunAnalysisOffer(
            activityId = data.activity.id,
            date = data.localDate,
            sport = data.summary.sport,
            distanceKm = distanceKm.takeIf { it > 0.0 },
            durationSec = data.summary.durationSec,
        )
    }

    private fun localHash(): String = listOf(
        "coach-free-v1",
        "local",
        "STATIC",
        timeProvider.currentDate(),
        FreeInputIntent.ANALYZE_LAST_RUN.name,
        "contract-${CoachSystemPrompts.VERSION}",
    ).joinToString("|")
}
