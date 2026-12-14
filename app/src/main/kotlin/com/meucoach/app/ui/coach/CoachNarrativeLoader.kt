package com.meucoach.app.ui.coach

import com.meucoach.app.coach.CoachPlanContext
import com.meucoach.app.coach.CoachPlanSource
import com.meucoach.app.coach.CoachReviewSource
import com.meucoach.core.data.coach.CoachApi
import com.meucoach.core.data.coach.CoachKind
import com.meucoach.core.data.coach.CoachMemoryRepository
import com.meucoach.core.domain.coach.CoachMessageKind
import com.meucoach.core.domain.coach.CoachNumberAllowList
import com.meucoach.core.domain.coach.CoachPromptBuilder
import com.meucoach.core.domain.coach.CoachResponseValidator
import com.meucoach.core.domain.coach.CoachReviewPromptBuilder
import com.meucoach.core.domain.coach.CoachStageContext
import com.meucoach.core.domain.coach.CoachValidationResult
import com.meucoach.core.domain.review.WeeklyReview
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.io.IOException

/**
 * On-demand narrative of the Coach tab (PRD_COACH_CHAT v4).
 *
 * The explanation and the closed-week review are network calls that only run
 * after an explicit request. Opening the tab must never spend a model call on
 * its own. The loader keeps the request/retry state out of `CoachViewModel`,
 * which stays focused on the local day and the free-text routing.
 *
 * The deterministic fallback remains the contract: an invalid response or a
 * network failure never reaches the screen as raw text and never becomes
 * memory.
 */
