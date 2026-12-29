package com.meucoach.app.ui.activitydetail

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.Data
import androidx.work.WorkInfo
import androidx.work.workDataOf
import com.meucoach.app.application.GetSessionComparison
import com.meucoach.app.application.LinkImportedActivityToSession
import com.meucoach.app.story.ArtPhotoImporter
import com.meucoach.app.story.ArtPhotoLoader
import com.meucoach.app.story.ArtPhotoRecord
import com.meucoach.app.story.ArtPhotoStore
import com.meucoach.app.story.ArtPngExport
import com.meucoach.app.story.ArtPngExporter
import com.meucoach.app.story.ArtRecipeStore
import com.meucoach.app.story.MapBackgroundRenderer
import com.meucoach.app.story.PhotoFilmExportCoordinator
import com.meucoach.app.story.PhotoFilmExportFailureStore
import com.meucoach.app.story.PhotoFilmExportWorker
import com.meucoach.app.story.PhotoStoryExport
import com.meucoach.app.story.PhotoStoryExporter
import com.meucoach.app.story.StoryExportCoordinator
import com.meucoach.app.story.StoryExportFailureStore
import com.meucoach.app.story.StoryIntroStore
import com.meucoach.app.story.StoryMapSnapshot
import com.meucoach.app.story.StoryMessages
import com.meucoach.app.story.StoryPalette
import com.meucoach.app.story.StoryRecipeStore
import com.meucoach.app.story.StorySessionResolver
import com.meucoach.app.time.FakeTimeProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.DailyPrescriptionRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtBlock
import com.meucoach.core.domain.story.ArtColor
import com.meucoach.core.domain.story.ArtFont
import com.meucoach.core.domain.story.ArtFormat
import com.meucoach.core.domain.story.ArtLayout
import com.meucoach.core.domain.story.ArtRecipe
import com.meucoach.core.domain.story.ArtScrimMode
import com.meucoach.core.domain.story.ArtTemplate
import com.meucoach.core.domain.story.StoryExtra
import com.meucoach.core.domain.story.StoryRecipe
import com.meucoach.core.model.ActivitySample
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.Sport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID

