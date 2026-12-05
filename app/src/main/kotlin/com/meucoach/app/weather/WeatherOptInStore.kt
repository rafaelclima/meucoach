package com.meucoach.app.weather

import android.content.Context
import com.meucoach.core.data.weather.WeatherSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Explicit weather opt-in (ADR 0079). Default is off, so the repository never
 * reaches Open-Meteo until the athlete turns it on in Data & privacy.
 *
 * The value is cached in memory for [WeatherSettings] and exposed as a flow for
 * the toggle; disabling only stops the preference, the caller clears the cache.
 */
class WeatherOptInStore(context: Context, prefsName: String = PREFS_NAME) : WeatherSettings {
    private val prefs = context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
    private val _enabled = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, false))

    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    override fun isEnabled(): Boolean = _enabled.value

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
        _enabled.value = enabled
    }

    fun reset() {
        prefs.edit().clear().apply()
        _enabled.value = false
    }

    companion object {
        const val PREFS_NAME = "meucoach_weather"
        private const val KEY_ENABLED = "enabled"
    }
}
