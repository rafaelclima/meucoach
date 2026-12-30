package com.meucoach.app.ui.onboarding

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.application.EvaluateReplan
import com.meucoach.app.application.EvaluateReplanResult
import com.meucoach.app.application.ProfileCalibrationCandidateLoader
import com.meucoach.app.application.REPLAN_TODAY
import com.meucoach.app.application.REPLAN_WEEK_START
import com.meucoach.app.application.ReplanContextBuilder
import com.meucoach.app.application.TrainingSignalSource
import com.meucoach.app.application.easySession
import com.meucoach.app.application.qualitySession
import com.meucoach.app.application.replanPlan
import com.meucoach.app.application.replanProfile
import com.meucoach.app.replan.ProfilePlanEvaluationStore
import com.meucoach.app.time.FakeTimeProvider
import com.meucoach.app.time.TimeProvider
import com.meucoach.app.ui.common.TargetTimeParts
import com.meucoach.app.ui.profile.ProfileTestFixtures
import com.meucoach.app.ui.tutorial.TutorialStore
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.CheckInRepository
import com.meucoach.core.data.repository.DailyMetricsRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.data.start.StartToRunStore
import com.meucoach.core.domain.replan.ReplanCause
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.Experience
import com.meucoach.core.model.GoalType
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Pace
import com.meucoach.core.model.SessionDayPreferences
import com.meucoach.core.model.Sport
import com.meucoach.core.model.TrainingGoal
import com.meucoach.core.model.VdotSource
import com.meucoach.core.model.WeeklyAvailability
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
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileNotFoundException
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OnboardingViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var database: MeuCoachDatabase
    private lateinit var repository: ProfileRepository
    private lateinit var plans: TrainingPlanRepository
    private lateinit var checkIns: CheckInRepository
    private lateinit var metrics: DailyMetricsRepository
    private lateinit var activities: ActivityRepository
    private lateinit var tutorialStore: TutorialStore
    private val clock = Clock.fixed(Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC)
    private var photoUriCounter = 0

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences(TutorialStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        tutorialStore = TutorialStore(context)
        database =
            Room
                .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        repository = ProfileRepository(database = database, clock = clock)
        plans = TrainingPlanRepository(database, clock)
        checkIns = CheckInRepository(database, clock)
        metrics = DailyMetricsRepository(database, clock)
        activities = ActivityRepository(database = database, clock = clock, zoneId = ZoneOffset.UTC)
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `starts empty at the first step`(): Unit = runBlocking {
        val state = viewModel().uiState.first { !it.isLoading }

        assertThat(state.step).isZero()
        assertThat(state.form.birthDate).isEmpty()
        assertThat(state.isEditing).isFalse()
    }

    @Test
    fun `go to step jumps after the profile loads`(): Unit = runBlocking {
        val viewModel = viewModel()
        viewModel.uiState.first { !it.isLoading }

        viewModel.goToStep(1)

        assertThat(viewModel.uiState.value.step).isEqualTo(1)
    }

    @Test
    fun `fresh profile save starts the checklist`(): Unit = runBlocking {
        val viewModel = viewModel()
        withTimeout(5_000) { viewModel.uiState.first { !it.isLoading } }
        fillValidForm(viewModel)

        viewModel.save()
        withTimeout(5_000) { viewModel.uiState.first { it.isSaved } }

        assertThat(tutorialStore.isChecklistStarted()).isTrue()
    }

    @Test
    fun `editing a profile does not start the checklist`(): Unit = runBlocking {
        repository.saveProfile(replanProfile())
        val viewModel = viewModel()
        withTimeout(5_000) { viewModel.uiState.first { !it.isLoading } }
        fillValidForm(viewModel)

        viewModel.save()
        withTimeout(5_000) { viewModel.uiState.first { it.isSaved } }

        assertThat(tutorialStore.isChecklistStarted()).isFalse()
    }

    @Test
    fun `blocks the next step until the current one is valid`(): Unit = runBlocking {
        val viewModel = viewModel()
        viewModel.uiState.first { !it.isLoading }

        viewModel.next()

        val state = viewModel.uiState.value
        assertThat(state.step).isZero()
        assertThat(state.errors).containsKey(OnboardingField.BIRTH_DATE)
    }

    @Test
    fun `advances through valid steps and saves the profile`(): Unit = runBlocking {
        val viewModel = viewModel()
        viewModel.uiState.first { !it.isLoading }
        fillValidForm(viewModel)

        viewModel.next()
        assertThat(viewModel.uiState.value.step).isEqualTo(1)
        viewModel.next()
        assertThat(viewModel.uiState.value.step).isEqualTo(2)
        viewModel.save()
        withTimeout(TIMEOUT_MILLIS) { viewModel.uiState.first { it.isSaved } }

        val state = viewModel.uiState.value
        assertThat(state.isSaved).isTrue()
        val saved = repository.getProfile()
        assertThat(saved).isNotNull()
        assertThat(saved?.id).isNotBlank()
        assertThat(saved?.goal?.type).isEqualTo(GoalType.FIVE_K)
        assertThat(saved?.weeklyAvailability?.totalMinutes).isEqualTo(180)
        assertThat(saved?.name).isEqualTo(ProfileTestFixtures.NAME)
    }

    @Test
    fun `requires a name on the first step`(): Unit = runBlocking {
        val viewModel = viewModel()
        viewModel.uiState.first { !it.isLoading }
        fillValidForm(viewModel)
        viewModel.update { it.copy(name = "  ") }

        viewModel.next()

        assertThat(viewModel.uiState.value.step).isZero()
        assertThat(viewModel.uiState.value.errors).containsKey(OnboardingField.NAME)
    }

    @Test
    fun `jumps to the invalid step when saving`(): Unit = runBlocking {
        val viewModel = viewModel()
        viewModel.uiState.first { !it.isLoading }
        fillValidForm(viewModel)
        viewModel.update { it.copy(restingHeartRate = "20") }

        viewModel.save()

        val state = viewModel.uiState.value
        assertThat(state.step).isEqualTo(2)
        assertThat(state.errors).containsKey(OnboardingField.RESTING_HEART_RATE)
        assertThat(repository.getProfile()).isNull()
    }

    @Test
    fun `loads an existing profile for editing and preserves calibration`(): Unit = runBlocking {
        repository.saveProfile(existingProfile())
        val viewModel = viewModel()
        val loaded = viewModel.uiState.first { !it.isLoading }

        assertThat(loaded.isEditing).isTrue()
        assertThat(loaded.form.city).isEqualTo(ProfileTestFixtures.CITY)
        viewModel.update { it.copy(city = "Recife") }
        viewModel.save()
        withTimeout(TIMEOUT_MILLIS) { viewModel.uiState.first { it.isSaved } }

        val saved = repository.getProfile()
        assertThat(saved?.id).isEqualTo("athlete-1")
        assertThat(saved?.city).isEqualTo("Recife")
        assertThat(saved?.lactateThresholdHeartRate).isEqualTo(180)
        assertThat(saved?.vdot).isEqualTo(31.0)
    }

    @Test
    fun `changing the photo and discarding keeps the original and removes the draft`(): Unit = runBlocking {
        val original = seedProfileWithAvatar()
        val viewModel = viewModel()
        withTimeout(5_000) { viewModel.uiState.first { !it.isLoading } }

        viewModel.setAvatar(photoUri())
        val drafting = withTimeout(5_000) {
            viewModel.uiState.first {
                !it.isPhotoSaving && it.form.avatarPath.isNotBlank() && it.form.avatarPath != original
            }
        }
        val draft = drafting.form.avatarPath
        assertThat(File(draft)).exists()
        assertThat(File(original)).exists()

        viewModel.discardUncommittedAvatarDrafts()

        assertThat(File(draft)).doesNotExist()
        assertThat(File(original)).exists()
        assertThat(repository.getProfile()?.avatarPath).isEqualTo(original)
    }

    @Test
    fun `removing the photo and discarding keeps the original file`(): Unit = runBlocking {
        val original = seedProfileWithAvatar()
        val viewModel = viewModel()
        withTimeout(5_000) { viewModel.uiState.first { !it.isLoading } }

        viewModel.clearAvatar()

        assertThat(viewModel.uiState.value.form.avatarPath).isEmpty()
        assertThat(File(original)).exists()

        viewModel.discardUncommittedAvatarDrafts()

        assertThat(File(original)).exists()
        assertThat(repository.getProfile()?.avatarPath).isEqualTo(original)
    }

    @Test
    fun `saving a photo change persists the new path and removes the original`(): Unit = runBlocking {
        val original = seedProfileWithAvatar()
        val viewModel = viewModel()
        withTimeout(5_000) { viewModel.uiState.first { !it.isLoading } }
        fillValidForm(viewModel)

        viewModel.setAvatar(photoUri())
        val drafting = withTimeout(5_000) {
            viewModel.uiState.first {
                !it.isPhotoSaving && it.form.avatarPath.isNotBlank() && it.form.avatarPath != original
            }
        }
        val draft = drafting.form.avatarPath

        viewModel.save()
        withTimeout(5_000) { viewModel.uiState.first { it.isSaved } }

        assertThat(repository.getProfile()?.avatarPath).isEqualTo(draft)
        assertThat(File(draft)).exists()
        assertThat(File(original)).doesNotExist()

        // Leaving after a committed save (onCleared) must keep the new photo.
        viewModel.discardUncommittedAvatarDrafts()
        assertThat(File(draft)).exists()
    }

    @Test
    fun `saving a removal deletes the original and persists an empty avatar`(): Unit = runBlocking {
        val original = seedProfileWithAvatar()
        val viewModel = viewModel()
        withTimeout(5_000) { viewModel.uiState.first { !it.isLoading } }
        fillValidForm(viewModel)

        viewModel.clearAvatar()
        viewModel.save()
        withTimeout(5_000) { viewModel.uiState.first { it.isSaved } }

        assertThat(repository.getProfile()?.avatarPath).isNull()
        assertThat(File(original)).doesNotExist()
    }

    @Test
    fun `a failed photo keeps the current avatar and reports an error`(): Unit = runBlocking {
        val original = seedProfileWithAvatar()
        val viewModel = viewModel()
        withTimeout(5_000) { viewModel.uiState.first { !it.isLoading } }

        viewModel.setAvatar(brokenPhotoUri())
        val failed = withTimeout(5_000) {
            viewModel.uiState.first { it.photoError != null && !it.isPhotoSaving }
        }

        assertThat(failed.form.avatarPath).isEqualTo(original)
        assertThat(failed.photoError).isNotNull()
        assertThat(File(original)).exists()

        viewModel.update { it.copy(name = ProfileTestFixtures.NAME) }
        assertThat(viewModel.uiState.value.photoError).isNull()
    }

    @Test
    fun `edits are ignored while saving`(): Unit = runBlocking {
        val original = seedProfileWithAvatar()
        val viewModel = viewModel()
        withTimeout(5_000) { viewModel.uiState.first { !it.isLoading } }
        fillValidForm(viewModel)
        val before = viewModel.uiState.value.form

        viewModel.save()
        assertThat(viewModel.uiState.value.isSaving).isTrue()
        viewModel.update { it.copy(name = "Changed During Save") }
        viewModel.clearAvatar()
        viewModel.setAvatar(photoUri())

        assertThat(viewModel.uiState.value.form).isEqualTo(before)
        withTimeout(5_000) { viewModel.uiState.first { it.isSaved } }
        assertThat(repository.getProfile()?.avatarPath).isEqualTo(original)
        assertThat(File(original)).exists()
    }

    @Test
    fun `saving right after picking a photo persists the picked photo`(): Unit = runBlocking {
        val original = seedProfileWithAvatar()
        val viewModel = viewModel()
        withTimeout(5_000) { viewModel.uiState.first { !it.isLoading } }
        fillValidForm(viewModel)

        viewModel.setAvatar(photoUri())
        viewModel.save()
        withTimeout(5_000) { viewModel.uiState.first { it.isSaved } }

        val saved = repository.getProfile()
        assertThat(saved?.avatarPath).isNotNull()
        assertThat(saved?.avatarPath).isNotEqualTo(original)
        assertThat(File(checkNotNull(saved?.avatarPath))).exists()
        assertThat(File(original)).doesNotExist()
    }

    @Test
    fun `a failed save keeps the original photo and the draft`(): Unit = runBlocking {
        val original = seedProfileWithAvatar()
        val viewModel = viewModel()
        withTimeout(5_000) { viewModel.uiState.first { !it.isLoading } }
        fillValidForm(viewModel)

        viewModel.setAvatar(photoUri())
        val drafting = withTimeout(5_000) {
            viewModel.uiState.first {
                !it.isPhotoSaving && it.form.avatarPath.isNotBlank() && it.form.avatarPath != original
            }
        }
        val draft = drafting.form.avatarPath

        database.close()
        viewModel.save()
        val failed = withTimeout(5_000) {
            viewModel.uiState.first { !it.isSaving && it.saveError != null }
        }

        assertThat(failed.isSaved).isFalse()
        assertThat(failed.form.avatarPath).isEqualTo(draft)
        assertThat(File(draft)).exists()
        assertThat(File(original)).exists()
    }

    @Test
    fun `toggles availability days`(): Unit = runBlocking {
        val viewModel = viewModel()
        viewModel.uiState.first { !it.isLoading }

        viewModel.toggleDay(java.time.DayOfWeek.MONDAY)
        assertThat(viewModel.uiState.value.form.availabilityMinutes)
            .containsEntry(java.time.DayOfWeek.MONDAY, "40")

        viewModel.updateDayMinutes(java.time.DayOfWeek.MONDAY, "5x")
        assertThat(viewModel.uiState.value.form.availabilityMinutes)
            .containsEntry(java.time.DayOfWeek.MONDAY, "5")

        viewModel.toggleDay(java.time.DayOfWeek.MONDAY)
        assertThat(viewModel.uiState.value.form.availabilityMinutes).isEmpty()
    }

    // ADR 0103 fatia 2: the declared routine seeds step 1 and the start level.

    @Test
    fun `toggle day prefills the seeded minutes per day from the declared routine`(): Unit = runBlocking {
        val viewModel = viewModel()
        viewModel.uiState.first { !it.isLoading }
        viewModel.update {
            it.copy(
                alreadyRunning = true,
                currentDaysPerWeek = "4",
                currentMinutesPerWeek = "241",
                currentLongRunMinutes = "90",
            )
        }

        viewModel.toggleDay(java.time.DayOfWeek.MONDAY)

        assertThat(viewModel.uiState.value.form.availabilityMinutes)
            .containsEntry(java.time.DayOfWeek.MONDAY, "61")
    }

    @Test
    fun `selecting the preferred long run day raises it to the declared long run`(): Unit = runBlocking {
        val viewModel = viewModel()
        viewModel.uiState.first { !it.isLoading }
        viewModel.update {
            it.copy(
                alreadyRunning = true,
                currentDaysPerWeek = "4",
                currentMinutesPerWeek = "240",
                currentLongRunMinutes = "90",
            )
        }
        viewModel.toggleDay(java.time.DayOfWeek.WEDNESDAY)
        assertThat(viewModel.uiState.value.form.availabilityMinutes)
            .containsEntry(java.time.DayOfWeek.WEDNESDAY, "60")

        viewModel.selectPreferredLongRunDay(java.time.DayOfWeek.WEDNESDAY)

        val form = viewModel.uiState.value.form
        assertThat(form.preferredLongRunDay).isEqualTo(java.time.DayOfWeek.WEDNESDAY)
        assertThat(form.availabilityMinutes).containsEntry(java.time.DayOfWeek.WEDNESDAY, "90")
    }

    @Test
    fun `the declared routine suggests the starting experience until the user picks one`(): Unit = runBlocking {
        val viewModel = viewModel()
        viewModel.uiState.first { !it.isLoading }

        viewModel.update {
            it.copy(
                alreadyRunning = true,
                currentDaysPerWeek = "5",
                currentMinutesPerWeek = "300",
                currentLongRunMinutes = "100",
            )
        }
        assertThat(viewModel.uiState.value.form.experience).isEqualTo(Experience.ADVANCED)

        viewModel.update {
            it.copy(experience = Experience.BEGINNER, experienceTouched = true)
        }
        viewModel.update { it.copy(currentMinutesPerWeek = "320") }

        assertThat(viewModel.uiState.value.form.experience).isEqualTo(Experience.BEGINNER)
        assertThat(viewModel.uiState.value.form.currentMinutesPerWeek).isEqualTo("320")
    }

    @Test
    fun `a recent last race previews the tier A threshold pace`(): Unit = runBlocking {
        val viewModel = viewModel(FakeTimeProvider(Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC))
        viewModel.uiState.first { !it.isLoading }

        viewModel.update {
            it.copy(
                alreadyRunning = true,
                currentDaysPerWeek = "4",
                currentMinutesPerWeek = "240",
                currentLongRunMinutes = "90",
                lastRaceDistanceKm = "5",
                lastRaceDate = "20/10/2026",
                lastRaceTimeParts = TargetTimeParts(minutes = "29", seconds = "59"),
            )
        }

        assertThat(viewModel.uiState.value.lastRacePreview)
            .contains("ritmo de limiar", "/km")

        viewModel.update { it.copy(lastRaceDate = "01/08/2026") }

        assertThat(viewModel.uiState.value.lastRacePreview).isNull()
    }

    @Test
    fun `saving an edited profile evaluates T4 and publishes the suggestion`(): Unit = runBlocking {
        val timeProvider = FakeTimeProvider(
            Instant.parse("2026-11-04T12:00:00Z"),
            ZoneOffset.UTC,
        )
        repository.saveProfile(replanProfile())
        plans.saveWeek(
            replanPlan(
                createdOn = REPLAN_TODAY,
                sessions = listOf(
                    easySession(REPLAN_TODAY),
                    qualitySession(REPLAN_WEEK_START.plusDays(4)),
                ),
            ),
        )
        val store = ProfilePlanEvaluationStore()
        val viewModel = viewModel(timeProvider, store)
        withTimeout(5_000) { viewModel.uiState.first { !it.isLoading } }
        fillValidForm(viewModel)

        // First save establishes the evaluated checkpoint for the original profile.
        viewModel.save()
        withTimeout(5_000) { viewModel.uiState.first { it.isSaved } }
        store.consume()
        viewModel.consumeSaved()

        viewModel.update { it.copy(experience = Experience.BEGINNER) }
        viewModel.save()
        withTimeout(5_000) { viewModel.uiState.first { it.isSaved } }

        val result = store.result.value?.result
        assertThat(result).isInstanceOf(EvaluateReplanResult.Suggestion::class.java)
        assertThat((result as EvaluateReplanResult.Suggestion).suggestion.causes)
            .contains(ReplanCause.PROFILE_CHANGED)
        assertThat(repository.getProfile()?.experience).isEqualTo(Experience.BEGINNER)
    }

    @Test
    fun `loads persisted day preferences into the form`(): Unit = runBlocking {
        repository.saveProfile(
            replanProfile().copy(
                dayPreferences = SessionDayPreferences(
                    longRunDay = DayOfWeek.FRIDAY,
                    qualityDays = setOf(DayOfWeek.MONDAY),
                ),
            ),
        )
        val viewModel = viewModel()
        val state = viewModel.uiState.first { !it.isLoading }

        assertThat(state.form.preferredLongRunDay).isEqualTo(DayOfWeek.FRIDAY)
        assertThat(state.form.preferredQualityDays).containsExactly(DayOfWeek.MONDAY)
    }

    @Test
    fun `saving a changed day preference evaluates explicitly with the new preference`(): Unit = runBlocking {
        val timeProvider = FakeTimeProvider(
            Instant.parse("2026-11-04T12:00:00Z"),
            ZoneOffset.UTC,
        )
        repository.saveProfile(replanProfile())
        plans.saveWeek(
            replanPlan(
                createdOn = REPLAN_TODAY,
                sessions = listOf(
                    easySession(REPLAN_TODAY),
                    qualitySession(REPLAN_WEEK_START.plusDays(4)),
                ),
            ),
        )
        val store = ProfilePlanEvaluationStore()
        val viewModel = viewModel(timeProvider, store)
        withTimeout(5_000) { viewModel.uiState.first { !it.isLoading } }
        fillValidForm(viewModel)
        viewModel.update {
            it.copy(
                availabilityMinutes = mapOf(
                    DayOfWeek.MONDAY to "40",
                    DayOfWeek.TUESDAY to "35",
                    DayOfWeek.WEDNESDAY to "40",
                    DayOfWeek.FRIDAY to "30",
                ),
                preferredLongRunDay = DayOfWeek.FRIDAY,
            )
        }

        viewModel.save()
        withTimeout(5_000) { viewModel.uiState.first { it.isSaved } }

        val evaluation = store.result.value
        assertThat(evaluation?.explicit).isTrue()
        val suggestion = evaluation?.result as EvaluateReplanResult.Suggestion
        assertThat(suggestion.suggestion.causes).contains(ReplanCause.DAY_PREFERENCE_CHANGED)
        assertThat(suggestion.suggestion.intent.dayPreferences?.longRunDay).isEqualTo(DayOfWeek.FRIDAY)
        assertThat(repository.getProfile()?.dayPreferences?.longRunDay).isEqualTo(DayOfWeek.FRIDAY)

        // Saving again without changing the preference is an automatic T4
        // evaluation: it must not force the suppressed explicit path.
        store.consume()
        viewModel.consumeSaved()
        viewModel.save()
        withTimeout(5_000) { viewModel.uiState.first { it.isSaved } }

        val unchanged = store.result.value
        assertThat(unchanged?.explicit).isFalse()
        assertThat(unchanged?.result).isInstanceOf(EvaluateReplanResult.NoChange::class.java)
    }

    @Test
    fun `removing an available day also clears its preference`(): Unit = runBlocking {
        val viewModel = viewModel()
        viewModel.uiState.first { !it.isLoading }
        fillValidForm(viewModel)
        viewModel.update {
            it.copy(
                preferredLongRunDay = DayOfWeek.MONDAY,
                preferredQualityDays = setOf(DayOfWeek.WEDNESDAY),
            )
        }

        viewModel.toggleDay(DayOfWeek.MONDAY)

        assertThat(viewModel.uiState.value.form.availabilityMinutes).doesNotContainKey(DayOfWeek.MONDAY)
        assertThat(viewModel.uiState.value.form.preferredLongRunDay).isNull()
        assertThat(viewModel.uiState.value.form.preferredQualityDays).containsExactly(DayOfWeek.WEDNESDAY)
    }

    @Test
    fun `reducing a day below the minimum clears its preference`(): Unit = runBlocking {
        val viewModel = viewModel()
        viewModel.uiState.first { !it.isLoading }
        fillValidForm(viewModel)
        viewModel.update {
            it.copy(
                preferredLongRunDay = DayOfWeek.WEDNESDAY,
                preferredQualityDays = setOf(DayOfWeek.WEDNESDAY),
            )
        }
        // 25 min still holds a quality but not a long run.
        viewModel.updateDayMinutes(DayOfWeek.WEDNESDAY, "25")
        assertThat(viewModel.uiState.value.form.preferredLongRunDay).isNull()
        assertThat(viewModel.uiState.value.form.preferredQualityDays).containsExactly(DayOfWeek.WEDNESDAY)

        // 20 min no longer holds a quality either.
        viewModel.updateDayMinutes(DayOfWeek.WEDNESDAY, "20")
        assertThat(viewModel.uiState.value.form.preferredLongRunDay).isNull()
        assertThat(viewModel.uiState.value.form.preferredQualityDays).isEmpty()
    }

    @Test
    fun `saving with an invalid day preference stays on the goal step`(): Unit = runBlocking {
        val viewModel = viewModel()
        viewModel.uiState.first { !it.isLoading }
        fillValidForm(viewModel)
        viewModel.update {
            it.copy(
                preferredLongRunDay = DayOfWeek.MONDAY,
                preferredQualityDays = setOf(DayOfWeek.MONDAY),
            )
        }

        viewModel.save()

        val state = viewModel.uiState.value
        assertThat(state.step).isEqualTo(1)
        assertThat(state.errors).containsKey(OnboardingField.DAY_PREFERENCES)
        assertThat(repository.getProfile()).isNull()
        assertThat(state.isSaved).isFalse()
    }

    @Test
    fun `saving with a valid day preference persists it`(): Unit = runBlocking {
        val viewModel = viewModel()
        viewModel.uiState.first { !it.isLoading }
        fillValidForm(viewModel)
        viewModel.update {
            it.copy(
                preferredLongRunDay = DayOfWeek.SATURDAY,
                preferredQualityDays = setOf(DayOfWeek.MONDAY),
            )
        }

        viewModel.save()
        withTimeout(5_000) { viewModel.uiState.first { it.isSaved } }

        val saved = repository.getProfile()
        assertThat(saved?.dayPreferences?.longRunDay).isEqualTo(DayOfWeek.SATURDAY)
        assertThat(saved?.dayPreferences?.qualityDays).containsExactly(DayOfWeek.MONDAY)
    }

    @Test
    fun `manual lthr divergent from the calculated candidate asks confirmation before saving`(): Unit = runBlocking {
        val timeProvider = FakeTimeProvider(
            Instant.parse("2026-11-04T12:00:00Z"),
            ZoneOffset.UTC,
        )
        repository.saveProfile(calibratedProfile(lthr = 164, paceSecPerKm = 376))
        saveSustained(Instant.parse("2026-11-01T10:00:00Z"))
        saveSustained(Instant.parse("2026-11-02T10:00:00Z"))
        saveSustained(Instant.parse("2026-11-03T10:00:00Z"))
        val viewModel = viewModel(timeProvider)
        viewModel.uiState.first { !it.isLoading }
        viewModel.update { it.copy(lactateThresholdHeartRate = "182") }

        viewModel.save()

        val pending = withTimeout(5_000) { viewModel.uiState.first { it.manualCalibrationConfirmation != null } }
        assertThat(pending.isSaved).isFalse()
        assertThat(pending.manualCalibrationConfirmation?.manualLthr).isEqualTo(182)
        assertThat(pending.manualCalibrationConfirmation?.candidateLthr).isEqualTo(164)
        assertThat(repository.getProfile()?.lactateThresholdHeartRate).isEqualTo(164)

        viewModel.confirmManualCalibration()
        withTimeout(5_000) { viewModel.uiState.first { it.isSaved } }

        val saved = checkNotNull(repository.getProfile())
        assertThat(saved.lactateThresholdHeartRate).isEqualTo(182)
        assertThat(saved.thresholdPace?.secondsPerKm).isEqualTo(376)
        assertThat(saved.vdotSource).isEqualTo(VdotSource.MANUAL)
        assertThat(saved.vdotCalibratedAt).isEqualTo(timeProvider.currentDate())
        assertThat(saved.vdotReferenceDistanceM).isNull()
    }

    @Test
    fun `cancelling the manual calibration confirmation keeps the profile`(): Unit = runBlocking {
        val timeProvider = FakeTimeProvider(
            Instant.parse("2026-11-04T12:00:00Z"),
            ZoneOffset.UTC,
        )
        repository.saveProfile(calibratedProfile(lthr = 164, paceSecPerKm = 376))
        saveSustained(Instant.parse("2026-11-01T10:00:00Z"))
        saveSustained(Instant.parse("2026-11-02T10:00:00Z"))
        saveSustained(Instant.parse("2026-11-03T10:00:00Z"))
        val viewModel = viewModel(timeProvider)
        viewModel.uiState.first { !it.isLoading }
        viewModel.update { it.copy(lactateThresholdHeartRate = "182") }
        viewModel.save()
        withTimeout(5_000) { viewModel.uiState.first { it.manualCalibrationConfirmation != null } }

        viewModel.cancelManualCalibration()

        val state = viewModel.uiState.value
        assertThat(state.manualCalibrationConfirmation).isNull()
        assertThat(state.isSaved).isFalse()
        assertThat(repository.getProfile()?.lactateThresholdHeartRate).isEqualTo(164)
    }

    @Test
    fun `manual threshold pace divergent from the candidate asks confirmation and records provenance`(): Unit =
        runBlocking {
            val timeProvider = FakeTimeProvider(
                Instant.parse("2026-11-04T12:00:00Z"),
                ZoneOffset.UTC,
            )
            repository.saveProfile(calibratedProfile(lthr = 164, paceSecPerKm = 376))
            saveSustained(Instant.parse("2026-11-01T10:00:00Z"))
            saveSustained(Instant.parse("2026-11-02T10:00:00Z"))
            saveSustained(Instant.parse("2026-11-03T10:00:00Z"))
            val viewModel = viewModel(timeProvider)
            viewModel.uiState.first { !it.isLoading }
            viewModel.update { it.copy(thresholdPace = "0700") }

            viewModel.save()

            val pending = withTimeout(5_000) { viewModel.uiState.first { it.manualCalibrationConfirmation != null } }
            assertThat(pending.manualCalibrationConfirmation?.manualPace?.secondsPerKm).isEqualTo(420)
            assertThat(pending.manualCalibrationConfirmation?.candidatePace?.secondsPerKm).isEqualTo(376)
            assertThat(repository.getProfile()?.thresholdPace?.secondsPerKm).isEqualTo(376)

            viewModel.confirmManualCalibration()
            withTimeout(5_000) { viewModel.uiState.first { it.isSaved } }

            val saved = checkNotNull(repository.getProfile())
            assertThat(saved.thresholdPace?.secondsPerKm).isEqualTo(420)
            assertThat(saved.vdot).isCloseTo(26.77, org.assertj.core.data.Offset.offset(0.01))
            assertThat(saved.vdotSource).isEqualTo(VdotSource.MANUAL)
            assertThat(saved.vdotCalibratedAt).isEqualTo(timeProvider.currentDate())
        }

    private suspend fun saveSustained(start: Instant) {
        activities.saveImportedActivity(
            ImportedActivity(
                source = ActivitySource.TCX,
                sport = Sport.RUNNING,
                startTime = start,
                durationSec = 1_800,
                distanceM = 4_787.0,
                averageHeartRate = 164,
                averagePace = Pace.fromSecondsPerKm(376),
                modality = ActivityModality.OUTDOOR,
                modalitySource = ModalitySource.PARSER,
            ),
            "sha-${start.toEpochMilli()}",
        )
    }

    private suspend fun seedProfileWithAvatar(): String {
        val context = ApplicationProvider.getApplicationContext<Context>()
        File(context.filesDir, "profile").deleteRecursively()
        val path = checkNotNull(
            com.meucoach.app.profile.ProfilePhotoStore(context).save(photoUri()),
        )
        repository.saveProfile(existingProfile().copy(avatarPath = path))
        return path
    }

    private fun photoUri(width: Int = 24, height: Int = 16): Uri {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.RED)
        val file = File(context.cacheDir, "onboarding-photo-${photoUriCounter++}.jpg")
        file.outputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 95, output))
        }
        bitmap.recycle()
        val bytes = file.readBytes().also { file.delete() }
        val uri = Uri.parse("content://test/onboarding-photo/${photoUriCounter++}")
        Shadows.shadowOf(context.contentResolver).registerInputStreamSupplier(uri) {
            ByteArrayInputStream(bytes)
        }
        return uri
    }

    private fun brokenPhotoUri(): Uri {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val uri = Uri.parse("content://test/onboarding-photo/broken-${photoUriCounter++}")
        Shadows.shadowOf(context.contentResolver).registerInputStreamSupplier(uri) {
            throw FileNotFoundException("revoked")
        }
        return uri
    }

    private fun calibratedProfile(lthr: Int, paceSecPerKm: Int) = ProfileTestFixtures.profile().copy(
        lactateThresholdHeartRate = lthr,
        thresholdPace = Pace.fromSecondsPerKm(paceSecPerKm),
        vdot = 30.831796,
        vdotSource = VdotSource.TRAINING_ESTIMATE,
        vdotCalibratedAt = LocalDate.of(2026, 10, 20),
        experience = Experience.INTERMEDIATE,
        timezone = "UTC",
        weeklyAvailability = WeeklyAvailability(mapOf(DayOfWeek.MONDAY to 40)),
        goal = TrainingGoal(type = GoalType.GENERAL_FITNESS),
    )

    private fun viewModel(
        timeProvider: TimeProvider = FakeTimeProvider(),
        planEvaluationStore: ProfilePlanEvaluationStore = ProfilePlanEvaluationStore(),
    ): OnboardingViewModel {
        val contexts = ReplanContextBuilder(
            plans = plans,
            profiles = repository,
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
        return OnboardingViewModel(
            repository,
            com.meucoach.app.profile.ProfilePhotoStore(
                ApplicationProvider.getApplicationContext(),
            ),
            timeProvider,
            EvaluateReplan(contexts, plans),
            planEvaluationStore,
            tutorialStore,
            StartToRunStore(ApplicationProvider.getApplicationContext()),
            ProfileCalibrationCandidateLoader(activities, plans),
        )
    }

    private fun fillValidForm(viewModel: OnboardingViewModel) {
        viewModel.update {
            it.copy(
                name = ProfileTestFixtures.NAME,
                birthDate = ProfileTestFixtures.BIRTH_DATE_TEXT,
                sex = ProfileTestFixtures.sex,
                heightCm = ProfileTestFixtures.HEIGHT_TEXT,
                weightKg = ProfileTestFixtures.WEIGHT_TEXT,
                goalType = GoalType.FIVE_K,
                targetDate = "14/03/2027",
                targetTimeParts = TargetTimeParts(
                    minutes = ProfileTestFixtures.TARGET_TIME_MINUTES_TEXT,
                    seconds = ProfileTestFixtures.TARGET_TIME_SECONDS_TEXT,
                ),
                availabilityMinutes = mapOf(
                    java.time.DayOfWeek.MONDAY to "40",
                    java.time.DayOfWeek.WEDNESDAY to "50",
                    java.time.DayOfWeek.SATURDAY to "90",
                ),
                restingHeartRate = ProfileTestFixtures.RESTING_HEART_RATE_TEXT,
                maxHeartRateObserved = ProfileTestFixtures.MAX_HEART_RATE_TEXT,
                timezone = ProfileTestFixtures.TIMEZONE,
                city = ProfileTestFixtures.CITY,
            )
        }
    }

    private fun existingProfile() = ProfileTestFixtures.profile().copy(
        lactateThresholdHeartRate = 180,
        thresholdPace = Pace.fromSecondsPerKm(364),
        vdot = 31.0,
        experience = Experience.BEGINNER,
        weeklyAvailability = WeeklyAvailability(mapOf(java.time.DayOfWeek.MONDAY to 40)),
        goal = TrainingGoal(type = GoalType.GENERAL_FITNESS),
    )

    private companion object {
        const val TIMEOUT_MILLIS = 5_000L
    }
}
