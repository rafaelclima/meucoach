package com.meucoach.app.coach

import android.content.Context
import java.time.LocalDate

/**
 * Local preference state of the proactive run analysis (ADR 0078 §6.2).
 *
 * It only remembers which run the Coach already saw/analyzed and whether the
 * athlete allows the narrative after a new run. It never stores training data:
 * the card itself is derived from Room every time. Automatic analyses are
 * capped per day to bound cost, and one activity is analyzed at most once.
 */
class CoachNewRunStore(context: Context, prefsName: String = PREFS_NAME) {
    private val prefs = context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    /** Personal-phase default is on; the toggle in "Como funciona" is the opt-out. */
    fun autoAnalyzeRuns(): Boolean = prefs.getBoolean(KEY_AUTO_ANALYZE, true)

    fun setAutoAnalyzeRuns(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_ANALYZE, enabled).apply()
    }

    fun lastSeenActivityId(): String? = prefs.getString(KEY_LAST_SEEN, null)

    fun markSeen(activityId: String) {
        prefs.edit().putString(KEY_LAST_SEEN, activityId).apply()
    }

    fun lastAnalyzedActivityId(): String? = prefs.getString(KEY_LAST_ANALYZED, null)

    fun markAnalyzed(activityId: String) {
        prefs.edit().putString(KEY_LAST_ANALYZED, activityId).apply()
    }

    fun automaticAnalysesOn(date: LocalDate): Int = if (prefs.getString(KEY_AUTOMATIC_DATE, null) == date.toString()) {
        prefs.getInt(KEY_AUTOMATIC_COUNT, 0)
    } else {
        0
    }

    /** Auto runs only with the toggle on and inside the daily cost ceiling. */
    fun canAutoAnalyze(date: LocalDate): Boolean =
        autoAnalyzeRuns() && automaticAnalysesOn(date) < MAX_AUTOMATIC_PER_DAY

    /** Counts the attempt, not only the success, so retries cannot bypass the ceiling. */
    fun recordAutomaticAnalysis(date: LocalDate) {
        prefs.edit()
            .putString(KEY_AUTOMATIC_DATE, date.toString())
            .putInt(KEY_AUTOMATIC_COUNT, automaticAnalysesOn(date) + 1)
            .apply()
    }

    fun reset() {
        prefs.edit().clear().apply()
    }

    companion object {
        const val PREFS_NAME = "meucoach_coach_new_run"
        const val MAX_AUTOMATIC_PER_DAY = 3
        private const val KEY_AUTO_ANALYZE = "autoAnalyzeRuns"
        private const val KEY_LAST_SEEN = "lastSeenActivityId"
        private const val KEY_LAST_ANALYZED = "lastAnalyzedActivityId"
        private const val KEY_AUTOMATIC_DATE = "automaticDate"
        private const val KEY_AUTOMATIC_COUNT = "automaticCount"
    }
}
