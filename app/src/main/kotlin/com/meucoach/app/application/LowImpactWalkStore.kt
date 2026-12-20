package com.meucoach.app.application

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/**
 * Explicit same-day low-impact walk choice (ADR 0092/`R-PLAN-16`).
 *
 * The app does not substitute a run by walking on its own: the athlete accepts
 * the offer for one local date, and that acceptance feeds the day prescription
 * as an input. The value is a day preference, not training data, so it lives
 * in SharedPreferences and expires by date (mirror of `TreadmillHeatOverrideStore`).
 */
class LowImpactWalkStore(context: Context, prefsName: String = PREFS_NAME) {
    private val prefs = context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
    private val _acceptedDate = MutableStateFlow(
        prefs.getString(KEY_DATE, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
    )

    /** Date with an accepted walk; any other date keeps the prescribed run. */
    val acceptedDate: StateFlow<LocalDate?> = _acceptedDate.asStateFlow()

    fun isAccepted(date: LocalDate): Boolean = _acceptedDate.value == date

    fun setAccepted(date: LocalDate, enabled: Boolean) {
        if (enabled) {
            prefs.edit().putString(KEY_DATE, date.toString()).apply()
            _acceptedDate.value = date
        } else {
            prefs.edit().remove(KEY_DATE).apply()
            _acceptedDate.value = null
        }
    }

    fun reset() {
        prefs.edit().clear().apply()
        _acceptedDate.value = null
    }

    companion object {
        const val PREFS_NAME = "meucoach_low_impact_walk"
        private const val KEY_DATE = "date"
    }
}
