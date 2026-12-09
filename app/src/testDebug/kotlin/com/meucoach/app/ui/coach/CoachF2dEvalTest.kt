package com.meucoach.app.ui.coach

import com.meucoach.app.ui.coach.eval.CoachF2dEvalSuite
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Opt-in live eval for ADR 0081 F2d (10 workout applications + 20 non-regression
 * turns) against the proxy. The synthetic scenarios and checks live in
 * [CoachF2dEvalSuite], shared with the on-device LiteRT harness.
 *
 * `COACH_EVAL_TOKEN_FILE=/tmp/opencode/coach-token ./gradlew \
 *  :app:testDebugUnitTest --tests '*CoachF2dEvalTest*'`
 *
 * Without a token the test is skipped; the normal gates stay offline.
 */
class CoachF2dEvalTest {
    @Test
    fun `runs the 30 scenario eval`(): Unit = runBlocking {
        val token = CoachEvalEnv.token()
        assumeTrue(
            "Set COACH_EVAL_TOKEN or COACH_EVAL_TOKEN_FILE to run the live Coach eval",
            token != null,
        )
        val summary = CoachF2dEvalSuite().run(
            api = CoachEvalEnv.proxy(token.orEmpty()),
            reportFile = File("build/coach-eval/f2d-results.md"),
            only = CoachEvalEnv.only(),
        )

        assertThat(summary.fallbacks.size)
            .describedAs("Fallbacks seguros demais:\n" + summary.fallbacks.joinToString("\n"))
            .isLessThanOrEqualTo(MAX_FALLBACKS)
        assertThat(summary.failures)
            .describedAs("F2d eval failures:\n" + summary.failures.joinToString("\n"))
            .isEmpty()
    }

    private companion object {
        const val MAX_FALLBACKS = 3
    }
}
