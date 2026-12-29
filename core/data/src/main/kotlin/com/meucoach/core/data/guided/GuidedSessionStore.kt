package com.meucoach.core.data.guided

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.meucoach.core.domain.prescription.WorkoutStep
import com.meucoach.core.model.ActivityModality
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.time.LocalDate

private val Context.guidedSessionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = DataStoreGuidedSessionStore.PREFS_NAME,
)

/** Whether the guided session is counting time or frozen in a pause (ADR 0100). */
enum class GuidedPhase {
    RUNNING,
    PAUSED,
}

/**
 * One pause interval of an in-progress guided session. [endedAtEpochMs] is
 * `null` while the pause is open (the session is [GuidedPhase.PAUSED]).
 */
data class GuidedPauseInterval(val startedAtEpochMs: Long, val endedAtEpochMs: Long?) {
    init {
        require(endedAtEpochMs == null || endedAtEpochMs >= startedAtEpochMs) {
            "A pause cannot end before it starts"
        }
    }
}

/**
 * The single guided session in progress (ADR 0100 §2.1), persisted locally.
 *
 * The current step is deliberately not stored: it is derived from the net
 * elapsed time minus pauses against [steps], so a restored session always
 * lands on the step its real elapsed time dictates. [steps] and
 * [totalDurationMin] travel with the state so a session restored after
 * process death keeps guiding without re-reading the plan.
 */
data class GuidedSessionState(
    val plannedSessionId: String,
    val date: LocalDate,
    val startedAtEpochMs: Long,
    val pauses: List<GuidedPauseInterval>,
    val phase: GuidedPhase,
    val modality: ActivityModality,
    val updatedAtEpochMs: Long,
    val steps: List<WorkoutStep>,
    val totalDurationMin: Int,
    /** Haptic cues on step turns and finish (ADR 0100 §2.3); off by default. */
    val cuesEnabled: Boolean = false,
) {
    init {
        require(plannedSessionId.isNotBlank()) { "Planned session id must not be blank" }
        require(totalDurationMin > 0) { "Total duration must be positive" }
        require(steps.all { it.durationSec > 0 }) { "Step durations must be positive" }
    }
}

/**
 * Persistence of the guided session in progress (ADR 0100 §2.1).
 *
 * Deliberate deviation from the ADR's proposed Room table: a single session
 * is in progress at a time and the v35 migration is owned by another slice,
 * so the state lives in DataStore Preferences now — the same home as
 * `StartToRunStore`. Only one session exists, so [save] overwrites and
 * [clear] removes it entirely; a corrupt payload loads as `null` (no
 * session) instead of crashing the player on restore.
 */
interface GuidedSessionStore {
    suspend fun load(): GuidedSessionState?

    suspend fun save(state: GuidedSessionState)

    suspend fun clear()
}

