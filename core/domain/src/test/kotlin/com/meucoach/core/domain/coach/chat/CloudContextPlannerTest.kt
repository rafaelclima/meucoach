package com.meucoach.core.domain.coach.chat

import com.meucoach.core.coach.contract.CoachLivrePrompts
import com.meucoach.core.coach.contract.CoachLivreTools
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test
import java.time.Instant

class CloudContextPlannerTest {
    private val snapshot = CoachContextSnapshot(
        date = "2026-12-23",
        timezone = "America/Sao_Paulo",
        athleteName = "Marina",
        stage = "Base",
    )

    private fun turn(id: String, body: String, role: CoachChatRole = CoachChatRole.USER) =
        CoachChatMessage(id, role, body, Instant.parse("2026-12-23T12:00:00Z"))

    private fun conversation(vararg messages: CoachChatMessage) = CoachChatConversation(
        id = "conv",
        timezone = "America/Sao_Paulo",
        messages = messages.toList(),
    )

    @Test
    fun `default plan fits prompt and tools with snapshot only at the end`() {
        val plan = CloudContextPlanner.plan(
            conversation = conversation(),
            snapshot = snapshot,
            question = "Qual foi minha última corrida?",
        )
        assertThat(plan.fits).isTrue()
        assertThat(plan.historyIncluded).isEqualTo(0)
        assertThat(plan.historyDropped).isEqualTo(0)
        assertThat(plan.messages).hasSize(2)
        val system = plan.messages.first() as CloudMessage.System
        assertThat(system.content).isEqualTo(CoachLivrePrompts.CLOUD_SYSTEM)
        val finalUser = plan.messages.last() as CloudMessage.User
        assertThat(finalUser.content).contains("2026-12-23", "America/Sao_Paulo", "Estágio atual: Base")
        assertThat(finalUser.content).contains("Qual foi minha última corrida?")
        assertThat(finalUser.content).doesNotContain("Marina", "Atleta:")
        assertThat(plan.messages.dropLast(1).joinToString { (it as? CloudMessage.System)?.content.orEmpty() })
            .doesNotContain("2026-12-23")
        val budget = CloudContextBudget()
        assertThat(plan.estimatedTotalTokens)
            .isEqualTo(plan.estimatedPromptTokens + budget.outputReserveTokens + budget.marginTokens)
    }

    @Test
    fun `oldest history is dropped first keeping chronological newest suffix`() {
        val turns = (1..30).map { index ->
            turn("t$index", "turno $index " + "x".repeat(300))
        }
        val plan = CloudContextPlanner.plan(
            conversation = conversation(*turns.toTypedArray()),
            snapshot = snapshot,
            question = "Como estou?",
            budget = CloudContextBudget(contextMaxTokens = 6000),
        )
        assertThat(plan.fits).isTrue()
        assertThat(plan.historyIncluded).isGreaterThan(0)
        assertThat(plan.historyIncluded).isLessThan(turns.size)
        assertThat(plan.historyDropped).isEqualTo(turns.size - plan.historyIncluded)
        val history = plan.messages.filter {
            it !is CloudMessage.System || it.content != CoachLivrePrompts.CLOUD_SYSTEM
        }.dropLast(1)
        assertThat(history).hasSize(plan.historyIncluded)
        assertThat(history.first()).isInstanceOf(CloudMessage.User::class.java)
        assertThat((history.first() as CloudMessage.User).content).startsWith("turno ")
        assertThat((history.first() as CloudMessage.User).content)
            .contains("turno ${plan.historyDropped + 1} ")
        assertThat((history.last() as CloudMessage.User).content).contains("turno 30 ")
        assertThat(plan.messages.last()).isInstanceOf(CloudMessage.User::class.java)
        val last = plan.messages.last() as CloudMessage.User
        assertThat(last.content).contains("Como estou?")
    }

