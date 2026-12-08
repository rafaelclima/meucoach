package com.meucoach.core.model

/**
 * Shared executable minimums per session kind (ADR 0082, R-PLAN-12).
 *
 * A day below the minimum for its role never receives that session; the
 * engine falls back to another day and explains it. The preference for a day
 * never relaxes these floors.
 */
object SessionDayRules {
    /** A day needs at least this many minutes to hold any session. */
    const val MIN_EASY_MINUTES = 20

    /** A day needs at least this many minutes to hold a quality session. */
    const val MIN_QUALITY_MINUTES = 25

    /** A day needs at least this many minutes to be a long-run candidate. */
    const val MIN_LONG_MINUTES = 30
}
