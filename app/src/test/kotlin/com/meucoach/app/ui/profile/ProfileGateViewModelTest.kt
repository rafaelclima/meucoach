package com.meucoach.app.ui.profile

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.firstrun.FirstRunMetricsStore
import com.meucoach.app.ui.tutorial.TutorialStore
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.repository.ProfileRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProfileGateViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    private lateinit var context: Context
    private lateinit var database: MeuCoachDatabase
    private lateinit var profileRepository: ProfileRepository
    private lateinit var tutorialStore: TutorialStore
    private lateinit var firstRunMetrics: FirstRunMetricsStore

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        context = ApplicationProvider.getApplicationContext()
        database = Room
            .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        profileRepository = ProfileRepository(database)
        val suffix = System.nanoTime()
        tutorialStore = TutorialStore(context, prefsName = "profile-gate-tutorial-$suffix")
        firstRunMetrics = FirstRunMetricsStore(context, prefsName = "profile-gate-metrics-$suffix")
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `gate starts unseen when the welcome was never seen`() {
        val state = awaitGate(viewModel()) { !it.welcomeSeen }

        assertThat(state.isLoading).isFalse()
        assertThat(state.profile).isNull()
        assertThat(state.welcomeSeen).isFalse()
    }

    @Test
    fun `gate starts seen when the welcome was already seen`() {
        tutorialStore.markWelcomeSeen()

        val state = awaitGate(viewModel()) { it.welcomeSeen }

        assertThat(state.profile).isNull()
        assertThat(state.welcomeSeen).isTrue()
    }

    @Test
    fun `marking the welcome seen persists, emits and records the metric`() {
        val viewModel = viewModel()
        awaitGate(viewModel) { !it.welcomeSeen }

        viewModel.markWelcomeSeen()
        val state = awaitGate(viewModel) { it.welcomeSeen }

        assertThat(state.welcomeSeen).isTrue()
        assertThat(tutorialStore.isWelcomeSeen()).isTrue()
        assertThat(firstRunMetrics.toJson().getString(FirstRunMetricsStore.KEY_WELCOME_SEEN_AT))
            .isNotBlank()
    }

    @Test
    fun `refreshing picks up a welcome seen outside the gate`() {
        val viewModel = viewModel()
        awaitGate(viewModel) { !it.welcomeSeen }

        tutorialStore.markWelcomeSeen()
        viewModel.refreshWelcome()
        val state = awaitGate(viewModel) { it.welcomeSeen }

        assertThat(state.welcomeSeen).isTrue()
    }

    @Test
    fun `reset followed by refresh returns the gate to the unseen welcome state`() {
        tutorialStore.markWelcomeSeen()
        val viewModel = viewModel()
        awaitGate(viewModel) { it.welcomeSeen }

        tutorialStore.reset()
        viewModel.refreshWelcome()
        val state = awaitGate(viewModel) { !it.welcomeSeen }

        // `profile == null && !welcomeSeen` is the Welcome branch in MeuCoachApp.
        assertThat(state.profile).isNull()
        assertThat(state.welcomeSeen).isFalse()
        assertThat(tutorialStore.isWelcomeSeen()).isFalse()
    }

    private fun viewModel(): ProfileGateViewModel = ProfileGateViewModel(
        repository = profileRepository,
        tutorialStore = tutorialStore,
        firstRunMetrics = firstRunMetrics,
    )

    private fun awaitGate(
        viewModel: ProfileGateViewModel,
        predicate: (ProfileGateUiState) -> Boolean,
    ): ProfileGateUiState = runBlocking {
        withTimeout(5_000) {
            viewModel.uiState.first { !it.isLoading && predicate(it) }
        }
    }
}