    @Test
    fun `summary renders as context never fact and keeps chronological order`() {
        val summary = turn("s1", "Resumo curto da conversa.", CoachChatRole.SUMMARY)
        val user = turn("u1", "Pergunta antiga")
        val assistant = turn("a1", "Resposta antiga", CoachChatRole.ASSISTANT)
        val plan = CloudContextPlanner.plan(
            conversation = conversation(summary, user, assistant),
            snapshot = snapshot,
            question = "E agora?",
        )
        assertThat(plan.fits).isTrue()
        assertThat(plan.historyIncluded).isEqualTo(3)
        val rendered = plan.messages.drop(1).dropLast(1)
        assertThat(rendered).hasSize(3)
        val summaryMessage = rendered[0] as CloudMessage.System
        assertThat(summaryMessage.content).startsWith("Resumo (contexto, nunca fato): ")
        assertThat(summaryMessage.content).contains("Resumo curto da conversa.")
        assertThat(rendered[1]).isEqualTo(CloudMessage.User("Pergunta antiga"))
        assertThat(rendered[2]).isEqualTo(CloudMessage.Assistant(content = "Resposta antiga"))
    }

    @Test
    fun `current question is never cut even when fixed blocks overflow`() {
        val question = "Pergunta " + "q".repeat(200_000)
        val plan = CloudContextPlanner.plan(
            conversation = conversation(turn("t1", "histórico")),
            snapshot = snapshot,
            question = question,
        )
        assertThat(plan.fits).isFalse()
        assertThat(plan.historyIncluded).isEqualTo(0)
        assertThat(plan.historyDropped).isEqualTo(1)
        assertThat(plan.messages).hasSize(2)
        val finalUser = plan.messages.last() as CloudMessage.User
        assertThat(finalUser.content).contains(question)
        assertThat(plan.estimatedTotalTokens).isGreaterThan(CloudContextBudget.DEFAULT_CONTEXT_TOKENS)
    }

    @Test
    fun `custom calibration changes estimates and history selection`() {
        val budget = CloudContextBudget()
        assertThat(budget.estimateTokens("")).isEqualTo(0)
        assertThat(budget.estimateTokens("abcd")).isEqualTo(2)
        assertThat(CloudContextBudget(charsPerToken = 4.0).estimateTokens("abcd")).isEqualTo(1)
        val turns = (1..20).map { index -> turn("t$index", "y".repeat(200)) }
        val largeContext = CloudContextBudget(contextMaxTokens = 32_000)
        val tightContext = CloudContextBudget(contextMaxTokens = 4000)
        val large = CloudContextPlanner.plan(
            conversation(*turns.toTypedArray()),
            snapshot,
            "Pergunta",
            budget = largeContext,
        )
        val tight = CloudContextPlanner.plan(
            conversation(*turns.toTypedArray()),
            snapshot,
            "Pergunta",
            budget = tightContext,
        )
        assertThat(tight.historyIncluded).isLessThan(large.historyIncluded)
        val withoutTools = CloudContextPlanner.plan(
            conversation = conversation(),
            snapshot = snapshot,
            question = "Pergunta",
            toolsJson = "",
        )
        val withTools = CloudContextPlanner.plan(
            conversation = conversation(),
            snapshot = snapshot,
            question = "Pergunta",
            toolsJson = CoachLivreTools.cloudToolsJson(),
        )
        assertThat(withTools.estimatedPromptTokens - withoutTools.estimatedPromptTokens)
            .isEqualTo(CloudContextBudget().estimateTokens(CoachLivreTools.cloudToolsJson()))
    }

    @Test
    fun `invalid budget and blank fixed inputs are rejected`() {
        assertThatThrownBy { CloudContextBudget(contextMaxTokens = 0) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { CloudContextBudget(charsPerToken = 0.0) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { CloudContextBudget(charsPerToken = Double.NaN) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { CloudContextBudget(outputReserveTokens = -1) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { CloudContextBudget(marginTokens = -1) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { CloudContextBudget(messageOverheadTokens = -1) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy {
            CloudContextPlanner.plan(
                conversation = conversation(),
                snapshot = snapshot,
                question = "Pergunta",
                systemPrompt = " ",
            )
        }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy {
            CloudContextPlanner.plan(
                conversation = conversation(),
                snapshot = snapshot,
                question = " ",
            )
        }.isInstanceOf(IllegalArgumentException::class.java)
    }
}
