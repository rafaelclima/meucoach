package com.meucoach.core.domain.coach.chat

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test

class CloudFactsTest {

    @Test
    fun `only successful tool results ground and failed calls stay out`() {
        val success = CloudFact("get_health", "[ferramenta get_health] sono 6h47", truncated = true)
        val failure = CloudFact("delete_all", """{"error":"unknown tool"}""", failed = true)
        val knownFailure = CloudFact("get_plan", """{"error":"invalid arguments"}""", failed = true)
        val facts = CloudGroundingFacts(
            question = "Como foi meu sono?",
            facts = listOf(success, failure, knownFailure),
        )
        assertThat(facts.usableFacts).containsExactly(success)
        assertThat(facts.usableText()).isEqualTo("[ferramenta get_health] sono 6h47")
        assertThat(facts.factsTruncated).isTrue()
        assertThat(facts.question).isEqualTo("Como foi meu sono?")
    }

    @Test
    fun `conversation summary is never accepted as tool grounding fact`() {
        assertThatThrownBy { CloudFact("CHAT_SUMMARY", "Resumo com 3:00/km") }
            .isInstanceOf(IllegalArgumentException::class.java)
        val facts = CloudGroundingFacts(question = "Qual meu pace?", facts = emptyList())
        assertThat(facts.usableText()).doesNotContain("3:00")
        assertThat(facts.factsTruncated).isFalse()
    }

    @Test
    fun `context dates are optional and validated as iso anchors`() {
        val base = CloudGroundingFacts(question = "Pergunta")
        assertThat(base.contextDates).isEmpty()
        val withAnchors = CloudGroundingFacts(
            question = "Pergunta",
            contextDates = setOf("2026-12-26", "2026-12-25", "2026-12-21"),
        )
        assertThat(withAnchors.contextDates)
            .containsExactlyInAnyOrder("2026-12-26", "2026-12-25", "2026-12-21")
        assertThatThrownBy {
            CloudGroundingFacts(question = "Pergunta", contextDates = setOf("26/12/2026"))
        }.isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("ISO")
        Unit
    }

    @Test
    fun `successful unknown tool and blank fields are rejected`() {
        assertThatThrownBy { CloudFact("delete_all", "conteúdo") }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("15 read-only")
        assertThatThrownBy { CloudFact(" ", "conteúdo") }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { CloudFact("get_health", " ") }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { CloudGroundingFacts(" ") }
            .isInstanceOf(IllegalArgumentException::class.java)
        val empty = CloudGroundingFacts(question = "Pergunta")
        assertThat(empty.usableFacts).isEmpty()
        assertThat(empty.usableText()).isEmpty()
        assertThat(empty.factsTruncated).isFalse()
    }
}
