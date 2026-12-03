package com.meucoach.app.firstrun

import android.content.Context
import androidx.core.content.edit

/** Remembers one-time contextual tips so the same card never repeats. */
class FirstRunTipStore(context: Context, prefsName: String = PREFS_NAME) {
    private val prefs = context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    fun isShown(tipId: String): Boolean = prefs.getBoolean(tipId, false)

    /** Arms a tip only after the real success it explains; consumed tips stay consumed. */
    fun markPending(tipId: String) {
        if (isShown(tipId)) return
        prefs.edit { putBoolean(pendingKey(tipId), true) }
    }

    fun isPending(tipId: String): Boolean = prefs.getBoolean(pendingKey(tipId), false)

    /** True when a success armed the tip and the user has not acted or dismissed it yet. */
    fun isDue(tipId: String): Boolean = isPending(tipId) && !isShown(tipId)

    fun markShown(tipId: String) {
        prefs.edit {
            putBoolean(tipId, true)
            remove(pendingKey(tipId))
        }
    }

    fun reset() {
        prefs.edit().clear().apply()
    }

    private fun pendingKey(tipId: String): String = "$KEY_PENDING_PREFIX$tipId"

    companion object {
        const val PREFS_NAME = "meucoach_first_run_tips"
        private const val KEY_PENDING_PREFIX = "pending:"
    }
}
