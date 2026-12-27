package com.meucoach.core.domain.coach.chat

import com.meucoach.core.coach.contract.CoachLivreCloudToolCall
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
    fun `default budget declares conservative calibration and rejects non finite or negative bounds`() {
        val budget = CloudContextBudget()
        assertThat(budget.contextMaxTokens).isEqualTo(32_000)
        assertThat(budget.charsPerToken).isEqualTo(3.5)
        assertThat(budget.outputReserveTokens).isEqualTo(1200)
        assertThat(budget.marginTokens).isEqualTo(500)
        assertThat(budget.messageOverheadTokens).isEqualTo(8)
        assertThatThrownBy { CloudContextBudget(charsPerToken = -3.5) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { CloudContextBudget(charsPerToken = Double.POSITIVE_INFINITY) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { CloudContextBudget(contextMaxTokens = -1) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThat(CloudContextBudget(outputReserveTokens = 0, marginTokens = 0).outputReserveTokens)
            .isEqualTo(0)
    }

    @Test
    fun `long conversation cut drops oldest first and orients model to get chat history`() {
        val turns = (1..30).map { index -> turn("t$index", "turno $index " + "x".repeat(300)) }
        val plan = CloudContextPlanner.plan(
            conversation = conversation(*turns.toTypedArray()),
            snapshot = snapshot,
            question = "Como estou hoje?",
            budget = CloudContextBudget(contextMaxTokens = 6000),
        )
        assertThat(plan.fits).isTrue()
        assertThat(plan.historyIncluded).isGreaterThan(0)
        assertThat(plan.historyDropped).isGreaterThan(0)
        assertThat(plan.historyIncluded + plan.historyDropped).isEqualTo(turns.size)
        val history = plan.messages.drop(1).dropLast(1)
        assertThat(history).hasSize(plan.historyIncluded)
        assertThat((history.first() as CloudMessage.User).content)
            .contains("turno ${plan.historyDropped + 1} ")
        assertThat((history.last() as CloudMessage.User).content).contains("turno 30 ")
        val finalUser = plan.messages.last() as CloudMessage.User
        assertThat(finalUser.content).contains("Como estou hoje?")
        assertThat(finalUser.content)
            .contains("get_chat_history", "${plan.historyIncluded}", "${plan.historyDropped}")
        assertThat(history.joinToString { (it as CloudMessage.User).content })
            .doesNotContain("get_chat_history")
    }

    @Test
    fun `short conversation has no cut orientation and absent summary adds no context block`() {
        val plan = CloudContextPlanner.plan(
            conversation = conversation(
                turn("u1", "Oi"),
                turn("a1", "Olá", CoachChatRole.ASSISTANT),
            ),
            snapshot = snapshot,
            question = "Tudo bem?",
        )
        assertThat(plan.historyDropped).isZero()
        assertThat((plan.messages.last() as CloudMessage.User).content).doesNotContain("get_chat_history")
        assertThat(
            plan.messages.none { message ->
                message is CloudMessage.System &&
                    message.content.startsWith("Resumo (contexto, nunca fato):")
            },
        ).isTrue()
        assertThat(plan.historyIncluded).isEqualTo(2)
    }

    @Test
    fun `stable prefix is byte reproducible and snapshot never contaminates old turns`() {
        val history = listOf(
            turn("u1", "Pergunta um"),
            turn("a1", "Resposta um", CoachChatRole.ASSISTANT),
            turn("u2", "Pergunta dois"),
        )
        val firstSnapshot = snapshot.copy(date = "2026-12-23", athleteName = "Fulano Secreto", stage = "Base")
        val same = CloudContextPlanner.plan(conversation(*history.toTypedArray()), firstSnapshot, "Hoje?")
        val again = CloudContextPlanner.plan(conversation(*history.toTypedArray()), firstSnapshot, "Hoje?")
        val otherDay = CloudContextPlanner.plan(
            conversation(*history.toTypedArray()),
            firstSnapshot.copy(date = "2026-12-24", athleteName = "Outro Secreto", stage = "Pico"),
            "E amanhã?",
        )
        assertThat(CloudMessageJson.encode(same.messages))
            .isEqualTo(CloudMessageJson.encode(again.messages))
        assertThat(same.messages).hasSize(5)
        assertThat(same.messages.first()).isEqualTo(CloudMessage.System(CoachLivrePrompts.CLOUD_SYSTEM))
        assertThat(same.messages.dropLast(1)).isEqualTo(otherDay.messages.dropLast(1))
        assertThat(same.messages.dropLast(1).joinToString { messageText(it) })
            .doesNotContain("2026-12-23", "2026-12-24", "Fulano Secreto", "Outro Secreto", "Estágio", "Atleta")
        val finalSame = same.messages.last() as CloudMessage.User
        assertThat(finalSame.content).contains("2026-12-23", "Base", "Hoje?")
        assertThat(finalSame.content).doesNotContain("Fulano Secreto")
        val finalOther = otherDay.messages.last() as CloudMessage.User
        assertThat(finalOther.content).contains("2026-12-24", "Pico", "E amanhã?")
        assertThat(finalOther.content).doesNotContain("Outro Secreto")
    }

    @Test
    fun `consecutive turns share the prior prefix and add only the new tail`() {
        val base = listOf(
            turn("u1", "Pergunta antiga"),
            turn("a1", "Resposta antiga", CoachChatRole.ASSISTANT),
        )
        val first = CloudContextPlanner.plan(conversation(*base.toTypedArray()), snapshot, "Pergunta atual")
        val nextConversation = conversation(
            *(
                base + listOf(
                    turn("u2", "Pergunta atual"),
                    turn("a2", "Resposta atual", CoachChatRole.ASSISTANT),
                )
                ).toTypedArray(),
        )
        val next = CloudContextPlanner.plan(
            nextConversation,
            snapshot.copy(date = "2026-12-24"),
            "Próxima pergunta",
        )
        val oldPrefix = first.messages.dropLast(1)
        assertThat(oldPrefix).isEqualTo(next.messages.take(oldPrefix.size))
        val newTail = next.messages.drop(oldPrefix.size)
        assertThat(newTail).hasSize(3)
        assertThat(newTail[0]).isEqualTo(CloudMessage.User("Pergunta atual"))
        assertThat(newTail[1]).isEqualTo(CloudMessage.Assistant(content = "Resposta atual"))
        val nextFinal = newTail[2] as CloudMessage.User
        assertThat(nextFinal.content).contains("2026-12-24")
        assertThat(nextFinal.content.substringAfter("Pergunta atual do atleta: "))
            .isEqualTo("Próxima pergunta")
    }

    @Test
    fun `summary context never fact and optional snapshot fields stay absent`() {
        val summary = turn("s1", "Resumo: pace 3:00/km.", CoachChatRole.SUMMARY)
        val snapshotWithoutNameOrStage = CoachContextSnapshot(
            date = "2026-12-23",
            timezone = "America/Sao_Paulo",
        )
        val plan = CloudContextPlanner.plan(
            conversation(summary, turn("u1", "Oi")),
            snapshotWithoutNameOrStage,
            "Qual meu pace?",
        )
        val rendered = plan.messages.drop(1).dropLast(1)
        assertThat(rendered.first()).isInstanceOf(CloudMessage.System::class.java)
        assertThat((rendered.first() as CloudMessage.System).content)
            .isEqualTo("Resumo (contexto, nunca fato): Resumo: pace 3:00/km.")
        val finalUser = plan.messages.last() as CloudMessage.User
        assertThat(finalUser.content).contains("2026-12-23", "America/Sao_Paulo")
        assertThat(finalUser.content).doesNotContain("Atleta:", "Estágio atual", "null")
        val zeroReserve = CloudContextBudget(outputReserveTokens = 0, marginTokens = 0)
        val minimal = CloudContextPlanner.plan(
            conversation = conversation(),
            snapshot = snapshotWithoutNameOrStage,
            question = "Oi",
            budget = zeroReserve,
        )
        assertThat(minimal.estimatedTotalTokens).isEqualTo(minimal.estimatedPromptTokens)
    }

    @Test
    fun `round request estimate includes tools passback and detects overflow`() {
        val budget = CloudContextBudget()
        val plan = CloudContextPlanner.plan(conversation(), snapshot, "Oi")
        val baseTokens = CloudContextPlanner.estimateRequestPromptTokens(plan.messages, budget)
        assertThat(baseTokens).isGreaterThan(0)
        assertThat(baseTokens).isEqualTo(plan.estimatedPromptTokens)
        assertThat(CloudContextPlanner.fitsInBudget(plan.messages, budget)).isEqualTo(plan.fits)
        assertThat(plan.fits).isTrue()
        val call = CoachLivreCloudToolCall("c1", "get_health", """{"from":"2026-12-23"}""")
        val passback = plan.messages +
            CloudMessage.Assistant(content = "vou ver", toolCalls = listOf(call)) +
            CloudMessage.Tool("c1", "resultado ".repeat(600))
        val passbackTokens = CloudContextPlanner.estimateRequestPromptTokens(passback, budget)
        assertThat(passbackTokens).isGreaterThan(baseTokens)
        val tight = CloudContextBudget(
            contextMaxTokens = 4200,
            outputReserveTokens = 0,
            marginTokens = 0,
        )
        assertThat(CloudContextPlanner.fitsInBudget(plan.messages, tight)).isTrue()
        assertThat(CloudContextPlanner.fitsInBudget(passback, tight)).isFalse()
        assertThat(CloudContextPlanner.fitsInBudget(plan.messages, CloudContextBudget(contextMaxTokens = 100)))
            .isFalse()
    }

    @Test
    fun `planner renders only context and preserves fixed cloud prompt without training rules`() {
        val plan = CloudContextPlanner.plan(
            conversation = conversation(),
            snapshot = snapshot,
            question = "Qual a próxima sessão?",
        )
        assertThat(plan.messages).hasSize(2)
        assertThat(plan.messages[0]).isEqualTo(CloudMessage.System(CoachLivrePrompts.CLOUD_SYSTEM))
        val finalUser = plan.messages[1] as CloudMessage.User
        assertThat(finalUser.content).isEqualTo(
            snapshot.copy(athleteName = null).render() +
                "\nPergunta atual do atleta: Qual a próxima sessão?",
        )
        assertThat(finalUser.content).doesNotContain("weekly-plan", "ruleId", "pace alvo", "séries")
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

    private fun messageText(message: CloudMessage): String = when (message) {
        is CloudMessage.System -> message.content

        is CloudMessage.User -> message.content

        is CloudMessage.Tool -> message.content

        is CloudMessage.Assistant -> (message.content.orEmpty()) +
            message.toolCalls.joinToString { it.id + it.name + it.argumentsJson }
    }
}
