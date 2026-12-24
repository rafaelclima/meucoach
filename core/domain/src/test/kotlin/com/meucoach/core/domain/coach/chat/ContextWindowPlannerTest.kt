package com.meucoach.core.domain.coach.chat

import com.meucoach.core.coach.contract.CoachLivrePrompts
import com.meucoach.core.coach.contract.CoachLivreTools
import com.meucoach.core.domain.coach.gateway.CalculateKind
import com.meucoach.core.domain.coach.gateway.SeriesBucket
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.RaceStatus
import com.meucoach.core.model.Sport
import org.assertj.core.api.Assertions.assertThat
import org.json.JSONObject
import org.junit.Test
import java.time.Instant

class ContextWindowPlannerTest {

    private val snapshot = CoachContextSnapshot(
        date = "2026-12-23",
        timezone = "America/Sao_Paulo",
        athleteName = null,
        stage = null,
    )

    private fun turn(id: String, body: String, role: CoachChatRole = CoachChatRole.USER) =
        CoachChatMessage(id, role, body, Instant.parse("2026-12-23T12:00:00Z"))

    private fun longTurns(count: Int, charsEach: Int = 400): List<CoachChatMessage> =
        (1..count).map { turn("t$it", "x".repeat(charsEach)) }

    @Test
    fun `budget blocks fit the measured context with margin`() {
        val budget = CoachContextBudget
        val speakerTotal = budget.SPEAKER_SYSTEM_MAX + budget.SNAPSHOT_MAX + budget.SUMMARY_MAX +
            budget.RECENT_TURNS_MAX + budget.TOOL_FACTS_MAX + budget.OUTPUT_RESERVE + budget.MARGIN_TOKENS
        assertThat(speakerTotal).isLessThanOrEqualTo(budget.CONTEXT_TOKENS)
    }

    @Test
    fun `real prompts and schema fit their declared ceilings`() {
        val budget = CoachContextBudget
        assertThat(budget.estimateTokens(CoachLivrePrompts.speakerSystem(null)))
            .isLessThanOrEqualTo(budget.SPEAKER_SYSTEM_MAX)
        assertThat(budget.estimateTokens(CoachLivrePrompts.speakerSystem("Marina")))
            .isLessThanOrEqualTo(budget.SPEAKER_SYSTEM_MAX)
        val plannerFixed = budget.estimateTokens(CoachLivrePrompts.PLANNER_SYSTEM) +
            budget.estimateTokens(CoachLivreTools.plannerSchemaJson())
        assertThat(plannerFixed).isLessThanOrEqualTo(budget.PLANNER_FIXED_MAX)
    }

    @Test
    fun `long history keeps only the newest turns that fit`() {
        val turns = longTurns(30)
        val planned = ContextWindowPlanner.planSpeakerContext(
            snapshot = snapshot,
            systemPrompt = CoachLivrePrompts.speakerSystem(null),
            summary = null,
            recentTurns = turns,
            currentQuestion = "Como estou?",
        )
        assertThat(planned.fits).isTrue()
        assertThat(planned.recentTurns).isNotEmpty()
        assertThat(planned.recentTurns.size).isLessThan(turns.size)
        assertThat(planned.recentTurns.last().id).isEqualTo("t30")
        assertThat(planned.estimatedTokens).isLessThanOrEqualTo(CoachContextBudget.CONTEXT_TOKENS)
    }

    @Test
    fun `summary included only when it fits after recent turns`() {
        val summary = turn("s1", "Resumo curto da conversa.", CoachChatRole.SUMMARY)
        val planned = ContextWindowPlanner.planSpeakerContext(
            snapshot = snapshot,
            systemPrompt = CoachLivrePrompts.speakerSystem(null),
            summary = summary,
            recentTurns = listOf(turn("t1", "Oi")),
            currentQuestion = "Qual meu plano?",
        )
        assertThat(planned.summaryIncluded).isTrue()

        val hugeSummary = turn("s2", "y".repeat(4000), CoachChatRole.SUMMARY)
        val crowded = ContextWindowPlanner.planSpeakerContext(
            snapshot = snapshot,
            systemPrompt = CoachLivrePrompts.speakerSystem(null),
            summary = hugeSummary,
            recentTurns = longTurns(20),
            currentQuestion = "Qual meu plano?",
            toolFactsText = "z".repeat(3000),
        )
        assertThat(crowded.summaryIncluded).isFalse()
    }

