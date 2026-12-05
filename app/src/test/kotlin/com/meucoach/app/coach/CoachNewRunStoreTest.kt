package com.meucoach.app.coach

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.assertj.core.api.Assertions.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CoachNewRunStoreTest {
    private lateinit var store: CoachNewRunStore
    private lateinit var prefsName: String
    private val today = LocalDate.of(2026, 12, 4)
    private val tomorrow = today.plusDays(1)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        prefsName = "coach-new-run-${System.nanoTime()}"
        store = CoachNewRunStore(context, prefsName)
    }

    @Test
    fun `automatic analysis starts enabled in the personal phase`() {
        assertThat(store.autoAnalyzeRuns()).isTrue()
        assertThat(store.canAutoAnalyze(today)).isTrue()
    }

    @Test
    fun `the toggle persists and disables automatic analysis`() {
        store.setAutoAnalyzeRuns(false)

        assertThat(store.autoAnalyzeRuns()).isFalse()
        assertThat(store.canAutoAnalyze(today)).isFalse()

        store.setAutoAnalyzeRuns(true)
        assertThat(store.canAutoAnalyze(today)).isTrue()
    }

    @Test
    fun `seen and analyzed ids survive a new instance`() {
        store.markSeen("run-1")
        store.markAnalyzed("run-1")

        val reopened = CoachNewRunStore(
            ApplicationProvider.getApplicationContext(),
            prefsName,
        )
        assertThat(reopened.lastSeenActivityId()).isEqualTo("run-1")
        assertThat(reopened.lastAnalyzedActivityId()).isEqualTo("run-1")
    }

    @Test
    fun `the daily ceiling is three attempts and resets on the next day`() {
        repeat(CoachNewRunStore.MAX_AUTOMATIC_PER_DAY) {
            store.recordAutomaticAnalysis(today)
        }

        assertThat(store.automaticAnalysesOn(today)).isEqualTo(3)
        assertThat(store.canAutoAnalyze(today)).isFalse()
        assertThat(store.canAutoAnalyze(tomorrow)).isTrue()
        assertThat(store.automaticAnalysesOn(tomorrow)).isZero()

        store.recordAutomaticAnalysis(tomorrow)
        assertThat(store.automaticAnalysesOn(tomorrow)).isEqualTo(1)
    }

    @Test
    fun `reset clears preferences including the toggle`() {
        store.setAutoAnalyzeRuns(false)
        store.markSeen("run-1")
        store.markAnalyzed("run-1")
        store.recordAutomaticAnalysis(today)

        store.reset()

        assertThat(store.autoAnalyzeRuns()).isTrue()
        assertThat(store.lastSeenActivityId()).isNull()
        assertThat(store.lastAnalyzedActivityId()).isNull()
        assertThat(store.automaticAnalysesOn(today)).isZero()
    }
}
