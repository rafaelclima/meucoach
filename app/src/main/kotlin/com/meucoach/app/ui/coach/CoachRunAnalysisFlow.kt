package com.meucoach.app.ui.coach

import com.meucoach.app.coach.CoachLastRunData
import com.meucoach.app.coach.CoachLastRunSource
import com.meucoach.core.data.coach.CoachApi
import com.meucoach.core.data.coach.CoachMemoryRepository
import com.meucoach.core.domain.coach.CoachAnswerMode
import com.meucoach.core.domain.coach.CoachFactPack
import com.meucoach.core.domain.coach.CoachFreeAnswerPrompt
import com.meucoach.core.domain.coach.CoachMessageKind
import com.meucoach.core.domain.coach.CoachRecentTurn
import com.meucoach.core.domain.coach.CoachResponse
import com.meucoach.core.domain.coach.CoachResponseValidator
import com.meucoach.core.domain.coach.CoachRunAnalysis
import com.meucoach.core.domain.coach.CoachRunAnalysisCalculator
import com.meucoach.core.domain.coach.CoachRunAnalysisPackBuilder
import com.meucoach.core.domain.coach.CoachStagePackBuilder
import com.meucoach.core.domain.coach.CoachValidationResult
import com.meucoach.core.domain.coach.FreeInputIntent
import com.meucoach.core.domain.coach.FreeInputParse
import kotlinx.coroutines.CancellationException
import java.io.IOException

/** Deterministic half of the card handed to the ViewModel before any network call. */
internal data class CoachRunAnalysisCardData(
    val analysis: CoachRunAnalysis,
    val facts: List<CoachFactPack>,
    val inputsHash: String,
    val question: String,
    val automatic: Boolean,
)

/** ViewModel ports the run-analysis flow needs to settle and persist a turn. */
internal data class CoachRunAnalysisCallbacks(
    val isConsented: () -> Boolean,
    val recentTurns: suspend (String) -> List<CoachRecentTurn>,
    val onMissing: suspend (String?, String, Boolean) -> Unit,
    val onDeterministic: (String?, CoachRunAnalysisCardData) -> Unit,
    val onNarrative: (String?, String, CoachRunAnalysisNarrative) -> Unit,
    val onError: (String?, String, Boolean) -> Unit,
)

/**
 * Structured analysis of the last finished run (ADR 0078 §6.1).
 *
 * The source reads the run, the pure calculator/pack builder produce the
 * deterministic facts, and only the model narrative is remote. The callback
 * order is the contract: deterministic facts first, narrative later. The
 * narrative is published and persisted only when
 * [CoachResponseValidator.validateWithFacts] accepts it; a failed or invalid
 * narrative keeps the deterministic reading visible. The cache is keyed by the
 * run, the prescription version and the prompt version, never by the typed
 * question.
 */
