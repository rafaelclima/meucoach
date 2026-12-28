package com.meucoach.app.story

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * WorkManager does not persist `outputData` for a `FAILED` work, so neither the
 * failure message nor the logical cancellation (stale photo/recipe) of a foto
 * viva export would survive between the worker and the screen. This tiny store
 * bridges that gap until the next export replaces it (ADR 0108).
 */
@Singleton
class PhotoFilmExportFailureStore @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    fun saveFailure(activityId: String, message: String) {
        prefs.edit {
            putString(failureKey(activityId), message)
            remove(staleKey(activityId))
        }
    }

    /** Stale is not a failure: the video was discarded, so no error notification is posted. */
    fun saveStale(activityId: String) {
        prefs.edit {
            remove(failureKey(activityId))
            putBoolean(staleKey(activityId), true)
        }
    }

    fun messageFor(activityId: String): String? = prefs.getString(failureKey(activityId), null)

    fun isStale(activityId: String): Boolean = prefs.getBoolean(staleKey(activityId), false)

    fun clear(activityId: String) {
        prefs.edit {
            remove(failureKey(activityId))
            remove(staleKey(activityId))
        }
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val PREFERENCES = "meucoach_photo_film_export"

        fun failureKey(activityId: String): String = "failure:$activityId"

        fun staleKey(activityId: String): String = "stale:$activityId"
    }
}
