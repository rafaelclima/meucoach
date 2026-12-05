package com.meucoach.app.weather

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TreadmillHeatOverrideStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val store = TreadmillHeatOverrideStore(
        context,
        prefsName = "treadmill-test-${System.nanoTime()}",
    )
    private val today = LocalDate.of(2026, 11, 5)

    @Test
    fun `defaults to outdoor with no override`() {
        assertThat(store.overriddenDate.value).isNull()
        assertThat(store.isTreadmill(today)).isFalse()
    }

    @Test
    fun `an override applies only to its local date`() {
        store.setTreadmill(today, true)

        assertThat(store.isTreadmill(today)).isTrue()
        assertThat(store.isTreadmill(today.plusDays(1))).isFalse()
        assertThat(store.overriddenDate.value).isEqualTo(today)
    }

    @Test
    fun `disabling or resetting clears the override`() {
        store.setTreadmill(today, true)
        store.setTreadmill(today, false)
        assertThat(store.isTreadmill(today)).isFalse()

        store.setTreadmill(today, true)
        store.reset()
        assertThat(store.overriddenDate.value).isNull()
        assertThat(store.isTreadmill(today)).isFalse()
    }
}
