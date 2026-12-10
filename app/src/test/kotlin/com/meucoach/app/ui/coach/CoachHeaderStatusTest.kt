package com.meucoach.app.ui.coach

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class CoachHeaderStatusTest {
    @Test
    fun `local label names the model`() {
        assertThat(CoachHeaderStatus(CoachTransport.LOCAL, "Gemma 4 E2B").label)
            .isEqualTo("No aparelho · Gemma 4 E2B")
    }

    @Test
    fun `local without a model stays generic`() {
        assertThat(CoachHeaderStatus(CoachTransport.LOCAL).label).isEqualTo("No aparelho")
    }

    @Test
    fun `cloud and plan labels are explicit`() {
        assertThat(CoachHeaderStatus(CoachTransport.CLOUD).label).isEqualTo("Na nuvem")
        assertThat(CoachHeaderStatus(CoachTransport.PLAN_ONLY).label).isEqualTo("Plano no aparelho")
    }

    @Test
    fun `loading label never promises a route`() {
        assertThat(CoachHeaderStatus(loading = true).label).isEqualTo("Verificando…")
    }
}
