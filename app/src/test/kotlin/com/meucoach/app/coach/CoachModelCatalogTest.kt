package com.meucoach.app.coach

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class CoachModelCatalogTest {
    @Test
    fun `gemma 4 e2b is the structured analysis candidate`() {
        val e2b = CoachModelCatalog.Gemma4_E2B

        assertThat(e2b.structuredAnalysis).isTrue()
        assertThat(e2b.license).isEqualTo(CoachModelLicense.APACHE_2_0)
        assertThat(e2b.bytes).isEqualTo(2_588_147_712L)
        assertThat(e2b.sha256).hasSize(64)
        assertThat(CoachModelCatalog.byId(e2b.id)).isSameAs(e2b)
        assertThat(CoachModelCatalog.default.structuredAnalysis).isFalse()
    }

    @Test
    fun `gemma 3 1b stays the default download after the l5 measurement`() {
        assertThat(CoachModelCatalog.default).isSameAs(CoachModelCatalog.Gemma3_1B)
        assertThat(CoachModelCatalog.default.id).isEqualTo("gemma3-1b-it-int4")
        assertThat(CoachModelCatalog.all).containsExactly(
            CoachModelCatalog.Gemma3_1B,
            CoachModelCatalog.Gemma4_E2B,
        )
    }
}
