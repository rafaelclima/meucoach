package com.meucoach.app.ui.coach

import android.util.Log
import com.meucoach.app.coach.CoachLastRunSource
import com.meucoach.app.coach.CoachPlanSource
import com.meucoach.app.coach.CoachProgressSource
import com.meucoach.app.coach.CoachReviewSource
import com.meucoach.app.coach.CoachTodayWorkoutSource
import com.meucoach.core.domain.coach.CoachFactPack
import com.meucoach.core.domain.coach.CoachProgress
import com.meucoach.core.domain.coach.CoachRunAnalysis
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.review.WeeklyReview
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.text.Normalizer
import java.time.LocalDate

/** Deterministic attachment kinds of the Coach Livre (plan §7 CL-06). */
enum class CoachLivreAttachmentKind {
    EXPLAIN_WEEK,
    REVIEW_WEEK,
    LAST_RUN,
    APPLY_TODAY,
    PROGRESS,
}

/**
 * State of the deterministic attachment attached to the current Coach Livre
 * exchange. Ephemeral by design: it lives only in the controller state of the
 * live session (no schema change in CL-06), so reopening the tab drops it
 * instead of resurrecting stale numbers under an old question.
 */
sealed interface CoachLivreAttachmentState {
    val kind: CoachLivreAttachmentKind

    data class Loading(override val kind: CoachLivreAttachmentKind) : CoachLivreAttachmentState

    data class ReadyExplainWeek(
        override val kind: CoachLivreAttachmentKind = CoachLivreAttachmentKind.EXPLAIN_WEEK,
        val plan: WeeklyPlan,
    ) : CoachLivreAttachmentState

    data class ReadyReviewWeek(
        override val kind: CoachLivreAttachmentKind = CoachLivreAttachmentKind.REVIEW_WEEK,
        val review: WeeklyReview,
    ) : CoachLivreAttachmentState

    data class ReadyLastRun(
        override val kind: CoachLivreAttachmentKind = CoachLivreAttachmentKind.LAST_RUN,
        val cardState: CoachRunAnalysisUiState.Ready,
    ) : CoachLivreAttachmentState

    data class ReadyApplyToday(
        override val kind: CoachLivreAttachmentKind = CoachLivreAttachmentKind.APPLY_TODAY,
        val cardState: CoachApplyWorkoutUiState.Ready,
    ) : CoachLivreAttachmentState

    data class ReadyProgress(
        override val kind: CoachLivreAttachmentKind = CoachLivreAttachmentKind.PROGRESS,
        val progressState: CoachProgressUiState.Ready,
    ) : CoachLivreAttachmentState

    /** Honest absence: the deterministic source has nothing to show yet. */
    data class Empty(override val kind: CoachLivreAttachmentKind, val copy: String) : CoachLivreAttachmentState

    /** Source failure; the copy never carries the failure reason or payload. */
    data class Error(override val kind: CoachLivreAttachmentKind, val copy: String) : CoachLivreAttachmentState
}

/**
 * Conservative matcher from a free question to at most one deterministic
 * attachment (CL-06 decision, recorded here and in PROGRESS).
 *
 * This is NOT the legacy `FreeInputParser` gate: it never blocks, refuses,
 * truncates or replaces the question — the text always goes to the Coach
 * Livre engine unchanged, and a match only *adds* the deterministic card
 * beside the answer. Ambiguity (zero or several kinds) always prefers no
 * attachment. Fixed quick prompts match by construction.
 */
object CoachLivreAttachmentMatcher {

    fun match(question: String): CoachLivreAttachmentKind? {
        val text = normalize(question)
        if (text.isBlank()) return null
        val kinds = buildList {
            if (text.contains("ultima corrida")) add(CoachLivreAttachmentKind.LAST_RUN)
            if (EXPLAIN_PHRASES.any(text::contains)) add(CoachLivreAttachmentKind.EXPLAIN_WEEK)
            if (isReviewWeek(text)) add(CoachLivreAttachmentKind.REVIEW_WEEK)
            if (isApplyToday(text)) add(CoachLivreAttachmentKind.APPLY_TODAY)
            if (PROGRESS_PHRASES.any(text::contains)) add(CoachLivreAttachmentKind.PROGRESS)
        }
        return kinds.singleOrNull()
    }

    private fun isReviewWeek(text: String): Boolean {
        if (!text.contains("semana passada")) return false
        return text.contains("minha semana passada") ||
            REVIEW_VERBS.any(text::contains)
    }

    private fun isApplyToday(text: String): Boolean {
        if (!text.contains("treino de hoje")) return false
        return text.contains("aplic") || text.contains("execu") || text.contains("como faco")
    }