internal class CoachNarrativeLoader(
    private val consent: StateFlow<Boolean>,
    private val plans: CoachPlanSource,
    private val reviews: CoachReviewSource,
    private val stage: StateFlow<CoachStageContext>,
    private val api: CoachApi,
    private val memory: CoachMemoryRepository,
    private val scope: CoroutineScope,
) {
    private val _explanation =
        MutableStateFlow<CoachExplanationState>(CoachExplanationState.Unavailable)
    val explanation: StateFlow<CoachExplanationState> = _explanation

    private val _review = MutableStateFlow<WeeklyReview?>(null)
    val review: StateFlow<WeeklyReview?> = _review

    private val _reviewState = MutableStateFlow<CoachReviewState>(CoachReviewState.Unavailable)
    val reviewState: StateFlow<CoachReviewState> = _reviewState

    /** Hash of the explanation currently rendered; excluded from the archive. */
    val currentExplainHash = MutableStateFlow<String?>(null)

    private val explainRequested = MutableStateFlow(false)
    private val explainRetryTick = MutableStateFlow(0)
    private val reviewRequested = MutableStateFlow(false)
    private val reviewRetryTick = MutableStateFlow(0)
    private var lastExplainContext: CoachPlanContext? = null
    private var lastExplainStage: CoachStageContext? = null
    private var lastExplainRetry = -1
    private var lastReviewHash: String? = null
    private var lastReviewRetry = -1

    init {
        scope.launch {
            combine(
                consent,
                plans.observeCurrent(),
                explainRequested,
                explainRetryTick,
                stage,
            ) { isConsented, context, requested, retry, stageContext ->
                ExplainInput(isConsented, context, requested, retry, stageContext)
            }.collect { input ->
                val context = input.context
                if (!input.isConsented || !input.requested || context == null) {
                    resetExplanation()
                    return@collect
                }
                if (isSameReadyExplanation(input, context)) {
                    return@collect
                }
                lastExplainRetry = input.retry
                val plan = context.plan
                val prompt = CoachPromptBuilder.build(plan, context.inputsHash, stage = input.stage)
                val stagedHash = prompt.inputsHash
                currentExplainHash.value = stagedHash
                _explanation.value = CoachExplanationState.Loading
                try {
                    val raw = api.explain(prompt, CoachKind.EXPLAIN)
                    if (!consent.value) return@collect
                    val allowed = CoachPromptBuilder.allowedMinutes(prompt)
                    val validated = CoachResponseValidator.validate(
                        raw,
                        allowed = CoachNumberAllowList(
                            minutes = allowed,
                            percents = CoachPromptBuilder.allowedPercents(prompt),
                            counts = CoachPromptBuilder.allowedCounts(prompt),
                        ),
                        forbiddenCodes = prompt.ruleIds.toSet(),
                    )
                    when (validated) {
                        is CoachValidationResult.Valid -> {
                            val response = validated.response
                            recordSafely {
                                memory.recordMessage(
                                    kind = CoachMessageKind.EXPLAIN,
                                    inputsHash = stagedHash,
                                    title = response.title,
                                    body = response.body,
                                    bullets = response.bullets,
                                    provenance = response.provenance,
                                )
                            }
                            lastExplainContext = context
                            lastExplainStage = input.stage
                            currentExplainHash.value = stagedHash
                            android.util.Log.d("Coach", "explain ok hash=$stagedHash")
                            _explanation.value = CoachExplanationState.Ready(
                                title = response.title,
                                body = response.body,
                                bullets = response.bullets,
                                provenance = response.provenance,
                            )
                        }

                        is CoachValidationResult.Invalid -> {
                            android.util.Log.d("Coach", "explain rejected: ${validated.reason}")
                            _explanation.value = CoachExplanationState.Fallback(
                                reason = validated.reason,
                                planRationale = plan.rationale,
                            )
                        }
                    }
                } catch (e: IOException) {
                    if (!consent.value) return@collect
                    android.util.Log.d("Coach", "explain io: ${e.message}")
                    _explanation.value = CoachExplanationState.Fallback(
                        reason = "Sem conexão com o Coach. Mostrando o resumo do seu plano.",
                        planRationale = context.plan.rationale,
                    )
                } catch (e: Exception) {
                    if (!consent.value) return@collect
                    android.util.Log.d("Coach", "explain failed: ${e.message}")
                    _explanation.value = CoachExplanationState.Fallback(
                        reason = "O Coach não respondeu. Mostrando o resumo do seu plano.",
                        planRationale = context.plan.rationale,
                    )
                }
            }
        }
        scope.launch {
            combine(
                consent,
                reviews.observeLastClosedWeek(),
                reviewRequested,
                reviewRetryTick,
                stage,
            ) { isConsented, review, requested, retry, stageContext ->
                ReviewInput(isConsented, review, requested, retry, stageContext)
            }.collect { input ->
                _review.value = input.review
                val review = input.review
                if (!input.isConsented || !input.requested || review == null) {
                    resetReview()
                    return@collect
                }
                val prompt = CoachReviewPromptBuilder.build(review, stage = input.stage)
                if (prompt.inputsHash == lastReviewHash &&
                    _reviewState.value is CoachReviewState.Ready &&
                    input.retry == lastReviewRetry
                ) {
                    return@collect
                }
                lastReviewRetry = input.retry
                _reviewState.value = CoachReviewState.Loading
                try {
                    val raw = api.review(prompt)
                    if (!consent.value) return@collect
                    val validated = CoachResponseValidator.validate(
                        raw = raw,
                        allowed = CoachNumberAllowList(
                            minutes = CoachReviewPromptBuilder.allowedMinutes(prompt),
                            percents = CoachReviewPromptBuilder.allowedPercents(prompt),
                            counts = CoachReviewPromptBuilder.allowedCounts(prompt),
                        ),
                        forbiddenCodes = (prompt.observations + prompt.ruleIds).toSet(),
                    )
                    when (validated) {
                        is CoachValidationResult.Valid -> {
                            val response = validated.response
                            recordSafely {
                                memory.recordMessage(
                                    kind = CoachMessageKind.REVIEW,
                                    inputsHash = prompt.inputsHash,
                                    title = response.title,
                                    body = response.body,
                                    bullets = response.bullets,
                                    provenance = response.provenance,
                                )
                                memory.recordSummary(
                                    weekStart = review.weekStart,
                                    inputsHash = prompt.inputsHash,
                                    title = response.title,
                                    body = response.body,
                                    bullets = response.bullets,
                                    provenance = response.provenance,
                                )
                            }
                            lastReviewHash = prompt.inputsHash
                            android.util.Log.d("Coach", "review ok hash=${prompt.inputsHash}")
                            _reviewState.value = CoachReviewState.Ready(
                                title = response.title,
                                body = response.body,
                                bullets = response.bullets,
                                provenance = response.provenance,
                            )
                        }

                        is CoachValidationResult.Invalid -> {
                            android.util.Log.d("Coach", "review rejected: ${validated.reason}")
                            _reviewState.value = CoachReviewState.Fallback(validated.reason)
                        }
                    }
                } catch (e: IOException) {
                    if (!consent.value) return@collect
                    android.util.Log.d("Coach", "review io: ${e.message}")
                    _reviewState.value = CoachReviewState.Fallback("Sem conexão com o Coach.")
                } catch (e: Exception) {
                    if (!consent.value) return@collect
                    android.util.Log.d("Coach", "review failed: ${e.message}")
                    _reviewState.value = CoachReviewState.Fallback("O Coach não respondeu.")
                }
            }
        }
    }

    fun loadExplanation() {
        if (!consent.value) return
        when (_explanation.value) {
            CoachExplanationState.Loading, is CoachExplanationState.Ready -> return
            else -> Unit
        }
        if (!explainRequested.value) {
            explainRequested.value = true
        } else {
            explainRetryTick.value += 1
        }
    }

    fun retryExplanation() {
        if (!consent.value) return
        if (_explanation.value is CoachExplanationState.Loading) return
        explainRequested.value = true
        explainRetryTick.value += 1
    }

    fun loadReview() {
        if (!consent.value) return
        when (_reviewState.value) {
            CoachReviewState.Loading, is CoachReviewState.Ready -> return
            else -> Unit
        }
        if (!reviewRequested.value) {
            reviewRequested.value = true
        } else {
            reviewRetryTick.value += 1
        }
    }

    fun retryReview() {
        if (!consent.value) return
        if (_reviewState.value is CoachReviewState.Loading) return
        reviewRequested.value = true
        reviewRetryTick.value += 1
    }

    fun revoke() {
        explainRequested.value = false
        explainRetryTick.value = 0
        reviewRequested.value = false
        reviewRetryTick.value = 0
        resetExplanation()
        resetReview()
    }

    private fun isSameReadyExplanation(input: ExplainInput, context: CoachPlanContext): Boolean {
        if (context != lastExplainContext || input.stage != lastExplainStage) return false
        return _explanation.value is CoachExplanationState.Ready && input.retry == lastExplainRetry
    }

    private fun resetExplanation() {
        lastExplainContext = null
        lastExplainStage = null
        lastExplainRetry = -1
        currentExplainHash.value = null
        _explanation.value = CoachExplanationState.Unavailable
    }

    private fun resetReview() {
        lastReviewHash = null
        lastReviewRetry = -1
        _reviewState.value = CoachReviewState.Unavailable
    }

    private inline fun recordSafely(block: () -> Unit) {
        if (!consent.value) return
        runCatching(block).onFailure {
            android.util.Log.d("Coach", "memory write failed: ${it.message}")
        }
    }
}

/** Combined inputs of the on-demand explanation request. */
private data class ExplainInput(
    val isConsented: Boolean,
    val context: CoachPlanContext?,
    val requested: Boolean,
    val retry: Int,
    val stage: CoachStageContext,
)

/** Combined inputs of the on-demand review narrative request. */
private data class ReviewInput(
    val isConsented: Boolean,
    val review: WeeklyReview?,
    val requested: Boolean,
    val retry: Int,
    val stage: CoachStageContext,
)
