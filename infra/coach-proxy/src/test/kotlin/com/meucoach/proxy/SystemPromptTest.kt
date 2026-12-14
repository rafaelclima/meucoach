package com.meucoach.proxy

import com.meucoach.core.coach.contract.CoachSystemPrompts
import kotlin.test.Test
import kotlin.test.assertEquals

/** The proxy maps every kind to the shared contract, with no local copy. */
class SystemPromptTest {
    @Test
    fun `maps kinds and modes to the shared prompts`() {
        assertEquals(CoachSystemPrompts.EXPLAIN, systemPrompt("explain"))
        assertEquals(CoachSystemPrompts.REVIEW, systemPrompt("review"))
        assertEquals(CoachSystemPrompts.REPLAN, systemPrompt("replan-suggest"))
        assertEquals(CoachSystemPrompts.FREE_ANSWER, systemPrompt("free-answer"))
        assertEquals(
            CoachSystemPrompts.RUN_ANALYSIS,
            systemPrompt("free-answer", """{"mode":"ANALYSIS"}"""),
        )
        assertEquals(
            CoachSystemPrompts.APPLY_WORKOUT,
            systemPrompt("free-answer", """{"mode":"APPLY"}"""),
        )
    }

    @Test
    fun `appends the start appendix when the payload carries the stage`() {
        assertEquals(
            CoachSystemPrompts.EXPLAIN + "\n\n" + CoachSystemPrompts.START_TO_RUN_APPENDIX,
            systemPrompt("explain", """{"trainingStage":"START_TO_RUN","startToRunWeek":2}"""),
        )
        assertEquals(
            CoachSystemPrompts.RUN_ANALYSIS + "\n\n" + CoachSystemPrompts.START_TO_RUN_APPENDIX,
            systemPrompt(
                "free-answer",
                """{"mode":"ANALYSIS","trainingStage":"START_TO_RUN","startToRunWeek":2}""",
            ),
        )
        assertEquals(
            CoachSystemPrompts.REVIEW + "\n\n" + CoachSystemPrompts.START_TO_RUN_APPENDIX,
            systemPrompt("review", """{"trainingStage":"START_TO_RUN","startToRunWeek":2}"""),
        )
    }
}