    @Test
    fun `current question is never cut even when everything else is dropped`() {
        val planned = ContextWindowPlanner.planSpeakerContext(
            snapshot = snapshot,
            systemPrompt = CoachLivrePrompts.speakerSystem(null),
            summary = turn("s1", "Resumo", CoachChatRole.SUMMARY),
            recentTurns = longTurns(50),
            currentQuestion = "q".repeat(200),
            toolFactsText = "f".repeat(2500),
        )
        assertThat(planned.fits).isTrue()
        assertThat(planned.estimatedTokens).isLessThanOrEqualTo(CoachContextBudget.CONTEXT_TOKENS)
    }

    @Test
    fun `overflow of fixed block is reported instead of cutting the question`() {
        val planned = ContextWindowPlanner.planSpeakerContext(
            snapshot = snapshot,
            systemPrompt = CoachLivrePrompts.speakerSystem(null),
            summary = null,
            recentTurns = emptyList(),
            currentQuestion = "q".repeat(20000),
        )
        assertThat(planned.fits).isFalse()
        assertThat(planned.recentTurns).isEmpty()
    }

    @Test
    fun `planner pass fits with recent history and no summary`() {
        val planned = ContextWindowPlanner.planPlannerContext(
            plannerPrompt = CoachLivrePrompts.PLANNER_SYSTEM,
            plannerSchema = CoachLivreTools.plannerSchemaJson(),
            snapshot = snapshot,
            recentTurns = longTurns(20),
            currentQuestion = "Meu sono essa semana?",
        )
        assertThat(planned.fits).isTrue()
        assertThat(planned.summaryIncluded).isFalse()
        assertThat(planned.estimatedTokens).isLessThanOrEqualTo(CoachContextBudget.CONTEXT_TOKENS)
    }

    @Test
    fun `snapshot without name renders no placeholder`() {
        val rendered = CoachContextSnapshot("2026-12-23", "America/Sao_Paulo").render()
        assertThat(rendered).doesNotContain("[", "]", "Atleta:")
        assertThat(rendered).contains("2026-12-23", "America/Sao_Paulo")
        // Derived anchors: 2026-12-23 is a Wednesday.
        assertThat(rendered).contains("2026-12-22", "2026-12-21")
        val named = CoachContextSnapshot("2026-12-23", "America/Sao_Paulo", athleteName = "Marina").render()
        assertThat(named).contains("Atleta: Marina")
        assertThat(named).doesNotContain("Rafael")
    }

    @Test
    fun `planner schema enums match the validated query enums`() {
        fun schemaEnum(tool: String, parameter: String): List<Any?> {
            val properties = JSONObject(CoachLivreTools.plannerSchemaJson())
                .getJSONObject("properties").getJSONObject("calls").getJSONObject("items")
                .getJSONObject("properties").getJSONObject("arguments")
                .getJSONObject("properties").getJSONObject(tool)
                .getJSONObject("parameters").getJSONObject("properties")
            return properties.getJSONObject(parameter).getJSONArray("enum").toList()
        }

        assertThat(schemaEnum("search_activities", "sport"))
            .containsExactlyElementsOf(Sport.entries.map { it.name })
        assertThat(schemaEnum("search_activities", "modality"))
            .containsExactlyElementsOf(ActivityModality.entries.map { it.name })
        assertThat(schemaEnum("get_races", "status"))
            .containsExactlyElementsOf(RaceStatus.entries.map { it.name })
        assertThat(schemaEnum("get_activity_series", "bucket"))
            .containsExactlyElementsOf(SeriesBucket.entries.map { it.name })
        assertThat(schemaEnum("calculate", "kind"))
            .containsExactlyElementsOf(CalculateKind.entries.map { it.name })
    }

    @Test
    fun `estimate is declared calibration never zero for text`() {
        assertThat(CoachContextBudget.estimateTokens("")).isEqualTo(0)
        assertThat(CoachContextBudget.estimateTokens("abcd")).isGreaterThan(0)
    }
}
