package com.meucoach.app.coach.cloud

import android.util.Log
import com.meucoach.app.coach.litert.CoachLivreErrorKind
import com.meucoach.core.domain.coach.chat.CloudContextBudget
import com.meucoach.core.domain.coach.chat.CloudContextPlanner
import com.meucoach.core.domain.coach.chat.CloudGroundingFacts
import com.meucoach.core.domain.coach.chat.CloudMessage
import com.meucoach.core.domain.coach.chat.CoachGroundingGuard
import com.meucoach.core.domain.coach.chat.CoachToolLoopPolicy
import com.meucoach.core.domain.coach.chat.GroundingGuardVerdict
import com.meucoach.core.domain.coach.chat.GroundingRepairReport
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

internal sealed interface GuardedFinal {
    data class Text(val text: String, val model: String) : GuardedFinal

    data class Failure(val kind: CoachLivreErrorKind) : GuardedFinal

    data object Cancelled : GuardedFinal
}

internal sealed interface CloudRepairOutcome {
    data class Completed(val text: String, val model: String) : CloudRepairOutcome

    data class Failed(val kind: CoachLivreErrorKind) : CloudRepairOutcome

    data object Cancelled : CloudRepairOutcome
}

/**
 * Grounding turn orchestration of the cloud Coach Livre (ADR 0099 DP-09, CP-07):
 * runs the pure [CoachGroundingGuard] on the buffered final text before any
 * visible event, makes at most one closed-protocol repair request and applies
 * deterministic sentence suppression (or typed failure when nothing remains).
 *
 * Repair rules (documented decision of CP-07):
 * - counts as one request (`requestIndex`) and one loop round
 *   ([CoachToolLoopPolicy.registerRound]); it requires `rounds < MAX_ROUNDS`
 *   and a repair request that fits [CloudContextBudget], uses the remaining
 *   shared `TOTAL_DEADLINE_MS` and never executes tools (any `tool_calls`
 *   response during repair is a repair failure, never a recursive repair);
 * - `trace`, `facts` and `factsTruncated` from the tool rounds stay intact;
 *   usage of the repair round is accumulated by the engine round path and
 *   logged structurally; no raw text/numbers/facts reach logs or reports.
 */
internal class GroundingTurnContext(
    val rounds: Int,
    val requestIndex: Int,
    val remainingMs: Long,
    val budget: CloudContextBudget,
    val baseMessages: List<CloudMessage>,
    val onRepairRound: () -> Unit,
    val sendRepair: suspend (List<CloudMessage>, Int) -> CloudRepairOutcome,
)

internal object CoachLivreGroundingTurn {
    private const val TAG = "MeuCoachCoachLivre"

    suspend fun guardFinalTurn(
        originalText: String,
        originalModel: String,
        grounding: CloudGroundingFacts,
        context: GroundingTurnContext,
    ): GuardedFinal = when (val first = CoachGroundingGuard.review(originalText, grounding)) {
        is GroundingGuardVerdict.Approved -> {
            logGuardApproved(first)
            GuardedFinal.Text(first.text, originalModel)
        }

        is GroundingGuardVerdict.NeedsRepair -> {
            logGuardNeedsRepair(first)
            repairOrSuppress(originalText, originalModel, grounding, first.report, context)
        }

        is GroundingGuardVerdict.Suppressed -> {
            logGuardSuppressed(first)
            GuardedFinal.Text(first.text, originalModel)
        }

        is GroundingGuardVerdict.EmptyAfterSuppression -> {
            logGuardEmpty(first)
            GuardedFinal.Failure(CoachLivreErrorKind.INFERENCE)
        }
    }

    private suspend fun repairOrSuppress(
        originalText: String,
        originalModel: String,
        grounding: CloudGroundingFacts,
        report: GroundingRepairReport,
        context: GroundingTurnContext,
    ): GuardedFinal {
        val repairMessages = buildRepairMessages(context.baseMessages, originalText, report)
        val skipReason = when {
            context.rounds >= CoachToolLoopPolicy.MAX_ROUNDS -> "round_limit"
            !CloudContextPlanner.fitsInBudget(repairMessages, context.budget) -> "budget"
            context.remainingMs <= 0L -> "deadline"
            else -> null
        }
        if (skipReason != null) {
            logGuardRepairSkipped(skipReason, context.rounds)
            return suppressFinal(originalText, originalModel, grounding)
        }
        val nextRound = context.rounds + 1
        val roundNumber = context.requestIndex + 1
        Log.i(TAG, "livre cloud guard repair=attempt round=$nextRound request=$roundNumber")
        context.onRepairRound()
        return when (val outcome = context.sendRepair(repairMessages, roundNumber)) {
            is CloudRepairOutcome.Cancelled -> GuardedFinal.Cancelled

            is CloudRepairOutcome.Failed -> {
                Log.w(
                    TAG,
                    "livre cloud guard repair=failed kind=${outcome.kind.name.lowercase()} round=$nextRound",
                )
                GuardedFinal.Failure(outcome.kind)
            }

            is CloudRepairOutcome.Completed -> handleRepairCompleted(outcome, grounding, nextRound)
        }
    }

