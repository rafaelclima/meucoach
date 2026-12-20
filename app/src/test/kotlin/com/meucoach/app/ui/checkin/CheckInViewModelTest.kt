package com.meucoach.app.ui.checkin

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.firstrun.FirstActionType
import com.meucoach.app.firstrun.FirstRunMetricsStore
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.app.time.FakeTimeProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.repository.CheckInRepository
import com.meucoach.core.model.DailyCheckIn
import com.meucoach.core.model.HeatLevel
import com.meucoach.core.model.WeatherHeat
import com.meucoach.core.model.WeatherSource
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
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CheckInViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var database: MeuCoachDatabase
    private lateinit var repository: CheckInRepository
    private lateinit var firstRunMetrics: FirstRunMetricsStore
    private lateinit var firstRunTips: FirstRunTipStore
    private var heatHint: HeatHint? = null
    private var heatHintCalls = 0
    private var heatHintFails = false

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room
                .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        repository = CheckInRepository(
            database,
            Clock.fixed(Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC),
        )
        firstRunMetrics = FirstRunMetricsStore(
            context = context,
            clock = Clock.fixed(Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC),
            prefsName = "checkin-metrics-${System.nanoTime()}",
        )
        firstRunTips = FirstRunTipStore(context, prefsName = "checkin-tips-${System.nanoTime()}")
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    private fun viewModel() = CheckInViewModel(
        repository,
        FakeTimeProvider(),
        firstRunMetrics,
        firstRunTips,
        object : HeatHintSource {
            override suspend fun current(): HeatHint? {
                heatHintCalls += 1
                if (heatHintFails) error("weather lookup failed")
                return heatHint
            }
        },
    )

    @Test
    fun `starts with unanswered questions when there is no recent check-in`(): Unit = runBlocking {
        val state = viewModel().uiState.first { !it.isLoading }

        assertThat(state.existing).isFalse()
        assertThat(state.form.sleepQuality).isNull()
        assertThat(state.form.fatigue).isNull()
        assertThat(state.form.soreness).isNull()
        assertThat(state.form.stress).isNull()
        assertThat(state.form.isComplete).isFalse()
    }

    @Test
    fun `pre-fills the last check-in within seven days`(): Unit = runBlocking {
        val today = LocalDate.now()
        repository.save(
            DailyCheckIn(today.minusDays(6), sleepQuality = 5, fatigue = 1, soreness = 2, stress = 2),
        )

        val state = viewModel().uiState.first { !it.isLoading }

        assertThat(state.existing).isFalse()
        assertThat(state.form.sleepQuality).isEqualTo(5)
        assertThat(state.form.fatigue).isEqualTo(1)
        assertThat(state.form.soreness).isEqualTo(2)
        assertThat(state.form.stress).isEqualTo(2)
        assertThat(state.form.isComplete).isTrue()
    }

    @Test
    fun `does not pre-fill a check-in older than seven days`(): Unit = runBlocking {
        val today = LocalDate.now()
        repository.save(
            DailyCheckIn(today.minusDays(8), sleepQuality = 5, fatigue = 1, soreness = 2, stress = 2),
        )

        val state = viewModel().uiState.first { !it.isLoading }

        assertThat(state.existing).isFalse()
        assertThat(state.form.sleepQuality).isNull()
        assertThat(state.form.isComplete).isFalse()
    }

    @Test
    fun `save is a no-op when the form is incomplete`(): Unit = runBlocking {
        val viewModel = viewModel()
        viewModel.uiState.first { !it.isLoading }
        viewModel.update { it.copy(fatigue = 2) }

        viewModel.save()

        assertThat(repository.get(LocalDate.now())).isNull()
        assertThat(viewModel.uiState.value.isSaved).isFalse()
        assertThat(firstRunMetrics.toJson().isNull(FirstRunMetricsStore.KEY_FIRST_ACTION_TYPE)).isTrue()
        assertThat(firstRunTips.isDue(FirstRunTipIds.CHECK_IN)).isFalse()
    }

    @Test
    fun `saving a complete check-in records the first action`(): Unit = runBlocking {
        val viewModel = viewModel()
        viewModel.uiState.first { !it.isLoading }
        viewModel.update { it.copy(sleepQuality = 3, fatigue = 2, soreness = 1, stress = 2) }

        viewModel.save()
        withTimeout(5_000) { viewModel.uiState.first { it.isSaved } }

        val json = firstRunMetrics.toJson()
        assertThat(json.getString(FirstRunMetricsStore.KEY_FIRST_ACTION_TYPE))
            .isEqualTo(FirstActionType.CHECK_IN.name)
        assertThat(json.getString(FirstRunMetricsStore.KEY_FIRST_ACTION_AT)).isNotBlank()
        assertThat(firstRunTips.isDue(FirstRunTipIds.CHECK_IN)).isTrue()
    }

    @Test
    fun `loads an existing check-in`(): Unit = runBlocking {
        val today = LocalDate.now()
        repository.save(
            DailyCheckIn(today, sleepQuality = 5, fatigue = 1, soreness = 2, stress = 2),
        )

        val state = viewModel().uiState.first { !it.isLoading }

        assertThat(state.existing).isTrue()
        assertThat(state.form.sleepQuality).isEqualTo(5)
        assertThat(state.form.fatigue).isEqualTo(1)
    }

    @Test
    fun `the seven day draft does not carry the pain report`(): Unit = runBlocking {
        val today = LocalDate.now()
        repository.save(
            DailyCheckIn(
                today.minusDays(2),
                sleepQuality = 5,
                fatigue = 1,
                soreness = 2,
                stress = 2,
                painLevel0to10 = 7,
                gaitAltered = true,
                painWorseNextDay = true,
            ),
        )

        val state = viewModel().uiState.first { !it.isLoading }

        assertThat(state.existing).isFalse()
        assertThat(state.form.sleepQuality).isEqualTo(5)
        assertThat(state.form.painLevel0to10).isNull()
        assertThat(state.form.gaitAltered).isNull()
        assertThat(state.form.painWorseNextDay).isNull()
        assertThat(state.form.isComplete).isTrue()
    }

    @Test
    fun `today's own check-in reloads its pain report`(): Unit = runBlocking {
        val today = LocalDate.now()
        repository.save(
            DailyCheckIn(
                today,
                sleepQuality = 5,
                fatigue = 1,
                soreness = 2,
                stress = 2,
                painLevel0to10 = 4,
                gaitAltered = false,
                painWorseNextDay = true,
            ),
        )

        val state = viewModel().uiState.first { !it.isLoading }

        assertThat(state.existing).isTrue()
        assertThat(state.form.painLevel0to10).isEqualTo(4)
        assertThat(state.form.gaitAltered).isFalse()
        assertThat(state.form.painWorseNextDay).isTrue()
    }

    @Test
    fun `saving without the optional pain report persists nulls`(): Unit = runBlocking {
        val viewModel = viewModel()
        viewModel.uiState.first { !it.isLoading }
        viewModel.update { it.copy(sleepQuality = 3, fatigue = 2, soreness = 1, stress = 2) }

        viewModel.save()
        withTimeout(5_000) { viewModel.uiState.first { it.isSaved } }

        val saved = repository.get(LocalDate.now())
        assertThat(saved?.painLevel0to10).isNull()
        assertThat(saved?.gaitAltered).isNull()
        assertThat(saved?.painWorseNextDay).isNull()
    }

    @Test
    fun `saving with the pain report persists its values`(): Unit = runBlocking {
        val viewModel = viewModel()
        viewModel.uiState.first { !it.isLoading }
        viewModel.update {
            it.copy(
                sleepQuality = 3,
                fatigue = 2,
                soreness = 1,
                stress = 2,
                painLevel0to10 = 6,
                gaitAltered = true,
                painWorseNextDay = false,
            )
        }

        viewModel.save()
        withTimeout(5_000) { viewModel.uiState.first { it.isSaved } }

        val saved = repository.get(LocalDate.now())
        assertThat(saved?.painLevel0to10).isEqualTo(6)
        assertThat(saved?.gaitAltered).isTrue()
        assertThat(saved?.painWorseNextDay).isFalse()
    }

    @Test
    fun `loads the recent check-in history`(): Unit = runBlocking {
        val today = LocalDate.now()
        repository.save(DailyCheckIn(today.minusDays(1), sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2))
        repository.save(DailyCheckIn(today.minusDays(2), sleepQuality = 3, fatigue = 3, soreness = 2, stress = 3))
        repository.save(DailyCheckIn(today, sleepQuality = 5, fatigue = 1, soreness = 1, stress = 1))

        val state = viewModel().uiState.first { it.history.size == 3 }

        assertThat(state.history.map { it.date })
            .containsExactly(today, today.minusDays(1), today.minusDays(2))
        assertThat(state.history.first().hooperSum).isEqualTo(4)
    }

    @Test
    fun `history refreshes after saving`(): Unit = runBlocking {
        val viewModel = viewModel()
        viewModel.uiState.first { !it.isLoading }
        viewModel.update { it.copy(sleepQuality = 4, fatigue = 5, soreness = 2, stress = 3) }

        viewModel.save()
        val state = withTimeout(5_000) {
            viewModel.uiState.first { it.isSaved && it.history.any { entry -> entry.date == LocalDate.now() } }
        }

        assertThat(state.history.first().fatigue).isEqualTo(5)
    }

    @Test
    fun `saves the check-in`(): Unit = runBlocking {
        val viewModel = viewModel()
        viewModel.uiState.first { !it.isLoading }
        viewModel.update {
            it.copy(sleepQuality = 3, fatigue = 4, soreness = 2, stress = 3, illnessOrInjury = true)
        }

        viewModel.save()
        withTimeout(5_000) { viewModel.uiState.first { it.isSaved } }

        val saved = repository.get(LocalDate.now())
        assertThat(saved?.fatigue).isEqualTo(4)
        assertThat(saved?.illnessOrInjury).isTrue()
        assertThat(viewModel.uiState.value.existing).isTrue()
    }

    @Test
    fun `pre-fills heat from a hot forecast without a saved check-in`(): Unit = runBlocking {
        heatHint = HeatHint(WeatherHeat.HOT, "18h", WeatherSource.OPEN_METEO)

        val state = viewModel().uiState.first { !it.isLoading }

        assertThat(state.existing).isFalse()
        assertThat(state.form.heatLevel).isEqualTo(HeatLevel.HOT)
        assertThat(state.heatPrefill?.targetHourLabel).isEqualTo("18h")
        assertThat(state.heatPrefill?.caption)
            .isEqualTo("Calor pré-preenchido pela previsão de 18h (Open-Meteo). Ajuste se necessário.")
    }

    @Test
    fun `keeps the saved check-in heat instead of the forecast`(): Unit = runBlocking {
        repository.save(
            DailyCheckIn(LocalDate.now(), sleepQuality = 5, fatigue = 1, soreness = 2, stress = 2),
        )
        heatHint = HeatHint(WeatherHeat.HOT, "18h", WeatherSource.OPEN_METEO)

        val state = viewModel().uiState.first { !it.isLoading }

        assertThat(state.existing).isTrue()
        assertThat(state.form.heatLevel).isEqualTo(HeatLevel.NONE)
        assertThat(state.heatPrefill).isNull()
        assertThat(heatHintCalls).isZero()
    }

    @Test
    fun `a manual heat override wins and the hint is not applied again`(): Unit = runBlocking {
        heatHint = HeatHint(WeatherHeat.HOT, "18h", WeatherSource.OPEN_METEO)
        val viewModel = viewModel()
        viewModel.uiState.first { !it.isLoading }

        viewModel.update { it.copy(heatLevel = HeatLevel.NONE) }
        // Recomposition/other field edits must not bring the forecast back.
        viewModel.update { it.copy(sleepQuality = 4) }

        val state = viewModel.uiState.first { it.form.sleepQuality == 4 }
        assertThat(state.form.heatLevel).isEqualTo(HeatLevel.NONE)
        assertThat(state.heatPrefill).isNull()
        assertThat(heatHintCalls).isEqualTo(1)
    }

    @Test
    fun `does not pre-fill heat when the forecast is not hot`(): Unit = runBlocking {
        heatHint = HeatHint(WeatherHeat.NONE, "18h", WeatherSource.OPEN_METEO)

        val state = viewModel().uiState.first { !it.isLoading }

        assertThat(state.form.heatLevel).isEqualTo(HeatLevel.NONE)
        assertThat(state.heatPrefill).isNull()
    }

    @Test
    fun `does not pre-fill heat when the forecast is unknown`(): Unit = runBlocking {
        heatHint = HeatHint(WeatherHeat.UNKNOWN, "18h", WeatherSource.OPEN_METEO)

        val state = viewModel().uiState.first { !it.isLoading }

        assertThat(state.form.heatLevel).isEqualTo(HeatLevel.NONE)
        assertThat(state.heatPrefill).isNull()
    }

    @Test
    fun `keeps the normal check-in when the forecast is unavailable`(): Unit = runBlocking {
        heatHint = null

        val state = viewModel().uiState.first { !it.isLoading }

        assertThat(state.form.heatLevel).isEqualTo(HeatLevel.NONE)
        assertThat(state.form.isComplete).isFalse()
        assertThat(state.heatPrefill).isNull()
    }

    @Test
    fun `keeps the normal check-in when the forecast lookup fails`(): Unit = runBlocking {
        heatHintFails = true

        val state = viewModel().uiState.first { !it.isLoading }

        assertThat(state.form.heatLevel).isEqualTo(HeatLevel.NONE)
        assertThat(state.form.isComplete).isFalse()
        assertThat(state.heatPrefill).isNull()
    }

    @Test
    fun `saving the prefilled heat records it as the athlete confirmation`(): Unit = runBlocking {
        heatHint = HeatHint(WeatherHeat.HOT, "18h", WeatherSource.OPEN_METEO)
        val viewModel = viewModel()
        viewModel.uiState.first { !it.isLoading }

        viewModel.update { it.copy(sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2) }
        viewModel.save()
        withTimeout(5_000) { viewModel.uiState.first { it.isSaved } }

        assertThat(repository.get(LocalDate.now())?.heatLevel).isEqualTo(HeatLevel.HOT)
        assertThat(viewModel.uiState.value.heatPrefill).isNull()
    }
}
