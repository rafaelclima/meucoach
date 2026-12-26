package com.meucoach.app.coach.probe

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.io.File

/** Offline pre-run cost estimator and opt-in environment guard contracts. */
class DeepSeekSpikeEstimatorTest {
    @Test
    fun `estimate is written outside the repo when requested and contains minimal plan totals`() {
        val estimate = DeepSeekSpikeEstimator.estimateAll()
        val minimal = estimate.getJSONObject("minimalPlan")
        assertThat(minimal.getJSONArray("arms").length()).isEqualTo(2)
        assertThat(minimal.getDouble("totalEstimatedCostUsd")).isGreaterThan(0.0)
        assertThat(minimal.getDouble("totalWorstCaseCostUsd"))
            .isGreaterThan(minimal.getDouble("totalEstimatedCostUsd"))
        val corpus = estimate.getJSONObject("corpus")
        assertThat(corpus.getInt("base")).isEqualTo(50)
        assertThat(corpus.getInt("extended")).isEqualTo(12)
        assertThat(corpus.getInt("total")).isEqualTo(62)
        assertThat(corpus.getInt("anchor")).isEqualTo(20)
        assertThat(corpus.getInt("minimalScenarioExecutionsPerArm")).isEqualTo(82)
        val variations = estimate.getJSONArray("variations")
        assertThat(variations.length()).isEqualTo(5)
        assertThat(estimate.getString("strictMode")).contains("outside the spike")
        val out = System.getenv("DEEPSEEK_SPIKE_ESTIMATE_OUT")?.trim().orEmpty()
        if (out.isNotEmpty()) {
            val file = File(out)
            file.parentFile?.mkdirs()
            file.writeText(estimate.toString(2) + "\n")
        }
    }

    @Test
    fun `ci and absent opt-in never enable the paid driver`() {
        val base = mapOf(
            DeepSeekSpikeEnv.OPT_IN to "1",
            DeepSeekSpikeEnv.API_KEY to "fake-token",
        )
        assertThat(DeepSeekSpikeEnv.isOptIn(base)).isTrue()
        assertThat(DeepSeekSpikeEnv.isOptIn(base + ("CI" to "true"))).isFalse()
        assertThat(DeepSeekSpikeEnv.isOptIn(base + ("GITHUB_ACTIONS" to "true"))).isFalse()
        assertThat(DeepSeekSpikeEnv.isOptIn(base - DeepSeekSpikeEnv.OPT_IN)).isFalse()
        assertThat(DeepSeekSpikeEnv.isOptIn(base - DeepSeekSpikeEnv.API_KEY)).isFalse()
        assertThat(DeepSeekSpikeEnv.isOptIn(base + (DeepSeekSpikeEnv.OPT_IN to "0"))).isFalse()
        assertThat(DeepSeekSpikeEnv.arms(emptyMap())).containsExactly("A", "B")
        val settings = DeepSeekSpikeEnv.settingsFromEnv(
            "B",
            mapOf(
                "DEEPSEEK_SPIKE_SUBSET" to "anchor",
                "DEEPSEEK_SPIKE_MODEL" to "deepseek-v4-pro",
                "DEEPSEEK_SPIKE_THINKING" to "low",
                "DEEPSEEK_SPIKE_RESULT_FORMAT" to "raw",
                "DEEPSEEK_SPIKE_OUT_DIR" to "/tmp/opencode/deepseek-spike-estimate",
            ),
        )
        assertThat(settings.subset).isEqualTo("anchor")
        assertThat(settings.runs).isEqualTo(2)
        assertThat(settings.anchorReruns).isEqualTo(0)
        assertThat(settings.model).isEqualTo("deepseek-v4-pro")
        assertThat(settings.thinking).isEqualTo(SpikeThinking.LOW)
        assertThat(settings.resultFormat).isEqualTo(SpikeResultFormat.RAW)
        assertThat(settings.toString()).doesNotContain("fake-token")
    }
}
