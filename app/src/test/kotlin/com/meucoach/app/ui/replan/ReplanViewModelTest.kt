package com.meucoach.app.ui.replan

import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.application.ApplyReplan
import com.meucoach.app.application.EvaluateReplan
import com.meucoach.app.application.EvaluateReplanResult
import com.meucoach.app.application.REPLAN_TODAY
import com.meucoach.app.application.REPLAN_WEEK_START
import com.meucoach.app.application.ReplanContextBuilder
import com.meucoach.app.application.TrainingSignalSource
import com.meucoach.app.application.UndoReplan
import com.meucoach.app.application.UndoSessionAnticipation
import com.meucoach.app.application.easySession
import com.meucoach.app.application.qualitySession
import com.meucoach.app.application.replanCheckIn
import com.meucoach.app.application.replanPlan
import com.meucoach.app.application.replanProfile
import com.meucoach.app.replan.ProfilePlanEvaluationStore
import com.meucoach.app.replan.ReplanControllerFactory
import com.meucoach.app.replan.ReplanOperations
import com.meucoach.app.replan.ReplanSuggestionStore
import com.meucoach.app.time.FakeTimeProvider
import com.meucoach.app.ui.today.TodayReplanKind
import com.meucoach.app.ui.today.TodayReplanPhase
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.CheckInRepository
import com.meucoach.core.data.repository.DailyMetricsRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.data.start.StartToRunStore
import com.meucoach.core.domain.prescription.SessionRelocator
import com.meucoach.core.domain.replan.PlanReplanner
import com.meucoach.core.domain.replan.ReplanCause
import com.meucoach.core.domain.replan.ReplanIntent
import com.meucoach.core.domain.replan.ReplanTrigger
import com.meucoach.core.model.SessionDayPreferences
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReplanViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var database: MeuCoachDatabase
    private lateinit var profiles: ProfileRepository
    private lateinit var checkIns: CheckInRepository
    private lateinit var plans: TrainingPlanRepository
    private lateinit var store: ReplanSuggestionStore
    private lateinit var evaluate: EvaluateReplan
    private lateinit var viewModel: ReplanViewModel
    private val profileResults = ProfilePlanEvaluationStore()
    private val clock = Clock.fixed(Instant.parse("2026-11-04T12:00:00Z"), ZoneOffset.UTC)
    private val timeProvider = FakeTimeProvider(clock.instant(), ZoneOffset.UTC)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        shadowOf(Looper.getMainLooper()).idle()
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room
            .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        profiles = ProfileRepository(database, clock)
        checkIns = CheckInRepository(database, clock)
        plans = TrainingPlanRepository(database, clock)
        val metrics = DailyMetricsRepository(database, clock)
        val activities = ActivityRepository(database = database, clock = clock, zoneId = ZoneOffset.UTC)
        val contexts = ReplanContextBuilder(
            plans = plans,
            profiles = profiles,
            checkIns = checkIns,
            signals = TrainingSignalSource(
                checkIns = checkIns,
                metrics = metrics,
                activities = activities,
                executions = SessionExecutionRepository(database, clock),
            ),
            raceEvents = RaceEventRepository(database, clock),
            timeProvider = timeProvider,
            startToRunStore = StartToRunStore(ApplicationProvider.getApplicationContext()),
        )
        val evaluate = EvaluateReplan(contexts, plans)
        this.evaluate = evaluate
        store = ReplanSuggestionStore(context, "replan-view-${System.nanoTime()}")
        viewModel = ReplanViewModel(
            ReplanControllerFactory(
                operations = ReplanOperations(
                    evaluate = evaluate,
                    apply = ApplyReplan(plans, contexts, evaluate),
                    undo = UndoReplan(plans),
                    undoAnticipation = UndoSessionAnticipation(plans),
                ),
                plans = plans,
                profiles = profiles,
                store = store,
                profileResults = profileResults,
                timeProvider = timeProvider,
            ),
        )
    }

    @After
    fun tearDown() {
        shadowOf(Looper.getMainLooper()).idle()
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `profile refresh surfaces a stored no change reason once`(): Unit = runBlocking {
        profileResults.publish(
            EvaluateReplanResult.NoChange("Seu plano já está no limite seguro."),
            explicit = false,
        )

        viewModel.refreshForProfile()
        val state = withTimeout(5_000) {
            viewModel.uiState.first { !it.isLoading && it.message != null }
        }

        assertThat(state.suggestion).isNull()
        assertThat(state.message).contains("limite seguro")
        assertThat(profileResults.result.value).isNull()
    }

    @Test
    fun `refresh offers a suggestion when two sessions were missed`(): Unit = runBlocking {
        seed()

        viewModel.refresh()
        val state = awaitSuggestion()

        assertThat(state.planVersion).isEqualTo(1)
        assertThat(state.suggestion?.versionFrom).isEqualTo(1)
        assertThat(state.suggestion?.versionTo).isEqualTo(2)
        assertThat(state.suggestion?.changes).isNotEmpty()
    }

    @Test
    fun `a suppressed suggestion stays hidden but the explicit request still works`(): Unit = runBlocking {
        seed()
        viewModel.refresh()
        awaitSuggestion()

        viewModel.suppress()
        assertThat(viewModel.uiState.value.suggestion).isNull()
        assertThat(viewModel.uiState.value.message).isNotNull()

        viewModel.refresh()
        val automatic = awaitIdle()
        assertThat(automatic.suggestion).isNull()

        viewModel.replanNow()
        assertThat(awaitSuggestion().suggestion).isNotNull()
    }

    @Test
    fun `a declined proposal does not reappear on refresh`(): Unit = runBlocking {
        seed()
        viewModel.refresh()
        awaitSuggestion()

        viewModel.decline()
        viewModel.refresh()

        assertThat(awaitIdle().suggestion).isNull()
    }

    @Test
    fun `accept applies the revision and exposes the new version and diff`(): Unit = runBlocking {
        seed()
        viewModel.refresh()
        awaitSuggestion()

        viewModel.accept()
        val state = withTimeout(5_000) {
            viewModel.uiState.first { !it.isApplying && it.message?.contains("Semana ajustada") == true }
        }

        assertThat(state.planVersion).isEqualTo(2)
        assertThat(state.lastChange?.toVersion).isEqualTo(2)
        assertThat(state.lastChange?.changes).isNotEmpty()
        assertThat(plans.getWeekRecord(REPLAN_WEEK_START)?.version).isEqualTo(2)
    }

    @Test
    fun `accept re-evaluates when the inputs changed`(): Unit = runBlocking {
        seed()
        viewModel.refresh()
        awaitSuggestion()

        checkIns.save(replanCheckIn().copy(sleepQuality = 1, fatigue = 5))
        viewModel.accept()
        val state = withTimeout(5_000) {
            viewModel.uiState.first {
                !it.isApplying && it.message?.contains("dados mudaram") == true
            }
        }

        assertThat(state.suggestion).isNotNull
        assertThat(state.planVersion).isEqualTo(1)
        assertThat(plans.getWeekRecord(REPLAN_WEEK_START)?.version).isEqualTo(1)
    }

    @Test
    fun `an explicit request without a week explains why`(): Unit = runBlocking {
        viewModel.replanNow()

        val state = withTimeout(5_000) {
            viewModel.uiState.first { !it.isLoading && it.message != null }
        }

        assertThat(state.message).contains("semana planejada")
        assertThat(state.suggestion).isNull()
    }

    @Test
    fun `undo restores the previous future and clears the undo offer`(): Unit = runBlocking {
        seed()
        viewModel.refresh()
        awaitSuggestion()

        viewModel.accept()
        val applied = withTimeout(5_000) {
            viewModel.uiState.first { !it.isApplying && it.canUndo && it.message?.contains("ajustada") == true }
        }
        assertThat(applied.lastChange?.toVersion).isEqualTo(2)

        viewModel.undo()
        val undone = withTimeout(5_000) {
            viewModel.uiState.first { !it.isUndoing && it.message?.contains("desfeito") == true }
        }

        assertThat(undone.planVersion).isEqualTo(3)
        assertThat(undone.canUndo).isFalse()
        assertThat(undone.lastChange?.toVersion).isEqualTo(3)
        assertThat(undone.lastChange?.reason).isEqualTo(TrainingPlanRepository.UNDO_REASON)
        assertThat(plans.getWeekRecord(REPLAN_WEEK_START)?.version).isEqualTo(3)
    }

    @Test
    fun `undo without a revision explains that there is nothing to revert`(): Unit = runBlocking {
        seed()

        viewModel.undo()

        val state = withTimeout(5_000) {
            viewModel.uiState.first { !it.isUndoing && it.message != null }
        }
        assertThat(state.message).contains("Não há ajuste para desfazer")
        assertThat(plans.getWeekRecord(REPLAN_WEEK_START)?.version).isEqualTo(1)
    }

    @Test
    fun `day preference request evaluates with the week intent`(): Unit = runBlocking {
        seedWithoutMissed()

        viewModel.replanDayPreferences(SessionDayPreferences(longRunDay = DayOfWeek.FRIDAY))
        val state = awaitSuggestion()

        assertThat(state.suggestion?.causes).containsExactly(ReplanCause.DAY_PREFERENCE_CHANGED)
        assertThat(state.suggestion?.headline).isEqualTo("Ajustar os dias desta semana?")
    }

    @Test
    fun `an invalid day preference is refused before evaluation`(): Unit = runBlocking {
        seedWithoutMissed()

        viewModel.replanDayPreferences(SessionDayPreferences(longRunDay = DayOfWeek.TUESDAY))
        assertThat(awaitMessage()).contains("próximos dias")
        viewModel.consumeMessage()

        viewModel.replanDayPreferences(SessionDayPreferences(longRunDay = DayOfWeek.SATURDAY))
        assertThat(awaitMessage()).contains("não faz parte")

        assertThat(viewModel.uiState.value.suggestion).isNull()
    }

    @Test
    fun `a day preference below the executable minimum is refused`(): Unit = runBlocking {
        profiles.saveProfile(replanProfile(fridayMinutes = 20))

        viewModel.replanDayPreferences(SessionDayPreferences(longRunDay = DayOfWeek.FRIDAY))
        assertThat(awaitMessage()).contains("sessão longa").contains("30 min")
        viewModel.consumeMessage()

        viewModel.replanDayPreferences(SessionDayPreferences(qualityDays = setOf(DayOfWeek.FRIDAY)))
        assertThat(awaitMessage()).contains("treino forte").contains("25 min")
    }

    @Test
    fun `a moved stale week hides automatic engine upgrade until explicit replan`(): Unit = runBlocking {
        seedWithoutMissed()
        val stored = plans.getWeekRecord(REPLAN_WEEK_START)!!.plan
        plans.saveWeek(
            stored.copy(
                engineVersion = "weekly-plan-v14",
                ruleIds = (stored.ruleIds + SessionRelocator.MOVE_RULE_ID).distinct(),
            ),
        )

        viewModel.refresh()
        val automatic = awaitIdle()
        assertThat(automatic.suggestion).isNull()
        assertThat(automatic.message).isNull()

        viewModel.replanNow()
        val explicit = awaitSuggestion()
        assertThat(explicit.suggestion?.trigger).isEqualTo(ReplanTrigger.ENGINE_UPGRADE)
    }

    @Test
    fun `session move evaluates with the exact duration`(): Unit = runBlocking {
        seedWithoutMissed()

        viewModel.replanSessionMove(
            com.meucoach.core.domain.replan.SessionMove(
                fromDate = REPLAN_WEEK_START.plusDays(4),
                toDate = REPLAN_WEEK_START.plusDays(3),
                targetMinutes = 30,
            ),
        )
        val state = awaitSuggestion()

        assertThat(state.suggestion?.causes).containsExactly(ReplanCause.DAY_MOVED)
        assertThat(state.suggestion?.headline).isEqualTo("Mover o treino de dia?")
        assertThat(state.suggestion?.requestNote).contains("mesmo tempo")
    }

    @Test
    fun `anticipation to today is accepted and cancelled before completion`(): Unit = runBlocking {
        seedAnticipation()
        val saturday = REPLAN_WEEK_START.plusDays(5)

        viewModel.replanSessionMove(
            com.meucoach.core.domain.replan.SessionMove(
                fromDate = saturday,
                toDate = REPLAN_TODAY,
            ),
        )
        val suggestion = awaitSuggestion()
        assertThat(suggestion.suggestion?.causes).contains(ReplanCause.DAY_MOVED)

        viewModel.accept()
        val applied = withTimeout(5_000) {
            viewModel.uiState.first { !it.isApplying && it.message?.contains("antecipado") == true }
        }
        assertThat(applied.planVersion).isEqualTo(2)
        assertThat(applied.canUndo).isFalse()
        assertThat(applied.canCancelAnticipation).isTrue()
        assertThat(plans.getWeek(REPLAN_WEEK_START)?.sessions?.any { it.date == REPLAN_TODAY }).isTrue()
        assertThat(plans.getWeek(REPLAN_WEEK_START)?.sessions?.any { it.date == saturday }).isFalse()

        viewModel.cancelAnticipation()
        val cancelled = withTimeout(5_000) {
            viewModel.uiState.first { !it.isUndoing && it.message?.contains("Antecipação cancelada") == true }
        }
        assertThat(cancelled.planVersion).isEqualTo(3)
        assertThat(cancelled.canCancelAnticipation).isFalse()
        assertThat(plans.getWeek(REPLAN_WEEK_START)?.sessions?.any { it.date == REPLAN_TODAY }).isFalse()
        assertThat(plans.getWeek(REPLAN_WEEK_START)?.sessions?.any { it.date == saturday }).isTrue()
    }

    @Test
    fun `explicit result id advances on outcome but not on automatic refresh`(): Unit = runBlocking {
        seedWithoutMissed()
        assertThat(viewModel.uiState.value.explicitResultId).isZero()

        viewModel.replanSessionMove(
            com.meucoach.core.domain.replan.SessionMove(
                fromDate = REPLAN_WEEK_START.plusDays(4),
                toDate = REPLAN_WEEK_START.plusDays(3),
                targetMinutes = 30,
            ),
        )
        val moved = awaitSuggestion()
        assertThat(moved.explicitResultId).isGreaterThan(0L)
        val afterMove = moved.explicitResultId

        viewModel.consumeMessage()
        viewModel.refresh()
        val automatic = awaitIdle()
        assertThat(automatic.explicitResultId).isEqualTo(afterMove)

        viewModel.consumeMessage()
        viewModel.replanSessionMove(
            com.meucoach.core.domain.replan.SessionMove(
                fromDate = REPLAN_WEEK_START,
                toDate = REPLAN_WEEK_START.plusDays(4),
            ),
        )
        val refused = withTimeout(5_000) {
            viewModel.uiState.first { !it.isLoading && it.message != null }
        }
        assertThat(refused.message).contains("futuros")
        assertThat(refused.explicitResultId).isGreaterThan(afterMove)
    }

    @Test
    fun `explicit flow moves from choosing to review and dismisses without applying`(): Unit = runBlocking {
        seedWithoutMissed()
        val fromDate = REPLAN_WEEK_START.plusDays(4)

        viewModel.beginReplanFlow(TodayReplanKind.MOVE_SESSION, fromDate)
        assertThat(viewModel.explicitFlow.value?.phase).isEqualTo(TodayReplanPhase.CHOOSING)
        assertThat(viewModel.explicitFlow.value?.fromDate).isEqualTo(fromDate)

        viewModel.submitReplanFlow()
        assertThat(viewModel.explicitFlow.value?.phase).isEqualTo(TodayReplanPhase.LOADING)

        viewModel.replanSessionMove(
            com.meucoach.core.domain.replan.SessionMove(
                fromDate = fromDate,
                toDate = REPLAN_WEEK_START.plusDays(3),
                targetMinutes = 30,
            ),
        )
        awaitSuggestion()
        val review = withTimeout(5_000) {
            viewModel.explicitFlow.first { it?.phase == TodayReplanPhase.REVIEW }
        }
        assertThat(review?.kind).isEqualTo(TodayReplanKind.MOVE_SESSION)

        viewModel.dismissReplanFlow()

        assertThat(viewModel.explicitFlow.value).isNull()
        assertThat(viewModel.uiState.value.suggestion).isNull()
        assertThat(plans.getWeekRecord(REPLAN_WEEK_START)?.version).isEqualTo(1)
    }

    @Test
    fun `an invalid session move is refused before evaluation`(): Unit = runBlocking {
        seedWithoutMissed()

        viewModel.replanSessionMove(
            com.meucoach.core.domain.replan.SessionMove(
                fromDate = REPLAN_WEEK_START,
                toDate = REPLAN_WEEK_START.plusDays(4),
            ),
        )
        assertThat(awaitMessage()).contains("futuros")

        assertThat(viewModel.uiState.value.suggestion).isNull()
    }

    @Test
    fun `an explicit stored evaluation bypasses a suppressed automatic path`(): Unit = runBlocking {
        seed()
        viewModel.suppress()
        val suggestion = evaluate(
            explicit = true,
            intent = ReplanIntent(dayPreferences = SessionDayPreferences(longRunDay = DayOfWeek.FRIDAY)),
        ) as EvaluateReplanResult.Suggestion
        profileResults.publish(suggestion, explicit = true)

        viewModel.refreshForProfile()
        val state = awaitSuggestion()

        assertThat(state.suggestion).isNotNull
        assertThat(state.suggestion?.causes).contains(ReplanCause.DAY_PREFERENCE_CHANGED)
    }

    private suspend fun awaitSuggestion(): ReplanUiState = withTimeout(5_000) {
        viewModel.uiState.first { !it.isLoading && it.suggestion != null }
    }

    private suspend fun awaitIdle(): ReplanUiState = withTimeout(5_000) {
        viewModel.uiState.first { !it.isLoading }
    }

    private suspend fun awaitMessage(): String = withTimeout(5_000) {
        viewModel.uiState.first { !it.isLoading && it.message != null }.message.orEmpty()
    }

    private suspend fun seedAnticipation() {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        plans.saveWeek(
            replanPlan(
                sessions = listOf(
                    easySession(REPLAN_WEEK_START, durationMin = 40),
                    easySession(REPLAN_WEEK_START.plusDays(1), durationMin = 35),
                    qualitySession(REPLAN_WEEK_START.plusDays(5), durationMin = 30),
                ),
            ),
        )
        plans.captureAvailabilityBaseline(
            REPLAN_WEEK_START,
            PlanReplanner.availabilityHash(replanProfile().weeklyAvailability),
        )
    }

    private suspend fun seedWithoutMissed() {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        plans.saveWeek(
            replanPlan(
                createdOn = REPLAN_TODAY,
                sessions = listOf(
                    easySession(REPLAN_TODAY, durationMin = 40),
                    qualitySession(REPLAN_WEEK_START.plusDays(4)),
                ),
            ),
        )
        plans.captureAvailabilityBaseline(
            REPLAN_WEEK_START,
            PlanReplanner.availabilityHash(replanProfile().weeklyAvailability),
        )
    }

    private suspend fun seed() {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        plans.saveWeek(
            replanPlan(
                sessions = listOf(
                    easySession(REPLAN_WEEK_START, durationMin = 40),
                    easySession(REPLAN_WEEK_START.plusDays(1), durationMin = 35),
                    easySession(REPLAN_TODAY, durationMin = 40),
                    qualitySession(REPLAN_WEEK_START.plusDays(4)),
                ),
            ),
        )
        plans.captureAvailabilityBaseline(
            REPLAN_WEEK_START,
            PlanReplanner.availabilityHash(replanProfile().weeklyAvailability),
        )
    }
}
