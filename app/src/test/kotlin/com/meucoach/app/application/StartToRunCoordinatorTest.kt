package com.meucoach.app.application

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.repository.CheckInRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.data.start.StartToRunStore
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DailyCheckIn
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.TrainingStage
import com.meucoach.core.model.TriageResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StartToRunCoordinatorTest {
    private lateinit var database: MeuCoachDatabase
    private lateinit var store: StartToRunStore
    private lateinit var plans: TrainingPlanRepository
    private lateinit var checkIns: CheckInRepository
    private lateinit var coordinator: StartToRunCoordinator

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        store = StartToRunStore(context)
        runBlocking { store.reset() }
        database = Room.inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        plans = TrainingPlanRepository(database)
        checkIns = CheckInRepository(database)
        coordinator = StartToRunCoordinator(store, plans, checkIns)
    }

    @After
    fun tearDown() {
        runBlocking { store.reset() }
        database.close()
    }

    @Test
    fun `week twelve graduation records graduatedOn on the refresh date`(): Unit = runBlocking {
        // Week 12 with 2/3 adherence graduates (StartToRunProgress.evaluate).
        val week12Start = LocalDate.of(2026, 11, 23)
        store.start(week12Start.minusWeeks(11), TriageResult.CLEAR)
        store.advanceWeek(12, week12Start)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = week12Start,
                sessions = (0..2).map { index ->
                    PlannedSession(
                        date = week12Start.plusDays(index.toLong() * 2),
                        type = WorkoutType.EASY,
                        title = "Caminhada-corrida",
                        durationMin = 35,
                        rationale = "Começo.",
                        ruleIds = listOf("R-START-01"),
                        evidenceIds = listOf("EV-OOMS-2013"),
                        status = if (index < 2) SessionStatus.DONE else SessionStatus.PLANNED,
                        completionEvidence = if (index < 2) CompletionEvidence.MANUAL else null,
                    )
                },
                weeklyMinutes = 105,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Começo semana 12.",
                confidence = DataConfidence.LOW,
                ruleIds = listOf("R-START-01"),
                evidenceIds = listOf("EV-OOMS-2013"),
                createdOn = week12Start,
            ),
        )

        val wednesdayAfter = week12Start.plusWeeks(1).plusDays(2)
        val state = coordinator.refresh(wednesdayAfter)

        assertThat(state.stage).isEqualTo(TrainingStage.STANDARD)
        assertThat(state.graduated).isTrue()
        assertThat(state.graduatedOn).isEqualTo(wednesdayAfter)
        assertThat(store.state.first().graduatedOn).isEqualTo(wednesdayAfter)
    }

    @Test
    fun `early graduation by continuous run records graduatedOn`(): Unit = runBlocking {
        val today = LocalDate.of(2026, 12, 14)
        store.start(today.minusWeeks(6), TriageResult.CLEAR)

        val state = coordinator.graduateByContinuousRun(today)

        assertThat(state.graduated).isTrue()
        assertThat(state.graduatedOn).isEqualTo(today)
    }

    @Test
    fun `a pain trigger in the previous week repeats it instead of graduating week twelve`(): Unit = runBlocking {
        val week12Start = LocalDate.of(2026, 11, 23)
        store.start(week12Start.minusWeeks(11), TriageResult.CLEAR)
        store.advanceWeek(12, week12Start)
        saveWeek(week12Start, week = 12, completed = 3)
        checkIns.save(painCheckIn(week12Start.plusDays(2), painLevel0to10 = 5))

        val state = coordinator.refresh(week12Start.plusWeeks(1).plusDays(1))

        assertThat(state.stage).isEqualTo(TrainingStage.START_TO_RUN)
        assertThat(state.graduated).isFalse()
        assertThat(state.week).isEqualTo(12)
        assertThat(state.weekStartedOn).isEqualTo(week12Start.plusWeeks(1))
    }

    @Test
    fun `a pain trigger repeats a mid ladder week even with full adherence`(): Unit = runBlocking {
        val weekStart = LocalDate.of(2026, 11, 23)
        store.start(weekStart.minusWeeks(2), TriageResult.CLEAR)
        store.advanceWeek(3, weekStart)
        saveWeek(weekStart, week = 3, completed = 3)
        checkIns.save(painCheckIn(weekStart.plusDays(1), gaitAltered = true))

        val state = coordinator.refresh(weekStart.plusWeeks(1))

        assertThat(state.week).isEqualTo(3)
        assertThat(state.graduated).isFalse()
    }

    @Test
    fun `continuous graduation is barred while the current week has a pain trigger`(): Unit = runBlocking {
        val today = LocalDate.of(2026, 12, 16)
        store.start(today.minusWeeks(6), TriageResult.CLEAR)
        checkIns.save(painCheckIn(today, painWorseNextDay = true))

        val state = coordinator.graduateByContinuousRun(today)

        assertThat(state.graduated).isFalse()
        assertThat(state.graduatedOn).isNull()
    }

    @Test
    fun `leaving the start phase is not a graduation`(): Unit = runBlocking {
        val today = LocalDate.of(2026, 12, 14)
        store.start(today, TriageResult.CLEAR)

        val state = coordinator.leaveStart()

        assertThat(state.graduated).isFalse()
        assertThat(state.graduatedOn).isNull()
    }

    private suspend fun saveWeek(weekStart: LocalDate, week: Int, completed: Int) {
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStart,
                sessions = (0..2).map { index ->
                    PlannedSession(
                        date = weekStart.plusDays(index.toLong() * 2),
                        type = WorkoutType.EASY,
                        title = "Caminhada-corrida",
                        durationMin = 35,
                        rationale = "Começo semana $week.",
                        ruleIds = listOf("R-START-01"),
                        evidenceIds = listOf("EV-OOMS-2013"),
                        status = if (index < completed) SessionStatus.DONE else SessionStatus.PLANNED,
                        completionEvidence = if (index < completed) CompletionEvidence.MANUAL else null,
                    )
                },
                weeklyMinutes = 105,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Começo semana $week.",
                confidence = DataConfidence.LOW,
                ruleIds = listOf("R-START-01"),
                evidenceIds = listOf("EV-OOMS-2013"),
                createdOn = weekStart,
            ),
        )
    }

    private fun painCheckIn(
        date: LocalDate,
        painLevel0to10: Int? = null,
        gaitAltered: Boolean? = null,
        painWorseNextDay: Boolean? = null,
    ) = DailyCheckIn(
        date = date,
        sleepQuality = 4,
        fatigue = 2,
        soreness = 2,
        stress = 2,
        painLevel0to10 = painLevel0to10,
        gaitAltered = gaitAltered,
        painWorseNextDay = painWorseNextDay,
    )
}
