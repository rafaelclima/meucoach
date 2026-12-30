package com.meucoach.app.ui.tutorial

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import java.time.Clock

/**
 * Marks whether the user already completed the intro tutorial. It is a UI
 * preference, not athlete data: it lives in SharedPreferences (same pattern as
 * HealthSyncStore) so a Room migration is never needed for it.
 */
class TutorialStore(context: Context, private val clock: Clock = Clock.systemUTC(), prefsName: String = PREFS_NAME) {
    private val prefs = context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
    private var welcomeSeenListener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    fun isIntroDone(): Boolean = prefs.getBoolean(KEY_INTRO_DONE, false)

    /**
     * True when the completed intro was seen before the current content version.
     * It only drives a non-blocking hint in Profile → Help; it never reopens the
     * blocking first-run overlay.
     */
    fun isIntroUpdateAvailable(): Boolean = isIntroDone() && introVersion() < CURRENT_INTRO_VERSION

    fun markIntroDone() {
        prefs.edit {
            putBoolean(KEY_INTRO_DONE, true)
            putInt(KEY_INTRO_VERSION, CURRENT_INTRO_VERSION)
            remove(KEY_TOUR_LAST_SCENE)
            remove(KEY_SPOTLIGHT_STEP)
        }
    }

    fun introVersion(): Int = prefs.getInt(KEY_INTRO_VERSION, 1)

    /** Layer 1 (welcome before the form) is seen once per install; reset clears it. */
    fun isWelcomeSeen(): Boolean = prefs.getBoolean(KEY_WELCOME_SEEN, false)

    fun markWelcomeSeen() {
        prefs.edit { putBoolean(KEY_WELCOME_SEEN, true) }
    }

    /**
     * Watches `welcomeSeen`, including the clear from [reset], so a long-lived
     * gate re-reads it instead of keeping the pre-reset value; null removes it.
     */
    fun setWelcomeSeenListener(onWelcomeSeenChanged: ((Boolean) -> Unit)?) {
        welcomeSeenListener?.let { prefs.unregisterOnSharedPreferenceChangeListener(it) }
        welcomeSeenListener = onWelcomeSeenChanged?.let { callback ->
            SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == KEY_WELCOME_SEEN || key == null) callback(isWelcomeSeen())
            }.also { prefs.registerOnSharedPreferenceChangeListener(it) }
        }
    }

    fun tourLastScene(): Int = prefs.getInt(KEY_TOUR_LAST_SCENE, 0)

    fun setTourLastScene(scene: Int) {
        require(scene >= 0) { "Tour scene must not be negative" }
        prefs.edit { putInt(KEY_TOUR_LAST_SCENE, scene) }
    }

    fun spotlightStep(): Int? = if (prefs.contains(KEY_SPOTLIGHT_STEP)) prefs.getInt(KEY_SPOTLIGHT_STEP, 0) else null

    fun setSpotlightStep(step: Int?) {
        prefs.edit {
            if (step == null) {
                remove(KEY_SPOTLIGHT_STEP)
            } else {
                require(step >= 0) { "Spotlight step must not be negative" }
                putInt(KEY_SPOTLIGHT_STEP, step)
            }
        }
    }

    fun isChecklistDismissed(nowMillis: Long = clock.millis()): Boolean =
        prefs.getLong(KEY_CHECKLIST_DISMISSED_UNTIL, 0L) > nowMillis

    fun dismissChecklist(days: Long = 7, nowMillis: Long = clock.millis()) {
        require(days > 0) { "Dismissal must last at least one day" }
        prefs.edit {
            putLong(KEY_CHECKLIST_DISMISSED_UNTIL, nowMillis + days * MILLIS_PER_DAY)
            remove(KEY_CHECKLIST_REOPENED)
        }
    }

    /**
     * Starts the one-time first-run checklist (BV-02). Only a freshly created
     * profile seeds it; edits, updates and restores never do. Completion and
     * dismissal are stable across midnight and restarts.
     */
    fun startChecklist() {
        if (prefs.contains(KEY_CHECKLIST_STARTED)) return
        prefs.edit { putBoolean(KEY_CHECKLIST_STARTED, true) }
    }

    fun isChecklistStarted(): Boolean = prefs.getBoolean(KEY_CHECKLIST_STARTED, false)

    fun markChecklistCompleted() {
        if (prefs.contains(KEY_CHECKLIST_COMPLETED)) return
        prefs.edit {
            putBoolean(KEY_CHECKLIST_COMPLETED, true)
            remove(KEY_CHECKLIST_REOPENED)
        }
    }

    fun isChecklistCompleted(): Boolean = prefs.getBoolean(KEY_CHECKLIST_COMPLETED, false)

    /** True while a manual replay is showing steps that were already completed. */
    fun isChecklistReopened(): Boolean = prefs.getBoolean(KEY_CHECKLIST_REOPENED, false)

    /** Manual reopen from Profile → Help; milestones stay as memory. */
    fun reopenChecklist() {
        prefs.edit {
            putBoolean(KEY_CHECKLIST_STARTED, true)
            remove(KEY_CHECKLIST_COMPLETED)
            remove(KEY_CHECKLIST_DISMISSED_UNTIL)
            putBoolean(KEY_CHECKLIST_REOPENED, true)
        }
    }

    /** Full local reset: the next onboarding starts with the tutorial available again. */
    fun reset() {
        prefs.edit().clear().apply()
    }

    companion object {
        const val PREFS_NAME = "meucoach_tutorial"
        private const val KEY_INTRO_DONE = "introDone"
        private const val KEY_INTRO_VERSION = "introVersion"
        private const val KEY_CHECKLIST_DISMISSED_UNTIL = "checklistDismissedUntil"
        private const val KEY_CHECKLIST_STARTED = "checklistStarted"
        private const val KEY_CHECKLIST_COMPLETED = "checklistCompleted"
        private const val KEY_CHECKLIST_REOPENED = "checklistReopened"
        private const val KEY_WELCOME_SEEN = "welcomeSeen"
        private const val KEY_TOUR_LAST_SCENE = "tourLastScene"
        private const val KEY_SPOTLIGHT_STEP = "spotlightStep"
        const val CURRENT_INTRO_VERSION = 4
        private const val MILLIS_PER_DAY = 24 * 60 * 60 * 1000L
    }
}
