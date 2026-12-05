package com.meucoach.app.weather

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WeatherOptInStoreTest {
    @Test
    fun `starts disabled and persists an explicit enable`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefsName = "weather-opt-in-${System.nanoTime()}"
        val store = WeatherOptInStore(context, prefsName)

        assertThat(store.isEnabled()).isFalse()
        assertThat(store.enabled.value).isFalse()

        store.setEnabled(true)

        assertThat(store.isEnabled()).isTrue()
        assertThat(WeatherOptInStore(context, prefsName).isEnabled()).isTrue()

        store.setEnabled(false)
        assertThat(WeatherOptInStore(context, prefsName).isEnabled()).isFalse()
    }

    @Test
    fun `reset returns to the default and clears the preference`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefsName = "weather-opt-in-reset-${System.nanoTime()}"
        val store = WeatherOptInStore(context, prefsName)
        store.setEnabled(true)

        store.reset()

        assertThat(store.isEnabled()).isFalse()
        assertThat(store.enabled.value).isFalse()
        assertThat(WeatherOptInStore(context, prefsName).isEnabled()).isFalse()
    }
}
