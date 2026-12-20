package com.meucoach.core.data.start

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.meucoach.core.domain.prescription.StartToRunLadder
import com.meucoach.core.domain.prescription.StartToRunState
import com.meucoach.core.model.TrainingStage
import com.meucoach.core.model.TriageResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.LocalDate

private val Context.startToRunDataStore: DataStore<Preferences> by preferencesDataStore(
    name = StartToRunStore.PREFS_NAME,
)

/**
 * Phase A persistence for the Start opt-in, week, triage and graduation
 * (ADR 0087 §2.7). DataStore Preferences replaces a Room column until Phase B;
 * reset clears it and export is explicitly deferred to Phase B.
 *
 * The triage is informational: [TriageResult.POSITIVE] is stored with its date
 * and version but never blocks [start].
 */
class StartToRunStore(context: Context, private val dataStore: DataStore<Preferences> = context.startToRunDataStore) {

    val state: Flow<StartToRunState> = dataStore.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { preferences -> preferences.toState() }

    suspend fun start(today: LocalDate, triageResult: TriageResult = TriageResult.NOT_ANSWERED) {
        dataStore.edit { preferences ->
            preferences[KEY_STAGE] = TrainingStage.START_TO_RUN.name
            preferences[KEY_WEEK] = 1
            preferences[KEY_WEEK_STARTED_ON] = today.toString()
            preferences[KEY_GRADUATED] = false
            preferences.remove(KEY_GRADUATED_ON)
            if (triageResult != TriageResult.NOT_ANSWERED) {
                preferences[KEY_TRIAGE_RESULT] = triageResult.name
                preferences[KEY_TRIAGE_ANSWERED_ON] = today.toString()
                preferences[KEY_TRIAGE_VERSION] = TRIAGE_VERSION
            }
        }
    }

    /** Persists a triage answer without changing the stage or blocking the plan. */
    suspend fun setTriage(result: TriageResult, today: LocalDate) {
        require(result != TriageResult.NOT_ANSWERED) { "A triage answer cannot be NOT_ANSWERED" }
        dataStore.edit { preferences ->
            preferences[KEY_TRIAGE_RESULT] = result.name
            preferences[KEY_TRIAGE_ANSWERED_ON] = today.toString()
            preferences[KEY_TRIAGE_VERSION] = TRIAGE_VERSION
        }
    }

    suspend fun advanceWeek(week: Int, weekStartedOn: LocalDate) {
        require(week in 1..StartToRunLadder.WEEKS) { "Start week must be between 1 and 12" }
        dataStore.edit { preferences ->
            preferences[KEY_WEEK] = week
            preferences[KEY_WEEK_STARTED_ON] = weekStartedOn.toString()
        }
    }

    /**
     * Moves to the standard plan after 25 continuous minutes or 12 weeks and
     * records the graduation date that anchors the post-Start bridge
     * (ADR 0090/T-38).
     */
    suspend fun graduate(today: LocalDate) {
        dataStore.edit { preferences ->
            preferences[KEY_STAGE] = TrainingStage.STANDARD.name
            preferences[KEY_GRADUATED] = true
            preferences[KEY_GRADUATED_ON] = today.toString()
        }
    }

    /** Leaves the Start phase without claiming graduation (explicit opt-out). */
    suspend fun stopStart() {
        dataStore.edit { preferences ->
            preferences[KEY_STAGE] = TrainingStage.STANDARD.name
            preferences[KEY_GRADUATED] = false
            preferences.remove(KEY_GRADUATED_ON)
        }
    }

    suspend fun reset() {
        dataStore.edit { preferences -> preferences.clear() }
    }

    private fun Preferences.toState(): StartToRunState {
        val stage = this[KEY_STAGE]?.let { value ->
            runCatching { TrainingStage.valueOf(value) }.getOrNull()
        } ?: TrainingStage.STANDARD
        val week = (this[KEY_WEEK] ?: 1).coerceIn(1, StartToRunLadder.WEEKS)
        val weekStartedOn = this[KEY_WEEK_STARTED_ON]?.let { value ->
            runCatching { LocalDate.parse(value) }.getOrNull()
        }
        val triage = this[KEY_TRIAGE_RESULT]?.let { value ->
            runCatching { TriageResult.valueOf(value) }.getOrNull()
        } ?: TriageResult.NOT_ANSWERED
        val triageDate = this[KEY_TRIAGE_ANSWERED_ON]?.let { value ->
            runCatching { LocalDate.parse(value) }.getOrNull()
        }
        val hasTriage = triage != TriageResult.NOT_ANSWERED && triageDate != null
        return StartToRunState(
            stage = stage,
            week = week,
            weekStartedOn = weekStartedOn,
            triageResult = if (hasTriage) triage else TriageResult.NOT_ANSWERED,
            triageAnsweredOn = triageDate.takeIf { hasTriage },
            triageVersion = (this[KEY_TRIAGE_VERSION] ?: 0).takeIf { hasTriage } ?: 0,
            graduated = this[KEY_GRADUATED] ?: false,
            graduatedOn = this[KEY_GRADUATED_ON]?.let { value ->
                runCatching { LocalDate.parse(value) }.getOrNull()
            }?.takeIf { this[KEY_GRADUATED] == true },
        )
    }

    companion object {
        const val PREFS_NAME = "meucoach_start_to_run"
        const val TRIAGE_VERSION = 1
        private val KEY_STAGE = stringPreferencesKey("stage")
        private val KEY_WEEK = intPreferencesKey("week")
        private val KEY_WEEK_STARTED_ON = stringPreferencesKey("weekStartedOn")
        private val KEY_TRIAGE_RESULT = stringPreferencesKey("triageResult")
        private val KEY_TRIAGE_ANSWERED_ON = stringPreferencesKey("triageAnsweredOn")
        private val KEY_TRIAGE_VERSION = intPreferencesKey("triageVersion")
        private val KEY_GRADUATED = booleanPreferencesKey("graduated")
        private val KEY_GRADUATED_ON = stringPreferencesKey("graduatedOn")
    }
}