    private val EXPLAIN_PHRASES = listOf(
        "explica minha semana",
        "explicar minha semana",
        "explica a semana",
        "explicar a semana",
        "como esta minha semana",
    )

    private val REVIEW_VERBS = listOf(
        "como foi",
        "resume",
        "resumo",
        "revisa",
        "revisao",
        "o que aconteceu",
        "o que rolou",
    )

    private val PROGRESS_PHRASES = listOf(
        "estou evoluindo",
        "minha evolucao",
        "meu progresso",
        "como evolui",
        "estou progredindo",
    )

    /** Lowercase, accent-insensitive, punctuation collapsed; presentation-free. */
    private fun normalize(question: String): String {
        val decomposed = Normalizer.normalize(question.lowercase(), Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[^a-z0-9 ]+"), " ")
            .replace(Regex(" +"), " ")
            .trim()
    }
}

/** Honest pt-BR copy of each attachment kind (presentation only). */
object CoachLivreAttachmentCopy {

    fun loadingTitle(kind: CoachLivreAttachmentKind): String = when (kind) {
        CoachLivreAttachmentKind.EXPLAIN_WEEK -> "Lendo sua semana…"
        CoachLivreAttachmentKind.REVIEW_WEEK -> "Lendo a semana passada…"
        CoachLivreAttachmentKind.LAST_RUN -> "Lendo sua última corrida…"
        CoachLivreAttachmentKind.APPLY_TODAY -> "Lendo o treino de hoje…"
        CoachLivreAttachmentKind.PROGRESS -> "Consultando sua evolução…"
    }

    fun emptyCopy(kind: CoachLivreAttachmentKind): String = when (kind) {
        CoachLivreAttachmentKind.EXPLAIN_WEEK ->
            "Ainda não há um plano montado para explicar. Monte seu plano para ver a semana aqui."

        CoachLivreAttachmentKind.REVIEW_WEEK ->
            "Ainda não dá para revisar a semana passada."

        CoachLivreAttachmentKind.LAST_RUN ->
            "Nenhuma corrida registrada ainda. Importe um treino e eu analiso aqui."

        CoachLivreAttachmentKind.APPLY_TODAY ->
            "Não encontrei uma prescrição para hoje. Veja o treino no Hoje."

        CoachLivreAttachmentKind.PROGRESS ->
            "Pouco histórico ainda. Importe treinos para ver sua evolução."
    }

