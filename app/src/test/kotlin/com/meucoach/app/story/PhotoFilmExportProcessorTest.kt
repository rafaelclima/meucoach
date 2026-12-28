package com.meucoach.app.story

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtColor
import com.meucoach.core.domain.story.ArtLayout
import com.meucoach.core.domain.story.ArtPhotoRef
import com.meucoach.core.domain.story.ArtRecipe
import com.meucoach.core.domain.story.ArtScrimMode
import com.meucoach.core.domain.story.ArtTemplate
import com.meucoach.core.domain.story.StoryDuration
import com.meucoach.core.domain.story.StoryExtra
import com.meucoach.core.domain.story.StoryPlan
import com.meucoach.core.domain.story.StoryRecipe
import com.meucoach.core.domain.story.StoryRouteStroke
import com.meucoach.core.model.ActivitySample
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.Sport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The processor is the whole background foto viva export minus WorkManager
 * plumbing: plan, effective recipe, current-photo staleness, progress/ETA and
 * the outcome mapping are covered here without running the codec loop
 * (ADR 0108).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PhotoFilmExportProcessorTest {
    private lateinit var context: Context
    private lateinit var database: MeuCoachDatabase
    private lateinit var repository: ActivityRepository
    private lateinit var photoStore: ArtPhotoStore
    private val profiles: ProfileRepository by lazy {
        ProfileRepository(
            database = database,
            clock = Clock.fixed(Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC),
        )
    }
    private val plans: TrainingPlanRepository by lazy {
        TrainingPlanRepository(
            database = database,
            clock = Clock.fixed(Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC),
        )
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, ArtPhotoStore.DIRECTORY).deleteRecursively()
        photoStore = ArtPhotoStore(context)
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
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `rebuilds the effective recipe and exports with the deterministic plan`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val photo = seedPhoto("activity-1", PHOTO_ID)
        val record = ArtPhotoRecord(ArtBackgroundMode.PHOTO, photo)
        val style = ArtRecipe(
            format = com.meucoach.core.domain.story.ArtFormat.PORTRAIT_9_16,
            extras = listOf(StoryExtra.DATE),
            textColor = ArtColor.CYAN,
            routeColor = ArtColor.CORAL,
            routeStroke = StoryRouteStroke.DASHED,
            scrim = ArtScrimMode.OFF,
            layout = ArtLayout(template = ArtTemplate.BOTTOM, textScalePercent = 110),
        )
        val storyRecipe = StoryRecipe(duration = StoryDuration.SEC_45, extras = listOf(StoryExtra.DATE))
        val published = PhotoStoryExport.Published(
            uri = Uri.parse("content://media/external/video/1"),
            savedToGallery = true,
            reused = false,
            coverUri = Uri.parse("content://media/external/images/2"),
        )
        val exporter = FakeExporter(result = published)

        val outcome = processor(exporter).export(
            activityId = "activity-1",
            storyRecipe = storyRecipe,
            artStyle = style,
            photoRecord = record,
            forShare = true,
            onProgress = { _, _ -> },
        )

        assertThat(outcome).isEqualTo(PhotoFilmExportOutcome.Completed(published))
        assertThat(exporter.calls).isEqualTo(1)
        assertThat(exporter.renderedActivityId).isEqualTo("activity-1")
        assertThat(exporter.renderedForShare).isTrue()
        assertThat(exporter.renderedRecipe)
            .isEqualTo(style.copy(background = ArtBackgroundMode.PHOTO, photo = photo))
        assertThat(exporter.renderedPlan?.durationSec).isEqualTo(45f)
        assertThat(exporter.renderedLocalDate).isEqualTo(LocalDate.of(2026, 10, 24))
    }

    @Test
    fun `reports a missing gps plan as a definitive failure`() = runBlocking<Unit> {
        repository.saveImportedActivity(indoorActivity(), "sha")
        val exporter = FakeExporter()
        val photo = seedPhoto("activity-1", PHOTO_ID)

        val outcome = processor(exporter).export(
            activityId = "activity-1",
            storyRecipe = StoryRecipe(),
            artStyle = ArtRecipe(),
            photoRecord = ArtPhotoRecord(ArtBackgroundMode.PHOTO, photo),
            forShare = false,
            onProgress = { _, _ -> },
        )

        assertThat(outcome).isEqualTo(PhotoFilmExportOutcome.Failed(StoryMessages.MISSING_GPS))
        assertThat(exporter.calls).isZero()
    }

    @Test
    fun `reports a record without a photo as a failure before rendering`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val exporter = FakeExporter()

        val outcome = processor(exporter).export(
            activityId = "activity-1",
            storyRecipe = StoryRecipe(),
            artStyle = ArtRecipe(),
            photoRecord = ArtPhotoRecord(ArtBackgroundMode.TRANSPARENT, null),
            forShare = false,
            onProgress = { _, _ -> },
        )

        assertThat(outcome).isEqualTo(PhotoFilmExportOutcome.Failed(StoryMessages.FILM_EXPORT_FAILED))
        assertThat(exporter.calls).isZero()
    }

    @Test
    fun `rejects a photo owned by another activity`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val exporter = FakeExporter()
        val foreign = ArtPhotoRef(photoId = PHOTO_ID, activityId = "activity-2")

        val outcome = processor(exporter).export(
            activityId = "activity-1",
            storyRecipe = StoryRecipe(),
            artStyle = ArtRecipe(),
            photoRecord = ArtPhotoRecord(ArtBackgroundMode.PHOTO, foreign),
            forShare = false,
            onProgress = { _, _ -> },
        )

        assertThat(outcome).isEqualTo(PhotoFilmExportOutcome.Failed(StoryMessages.FILM_EXPORT_FAILED))
        assertThat(exporter.calls).isZero()
    }

    @Test
    fun `maps exporter stale and failure outcomes`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val photo = seedPhoto("activity-1", PHOTO_ID)
        val record = ArtPhotoRecord(ArtBackgroundMode.PHOTO, photo)

        val stale = processor(FakeExporter(result = PhotoStoryExport.Stale)).export(
            activityId = "activity-1",
            storyRecipe = StoryRecipe(),
            artStyle = ArtRecipe(),
            photoRecord = record,
            forShare = true,
            onProgress = { _, _ -> },
        )
        val failed = processor(FakeExporter(result = PhotoStoryExport.Failure("falha técnica"))).export(
            activityId = "activity-1",
            storyRecipe = StoryRecipe(),
            artStyle = ArtRecipe(),
            photoRecord = record,
            forShare = true,
            onProgress = { _, _ -> },
        )

        assertThat(stale).isEqualTo(PhotoFilmExportOutcome.Stale)
        assertThat(failed).isEqualTo(PhotoFilmExportOutcome.Failed("falha técnica"))
    }

    @Test
    fun `forwards fraction and eta from the codec loop`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val photo = seedPhoto("activity-1", PHOTO_ID)
        val exporter = FakeExporter(
            result = published(),
            fractions = listOf(0.25f, 0.5f, 1f),
        )
        var nowMs = 1_000L
        val updates = mutableListOf<Pair<Float, Int?>>()

        processor(exporter).export(
            activityId = "activity-1",
            storyRecipe = StoryRecipe(),
            artStyle = ArtRecipe(),
            photoRecord = ArtPhotoRecord(ArtBackgroundMode.PHOTO, photo),
            forShare = false,
            onProgress = { fraction, etaSec -> updates += fraction to etaSec },
            atMs = { nowMs.also { nowMs += 500 } },
        )

        assertThat(updates.map { it.first }).containsExactly(0.25f, 0.5f, 1f)
        assertThat(updates.map { it.second }).containsExactly(null, 1, 0)
    }

    @Test
    fun `current recipe provider reflects the photo record at publish time`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        seedPhoto("activity-1", PHOTO_ID)
        val replacement = ArtPhotoRef(photoId = PHOTO_ID_2, activityId = "activity-1")
        val style = ArtRecipe(textColor = ArtColor.CYAN)
        val exporter = FakeExporter(
            result = published(),
            onExport = { seedPhoto("activity-1", PHOTO_ID_2) },
            captureCurrentRecipe = true,
        )

        processor(exporter).export(
            activityId = "activity-1",
            storyRecipe = StoryRecipe(),
            artStyle = style,
            photoRecord = ArtPhotoRecord(ArtBackgroundMode.PHOTO, ArtPhotoRef(PHOTO_ID, "activity-1")),
            forShare = true,
            onProgress = { _, _ -> },
        )

        assertThat(exporter.currentRecipeResult)
            .isEqualTo(style.copy(background = ArtBackgroundMode.PHOTO, photo = replacement))
    }

    @Test
    fun `turns an unexpected exporter error into a failed outcome`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val photo = seedPhoto("activity-1", PHOTO_ID)

        val outcome = processor(FakeExporter(error = IllegalStateException("sem codec"))).export(
            activityId = "activity-1",
            storyRecipe = StoryRecipe(),
            artStyle = ArtRecipe(),
            photoRecord = ArtPhotoRecord(ArtBackgroundMode.PHOTO, photo),
            forShare = false,
            onProgress = { _, _ -> },
        )

        assertThat(outcome).isEqualTo(PhotoFilmExportOutcome.Failed(StoryMessages.FILM_EXPORT_FAILED))
    }

    @Test
    fun `propagates cancellation instead of reporting a failure`() = runBlocking<Unit> {
        repository.saveImportedActivity(gpsActivity(), "sha")
        val photo = seedPhoto("activity-1", PHOTO_ID)
        val exporter = FakeExporter(error = CancellationException("Foto viva cancelada."))

        val thrown = runCatching {
            processor(exporter).export(
                activityId = "activity-1",
                storyRecipe = StoryRecipe(),
                artStyle = ArtRecipe(),
                photoRecord = ArtPhotoRecord(ArtBackgroundMode.PHOTO, photo),
                forShare = false,
                onProgress = { _, _ -> },
            )
        }

        assertThat(thrown.exceptionOrNull()).isInstanceOf(CancellationException::class.java)
    }

    private fun processor(exporter: PhotoStoryExporter): PhotoFilmExportProcessor = PhotoFilmExportProcessor(
        planLoader = StoryPlanLoader(
            repository = repository,
            profiles = profiles,
            sessions = StorySessionResolver(plans),
        ),
        exporter = exporter,
        photoStore = photoStore,
    )

    private suspend fun seedPhoto(activityId: String, photoId: String): ArtPhotoRef {
        val bitmap = Bitmap.createBitmap(8, 6, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.RED)
        val file = photoStore.photoFile(photoId)
        file.parentFile?.mkdirs()
        file.outputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output))
        }
        bitmap.recycle()
        val ref = ArtPhotoRef(photoId = photoId, activityId = activityId)
        photoStore.save(activityId, ArtPhotoRecord(ArtBackgroundMode.PHOTO, ref))
        return ref
    }

    private fun published(): PhotoStoryExport.Published = PhotoStoryExport.Published(
        uri = Uri.parse("content://media/external/video/1"),
        savedToGallery = true,
        reused = false,
    )

    private class FakeExporter(
        private val result: PhotoStoryExport? = null,
        private val fractions: List<Float> = emptyList(),
        private val error: Throwable? = null,
        private val onExport: suspend () -> Unit = {},
        private val captureCurrentRecipe: Boolean = false,
    ) : PhotoStoryExporter {
        var calls: Int = 0
        var renderedPlan: StoryPlan? = null
        var renderedLocalDate: LocalDate? = null
        var renderedRecipe: ArtRecipe? = null
        var renderedActivityId: String? = null
        var renderedForShare: Boolean? = null
        var currentRecipeResult: ArtRecipe? = null

        override suspend fun export(
            plan: StoryPlan,
            localDate: LocalDate?,
            recipe: ArtRecipe,
            activityId: String,
            forShare: Boolean,
            onProgress: suspend (progress: Float) -> Unit,
            currentRecipe: suspend () -> ArtRecipe,
        ): PhotoStoryExport {
            calls += 1
            renderedPlan = plan
            renderedLocalDate = localDate
            renderedRecipe = recipe
            renderedActivityId = activityId
            renderedForShare = forShare
            onExport()
            if (captureCurrentRecipe) currentRecipeResult = currentRecipe()
            error?.let { throw it }
            fractions.forEach { onProgress(it) }
            return result ?: PhotoStoryExport.Failure(StoryMessages.FILM_EXPORT_FAILED)
        }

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

    private fun indoorActivity() = ImportedActivity(
        source = ActivitySource.FIT,
        sport = Sport.RUNNING,
        startTime = Instant.parse("2026-10-24T08:17:10Z"),
        durationSec = 1_800,
        distanceM = 5_000.0,
        samples = listOf(
            ActivitySample(offsetSec = 0, heartRate = 140, speedMps = 2.7),
            ActivitySample(offsetSec = 900, heartRate = 150, speedMps = 2.8),
            ActivitySample(offsetSec = 1_800, heartRate = 160, speedMps = 2.9),
        ),
    )

    private companion object {
        const val PHOTO_ID = "3f2504e0-4f89-41d3-9a0c-0305e82c3301"
        const val PHOTO_ID_2 = "3f2504e0-4f89-41d3-9a0c-0305e82c3302"
    }
}
