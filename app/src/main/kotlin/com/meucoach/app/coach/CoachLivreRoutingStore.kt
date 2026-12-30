package com.meucoach.app.coach

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Runtime routing preference of the Coach Livre (ADR 0099 §2.3/DP-01/DP-16). */
enum class CoachLivreRoutingPreference(val wire: String) {
    /** Always answer on the device (default until the named post-CP-08 flip). */
    LOCAL("local"),

    /** Try the cloud first and fall back to the local engine before the first delta. */
    AUTO("auto"),
    ;

    companion object {
        fun fromWire(value: String?): CoachLivreRoutingPreference? = entries.firstOrNull { it.wire == value }
    }
}

/**
 * Named local store of the Coach Livre routing preference (CP-05a, ADR 0099
 * §4): runtime [CoachLivreRoutingPreference], independent of the build flag
 * `COACH_LOCAL_ROUTING`. Persists in a versioned SharedPreferences entry, not
 * Room and never health data; missing, unversioned, unknown or corrupt values
 * fall back to [CoachLivreRoutingPreference.LOCAL] (safe default until the
 * named flip after CP-08 + explicit acceptance).
 */
interface CoachLivreRoutingStore {
    val preference: StateFlow<CoachLivreRoutingPreference>

    fun current(): CoachLivreRoutingPreference

    fun set(preference: CoachLivreRoutingPreference)

    /** Drops the persisted preference and returns to the safe default (LOCAL). */
    fun reset()
}

/**
 * SharedPreferences implementation of [CoachLivreRoutingStore]. The preference
 * is read with its schema version; any mismatch or corrupt type falls back to
 * LOCAL instead of guessing AUTO. No payload or secret is logged.
 */
@Singleton
class SharedPreferencesCoachLivreRoutingStore @Inject constructor(@ApplicationContext context: Context) :
    CoachLivreRoutingStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val mutable = MutableStateFlow(readPreference())
    override val preference: StateFlow<CoachLivreRoutingPreference> = mutable.asStateFlow()

    override fun current(): CoachLivreRoutingPreference = readPreference()

    override fun set(preference: CoachLivreRoutingPreference) {
        prefs.edit()
            .putInt(KEY_VERSION, CURRENT_VERSION)
            .putString(KEY_PREFERENCE, preference.wire)
            .apply()
        mutable.value = preference
    }

    override fun reset() {
        prefs.edit().clear().apply()
        mutable.value = CoachLivreRoutingPreference.LOCAL
    }

    private fun readPreference(): CoachLivreRoutingPreference = runCatching {
        val version = prefs.getInt(KEY_VERSION, 0)
        if (version != CURRENT_VERSION) return@runCatching CoachLivreRoutingPreference.LOCAL
        CoachLivreRoutingPreference.fromWire(prefs.getString(KEY_PREFERENCE, null))
            ?: CoachLivreRoutingPreference.LOCAL
    }.getOrElse { CoachLivreRoutingPreference.LOCAL }

    companion object {
        const val PREFS_NAME = "meucoach_coach_livre_routing"
        const val CURRENT_VERSION = 1
        const val KEY_VERSION = "routingPreferenceVersion"
        const val KEY_PREFERENCE = "routingPreference"
    }
}
