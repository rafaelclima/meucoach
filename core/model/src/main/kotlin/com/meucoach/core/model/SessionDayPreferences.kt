package com.meucoach.core.model

import java.time.DayOfWeek

/**
 * Preferred days for the long run and quality sessions (ADR 0082, R-PLAN-12).
 *
 * The preference is soft: the engine tries the preferred day first but only
 * uses it when it already satisfies availability, minimums, spacing and phase
 * rules. It never creates a session, changes a dose or relaxes the guards.
 */
data class SessionDayPreferences(val longRunDay: DayOfWeek? = null, val qualityDays: Set<DayOfWeek> = emptySet()) {
    init {
        require(qualityDays.size <= MAX_QUALITY_DAYS) {
            "At most $MAX_QUALITY_DAYS quality days are supported"
        }
        require(longRunDay == null || longRunDay !in qualityDays) {
            "Long run day must not be a quality day"
        }
    }

    val isEmpty: Boolean get() = longRunDay == null && qualityDays.isEmpty()

    fun canonical(): String {
        val long = longRunDay?.name ?: "null"
        val quality = qualityDays.sortedBy { it.value }.joinToString(",") { it.name }
        return "longRunDay=$long;qualityDays=$quality"
    }

    companion object {
        const val MAX_QUALITY_DAYS = 2
    }
}