/** DataStore Preferences backing of [GuidedSessionStore]; one JSON payload. */
class DataStoreGuidedSessionStore(
    context: Context,
    private val dataStore: DataStore<Preferences> = context.guidedSessionDataStore,
) : GuidedSessionStore {

    override suspend fun load(): GuidedSessionState? {
        val preferences = dataStore.data
            .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
            .first()
        val raw = preferences[KEY_STATE] ?: return null
        return runCatching { decode(raw) }.getOrNull()
    }

    override suspend fun save(state: GuidedSessionState) {
        dataStore.edit { preferences -> preferences[KEY_STATE] = encode(state) }
    }

    override suspend fun clear() {
        dataStore.edit { preferences -> preferences.remove(KEY_STATE) }
    }

    private fun encode(state: GuidedSessionState): String {
        val pauses = JSONArray()
        state.pauses.forEach { pause ->
            val item = JSONObject()
                .put(FIELD_PAUSE_START, pause.startedAtEpochMs)
            if (pause.endedAtEpochMs != null) {
                item.put(FIELD_PAUSE_END, pause.endedAtEpochMs)
            }
            pauses.put(item)
        }
        val steps = JSONArray()
        state.steps.forEach { step ->
            steps.put(
                JSONObject()
                    .put(FIELD_STEP_LABEL, step.label)
                    .put(FIELD_STEP_DURATION_SEC, step.durationSec)
                    .put(FIELD_STEP_ESTIMATED, step.estimated),
            )
        }
        return JSONObject()
            .put(FIELD_VERSION, FORMAT_VERSION)
            .put(FIELD_PLANNED_SESSION_ID, state.plannedSessionId)
            .put(FIELD_DATE, state.date.toString())
            .put(FIELD_STARTED_AT_EPOCH_MS, state.startedAtEpochMs)
            .put(FIELD_PAUSES, pauses)
            .put(FIELD_PHASE, state.phase.name)
            .put(FIELD_MODALITY, state.modality.name)
            .put(FIELD_UPDATED_AT_EPOCH_MS, state.updatedAtEpochMs)
            .put(FIELD_STEPS, steps)
            .put(FIELD_TOTAL_DURATION_MIN, state.totalDurationMin)
            .put(FIELD_CUES_ENABLED, state.cuesEnabled)
            .toString()
    }

    private fun decode(raw: String): GuidedSessionState {
        val json = JSONObject(raw)
        require(json.optInt(FIELD_VERSION, FORMAT_VERSION) == FORMAT_VERSION) { "Unsupported guided format" }
        val pausesJson = json.getJSONArray(FIELD_PAUSES)
        val pauses = (0 until pausesJson.length()).map { index ->
            val item = pausesJson.getJSONObject(index)
            GuidedPauseInterval(
                startedAtEpochMs = item.getLong(FIELD_PAUSE_START),
                endedAtEpochMs = if (item.has(FIELD_PAUSE_END)) item.getLong(FIELD_PAUSE_END) else null,
            )
        }
        val stepsJson = json.getJSONArray(FIELD_STEPS)
        val steps = (0 until stepsJson.length()).map { index ->
            val item = stepsJson.getJSONObject(index)
            WorkoutStep(
                label = item.getString(FIELD_STEP_LABEL),
                durationSec = item.getInt(FIELD_STEP_DURATION_SEC),
                // Payloads saved before ADR 0113 have no field: default false.
                estimated = item.optBoolean(FIELD_STEP_ESTIMATED, false),
            )
        }
        return GuidedSessionState(
            plannedSessionId = json.getString(FIELD_PLANNED_SESSION_ID),
            date = LocalDate.parse(json.getString(FIELD_DATE)),
            startedAtEpochMs = json.getLong(FIELD_STARTED_AT_EPOCH_MS),
            pauses = pauses,
            phase = GuidedPhase.valueOf(json.getString(FIELD_PHASE)),
            modality = ActivityModality.valueOf(json.getString(FIELD_MODALITY)),
            updatedAtEpochMs = json.getLong(FIELD_UPDATED_AT_EPOCH_MS),
            steps = steps,
            totalDurationMin = json.getInt(FIELD_TOTAL_DURATION_MIN),
            // Payloads saved before the cues slice have no field: optBoolean defaults to off.
            cuesEnabled = json.optBoolean(FIELD_CUES_ENABLED, false),
        )
    }

    companion object {
        const val PREFS_NAME = "meucoach_guided_session"

        /** Preference key holding the JSON payload; exposed for corruption tests. */
        const val STATE_KEY_NAME = "guidedSessionState"

        private const val FORMAT_VERSION = 1
        private const val FIELD_VERSION = "v"
        private const val FIELD_PLANNED_SESSION_ID = "plannedSessionId"
        private const val FIELD_DATE = "date"
        private const val FIELD_STARTED_AT_EPOCH_MS = "startedAtEpochMs"
        private const val FIELD_PAUSES = "pauses"
        private const val FIELD_PAUSE_START = "s"
        private const val FIELD_PAUSE_END = "e"
        private const val FIELD_PHASE = "phase"
        private const val FIELD_MODALITY = "modality"
        private const val FIELD_UPDATED_AT_EPOCH_MS = "updatedAtEpochMs"
        private const val FIELD_STEPS = "steps"
        private const val FIELD_STEP_LABEL = "label"
        private const val FIELD_STEP_DURATION_SEC = "durationSec"
        private const val FIELD_STEP_ESTIMATED = "estimated"
        private const val FIELD_TOTAL_DURATION_MIN = "totalDurationMin"
        private const val FIELD_CUES_ENABLED = "cuesEnabled"

        private val KEY_STATE = stringPreferencesKey(STATE_KEY_NAME)
    }
}
