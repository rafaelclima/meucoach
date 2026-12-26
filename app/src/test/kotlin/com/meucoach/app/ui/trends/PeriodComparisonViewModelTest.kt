package com.meucoach.app.ui.trends

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.time.FakeTimeProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sex
import com.meucoach.core.model.Sport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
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
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PeriodComparisonViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val zone = ZoneId.of("America/Sao_Paulo")
    private lateinit var database: MeuCoachDatabase
    private lateinit var profiles: ProfileRepository
    private lateinit var activities: ActivityRepository
    private lateinit var time: FakeTimeProvider

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val clock = Clock.fixed(Instant.parse("2026-05-25T15:00:00Z"), ZoneOffset.UTC)
        profiles = ProfileRepository(database, clock)
        activities = ActivityRepository(database = database, clock = clock, zoneId = zone)
        time = FakeTimeProvider(Instant.parse("2026-05-25T15:00:00Z"), zone)
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `compares the first running month with the current month by default`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        save("feb", Instant.parse("2026-02-03T10:00:00Z"), distanceM = 5_000.0, durationSec = 1_800)
        save("may", Instant.parse("2026-05-03T10:00:00Z"), distanceM = 8_000.0, durationSec = 2_700)

        val state = viewModel().uiState.first { !it.isLoading }

        assertThat(state.profile).isNotNull
        assertThat(state.periodA).isEqualTo(YearMonth.of(2026, 2))
        assertThat(state.periodB).isEqualTo(YearMonth.of(2026, 5))
        assertThat(state.preset).isEqualTo(PeriodComparisonPreset.SINCE_START)
        assertThat(state.availableMonths).containsExactly(
            YearMonth.of(2026, 5),
            YearMonth.of(2026, 4),
            YearMonth.of(2026, 3),
            YearMonth.of(2026, 2),
        )
        assertThat(state.comparison?.distanceKm?.a).isEqualTo(5.0)
        assertThat(state.comparison?.distanceKm?.b).isEqualTo(8.0)
        assertThat(state.comparison?.distanceKm?.absolute).isEqualTo(3.0)
        assertThat(state.trajectory.map { YearMonth.from(it.period.start) }).containsExactly(
            YearMonth.of(2026, 2),
            YearMonth.of(2026, 3),
            YearMonth.of(2026, 4),
            YearMonth.of(2026, 5),
        )
        assertThat(state.trajectory.first().volume.distanceKm).isEqualTo(5.0)
        assertThat(state.trajectory[1].volume.distanceKm).isNull()
        assertThat(state.trajectory.last().isPartial).isTrue()
        assertThat(state.runsByMonth).containsEntry(YearMonth.of(2026, 2), 1)
            .containsEntry(YearMonth.of(2026, 4), 0)
        assertThat(state.outsideTrajectoryMonth).isNull()
    }

    @Test
    fun `chart window spans twenty four months and reports an older selected month outside it`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        save("old", Instant.parse("2024-02-03T10:00:00Z"))
        save("new", Instant.parse("2026-05-03T10:00:00Z"))
        val viewModel = viewModel()

        val state = viewModel.uiState.first { !it.isLoading && it.trajectory.isNotEmpty() }

        assertThat(state.trajectory).hasSize(24)
        assertThat(YearMonth.from(state.trajectory.first().period.start)).isEqualTo(YearMonth.of(2024, 6))
        assertThat(state.periodA).isEqualTo(YearMonth.of(2024, 2))
        assertThat(state.outsideTrajectoryMonth).isEqualTo(YearMonth.of(2024, 2))
    }

    @Test
    fun `returns honest empty states without a profile or running activities`(): Unit = runBlocking {
        val withoutProfile = viewModel().uiState.first { !it.isLoading }
        assertThat(withoutProfile.profile).isNull()
        assertThat(withoutProfile.availableMonths).isEmpty()
        assertThat(withoutProfile.comparison).isNull()

        profiles.saveProfile(profile())
        save("walk", Instant.parse("2026-02-03T10:00:00Z"), sport = Sport.WALKING)
        val withoutRuns = viewModel().uiState.first { !it.isLoading && it.profile != null }
        assertThat(withoutRuns.availableMonths).isEmpty()
        assertThat(withoutRuns.comparison).isNull()
        assertThat(withoutRuns.trajectory).isEmpty()
    }

    @Test
    fun `selects presets over the available calendar months`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        save("feb", Instant.parse("2026-02-03T10:00:00Z"))
        save("may", Instant.parse("2026-05-03T10:00:00Z"))
        val viewModel = viewModel()
        viewModel.uiState.first { !it.isLoading }

        viewModel.selectPreset(PeriodComparisonPreset.MONTH_TO_MONTH)
        val monthToMonth = viewModel.uiState.first {
            it.preset == PeriodComparisonPreset.MONTH_TO_MONTH
        }
        assertThat(monthToMonth.periodA).isEqualTo(YearMonth.of(2026, 4))
        assertThat(monthToMonth.periodB).isEqualTo(YearMonth.of(2026, 5))
        assertThat(monthToMonth.comparison?.a?.volume?.runs).isZero()

        viewModel.selectPreset(PeriodComparisonPreset.SINCE_START)
        val sinceStart = viewModel.uiState.first {
            it.preset == PeriodComparisonPreset.SINCE_START
        }
        assertThat(sinceStart.periodA).isEqualTo(YearMonth.of(2026, 2))
        assertThat(sinceStart.periodB).isEqualTo(YearMonth.of(2026, 5))
    }

    @Test
    fun `selects a month in chronological order and ignores the other slot and outside months`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        save("feb", Instant.parse("2026-02-03T10:00:00Z"))
        save("mar", Instant.parse("2026-03-03T10:00:00Z"))
        save("may", Instant.parse("2026-05-03T10:00:00Z"))
        val viewModel = viewModel()
        viewModel.uiState.first { !it.isLoading }

        viewModel.selectPeriodA(YearMonth.of(2026, 3))
        val custom = viewModel.uiState.first { it.periodA == YearMonth.of(2026, 3) }
        assertThat(custom.periodB).isEqualTo(YearMonth.of(2026, 5))
        assertThat(custom.preset).isNull()

        // The month already in B is disabled for A: picking it changes nothing.
        viewModel.selectPeriodA(YearMonth.of(2026, 5))
        val unchangedAfterOtherSlot = viewModel.uiState.first { it.periodB == YearMonth.of(2026, 5) }
        assertThat(unchangedAfterOtherSlot.periodA).isEqualTo(YearMonth.of(2026, 3))

        // Choosing April for B makes March move to B and April becomes the newer side only
        // when it is not compared with May; with B currently May, April becomes the base.
        viewModel.selectPeriodB(YearMonth.of(2026, 4))
        val gapMonth = viewModel.uiState.first { it.periodB == YearMonth.of(2026, 4) }
        assertThat(gapMonth.periodA).isEqualTo(YearMonth.of(2026, 3))
        assertThat(gapMonth.comparison?.b?.volume?.runs).isZero()

        viewModel.selectPeriodA(YearMonth.of(2025, 1))
        val unchanged = viewModel.uiState.first { it.periodB == YearMonth.of(2026, 4) }
        assertThat(unchanged.periodA).isEqualTo(YearMonth.of(2026, 3))

        // Choosing a newer month for A reassigns it to B, keeping A as the older base.
        viewModel.selectPeriodA(YearMonth.of(2026, 5))
        val reordered = viewModel.uiState.first { it.periodB == YearMonth.of(2026, 5) }
        assertThat(reordered.periodA).isEqualTo(YearMonth.of(2026, 4))
    }

    @Test
    fun `reacts to a new import and clamps a single available month to A and B`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val viewModel = viewModel()
        val initial = viewModel.uiState.first { !it.isLoading && it.profile != null }
        assertThat(initial.comparison).isNull()

        save("may-1", Instant.parse("2026-05-03T10:00:00Z"))
        val single = viewModel.uiState.first { it.comparison != null }
        assertThat(single.periodA).isEqualTo(YearMonth.of(2026, 5))
        assertThat(single.periodB).isEqualTo(YearMonth.of(2026, 5))
        assertThat(single.preset).isEqualTo(PeriodComparisonPreset.SINCE_START)
        assertThat(single.trajectory).hasSize(1)
        assertThat(single.comparison?.a?.volume?.runs).isEqualTo(1)

        save("may-2", Instant.parse("2026-05-10T10:00:00Z"))
        val updated = viewModel.uiState.first { it.comparison?.a?.volume?.runs == 2 }
        assertThat(updated.comparison?.b?.volume?.runs).isEqualTo(2)
        assertThat(updated.comparison?.b?.volume?.activeDays).isEqualTo(2)
    }

    private fun viewModel() = PeriodComparisonViewModel(profiles, activities, time)

    private fun save(
        sha: String,
        start: Instant,
        distanceM: Double = 5_000.0,
        durationSec: Int = 1_800,
        sport: Sport = Sport.RUNNING,
    ) = runBlocking {
        val modality = if (sport == Sport.TREADMILL) ActivityModality.TREADMILL else ActivityModality.OUTDOOR
        activities.saveImportedActivity(
            ImportedActivity(
                source = ActivitySource.FIT,
                sport = sport,
                startTime = start,
                durationSec = durationSec,
                distanceM = distanceM,
                averageHeartRate = 150,
                averagePace = Pace.fromSecondsPerKm(360),
                modality = modality,
                modalitySource = ModalitySource.PARSER,
            ),
            sha,
        )
    }

    private fun profile() = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        timezone = "America/Sao_Paulo",
    )
}
