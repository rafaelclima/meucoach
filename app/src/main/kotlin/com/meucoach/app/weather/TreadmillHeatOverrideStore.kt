package com.meucoach.app.weather

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/**
 * Explicit day-level treadmill override for the forecast heat adjustment
 * (ADR 0079 §2.3/B4).
 *
 * The app does not know the session modality before the run. When the profile
 * has treadmill access and a forecast `HOT` would slow the pace, the athlete
 * can say "I will run on the treadmill"; the outdoor adjustment is then not
 * applied for that local date. The value is a UI preference, not training
 * data, so it lives in SharedPreferences and expires by date.
 */
class TreadmillHeatOverrideStore(context: Context, prefsName: String = PREFS_NAME) {
    private val prefs = context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
    private val _overriddenDate = MutableStateFlow(
        prefs.getString(KEY_DATE, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
    )

    /** Date with an active override; any other date is outdoor by default. */
    val overriddenDate: StateFlow<LocalDate?> = _overriddenDate.asStateFlow()

    fun isTreadmill(date: LocalDate): Boolean = _overriddenDate.value == date

    fun setTreadmill(date: LocalDate, enabled: Boolean) {
        if (enabled) {
            prefs.edit().putString(KEY_DATE, date.toString()).apply()
            _overriddenDate.value = date
        } else {
            prefs.edit().remove(KEY_DATE).apply()
            _overriddenDate.value = null
        }
    }

    fun reset() {
        prefs.edit().clear().apply()
        _overriddenDate.value = null
    }

    companion object {
        const val PREFS_NAME = "meucoach_weather_treadmill"
        private const val KEY_DATE = "date"
    }
}
