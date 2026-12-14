package com.meucoach.app.ui.coach

import com.meucoach.app.coach.CoachTodayWorkoutData
import com.meucoach.app.coach.CoachTodayWorkoutSource
import com.meucoach.core.data.coach.CoachApi
import com.meucoach.core.data.coach.CoachMemoryRepository
import com.meucoach.core.domain.briefing.SessionBriefing
import com.meucoach.core.domain.coach.CoachAnswerMode
import com.meucoach.core.domain.coach.CoachApplyReference
import com.meucoach.core.domain.coach.CoachApplyWorkoutPackBuilder
import com.meucoach.core.domain.coach.CoachFactPack
import com.meucoach.core.domain.coach.CoachFreeAnswerPrompt
import com.meucoach.core.domain.coach.CoachMessageKind
import com.meucoach.core.domain.coach.CoachRecentTurn
import com.meucoach.core.domain.coach.CoachResponse
import com.meucoach.core.domain.coach.CoachResponseValidator
import com.meucoach.core.domain.coach.CoachStageContext
import com.meucoach.core.domain.coach.CoachStagePackBuilder
import com.meucoach.core.domain.coach.CoachValidationResult
import com.meucoach.core.domain.coach.FreeInputIntent
import com.meucoach.core.domain.coach.FreeInputParse
import kotlinx.coroutines.CancellationException
import java.io.IOException

/** Deterministic half of the apply card published before any network call. */
internal data class CoachApplyWorkoutCardData(
    val briefing: SessionBriefing,
    val reference: CoachApplyReference?,
    val facts: List<CoachFactPack>,
    val inputsHash: String,
    val question: String,
    val stage: CoachStageContext = CoachStageContext.STANDARD,
)

/** ViewModel ports the apply flow needs to settle and persist a turn. */
internal data class CoachApplyWorkoutCallbacks(
    val isConsented: () -> Boolean,
    val recentTurns: suspend (String) -> List<CoachRecentTurn>,
    val onMissing: suspend (String, String) -> Unit,
    val onDeterministic: (String, CoachApplyWorkoutCardData) -> Unit,
    val onNarrative: (String, String, CoachApplyWorkoutNarrative) -> Unit,
    val onError: (String, String) -> Unit,
)

/**
 * Structured “how to apply today's workout” answer (ADR 0081 §5).
 *
 * The source reads the persisted prescription/briefing and an optional
 * same-type reference; the pure pack builder formats them. The deterministic
 * card is published first, and only a validated model answer can replace the
 * narrative half. A rest day, missing consent or a failed call keeps the
 * deterministic briefing visible.
 */
