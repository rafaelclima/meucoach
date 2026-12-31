package com.meucoach.app.story

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class PhotoFilmNotificationTest {
    @Test
    fun `progress copy covers preparing, percent and eta`() {
        assertThat(PhotoFilmNotification.progressText(progress = 0f, etaSec = null))
            .isEqualTo("Preparando o vídeo…")
        assertThat(PhotoFilmNotification.progressText(progress = 0.42f, etaSec = 15))
            .isEqualTo("42% · cerca de 15 segundos restantes")
        assertThat(PhotoFilmNotification.progressText(progress = 0.42f, etaSec = null))
            .isEqualTo("42% concluído")
        assertThat(PhotoFilmNotification.progressText(progress = 1f, etaSec = 0))
            .isEqualTo("Finalizando…")
    }

    @Test
    fun `result copy carries the message and next step`() {
        assertThat(PhotoFilmNotification.completed()).contains("foto viva")
        assertThat(PhotoFilmNotification.failed("Sem foto.")).contains("Sem foto.").contains("tentar de novo")
    }
}
