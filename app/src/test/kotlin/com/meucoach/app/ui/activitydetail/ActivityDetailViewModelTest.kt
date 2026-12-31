package com.meucoach.app.ui.activitydetail

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.Data
import androidx.work.WorkInfo
import androidx.work.workDataOf
import com.meucoach.app.application.GetSessionComparison
import com.meucoach.app.application.GradeWorkoutUseCase
import com.meucoach.app.application.LinkImportedActivityToSession
import com.meucoach.app.story.ArtPhotoRecord
import com.meucoach.app.story.ArtPngExport
import com.meucoach.app.story.ArtPngExporter
import com.meucoach.app.story.ArtRecipeStore
import com.meucoach.app.story.MapBackgroundRenderer
import com.meucoach.app.story.PhotoFilmExportCoordinator
import com.meucoach.app.story.PhotoFilmExportFailureStore
import com.meucoach.app.story.StoryExportCoordinator
import com.meucoach.app.story.StoryExportFailureStore
import com.meucoach.app.story.StoryExportWorker
import com.meucoach.app.story.StoryIntroStore
import com.meucoach.app.story.StoryMapSnapshot
import com.meucoach.app.story.StoryPalette
import com.meucoach.app.story.StoryRecipeStore
import com.meucoach.app.story.StoryReplayContract
import com.meucoach.app.story.StorySessionResolver
import com.meucoach.app.story.StoryVideoExporter
import com.meucoach.app.time.FakeTimeProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.DailyPrescriptionRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.feedback.ComparisonVerdict
import com.meucoach.core.domain.feedback.NotGradedReason
import com.meucoach.core.domain.feedback.SessionComparisonKind
import com.meucoach.core.domain.insights.ActivityInsightRules
import com.meucoach.core.domain.prescription.PaceTarget
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.QualityKind
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.story.ArtColor
import com.meucoach.core.domain.story.ArtFont
import com.meucoach.core.domain.story.ArtFormat
import com.meucoach.core.domain.story.ArtRecipe
import com.meucoach.core.domain.story.BoundingBox
import com.meucoach.core.domain.story.StoryCameraMode
import com.meucoach.core.domain.story.StoryDuration
import com.meucoach.core.domain.story.StoryExtra
import com.meucoach.core.domain.story.StoryMapStyle
import com.meucoach.core.domain.story.StoryPreset
import com.meucoach.core.domain.story.StoryRecipe
import com.meucoach.core.domain.story.StoryRouteStroke
import com.meucoach.core.model.ActivityLap
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySample
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.ExecutionSource
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sex
import com.meucoach.core.model.Sport
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.TemporalAdjusters
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ActivityDetailViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var database: MeuCoachDatabase
    private lateinit var repository: ActivityRepository
    private lateinit var profiles: ProfileRepository
    private lateinit var plans: TrainingPlanRepository
    private lateinit var executions: SessionExecutionRepository
    private lateinit var prescriptions: DailyPrescriptionRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences(StoryRecipeStore.PREFERENCES, Context.MODE_PRIVATE)
            .edit().clear().commit()
        context.getSharedPreferences(ArtRecipeStore.PREFERENCES, Context.MODE_PRIVATE)
            .edit().clear().commit()
        java.io.File(context.filesDir, com.meucoach.app.story.ArtPhotoStore.DIRECTORY).deleteRecursively()
        database =
            Room
                .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        repository =
            ActivityRepository(
                database = database,
                clock = Clock.fixed(Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC),
                zoneId = ZoneId.of("America/Sao_Paulo"),
                idGenerator = { "activity-1" },
            )
        profiles = ProfileRepository(
            database = database,
            clock = Clock.fixed(Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC),
        )
        plans = TrainingPlanRepository(
            database = database,
            clock = Clock.fixed(Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC),
        )
        executions = SessionExecutionRepository(
            database = database,
            clock = Clock.fixed(Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC),
            idGenerator = { "execution-1" },
        )
        prescriptions = DailyPrescriptionRepository(
            database = database,
            clock = Clock.fixed(Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC),
            idGenerator = { "prescription-1" },
        )
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `loads an activity by id`() {
        runBlocking {
            repository.saveImportedActivity(importedActivity(), "sha")

            val viewModel = viewModel("activity-1")
            val state = viewModel.uiState.first { !it.isLoading }

            assertThat(state.notFound).isFalse()
            assertThat(state.activity?.id).isEqualTo("activity-1")
            assertThat(state.activity?.imported?.distanceM).isEqualTo(5_000.0)
            assertThat(state.insights.map { it.ruleId }).containsExactly(ActivityInsightRules.PACING)
        }
    }

    @Test
    fun `emits the activity before derived detail finishes loading`() = runBlocking<Unit> {
        val imported = gpsActivity().copy(
            samples = gpsActivity().samples.map { sample -> sample.copy(speedMps = 2.8) },
        )
        repository.saveImportedActivity(imported, "sha")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences(ArtRecipeStore.PREFERENCES, Context.MODE_PRIVATE)
        val gate = java.util.concurrent.CountDownLatch(1)
        val blockingPrefs = object : android.content.SharedPreferences by prefs {
            override fun getString(key: String?, defValue: String?): String? {
                gate.await(5, java.util.concurrent.TimeUnit.SECONDS)
                return prefs.getString(key, defValue)
            }
        }
        val blockingContext = object : android.content.ContextWrapper(context) {
            override fun getApplicationContext(): Context = this

            override fun getSharedPreferences(name: String?, mode: Int): android.content.SharedPreferences =
                if (name == ArtRecipeStore.PREFERENCES) blockingPrefs else super.getSharedPreferences(name, mode)
        }
        val viewModel = viewModel("activity-1", artStore = ArtRecipeStore(blockingContext))

        try {
            val partial = withTimeout(5_000) {
                viewModel.uiState.first { it.activity != null && it.isLoading }
            }
            assertThat(partial.activity?.id).isEqualTo("activity-1")
            assertThat(partial.loadError).isNull()
            assertThat(partial.insights).isEmpty()
            assertThat(partial.chartData).isNull()
            assertThat(partial.storyStudio.plan).isNull()
        } finally {
            gate.countDown()
        }

        val complete = withTimeout(5_000) { viewModel.uiState.first { !it.isLoading } }
        assertThat(complete.loadError).isNull()
        assertThat(complete.activity?.id).isEqualTo("activity-1")
        assertThat(complete.insights).isNotEmpty()
        assertThat(complete.chartData).isNotNull()
        assertThat(complete.storyStudio.plan).isNotNull()
    }

    @Test
    fun `loads an activity without distance without inventing a placeholder`() {
        runBlocking {
            val imported = importedActivity().copy(
                distanceM = null,
                averagePace = null,
                laps = listOf(
                    ActivityLap(index = 0, durationSec = 1_000, distanceM = null, averageHeartRate = 150),
                    ActivityLap(index = 1, durationSec = 800, distanceM = null, averageHeartRate = 155),
                ),
            )
            repository.saveImportedActivity(imported, "sha")

            val state = viewModel("activity-1").uiState.first { !it.isLoading }

            assertThat(state.activity?.imported?.distanceM).isNull()
            assertThat(state.activity?.imported?.laps?.map { it.distanceM }).containsOnlyNulls()
            assertThat(state.storyStudio.plan).isNull()
            assertThat(state.storyStudio.artPlan).isNull()
        }
    }

    @Test
    fun `precomputes bounded chart and route data for the detail state`() {
        runBlocking {
            val samples = (0..499).map { index ->
                ActivitySample(
                    offsetSec = index * 3,
                    speedMps = 2.8,
                    heartRate = 140 + index % 30,
                    latitude = -5.79 + index * 0.00001,
                    longitude = -35.21 + index * 0.00001 * (1 + index % 3),
                )
            }
            val imported = importedActivity().copy(
                durationSec = 1_800,
                samples = samples,
            )
            repository.saveImportedActivity(imported, "sha")

            val state = viewModel("activity-1").uiState.first { !it.isLoading }

            assertThat(state.hasHeartRateSamples).isTrue()
            val chart = requireNotNull(state.chartData)
            assertThat(chart.points).isNotEmpty().hasSizeLessThanOrEqualTo(240)
            assertThat(chart.points.first().paceSecPerKm).isEqualTo(357)
            assertThat(chart.durationSec).isEqualTo(1_800)
            val route = requireNotNull(state.routeData)
            assertThat(route.points).isNotEmpty().hasSizeLessThanOrEqualTo(400)
        }
    }

    @Test
    fun `leaves chart and route data null when samples have no usable series or path`() {
        runBlocking {
            val samples = listOf(
                ActivitySample(offsetSec = 0),
                ActivitySample(offsetSec = 600),
            )
            repository.saveImportedActivity(importedActivity().copy(samples = samples), "sha")

            val state = viewModel("activity-1").uiState.first { !it.isLoading }

            assertThat(state.chartData).isNull()
            assertThat(state.routeData).isNull()
            assertThat(state.hasHeartRateSamples).isFalse()
        }
    }

    @Test
    fun `loads persisted import warnings and keeps them after saving modality`() {
        runBlocking {
            val warnings = listOf(
                "O arquivo não trouxe a identificação do relógio.",
                "O arquivo tinha mais de uma sessão; só a primeira foi importada.",
            )
            repository.saveImportedActivity(importedActivity(), "sha", warnings = warnings)
            val viewModel = viewModel("activity-1")
            val before = viewModel.uiState.first { !it.isLoading }

            assertThat(before.importWarnings).containsExactlyElementsOf(warnings)

            viewModel.updateModality(ActivityModality.TREADMILL)
            val after = viewModel.uiState.first { it.modalitySave is ModalitySaveUiState.Saved }

            assertThat(after.importWarnings).containsExactlyElementsOf(warnings)
        }
    }

    @Test
    fun `arms the story tip on the first routed detail and shows it`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val tips = com.meucoach.app.firstrun.FirstRunTipStore(
                ApplicationProvider.getApplicationContext(),
                prefsName = "detail-tips-${System.nanoTime()}",
            )
            val viewModel = viewModel("activity-1", firstRunTips = tips)

            val state = viewModel.uiState.first { !it.isLoading }

            assertThat(state.showStoryTip).isTrue()
            assertThat(tips.isDue(com.meucoach.app.firstrun.FirstRunTipIds.RUN_DETAIL_STORY)).isTrue()
        }
    }

    @Test
    fun `does not arm the story tip without a route`() {
        runBlocking {
            repository.saveImportedActivity(importedActivity(), "sha")
            val tips = com.meucoach.app.firstrun.FirstRunTipStore(
                ApplicationProvider.getApplicationContext(),
                prefsName = "detail-tips-${System.nanoTime()}",
            )
            val viewModel = viewModel("activity-1", firstRunTips = tips)

            val state = viewModel.uiState.first { !it.isLoading }

            assertThat(state.showStoryTip).isFalse()
            assertThat(tips.isPending(com.meucoach.app.firstrun.FirstRunTipIds.RUN_DETAIL_STORY)).isFalse()
        }
    }

    @Test
    fun `compares a linked run with the plan of the day`() {
        runBlocking {
            repository.saveImportedActivity(importedActivity(), "sha")
            saveEasyPlan()

            val state = viewModel("activity-1").uiState.first { !it.isLoading }

            assertThat(state.comparison?.kind).isEqualTo(SessionComparisonKind.LINKED)
            assertThat(state.comparison?.plan?.title).isEqualTo("Fácil 40 min")
            assertThat(state.comparison?.durationPercentOfPlan).isEqualTo(75)
            assertThat(state.comparison?.durationVerdict).isEqualTo(ComparisonVerdict.BELOW)
        }
    }

    @Test
    fun `labels an unlinked run as free run`() {
        runBlocking {
            repository.saveImportedActivity(importedActivity(), "sha")

            val state = viewModel("activity-1").uiState.first { !it.isLoading }

            assertThat(state.comparison?.kind).isEqualTo(SessionComparisonKind.FREE_RUN)
            assertThat(state.comparison?.plan).isNull()
            assertThat(state.comparison?.durationVerdict).isNull()
        }
    }

    @Test
    fun `exposes the next planned session of the same week`() = runBlocking<Unit> {
        repository.saveImportedActivity(importedActivity(), "sha")
        savePlanWithNext(currentActivityId = "activity-1")

        val state = viewModel("activity-1", timeProvider = detailTimeProvider())
            .uiState
            .first { !it.isLoading }

        assertThat(state.nextPlanStep).isEqualTo(
            NextPlanStep(
                date = LocalDate.parse("2026-10-25"),
                title = "Descanso",
                isRest = true,
            ),
        )
    }

    @Test
    fun `has no next plan step without a plan or a later session in the week`() = runBlocking<Unit> {
        repository.saveImportedActivity(importedActivity(), "sha")
        val noPlan = viewModel("activity-1", timeProvider = detailTimeProvider())
            .uiState
            .first { !it.isLoading }
        assertThat(noPlan.nextPlanStep).isNull()

        saveEasyPlan(activityId = null)
        val noNext = viewModel("activity-1", timeProvider = detailTimeProvider())
            .uiState
            .first { !it.isLoading }
        assertThat(noNext.nextPlanStep).isNull()
    }

    @Test
    fun `keeps the next plan step after linking the run`() = runBlocking<Unit> {
        repository.saveImportedActivity(importedActivity(), "sha")
        savePlanWithNext(currentActivityId = null)
        val viewModel = viewModel("activity-1", timeProvider = detailTimeProvider())
        val before = viewModel.uiState.first { !it.isLoading }
        assertThat(before.nextPlanStep?.isRest).isTrue()

        viewModel.confirmSessionLink()
        val linked = viewModel.uiState.first { it.sessionLinkReceipt != null }

        assertThat(linked.nextPlanStep).isEqualTo(before.nextPlanStep)
    }

    @Test
    fun `refresh picks up a next plan step saved after load`() = runBlocking<Unit> {
        repository.saveImportedActivity(importedActivity(), "sha")
        val viewModel = viewModel("activity-1", timeProvider = detailTimeProvider())
        assertThat(viewModel.uiState.first { !it.isLoading }.nextPlanStep).isNull()
        viewModel.onScreenResumed()

        savePlanWithNext(currentActivityId = null)
        viewModel.onScreenResumed()
        val refreshed = viewModel.uiState.first { it.nextPlanStep != null }

        assertThat(refreshed.nextPlanStep?.title).isEqualTo("Descanso")
    }

    @Test
    fun `surfaces a friendly load error instead of an endless spinner`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        database.close()

        val viewModel = viewModel("activity-1")
        val state = withTimeout(5_000) { viewModel.uiState.first { !it.isLoading } }

        assertThat(state.loadError).isEqualTo(ActivityDetailViewModel.LOAD_ERROR_MESSAGE)
        assertThat(state.activity).isNull()
        assertThat(state.notFound).isFalse()
    }

    @Test
    fun `retry load clears the error and loads the activity`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences(ArtRecipeStore.PREFERENCES, Context.MODE_PRIVATE)
        var failRead = true
        val flakyPrefs = object : android.content.SharedPreferences by prefs {
            override fun getString(key: String?, defValue: String?): String? {
                if (failRead) {
                    failRead = false
                    throw IllegalStateException("Simulated preferences failure")
                }
                return prefs.getString(key, defValue)
            }
        }
        val flakyContext = object : android.content.ContextWrapper(context) {
            override fun getApplicationContext(): Context = this

            override fun getSharedPreferences(name: String?, mode: Int): android.content.SharedPreferences =
                if (name == ArtRecipeStore.PREFERENCES) {
                    flakyPrefs
                } else {
                    super.getSharedPreferences(name, mode)
                }
        }
        val viewModel = viewModel("activity-1", artStore = ArtRecipeStore(flakyContext))
        val failed = withTimeout(5_000) { viewModel.uiState.first { !it.isLoading } }
        assertThat(failed.loadError).isEqualTo(ActivityDetailViewModel.LOAD_ERROR_MESSAGE)
        assertThat(failed.activity?.id).isEqualTo("activity-1")
        assertThat(failed.storyStudio.plan).isNull()

        viewModel.retryLoad()

        val state = withTimeout(5_000) {
            viewModel.uiState.first { !it.isLoading && it.loadError == null && it.activity != null }
        }
        assertThat(state.activity?.id).isEqualTo("activity-1")
        assertThat(state.loadError).isNull()
    }

    @Test
    fun `marks a missing activity as not found`() {
        runBlocking {
            val state = viewModel("missing").uiState.first { !it.isLoading }

            assertThat(state.notFound).isTrue()
            assertThat(state.activity).isNull()
        }
    }

    @Test
    fun `computes heart-rate zones when the profile has an LTHR`() {
        runBlocking {
            profiles.saveProfile(
                AthleteProfile(
                    id = "athlete-1",
                    birthDate = java.time.LocalDate.of(1988, 1, 1),
                    sex = Sex.MALE,
                    lactateThresholdHeartRate = 180,
                    timezone = "America/Sao_Paulo",
                ),
            )
            repository.saveImportedActivity(importedActivity(), "sha")

            val state = viewModel("activity-1").uiState.first { !it.isLoading }

            assertThat(state.hrZones).isNotNull
            assertThat(state.hrZones?.totalSec).isEqualTo(1_800)
            assertThat(state.lthr).isEqualTo(180)
        }
    }

    @Test
    fun `omits zones without an LTHR`() {
        runBlocking {
            repository.saveImportedActivity(importedActivity(), "sha")

            val state = viewModel("activity-1").uiState.first { !it.isLoading }

            assertThat(state.hrZones).isNull()
            assertThat(state.lthr).isNull()
        }
    }

    @Test
    fun `offers calibration for a sustained thirty minute effort`() {
        runBlocking {
            repository.saveImportedActivity(sustainedEffortActivity(), "sha")
            val state = viewModel("activity-1", timeProvider = detailTimeProvider())
                .uiState
                .first { !it.isLoading }

            assertThat(state.calibrationCandidate).isNotNull
            assertThat(state.calibrationCandidate?.durationSec).isEqualTo(30 * 60)
            assertThat(state.calibrationCandidate?.averageHeartRate).isEqualTo(176)
        }
    }

    @Test
    fun `heals a legacy unknown modality from route evidence on open`() {
        runBlocking {
            repository.saveImportedActivity(routeActivity(), "sha-route")
            val state = viewModel("activity-1").uiState.first { !it.isLoading }

            assertThat(state.activity?.imported?.modality).isEqualTo(ActivityModality.OUTDOOR)
            assertThat(repository.openActivity("activity-1")?.imported?.modality)
                .isEqualTo(ActivityModality.OUTDOOR)
        }
    }

    @Test
    fun `does not offer calibration for an activity without a sustained heart rate record`() {
        runBlocking {
            repository.saveImportedActivity(importedActivity(), "sha")
            val state = viewModel("activity-1").uiState.first { !it.isLoading }

            assertThat(state.calibrationCandidate).isNull()
        }
    }

    @Test
    fun `deletes the activity and hides it from the history`() {
        runBlocking {
            repository.saveImportedActivity(importedActivity(), "sha")
            val coordinator = FakeStoryExportCoordinator()
            val filmCoordinator = FakePhotoFilmCoordinator()
            val viewModel = viewModel("activity-1", coordinator = coordinator, filmCoordinator = filmCoordinator)
            viewModel.uiState.first { !it.isLoading }

            viewModel.deleteActivity()
            val state = viewModel.uiState.first { it.deleted }

            assertThat(state.isDeleting).isFalse()
            assertThat(state.deleteError).isNull()
            assertThat(repository.openActivity("activity-1")).isNull()
            assertThat(coordinator.cancelledActivityId).isEqualTo("activity-1")
            assertThat(filmCoordinator.cancelled).contains("activity-1")
        }
    }

    @Test
    fun `does not arm the story tip without a route plan`() {
        runBlocking {
            val route = gpsActivity()
            repository.saveImportedActivity(route.copy(samples = listOf(route.samples.first())), "sha")
            val tips = com.meucoach.app.firstrun.FirstRunTipStore(
                ApplicationProvider.getApplicationContext(),
                prefsName = "detail-tips-${System.nanoTime()}",
            )
            val viewModel = viewModel("activity-1", firstRunTips = tips)

            val state = viewModel.uiState.first { !it.isLoading }

            assertThat(state.storyStudio.plan).isNull()
            assertThat(state.storyStudio.artPlan).isNotNull()
            assertThat(state.showStoryTip).isFalse()
            assertThat(tips.isPending(com.meucoach.app.firstrun.FirstRunTipIds.RUN_DETAIL_STORY)).isFalse()
            assertThat(tips.isDue(com.meucoach.app.firstrun.FirstRunTipIds.RUN_DETAIL_STORY)).isFalse()
        }
    }

    @Test
    fun `saves treadmill modality and recalculates derived state`() {
        runBlocking {
            profiles.saveProfile(
                AthleteProfile(
                    id = "athlete-1",
                    birthDate = java.time.LocalDate.of(1988, 1, 1),
                    sex = Sex.MALE,
                    lactateThresholdHeartRate = 180,
                    timezone = "America/Sao_Paulo",
                ),
            )
            repository.saveImportedActivity(modalityActivity(), "sha")
            saveRpeQualityPlan("activity-1")
            val viewModel = viewModel("activity-1", timeProvider = detailTimeProvider())
            val before = viewModel.uiState.first { !it.isLoading }

            assertThat(before.activity?.imported?.modality).isEqualTo(ActivityModality.UNKNOWN)
            assertThat(before.comparison?.paceVerdict).isNotNull()
            assertThat(before.insights.single().message).contains("fadiga ou largada forte")
            assertThat(before.calibrationCandidate).isNull()
            assertThat(before.storyStudio.plan).isNotNull()
            assertThat(before.storyStudio.plan?.verdict).isNotNull()
            assertThat(before.hrZones).isNotNull()
            assertThat(before.chartData).isNotNull()
            assertThat(before.routeData).isNotNull()

            viewModel.updateModality(ActivityModality.TREADMILL, inclinePercent = 2.0)
            val after = viewModel.uiState.first { it.modalitySave is ModalitySaveUiState.Saved }

            assertThat(after.activity?.imported?.modality).isEqualTo(ActivityModality.TREADMILL)
            assertThat(after.activity?.imported?.inclinePercent).isEqualTo(2.0)
            assertThat(after.comparison?.paceVerdict).isNull()
            assertThat(after.insights.single().message).contains("mudança de velocidade na esteira")
            assertThat(after.calibrationCandidate).isNull()
            assertThat(after.storyStudio.plan).isNotNull()
            assertThat(after.storyStudio.artPlan).isNotNull()
            assertThat(after.storyStudio.plan?.verdict).isNotNull()
            assertThat(after.hrZones).isNotNull()
            assertThat(after.chartData).isNotNull()
            assertThat(after.routeData).isNotNull()

            viewModel.resetModalitySave()
            assertThat(viewModel.uiState.value.modalitySave).isEqualTo(ModalitySaveUiState.Idle)
        }
    }

    @Test
    fun `recomputes calibration with the linked structured session when corrected to outdoor`() {
        runBlocking {
            repository.saveImportedActivity(modalityActivity(), "sha")
            saveRpeQualityPlan("activity-1")
            val viewModel = viewModel("activity-1", timeProvider = detailTimeProvider())
            val before = viewModel.uiState.first { !it.isLoading }
            assertThat(before.calibrationCandidate).isNull()

            viewModel.updateModality(ActivityModality.OUTDOOR)
            val after = viewModel.uiState.first { it.modalitySave is ModalitySaveUiState.Saved }

            assertThat(after.activity?.imported?.modality).isEqualTo(ActivityModality.OUTDOOR)
            assertThat(after.calibrationCandidate).isNotNull()
            assertThat(after.calibrationCandidate?.linkedSession?.isStructured).isTrue()
            assertThat(after.comparison?.paceVerdict).isNotNull()
            assertThat(after.insights.single().message).contains("calor")
            assertThat(after.storyStudio.plan).isNotNull()
            assertThat(after.storyStudio.plan?.verdict).isNotNull()
        }
    }

    @Test
    fun `loads the linked structured session for the initial calibration candidate`() {
        runBlocking {
            val activity = modalityActivity().copy(
                modality = ActivityModality.OUTDOOR,
                modalitySource = ModalitySource.PARSER,
            )
            repository.saveImportedActivity(activity, "sha")
            saveRpeQualityPlan("activity-1")

            val state = viewModel("activity-1", timeProvider = detailTimeProvider())
                .uiState
                .first { !it.isLoading }

            assertThat(state.calibrationCandidate?.linkedSession?.type).isEqualTo(WorkoutType.QUALITY)
            assertThat(state.calibrationCandidate?.linkedSession?.isStructured).isTrue()
        }
    }

    @Test
    fun `reports a modality save failure without confirming`() {
        runBlocking {
            repository.saveImportedActivity(importedActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }
            repository.deleteActivity("activity-1")

            viewModel.updateModality(ActivityModality.TREADMILL)

            val state = viewModel.uiState.first { it.modalitySave !is ModalitySaveUiState.Saving }
            assertThat(state.modalitySave)
                .isEqualTo(ModalitySaveUiState.Error("Não foi possível salvar. Tente de novo."))
            assertThat(state.activity?.imported?.modality).isNotEqualTo(ActivityModality.TREADMILL)
        }
    }

    @Test
    fun `reports an out-of-range incline as a modality save error`() {
        runBlocking {
            repository.saveImportedActivity(importedActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.updateModality(ActivityModality.TREADMILL, inclinePercent = 45.0)

            val state = viewModel.uiState.value
            assertThat(state.modalitySave)
                .isEqualTo(ModalitySaveUiState.Error("Não foi possível salvar. Tente de novo."))
            assertThat(state.activity?.imported?.modality).isEqualTo(ActivityModality.UNKNOWN)
        }
    }

    @Test
    fun `ignores the first resume and refreshes profile and activity on the next one`() {
        runBlocking {
            profiles.saveProfile(
                AthleteProfile(
                    id = "athlete-1",
                    birthDate = java.time.LocalDate.of(1988, 1, 1),
                    sex = Sex.MALE,
                    lactateThresholdHeartRate = 180,
                    timezone = "America/Sao_Paulo",
                ),
            )
            val warnings = listOf("O arquivo tinha mais de uma sessão; só a primeira foi importada.")
            repository.saveImportedActivity(modalityActivity(), "sha", warnings = warnings)
            saveRpeQualityPlan("activity-1")
            val viewModel = viewModel("activity-1", timeProvider = detailTimeProvider())
            val before = viewModel.uiState.first { !it.isLoading }
            assertThat(before.lthr).isEqualTo(180)
            assertThat(before.hrZones).isNotNull()
            assertThat(before.comparison?.paceVerdict).isNotNull()
            assertThat(before.insights.single().message).contains("fadiga ou largada forte")
            assertThat(before.calibrationCandidate).isNull()
            assertThat(before.importWarnings).containsExactlyElementsOf(warnings)

            profiles.saveProfile(
                AthleteProfile(
                    id = "athlete-1",
                    birthDate = java.time.LocalDate.of(1988, 1, 1),
                    sex = Sex.MALE,
                    lactateThresholdHeartRate = 200,
                    timezone = "America/Sao_Paulo",
                ),
            )
            repository.updateModality("activity-1", ActivityModality.OUTDOOR)

            // The first resume belongs to the initial composition and is ignored.
            viewModel.onScreenResumed()
            assertThat(viewModel.uiState.value.lthr).isEqualTo(180)
            assertThat(viewModel.uiState.value.activity?.imported?.modality).isEqualTo(ActivityModality.UNKNOWN)

            viewModel.onScreenResumed()
            val after = viewModel.uiState.first {
                it.lthr == 200 && it.activity?.imported?.modality == ActivityModality.OUTDOOR
            }

            assertThat(after.hrZones).isNotNull()
            assertThat(after.calibrationCandidate).isNotNull()
            assertThat(after.calibrationCandidate?.linkedSession?.isStructured).isTrue()
            assertThat(after.comparison?.paceVerdict).isNotNull()
            assertThat(after.insights.single().message).contains("calor")
            assertThat(after.importWarnings).containsExactlyElementsOf(warnings)
        }
    }

    @Test
    fun `preserves studio and modality save state when refreshing on resume`() {
        runBlocking {
            profiles.saveProfile(
                AthleteProfile(
                    id = "athlete-1",
                    birthDate = java.time.LocalDate.of(1988, 1, 1),
                    sex = Sex.MALE,
                    lactateThresholdHeartRate = 180,
                    timezone = "America/Sao_Paulo",
                ),
            )
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }
            viewModel.onScreenResumed()

            viewModel.openStoryStudio()
            viewModel.toggleStoryExtra(StoryExtra.AVG_HR)
            viewModel.selectArtFont(ArtFont.ANTON)
            viewModel.shareArt()
            viewModel.updateModality(ActivityModality.TREADMILL, inclinePercent = 2.0)
            viewModel.uiState.first { it.modalitySave is ModalitySaveUiState.Saved }
            viewModel.applyWorkInfo(
                workInfo(
                    state = WorkInfo.State.SUCCEEDED,
                    outputData = workDataOf(
                        StoryExportWorker.KEY_VIDEO_URI to "content://media/external/video/media/42",
                        StoryExportWorker.KEY_SAVED_TO_GALLERY to true,
                    ),
                ),
            )

            profiles.saveProfile(
                AthleteProfile(
                    id = "athlete-1",
                    birthDate = java.time.LocalDate.of(1988, 1, 1),
                    sex = Sex.MALE,
                    lactateThresholdHeartRate = 200,
                    timezone = "America/Sao_Paulo",
                ),
            )
            viewModel.onScreenResumed()
            val after = viewModel.uiState.first { it.lthr == 200 }

            assertThat(after.storyStudio.isOpen).isTrue()
            assertThat(after.storyStudio.recipe.extras).containsExactly(StoryExtra.AVG_HR)
            assertThat(after.storyStudio.artRecipe.font).isEqualTo(ArtFont.ANTON)
            assertThat(after.storyStudio.artExport).isInstanceOf(ArtExportUiState.Done::class.java)
            val storyExport = after.storyExport as StoryExportUiState.Done
            assertThat(storyExport.uri.toString()).isEqualTo("content://media/external/video/media/42")
            assertThat(after.modalitySave).isEqualTo(ModalitySaveUiState.Saved)
            assertThat(after.activity?.imported?.modality).isEqualTo(ActivityModality.TREADMILL)
            assertThat(after.activity?.imported?.inclinePercent).isEqualTo(2.0)
            assertThat(after.hrZones).isNotNull()
        }
    }

    @Test
    fun `uses sample insights when the imported file has no laps`() {
        runBlocking {
            val samples = (0..30).map { index ->
                ActivitySample(
                    offsetSec = index * 60,
                    speedMps = 3.0,
                    heartRate = if (index <= 15) 140 else 160,
                )
            }
            val imported = ImportedActivity(
                source = ActivitySource.GPX,
                sport = Sport.RUNNING,
                startTime = Instant.parse("2026-10-24T08:17:10Z"),
                durationSec = 1_800,
                distanceM = 5_400.0,
                laps = emptyList(),
                samples = samples,
            )
            repository.saveImportedActivity(imported, "sha")

            val state = viewModel("activity-1").uiState.first { !it.isLoading }

            assertThat(state.activity?.imported?.laps).isEmpty()
            assertThat(state.insights.map { it.ruleId }).containsExactly(
                ActivityInsightRules.PACING,
                ActivityInsightRules.HEART_RATE_DRIFT,
            )
            assertThat(state.insights.map { it.confidence }).containsOnly(DataConfidence.LOW)
            assertThat(state.insights.first().message).contains("Ritmo constante")
        }
    }

    @Test
    fun `requires an activity id`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertThatThrownBy {
            ActivityDetailViewModel(
                savedStateHandle = SavedStateHandle(),
                repository = repository,
                profileRepository = profiles,
                timeProvider = FakeTimeProvider(),
                comparisons = GetSessionComparison(repository, executions, prescriptions, plans),
                plans = plans,
                sessionLinks = LinkImportedActivityToSession(
                    plans,
                    repository,
                    executions,
                    prescriptions,
                    RaceEventRepository(database),
                ),
                studio = studioController(context),
            )
        }
            .isInstanceOf(IllegalStateException::class.java)
    }

    private fun viewModel(
        activityId: String,
        mapRenderer: MapBackgroundRenderer = FakeMapBackgroundRenderer(),
        coordinator: StoryExportCoordinator = FakeStoryExportCoordinator(),
        failures: StoryExportFailureStore = StoryExportFailureStore(
            ApplicationProvider.getApplicationContext(),
        ),
        intro: StoryIntroStore = StoryIntroStore(ApplicationProvider.getApplicationContext()),
        artPngExporter: ArtPngExporter = FakeArtPngExporter(),
        filmExporter: com.meucoach.app.story.PhotoStoryExporter = FakePhotoStoryExporter(),
        filmCoordinator: PhotoFilmExportCoordinator = FakePhotoFilmCoordinator(),
        artStore: ArtRecipeStore = ArtRecipeStore(ApplicationProvider.getApplicationContext()),
        photoStore: com.meucoach.app.story.ArtPhotoStore? = null,
        photoImporter: com.meucoach.app.story.ArtPhotoImporter? = null,
        photoLoader: com.meucoach.app.story.ArtPhotoLoader? = null,
        firstRunTips: com.meucoach.app.firstrun.FirstRunTipStore? = null,
        timeProvider: com.meucoach.app.time.TimeProvider = FakeTimeProvider(),
        gradeWorkout: GradeWorkoutUseCase? = null,
    ): ActivityDetailViewModel {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // One store per test so photo state never leaks between cases; the files
        // directory is cleared in setUp only for the default store, so tests that
        // pass their own store clear it explicitly.
        val resolvedPhotoStore = photoStore ?: com.meucoach.app.story.ArtPhotoStore(context)
        return ActivityDetailViewModel(
            savedStateHandle = SavedStateHandle(
                mapOf(ActivityDetailViewModel.ARG_ACTIVITY_ID to activityId),
            ),
            repository = repository,
            profileRepository = profiles,
            timeProvider = timeProvider,
            comparisons = GetSessionComparison(repository, executions, prescriptions, plans),
            plans = plans,
            sessionLinks = LinkImportedActivityToSession(
                plans,
                repository,
                executions,
                prescriptions,
                RaceEventRepository(database),
            ),
            studio = studioController(
                context = context,
                mapRenderer = mapRenderer,
                coordinator = coordinator,
                failures = failures,
                intro = intro,
                artStore = artStore,
                photoStore = resolvedPhotoStore,
                photoImporter = photoImporter,
                photoLoader = photoLoader,
                artPngExporter = artPngExporter,
                filmExporter = filmExporter,
                filmCoordinator = filmCoordinator,
            ),
            firstRunTips = firstRunTips,
            gradeWorkout = gradeWorkout,
        )
    }

    private fun studioController(
        context: Context,
        mapRenderer: MapBackgroundRenderer = FakeMapBackgroundRenderer(),
        coordinator: StoryExportCoordinator = FakeStoryExportCoordinator(),
        failures: StoryExportFailureStore = StoryExportFailureStore(context),
        intro: StoryIntroStore = StoryIntroStore(context),
        artStore: ArtRecipeStore = ArtRecipeStore(context),
        photoStore: com.meucoach.app.story.ArtPhotoStore? = null,
        photoImporter: com.meucoach.app.story.ArtPhotoImporter? = null,
        photoLoader: com.meucoach.app.story.ArtPhotoLoader? = null,
        artPngExporter: ArtPngExporter = FakeArtPngExporter(),
        filmExporter: com.meucoach.app.story.PhotoStoryExporter = FakePhotoStoryExporter(),
        filmCoordinator: PhotoFilmExportCoordinator = FakePhotoFilmCoordinator(),
    ): StoryStudioController {
        val resolvedPhotoStore = photoStore ?: com.meucoach.app.story.ArtPhotoStore(context)
        return StoryStudioController(
            exportDeps = StoryStudioExportDeps(
                sessions = StorySessionResolver(plans),
                mapRenderer = mapRenderer,
                storyCoordinator = coordinator,
                storyFailures = failures,
                storyRecipe = StoryRecipeStore(context),
                storyIntro = intro,
            ),
            artDeps = StoryStudioArtDeps(
                artRecipeStore = artStore,
                artPhotoStore = resolvedPhotoStore,
                artPhotoImporter = photoImporter
                    ?: com.meucoach.app.story.ArtPhotoImporter(context, resolvedPhotoStore),
                artPhotoLoader = photoLoader ?: com.meucoach.app.story.ArtPhotoLoader(resolvedPhotoStore),
                artPngExporter = artPngExporter,
                photoStoryExporter = filmExporter,
            ),
            photoFilmDeps = PhotoFilmExportDeps(
                coordinator = filmCoordinator,
                failures = PhotoFilmExportFailureStore(context),
                artRecipeStore = artStore,
            ),
            appContext = context,
            profilePhotos = com.meucoach.app.profile.ProfilePhotoStore(context),
        )
    }

    @Test
    fun `forwards the selected map style to the renderer`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val renderer = FakeMapBackgroundRenderer()
            val viewModel = viewModel("activity-1", renderer)
            viewModel.uiState.first { !it.isLoading }

            viewModel.selectStoryMapStyle(StoryMapStyle.TERRAIN)
            viewModel.generateStory(testPalette())
            viewModel.uiState.first { it.storyExport is StoryExportUiState.Generating }

            assertThat(renderer.style).isEqualTo(StoryMapStyle.TERRAIN)
        }
    }

    @Test
    fun `selects the story route stroke`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.selectStoryRouteStroke(StoryRouteStroke.DASHED)

            assertThat(viewModel.uiState.value.storyStudio.recipe.routeStroke)
                .isEqualTo(StoryRouteStroke.DASHED)
        }
    }

    @Test
    fun `preset selection keeps the story route stroke`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }
            viewModel.selectStoryRouteStroke(StoryRouteStroke.NEON)

            viewModel.selectStoryPreset(StoryPreset.PERFORMANCE)

            assertThat(viewModel.uiState.value.storyStudio.recipe.routeStroke)
                .isEqualTo(StoryRouteStroke.NEON)
        }
    }

    @Test
    fun `dismisses the one-time map notice`() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            context.getSharedPreferences("meucoach_story_intro", Context.MODE_PRIVATE)
                .edit().clear().commit()
            repository.saveImportedActivity(gpsActivity(), "sha")
            val intro = StoryIntroStore(context)
            val viewModel = viewModel("activity-1", intro = intro)
            val initial = viewModel.uiState.first { !it.isLoading }
            assertThat(initial.storyIntroSeen).isFalse()

            viewModel.dismissStoryIntro()

            assertThat(viewModel.uiState.value.storyIntroSeen).isTrue()
            assertThat(intro.seen()).isTrue()
        }
    }

    @Test
    fun `keeps the story verdict in the plan while the detail reading uses insights`() {
        runBlocking {
            profiles.saveProfile(
                AthleteProfile(
                    id = "athlete-1",
                    birthDate = java.time.LocalDate.of(1988, 1, 1),
                    sex = Sex.MALE,
                    lactateThresholdHeartRate = 180,
                    timezone = "America/Sao_Paulo",
                    name = "Rafael",
                ),
            )
            repository.saveImportedActivity(
                gpsActivity().let { activity ->
                    activity.copy(samples = activity.samples.map { it.copy(speedMps = 3.0) })
                },
                "sha",
            )
            saveEasyPlan()
            val state = viewModel("activity-1").uiState.first { !it.isLoading }

            assertThat(state.storyStudio.plan?.verdict).isNotNull
            assertThat(state.storyStudio.plan?.verdict?.headline).isNotBlank()
            assertThat(state.insights.map { it.ruleId }).contains(ActivityInsightRules.PACING)
        }
    }

    @Test
    fun `reports missing gps when generating a story`() {
        runBlocking {
            repository.saveImportedActivity(importedActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.generateStory(testPalette())
            val state = viewModel.uiState.first { it.storyExport is StoryExportUiState.Error }

            assertThat((state.storyExport as StoryExportUiState.Error).message)
                .contains("rota GPS")
        }
    }

    @Test
    fun `builds the studio plan when the activity loads`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val state = viewModel("activity-1").uiState.first { !it.isLoading }

            assertThat(state.storyStudio.plan?.splits).isNotEmpty()
            assertThat(state.storyStudio.plan?.distanceKm).isGreaterThan(0.0)
            assertThat(state.storyStudio.recipe).isEqualTo(StoryRecipe())
        }
    }

    @Test
    fun `disables extras that the activity does not measure`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val studio = viewModel("activity-1").uiState.first { !it.isLoading }.storyStudio

            val heartRate = studio.extras.first { it.extra == StoryExtra.AVG_HR }
            val cadence = studio.extras.first { it.extra == StoryExtra.CADENCE }

            assertThat(heartRate.isAvailable).isTrue()
            assertThat(cadence.isAvailable).isFalse()
            assertThat(cadence.reason).isEqualTo("sem cadência")
        }
    }

    @Test
    fun `opens and closes the studio without losing the recipe`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.openStoryStudio()
            viewModel.toggleStoryExtra(StoryExtra.AVG_HR)
            assertThat(viewModel.uiState.value.storyStudio.isOpen).isTrue()

            viewModel.closeStoryStudio()

            assertThat(viewModel.uiState.value.storyStudio.isOpen).isFalse()
            assertThat(viewModel.uiState.value.storyStudio.recipe.extras).containsExactly(StoryExtra.AVG_HR)
        }
    }

    @Test
    fun `opening the studio drops extras this activity cannot show`() {
        runBlocking {
            StoryRecipeStore(ApplicationProvider.getApplicationContext()).save(
                StoryRecipe(extras = listOf(StoryExtra.AVG_HR, StoryExtra.CADENCE)),
            )
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.openStoryStudio()

            assertThat(viewModel.uiState.value.storyStudio.recipe.extras)
                .containsExactly(StoryExtra.AVG_HR)
        }
    }

    @Test
    fun `save as default can be turned back on`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.setStorySaveAsDefault(false)
            viewModel.setStorySaveAsDefault(true)

            assertThat(viewModel.uiState.value.storyStudio.saveAsDefault).isTrue()
        }
    }

    @Test
    fun `art recipe starts at the documented defaults`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val studio = viewModel("activity-1").uiState.first { !it.isLoading }.storyStudio

            assertThat(studio.artRecipe).isEqualTo(ArtRecipe())
            assertThat(studio.artSaveAsDefault).isTrue()
        }
    }

    @Test
    fun `selects art format colors and font`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.selectArtFormat(ArtFormat.SQUARE)
            viewModel.selectArtTextColor(ArtColor.CYAN)
            viewModel.selectArtRouteColor(ArtColor.CORAL)
            viewModel.selectArtRouteStroke(StoryRouteStroke.DOTTED)
            viewModel.selectArtFont(ArtFont.ANTON)

            val recipe = viewModel.uiState.value.storyStudio.artRecipe
            assertThat(recipe.format).isEqualTo(ArtFormat.SQUARE)
            assertThat(recipe.textColor).isEqualTo(ArtColor.CYAN)
            assertThat(recipe.routeColor).isEqualTo(ArtColor.CORAL)
            assertThat(recipe.routeStroke).isEqualTo(StoryRouteStroke.DOTTED)
            assertThat(recipe.font).isEqualTo(ArtFont.ANTON)
            assertThat(recipe.extras).isEmpty()
        }
    }

    @Test
    fun `toggles art extras and ignores a third tap`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.toggleArtExtra(StoryExtra.DATE)
            viewModel.toggleArtExtra(StoryExtra.AVG_HR)
            viewModel.toggleArtExtra(StoryExtra.CADENCE)

            assertThat(viewModel.uiState.value.storyStudio.artRecipe.extras)
                .containsExactly(StoryExtra.DATE, StoryExtra.AVG_HR)
        }
    }

    @Test
    fun `art toggle ignores video-only and unavailable extras`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.toggleArtExtra(StoryExtra.MAX_HR)
            viewModel.toggleArtExtra(StoryExtra.CADENCE)
            viewModel.toggleArtExtra(StoryExtra.FASTEST_KM)

            assertThat(viewModel.uiState.value.storyStudio.artRecipe.extras).isEmpty()
        }
    }

    @Test
    fun `resetting the art recipe returns to the defaults`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.selectArtFormat(ArtFormat.SQUARE)
            viewModel.selectArtFont(ArtFont.ANTON)
            viewModel.resetArtRecipe()

            assertThat(viewModel.uiState.value.storyStudio.artRecipe).isEqualTo(ArtRecipe())
        }
    }

    @Test
    fun `loads the saved art recipe into the studio`() {
        runBlocking {
            ArtRecipeStore(ApplicationProvider.getApplicationContext()).save(
                ArtRecipe(format = ArtFormat.SQUARE, font = ArtFont.ANTON),
            )
            repository.saveImportedActivity(gpsActivity(), "sha")

            val studio = viewModel("activity-1").uiState.first { !it.isLoading }.storyStudio

            assertThat(studio.artRecipe.format).isEqualTo(ArtFormat.SQUARE)
            assertThat(studio.artRecipe.font).isEqualTo(ArtFont.ANTON)
        }
    }

    @Test
    fun `exporting the art persists the recipe when the switch is on`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val artStore = ArtRecipeStore(ApplicationProvider.getApplicationContext())
            val viewModel = viewModel("activity-1", artStore = artStore)
            viewModel.uiState.first { !it.isLoading }
            viewModel.selectArtFont(ArtFont.ANTON)

            viewModel.saveArtPng()

            assertThat(artStore.load().font).isEqualTo(ArtFont.ANTON)
        }
    }

    @Test
    fun `exporting the art does not persist when the user declines`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val artStore = ArtRecipeStore(ApplicationProvider.getApplicationContext())
            val viewModel = viewModel("activity-1", artStore = artStore)
            viewModel.uiState.first { !it.isLoading }
            viewModel.setArtSaveAsDefault(false)
            viewModel.selectArtFont(ArtFont.ANTON)

            viewModel.saveArtPng()

            assertThat(artStore.load()).isEqualTo(ArtRecipe())
        }
    }

    @Test
    fun `resetting the art recipe clears the saved default`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val artStore = ArtRecipeStore(ApplicationProvider.getApplicationContext())
            artStore.save(ArtRecipe(font = ArtFont.ANTON))
            val viewModel = viewModel("activity-1", artStore = artStore)
            viewModel.uiState.first { !it.isLoading }

            viewModel.resetArtRecipe()

            assertThat(artStore.load()).isEqualTo(ArtRecipe())
            assertThat(viewModel.uiState.value.storyStudio.artRecipe).isEqualTo(ArtRecipe())
        }
    }

    @Test
    fun `art save as default can be turned back on`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.setArtSaveAsDefault(false)
            viewModel.setArtSaveAsDefault(true)

            assertThat(viewModel.uiState.value.storyStudio.artSaveAsDefault).isTrue()
        }
    }

    @Test
    fun `sharing the art publishes for the share sheet`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val exporter = FakeArtPngExporter()
            val viewModel = viewModel("activity-1", artPngExporter = exporter)
            viewModel.uiState.first { !it.isLoading }

            viewModel.shareArt()

            val export = viewModel.uiState.value.storyStudio.artExport
            assertThat(export).isInstanceOf(ArtExportUiState.Done::class.java)
            val done = export as ArtExportUiState.Done
            assertThat(done.forShare).isTrue()
            assertThat(done.savedToGallery).isTrue()
            assertThat(exporter.exports.single().first).isTrue()
        }
    }

    @Test
    fun `saving the art publishes without the share sheet`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val exporter = FakeArtPngExporter()
            val viewModel = viewModel("activity-1", artPngExporter = exporter)
            viewModel.uiState.first { !it.isLoading }

            viewModel.saveArtPng()

            val done = viewModel.uiState.value.storyStudio.artExport as ArtExportUiState.Done
            assertThat(done.forShare).isFalse()
            assertThat(exporter.exports.single().first).isFalse()
        }
    }

    @Test
    fun `an art failure comes back with the friendly copy and retry re-runs the same target`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val exporter = FakeArtPngExporter()
            val viewModel = viewModel("activity-1", artPngExporter = exporter)
            viewModel.uiState.first { !it.isLoading }

            exporter.result = ArtPngExport.Failure("Permission denied")
            viewModel.saveArtPng()

            val error = viewModel.uiState.value.storyStudio.artExport as ArtExportUiState.Error
            assertThat(error.message).isEqualTo(com.meucoach.app.story.StoryMessages.ART_EXPORT_FAILED)

            exporter.result = ArtPngExport.Published(
                uri = android.net.Uri.parse("content://media/external/images/2"),
                savedToGallery = true,
                reused = false,
            )
            viewModel.retryArtExport()

            val done = viewModel.uiState.value.storyStudio.artExport as ArtExportUiState.Done
            assertThat(done.forShare).isFalse()
            assertThat(exporter.exports).hasSize(2)
        }
    }

    @Test
    fun `a consumed art share does not stay in the state`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.shareArt()
            assertThat(viewModel.uiState.value.storyStudio.artExport).isInstanceOf(ArtExportUiState.Done::class.java)

            viewModel.consumeArtShare()

            assertThat(viewModel.uiState.value.storyStudio.artExport).isEqualTo(ArtExportUiState.Idle)
        }
    }

    @Test
    fun `an export whose recipe changed is discarded instead of shared`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val exporter = FakeArtPngExporter()
            val gate = CompletableDeferred<Unit>()
            exporter.gate = gate
            val viewModel = viewModel("activity-1", artPngExporter = exporter)
            viewModel.uiState.first { !it.isLoading }

            viewModel.shareArt()
            assertThat(viewModel.uiState.value.storyStudio.artExport)
                .isEqualTo(ArtExportUiState.Exporting(forShare = true))

            viewModel.selectArtTextColor(ArtColor.CYAN)
            gate.complete(Unit)

            assertThat(viewModel.uiState.value.storyStudio.artExport).isEqualTo(ArtExportUiState.Stale)
        }
    }

    @Test
    fun `an unchanged export still completes normally`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val exporter = FakeArtPngExporter()
            val gate = CompletableDeferred<Unit>()
            exporter.gate = gate
            val viewModel = viewModel("activity-1", artPngExporter = exporter)
            viewModel.uiState.first { !it.isLoading }

            viewModel.shareArt()
            gate.complete(Unit)

            val done = viewModel.uiState.value.storyStudio.artExport as ArtExportUiState.Done
            assertThat(done.forShare).isTrue()
            assertThat(exporter.exports.single().second).isEqualTo(ArtRecipe())
        }
    }

    @Test
    fun `editing the art clears a previous confirmation`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.saveArtPng()
            assertThat(viewModel.uiState.value.storyStudio.artExport).isInstanceOf(ArtExportUiState.Done::class.java)

            viewModel.selectArtFont(ArtFont.ANTON)

            assertThat(viewModel.uiState.value.storyStudio.artExport).isEqualTo(ArtExportUiState.Idle)
        }
    }

    @Test
    fun `editing the art clears a previous error`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val exporter = FakeArtPngExporter()
            exporter.result = ArtPngExport.Failure("qualquer coisa")
            val viewModel = viewModel("activity-1", artPngExporter = exporter)
            viewModel.uiState.first { !it.isLoading }

            viewModel.saveArtPng()
            assertThat(viewModel.uiState.value.storyStudio.artExport).isInstanceOf(ArtExportUiState.Error::class.java)

            viewModel.selectArtTextColor(ArtColor.CYAN)

            assertThat(viewModel.uiState.value.storyStudio.artExport).isEqualTo(ArtExportUiState.Idle)
        }
    }

    @Test
    fun `tapping the same art value does not clear the confirmation`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.saveArtPng()
            viewModel.selectArtTextColor(ArtColor.WHITE)

            assertThat(viewModel.uiState.value.storyStudio.artExport).isInstanceOf(ArtExportUiState.Done::class.java)
        }
    }

    @Test
    fun `toggles an available extra and marks the recipe custom`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.toggleStoryExtra(StoryExtra.AVG_HR)

            val recipe = viewModel.uiState.value.storyStudio.recipe
            assertThat(recipe.extras).containsExactly(StoryExtra.AVG_HR)
            assertThat(recipe.preset).isEqualTo(StoryPreset.CUSTOM)
        }
    }

    @Test
    fun `blocks a third extra and unavailable extras`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.toggleStoryExtra(StoryExtra.AVG_HR)
            viewModel.toggleStoryExtra(StoryExtra.DATE)
            viewModel.toggleStoryExtra(StoryExtra.MAX_HR)
            viewModel.toggleStoryExtra(StoryExtra.CADENCE)

            val recipe = viewModel.uiState.value.storyStudio.recipe
            assertThat(recipe.extras).containsExactly(StoryExtra.AVG_HR, StoryExtra.DATE)
        }
    }

    @Test
    fun `a preset only turns on the extras this activity has`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.selectStoryPreset(StoryPreset.PHYSIOLOGICAL)

            val recipe = viewModel.uiState.value.storyStudio.recipe
            assertThat(recipe.preset).isEqualTo(StoryPreset.PHYSIOLOGICAL)
            assertThat(recipe.extras).containsExactly(StoryExtra.AVG_HR)
        }
    }

    @Test
    fun `story plan carries the activity local date`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val state = viewModel("activity-1").uiState.first { !it.isLoading }

            assertThat(state.activity?.localDate).isNotNull()
            assertThat(state.storyStudio.plan?.localDate).isEqualTo(state.activity?.localDate)
        }
    }

    @Test
    fun `changing the duration rebuilds the timeline`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.selectStoryDuration(StoryDuration.SEC_45)
            val plan = viewModel.uiState.first { it.storyStudio.plan?.durationSec == 45f }.storyStudio.plan

            assertThat(plan?.durationSec).isEqualTo(45f)
        }
    }

    @Test
    fun `changing the duration reuses the story invariants`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            val before = viewModel.uiState.first { !it.isLoading && it.storyStudio.plan != null }
                .storyStudio.plan!!

            viewModel.selectStoryDuration(StoryDuration.SEC_45)
            val after = withTimeout(5_000) {
                viewModel.uiState.first { it.storyStudio.plan?.durationSec == 45f }.storyStudio.plan!!
            }

            assertThat(after.durationSec).isEqualTo(45f)
            assertThat(after.segments).isNotEqualTo(before.segments)
            assertThat(after.route).isSameAs(before.route)
            assertThat(after.allSplits).isSameAs(before.allSplits)
            assertThat(after.verdict).isSameAs(before.verdict)
            assertThat(after.zoneRuns).isSameAs(before.zoneRuns)
        }
    }

    @Test
    fun `ignores the satellite style outside the mvp`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.selectStoryMapStyle(StoryMapStyle.SATELLITE)

            assertThat(viewModel.uiState.value.storyStudio.recipe.mapStyle)
                .isEqualTo(StoryMapStyle.MEUCOACH_DARK)
        }
    }

    @Test
    @Suppress("DEPRECATION")
    fun `migrates a saved satellite recipe to the dark style on load`() {
        runBlocking {
            StoryRecipeStore(ApplicationProvider.getApplicationContext())
                .save(StoryRecipe(mapStyle = StoryMapStyle.SATELLITE))
            repository.saveImportedActivity(gpsActivity(), "sha")

            val state = viewModel("activity-1").uiState.first { !it.isLoading }

            assertThat(state.storyStudio.recipe.mapStyle).isEqualTo(StoryMapStyle.MEUCOACH_DARK)
        }
    }

    @Test
    fun `loads the saved recipe into the studio`() {
        runBlocking {
            val saved = StoryRecipe(
                preset = StoryPreset.COMPLETE,
                extras = listOf(StoryExtra.DATE),
                duration = StoryDuration.SEC_30,
                mapStyle = StoryMapStyle.MEUCOACH_LIGHT,
            )
            StoryRecipeStore(ApplicationProvider.getApplicationContext()).save(saved)
            repository.saveImportedActivity(gpsActivity(), "sha")

            val state = viewModel("activity-1").uiState.first { !it.isLoading }

            assertThat(state.storyStudio.recipe).isEqualTo(saved)
            assertThat(state.storyStudio.plan?.durationSec).isEqualTo(30f)
        }
    }

    @Test
    fun `resetting the recipe clears the saved default`() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val store = StoryRecipeStore(context)
            store.save(StoryRecipe(duration = StoryDuration.SEC_30, mapStyle = StoryMapStyle.MEUCOACH_LIGHT))
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.resetStoryRecipe()

            assertThat(viewModel.uiState.value.storyStudio.recipe).isEqualTo(StoryRecipe())
            assertThat(store.load()).isEqualTo(StoryRecipe())
        }
    }

    @Test
    fun `generating saves the recipe as the new default`() {
        runBlocking {
            val store = StoryRecipeStore(ApplicationProvider.getApplicationContext())
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.toggleStoryExtra(StoryExtra.AVG_HR)
            viewModel.generateStory(testPalette())
            viewModel.uiState.first { it.storyExport is StoryExportUiState.Generating }

            assertThat(store.load().extras).containsExactly(StoryExtra.AVG_HR)
        }
    }

    @Test
    fun `generating does not save when the user declines`() {
        runBlocking {
            val store = StoryRecipeStore(ApplicationProvider.getApplicationContext())
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.setStorySaveAsDefault(false)
            viewModel.toggleStoryExtra(StoryExtra.AVG_HR)
            viewModel.generateStory(testPalette())
            viewModel.uiState.first { it.storyExport is StoryExportUiState.Generating }

            assertThat(store.load()).isEqualTo(StoryRecipe())
        }
    }

    @Test
    fun `stamps the story with the planned session verdict`() {
        runBlocking {
            profiles.saveProfile(
                AthleteProfile(
                    id = "athlete-1",
                    birthDate = java.time.LocalDate.of(1988, 1, 1),
                    sex = Sex.MALE,
                    lactateThresholdHeartRate = 180,
                    timezone = "America/Sao_Paulo",
                ),
            )
            repository.saveImportedActivity(gpsActivity(), "sha")
            saveEasyPlan()
            val plan = viewModel("activity-1").uiState.first { !it.isLoading }.storyStudio.plan

            assertThat(plan?.verdict).isNotNull()
            assertThat(plan?.verdict?.tone).isNotNull()
            assertThat(plan?.verdict?.coachLine).isNotBlank()
            assertThat(plan?.splits?.map { it.verdict }).doesNotContainNull()
            assertThat(plan?.zoneRuns).isNotEmpty()
        }
    }

    @Test
    fun `free run on a planned day has no target verdict`() {
        runBlocking {
            profiles.saveProfile(
                AthleteProfile(
                    id = "athlete-1",
                    birthDate = java.time.LocalDate.of(1988, 1, 1),
                    sex = Sex.MALE,
                    lactateThresholdHeartRate = 180,
                    timezone = "America/Sao_Paulo",
                ),
            )
            repository.saveImportedActivity(gpsActivity(), "sha")
            saveEasyPlan(activityId = null)
            val plan = viewModel("activity-1").uiState.first { !it.isLoading }.storyStudio.plan

            assertThat(plan?.verdict?.tone).isNull()
            assertThat(plan?.verdict?.coachLine).isEqualTo("Cada corrida conta.")
            assertThat(plan?.splits?.map { it.verdict }).containsOnlyNulls()
        }
    }

    @Test
    fun `keeps the story positive when there is no plan`() {
        runBlocking {
            profiles.saveProfile(
                AthleteProfile(
                    id = "athlete-1",
                    birthDate = java.time.LocalDate.of(1988, 1, 1),
                    sex = Sex.MALE,
                    lactateThresholdHeartRate = 180,
                    timezone = "America/Sao_Paulo",
                ),
            )
            repository.saveImportedActivity(gpsActivity(), "sha")
            val plan = viewModel("activity-1").uiState.first { !it.isLoading }.storyStudio.plan

            assertThat(plan?.verdict?.tone).isNull()
            assertThat(plan?.verdict?.coachLine).isEqualTo("Cada corrida conta.")
            assertThat(plan?.splits?.map { it.verdict }).containsOnlyNulls()
        }
    }

    @Test
    fun `renders the map for the story frame size`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val renderer = FakeMapBackgroundRenderer()
            val viewModel = viewModel("activity-1", renderer)
            viewModel.uiState.first { !it.isLoading }

            viewModel.generateStory(testPalette())
            viewModel.uiState.first { it.storyExport is StoryExportUiState.Generating }

            assertThat(renderer.width).isEqualTo(StoryVideoExporter.mapWidth())
            assertThat(renderer.height).isEqualTo(StoryVideoExporter.mapHeight())
            assertThat(renderer.bounds).isEqualTo(
                BoundingBox(
                    minLat = -5.790,
                    maxLat = -5.772,
                    minLon = -35.210,
                    maxLon = -35.210,
                ),
            )
        }
    }

    @Test
    fun `reports a map failure instead of exporting without the map`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel(
                "activity-1",
                FakeMapBackgroundRenderer(error = IllegalStateException("offline")),
            )
            viewModel.uiState.first { !it.isLoading }

            viewModel.generateStory(testPalette())
            val state = viewModel.uiState.first { it.storyExport is StoryExportUiState.Error }

            assertThat((state.storyExport as StoryExportUiState.Error).message)
                .contains("mapa")
        }
    }

    @Test
    fun `chase camera opens the live replay instead of the worker`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val coordinator = FakeStoryExportCoordinator()
            val viewModel = viewModel("activity-1", coordinator = coordinator)
            viewModel.uiState.first { !it.isLoading && it.storyStudio.plan != null }

            viewModel.selectStoryCamera(StoryCameraMode.CHASE)
            viewModel.generateStory(testPalette())
            val request = viewModel.replayRequest.first { it != null }!!

            assertThat(request.activityId).isEqualTo("activity-1")
            assertThat(
                request.palette,
            ).isEqualTo(com.meucoach.app.story.StoryPaletteCodec.encode(testPalette()).toList())
            assertThat(coordinator.startedActivityId).isNull()
            assertThat(viewModel.uiState.value.storyStudio.isOpen).isFalse()
        }
    }

    @Test
    fun `switching to chase raises a short duration and rebuilds the timeline`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading && it.storyStudio.plan != null }

            viewModel.selectStoryDuration(StoryDuration.SEC_15)
            viewModel.uiState.first { it.storyStudio.plan?.durationSec == 15f }
            viewModel.selectStoryCamera(StoryCameraMode.CHASE)

            val state = viewModel.uiState.first {
                it.storyStudio.recipe.camera == StoryCameraMode.CHASE &&
                    it.storyStudio.plan?.durationSec == 45f
            }
            assertThat(state.storyStudio.recipe.duration).isEqualTo(StoryDuration.SEC_45)
        }
    }

    @Test
    fun `switching a long run to chase uses the sixty second floor`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity().copy(distanceM = 10_000.0), "sha")
        val viewModel = viewModel("activity-1")
        viewModel.uiState.first { !it.isLoading && it.storyStudio.plan != null }
        viewModel.selectStoryDuration(StoryDuration.SEC_15)
        withTimeout(5_000) { viewModel.uiState.first { it.storyStudio.plan?.durationSec == 15f } }

        viewModel.selectStoryCamera(StoryCameraMode.CHASE)

        val state = withTimeout(5_000) {
            viewModel.uiState.first {
                it.storyStudio.recipe.camera == StoryCameraMode.CHASE &&
                    it.storyStudio.plan?.durationSec == 60f
            }
        }
        assertThat(state.storyStudio.recipe.duration).isEqualTo(StoryDuration.SEC_60)
        assertThat(state.storyStudio.recipe.targetDurationSec(10.0)).isEqualTo(60)
    }

    @Test
    fun `opening a saved chase recipe applies the long run floor`() = runBlocking<Unit> {
        StoryRecipeStore(ApplicationProvider.getApplicationContext()).save(
            StoryRecipe(camera = StoryCameraMode.CHASE, duration = StoryDuration.SEC_15),
        )
        repository.saveImportedActivity(gpsActivity().copy(distanceM = 11_000.0), "sha")

        val state = withTimeout(5_000) {
            viewModel("activity-1").uiState.first { !it.isLoading }
        }

        assertThat(state.storyStudio.recipe.camera).isEqualTo(StoryCameraMode.CHASE)
        assertThat(state.storyStudio.recipe.duration).isEqualTo(StoryDuration.SEC_60)
        assertThat(state.storyStudio.recipe.targetDurationSec(11.0)).isEqualTo(60)
    }

    @Test
    fun `chase rejects frantic durations and forty five on long runs`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity().copy(distanceM = 12_000.0), "sha")
        val viewModel = viewModel("activity-1")
        viewModel.uiState.first { !it.isLoading && it.storyStudio.plan != null }
        viewModel.selectStoryDuration(StoryDuration.SEC_15)
        assertThat(viewModel.uiState.value.storyStudio.recipe.duration).isEqualTo(StoryDuration.SEC_15)

        viewModel.selectStoryCamera(StoryCameraMode.CHASE)
        assertThat(viewModel.uiState.value.storyStudio.recipe.duration).isEqualTo(StoryDuration.SEC_60)

        viewModel.selectStoryDuration(StoryDuration.SEC_15)
        viewModel.selectStoryDuration(StoryDuration.SEC_30)
        viewModel.selectStoryDuration(StoryDuration.SEC_45)
        assertThat(viewModel.uiState.value.storyStudio.recipe.duration).isEqualTo(StoryDuration.SEC_60)

        viewModel.selectStoryDuration(StoryDuration.AUTO)
        assertThat(viewModel.uiState.value.storyStudio.recipe.duration).isEqualTo(StoryDuration.AUTO)
        assertThat(viewModel.uiState.value.storyStudio.recipe.targetDurationSec(12.0)).isEqualTo(60)
    }

    @Test
    fun `camera switches with the same effective duration reuse the current plan`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val viewModel = viewModel("activity-1")
        viewModel.uiState.first { !it.isLoading && it.storyStudio.plan != null }
        viewModel.selectStoryDuration(StoryDuration.SEC_45)
        val fortyFive = withTimeout(5_000) {
            viewModel.uiState.first { it.storyStudio.plan?.durationSec == 45f }
        }

        viewModel.selectStoryCamera(StoryCameraMode.CHASE)

        val planAfterChase = viewModel.uiState.value.storyStudio.plan
        assertThat(planAfterChase).isSameAs(fortyFive.storyStudio.plan)
        assertThat(viewModel.uiState.value.storyStudio.recipe.duration).isEqualTo(StoryDuration.SEC_45)

        viewModel.selectStoryCamera(StoryCameraMode.AERIAL)

        assertThat(viewModel.uiState.value.storyStudio.plan).isSameAs(fortyFive.storyStudio.plan)
    }

    @Test
    fun `rapid duration taps end on the last choice`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val viewModel = viewModel("activity-1")
        viewModel.uiState.first { !it.isLoading && it.storyStudio.plan != null }

        viewModel.selectStoryDuration(StoryDuration.SEC_30)
        viewModel.selectStoryDuration(StoryDuration.SEC_45)
        viewModel.selectStoryDuration(StoryDuration.SEC_60)
        viewModel.selectStoryDuration(StoryDuration.SEC_30)

        val state = withTimeout(5_000) {
            viewModel.uiState.first {
                it.storyStudio.recipe.duration == StoryDuration.SEC_30 &&
                    it.storyStudio.plan?.durationSec == 30f
            }
        }
        assertThat(state.storyStudio.plan?.durationSec).isEqualTo(30f)
    }

    @Test
    fun `a failing WorkManager observer does not break the detail screen`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val coordinator = FakeStoryExportCoordinator(
            observeError = IllegalStateException("workmanager off"),
        )
        val viewModel = viewModel("activity-1", coordinator = coordinator)

        val state = withTimeout(5_000) { viewModel.uiState.first { !it.isLoading } }

        assertThat(state.activity?.id).isEqualTo("activity-1")
        assertThat(state.loadError).isNull()
    }

    @Test
    fun `a successful live replay becomes the same done card as the worker`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.onReplayResult(
                Activity.RESULT_OK,
                Intent()
                    .putExtra(StoryReplayContract.RESULT_VIDEO_URI, "content://video/1")
                    .putExtra(StoryReplayContract.RESULT_SAVED_TO_GALLERY, true)
                    .putExtra(StoryReplayContract.RESULT_COVER_URI, "content://cover/1"),
            )

            val done = viewModel.uiState.value.storyExport as StoryExportUiState.Done
            assertThat(done.uri.toString()).isEqualTo("content://video/1")
            assertThat(done.savedToGallery).isTrue()
            assertThat(done.coverUri.toString()).isEqualTo("content://cover/1")
        }
    }

    @Test
    fun `a cancelled live replay is silent and an error stays visible`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.onReplayResult(Activity.RESULT_CANCELED, null)
            assertThat(viewModel.uiState.value.storyExport).isEqualTo(StoryExportUiState.Idle)

            viewModel.onReplayResult(
                Activity.RESULT_CANCELED,
                Intent().putExtra(StoryReplayContract.RESULT_ERROR, "sem rede para o mapa"),
            )
            assertThat((viewModel.uiState.value.storyExport as StoryExportUiState.Error).message)
                .isEqualTo("sem rede para o mapa")
        }
    }

    @Test
    fun `generating hands the studio recipe and palette to the coordinator`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val coordinator = FakeStoryExportCoordinator()
            val viewModel = viewModel("activity-1", coordinator = coordinator)
            viewModel.uiState.first { !it.isLoading }

            viewModel.selectStoryDuration(StoryDuration.SEC_30)
            viewModel.selectStoryMapStyle(StoryMapStyle.TERRAIN)
            viewModel.toggleStoryExtra(StoryExtra.AVG_HR)
            viewModel.generateStory(testPalette())
            val generating = viewModel.uiState.first { it.storyExport is StoryExportUiState.Generating }

            assertThat(generating.storyExport)
                .isEqualTo(StoryExportUiState.Generating(progress = 0f))
            assertThat(coordinator.startedActivityId).isEqualTo("activity-1")
            assertThat(coordinator.startedPalette).isEqualTo(testPalette())
            assertThat(coordinator.startedMap).isNotNull()
            assertThat(coordinator.startedRecipe).isEqualTo(
                StoryRecipe(
                    preset = StoryPreset.CUSTOM,
                    extras = listOf(StoryExtra.AVG_HR),
                    duration = StoryDuration.SEC_30,
                    mapStyle = StoryMapStyle.TERRAIN,
                ),
            )
        }
    }

    @Test
    fun `reports a failure when the export cannot be staged`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val coordinator = FakeStoryExportCoordinator(
                startError = IllegalStateException("cache cheio"),
            )
            val viewModel = viewModel("activity-1", coordinator = coordinator)
            viewModel.uiState.first { !it.isLoading }

            viewModel.generateStory(testPalette())
            val state = viewModel.uiState.first { it.storyExport is StoryExportUiState.Error }

            assertThat((state.storyExport as StoryExportUiState.Error).message)
                .isEqualTo(com.meucoach.app.story.StoryMessages.EXPORT_FAILED)
                .doesNotContain("cache cheio")
        }
    }

    @Test
    fun `cancels the queued generation for real`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val coordinator = FakeStoryExportCoordinator()
            val viewModel = viewModel("activity-1", coordinator = coordinator)
            viewModel.uiState.first { !it.isLoading }

            viewModel.generateStory(testPalette())
            viewModel.uiState.first { it.storyExport is StoryExportUiState.Generating }
            viewModel.cancelStory()

            assertThat(coordinator.cancelledActivityId).isEqualTo("activity-1")
            assertThat(viewModel.uiState.value.storyExport).isEqualTo(StoryExportUiState.Idle)
        }
    }

    @Test
    fun `adopts running background progress into the generating state`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.applyWorkInfo(
                workInfo(
                    state = WorkInfo.State.RUNNING,
                    progress = workDataOf(
                        StoryExportWorker.KEY_PROGRESS to 0.42f,
                        StoryExportWorker.KEY_ETA_SEC to 12,
                    ),
                ),
            )

            val generating = viewModel.uiState.value.storyExport as StoryExportUiState.Generating
            assertThat(generating.progress).isEqualTo(0.42f)
            assertThat(generating.etaSec).isEqualTo(12)
        }
    }

    @Test
    fun `adopts a finished background export as done`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.applyWorkInfo(
                workInfo(
                    state = WorkInfo.State.SUCCEEDED,
                    outputData = workDataOf(
                        StoryExportWorker.KEY_VIDEO_URI to "content://media/external/video/media/42",
                        StoryExportWorker.KEY_SAVED_TO_GALLERY to true,
                        StoryExportWorker.KEY_COVER_URI to "content://media/external/images/media/43",
                        StoryExportWorker.KEY_POSTER_URI to "content://media/external/images/media/44",
                    ),
                ),
            )

            val done = viewModel.uiState.value.storyExport as StoryExportUiState.Done
            assertThat(done.uri.toString()).isEqualTo("content://media/external/video/media/42")
            assertThat(done.savedToGallery).isTrue()
            assertThat(done.coverUri.toString()).isEqualTo("content://media/external/images/media/43")
            assertThat(done.posterUri.toString()).isEqualTo("content://media/external/images/media/44")
        }
    }

    @Test
    fun `keeps the video when the background export has no poster`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.applyWorkInfo(
                workInfo(
                    state = WorkInfo.State.SUCCEEDED,
                    outputData = workDataOf(
                        StoryExportWorker.KEY_VIDEO_URI to "content://media/external/video/media/42",
                        StoryExportWorker.KEY_SAVED_TO_GALLERY to true,
                        StoryExportWorker.KEY_COVER_URI to "content://media/external/images/media/43",
                    ),
                ),
            )

            val done = viewModel.uiState.value.storyExport as StoryExportUiState.Done
            assertThat(done.posterUri).isNull()
        }
    }

    @Test
    fun `maps a background failure into the error state`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.applyWorkInfo(
                workInfo(
                    state = WorkInfo.State.RUNNING,
                    progress = workDataOf(StoryExportWorker.KEY_PROGRESS to 0.1f),
                ),
            )
            viewModel.applyWorkInfo(
                workInfo(
                    state = WorkInfo.State.FAILED,
                    outputData = workDataOf(
                        StoryExportWorker.KEY_ERROR to "Encoder sem buffer de entrada.",
                    ),
                ),
            )

            assertThat((viewModel.uiState.value.storyExport as StoryExportUiState.Error).message)
                .isEqualTo("Encoder sem buffer de entrada.")
        }
    }

    @Test
    fun `surfaces a failure stored by the worker when the work data is empty`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val failures = StoryExportFailureStore(ApplicationProvider.getApplicationContext())
            failures.save("activity-1", "Encoder sem buffer de entrada.")
            val viewModel = viewModel("activity-1", failures = failures)
            viewModel.uiState.first { !it.isLoading }

            viewModel.applyWorkInfo(workInfo(state = WorkInfo.State.FAILED))

            assertThat((viewModel.uiState.value.storyExport as StoryExportUiState.Error).message)
                .isEqualTo("Encoder sem buffer de entrada.")
        }
    }

    @Test
    fun `falls back to a generic message when no failure was stored`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.applyWorkInfo(workInfo(state = WorkInfo.State.FAILED))

            assertThat((viewModel.uiState.value.storyExport as StoryExportUiState.Error).message)
                .isEqualTo(com.meucoach.app.story.StoryMessages.EXPORT_FAILED)
        }
    }

    @Test
    fun `does not resurrect the card with a stale emission after cancel`() {
        runBlocking {
            repository.saveImportedActivity(gpsActivity(), "sha")
            val viewModel = viewModel("activity-1")
            viewModel.uiState.first { !it.isLoading }

            viewModel.applyWorkInfo(
                workInfo(
                    state = WorkInfo.State.RUNNING,
                    progress = workDataOf(StoryExportWorker.KEY_PROGRESS to 0.3f),
                ),
            )
            viewModel.cancelStory()
            viewModel.applyWorkInfo(
                workInfo(
                    state = WorkInfo.State.RUNNING,
                    progress = workDataOf(StoryExportWorker.KEY_PROGRESS to 0.4f),
                ),
            )

            assertThat(viewModel.uiState.value.storyExport).isEqualTo(StoryExportUiState.Idle)
        }
    }

    @Test
    fun `offers a session link candidate for a free run with a same-day planned session`() {
        runBlocking {
            repository.saveImportedActivity(importedActivity(), "sha")
            saveEasyPlan(activityId = null)

            val state = viewModel("activity-1", timeProvider = detailTimeProvider())
                .uiState
                .first { !it.isLoading }

            assertThat(state.comparison?.kind).isEqualTo(SessionComparisonKind.FREE_RUN)
            val candidate = requireNotNull(state.sessionLinkCandidate)
            assertThat(candidate.target.sessionDate).isEqualTo(LocalDate.parse("2026-10-24"))
            assertThat(candidate.target.title).isEqualTo("Fácil 40 min")
            assertThat(candidate.target.durationMin).isEqualTo(40)
            assertThat(candidate.evidence.activityId).isEqualTo("activity-1")
            assertThat(candidate.evidence.hasDistance).isTrue()
            assertThat(candidate.evidence.distanceM).isEqualTo(5_000.0)
            assertThat(candidate.evidence.averagePaceSecPerKm).isEqualTo(360.0)
            assertThat(candidate.otherSameDayRuns).isZero()
            assertThat(state.sessionLinkReceipt).isNull()
            assertThat(state.sessionLinkFeedback).isNull()
        }
    }

    @Test
    fun `does not offer a session link candidate without an eligible planned session`() {
        runBlocking {
            repository.saveImportedActivity(importedActivity(), "sha")

            val state = viewModel("activity-1", timeProvider = detailTimeProvider())
                .uiState
                .first { !it.isLoading }

            assertThat(state.comparison?.kind).isEqualTo(SessionComparisonKind.FREE_RUN)
            assertThat(state.sessionLinkCandidate).isNull()
        }
    }

    @Test
    fun `confirms the session link recalculates comparison and undoes it`() {
        runBlocking {
            repository.saveImportedActivity(importedActivity(), "sha")
            saveEasyPlan(activityId = null)
            val viewModel = viewModel("activity-1", timeProvider = detailTimeProvider())
            val before = viewModel.uiState.first { !it.isLoading }
            assertThat(before.sessionLinkCandidate).isNotNull()

            viewModel.confirmSessionLink()
            val linked = viewModel.uiState.first { it.sessionLinkReceipt != null }

            assertThat(linked.sessionLinkBusy).isFalse()
            assertThat(linked.sessionLinkCandidate).isNull()
            assertThat(linked.sessionLinkError).isNull()
            assertThat(linked.sessionLinkFeedback)
                .isEqualTo("Corrida vinculada ao treino “Fácil 40 min”.")
            assertThat(linked.sessionLinkReceipt?.sessionTitle).isEqualTo("Fácil 40 min")
            assertThat(linked.comparison?.kind).isEqualTo(SessionComparisonKind.LINKED)
            assertThat(linked.comparison?.plan?.title).isEqualTo("Fácil 40 min")
            val execution = executions.getForActivity("activity-1")
            assertThat(execution?.source).isEqualTo(ExecutionSource.ACTIVITY)
            val weekStart = LocalDate.parse("2026-10-24")
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val linkedSession = plans.getWeek(weekStart)!!.sessions.single()
            assertThat(linkedSession.status).isEqualTo(SessionStatus.DONE)
            assertThat(linkedSession.activityId).isEqualTo("activity-1")

            viewModel.undoSessionLink()
            val undone = viewModel.uiState.first {
                it.sessionLinkReceipt == null &&
                    it.sessionLinkFeedback == "Vínculo desfeito. A corrida voltou a ser treino livre."
            }

            assertThat(undone.sessionLinkBusy).isFalse()
            assertThat(undone.sessionLinkError).isNull()
            assertThat(undone.comparison?.kind).isEqualTo(SessionComparisonKind.FREE_RUN)
            assertThat(undone.sessionLinkCandidate).isNotNull()
            assertThat(executions.getForActivity("activity-1")).isNull()
            val restoredSession = plans.getWeek(weekStart)!!.sessions.single()
            assertThat(restoredSession.status).isEqualTo(SessionStatus.PLANNED)
            assertThat(restoredSession.activityId).isNull()
        }
    }

    @Test
    fun `linking arms the celebration once and consumes the link notice`(): Unit = runBlocking {
        repository.saveImportedActivity(importedActivity(), "sha")
        saveEasyPlan(activityId = null)
        val grader = GradeWorkoutUseCase(repository, executions, prescriptions, plans)
        val viewModel = viewModel("activity-1", timeProvider = detailTimeProvider(), gradeWorkout = grader)
        val before = viewModel.uiState.first { !it.isLoading }
        assertThat(before.sessionLinkCandidate).isNotNull()
        // A merely loaded (free-run) grade never celebrates on its own.
        assertThat(before.workoutFeedbackCelebration).isNull()

        viewModel.confirmSessionLink()
        val linked = viewModel.uiState.first {
            it.sessionLinkReceipt != null && it.workoutFeedbackCelebration != null
        }

        assertThat(linked.workoutFeedback).isNotNull()
        assertThat(linked.workoutFeedbackCelebration).isEqualTo(linked.workoutFeedback)
        // The sheet assumes the link feedback; the receipt (undo) stays.
        assertThat(linked.sessionLinkFeedback).isNull()
        assertThat(linked.sessionLinkReceipt?.sessionTitle).isEqualTo("Fácil 40 min")

        viewModel.consumeWorkoutFeedbackCelebration()
        val dismissed = viewModel.uiState.first {
            it.workoutFeedbackCelebration == null && it.sessionLinkReceipt != null
        }

        // Dismiss clears only the event — the feedback card remains.
        assertThat(dismissed.workoutFeedback).isEqualTo(linked.workoutFeedback)
        assertThat(dismissed.sessionLinkReceipt).isNotNull()
    }

    @Test
    fun `linking keeps the link notice instead of celebrating when the grade has no stars`(): Unit = runBlocking {
        repository.saveImportedActivity(
            importedActivity().copy(
                averageHeartRate = null,
                maxHeartRate = null,
                laps = emptyList(),
                samples = emptyList(),
            ),
            "sha",
        )
        saveEasyPlan(activityId = null)
        val grader = GradeWorkoutUseCase(repository, executions, prescriptions, plans)
        val viewModel = viewModel("activity-1", timeProvider = detailTimeProvider(), gradeWorkout = grader)
        viewModel.uiState.first { !it.isLoading && it.sessionLinkCandidate != null }

        viewModel.confirmSessionLink()
        val linked = viewModel.uiState.first { it.sessionLinkReceipt != null }

        assertThat(linked.workoutFeedback?.notGradedReason)
            .isEqualTo(NotGradedReason.INSUFFICIENT_DIMENSIONS)
        assertThat(linked.workoutFeedbackCelebration).isNull()
        assertThat(linked.sessionLinkFeedback)
            .isEqualTo("Corrida vinculada ao treino “Fácil 40 min”.")
    }

    @Test
    fun `linking keeps the link notice when grading fails`(): Unit = runBlocking {
        repository.saveImportedActivity(importedActivity(), "sha")
        saveEasyPlan(activityId = null)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val brokenDb = Room
            .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val brokenClock = Clock.fixed(Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC)
        val brokenGrader = GradeWorkoutUseCase(
            ActivityRepository(
                database = brokenDb,
                clock = brokenClock,
                zoneId = ZoneOffset.UTC,
                idGenerator = { "broken-activity" },
            ),
            SessionExecutionRepository(brokenDb),
            DailyPrescriptionRepository(brokenDb, brokenClock),
            TrainingPlanRepository(brokenDb, brokenClock),
        )
        brokenDb.close()
        val viewModel = viewModel(
            "activity-1",
            timeProvider = detailTimeProvider(),
            gradeWorkout = brokenGrader,
        )
        viewModel.uiState.first { !it.isLoading && it.sessionLinkCandidate != null }

        viewModel.confirmSessionLink()
        val linked = viewModel.uiState.first { it.sessionLinkReceipt != null }

        assertThat(linked.workoutFeedbackCelebration).isNull()
        assertThat(linked.workoutFeedback).isNull()
        assertThat(linked.sessionLinkFeedback)
            .isEqualTo("Corrida vinculada ao treino “Fácil 40 min”.")
        assertThat(linked.comparison?.kind).isEqualTo(SessionComparisonKind.LINKED)
    }

    @Test
    fun `rejects a link when the plan changes after preview and keeps the candidate`() {
        runBlocking {
            repository.saveImportedActivity(importedActivity(), "sha")
            saveEasyPlan(activityId = null)
            val viewModel = viewModel("activity-1", timeProvider = detailTimeProvider())
            val before = viewModel.uiState.first { !it.isLoading }
            assertThat(before.sessionLinkCandidate).isNotNull()

            saveEasyPlan(activityId = "activity-1")
            viewModel.confirmSessionLink()
            val rejected = viewModel.uiState.first { it.sessionLinkError != null }

            assertThat(rejected.sessionLinkBusy).isFalse()
            assertThat(rejected.sessionLinkCandidate).isNotNull()
            assertThat(rejected.sessionLinkReceipt).isNull()
            assertThat(rejected.sessionLinkError).isEqualTo("Este treino já foi concluído.")
            assertThat(rejected.comparison?.kind).isEqualTo(SessionComparisonKind.FREE_RUN)
        }
    }

    @Test
    fun `rejects an undo after the link changed and clears the stale receipt`() {
        runBlocking {
            repository.saveImportedActivity(importedActivity(), "sha")
            saveEasyPlan(activityId = null)
            val viewModel = viewModel("activity-1", timeProvider = detailTimeProvider())
            viewModel.uiState.first { !it.isLoading }
            viewModel.confirmSessionLink()
            val linked = viewModel.uiState.first { it.sessionLinkReceipt != null }
            val receipt = requireNotNull(linked.sessionLinkReceipt)
            executions.undoActivityLink(receipt.plannedSessionId, receipt.executionId, receipt.activityId)

            viewModel.undoSessionLink()
            val rejected = viewModel.uiState.first { it.sessionLinkError != null }

            assertThat(rejected.sessionLinkBusy).isFalse()
            assertThat(rejected.sessionLinkReceipt).isNull()
            assertThat(rejected.sessionLinkFeedback).isNull()
            assertThat(rejected.sessionLinkError).contains("Não foi possível desfazer")
            assertThat(rejected.comparison?.kind).isEqualTo(SessionComparisonKind.FREE_RUN)
            assertThat(rejected.sessionLinkCandidate).isNotNull()
            viewModel.clearSessionLinkError()
            assertThat(viewModel.uiState.value.sessionLinkError).isNull()
        }
    }

    @Test
    fun `refresh clears a stale link receipt when the link disappears externally`() {
        runBlocking {
            repository.saveImportedActivity(importedActivity(), "sha")
            saveEasyPlan(activityId = null)
            val viewModel = viewModel("activity-1", timeProvider = detailTimeProvider())
            viewModel.uiState.first { !it.isLoading }
            viewModel.onScreenResumed()
            viewModel.confirmSessionLink()
            val linked = viewModel.uiState.first { it.sessionLinkReceipt != null }
            val receipt = requireNotNull(linked.sessionLinkReceipt)
            executions.undoActivityLink(receipt.plannedSessionId, receipt.executionId, receipt.activityId)

            viewModel.onScreenResumed()
            val refreshed = viewModel.uiState.first {
                it.sessionLinkReceipt == null && it.comparison?.kind == SessionComparisonKind.FREE_RUN
            }

            assertThat(refreshed.sessionLinkFeedback).isNull()
            assertThat(refreshed.sessionLinkCandidate).isNotNull()
        }
    }

    @Test
    fun `saves rpe and note and reflects them in comparison reading`() {
        runBlocking {
            repository.saveImportedActivity(importedActivity(), "sha")
            val viewModel = viewModel("activity-1", timeProvider = detailTimeProvider())
            val before = viewModel.uiState.first { !it.isLoading }
            assertThat(before.comparison?.actualRpe).isNull()

            viewModel.saveFeedback(9, "  forte no final  ")
            val saved = viewModel.uiState.first { it.feedbackSave is FeedbackSaveUiState.Saved }

            assertThat(saved.activity?.userRpe).isEqualTo(9)
            assertThat(saved.activity?.userNote).isEqualTo("forte no final")
            assertThat(saved.activity?.userFeedbackAt).isEqualTo(Instant.parse("2026-10-30T12:00:00Z"))
            assertThat(saved.comparison?.actualRpe).isEqualTo(9)
            val persisted = repository.openActivity("activity-1")
            assertThat(persisted?.userRpe).isEqualTo(9)
            assertThat(persisted?.userNote).isEqualTo("forte no final")
            assertThat(persisted?.userFeedbackAt).isEqualTo(Instant.parse("2026-10-30T12:00:00Z"))

            viewModel.resetFeedbackSave()
            assertThat(viewModel.uiState.value.feedbackSave).isEqualTo(FeedbackSaveUiState.Idle)
        }
    }

    @Test
    fun `clears user feedback with null rpe and note`() {
        runBlocking {
            repository.saveImportedActivity(importedActivity(), "sha")
            val viewModel = viewModel("activity-1", timeProvider = detailTimeProvider())
            viewModel.uiState.first { !it.isLoading }
            viewModel.saveFeedback(6, "ok")
            viewModel.uiState.first { it.feedbackSave is FeedbackSaveUiState.Saved }
            viewModel.resetFeedbackSave()

            viewModel.saveFeedback(null, null)
            val cleared = viewModel.uiState.first {
                it.feedbackSave is FeedbackSaveUiState.Saved && it.activity?.userRpe == null
            }

            assertThat(cleared.activity?.userRpe).isNull()
            assertThat(cleared.activity?.userNote).isNull()
            assertThat(cleared.activity?.userFeedbackAt).isNull()
            assertThat(cleared.comparison?.actualRpe).isNull()
            val persisted = repository.openActivity("activity-1")
            assertThat(persisted?.userRpe).isNull()
            assertThat(persisted?.userNote).isNull()
            assertThat(persisted?.userFeedbackAt).isNull()
        }
    }

    @Test
    fun `normalizes blank notes to clearing and rejects invalid values`() {
        runBlocking {
            repository.saveImportedActivity(importedActivity(), "sha")
            val viewModel = viewModel("activity-1", timeProvider = detailTimeProvider())
            viewModel.uiState.first { !it.isLoading }

            viewModel.saveFeedback(null, "   ")
            val blank = viewModel.uiState.first { it.feedbackSave is FeedbackSaveUiState.Saved }
            assertThat(blank.activity?.userNote).isNull()
            assertThat(blank.activity?.userRpe).isNull()
            assertThat(blank.activity?.userFeedbackAt).isNull()

            viewModel.resetFeedbackSave()
            viewModel.saveFeedback(11, null)
            val invalidRpe = viewModel.uiState.first { it.feedbackSave is FeedbackSaveUiState.Error }
            assertThat(invalidRpe.feedbackSave)
                .isEqualTo(FeedbackSaveUiState.Error(ActivityDetailViewModel.FEEDBACK_SAVE_FAILED))
            assertThat(invalidRpe.activity?.userRpe).isNull()

            viewModel.resetFeedbackSave()
            viewModel.saveFeedback(5, "a".repeat(201))
            val longNote = viewModel.uiState.first { it.feedbackSave is FeedbackSaveUiState.Error }
            assertThat(longNote.feedbackSave)
                .isEqualTo(FeedbackSaveUiState.Error(ActivityDetailViewModel.FEEDBACK_SAVE_FAILED))
            assertThat(longNote.activity?.userRpe).isNull()
        }
    }

    @Test
    fun `reports feedback save failure when the activity is gone`() {
        runBlocking {
            repository.saveImportedActivity(importedActivity(), "sha")
            val viewModel = viewModel("activity-1", timeProvider = detailTimeProvider())
            viewModel.uiState.first { !it.isLoading }
            repository.deleteActivity("activity-1")

            viewModel.saveFeedback(5, "forte")
            val failed = viewModel.uiState.first { it.feedbackSave is FeedbackSaveUiState.Error }
            assertThat(failed.feedbackSave)
                .isEqualTo(FeedbackSaveUiState.Error(ActivityDetailViewModel.FEEDBACK_SAVE_FAILED))
            assertThat(failed.activity?.userRpe).isNull()
        }
    }

    @Test
    fun `refresh brings persisted user feedback back into the state`() {
        runBlocking {
            repository.saveImportedActivity(importedActivity(), "sha")
            val viewModel = viewModel("activity-1", timeProvider = detailTimeProvider())
            viewModel.uiState.first { !it.isLoading }
            viewModel.onScreenResumed()
            repository.updateUserFeedback("activity-1", rpe = 4, note = "leve")

            viewModel.onScreenResumed()
            val refreshed = viewModel.uiState.first {
                val stored = it.activity
                stored?.userRpe == 4 && stored.userNote == "leve"
            }

            assertThat(refreshed.activity?.userFeedbackAt).isNotNull()
            assertThat(refreshed.comparison?.actualRpe).isEqualTo(4)
        }
    }

    private fun workInfo(state: WorkInfo.State, progress: Data = Data.EMPTY, outputData: Data = Data.EMPTY) = WorkInfo(
        id = UUID.randomUUID(),
        state = state,
        tags = setOf(StoryExportWorker.TAG),
        progress = progress,
        outputData = outputData,
        runAttemptCount = 0,
        generation = 0,
    )

    private fun testPalette() = StoryPalette(
        background = 1,
        surface = 2,
        surfaceInset = 3,
        border = 4,
        textPrimary = 5,
        textSecondary = 6,
        textTertiary = 7,
        accent = 8,
        coral = 9,
        onAccent = 10,
        mapCasing = 11,
        mapBaseRoute = 12,
        zone1 = 13,
        zone2 = 14,
        zone3 = 15,
        zone4 = 16,
        zone5 = 17,
    )

    private fun detailTimeProvider() = FakeTimeProvider(
        instant = Instant.parse("2026-10-30T12:00:00Z"),
        zone = ZoneOffset.UTC,
    )

    private suspend fun saveRpeQualityPlan(activityId: String) {
        val date = java.time.LocalDate.parse("2026-10-24")
        plans.saveWeek(
            WeeklyPlan(
                weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
                sessions = listOf(
                    PlannedSession(
                        date = date,
                        type = WorkoutType.QUALITY,
                        title = "Intervalado",
                        durationMin = 30,
                        rationale = "Teste determinístico.",
                        ruleIds = listOf("R-ZONE-01"),
                        evidenceIds = listOf("EV-FRIEL-2018"),
                        targets = PrescriptionTargets(
                            pace = PaceTarget(fast = Pace.fromSecondsPerKm(350), slow = Pace.fromSecondsPerKm(390)),
                            heartRate = com.meucoach.core.domain.prescription.HeartRateTarget(150, 170),
                            zone = "Z4",
                            distanceKm = 5.0,
                            primary = TargetKind.RPE,
                        ),
                        status = SessionStatus.DONE,
                        completionEvidence = CompletionEvidence.ACTIVITY,
                        activityId = activityId,
                        qualityKind = QualityKind.INTERVALS,
                    ),
                ),
                weeklyMinutes = 30,
                longRunMinutes = null,
                qualityCount = 1,
                rationale = "Semana de teste.",
                confidence = DataConfidence.HIGH,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-FRIEL-2018"),
            ),
        )
    }

    private fun modalityActivity() = ImportedActivity(
        source = ActivitySource.TCX,
        sport = Sport.RUNNING,
        startTime = Instant.parse("2026-10-24T08:17:10Z"),
        durationSec = 1_800,
        distanceM = 7_000.0,
        averageHeartRate = 176,
        averagePace = Pace.fromSecondsPerKm(257),
        laps = listOf(
            ActivityLap(index = 0, durationSec = 800, distanceM = 3_500.0, averageHeartRate = 160),
            ActivityLap(index = 1, durationSec = 1_000, distanceM = 3_500.0, averageHeartRate = 170),
        ),
        samples = (0..60).map { index ->
            ActivitySample(
                offsetSec = index * 30,
                latitude = -5.790 + index * 0.00003,
                longitude = -35.210,
                heartRate = 176 + (if (index % 3 == 0) 1 else 0),
                speedMps = 3.0,
            )
        },
    )

    private suspend fun savePlanWithNext(
        currentActivityId: String? = null,
        nextDate: String = "2026-10-25",
        nextType: WorkoutType = WorkoutType.REST,
        nextTitle: String = "Descanso",
    ) {
        val date = LocalDate.parse("2026-10-24")
        plans.saveWeek(
            WeeklyPlan(
                weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
                sessions = listOf(
                    PlannedSession(
                        date = date,
                        type = WorkoutType.EASY,
                        title = "Fácil 40 min",
                        durationMin = 40,
                        rationale = "Teste determinístico.",
                        ruleIds = listOf("R-ZONE-01"),
                        evidenceIds = listOf("EV-FRIEL-2018"),
                        status = if (currentActivityId != null) SessionStatus.DONE else SessionStatus.PLANNED,
                        completionEvidence = if (currentActivityId != null) CompletionEvidence.ACTIVITY else null,
                        activityId = currentActivityId,
                    ),
                    PlannedSession(
                        date = LocalDate.parse(nextDate),
                        type = nextType,
                        title = nextTitle,
                        durationMin = if (nextType == WorkoutType.REST) null else 30,
                        rationale = "Teste determinístico.",
                        ruleIds = listOf("R-ZONE-01"),
                        evidenceIds = listOf("EV-FRIEL-2018"),
                    ),
                ),
                weeklyMinutes = 40,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Semana de teste.",
                confidence = DataConfidence.HIGH,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-FRIEL-2018"),
            ),
        )
    }

    private suspend fun saveEasyPlan(activityId: String? = "activity-1") {
        val date = java.time.LocalDate.parse("2026-10-24")
        plans.saveWeek(
            WeeklyPlan(
                weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
                sessions = listOf(
                    PlannedSession(
                        date = date,
                        type = WorkoutType.EASY,
                        title = "Fácil 40 min",
                        durationMin = 40,
                        rationale = "Teste determinístico.",
                        ruleIds = listOf("R-ZONE-01"),
                        evidenceIds = listOf("EV-FRIEL-2018"),
                        status = if (activityId != null) SessionStatus.DONE else SessionStatus.PLANNED,
                        completionEvidence = if (activityId != null) {
                            com.meucoach.core.model.CompletionEvidence.ACTIVITY
                        } else {
                            null
                        },
                        activityId = activityId,
                    ),
                ),
                weeklyMinutes = 40,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Semana de teste.",
                confidence = DataConfidence.HIGH,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-FRIEL-2018"),
            ),
        )
    }

    private class FakeArtPngExporter : ArtPngExporter {
        var result: ArtPngExport = ArtPngExport.Published(
            uri = android.net.Uri.parse("content://media/external/images/1"),
            savedToGallery = true,
            reused = false,
        )
        var gate: CompletableDeferred<Unit>? = null
        val exports = mutableListOf<Pair<Boolean, ArtRecipe>>()
        var invalidated = false

        override suspend fun export(
            plan: com.meucoach.core.domain.story.StoryPlan,
            localDate: java.time.LocalDate?,
            recipe: ArtRecipe,
            activityId: String,
            forShare: Boolean,
        ): ArtPngExport {
            exports += forShare to recipe
            gate?.await()
            return result
        }

        override suspend fun invalidate() {
            invalidated = true
        }
    }

    internal class FakePhotoStoryExporter : com.meucoach.app.story.PhotoStoryExporter {
        override suspend fun export(
            plan: com.meucoach.core.domain.story.StoryPlan,
            localDate: java.time.LocalDate?,
            recipe: ArtRecipe,
            activityId: String,
            forShare: Boolean,
            onProgress: suspend (Float) -> Unit,
            currentRecipe: suspend () -> ArtRecipe,
        ): com.meucoach.app.story.PhotoStoryExport = com.meucoach.app.story.PhotoStoryExport.Published(
            uri = android.net.Uri.parse("content://media/external/video/1"),
            savedToGallery = true,
            reused = false,
        )

        override suspend fun invalidate() = Unit
    }

    private fun gpsActivity() = ImportedActivity(
        source = ActivitySource.GPX,
        sport = Sport.RUNNING,
        startTime = Instant.parse("2026-10-24T08:17:10Z"),
        durationSec = 720,
        distanceM = 2_000.0,
        calories = 140,
        samples = listOf(
            ActivitySample(offsetSec = 0, latitude = -5.790, longitude = -35.210, heartRate = 145),
            ActivitySample(offsetSec = 360, latitude = -5.781, longitude = -35.210, heartRate = 150),
            ActivitySample(offsetSec = 720, latitude = -5.772, longitude = -35.210, heartRate = 155),
        ),
    )

    private fun routeActivity() = ImportedActivity(
        source = ActivitySource.TCX,
        sport = Sport.RUNNING,
        startTime = Instant.parse("2026-10-24T08:17:10Z"),
        durationSec = 720,
        distanceM = 1_300.0,
        samples = (0..11).map { index ->
            ActivitySample(
                offsetSec = index * 60,
                latitude = -5.79 + index * 0.001,
                longitude = -35.21,
                heartRate = 145,
            )
        },
    )

    private fun sustainedEffortActivity() = ImportedActivity(
        source = ActivitySource.TCX,
        sport = Sport.RUNNING,
        startTime = Instant.parse("2026-10-24T08:17:10Z"),
        durationSec = 30 * 60,
        distanceM = 7_000.0,
        averageHeartRate = 176,
        averagePace = Pace.fromSecondsPerKm(257),
        modality = ActivityModality.OUTDOOR,
        modalitySource = ModalitySource.PARSER,
        samples = (0..60).map { index ->
            ActivitySample(
                offsetSec = index * 30,
                latitude = -5.790 + index * 0.00003,
                longitude = -35.210,
                heartRate = 176 + (if (index % 3 == 0) 1 else 0),
            )
        },
    )

    private fun importedActivity() = ImportedActivity(
        source = ActivitySource.FIT,
        sport = Sport.RUNNING,
        startTime = Instant.parse("2026-10-24T08:17:10Z"),
        durationSec = 1_800,
        distanceM = 5_000.0,
        averageHeartRate = 150,
        maxHeartRate = 170,
        averagePace = Pace.fromSecondsPerKm(360),
        averageCadenceSpm = 170,
        averagePowerW = 250,
        elevationGainM = 40.0,
        movingTimeSec = 1_750,
        parserVersion = "1.0.0",
        laps = listOf(
            ActivityLap(
                index = 0,
                durationSec = 1_000,
                distanceM = 2_500.0,
                averageHeartRate = 150,
            ),
            ActivityLap(
                index = 1,
                durationSec = 800,
                distanceM = 2_500.0,
                averageHeartRate = 155,
            ),
        ),
        samples = listOf(
            ActivitySample(offsetSec = 0, heartRate = 140, speedMps = 2.7),
            ActivitySample(offsetSec = 900, heartRate = 150, speedMps = 2.8),
            ActivitySample(offsetSec = 1_800, heartRate = 160, speedMps = 2.9),
        ),
    )

    private class FakeMapBackgroundRenderer(private val error: Throwable? = null) : MapBackgroundRenderer {
        var calls: Int = 0
        var bounds: BoundingBox? = null
        var width: Int = 0
        var height: Int = 0
        var style: StoryMapStyle? = null

        override suspend fun render(
            boundingBox: BoundingBox,
            route: List<com.meucoach.core.domain.story.StoryGeoPoint>,
            width: Int,
            height: Int,
            style: StoryMapStyle,
            pitchDegrees: Float,
            bearingDegrees: Float,
        ): StoryMapSnapshot {
            this.calls += 1
            this.bounds = boundingBox
            this.width = width
            this.height = height
            this.style = style
            error?.let { throw it }
            return StoryMapSnapshot(Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888), emptyList())
        }
    }

    private class FakeStoryExportCoordinator(
        private val startError: Throwable? = null,
        private val observeError: Throwable? = null,
    ) : StoryExportCoordinator {
        val infos = MutableStateFlow<List<WorkInfo>>(emptyList())
        var startedActivityId: String? = null
        var startedRecipe: com.meucoach.core.domain.story.StoryRecipe? = null
        var startedPalette: StoryPalette? = null
        var startedMap: StoryMapSnapshot? = null
        var cancelledActivityId: String? = null

        override suspend fun start(
            activityId: String,
            recipe: com.meucoach.core.domain.story.StoryRecipe,
            mapBackground: StoryMapSnapshot?,
            palette: StoryPalette,
            isCancelled: () -> Boolean,
        ) {
            startError?.let { throw it }
            startedActivityId = activityId
            startedRecipe = recipe
            startedMap = mapBackground
            startedPalette = palette
        }

        override fun observe(activityId: String): Flow<List<WorkInfo>> = observeError?.let { error ->
            flow { throw error }
        } ?: infos

        override fun cancel(activityId: String) {
            cancelledActivityId = activityId
        }
    }

    private class FakePhotoFilmCoordinator : PhotoFilmExportCoordinator {
        private val infos = MutableStateFlow<List<WorkInfo>>(emptyList())
        val enqueued = mutableListOf<Boolean>()
        val cancelled = mutableListOf<String>()

        override fun enqueue(
            activityId: String,
            storyRecipe: StoryRecipe,
            artRecipe: ArtRecipe,
            photoRecord: ArtPhotoRecord,
            forShare: Boolean,
        ) {
            enqueued += forShare
        }

        override fun observe(activityId: String): Flow<List<WorkInfo>> = infos

        override fun cancel(activityId: String) {
            cancelled += activityId
        }
    }
}