    private fun handleRepairCompleted(
        outcome: CloudRepairOutcome.Completed,
        grounding: CloudGroundingFacts,
        round: Int,
    ): GuardedFinal = when (val second = CoachGroundingGuard.review(outcome.text, grounding)) {
        is GroundingGuardVerdict.Approved -> {
            Log.i(
                TAG,
                "livre cloud guard=repaired sentences=${second.flags.sentenceCount} " +
                    "checked=${second.flags.checkedMentions} grounded=${second.flags.groundedMentions} " +
                    "round=$round",
            )
            GuardedFinal.Text(second.text, outcome.model)
        }

        is GroundingGuardVerdict.NeedsRepair -> {
            Log.i(
                TAG,
                "livre cloud guard=needs_repair_after_repair violations=${second.report.violationCount} " +
                    "classes=${metricClasses(second.report)} sentences=${second.flags.sentenceCount} round=$round",
            )
            suppressFinal(outcome.text, outcome.model, grounding)
        }

        is GroundingGuardVerdict.Suppressed -> {
            logGuardSuppressed(second)
            GuardedFinal.Text(second.text, outcome.model)
        }

        is GroundingGuardVerdict.EmptyAfterSuppression -> {
            logGuardEmpty(second)
            GuardedFinal.Failure(CoachLivreErrorKind.INFERENCE)
        }
    }

    private fun suppressFinal(text: String, model: String, grounding: CloudGroundingFacts): GuardedFinal =
        when (val suppressed = CoachGroundingGuard.suppress(text, grounding)) {
            is GroundingGuardVerdict.Suppressed -> {
                logGuardSuppressed(suppressed)
                GuardedFinal.Text(suppressed.text, model)
            }

            is GroundingGuardVerdict.EmptyAfterSuppression -> {
                logGuardEmpty(suppressed)
                GuardedFinal.Failure(CoachLivreErrorKind.INFERENCE)
            }

            is GroundingGuardVerdict.Approved -> {
                logGuardApproved(suppressed)
                GuardedFinal.Text(suppressed.text, model)
            }

            is GroundingGuardVerdict.NeedsRepair -> {
                logGuardNeedsRepair(suppressed)
                GuardedFinal.Failure(CoachLivreErrorKind.INFERENCE)
            }
        }

    private fun buildRepairMessages(
        baseMessages: List<CloudMessage>,
        text: String,
        report: GroundingRepairReport,
    ): List<CloudMessage> = baseMessages +
        CloudMessage.Assistant(content = text) +
        CloudMessage.User(content = CoachGroundingGuard.repairInstruction(report))

    fun contextAnchorDates(snapshotDate: String): Set<String> = runCatching {
        val parsed = LocalDate.parse(snapshotDate)
        val monday = parsed.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        setOf(parsed.toString(), parsed.minusDays(1).toString(), monday.toString())
    }.getOrDefault(emptySet())

    private fun metricClasses(report: GroundingRepairReport): String = report.metrics.joinToString(",") { it.name }

    private fun logGuardApproved(approved: GroundingGuardVerdict.Approved) {
        Log.i(
            TAG,
            "livre cloud guard=approved sentences=${approved.flags.sentenceCount} " +
                "checked=${approved.flags.checkedMentions} grounded=${approved.flags.groundedMentions}",
        )
    }

    private fun logGuardNeedsRepair(repair: GroundingGuardVerdict.NeedsRepair) {
        Log.i(
            TAG,
            "livre cloud guard=needs_repair violations=${repair.report.violationCount} " +
                "classes=${metricClasses(repair.report)} sentences=${repair.flags.sentenceCount}",
        )
    }

    private fun logGuardSuppressed(suppressed: GroundingGuardVerdict.Suppressed) {
        Log.i(
            TAG,
            "livre cloud guard=suppressed removed=${suppressed.removedSentences} " +
                "total=${suppressed.totalSentences} closing=${suppressed.closingAppended} " +
                "checked=${suppressed.flags.checkedMentions} grounded=${suppressed.flags.groundedMentions}",
        )
    }

    private fun logGuardEmpty(empty: GroundingGuardVerdict.EmptyAfterSuppression) {
        Log.w(
            TAG,
            "livre cloud guard=empty_after_suppression removed=${empty.removedSentences} " +
                "total=${empty.totalSentences}",
        )
    }

    private fun logGuardRepairSkipped(reason: String, rounds: Int) {
        Log.i(TAG, "livre cloud guard repair=skipped reason=$reason round=$rounds")
    }
}
