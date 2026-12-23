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
        assertThat(CoachModelCatalog.default.structuredAnalysis).isTrue()
    }

    @Test
    fun `gemma 4 e2b is the default download since CL-08`() {
        assertThat(CoachModelCatalog.default).isSameAs(CoachModelCatalog.Gemma4_E2B)
        assertThat(CoachModelCatalog.default.id).isEqualTo("gemma4-e2b-it")
        assertThat(CoachModelCatalog.Gemma3_1B.structuredAnalysis).isFalse()
        assertThat(CoachModelCatalog.all).containsExactly(
            CoachModelCatalog.Gemma3_1B,
            CoachModelCatalog.Gemma4_E2B,
        )
    }
}