    fun errorCopy(kind: CoachLivreAttachmentKind): String = when (kind) {
        CoachLivreAttachmentKind.EXPLAIN_WEEK ->
            "Não consegui carregar sua semana. Tenta de novo?"

        CoachLivreAttachmentKind.REVIEW_WEEK ->
            "Não consegui carregar a semana passada. Tenta de novo?"

        CoachLivreAttachmentKind.LAST_RUN ->
            "Não consegui carregar sua última corrida. Tenta de novo?"

        CoachLivreAttachmentKind.APPLY_TODAY ->
            "Não consegui carregar o treino de hoje. Tenta de novo?"

        CoachLivreAttachmentKind.PROGRESS ->
            "Não consegui carregar sua evolução. Tenta de novo?"
    }
}

/**
 * Deterministic producer of the Coach Livre attachments (CL-06).
 *
 * Reuses the same read-only sources and pure builders/calculators as the
 * legacy cards — `CoachRunAnalysisCalculator`/`CoachApplyWorkoutPackBuilder`
 * for facts, `CoachProgress.summarize` for the rollup — so the numbers are
 * the legacy ones by construction. No legacy narrative (`CoachApi`,
 * validator, prompts v4) is invoked: the model prose of the conversation is
 * the engine answer beside the card, and the card carries only the
 * deterministic half (`deterministicOnly` rendering). Failures become typed
 * `Error` states; only the exception class name is logged, never payload.
 */
internal class CoachLivreAttachmentLoader(
    private val plans: CoachPlanSource,
    private val reviews: CoachReviewSource,
    private val lastRun: CoachLastRunSource,
    private val todayWorkout: CoachTodayWorkoutSource,
    private val progress: CoachProgressSource,
) {
    suspend fun load(kind: CoachLivreAttachmentKind): CoachLivreAttachmentState = try {
        when (kind) {
            CoachLivreAttachmentKind.EXPLAIN_WEEK -> loadExplainWeek()
            CoachLivreAttachmentKind.REVIEW_WEEK -> loadReviewWeek()
            CoachLivreAttachmentKind.LAST_RUN -> loadLastRun()
            CoachLivreAttachmentKind.APPLY_TODAY -> loadApplyToday()
            CoachLivreAttachmentKind.PROGRESS -> loadProgress()
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Log.w(TAG, "livre attachment error=${error.javaClass.simpleName} kind=$kind")
        CoachLivreAttachmentState.Error(kind, CoachLivreAttachmentCopy.errorCopy(kind))
    }

    private suspend fun loadExplainWeek(): CoachLivreAttachmentState {
        val context = plans.observeCurrent().first() ?: return CoachLivreAttachmentState.Empty(
            CoachLivreAttachmentKind.EXPLAIN_WEEK,
            CoachLivreAttachmentCopy.emptyCopy(CoachLivreAttachmentKind.EXPLAIN_WEEK),
        )
        return CoachLivreAttachmentState.ReadyExplainWeek(plan = context.plan)
    }

    private suspend fun loadReviewWeek(): CoachLivreAttachmentState {
        val review = reviews.observeLastClosedWeek().first() ?: return CoachLivreAttachmentState.Empty(
            CoachLivreAttachmentKind.REVIEW_WEEK,
            CoachLivreAttachmentCopy.emptyCopy(CoachLivreAttachmentKind.REVIEW_WEEK),
        )
        return CoachLivreAttachmentState.ReadyReviewWeek(review = review)
    }

    private suspend fun loadLastRun(): CoachLivreAttachmentState {
        val data = lastRun.load() ?: return CoachLivreAttachmentState.Empty(
            CoachLivreAttachmentKind.LAST_RUN,
            CoachLivreAttachmentCopy.emptyCopy(CoachLivreAttachmentKind.LAST_RUN),
        )
        val analysis: CoachRunAnalysis =
            com.meucoach.core.domain.coach.CoachRunAnalysisCalculator.calculate(data.toRunInput())
        val facts: List<CoachFactPack> = listOfNotNull(
            com.meucoach.core.domain.coach.CoachRunAnalysisPackBuilder.build(analysis),
            com.meucoach.core.domain.coach.CoachStagePackBuilder.build(analysis.stage),
        )
        val cardState = CoachRunAnalysisUiState.Ready(
            analysis = analysis,
            facts = facts,
            // Never rendered in deterministicOnly mode; carries no model prose.
            narrative = CoachRunAnalysisNarrative.Fallback(""),
            inputsHash = runAttachmentKey(data.activity.id, data.localDate),
            question = RUN_ANALYSIS_QUESTION,
            automatic = false,
        )
        return CoachLivreAttachmentState.ReadyLastRun(cardState = cardState)
    }

    private suspend fun loadApplyToday(): CoachLivreAttachmentState {
        val data = todayWorkout.load() ?: return CoachLivreAttachmentState.Empty(
            CoachLivreAttachmentKind.APPLY_TODAY,
            CoachLivreAttachmentCopy.emptyCopy(CoachLivreAttachmentKind.APPLY_TODAY),
        )
        val facts: List<CoachFactPack> = listOfNotNull(
            com.meucoach.core.domain.coach.CoachApplyWorkoutPackBuilder.build(
                data.briefing,
                data.reference,
                data.stage,
            ),
            com.meucoach.core.domain.coach.CoachStagePackBuilder.build(data.stage),
        )
        val cardState = CoachApplyWorkoutUiState.Ready(
            briefing = data.briefing,
            reference = data.reference,
            facts = facts,
            // Never rendered in deterministicOnly mode; carries no model prose.
            narrative = CoachApplyWorkoutNarrative.Fallback(""),
            inputsHash = applyAttachmentKey(data.today, data.prescription.id ?: data.prescription.inputsHash),
            question = APPLY_WORKOUT_QUESTION,
            stage = data.stage,
        )
        return CoachLivreAttachmentState.ReadyApplyToday(cardState = cardState)
    }

    private suspend fun loadProgress(): CoachLivreAttachmentState {
        val context = progress.observeProgress().first()
        return CoachLivreAttachmentState.ReadyProgress(
            progressState = CoachProgressUiState.Ready(
                summary = CoachProgress.summarize(context.weeks, context.easyPercent28d),
                totalWeeks = context.weeks.size,
                profile = context.profile,
                today = context.today,
                stage = context.stage,
            ),
        )
    }

    private fun runAttachmentKey(activityId: String, date: LocalDate): String = "livre-run|$activityId|$date"

    private fun applyAttachmentKey(today: LocalDate, identity: String): String = "livre-apply|$today|$identity"

    private companion object {
        const val TAG = "MeuCoachCoachLivre"
    }
}