internal class CoachApplyWorkoutFlow(
    private val source: CoachTodayWorkoutSource,
    private val api: CoachApi,
    private val memory: CoachMemoryRepository,
    private val cache: MutableMap<String, CoachResponse>,
    private val callbacks: CoachApplyWorkoutCallbacks,
) {
    suspend fun analyze(parsed: FreeInputParse, exchangeId: String) {
        val question = parsed.sanitized.takeIf { it.isNotBlank() } ?: APPLY_WORKOUT_QUESTION
        when (val loaded = load()) {
            LoadResult.Failed -> callbacks.onError(exchangeId, APPLY_SOURCE_ERROR)
            LoadResult.Missing -> callbacks.onMissing(exchangeId, missingHash(question))
            is LoadResult.Found -> analyzeFound(loaded.data, question, exchangeId)
        }
    }

    suspend fun retry(data: CoachApplyWorkoutCardData, exchangeId: String?) {
        val targetId = exchangeId ?: return
        if (data.briefing.isRest) {
            callbacks.onNarrative(
                targetId,
                data.inputsHash,
                CoachApplyWorkoutNarrative.Fallback(restCopy(data.briefing)),
            )
            return
        }
        if (!callbacks.isConsented()) {
            callbacks.onNarrative(targetId, data.inputsHash, CoachApplyWorkoutNarrative.Fallback(APPLY_NO_CONSENT))
            return
        }
        val cached = cache[data.inputsHash]
        if (cached != null) {
            callbacks.onNarrative(targetId, data.inputsHash, cached.narrative())
            return
        }
        callbacks.onNarrative(targetId, data.inputsHash, requestNarrative(data))
    }

    private suspend fun load(): LoadResult = try {
        source.load()?.let(LoadResult::Found) ?: LoadResult.Missing
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        android.util.Log.d("Coach", "today workout failed: ${e.message}")
        LoadResult.Failed
    }

    private suspend fun analyzeFound(data: CoachTodayWorkoutData, question: String, exchangeId: String) {
        val facts = listOfNotNull(
            CoachApplyWorkoutPackBuilder.build(data.briefing, data.reference, data.stage),
            CoachStagePackBuilder.build(data.stage),
        )
        val card = CoachApplyWorkoutCardData(
            briefing = data.briefing,
            reference = data.reference,
            facts = facts,
            inputsHash = applyHash(data),
            question = question,
            stage = data.stage,
        )
        callbacks.onDeterministic(exchangeId, card)
        if (data.briefing.isRest) {
            callbacks.onNarrative(
                exchangeId,
                card.inputsHash,
                CoachApplyWorkoutNarrative.Fallback(restCopy(data.briefing)),
            )
            return
        }
        if (!callbacks.isConsented()) {
            callbacks.onNarrative(exchangeId, card.inputsHash, CoachApplyWorkoutNarrative.Fallback(APPLY_NO_CONSENT))
            return
        }
        val cached = cache[card.inputsHash]
        if (cached != null) {
            callbacks.onNarrative(exchangeId, card.inputsHash, cached.narrative())
            return
        }
        callbacks.onNarrative(exchangeId, card.inputsHash, requestNarrative(card))
    }

    private suspend fun requestNarrative(card: CoachApplyWorkoutCardData): CoachApplyWorkoutNarrative =
        when (val result = request(card)) {
            is RequestResult.Valid -> result.response.narrative()

            is RequestResult.Rejected -> {
                android.util.Log.d("Coach", "apply workout rejected: ${result.reason}")
                CoachApplyWorkoutNarrative.Error(APPLY_REJECTED)
            }

            RequestResult.Failed -> CoachApplyWorkoutNarrative.Fallback(APPLY_OFFLINE)
        }

    private suspend fun request(card: CoachApplyWorkoutCardData): RequestResult {
        if (!callbacks.isConsented()) return RequestResult.Failed
        return try {
            val raw = api.freeAnswer(
                CoachFreeAnswerPrompt(
                    inputsHash = card.inputsHash,
                    intent = FreeInputIntent.ASK_HOW_TO_RUN,
                    dayOfWeek = null,
                    minutes = null,
                    allowedMinutes = emptySet(),
                    allowedPercents = emptySet(),
                    allowedDistancesKm = emptySet(),
                    allowedCounts = emptySet(),
                    question = card.question,
                    engineContext = APPLY_WORKOUT_INSTRUCTION,
                    recentTurns = callbacks.recentTurns(card.question),
                    mode = CoachAnswerMode.APPLY,
                    facts = card.facts,
                    trainingStage = card.stage.stage,
                    startToRunWeek = card.stage.startToRunWeek,
                ),
            )
            if (!callbacks.isConsented()) return RequestResult.Failed
            when (
                val validated = CoachResponseValidator.validateWithFacts(
                    raw,
                    card.facts,
                    mode = CoachAnswerMode.APPLY,
                )
            ) {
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
            android.util.Log.d("Coach", "apply workout io: ${e.message}")
            RequestResult.Failed
        } catch (e: Exception) {
            android.util.Log.d("Coach", "apply workout failed: ${e.message}")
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
            android.util.Log.d("Coach", "apply workout memory failed: ${it.message}")
        }
    }

    private fun CoachResponse.narrative(): CoachApplyWorkoutNarrative.Ready = CoachApplyWorkoutNarrative.Ready(
        title = title,
        body = body,
        sections = sections,
        factsUsed = factsUsed,
        suggestedAction = suggestedAction,
        provenance = provenance,
    )

    private fun applyHash(data: CoachTodayWorkoutData): String = listOf(
        "apply",
        data.today,
        data.prescription.id ?: data.prescription.inputsHash,
        data.prescription.engineVersion,
        data.briefing.engineVersion,
        data.stage.stage.name,
        data.stage.startToRunWeek?.toString() ?: "null",
        APPLY_WORKOUT_PROMPT_VERSION,
    ).joinToString("|")

    private fun missingHash(question: String): String = "apply|missing|$question"

    private fun restCopy(briefing: SessionBriefing): String = listOf(briefing.howToRun, briefing.ifHard)
        .filter { it.isNotBlank() }
        .joinToString(" ")

    private sealed interface LoadResult {
        data class Found(val data: CoachTodayWorkoutData) : LoadResult

        data object Missing : LoadResult

        data object Failed : LoadResult
    }

    private sealed interface RequestResult {
        data class Valid(val response: CoachResponse) : RequestResult

        data class Rejected(val reason: String) : RequestResult

        data object Failed : RequestResult
    }
}

/** Question used when the CTA opens the apply card. */
internal const val APPLY_WORKOUT_QUESTION = "Como aplico o treino de hoje?"

/** Short instruction; the facts are the source of every personal number. */
internal const val APPLY_WORKOUT_INSTRUCTION =
    "Explique como executar o briefing de hoje dentro do que já foi prescrito. " +
        "Não crie treino, bloco, alvo ou aquecimento novo."

internal const val APPLY_NO_CONSENT =
    "Ative a IA para a explicação completa. Os alvos e a estrutura estão nos detalhes."

internal const val APPLY_OFFLINE =
    "Sem conexão agora. Os alvos e a estrutura estão nos detalhes."

internal const val APPLY_REJECTED =
    "Não consegui validar a explicação. Os alvos e a estrutura estão nos detalhes."

internal const val APPLY_SOURCE_ERROR = "Não consegui carregar o treino de hoje. Tente de novo."

internal const val APPLY_NO_TODAY = "Não encontrei uma prescrição para hoje. Veja o treino no Hoje."

/** Cache/dedupe identity of the apply prompt (ADR 0081 §5.2). */
private val APPLY_WORKOUT_PROMPT_VERSION =
    "apply-workout-v1|contract-${com.meucoach.core.coach.contract.CoachSystemPrompts.VERSION}"
