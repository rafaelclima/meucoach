package com.meucoach.app.coach

import android.content.Context
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local-only Coach preferences (L3, PRD_IA_LOCAL §6.2/RF-13).
 *
 * `enabled` is a user switch, not a consent: the model download is already
 * explicit and the text never leaves the device. Turning it off returns the
 * tier to OFF and the routing to the proxy/deterministic path. License
 * acceptance is stored per model id so a version bump asks again.
 */
@Singleton
class CoachLocalSettings @Inject constructor(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Installed model defaults to on; disabling is always one tap away. */
    fun isEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, true)

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun isLicenseAccepted(model: CoachModel): Boolean = prefs.getString(KEY_LICENSE_MODEL, null) == model.id &&
        prefs.getBoolean(KEY_LICENSE_ACCEPTED, false)

    fun acceptLicense(model: CoachModel) {
        prefs.edit()
            .putString(KEY_LICENSE_MODEL, model.id)
            .putBoolean(KEY_LICENSE_ACCEPTED, true)
            .apply()
    }

    fun reset() {
        prefs.edit().clear().apply()
    }

    companion object {
        const val PREFS_NAME = "meucoach_coach_local"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_LICENSE_MODEL = "licenseModel"
        private const val KEY_LICENSE_ACCEPTED = "licenseAccepted"
    }
}