/**
 * F5 ViewModel coverage: style × photo combination, import/toggle/remove,
 * missing-photo fallback and the effective-offset clamp (ADR 0061 §2.3/§5.3).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ActivityDetailViewModelArtPhotoTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var database: MeuCoachDatabase
    private lateinit var repository: ActivityRepository
    private lateinit var profiles: ProfileRepository
    private lateinit var plans: TrainingPlanRepository
    private lateinit var executions: SessionExecutionRepository
    private lateinit var prescriptions: DailyPrescriptionRepository
    private var uriCounter = 0

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences(StoryRecipeStore.PREFERENCES, Context.MODE_PRIVATE)
            .edit().clear().commit()
        context.getSharedPreferences(ArtRecipeStore.PREFERENCES, Context.MODE_PRIVATE)
            .edit().clear().commit()
        PhotoFilmExportFailureStore(context).clearAll()
        File(context.filesDir, ArtPhotoStore.DIRECTORY).deleteRecursively()
        database = Room.inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
            .allowMainThreadQueries().build()
        repository = ActivityRepository(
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
    fun `a photo import lands in photo mode with the waiting style intact`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val viewModel = viewModel("activity-1")
        viewModel.uiState.first { !it.isLoading }

        viewModel.pickPhoto(uriFor(jpegBytes(64, 48)))
        val studio = viewModel.uiState.first {
            it.storyStudio.artRecipe.photo != null && !it.storyStudio.artPhotoBusy
        }.storyStudio

        assertThat(studio.artRecipe.background).isEqualTo(ArtBackgroundMode.PHOTO)
        assertThat(studio.artRecipe.photo?.activityId).isEqualTo("activity-1")
        assertThat(studio.artRecipe.format).isEqualTo(ArtFormat.PORTRAIT_4_5)
        assertThat(studio.artPhotoError).isNull()
    }

    @Test
    fun `a broken import keeps the old photo and reports retryable error`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val viewModel = viewModel("activity-1")
        viewModel.uiState.first { !it.isLoading }
        viewModel.pickPhoto(uriFor(jpegBytes(64, 48)))
        val first = viewModel.uiState.first {
            it.storyStudio.artRecipe.photo != null && !it.storyStudio.artPhotoBusy
        }.storyStudio.artRecipe.photo

        viewModel.pickPhoto(brokenUri())
        val studio = viewModel.uiState.first { it.storyStudio.artPhotoError != null }.storyStudio

        assertThat(studio.artRecipe.photo).isEqualTo(first)
        assertThat(studio.artRecipe.background).isEqualTo(ArtBackgroundMode.PHOTO)
        viewModel.dismissPhotoError()
        assertThat(viewModel.uiState.value.storyStudio.artPhotoError).isNull()
    }

    @Test
    fun `a picker cancel is a no-op`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val viewModel = viewModel("activity-1")
        viewModel.uiState.first { !it.isLoading }

        viewModel.pickPhoto(null)

        val studio = viewModel.uiState.value.storyStudio
        assertThat(studio.artRecipe.background).isEqualTo(ArtBackgroundMode.TRANSPARENT)
        assertThat(studio.artRecipe.photo).isNull()
        assertThat(studio.artPhotoBusy).isFalse()
    }

    @Test
    fun `transparent toggle keeps the photo waiting and photo toggle reuses it`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val viewModel = viewModel("activity-1")
        viewModel.uiState.first { !it.isLoading }
        viewModel.pickPhoto(uriFor(jpegBytes(64, 48)))
        val photo = viewModel.uiState.first {
            it.storyStudio.artRecipe.photo != null && !it.storyStudio.artPhotoBusy
        }.storyStudio.artRecipe.photo

        viewModel.selectBackground(ArtBackgroundMode.TRANSPARENT)
        val transparent = viewModel.uiState.first {
            it.storyStudio.artRecipe.background == ArtBackgroundMode.TRANSPARENT && !it.storyStudio.artPhotoBusy
        }.storyStudio
        assertThat(transparent.artRecipe.photo).isEqualTo(photo)

        viewModel.selectBackground(ArtBackgroundMode.PHOTO)
        val back = viewModel.uiState.first {
            it.storyStudio.artRecipe.background == ArtBackgroundMode.PHOTO && !it.storyStudio.artPhotoBusy
        }.storyStudio
        assertThat(back.artRecipe.photo).isEqualTo(photo)
    }

    @Test
    fun `a photo-less photo toggle stays transient and does not persist`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val viewModel = viewModel("activity-1")
        viewModel.uiState.first { !it.isLoading }

        viewModel.selectBackground(ArtBackgroundMode.PHOTO)

        val studio = viewModel.uiState.value.storyStudio
        assertThat(studio.artRecipe.background).isEqualTo(ArtBackgroundMode.PHOTO)
        assertThat(studio.artRecipe.photo).isNull()
        assertThat(ArtPhotoStore(context).load("activity-1").photo).isNull()
    }

    @Test
    fun `style edits keep the photo while the style store stays photo-free`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val artStore = ArtRecipeStore(context)
        val viewModel = viewModel("activity-1", artStore = artStore)
        viewModel.uiState.first { !it.isLoading }
        viewModel.pickPhoto(uriFor(jpegBytes(64, 48)))
        viewModel.uiState.first {
            it.storyStudio.artRecipe.photo != null && !it.storyStudio.artPhotoBusy
        }

        viewModel.selectArtFormat(ArtFormat.SQUARE)

        val studio = viewModel.uiState.value.storyStudio
        assertThat(studio.artRecipe.format).isEqualTo(ArtFormat.SQUARE)
        assertThat(studio.artRecipe.photo).isNotNull()
        assertThat(artStore.load().format).isEqualTo(ArtFormat.PORTRAIT_4_5)
    }

    @Test
    fun `a missing photo file falls back to transparent with a one-time warning`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ArtPhotoStore(context)
        val viewModel = viewModel("activity-1", photoStore = store)
        viewModel.uiState.first { !it.isLoading }
        viewModel.pickPhoto(uriFor(jpegBytes(64, 48)))
        val photo = viewModel.uiState.first {
            it.storyStudio.artRecipe.photo != null && !it.storyStudio.artPhotoBusy
        }.storyStudio.artRecipe.photo
        checkNotNull(photo)
        // Simulate the file vanishing outside the store (disk sweep, user data).
        // The metadata still references the photo, so the next load must fall
        // back to transparent with the one-time warning.
        File(context.filesDir, "${ArtPhotoStore.DIRECTORY}/${photo.photoId}.jpg").delete()

        val reloaded = viewModel("activity-1", photoStore = ArtPhotoStore(context))
        val studio = reloaded.uiState.first { !it.isLoading }.storyStudio

        assertThat(studio.artRecipe.background).isEqualTo(ArtBackgroundMode.TRANSPARENT)
        assertThat(studio.artRecipe.photo).isNull()
        assertThat(studio.artMissingPhotoWarning).isTrue()
        reloaded.dismissMissingPhotoWarning()
        assertThat(reloaded.uiState.value.storyStudio.artMissingPhotoWarning).isFalse()
    }

    @Test
    fun `remove asks first and then returns to transparent`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val viewModel = viewModel("activity-1")
        viewModel.uiState.first { !it.isLoading }
        viewModel.pickPhoto(uriFor(jpegBytes(64, 48)))
        viewModel.uiState.first {
            it.storyStudio.artRecipe.photo != null && !it.storyStudio.artPhotoBusy
        }

        viewModel.requestRemovePhoto()
        assertThat(viewModel.uiState.value.storyStudio.artShowRemoveConfirm).isTrue()
        viewModel.cancelRemovePhoto()
        assertThat(viewModel.uiState.value.storyStudio.artShowRemoveConfirm).isFalse()

        viewModel.requestRemovePhoto()
        viewModel.removePhoto()
        val studio = viewModel.uiState.first {
            it.storyStudio.artRecipe.photo == null && !it.storyStudio.artPhotoBusy
        }.storyStudio
        assertThat(studio.artRecipe.background).isEqualTo(ArtBackgroundMode.TRANSPARENT)
        assertThat(studio.artShowRemoveConfirm).isFalse()
    }

    @Test
    fun `remove deletes the file and leaves no metadata behind`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ArtPhotoStore(context)
        val viewModel = viewModel("activity-1", photoStore = store)
        viewModel.uiState.first { !it.isLoading }
        viewModel.pickPhoto(uriFor(jpegBytes(64, 48)))
        val photo = viewModel.uiState.first {
            it.storyStudio.artRecipe.photo != null && !it.storyStudio.artPhotoBusy
        }.storyStudio.artRecipe.photo
        checkNotNull(photo)

        viewModel.requestRemovePhoto()
        viewModel.removePhoto()
        viewModel.uiState.first {
            it.storyStudio.artRecipe.photo == null && !it.storyStudio.artPhotoBusy
        }

        assertThat(store.photoFile(photo.photoId)).doesNotExist()
        assertThat(store.metadataFile("activity-1")).doesNotExist()
        assertThat(store.load("activity-1").photo).isNull()
    }

    @Test
    fun `reset clears the style and the current photo without touching another activity`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ArtPhotoStore(context)
        val artStore = ArtRecipeStore(context)
        val viewModel = viewModel("activity-1", artStore = artStore, photoStore = store)
        viewModel.uiState.first { !it.isLoading }
        viewModel.pickPhoto(uriFor(jpegBytes(64, 48)))
        val photo = viewModel.uiState.first {
            it.storyStudio.artRecipe.photo != null && !it.storyStudio.artPhotoBusy
        }.storyStudio.artRecipe.photo
        checkNotNull(photo)
        viewModel.selectArtFont(com.meucoach.core.domain.story.ArtFont.ANTON)
        seedOtherPhoto(store, "activity-2")

        viewModel.resetArtRecipe()
        // resetArtRecipe clears the style synchronously and removes the
        // photo asynchronously; wait for the file to disappear.
        viewModel.uiState.first { it.storyStudio.artRecipe == ArtRecipe() }
        kotlinx.coroutines.withTimeoutOrNull(5_000L) {
            while (store.photoFile(photo.photoId).exists()) {
                kotlinx.coroutines.delay(10L)
            }
        }

        assertThat(artStore.load()).isEqualTo(ArtRecipe())
        assertThat(viewModel.uiState.value.storyStudio.artRecipe).isEqualTo(ArtRecipe())
        assertThat(store.photoFile(photo.photoId)).doesNotExist()
        assertThat(store.load("activity-1").photo).isNull()
        // Another activity's photo is never touched by the per-activity reset.
        assertThat(store.load("activity-2").photo).isNotNull()
    }

    @Test
    fun `delete keeps the photo in the trash and invalidates the exporter`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ArtPhotoStore(context)
        val exporter = FakeArtExporter()
        val viewModel = viewModel("activity-1", photoStore = store, exporter = exporter)
        viewModel.uiState.first { !it.isLoading }
        viewModel.pickPhoto(uriFor(jpegBytes(64, 48)))
        val photo = viewModel.uiState.first {
            it.storyStudio.artRecipe.photo != null && !it.storyStudio.artPhotoBusy
        }.storyStudio.artRecipe.photo
        checkNotNull(photo)
        val other = seedOtherPhoto(store, "activity-2")

        viewModel.deleteActivity()
        viewModel.uiState.first { it.deleted }

        // ADR 0109: the soft-delete keeps metadata + photo while in the trash.
        assertThat(store.photoFile(photo.photoId)).exists()
        assertThat(store.load("activity-1").photo).isEqualTo(photo)
        assertThat(store.metadataFile("activity-1")).exists()
        assertThat(store.photoFile(other.photoId)).exists()
        assertThat(store.load("activity-2").photo).isEqualTo(other)
        assertThat(exporter.invalidated).isTrue()
    }

    @Test
    fun `restoring a trashed activity brings the photo and art back`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ArtPhotoStore(context)
        val viewModel = viewModel("activity-1", photoStore = store)
        viewModel.uiState.first { !it.isLoading }
        viewModel.pickPhoto(uriFor(jpegBytes(64, 48)))
        val photo = viewModel.uiState.first {
            it.storyStudio.artRecipe.photo != null && !it.storyStudio.artPhotoBusy
        }.storyStudio.artRecipe.photo
        checkNotNull(photo)

        viewModel.deleteActivity()
        viewModel.uiState.first { it.deleted }
        assertThat(repository.restoreActivity("activity-1")).isTrue()

        val restored = viewModel("activity-1", photoStore = ArtPhotoStore(context))
        val studio = restored.uiState.first { !it.isLoading }.storyStudio
        assertThat(studio.artRecipe.background).isEqualTo(ArtBackgroundMode.PHOTO)
        assertThat(studio.artRecipe.photo).isEqualTo(photo)
        assertThat(studio.artMissingPhotoWarning).isFalse()
    }

    @Test
    fun `a failed delete preserves the photo and does not invalidate`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ArtPhotoStore(context)
        val exporter = FakeArtExporter()
        val viewModel = viewModel("activity-1", photoStore = store, exporter = exporter)
        viewModel.uiState.first { !it.isLoading }
        viewModel.pickPhoto(uriFor(jpegBytes(64, 48)))
        val photo = viewModel.uiState.first {
            it.storyStudio.artRecipe.photo != null && !it.storyStudio.artPhotoBusy
        }.storyStudio.artRecipe.photo
        checkNotNull(photo)
        // Soft-delete outside the ViewModel so its own delete returns false
        // (already deleted): the photo must survive a failed delete.
        repository.deleteActivity("activity-1")

        viewModel.deleteActivity()
        val state = viewModel.uiState.first { it.deleteError != null }

        assertThat(state.deleted).isFalse()
        assertThat(store.photoFile(photo.photoId)).exists()
        assertThat(store.load("activity-1").photo).isEqualTo(photo)
        assertThat(exporter.invalidated).isFalse()
    }

    @Test
    fun `template scale and block selection persist in the effective recipe`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val viewModel = viewModel("activity-1")
        viewModel.uiState.first { !it.isLoading }

        viewModel.selectTemplate(ArtTemplate.BOTTOM)
        viewModel.selectBlock(ArtBlock.ROUTE)
        viewModel.setTextScale(130)

        val studio = viewModel.uiState.value.storyStudio
        assertThat(studio.artRecipe.layout.template).isEqualTo(ArtTemplate.BOTTOM)
        assertThat(studio.artSelectedBlock).isEqualTo(ArtBlock.ROUTE)
        assertThat(studio.artRecipe.layout.textScalePercent).isEqualTo(130)
    }

    @Test
    fun `selecting poster applies the preset and preserves the recipe`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val viewModel = viewModel("activity-1")
        viewModel.uiState.first { !it.isLoading }
        viewModel.pickPhoto(uriFor(jpegBytes(64, 48)))
        val photo = viewModel.uiState.first {
            it.storyStudio.artRecipe.photo != null && !it.storyStudio.artPhotoBusy
        }.storyStudio.artRecipe.photo
        checkNotNull(photo)
        viewModel.selectArtFormat(ArtFormat.SQUARE)
        viewModel.toggleArtExtra(StoryExtra.DATE)
        viewModel.selectBlock(ArtBlock.DISTANCE)
        viewModel.nudgeBlock(ArtBlock.DISTANCE, 0.02f, 0f)
        viewModel.setTextScale(115)
        viewModel.selectArtFont(ArtFont.ANTON)
        viewModel.selectArtTextColor(ArtColor.CYAN)
        viewModel.selectArtRouteColor(ArtColor.BLUE)
        viewModel.selectArtScrim(ArtScrimMode.ON)
        val before = viewModel.uiState.value.storyStudio.artRecipe

        viewModel.selectTemplate(ArtTemplate.POSTER)

        val after = viewModel.uiState.value.storyStudio.artRecipe
        assertThat(after.layout.template).isEqualTo(ArtTemplate.POSTER)
        assertThat(after.font).isEqualTo(ArtFont.GEIST)
        assertThat(after.textColor).isEqualTo(ArtColor.WHITE)
        assertThat(after.routeColor).isEqualTo(ArtColor.CORAL)
        assertThat(after.scrim).isEqualTo(ArtScrimMode.OFF)
        assertThat(after.format).isEqualTo(ArtFormat.SQUARE)
        assertThat(after.extras).containsExactly(StoryExtra.DATE)
        assertThat(after.background).isEqualTo(ArtBackgroundMode.PHOTO)
        assertThat(after.photo).isEqualTo(photo)
        assertThat(after.layout.distanceOffset).isEqualTo(before.layout.distanceOffset)
        assertThat(after.layout.textScalePercent).isEqualTo(115)
        assertThat(after.routeStroke).isEqualTo(before.routeStroke)
        // The poster preset remains editable after it is applied.
        viewModel.selectArtFont(ArtFont.ANTON)
        assertThat(viewModel.uiState.value.storyStudio.artRecipe.font).isEqualTo(ArtFont.ANTON)
    }

    @Test
    fun `switching away from poster changes only the template`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val viewModel = viewModel("activity-1")
        viewModel.uiState.first { !it.isLoading }

        viewModel.selectTemplate(ArtTemplate.POSTER)
        val poster = viewModel.uiState.value.storyStudio.artRecipe
        viewModel.selectTemplate(ArtTemplate.CENTER)

        val centered = viewModel.uiState.value.storyStudio.artRecipe
        assertThat(centered.layout.template).isEqualTo(ArtTemplate.CENTER)
        assertThat(centered.copy(layout = centered.layout.copy(template = ArtTemplate.POSTER)))
            .isEqualTo(poster)
    }

    @Test
    fun `default and reset recipe keep top inter white lime with scrim on`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val viewModel = viewModel("activity-1")
        val initial = viewModel.uiState.first { !it.isLoading }.storyStudio.artRecipe
        assertThat(initial.layout.template).isEqualTo(ArtTemplate.TOP)
        assertThat(initial.font).isEqualTo(ArtFont.INTER)
        assertThat(initial.textColor).isEqualTo(ArtColor.WHITE)
        assertThat(initial.routeColor).isEqualTo(ArtColor.LIME)
        assertThat(initial.scrim).isEqualTo(ArtScrimMode.ON)

        viewModel.selectTemplate(ArtTemplate.POSTER)
        viewModel.resetArtRecipe()
        viewModel.uiState.first { it.storyStudio.artRecipe == ArtRecipe() }

        val reset = viewModel.uiState.value.storyStudio.artRecipe
        assertThat(reset.layout.template).isEqualTo(ArtTemplate.TOP)
        assertThat(reset.font).isEqualTo(ArtFont.INTER)
        assertThat(reset.textColor).isEqualTo(ArtColor.WHITE)
        assertThat(reset.routeColor).isEqualTo(ArtColor.LIME)
        assertThat(reset.scrim).isEqualTo(ArtScrimMode.ON)
    }

    @Test
    fun `switching to poster during rendering marks the export stale`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val exporter = FakeArtExporter()
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        exporter.gate = gate
        val viewModel = viewModel("activity-1", exporter = exporter)
        viewModel.uiState.first { !it.isLoading }

        viewModel.shareArt()
        viewModel.selectTemplate(ArtTemplate.POSTER)
        gate.complete(Unit)

        assertThat(viewModel.uiState.value.storyStudio.artExport).isEqualTo(ArtExportUiState.Stale)
    }

    @Test
    fun `text scale rejects out-of-range values`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val viewModel = viewModel("activity-1")
        viewModel.uiState.first { !it.isLoading }

        viewModel.setTextScale(75)
        viewModel.setTextScale(135)

        assertThat(viewModel.uiState.value.storyStudio.artRecipe.layout.textScalePercent).isEqualTo(100)
    }

    @Test
    fun `select-all enables move-all and single selection clears it`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val viewModel = viewModel("activity-1")
        viewModel.uiState.first { !it.isLoading }

        assertThat(viewModel.uiState.value.storyStudio.artMoveAllBlocks).isFalse()

        viewModel.selectAllBlocks()
        assertThat(viewModel.uiState.value.storyStudio.artMoveAllBlocks).isTrue()

        viewModel.selectBlock(ArtBlock.ROUTE)
        val studio = viewModel.uiState.value.storyStudio
        assertThat(studio.artMoveAllBlocks).isFalse()
        assertThat(studio.artSelectedBlock).isEqualTo(ArtBlock.ROUTE)
    }

    @Test
    fun `a single nudge moves only the selected block`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val viewModel = viewModel("activity-1")
        viewModel.uiState.first { !it.isLoading }

        viewModel.selectBlock(ArtBlock.DISTANCE)
        viewModel.nudgeBlock(ArtBlock.DISTANCE, 0.02f, 0f)

        val layout = viewModel.uiState.value.storyStudio.artRecipe.layout
        assertThat(layout.distanceOffset.dx).isCloseTo(0.02f, org.assertj.core.api.Assertions.within(0.02f))
        assertThat(layout.paceTimeOffset).isEqualTo(com.meucoach.core.domain.story.ArtOffset())
        assertThat(layout.extrasOffset).isEqualTo(com.meucoach.core.domain.story.ArtOffset())
        assertThat(layout.routeOffset).isEqualTo(com.meucoach.core.domain.story.ArtOffset())
        assertThat(layout.brandOffset).isEqualTo(com.meucoach.core.domain.story.ArtOffset())
    }

    @Test
    fun `a move-all nudge moves the five blocks by the same delta`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val viewModel = viewModel("activity-1")
        viewModel.uiState.first { !it.isLoading }

        viewModel.selectAllBlocks()
        viewModel.nudgeBlock(ArtBlock.DISTANCE, 0.02f, 0f)

        val layout = viewModel.uiState.value.storyStudio.artRecipe.layout
        val offsets = listOf(
            layout.distanceOffset,
            layout.paceTimeOffset,
            layout.extrasOffset,
            layout.routeOffset,
            layout.brandOffset,
        )
        assertThat(offsets).hasSize(5)
        offsets.forEach { offset ->
            assertThat(offset.dx).isCloseTo(0.02f, org.assertj.core.api.Assertions.within(0.02f))
            assertThat(offset.dy).isCloseTo(0f, org.assertj.core.api.Assertions.within(0.02f))
        }
    }

    @Test
    fun `a far nudge is clamped to the effective offset`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val viewModel = viewModel("activity-1")
        viewModel.uiState.first { !it.isLoading }

        viewModel.selectBlock(ArtBlock.PACE_TIME)
        repeat(30) { viewModel.nudgeBlock(ArtBlock.PACE_TIME, 0.02f, 0f) }

        val offset = viewModel.uiState.value.storyStudio.artRecipe.layout.paceTimeOffset
        assertThat(offset.dx).isLessThan(0.5f)
        // The stored value is already effective: clamping it again is stable.
        val second = viewModel.effectiveOffsetFor(ArtBlock.PACE_TIME, offset)
        if (second != null) {
            assertThat(second.dx).isCloseTo(offset.dx, org.assertj.core.api.Assertions.within(0.02f))
        }
    }

    @Test
    fun `photo save publishes a jpg and keeps the style store photo-free`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val artStore = ArtRecipeStore(context)
        val exporter = FakeArtExporter()
        val viewModel = viewModel("activity-1", artStore = artStore, exporter = exporter)
        viewModel.uiState.first { !it.isLoading }
        viewModel.pickPhoto(uriFor(jpegBytes(64, 48)))
        viewModel.uiState.first {
            it.storyStudio.artRecipe.photo != null && !it.storyStudio.artPhotoBusy
        }

        viewModel.saveArtPng()

        val export = viewModel.uiState.value.storyStudio.artExport
        assertThat(export).isInstanceOf(ArtExportUiState.Done::class.java)
        val done = export as ArtExportUiState.Done
        assertThat(done.forShare).isFalse()
        assertThat(done.savedToGallery).isTrue()
        val exported = exporter.exports.single().second
        assertThat(exported.background).isEqualTo(ArtBackgroundMode.PHOTO)
        assertThat(exported.photo).isNotNull()
        assertThat(artStore.load().background).isEqualTo(ArtBackgroundMode.TRANSPARENT)
        assertThat(artStore.load().photo).isNull()
    }

    @Test
    fun `photo share is consumed once and retry keeps the share target`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val exporter = FakeArtExporter()
        val viewModel = viewModel("activity-1", exporter = exporter)
        viewModel.uiState.first { !it.isLoading }
        viewModel.pickPhoto(uriFor(jpegBytes(64, 48)))
        viewModel.uiState.first {
            it.storyStudio.artRecipe.photo != null && !it.storyStudio.artPhotoBusy
        }

        exporter.result = ArtPngExport.Failure("Permission denied")
        viewModel.shareArt()
        assertThat(viewModel.uiState.value.storyStudio.artExport)
            .isEqualTo(ArtExportUiState.Error("Não foi possível gerar a imagem da arte. Tente novamente."))

        exporter.result = ArtPngExport.Published(
            uri = Uri.parse("content://media/external/images/9"),
            savedToGallery = true,
            reused = false,
        )
        viewModel.retryArtExport()

        val done = viewModel.uiState.value.storyStudio.artExport as ArtExportUiState.Done
        assertThat(done.forShare).isTrue()
        assertThat(exporter.exports).hasSize(2)
        assertThat(exporter.exports.map { it.first }).containsExactly(true, true)

        viewModel.consumeArtShare()
        assertThat(viewModel.uiState.value.storyStudio.artExport).isEqualTo(ArtExportUiState.Idle)
    }

    @Test
    fun `photo export changed during rendering is stale`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val exporter = FakeArtExporter()
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        exporter.gate = gate
        val viewModel = viewModel("activity-1", exporter = exporter)
        viewModel.uiState.first { !it.isLoading }
        viewModel.pickPhoto(uriFor(jpegBytes(64, 48)))
        viewModel.uiState.first {
            it.storyStudio.artRecipe.photo != null && !it.storyStudio.artPhotoBusy
        }

        viewModel.shareArt()
        viewModel.selectArtTextColor(ArtColor.CYAN)
        gate.complete(Unit)

        assertThat(viewModel.uiState.value.storyStudio.artExport).isEqualTo(ArtExportUiState.Stale)
    }

    @Test
    fun `an exporter stale result maps to the stale state`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val exporter = FakeArtExporter()
        exporter.result = ArtPngExport.Stale
        val viewModel = viewModel("activity-1", exporter = exporter)
        viewModel.uiState.first { !it.isLoading }

        viewModel.saveArtPng()

        assertThat(viewModel.uiState.value.storyStudio.artExport).isEqualTo(ArtExportUiState.Stale)
    }

    @Test
    fun `crop open update and apply persist the draft`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val viewModel = viewModel("activity-1")
        viewModel.uiState.first { !it.isLoading }
        viewModel.pickPhoto(uriFor(jpegBytes(200, 200)))
        viewModel.uiState.first {
            it.storyStudio.artRecipe.photo != null && !it.storyStudio.artPhotoBusy
        }

        viewModel.openCrop()
        assertThat(viewModel.uiState.value.storyStudio.artCropEditing).isTrue()
        viewModel.updateCrop(0.6f, 0.4f, 2f)
        assertThat(viewModel.uiState.value.storyStudio.artCropDraft.focusX).isEqualTo(0.6f)
        viewModel.applyCrop()
        val studio = viewModel.uiState.first {
            !it.storyStudio.artCropEditing && !it.storyStudio.artPhotoBusy
        }.storyStudio
        assertThat(studio.artRecipe.photo?.crop?.focusX).isEqualTo(0.6f)
        assertThat(studio.artRecipe.photo?.crop?.zoom).isEqualTo(2f)
        viewModel.openCrop()
        viewModel.cancelCrop()
        assertThat(viewModel.uiState.value.storyStudio.artCropEditing).isFalse()
    }

    @Test
    fun `loadPhotoSource decodes the stored photo at the requested max width`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val viewModel = viewModel("activity-1")
        viewModel.uiState.first { !it.isLoading }
        viewModel.pickPhoto(uriFor(jpegBytes(400, 200)))
        val studio = viewModel.uiState.first {
            it.storyStudio.artRecipe.photo != null && !it.storyStudio.artPhotoBusy
        }.storyStudio
        val photo = checkNotNull(studio.artRecipe.photo)

        val bitmap = checkNotNull(viewModel.loadPhotoSource(photo, maxWidth = 100))

        assertThat(bitmap.width).isEqualTo(100)
        assertThat(bitmap.height).isEqualTo(50)
        bitmap.recycle()
        val missing = photo.copy(photoId = UUID.randomUUID().toString())
        assertThat(viewModel.loadPhotoSource(missing, maxWidth = 100)).isNull()
    }

    @Test
    fun `a treadmill activity gets an art summary plan and shares it`() = runBlocking<Unit> {
        repository.saveImportedActivity(treadmillActivity(), "sha")
        val exporter = FakeArtExporter()
        val viewModel = viewModel("activity-1", exporter = exporter)
        val loaded = viewModel.uiState.first { !it.isLoading }.storyStudio

        assertThat(loaded.plan).isNull()
        val artPlan = checkNotNull(loaded.artPlan)
        assertThat(artPlan.route.points).isEmpty()
        assertThat(artPlan.distanceKm).isEqualTo(5.0)
        assertThat(loaded.extras.first { it.extra == StoryExtra.AVG_HR }.isAvailable).isTrue()

        viewModel.selectArtScrim(ArtScrimMode.OFF)
        viewModel.shareArt()
        viewModel.uiState.first { it.storyStudio.artExport is ArtExportUiState.Done }

        assertThat(exporter.exports).isNotEmpty()
        assertThat(exporter.exports.last().second.scrim).isEqualTo(ArtScrimMode.OFF)

        viewModel.consumeArtShare()
        viewModel.shareArtToInstagram()
        val instagram = viewModel.uiState.first {
            (it.storyStudio.artExport as? ArtExportUiState.Done)?.target == ArtShareTarget.INSTAGRAM
        }.storyStudio.artExport as ArtExportUiState.Done

        assertThat(instagram.target).isEqualTo(ArtShareTarget.INSTAGRAM)
    }

    @Test
    fun `photo film share publishes and consumes once`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val coordinator = FakeFilmCoordinator()
        val viewModel = viewModel("activity-1", filmCoordinator = coordinator)
        viewModel.uiState.first { !it.isLoading }
        viewModel.pickPhoto(uriFor(jpegBytes(64, 48)))
        viewModel.uiState.first {
            it.storyStudio.artRecipe.photo != null && !it.storyStudio.artPhotoBusy
        }

        viewModel.sharePhotoStory()
        assertThat(coordinator.enqueued).hasSize(1)
        assertThat(coordinator.enqueued.single().forShare).isTrue()
        coordinator.infos.value = listOf(
            filmWorkInfo(
                state = WorkInfo.State.SUCCEEDED,
                outputData = publishedFilmData("content://media/external/video/1", forShare = true),
            ),
        )
        val done = viewModel.photoFilm.first { it is PhotoFilmExportUiState.Done } as PhotoFilmExportUiState.Done

        assertThat(done.forShare).isTrue()
        assertThat(done.uri).isEqualTo(Uri.parse("content://media/external/video/1"))

        viewModel.consumePhotoStoryShare()
        assertThat(viewModel.photoFilm.value)
            .isEqualTo(PhotoFilmExportUiState.Idle)
    }

    @Test
    fun `photo film save publishes without opening the share`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val coordinator = FakeFilmCoordinator()
        val viewModel = viewModel("activity-1", filmCoordinator = coordinator)
        viewModel.uiState.first { !it.isLoading }
        viewModel.pickPhoto(uriFor(jpegBytes(64, 48)))
        viewModel.uiState.first {
            it.storyStudio.artRecipe.photo != null && !it.storyStudio.artPhotoBusy
        }

        viewModel.savePhotoStory()
        assertThat(coordinator.enqueued.single().forShare).isFalse()
        coordinator.infos.value = listOf(
            filmWorkInfo(
                state = WorkInfo.State.SUCCEEDED,
                outputData = publishedFilmData("content://media/external/video/1", forShare = false),
            ),
        )
        val done = viewModel.photoFilm.first { it is PhotoFilmExportUiState.Done } as PhotoFilmExportUiState.Done

        assertThat(done.forShare).isFalse()
        assertThat(done.savedToGallery).isTrue()
    }

    @Test
    fun `photo film reports progress while rendering`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val coordinator = FakeFilmCoordinator()
        val viewModel = viewModel("activity-1", filmCoordinator = coordinator)
        viewModel.uiState.first { !it.isLoading }
        viewModel.pickPhoto(uriFor(jpegBytes(64, 48)))
        viewModel.uiState.first {
            it.storyStudio.artRecipe.photo != null && !it.storyStudio.artPhotoBusy
        }

        val stateBeforeShare = viewModel.uiState.value
        viewModel.sharePhotoStory()
        val workId = UUID.randomUUID()
        coordinator.infos.value = listOf(
            filmWorkInfo(
                state = WorkInfo.State.RUNNING,
                id = workId,
                progress = workDataOf(
                    PhotoFilmExportWorker.KEY_PROGRESS to 0.5f,
                    PhotoFilmExportWorker.KEY_FOR_SHARE to true,
                ),
            ),
        )
        val exporting = viewModel.photoFilm.first {
            (it as? PhotoFilmExportUiState.Exporting)?.progress == 0.5f
        } as PhotoFilmExportUiState.Exporting

        assertThat(exporting.progress).isEqualTo(0.5f)
        assertThat(viewModel.uiState.value).isSameAs(stateBeforeShare)
        coordinator.infos.value = listOf(
            filmWorkInfo(
                state = WorkInfo.State.SUCCEEDED,
                id = workId,
                outputData = publishedFilmData("content://media/external/video/1", forShare = true),
            ),
        )
        viewModel.photoFilm.first { it is PhotoFilmExportUiState.Done }
    }

    @Test
    fun `photo film without a route stays idle`() = runBlocking<Unit> {
        repository.saveImportedActivity(treadmillActivity(), "sha")
        val coordinator = FakeFilmCoordinator()
        val viewModel = viewModel("activity-1", filmCoordinator = coordinator)
        viewModel.uiState.first { !it.isLoading }
        viewModel.pickPhoto(uriFor(jpegBytes(64, 48)))
        viewModel.uiState.first {
            it.storyStudio.artRecipe.photo != null && !it.storyStudio.artPhotoBusy
        }

        viewModel.sharePhotoStory()

        assertThat(viewModel.photoFilm.value)
            .isEqualTo(PhotoFilmExportUiState.Idle)
        assertThat(coordinator.enqueued).isEmpty()
    }

    @Test
    fun `photo film without a photo stays idle`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val coordinator = FakeFilmCoordinator()
        val viewModel = viewModel("activity-1", filmCoordinator = coordinator)
        viewModel.uiState.first { !it.isLoading }

        viewModel.sharePhotoStory()

        assertThat(viewModel.photoFilm.value)
            .isEqualTo(PhotoFilmExportUiState.Idle)
        assertThat(coordinator.enqueued).isEmpty()
    }

    @Test
    fun `photo film error surfaces and retry succeeds`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val coordinator = FakeFilmCoordinator()
        val failures = PhotoFilmExportFailureStore(context)
        val viewModel = viewModel("activity-1", filmCoordinator = coordinator, filmFailures = failures)
        viewModel.uiState.first { !it.isLoading }
        viewModel.pickPhoto(uriFor(jpegBytes(64, 48)))
        viewModel.uiState.first {
            it.storyStudio.artRecipe.photo != null && !it.storyStudio.artPhotoBusy
        }

        viewModel.sharePhotoStory()
        failures.saveFailure("activity-1", StoryMessages.FILM_EXPORT_FAILED)
        coordinator.infos.value = listOf(filmWorkInfo(state = WorkInfo.State.FAILED))
        val error = viewModel.photoFilm.first { it is PhotoFilmExportUiState.Error } as PhotoFilmExportUiState.Error
        assertThat(error.message).isEqualTo(StoryMessages.FILM_EXPORT_FAILED)

        viewModel.retryPhotoStory()
        assertThat(coordinator.enqueued).hasSize(2)
        assertThat(coordinator.enqueued.last().forShare).isTrue()
        coordinator.infos.value = listOf(
            filmWorkInfo(
                state = WorkInfo.State.SUCCEEDED,
                outputData = publishedFilmData("content://media/external/video/1", forShare = true),
            ),
        )
        viewModel.photoFilm.first { it is PhotoFilmExportUiState.Done }
    }

    @Test
    fun `photo film stale discards when the recipe changes mid-flight`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val coordinator = FakeFilmCoordinator()
        val viewModel = viewModel("activity-1", filmCoordinator = coordinator)
        viewModel.uiState.first { !it.isLoading }
        viewModel.pickPhoto(uriFor(jpegBytes(64, 48)))
        viewModel.uiState.first {
            it.storyStudio.artRecipe.photo != null && !it.storyStudio.artPhotoBusy
        }

        viewModel.sharePhotoStory()
        val workId = UUID.randomUUID()
        coordinator.infos.value = listOf(
            filmWorkInfo(
                state = WorkInfo.State.RUNNING,
                id = workId,
                progress = workDataOf(PhotoFilmExportWorker.KEY_PROGRESS to 0.2f),
            ),
        )
        viewModel.photoFilm.first { it is PhotoFilmExportUiState.Exporting }
        viewModel.selectTemplate(ArtTemplate.BOTTOM)

        assertThat(coordinator.cancelled).contains("activity-1")
        assertThat(viewModel.photoFilm.value).isEqualTo(PhotoFilmExportUiState.Stale)
        coordinator.infos.value = listOf(
            filmWorkInfo(
                state = WorkInfo.State.SUCCEEDED,
                id = workId,
                outputData = publishedFilmData("content://media/external/video/1", forShare = true),
            ),
        )
        assertThat(viewModel.photoFilm.value).isEqualTo(PhotoFilmExportUiState.Stale)
    }

    @Test
    fun `photo film cancel returns to idle`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val coordinator = FakeFilmCoordinator()
        val viewModel = viewModel("activity-1", filmCoordinator = coordinator)
        viewModel.uiState.first { !it.isLoading }
        viewModel.pickPhoto(uriFor(jpegBytes(64, 48)))
        viewModel.uiState.first {
            it.storyStudio.artRecipe.photo != null && !it.storyStudio.artPhotoBusy
        }

        viewModel.sharePhotoStory()
        val workId = UUID.randomUUID()
        coordinator.infos.value = listOf(
            filmWorkInfo(
                state = WorkInfo.State.RUNNING,
                id = workId,
                progress = workDataOf(PhotoFilmExportWorker.KEY_PROGRESS to 0.2f),
            ),
        )
        viewModel.photoFilm.first { it is PhotoFilmExportUiState.Exporting }
        viewModel.cancelPhotoStory()

        assertThat(coordinator.cancelled).contains("activity-1")
        viewModel.photoFilm.first { it is PhotoFilmExportUiState.Idle }
        coordinator.infos.value = listOf(
            filmWorkInfo(
                state = WorkInfo.State.SUCCEEDED,
                id = workId,
                outputData = publishedFilmData("content://media/external/video/1", forShare = true),
            ),
        )
        assertThat(viewModel.photoFilm.value)
            .isEqualTo(PhotoFilmExportUiState.Idle)
    }

    @Test
    fun `delete cancels the film work clears failures and invalidates the exporter`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val filmExporter = FakePhotoStoryExporter()
        val coordinator = FakeFilmCoordinator()
        val failures = PhotoFilmExportFailureStore(context)
        failures.saveFailure("activity-1", "erro")
        val viewModel = viewModel(
            "activity-1",
            filmExporter = filmExporter,
            filmCoordinator = coordinator,
            filmFailures = failures,
        )
        viewModel.uiState.first { !it.isLoading }

        viewModel.deleteActivity()
        viewModel.uiState.first { it.deleted }

        assertThat(filmExporter.invalidated).isTrue()
        assertThat(coordinator.cancelled).contains("activity-1")
        assertThat(failures.messageFor("activity-1")).isNull()
    }

    private fun viewModel(
        activityId: String,
        artStore: ArtRecipeStore = ArtRecipeStore(ApplicationProvider.getApplicationContext()),
        photoStore: ArtPhotoStore? = null,
        exporter: ArtPngExporter = FakeArtExporter(),
        filmExporter: PhotoStoryExporter = FakePhotoStoryExporter(),
        filmCoordinator: PhotoFilmExportCoordinator = FakeFilmCoordinator(),
        filmFailures: PhotoFilmExportFailureStore = PhotoFilmExportFailureStore(
            ApplicationProvider.getApplicationContext(),
        ),
    ): ActivityDetailViewModel {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val resolvedPhotoStore = photoStore ?: ArtPhotoStore(context)
        return ActivityDetailViewModel(
            savedStateHandle = SavedStateHandle(
                mapOf(ActivityDetailViewModel.ARG_ACTIVITY_ID to activityId),
            ),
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
            studio = StoryStudioController(
                exportDeps = StoryStudioExportDeps(
                    sessions = StorySessionResolver(plans),
                    mapRenderer = FakeMapRenderer(),
                    storyCoordinator = FakeCoordinator(),
                    storyFailures = StoryExportFailureStore(context),
                    storyRecipe = StoryRecipeStore(context),
                    storyIntro = StoryIntroStore(context),
                ),
                artDeps = StoryStudioArtDeps(
                    artRecipeStore = artStore,
                    artPhotoStore = resolvedPhotoStore,
                    artPhotoImporter = ArtPhotoImporter(context, resolvedPhotoStore),
                    artPhotoLoader = ArtPhotoLoader(resolvedPhotoStore),
                    artPngExporter = exporter,
                    photoStoryExporter = filmExporter,
                ),
                photoFilmDeps = PhotoFilmExportDeps(
                    coordinator = filmCoordinator,
                    failures = filmFailures,
                    artRecipeStore = artStore,
                ),
                appContext = context,
                profilePhotos = com.meucoach.app.profile.ProfilePhotoStore(context),
            ),
        )
    }

    private fun filmWorkInfo(
        state: WorkInfo.State,
        id: UUID = UUID.randomUUID(),
        progress: Data = Data.EMPTY,
        outputData: Data = Data.EMPTY,
    ): WorkInfo = WorkInfo(
        id = id,
        state = state,
        tags = setOf(PhotoFilmExportWorker.TAG),
        progress = progress,
        outputData = outputData,
        runAttemptCount = 0,
        generation = 0,
    )

    private fun publishedFilmData(
        uri: String,
        forShare: Boolean,
        savedToGallery: Boolean = true,
        reused: Boolean = false,
        coverUri: String? = null,
    ): Data = Data.Builder()
        .putString(PhotoFilmExportWorker.KEY_VIDEO_URI, uri)
        .putBoolean(PhotoFilmExportWorker.KEY_SAVED_TO_GALLERY, savedToGallery)
        .putBoolean(PhotoFilmExportWorker.KEY_FOR_SHARE, forShare)
        .putBoolean(PhotoFilmExportWorker.KEY_REUSED, reused)
        .apply { coverUri?.let { putString(PhotoFilmExportWorker.KEY_COVER_URI, it) } }
        .build()

    private class FakeFilmCoordinator : PhotoFilmExportCoordinator {
        data class Request(
            val activityId: String,
            val storyRecipe: StoryRecipe,
            val artRecipe: ArtRecipe,
            val photoRecord: ArtPhotoRecord,
            val forShare: Boolean,
        )

        val infos = MutableStateFlow<List<WorkInfo>>(emptyList())
        val enqueued = mutableListOf<Request>()
        val cancelled = mutableListOf<String>()

        override fun enqueue(
            activityId: String,
            storyRecipe: StoryRecipe,
            artRecipe: ArtRecipe,
            photoRecord: ArtPhotoRecord,
            forShare: Boolean,
        ) {
            enqueued += Request(activityId, storyRecipe, artRecipe, photoRecord, forShare)
        }

        override fun observe(activityId: String) = infos

        override fun cancel(activityId: String) {
            cancelled += activityId
        }
    }

    private suspend fun seedOtherPhoto(
        store: ArtPhotoStore,
        activityId: String,
    ): com.meucoach.core.domain.story.ArtPhotoRef {
        val photoId = java.util.UUID.randomUUID().toString()
        val bitmap = Bitmap.createBitmap(8, 6, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.RED)
        val file = store.photoFile(photoId)
        file.parentFile?.mkdirs()
        file.outputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output))
        }
        bitmap.recycle()
        val ref = com.meucoach.core.domain.story.ArtPhotoRef(photoId, activityId)
        store.save(activityId, ArtPhotoRecord(ArtBackgroundMode.PHOTO, ref))
        return ref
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

    private fun treadmillActivity() = ImportedActivity(
        source = ActivitySource.FIT,
        sport = Sport.RUNNING,
        startTime = Instant.parse("2026-10-25T08:17:10Z"),
        durationSec = 1_800,
        distanceM = 5_000.0,
        calories = 300,
        averageHeartRate = 148,
        samples = listOf(
            ActivitySample(offsetSec = 0, heartRate = 140),
            ActivitySample(offsetSec = 900, heartRate = 146),
            ActivitySample(offsetSec = 1_800, heartRate = 150),
        ),
    )

    private fun jpegBytes(width: Int, height: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.RED)
        val file = File(
            ApplicationProvider.getApplicationContext<Context>().cacheDir,
            "art-vm-source-${uriCounter++}.jpg",
        )
        file.outputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 95, output))
        }
        bitmap.recycle()
        return file.readBytes().also { file.delete() }
    }

    private fun uriFor(bytes: ByteArray): Uri {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val uri = Uri.parse("content://test/art-vm/${uriCounter++}")
        Shadows.shadowOf(context.contentResolver).registerInputStreamSupplier(uri) {
            ByteArrayInputStream(bytes)
        }
        return uri
    }

    private fun brokenUri(): Uri {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val uri = Uri.parse("content://test/art-vm/broken-${uriCounter++}")
        Shadows.shadowOf(context.contentResolver).registerInputStreamSupplier(uri) {
            throw java.io.FileNotFoundException("revoked")
        }
        return uri
    }

    private class FakeMapRenderer : MapBackgroundRenderer {
        override suspend fun render(
            boundingBox: com.meucoach.core.domain.story.BoundingBox,
            route: List<com.meucoach.core.domain.story.StoryGeoPoint>,
            width: Int,
            height: Int,
            style: com.meucoach.core.domain.story.StoryMapStyle,
            pitchDegrees: Float,
            bearingDegrees: Float,
        ): StoryMapSnapshot = StoryMapSnapshot(Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888), emptyList())
    }

    private class FakeCoordinator : StoryExportCoordinator {
        private val infos = kotlinx.coroutines.flow.MutableStateFlow<List<androidx.work.WorkInfo>>(emptyList())
        override fun observe(activityId: String) = infos
        override suspend fun start(
            activityId: String,
            recipe: com.meucoach.core.domain.story.StoryRecipe,
            mapBackground: StoryMapSnapshot?,
            palette: StoryPalette,
            isCancelled: () -> Boolean,
        ) = Unit

        override fun cancel(activityId: String) = Unit
    }

    private class FakeArtExporter : ArtPngExporter {
        var result: ArtPngExport = ArtPngExport.Published(
            uri = Uri.parse("content://media/external/images/1"),
            savedToGallery = true,
            reused = false,
        )
        var gate: kotlinx.coroutines.CompletableDeferred<Unit>? = null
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

    private class FakePhotoStoryExporter : PhotoStoryExporter {
        var invalidated = false

        override suspend fun export(
            plan: com.meucoach.core.domain.story.StoryPlan,
            localDate: java.time.LocalDate?,
            recipe: ArtRecipe,
            activityId: String,
            forShare: Boolean,
            onProgress: suspend (Float) -> Unit,
            currentRecipe: suspend () -> ArtRecipe,
        ): PhotoStoryExport = PhotoStoryExport.Published(
            uri = Uri.parse("content://media/external/video/1"),
            savedToGallery = true,
            reused = false,
        )

        override suspend fun invalidate() {
            invalidated = true
        }
    }
}
