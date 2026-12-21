package com.meucoach.app.firstrun

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FirstRunTipStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `marks a tip as shown and persists it`() {
        val prefsName = "first-run-tips-${System.nanoTime()}"
        val store = FirstRunTipStore(context, prefsName)

        assertThat(store.isShown("activities-empty")).isFalse()
        store.markShown("activities-empty")

        assertThat(store.isShown("activities-empty")).isTrue()
        assertThat(FirstRunTipStore(context, prefsName).isShown("activities-empty")).isTrue()
        assertThat(store.isShown("trends-empty")).isFalse()
    }

    @Test
    fun `arms a success tip until the user acts or dismisses`() {
        val prefsName = "first-run-tips-${System.nanoTime()}"
        val store = FirstRunTipStore(context, prefsName)

        assertThat(store.isDue(FirstRunTipIds.CHECK_IN)).isFalse()

        store.markPending(FirstRunTipIds.CHECK_IN)

        assertThat(store.isPending(FirstRunTipIds.CHECK_IN)).isTrue()
        assertThat(store.isDue(FirstRunTipIds.CHECK_IN)).isTrue()
        assertThat(FirstRunTipStore(context, prefsName).isDue(FirstRunTipIds.CHECK_IN)).isTrue()

        store.markShown(FirstRunTipIds.CHECK_IN)

        assertThat(store.isPending(FirstRunTipIds.CHECK_IN)).isFalse()
        assertThat(store.isDue(FirstRunTipIds.CHECK_IN)).isFalse()
    }

    @Test
    fun `does not rearm a consumed tip`() {
        val store = FirstRunTipStore(context, "first-run-tips-${System.nanoTime()}")
        store.markShown(FirstRunTipIds.CHECK_IN)

        store.markPending(FirstRunTipIds.CHECK_IN)

        assertThat(store.isPending(FirstRunTipIds.CHECK_IN)).isFalse()
        assertThat(store.isDue(FirstRunTipIds.CHECK_IN)).isFalse()
    }

    @Test
    fun `the tour tips arm on success and never repeat after shown`() {
        val store = FirstRunTipStore(context, "first-run-tips-${System.nanoTime()}")
        val ids = listOf(
            FirstRunTipIds.FIRST_IMPORT,
            FirstRunTipIds.RUN_DETAIL_STORY,
            FirstRunTipIds.HEALTH_CONNECTED,
            FirstRunTipIds.COACH_FIRST_OPEN,
            FirstRunTipIds.CALIBRATION_HINT,
        )

        ids.forEach { id ->
            assertThat(store.isDue(id)).describedAs(id).isFalse()
            store.markPending(id)
            assertThat(store.isDue(id)).describedAs(id).isTrue()
            store.markShown(id)
            store.markPending(id)
            assertThat(store.isDue(id)).describedAs(id).isFalse()
        }
    }

    @Test
    fun `reset clears pending and shown tips`() {
        val store = FirstRunTipStore(context, "first-run-tips-${System.nanoTime()}")
        store.markPending(FirstRunTipIds.CHECK_IN)

        store.reset()

        assertThat(store.isPending(FirstRunTipIds.CHECK_IN)).isFalse()
        assertThat(store.isShown(FirstRunTipIds.CHECK_IN)).isFalse()
    }
}
