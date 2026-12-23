package com.meucoach.core.domain.coach.chat

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class CoachToolLoopPolicyTest {

    @Test
    fun `two pass sequence goes planner rounds then speaks`() {
        val policy = CoachToolLoopPolicy
        var state = policy.start(nowMillis = 1_000L)
        // Pass 1, round 1: two calls planned and executed.
        state = policy.registerRound(state)
        assertThat(policy.canCall(state, 1_100L)).isEqualTo(CoachLoopDecision.CONTINUE)
        state = policy.registerCall(state)
        state = policy.registerCall(policy.registerCall(state))
        assertThat(state.callsMade).isEqualTo(3)
        assertThat(policy.afterRound(state, 1_200L)).isEqualTo(CoachLoopDecision.CONTINUE)
        // Pass 2 is the speaker: no further calls are registered by design.
        state = policy.registerRound(state)
        assertThat(policy.afterRound(state, 1_300L)).isEqualTo(CoachLoopDecision.CONTINUE)
    }

    @Test
    fun `max calls forces speak with gathered facts`() {
        val policy = CoachToolLoopPolicy
        var state = policy.start(0L)
        repeat(policy.MAX_CALLS) { state = policy.registerCall(state) }
        assertThat(policy.canCall(state, 10L)).isEqualTo(CoachLoopDecision.STOP_MAX_CALLS)
        assertThat(policy.afterRound(state, 10L)).isEqualTo(CoachLoopDecision.SPEAK)
    }

    @Test
    fun `max rounds forces speak`() {
        val policy = CoachToolLoopPolicy
        var state = policy.start(0L)
        repeat(policy.MAX_ROUNDS) { state = policy.registerRound(state) }
        assertThat(policy.canCall(state, 10L)).isEqualTo(CoachLoopDecision.STOP_MAX_ROUNDS)
        assertThat(policy.afterRound(state, 10L)).isEqualTo(CoachLoopDecision.SPEAK)
    }

    @Test
    fun `deadline stops calls and rounds`() {
        val policy = CoachToolLoopPolicy
        val state = policy.start(0L)
        val justAfter = policy.TOTAL_DEADLINE_MS + 1
        assertThat(policy.canCall(state, justAfter)).isEqualTo(CoachLoopDecision.STOP_DEADLINE)
        assertThat(policy.afterRound(state, justAfter)).isEqualTo(CoachLoopDecision.STOP_DEADLINE)
        assertThat(policy.canCall(state, policy.TOTAL_DEADLINE_MS)).isEqualTo(CoachLoopDecision.CONTINUE)
    }

    @Test
    fun `cooperative cancellation wins over every other limit`() {
        val policy = CoachToolLoopPolicy
        var state = policy.start(0L)
        repeat(policy.MAX_CALLS) { state = policy.registerCall(state) }
        state = policy.cancel(state)
        assertThat(policy.canCall(state, 10L)).isEqualTo(CoachLoopDecision.STOP_CANCELLED)
        assertThat(policy.afterRound(state, 10L)).isEqualTo(CoachLoopDecision.STOP_CANCELLED)
    }

    @Test
    fun `caps match the adr limits`() {
        assertThat(CoachToolLoopPolicy.MAX_CALLS).isEqualTo(8)
        assertThat(CoachToolLoopPolicy.MAX_ROUNDS).isEqualTo(4)
        assertThat(CoachToolLoopPolicy.TOTAL_DEADLINE_MS).isGreaterThan(0)
    }
}
