package com.meucoach.core.data.start

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.meucoach.core.model.TrainingStage
import com.meucoach.core.model.TriageResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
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
class StartToRunStoreTest {
    private lateinit var directory: File
    private lateinit var scope: CoroutineScope
    private lateinit var store: StartToRunStore

    @Before
    fun setUp() {
        directory = Files.createTempDirectory("start-store").toFile()
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val dataStore = PreferenceDataStoreFactory.create(scope = scope) {
            File(directory, "start.preferences_pb")
        }
        store = StartToRunStore(ApplicationProvider.getApplicationContext(), dataStore)
    }

    @After
    fun tearDown() {
        scope.cancel()
        directory.deleteRecursively()
    }

    @Test
    fun `defaults to the standard stage`(): Unit = runBlocking {
        val state = store.state.first()

        assertThat(state.stage).isEqualTo(TrainingStage.STANDARD)
        assertThat(state.week).isEqualTo(1)
        assertThat(state.triageResult).isEqualTo(TriageResult.NOT_ANSWERED)
    }

    @Test
    fun `start persists the stage week and triage without a Room migration`(): Unit = runBlocking {
        val today = LocalDate.of(2026, 12, 14)
        store.start(today, TriageResult.CLEAR)

        val state = store.state.first()

        assertThat(state.stage).isEqualTo(TrainingStage.START_TO_RUN)
        assertThat(state.week).isEqualTo(1)
        assertThat(state.weekStartedOn).isEqualTo(today)
        assertThat(state.triageResult).isEqualTo(TriageResult.CLEAR)
        assertThat(state.triageAnsweredOn).isEqualTo(today)
        assertThat(state.triageVersion).isEqualTo(StartToRunStore.TRIAGE_VERSION)
    }

    @Test
    fun `positive triage is informative and never blocks the opt-in`(): Unit = runBlocking {
        val today = LocalDate.of(2026, 12, 14)
        store.start(today, TriageResult.POSITIVE)

        val state = store.state.first()

        assertThat(state.stage).isEqualTo(TrainingStage.START_TO_RUN)
        assertThat(state.triageResult).isEqualTo(TriageResult.POSITIVE)
    }

    @Test
    fun `advance graduation and reset are explicit`(): Unit = runBlocking {
        val today = LocalDate.of(2026, 12, 14)
        store.start(today, TriageResult.CLEAR)
        store.advanceWeek(3, today.plusWeeks(2))
        assertThat(store.state.first().week).isEqualTo(3)

        store.graduate()
        val graduated = store.state.first()
        assertThat(graduated.stage).isEqualTo(TrainingStage.STANDARD)
        assertThat(graduated.graduated).isTrue()

        store.reset()
        val reset = store.state.first()
        assertThat(reset.stage).isEqualTo(TrainingStage.STANDARD)
        assertThat(reset.graduated).isFalse()
        assertThat(reset.triageResult).isEqualTo(TriageResult.NOT_ANSWERED)
    }
}