internal class CoachRunAnalysisFlow(
    private val lastRun: CoachLastRunSource,
    private val api: CoachApi,
    private val memory: CoachMemoryRepository,
    private val cache: MutableMap<String, CoachResponse>,
    private val callbacks: CoachRunAnalysisCallbacks,
) {
    suspend fun analyze(parsed: FreeInputParse?, exchangeId: String?, noRunHash: String, automatic: Boolean) {
        val question = parsed?.sanitized?.takeIf { it.isNotBlank() } ?: RUN_ANALYSIS_QUESTION
        when (val loaded = load(parsed?.slots?.dayOffset)) {
            LoadResult.Failed -> callbacks.onError(exchangeId, FreeAnswerCopy.RUN_ANALYSIS_ERROR, automatic)
            LoadResult.Missing -> callbacks.onMissing(exchangeId, noRunHash, automatic)
            is LoadResult.Found -> analyzeFound(loaded.data, question, exchangeId, automatic)
        }
    }

    /**
     * Retries only the narrative of the card already on screen. The deterministic
     * data and the input hash are the same, so the request and dedupe identity
     * cannot drift between the first attempt and the retry.
     */
    suspend fun retryNarrative(data: CoachRunAnalysisCardData, exchangeId: String?) {
        if (!callbacks.isConsented()) {
            callbacks.onNarrative(
                exchangeId,
                data.inputsHash,
                CoachRunAnalysisNarrative.Fallback(FreeAnswerCopy.RUN_ANALYSIS_NO_CONSENT),
            )
            return
        }
        val cached = cache[data.inputsHash]
        if (cached != null) {
            callbacks.onNarrative(exchangeId, data.inputsHash, cached.narrative())
            return
        }
        callbacks.onNarrative(exchangeId, data.inputsHash, requestNarrative(data))
    }

    private suspend fun load(dayOffset: Int?): LoadResult = try {
        lastRun.load(dayOffset)?.let(LoadResult::Found) ?: LoadResult.Missing
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        android.util.Log.d("Coach", "last run failed: ${e.message}")
        LoadResult.Failed
    }

    private suspend fun analyzeFound(
        data: CoachLastRunData,
        question: String,
        exchangeId: String?,
        automatic: Boolean,
    ) {
        val analysis = CoachRunAnalysisCalculator.calculate(data.toRunInput())
        val facts = listOfNotNull(
            CoachRunAnalysisPackBuilder.build(analysis),
            CoachStagePackBuilder.build(analysis.stage),
        )
        val card = CoachRunAnalysisCardData(
            analysis = analysis,
            facts = facts,
            inputsHash = runHash(data),
            question = question,
            automatic = automatic,
        )
        callbacks.onDeterministic(exchangeId, card)
        if (!callbacks.isConsented()) {
            callbacks.onNarrative(
                exchangeId,
                card.inputsHash,
                CoachRunAnalysisNarrative.Fallback(FreeAnswerCopy.RUN_ANALYSIS_NO_CONSENT),
            )
            return
        }
        val cached = cache[card.inputsHash]
        if (cached != null) {
            callbacks.onNarrative(exchangeId, card.inputsHash, cached.narrative())
            return
        }
        callbacks.onNarrative(exchangeId, card.inputsHash, requestNarrative(card))
    }

    private suspend fun requestNarrative(card: CoachRunAnalysisCardData): CoachRunAnalysisNarrative {
        val result = request(card)
        return when (result) {
            is RequestResult.Valid -> result.response.narrative()

            is RequestResult.Rejected -> {
                android.util.Log.d("Coach", "run analysis rejected: ${result.reason}")
                CoachRunAnalysisNarrative.Error(FreeAnswerCopy.RUN_ANALYSIS_REJECTED)
            }

            RequestResult.Failed -> CoachRunAnalysisNarrative.Fallback(FreeAnswerCopy.RUN_ANALYSIS_OFFLINE)
        }
    }

    private suspend fun request(card: CoachRunAnalysisCardData): RequestResult {
        if (!callbacks.isConsented()) return RequestResult.Failed
        return try {
            val raw = api.freeAnswer(
                CoachFreeAnswerPrompt(
                    inputsHash = card.inputsHash,
                    intent = FreeInputIntent.ANALYZE_LAST_RUN,
                    dayOfWeek = null,
                    minutes = null,
                    allowedMinutes = emptySet(),
                    allowedPercents = emptySet(),
                    allowedDistancesKm = emptySet(),
                    allowedCounts = emptySet(),
                    question = card.question,
                    engineContext = FreeAnswerCopy.RUN_ANALYSIS_INSTRUCTION,
                    recentTurns = callbacks.recentTurns(card.question),
                    mode = CoachAnswerMode.ANALYSIS,
                    facts = card.facts,
                    trainingStage = card.analysis.stage.stage,
                    startToRunWeek = card.analysis.stage.startToRunWeek,
                ),
            )
            if (!callbacks.isConsented()) return RequestResult.Failed
            when (val validated = CoachResponseValidator.validateWithFacts(raw, card.facts)) {
                is CoachValidationResult.Valid -> {
                    cache[card.inputsHash] = validated.response
                    persist(validated.response, card.inputsHash)
                    RequestResult.Valid(validated.response)
                }

                is CoachValidationResult.Invalid -> RequestResult.Rejected(validated.reason)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            android.util.Log.d("Coach", "run analysis io: ${e.message}")
            RequestResult.Failed
        } catch (e: Exception) {
            android.util.Log.d("Coach", "run analysis failed: ${e.message}")
            RequestResult.Failed
        }
    }

    private suspend fun persist(response: CoachResponse, inputsHash: String) {
        if (!callbacks.isConsented()) return
        val sections = response.sections.map { "${it.heading}: ${it.text}" }
        runCatching {
            memory.recordMessage(
                kind = CoachMessageKind.ANSWER,
                inputsHash = inputsHash,
                title = response.title,
                body = response.body,
                bullets = sections.take(5),
                provenance = response.provenance,
            )
        }.onFailure {
            android.util.Log.d("Coach", "run analysis memory failed: ${it.message}")
        }
    }

    private fun CoachResponse.narrative(): CoachRunAnalysisNarrative.Ready = CoachRunAnalysisNarrative.Ready(
        title = title,
        body = body,
        sections = sections,
        factsUsed = factsUsed,
        suggestedAction = suggestedAction,
        provenance = provenance,
    )

    private fun runHash(data: CoachLastRunData): String = listOf(
        "run",
        data.activity.id,
        data.prescription?.id ?: NO_PRESCRIPTION,
        data.prescription?.engineVersion ?: NO_ENGINE_VERSION,
        data.stage.stage.name,
        data.stage.startToRunWeek?.toString() ?: "null",
        RUN_ANALYSIS_PROMPT_VERSION,
    ).joinToString("|")

    private sealed interface LoadResult {
        data class Found(val data: CoachLastRunData) : LoadResult

        data object Missing : LoadResult

        data object Failed : LoadResult
    }

    private sealed interface RequestResult {
        data class Valid(val response: CoachResponse) : RequestResult

        data class Rejected(val reason: String) : RequestResult

        data object Failed : RequestResult
    }
}

/** Question used when the narrative starts from the new-run offer. */
internal const val RUN_ANALYSIS_QUESTION = "Analise minha última corrida."

/** Cache/dedupe identity of the run-analysis prompt (ADR 0078 §6.1). */
private val RUN_ANALYSIS_PROMPT_VERSION =
    "run-analysis-v1|contract-${com.meucoach.core.coach.contract.CoachSystemPrompts.VERSION}"
private const val NO_PRESCRIPTION = "no-prescription"
private const val NO_ENGINE_VERSION = "no-engine"
