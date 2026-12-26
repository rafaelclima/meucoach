package com.meucoach.app.coach.probe

import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * CP-01 paid spike driver — opt-in only and NEVER in CI.
 *
 * Skips unless ALL of:
 * - CI / GITHUB_ACTIONS are absent from the environment;
 * - DEEPSEEK_SPIKE_OPT_IN=1 (explicit opt-in for paid calls);
 * - DEEPSEEK_API_KEY is present in the machine environment.
 *
 * The key is read only from the environment, never logged, never written to
 * disk, never committed. Full synthetic outputs go to DEEPSEEK_SPIKE_OUT_DIR
 * (default: temp dir outside the repo); repo docs receive only aggregates.
 * Run example (from the repo root, outside CI):
 *
 *   DEEPSEEK_SPIKE_OPT_IN=1 ./gradlew :app:testDebugUnitTest \
 *     --tests 'com.meucoach.app.coach.probe.DeepSeekSpikeOptInTest'
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DeepSeekSpikeOptInTest {
    @Test
    fun `opt-in paid spike run`() {
        runBlocking {
            val env = System.getenv()
            assumeFalse("DeepSeek paid spike never runs in CI", DeepSeekSpikeEnv.isCi(env))
            assumeTrue(
                "set DEEPSEEK_SPIKE_OPT_IN=1 to opt in to paid calls",
                env[DeepSeekSpikeEnv.OPT_IN] == "1",
            )
            val apiKey = env[DeepSeekSpikeEnv.API_KEY].orEmpty()
            assumeTrue(
                "DEEPSEEK_API_KEY must be present in the machine environment",
                apiKey.isNotBlank(),
            )
            val arms = DeepSeekSpikeEnv.arms(env)
            val allResults = mutableListOf<SpikeScenarioResult>()
            var outDir = DeepSeekSpikeEnv.settingsFromEnv(arms.first(), env).outDir
            var blindSeed = 20261226L
            for (arm in arms) {
                val settings = DeepSeekSpikeEnv.settingsFromEnv(arm, env)
                outDir = settings.outDir
                blindSeed = settings.blindSeed
                allResults += DeepSeekSpikeRunner.run(settings, apiKey) { line -> println(line) }
            }
            DeepSeekSpikeOutputs.writeBlindPack(outDir, allResults, blindSeed)
            assertThat(allResults).isNotEmpty()
            val outputs = outDir.walkTopDown().filter { it.isFile }.toList()
            assertThat(outputs).isNotEmpty()
            for (file in outputs) {
                assertThat(file.readText()).doesNotContain(apiKey)
            }
        }
    }
}
