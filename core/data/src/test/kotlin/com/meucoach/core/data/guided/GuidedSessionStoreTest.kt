package com.meucoach.core.data.guided

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import com.meucoach.core.domain.prescription.WorkoutStep
import com.meucoach.core.model.ActivityModality
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GuidedSessionStoreTest {
    private lateinit var directory: File
    private lateinit var scope: CoroutineScope
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var store: GuidedSessionStore

    @Before
    fun setUp() {
        directory = Files.createTempDirectory("guided-store").toFile()
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        dataStore = PreferenceDataStoreFactory.create(scope = scope) {
            File(directory, "guided.preferences_pb")
        }
        store = DataStoreGuidedSessionStore(ApplicationProvider.getApplicationContext(), dataStore)
    }

    @After
    fun tearDown() {
        scope.cancel()
        directory.deleteRecursively()
    }

    @Test
    fun `loads null when no session was saved`(): Unit = runBlocking {
        assertThat(store.load()).isNull()
    }

    @Test
    fun `round-trips a running session with steps and an open pause`(): Unit = runBlocking {
        val state = sampleState(
            phase = GuidedPhase.PAUSED,
            pauses = listOf(
                GuidedPauseInterval(startedAtEpochMs = 1_700_000_100_000, endedAtEpochMs = 1_700_000_160_000),
                GuidedPauseInterval(startedAtEpochMs = 1_700_000_300_000, endedAtEpochMs = null),
            ),
        )
        store.save(state)

        assertThat(store.load()).isEqualTo(state)
    }

    @Test
    fun `round-trips a running session without pauses`(): Unit = runBlocking {
        val state = sampleState(phase = GuidedPhase.RUNNING, pauses = emptyList())
        store.save(state)

        assertThat(store.load()).isEqualTo(state)
    }

    @Test
    fun `round-trips the estimated flag of a distance step`(): Unit = runBlocking {
        val state = sampleState(phase = GuidedPhase.RUNNING, pauses = emptyList()).copy(
            steps = listOf(
                WorkoutStep(
                    label = "Faça 5 × 1 km (tempo estimado).",
                    durationSec = 1_800,
                    estimated = true,
                ),
            ),
        )
        store.save(state)

        val loaded = store.load()
        assertThat(loaded).isEqualTo(state)
        assertThat(loaded?.steps?.single()?.estimated).isTrue()
    }

    @Test
    fun `save overwrites the single in-progress session`(): Unit = runBlocking {
        store.save(sampleState(phase = GuidedPhase.RUNNING, pauses = emptyList()))
        val replacement = sampleState(
            phase = GuidedPhase.PAUSED,
            pauses = listOf(GuidedPauseInterval(startedAtEpochMs = 1_700_000_100_000, endedAtEpochMs = null)),
            plannedSessionId = "2026-11-02-2026-11-04",
        )
        store.save(replacement)

        assertThat(store.load()).isEqualTo(replacement)
    }

    @Test
    fun `clear removes the session and a new save works again`(): Unit = runBlocking {
        store.save(sampleState(phase = GuidedPhase.RUNNING, pauses = emptyList()))
        store.clear()

        assertThat(store.load()).isNull()

        val restarted = sampleState(phase = GuidedPhase.RUNNING, pauses = emptyList())
        store.save(restarted)
        assertThat(store.load()).isEqualTo(restarted)
    }

    @Test
    fun `an old payload without cuesEnabled loads with cues off`(): Unit = runBlocking {
        dataStore.edit { preferences ->
            preferences[stringPreferencesKey(DataStoreGuidedSessionStore.STATE_KEY_NAME)] = OLD_PAYLOAD
        }

        val loaded = store.load()
        assertThat(loaded).isNotNull()
        assertThat(loaded?.cuesEnabled).isFalse()
        assertThat(loaded?.steps).hasSize(2)
    }

    @Test
    fun `round-trips the cues preference`(): Unit = runBlocking {
        val state = sampleState(phase = GuidedPhase.RUNNING, pauses = emptyList(), cuesEnabled = true)
        store.save(state)

        assertThat(store.load()).isEqualTo(state)
        assertThat(store.load()?.cuesEnabled).isTrue()
    }

    @Test
    fun `a corrupt payload loads as no session instead of crashing`(): Unit = runBlocking {
        dataStore.edit { preferences ->
            preferences[stringPreferencesKey(DataStoreGuidedSessionStore.STATE_KEY_NAME)] = "{not json"
        }

        assertThat(store.load()).isNull()
    }

    private fun sampleState(
        phase: GuidedPhase,
        pauses: List<GuidedPauseInterval>,
        plannedSessionId: String = "2026-11-02-2026-11-02",
        cuesEnabled: Boolean = false,
    ) = GuidedSessionState(
        plannedSessionId = plannedSessionId,
        date = LocalDate.of(2026, 11, 2),
        startedAtEpochMs = 1_700_000_000_000,
        pauses = pauses,
        phase = phase,
        modality = ActivityModality.TREADMILL,
        updatedAtEpochMs = 1_700_000_300_000,
        steps = listOf(
            WorkoutStep(label = "Aqueça 5 min em ritmo leve.", durationSec = 300),
            WorkoutStep(label = "Corra 10 min em ritmo leve.", durationSec = 600),
        ),
        totalDurationMin = 20,
        cuesEnabled = cuesEnabled,
    )

    private companion object {
        /** Payload as saved before the cues slice: no `cuesEnabled` field at all. */
        const val OLD_PAYLOAD = """{"v":1,"plannedSessionId":"2026-11-02-2026-11-02","date":"2026-11-02",""" +
            """"startedAtEpochMs":1700000000000,"pauses":[],"phase":"RUNNING","modality":"TREADMILL",""" +
            """"updatedAtEpochMs":1700000300000,"steps":[{"label":"Aqueça 5 min em ritmo leve.","durationSec":300},""" +
            """{"label":"Corra 10 min em ritmo leve.","durationSec":600}],"totalDurationMin":20}"""
    }
}
