package com.meucoach.app.ui.today

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class TodayLoadDeltaCopyTest {
    @Test
    fun `increase keeps the ratio and points up without a success verdict`() {
        val delta = loadDeltaCopy(1.42)

        assertThat(delta.direction).isEqualTo(LoadDeltaDirection.UP)
        assertThat(delta.label).isEqualTo("1,42× vs. 4 sem")
        assertThat(delta.description)
            .isEqualTo("Carga dos últimos 7 dias: 1,42 vezes a média das 4 semanas anteriores.")
    }

    @Test
    fun `decrease points down and uses the singular verb`() {
        val delta = loadDeltaCopy(0.91)

        assertThat(delta.direction).isEqualTo(LoadDeltaDirection.DOWN)
        assertThat(delta.label).isEqualTo("0,91× vs. 4 sem")
        assertThat(delta.description)
            .isEqualTo("Carga dos últimos 7 dias: 0,91 vez a média das 4 semanas anteriores.")
    }

    @Test
    fun `a ratio that rounds to one is flat and does not invent a direction`() {
        val delta = loadDeltaCopy(1.004)

        assertThat(delta.direction).isEqualTo(LoadDeltaDirection.FLAT)
        assertThat(delta.label).isEqualTo("1,00× vs. 4 sem")
        assertThat(delta.description)
            .isEqualTo("Carga dos últimos 7 dias: igual à média das 4 semanas anteriores.")
    }

    @Test
    fun `thresholds are descriptive and never become a goal`() {
        // The old amber/red/green thresholds no longer change copy or colour.
        assertThat(loadDeltaCopy(1.31).direction).isEqualTo(LoadDeltaDirection.UP)
        assertThat(loadDeltaCopy(1.51).direction).isEqualTo(LoadDeltaDirection.UP)
        assertThat(loadDeltaCopy(1.31).label).isEqualTo("1,31× vs. 4 sem")
    }
}
