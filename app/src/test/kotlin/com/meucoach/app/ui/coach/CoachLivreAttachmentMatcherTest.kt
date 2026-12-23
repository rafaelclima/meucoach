package com.meucoach.app.ui.coach

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

/**
 * CL-06 matcher contract: quick prompts and clear free equivalents attach;
 * anything else — including ambiguous multi-topic questions — attaches
 * nothing, and matching never blocks or alters the text (the engine always
 * receives the question unchanged; the matcher only adds a card).
 */
class CoachLivreAttachmentMatcherTest {

    @Test
    fun `quick prompts fixos casam com o anexo correspondente`() {
        assertThat(CoachLivreAttachmentMatcher.match(CoachLivreQuickPrompts.EXPLAIN_WEEK))
            .isEqualTo(CoachLivreAttachmentKind.EXPLAIN_WEEK)
        assertThat(CoachLivreAttachmentMatcher.match(CoachLivreQuickPrompts.REVIEW_WEEK))
            .isEqualTo(CoachLivreAttachmentKind.REVIEW_WEEK)
        assertThat(CoachLivreAttachmentMatcher.match(CoachLivreQuickPrompts.LAST_RUN))
            .isEqualTo(CoachLivreAttachmentKind.LAST_RUN)
        assertThat(CoachLivreAttachmentMatcher.match(CoachLivreQuickPrompts.APPLY_TODAY))
            .isEqualTo(CoachLivreAttachmentKind.APPLY_TODAY)
        assertThat(CoachLivreAttachmentMatcher.match(CoachLivreQuickPrompts.PROGRESS))
            .isEqualTo(CoachLivreAttachmentKind.PROGRESS)
    }

    @Test
    fun `equivalentes livres claros casam sem acento nem caixa`() {
        assertThat(CoachLivreAttachmentMatcher.match("como foi minha ÚLTIMA corrida?"))
            .isEqualTo(CoachLivreAttachmentKind.LAST_RUN)
        assertThat(CoachLivreAttachmentMatcher.match("me explica a semana, por favor"))
            .isEqualTo(CoachLivreAttachmentKind.EXPLAIN_WEEK)
        assertThat(CoachLivreAttachmentMatcher.match("como foi minha semana passada"))
            .isEqualTo(CoachLivreAttachmentKind.REVIEW_WEEK)
        assertThat(CoachLivreAttachmentMatcher.match("como aplicar o treino de hoje?"))
            .isEqualTo(CoachLivreAttachmentKind.APPLY_TODAY)
        assertThat(CoachLivreAttachmentMatcher.match("e minha evolução, como vai?"))
            .isEqualTo(CoachLivreAttachmentKind.PROGRESS)
    }

    @Test
    fun `pergunta de outro tema nao ganha anexo`() {
        assertThat(CoachLivreAttachmentMatcher.match("o que é pace?")).isNull()
        assertThat(CoachLivreAttachmentMatcher.match("posso correr com dor no joelho?")).isNull()
        assertThat(CoachLivreAttachmentMatcher.match("quantos km eu corro hoje?")).isNull()
        assertThat(CoachLivreAttachmentMatcher.match("semana passada comi pizza, normal?")).isNull()
        assertThat(CoachLivreAttachmentMatcher.match("")).isNull()
        assertThat(CoachLivreAttachmentMatcher.match("   ")).isNull()
    }

    @Test
    fun `pergunta ambigua com dois temas nao anexa nada`() {
        assertThat(
            CoachLivreAttachmentMatcher.match(
                "analise minha última corrida e me diz como estou evoluindo",
            ),
        ).isNull()
        assertThat(
            CoachLivreAttachmentMatcher.match("explica minha semana passada"),
        ).isNull()
    }
}
