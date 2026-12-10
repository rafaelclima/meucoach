package com.meucoach.core.domain.coach

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class CoachChatBubblesTest {
    @Test
    fun `title is the first bubble and body follows`() {
        val bubbles = CoachChatBubbles.bubbles(
            title = "Bom dia, Rafael.",
            body = "Hoje é fácil. Bora?",
        )

        assertThat(bubbles).containsExactly("Bom dia, Rafael.", "Hoje é fácil.", "Bora?")
    }

    @Test
    fun `short sentences pack into one bubble`() {
        val bubbles = CoachChatBubbles.split("Primeira. Segunda. Terceira.")

        assertThat(bubbles).containsExactly("Primeira. Segunda. Terceira.")
    }

    @Test
    fun `long sentence breaks at the word boundary`() {
        val text = ("manter o volume da semana sem inventar carga ".repeat(6)).trim() + "."

        val bubbles = CoachChatBubbles.split(text)

        assertThat(bubbles).allMatch { it.length <= CoachChatBubbles.MAX_BUBBLE_CHARS }
        assertThat(bubbles.joinToString(" ")).isEqualTo(text)
    }

    @Test
    fun `empty text has no bubbles`() {
        assertThat(CoachChatBubbles.split("   \n  ")).isEmpty()
    }
}
