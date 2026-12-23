package com.meucoach.core.domain.coach.chat

/**
 * Loop policy of the two-pass tool sequence (ADR 0097 §2.3/§4.3, CL-03):
 * pass 1 (planner) → read-only executions → pass 2 (speaker, no tools).
 * One planner invocation is one round; the speaker round never emits calls.
 *
 * Pure state machine over simulated clock readings: the engine (CL-04)
 * supplies `nowMillis` and the cooperative cancellation flag. No argument,
 * result or prompt is ever logged here.
 */
data class CoachToolLoopState(
    val callsMade: Int = 0,
    val rounds: Int = 0,
    val startedAtMillis: Long = 0L,
    val cancelled: Boolean = false,
) {
    init {
        require(callsMade >= 0) { "callsMade must not be negative" }
        require(rounds >= 0) { "rounds must not be negative" }
    }
}

enum class CoachLoopDecision {
    CONTINUE,

    /** Proceed to the speaker with the facts gathered so far. */
    SPEAK,

    STOP_MAX_CALLS,
    STOP_MAX_ROUNDS,
    STOP_DEADLINE,
    STOP_CANCELLED,
}

object CoachToolLoopPolicy {
    /** ADR 0097 §2.3: at most 8 calls per answer. */
    const val MAX_CALLS: Int = 8

    /** ADR 0097 §2.3: at most 4 planner rounds per answer. */
    const val MAX_ROUNDS: Int = 4

    /**
     * Total deadline per answer. CL-01 measured a single inference at a
     * 6,0 s median and 18,3 s maximum on the S24U; two passes plus tool
     * executions get three times that ceiling, declared here so CL-04 can
     * tighten it with on-device evidence instead of folklore.
     */
    const val TOTAL_DEADLINE_MS: Long = 60_000L

    fun canCall(state: CoachToolLoopState, nowMillis: Long): CoachLoopDecision = when {
        state.cancelled -> CoachLoopDecision.STOP_CANCELLED
        exceededDeadline(state, nowMillis) -> CoachLoopDecision.STOP_DEADLINE
        state.callsMade >= MAX_CALLS -> CoachLoopDecision.STOP_MAX_CALLS
        state.rounds >= MAX_ROUNDS -> CoachLoopDecision.STOP_MAX_ROUNDS
        else -> CoachLoopDecision.CONTINUE
    }

    /**
     * After a round of executions: keep planning only while calls and
     * rounds remain; otherwise the speaker answers with what was gathered
     * (a truncated page is signalled in the facts, never silently dropped).
     */
    fun afterRound(state: CoachToolLoopState, nowMillis: Long): CoachLoopDecision = when {
        state.cancelled -> CoachLoopDecision.STOP_CANCELLED
        exceededDeadline(state, nowMillis) -> CoachLoopDecision.STOP_DEADLINE
        state.callsMade >= MAX_CALLS -> CoachLoopDecision.SPEAK
        state.rounds >= MAX_ROUNDS -> CoachLoopDecision.SPEAK
        else -> CoachLoopDecision.CONTINUE
    }

    fun registerCall(state: CoachToolLoopState): CoachToolLoopState = state.copy(callsMade = state.callsMade + 1)

    fun registerRound(state: CoachToolLoopState): CoachToolLoopState = state.copy(rounds = state.rounds + 1)

    fun cancel(state: CoachToolLoopState): CoachToolLoopState = state.copy(cancelled = true)

    fun start(nowMillis: Long): CoachToolLoopState = CoachToolLoopState(startedAtMillis = nowMillis)

    private fun exceededDeadline(state: CoachToolLoopState, nowMillis: Long): Boolean =
        nowMillis - state.startedAtMillis > TOTAL_DEADLINE_MS
}
