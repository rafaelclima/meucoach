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
import com.meucoach.core.domain.coach.CoachValidationResult
import com.meucoach.core.domain.coach.FreeInputParse
import kotlinx.coroutines.CancellationException
import java.io.IOException

/** ViewModel ports the run-analysis flow needs to settle and persist a turn. */
internal data class CoachRunAnalysisCallbacks(
    val isConsented: () -> Boolean,
    val recentTurns: suspend (String) -> List<CoachRecentTurn>,
    val answerLocal: suspend (String, String, String) -> Unit,
    val settle: (String, FreeAnswerUiState) -> Unit,
)

/**
 * Structured analysis of the last finished run (ADR 0078 §6.1).
 *
 * The source reads the run, the pure calculator/pack builder produce the
 * deterministic facts, and only the model narrative is remote. The answer is
 * published and persisted only when [CoachResponseValidator.validateWithFacts]
 * accepts it; a failed or invalid narrative keeps the deterministic reading on
 * screen as an ephemeral fallback. The cache is keyed by the run, the
 * prescription version and the prompt version, never by the typed question.
 */
internal class CoachRunAnalysisFlow(
    private val lastRun: CoachLastRunSource,
    private val api: CoachApi,
    private val memory: CoachMemoryRepository,
    private val cache: MutableMap<String, CoachResponse>,
    private val callbacks: CoachRunAnalysisCallbacks,
) {
    suspend fun answer(parsed: FreeInputParse, exchangeId: String, noRunHash: String) {
        when (val loaded = load()) {
            LoadResult.Failed -> if (callbacks.isConsented()) {
                callbacks.settle(exchangeId, FreeAnswerUiState.Fallback(FreeAnswerCopy.GENERIC))
            }

            LoadResult.Missing -> if (callbacks.isConsented()) {
                callbacks.answerLocal(exchangeId, FreeAnswerCopy.NO_LAST_RUN, noRunHash)
            }

            is LoadResult.Found -> answerFound(loaded.data, parsed, exchangeId)
        }
    }

    private suspend fun load(): LoadResult = try {
        lastRun.load()?.let(LoadResult::Found) ?: LoadResult.Missing
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        android.util.Log.d("Coach", "last run failed: ${e.message}")
        LoadResult.Failed
    }

    private suspend fun answerFound(data: CoachLastRunData, parsed: FreeInputParse, exchangeId: String) {
        val analysis = CoachRunAnalysisCalculator.calculate(data.toRunInput())
        val facts = listOf(CoachRunAnalysisPackBuilder.build(analysis))
        val inputsHash = runHash(data)
        val response = cache[inputsHash] ?: request(parsed, facts, inputsHash)
        if (response != null) {
            publish(response, exchangeId, inputsHash)
        } else if (callbacks.isConsented()) {
            callbacks.settle(exchangeId, FreeAnswerUiState.Fallback(runAnalysisFallback(analysis)))
        }
    }

    private suspend fun request(
        parsed: FreeInputParse,
        facts: List<CoachFactPack>,
        inputsHash: String,
    ): CoachResponse? {
        if (!callbacks.isConsented()) return null
        return try {
            val raw = api.freeAnswer(
                CoachFreeAnswerPrompt(
                    inputsHash = inputsHash,
                    intent = parsed.intent,
                    dayOfWeek = parsed.slots.dayOfWeek,
                    minutes = parsed.slots.minutes,
                    allowedMinutes = emptySet(),
                    allowedPercents = emptySet(),
                    allowedDistancesKm = emptySet(),
                    allowedCounts = emptySet(),
                    question = parsed.sanitized,
                    engineContext = FreeAnswerCopy.RUN_ANALYSIS_INSTRUCTION,
                    recentTurns = callbacks.recentTurns(parsed.sanitized),
                    mode = CoachAnswerMode.ANALYSIS,
                    facts = facts,
                ),
            )
            if (!callbacks.isConsented()) return null
            when (val validated = CoachResponseValidator.validateWithFacts(raw, facts)) {
                is CoachValidationResult.Valid -> {
                    cache[inputsHash] = validated.response
                    validated.response
                }

                is CoachValidationResult.Invalid -> {
                    android.util.Log.d("Coach", "run analysis rejected: ${validated.reason}")
                    null
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            android.util.Log.d("Coach", "run analysis io: ${e.message}")
            null
        } catch (e: Exception) {
            android.util.Log.d("Coach", "run analysis failed: ${e.message}")
            null
        }
    }

    private suspend fun publish(response: CoachResponse, exchangeId: String, inputsHash: String) {
        val sections = response.sections.map { "${it.heading}: ${it.text}" }
        if (!callbacks.isConsented()) return
        runCatching {
            memory.recordMessage(
                kind = CoachMessageKind.ANSWER,
                inputsHash = inputsHash,
                title = response.title,
                body = response.body,
                bullets = sections.take(5),
            )
        }.onFailure {
            android.util.Log.d("Coach", "run analysis memory failed: ${it.message}")
        }
        if (!callbacks.isConsented()) return
        callbacks.settle(
            exchangeId,
            FreeAnswerUiState.Ready(texts = listOf(response.title, response.body) + sections),
        )
    }

    private fun runHash(data: CoachLastRunData): String = listOf(
        "run",
        data.activity.id,
        data.prescription?.id ?: NO_PRESCRIPTION,
        data.prescription?.engineVersion ?: NO_ENGINE_VERSION,
        RUN_ANALYSIS_PROMPT_VERSION,
    ).joinToString("|")

    private fun runAnalysisFallback(analysis: CoachRunAnalysis): String {
        val lines = buildList {
            analysis.wentWell.firstOrNull()?.let { add("O que foi bem: $it") }
            analysis.watch.firstOrNull()?.let { add("O que observar: $it") }
            analysis.applyNext.firstOrNull()?.let { add("Como aplicar: $it") }
        }
        if (lines.isEmpty()) return FreeAnswerCopy.RUN_ANALYSIS_FALLBACK
        return "Não consegui abrir a análise agora. O que os dados mostram:\n\n" +
            lines.joinToString("\n\n")
    }

    private sealed interface LoadResult {
        data class Found(val data: CoachLastRunData) : LoadResult

        data object Missing : LoadResult

        data object Failed : LoadResult
    }
}

/** Cache/dedupe identity of the run-analysis prompt (ADR 0078 §6.1). */
private const val RUN_ANALYSIS_PROMPT_VERSION = "run-analysis-v1"
private const val NO_PRESCRIPTION = "no-prescription"
private const val NO_ENGINE_VERSION = "no-engine"
