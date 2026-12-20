package com.meucoach.app.firstrun

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FirstRunMetricsStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clock = Clock.fixed(Instant.parse("2026-11-05T12:00:00Z"), ZoneOffset.UTC)

    @Test
    fun `records the tutorial timeline and the highest step`() {
        val store = store()

        store.markTutorialStarted()
        store.markTutorialStep(1)
        store.markTutorialStep(3)
        store.markTutorialStep(2)
        store.markTutorialCompleted()

        val json = store.toJson()
        assertThat(json.getString(FirstRunMetricsStore.KEY_TUTORIAL_STARTED))
            .isEqualTo("2026-11-05T12:00:00Z")
        assertThat(json.getString(FirstRunMetricsStore.KEY_TUTORIAL_COMPLETED))
            .isEqualTo("2026-11-05T12:00:00Z")
        assertThat(json.getInt(FirstRunMetricsStore.KEY_TUTORIAL_STEP)).isEqualTo(3)
    }

    @Test
    fun `records only the first action`() {
        val store = store()

        store.markFirstAction(FirstActionType.CHECK_IN)
        store.markFirstAction(FirstActionType.IMPORT)

        val json = store.toJson()
        assertThat(json.getString(FirstRunMetricsStore.KEY_FIRST_ACTION_TYPE))
            .isEqualTo(FirstActionType.CHECK_IN.name)
        assertThat(json.getString(FirstRunMetricsStore.KEY_FIRST_ACTION_AT))
            .isEqualTo("2026-11-05T12:00:00Z")
    }

    @Test
    fun `records skip and checklist events`() {
        val store = store()

        store.markTutorialSkipped()
        store.markChecklistDismissed()
        store.markChecklistCompleted()

        val json = store.toJson()
        assertThat(json.getString(FirstRunMetricsStore.KEY_TUTORIAL_SKIPPED))
            .isEqualTo("2026-11-05T12:00:00Z")
        assertThat(json.getString(FirstRunMetricsStore.KEY_CHECKLIST_DISMISSED))
            .isEqualTo("2026-11-05T12:00:00Z")
        assertThat(json.getString(FirstRunMetricsStore.KEY_CHECKLIST_COMPLETED))
            .isEqualTo("2026-11-05T12:00:00Z")
    }

    @Test
    fun `records tour v4 milestones once`() {
        val store = store()

        store.markWelcomeSeen()
        store.markTourVersionReached(4)
        store.markTourVersionReached(3)
        store.markTourSkippedAtScene(2)
        store.markTourSkippedAtScene(5)
        store.markSpotlightCompleted()
        store.markSpotlightCompleted()

        val json = store.toJson()
        assertThat(json.getString(FirstRunMetricsStore.KEY_WELCOME_SEEN_AT))
            .isEqualTo("2026-11-05T12:00:00Z")
        assertThat(json.getInt(FirstRunMetricsStore.KEY_TOUR_VERSION_REACHED)).isEqualTo(4)
        assertThat(json.getInt(FirstRunMetricsStore.KEY_TOUR_SKIPPED_AT_SCENE)).isEqualTo(2)
        assertThat(json.getString(FirstRunMetricsStore.KEY_SPOTLIGHT_COMPLETED_AT))
            .isEqualTo("2026-11-05T12:00:00Z")
        assertThat(json.isNull(FirstRunMetricsStore.KEY_SPOTLIGHT_SKIPPED_AT)).isTrue()
    }

    @Test
    fun `records spotlight skip step once`() {
        val store = store()

        store.markSpotlightSkippedAt(1)
        store.markSpotlightSkippedAt(3)

        val json = store.toJson()
        assertThat(json.getString(FirstRunMetricsStore.KEY_SPOTLIGHT_SKIPPED_AT))
            .isEqualTo("2026-11-05T12:00:00Z")
        assertThat(json.getInt(FirstRunMetricsStore.KEY_SPOTLIGHT_SKIPPED_AT_STEP)).isEqualTo(1)
    }

    private fun store() = FirstRunMetricsStore(
        context = context,
        clock = clock,
        prefsName = "first-run-metrics-${System.nanoTime()}",
    )
}
