package com.meucoach.app.ui.activitydetail

import android.util.Log
import com.meucoach.app.application.LinkActivityToSessionRequest
import com.meucoach.app.application.LinkActivityToSessionResult
import com.meucoach.app.application.LinkImportedActivityToSession
import com.meucoach.app.application.UndoActivityLinkResult
import com.meucoach.app.time.TimeProvider
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.StoredActivity
import com.meucoach.core.domain.feedback.SessionComparison
import com.meucoach.core.domain.feedback.SessionComparisonKind
import com.meucoach.core.domain.feedback.WorkoutFeedback
import com.meucoach.core.model.ActivityModality
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.Instant

/** Dependencies of the link/feedback actions of the run detail (PRD-04, PRD-08). */
internal class ActivityDetailLinkFeedbackDeps(
    val repository: ActivityRepository,
    val sessionLinks: LinkImportedActivityToSession,
    val timeProvider: TimeProvider,
)

/**
 * Link-of-session and RPE/note feedback state holder extracted from
 * [ActivityDetailViewModel] (ARQ-01). Validates input, owns the busy/save
 * guards, applies repository changes and asks the host to refresh the derived
 * detail payload afterwards.
 */
internal class ActivityDetailLinkFeedbackController(
    private val scope: CoroutineScope,
    private val activityId: String,
    private val deps: ActivityDetailLinkFeedbackDeps,
    private val currentState: () -> ActivityDetailUiState,
    private val updateState: ((ActivityDetailUiState) -> ActivityDetailUiState) -> Unit,
    private val refreshDerived: suspend (StoredActivity?) -> Unit,
) {
    /** Records the user's RPE/note for this run (ADR 0107); never feeds load. */
    fun saveFeedback(rpe: Int?, note: String?) {
        val current = currentState()
        if (current.feedbackSave is FeedbackSaveUiState.Saving) return
        val base = current.activity
        if (base == null) {
            failFeedback()
            return
        }
        if (rpe != null && rpe !in 1..10) {
            failFeedback()
            return
        }
        val normalizedNote = note?.trim()?.takeIf { it.isNotEmpty() }
        if (normalizedNote != null && normalizedNote.length > MAX_FEEDBACK_NOTE_LENGTH) {
            failFeedback()
            return
        }
        updateState { it.copy(feedbackSave = FeedbackSaveUiState.Saving) }
        scope.launch {
            try {
                val recordedAt = deps.timeProvider.now()
                val saved = deps.repository.updateUserFeedback(
                    activityId = activityId,
                    rpe = rpe,
                    note = normalizedNote,
                    recordedAt = recordedAt,
                )
                if (!saved) {
                    failFeedback()
                    return@launch
                }
                val latest = currentState()
                val stored = (latest.activity ?: base).copy(
                    userRpe = rpe,
                    userNote = normalizedNote,
                    userFeedbackAt = if (rpe != null || normalizedNote != null) {
                        Instant.ofEpochMilli(recordedAt.toEpochMilli())
                    } else {
                        null
                    },
                )
                refreshDerived(stored)
                updateState { it.copy(feedbackSave = FeedbackSaveUiState.Saved) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Log.w(TAG, "Feedback save failed: ${error::class.simpleName}")
                failFeedback()
            }
        }
    }

    /** Clears a previous confirmation/error as soon as the user edits the feedback card. */
    fun resetFeedbackSave() {
        updateState { state ->
            if (state.feedbackSave is FeedbackSaveUiState.Saving) {
                state
            } else {
                state.copy(feedbackSave = FeedbackSaveUiState.Idle)
            }
        }
    }

    /** Links this free run to the same-day planned session shown in the preview (ADR 0106). */
    fun confirmSessionLink() {
        val current = currentState()
        if (current.sessionLinkBusy) return
        if (current.sessionLinkCandidate == null) return
        updateState { it.copy(sessionLinkBusy = true, sessionLinkError = null) }
        scope.launch {
            try {
                val request = LinkActivityToSessionRequest(
                    activityId = activityId,
                    today = deps.timeProvider.currentDate(),
                    zoneId = deps.timeProvider.zoneId.value,
                )
                when (val result = deps.sessionLinks.link(request)) {
                    is LinkActivityToSessionResult.Linked -> {
                        refreshDerived(currentState().activity)
                        val title = result.receipt.sessionTitle.ifBlank { result.preview.target.title }
                        // The reloaded derived grade arms the one-shot
                        // celebration (ADR 0111): the sheet assumes the link
                        // feedback, so the notice text is consumed here. A
                        // missing or uncarded grade keeps today's notice.
                        val celebration = celebrationGrade(currentState())
                        updateState {
                            it.copy(
                                sessionLinkBusy = false,
                                sessionLinkError = null,
                                sessionLinkCandidate = null,
                                sessionLinkReceipt = result.receipt,
                                sessionLinkFeedback = if (celebration != null) {
                                    null
                                } else {
                                    "Corrida vinculada ao treino “$title”."
                                },
                                workoutFeedbackCelebration = celebration,
                            )
                        }
                    }

                    is LinkActivityToSessionResult.Rejected -> {
                        updateState {
                            it.copy(
                                sessionLinkBusy = false,
                                sessionLinkError = result.message,
                            )
                        }
                    }
                }
            } catch (cancellation: CancellationException) {
                updateState { it.copy(sessionLinkBusy = false) }
                throw cancellation
            } catch (error: Exception) {
                Log.w(TAG, "Session link failed: ${error::class.simpleName}")
                updateState {
                    it.copy(
                        sessionLinkBusy = false,
                        sessionLinkError = SESSION_LINK_FAILED,
                    )
                }
            }
        }
    }

    /** Undoes the last link created in this screen; rejects stale receipts safely. */
    fun undoSessionLink() {
        val current = currentState()
        if (current.sessionLinkBusy) return
        val receipt = current.sessionLinkReceipt ?: return
        updateState { it.copy(sessionLinkBusy = true, sessionLinkError = null) }
        scope.launch {
            try {
                when (val result = deps.sessionLinks.undo(receipt)) {
                    is UndoActivityLinkResult.Undone -> {
                        refreshDerived(currentState().activity)
                        updateState {
                            it.copy(
                                sessionLinkBusy = false,
                                sessionLinkReceipt = null,
                                sessionLinkError = null,
                                sessionLinkFeedback = "Vínculo desfeito. A corrida voltou a ser treino livre.",
                            )
                        }
                    }

                    is UndoActivityLinkResult.Rejected -> {
                        refreshDerived(currentState().activity)
                        updateState {
                            it.copy(
                                sessionLinkBusy = false,
                                sessionLinkReceipt = null,
                                sessionLinkFeedback = null,
                                sessionLinkError = result.message,
                            )
                        }
                    }
                }
            } catch (cancellation: CancellationException) {
                updateState { it.copy(sessionLinkBusy = false) }
                throw cancellation
            } catch (error: Exception) {
                Log.w(TAG, "Session unlink failed: ${error::class.simpleName}")
                updateState {
                    it.copy(
                        sessionLinkBusy = false,
                        sessionLinkError = SESSION_UNLINK_FAILED,
                    )
                }
            }
        }
    }

    fun clearSessionLinkError() {
        updateState { state ->
            if (state.sessionLinkBusy) state else state.copy(sessionLinkError = null)
        }
    }

    fun consumeSessionLinkFeedback() {
        updateState { it.copy(sessionLinkFeedback = null) }
    }

    /** Dismissing the sheet clears only the celebration event; the card stays. */
    fun consumeWorkoutFeedbackCelebration() {
        updateState { it.copy(workoutFeedbackCelebration = null) }
    }

    /**
     * The grade worth celebrating over the detail: present in the reloaded
     * derived state (starred or a carded starless variant). Grades whose
     * card the detail never shows do not arm — their notice stays untouched.
     */
    private fun celebrationGrade(state: ActivityDetailUiState): WorkoutFeedback? {
        val feedback = state.workoutFeedback ?: return null
        val ui = workoutFeedbackUi(
            feedback = feedback,
            comparison = state.comparison,
            isTreadmill = state.activity?.imported?.modality == ActivityModality.TREADMILL,
        )
        return feedback.takeIf { ui.showStarsCard }
    }

    /** Drops a receipt/feedback whose link no longer matches the freshly loaded state. */
    fun withoutStaleReceipt(
        current: ActivityDetailUiState,
        activityId: String?,
        comparison: SessionComparison?,
    ): ActivityDetailUiState {
        val stale = current.sessionLinkReceipt?.let { receipt ->
            comparison?.kind != SessionComparisonKind.LINKED || receipt.activityId != activityId
        } == true
        return if (stale) {
            current.copy(
                sessionLinkReceipt = null,
                sessionLinkFeedback = null,
                workoutFeedbackCelebration = null,
            )
        } else {
            current
        }
    }

    private fun failFeedback() {
        updateState { it.copy(feedbackSave = FeedbackSaveUiState.Error(FEEDBACK_SAVE_FAILED)) }
    }

    companion object {
        const val FEEDBACK_SAVE_FAILED = "Não foi possível salvar. Tente de novo."
        const val SESSION_LINK_FAILED = "Não foi possível vincular agora. Tente de novo."
        const val SESSION_UNLINK_FAILED = "Não foi possível desfazer o vínculo. Tente de novo."
        const val MAX_FEEDBACK_NOTE_LENGTH = 200
        private const val TAG = "ActivityDetailVM"
    }
}
