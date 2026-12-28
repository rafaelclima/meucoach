package com.meucoach.app.importer

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.application.AutoCompleteRaceFromActivity
import com.meucoach.app.firstrun.FirstActionType
import com.meucoach.app.firstrun.FirstRunMetricsStore
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.app.importer.RaceAutoCompletionStore
import com.meucoach.app.time.FakeTimeProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.db.entity.ImportJobStatus
import com.meucoach.core.data.epoch.DataEpochStore
import com.meucoach.core.data.importer.ImportResult
import com.meucoach.core.data.importer.ImportService
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.NewRaceEvent
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.RaceEventOutcome
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.model.RaceCompletionSource
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.RaceStatus
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StagedImportProcessorTest {
    private lateinit var context: Context
    private lateinit var database: MeuCoachDatabase
    private lateinit var repository: ActivityRepository
    private lateinit var staging: ImportStaging
    private lateinit var firstRunMetrics: FirstRunMetricsStore
    private lateinit var firstRunTips: FirstRunTipStore
    private lateinit var processor: StagedImportProcessor

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, ImportStaging.RELATIVE_DIR).deleteRecursively()
        database =
            Room
                .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        repository = ActivityRepository(database)
        staging = ImportStaging(context)
        firstRunMetrics = FirstRunMetricsStore(
            context = context,
            clock = Clock.fixed(Instant.parse("2026-11-06T12:00:00Z"), ZoneOffset.UTC),
            prefsName = "import-metrics-${System.nanoTime()}",
        )
        firstRunTips = FirstRunTipStore(context, prefsName = "import-tips-${System.nanoTime()}")
        processor = StagedImportProcessor(
            staging = staging,
            importService = ImportService(database, repository),
            firstRunMetrics = firstRunMetrics,
            firstRunTips = firstRunTips,
        )
    }

    @After
    fun tearDown() {
        database.close()
        File(context.filesDir, ImportStaging.RELATIVE_DIR).deleteRecursively()
    }

    @Test
    fun `imports a staged gpx and deletes the copy`() {
        runBlocking {
            val staged = staging.stage(Uri.fromFile(sourceFile("corrida.gpx", gpx())))

            val result = processor.process(staged.relativePath, staged.displayName, staged.mime)

            assertThat(result).isInstanceOf(ImportResult.Imported::class.java)
            assertThat(repository.listActivitySummaries()).hasSize(1)
            assertThat(database.importJobDao().getAll().single().status).isEqualTo(ImportJobStatus.DONE)
            assertThat(File(context.filesDir, staged.relativePath)).doesNotExist()
            val json = firstRunMetrics.toJson()
            assertThat(json.getString(FirstRunMetricsStore.KEY_FIRST_ACTION_TYPE))
                .isEqualTo(FirstActionType.IMPORT.name)
            assertThat(json.getString(FirstRunMetricsStore.KEY_FIRST_ACTION_AT)).isNotBlank()
        }
    }

    @Test
    fun `a duplicate import never becomes the first action`() {
        runBlocking {
            val source = sourceFile("corrida.gpx", gpx())
            val first = staging.stage(Uri.fromFile(source))
            assertThat(processor.process(first.relativePath, first.displayName, first.mime))
                .isInstanceOf(ImportResult.Imported::class.java)
            firstRunMetrics.reset()

            val second = staging.stage(Uri.fromFile(source))
            val duplicate = processor.process(second.relativePath, second.displayName, second.mime)

            assertThat(duplicate).isInstanceOf(ImportResult.Duplicate::class.java)
            assertThat(firstRunMetrics.toJson().isNull(FirstRunMetricsStore.KEY_FIRST_ACTION_TYPE)).isTrue()
        }
    }

    @Test
    fun `an accepted import arms the first-import tip`() {
        runBlocking {
            val staged = staging.stage(Uri.fromFile(sourceFile("corrida.gpx", gpx())))

            val result = processor.process(staged.relativePath, staged.displayName, staged.mime)

            assertThat(result).isInstanceOf(ImportResult.Imported::class.java)
            assertThat(firstRunTips.isDue(FirstRunTipIds.FIRST_IMPORT)).isTrue()
        }
    }

    @Test
    fun `a failed import does not arm the first-import tip`() {
        runBlocking {
            val staged = staging.stage(Uri.fromFile(sourceFile("notas.txt", "não é treino".toByteArray())))

            processor.process(staged.relativePath, staged.displayName, staged.mime)

            assertThat(firstRunTips.isPending(FirstRunTipIds.FIRST_IMPORT)).isFalse()
        }
    }

    @Test
    fun `keeps the failed job and deletes the staged copy`() {
        runBlocking {
            val staged = staging.stage(Uri.fromFile(sourceFile("notas.txt", "não é treino".toByteArray())))

            val result = processor.process(staged.relativePath, staged.displayName, staged.mime)

            assertThat(result).isInstanceOf(ImportResult.Failed::class.java)
            assertThat(database.importJobDao().getAll().single().status).isEqualTo(ImportJobStatus.FAILED)
            assertThat(File(context.filesDir, staged.relativePath)).doesNotExist()
            assertThat(firstRunMetrics.toJson().isNull(FirstRunMetricsStore.KEY_FIRST_ACTION_TYPE)).isTrue()
        }
    }

    @Test
    fun `skips and cleans staging when there is no profile`() {
        runBlocking {
            val clock = Clock.fixed(Instant.parse("2026-11-06T12:00:00Z"), ZoneOffset.UTC)
            val guarded = StagedImportProcessor(
                staging = staging,
                importService = ImportService(database, repository),
                profiles = ProfileRepository(database, clock),
                epochStore = DataEpochStore(context, clock, prefsName = "import-epoch-${System.nanoTime()}"),
            )
            val staged = staging.stage(Uri.fromFile(sourceFile("corrida.gpx", gpx())))

            val result = guarded.process(staged.relativePath, staged.displayName, staged.mime)

            assertThat(result).isEqualTo(ImportResult.Skipped)
            assertThat(File(context.filesDir, staged.relativePath)).doesNotExist()
            assertThat(repository.listActivitySummaries()).isEmpty()
            assertThat(database.importJobDao().getAll()).isEmpty()
        }
    }

    @Test
    fun `throws when the staged file disappeared`() {
        assertThatThrownBy {
            runBlocking { processor.process("imports/sumiu.fit", "sumiu.fit", null) }
        }.isInstanceOf(IOException::class.java)
    }

    @Test
    fun `a matching import auto-completes the planned race`() {
        runBlocking {
            val zone = ZoneId.of("America/Sao_Paulo")
            val clock = Clock.fixed(Instant.parse("2026-11-08T15:00:00Z"), ZoneOffset.UTC)
            val timeProvider = FakeTimeProvider(
                instant = LocalDate.of(2026, 11, 8).atTime(12, 0).atZone(zone).toInstant(),
                zone = zone,
            )
            val raceEvents = RaceEventRepository(database, clock)
            val event = raceEvents.create(
                NewRaceEvent(RaceDistance.FIVE_K, LocalDate.of(2026, 11, 8)),
            ) as RaceEventOutcome.Saved
            val processor = StagedImportProcessor(
                staging = staging,
                importService = ImportService(database, repository),
                autoCompleteRaceFromActivity = AutoCompleteRaceFromActivity(
                    raceEvents = raceEvents,
                    activities = repository,
                    executions = SessionExecutionRepository(database, clock),
                    declines = RaceAutoCompletionStore(
                        context,
                        "processor-race-${System.nanoTime()}",
                    ),
                    timeProvider = timeProvider,
                ),
            )
            val staged = staging.stage(Uri.fromFile(sourceFile("prova.gpx", raceGpx(type = "running", points = 11))))

            val result = processor.process(staged.relativePath, staged.displayName, staged.mime)

            assertThat(result).isInstanceOf(ImportResult.Imported::class.java)
            val firstActivityId = (result as ImportResult.Imported).activityId
            val completed = raceEvents.getById(event.event.id)!!
            assertThat(completed.status).isEqualTo(RaceStatus.COMPLETED)
            assertThat(completed.completionSource).isEqualTo(RaceCompletionSource.AUTO_IMPORT)
            assertThat(completed.activityId).isEqualTo(firstActivityId)
            assertThat(SessionExecutionRepository(database, clock).listAll()).isEmpty()

            val secondStaged = staging.stage(
                Uri.fromFile(sourceFile("prova-2.gpx", raceGpx(type = "running", points = 11))),
            )
            val duplicate = processor.process(secondStaged.relativePath, secondStaged.displayName, secondStaged.mime)

            assertThat(duplicate).isInstanceOf(ImportResult.Duplicate::class.java)
            assertThat((duplicate as ImportResult.Duplicate).activityId).isEqualTo(firstActivityId)
            val afterDuplicate = raceEvents.getById(event.event.id)!!
            assertThat(afterDuplicate.status).isEqualTo(RaceStatus.COMPLETED)
            assertThat(afterDuplicate.activityId).isEqualTo(firstActivityId)
            assertThat(repository.listActivitySummaries()).hasSize(1)
        }
    }

    @Test
    fun `importing a run above the profile max heart rate keeps the profile unchanged`() {
        runBlocking {
            val clock = Clock.fixed(Instant.parse("2026-11-06T12:00:00Z"), ZoneOffset.UTC)
            val profiles = ProfileRepository(database, clock)
            profiles.saveProfile(
                com.meucoach.core.model.AthleteProfile(
                    id = "athlete-1",
                    birthDate = LocalDate.of(1988, 1, 1),
                    sex = com.meucoach.core.model.Sex.MALE,
                    maxHeartRateObserved = 185,
                    timezone = "UTC",
                ),
            )
            val processor = StagedImportProcessor(
                staging = staging,
                importService = ImportService(database, repository),
                profiles = profiles,
            )
            val staged = staging.stage(Uri.fromFile(sourceFile("pico.gpx", gpxWithHeartRate(peak = 186))))

            val result = processor.process(staged.relativePath, staged.displayName, staged.mime)

            assertThat(result).isInstanceOf(ImportResult.Imported::class.java)
            val summary = repository.listActivitySummaries().single()
            assertThat(summary.maxHeartRate).isEqualTo(186)
            assertThat(profiles.getProfile()?.maxHeartRateObserved).isEqualTo(185)
        }
    }

    private fun sourceFile(name: String, bytes: ByteArray): File = File(context.cacheDir, name).apply {
        parentFile?.mkdirs()
        writeBytes(bytes)
    }

    @Test
    fun `a matching import without declared modality does not auto-complete the planned race`() {
        runBlocking {
            val zone = ZoneId.of("America/Sao_Paulo")
            val clock = Clock.fixed(Instant.parse("2026-11-08T15:00:00Z"), ZoneOffset.UTC)
            val timeProvider = FakeTimeProvider(
                instant = LocalDate.of(2026, 11, 8).atTime(12, 0).atZone(zone).toInstant(),
                zone = zone,
            )
            val raceEvents = RaceEventRepository(database, clock)
            val event = raceEvents.create(
                NewRaceEvent(RaceDistance.FIVE_K, LocalDate.of(2026, 11, 8)),
            ) as RaceEventOutcome.Saved
            val processor = StagedImportProcessor(
                staging = staging,
                importService = ImportService(database, repository),
                autoCompleteRaceFromActivity = AutoCompleteRaceFromActivity(
                    raceEvents = raceEvents,
                    activities = repository,
                    executions = SessionExecutionRepository(database, clock),
                    declines = RaceAutoCompletionStore(
                        context,
                        "processor-race-unknown-${System.nanoTime()}",
                    ),
                    timeProvider = timeProvider,
                ),
            )
            val staged = staging.stage(Uri.fromFile(sourceFile("prova-unknown.gpx", raceGpx(type = "running"))))

            val result = processor.process(staged.relativePath, staged.displayName, staged.mime)

            assertThat(result).isInstanceOf(ImportResult.Imported::class.java)
            val stillPlanned = raceEvents.getById(event.event.id)!!
            assertThat(stillPlanned.status).isEqualTo(RaceStatus.PLANNED)
            assertThat(stillPlanned.activityId).isNull()
            assertThat(repository.listActivitySummaries()).hasSize(1)
        }
    }

    private fun raceGpx(type: String = "street", points: Int = 6): ByteArray = buildString {
        append("""<?xml version="1.0" encoding="UTF-8"?>""")
        append("""<gpx version="1.1" creator="meucoach.test" xmlns="http://www.topografix.com/GPX/1/1">""")
        append("<trk><type>$type</type><trkseg>")
        val stepDegrees = if (points > 1) 0.009 * 5 / (points - 1) else 0.0
        for (index in 0 until points) {
            val longitude = -35.21 + index * stepDegrees
            append(
                """<trkpt lat="-5.79" lon="${"%.5f".format(java.util.Locale.US, longitude)}">""" +
                    """<time>2026-11-08T10:${"%02d".format(java.util.Locale.US, index)}:00Z</time></trkpt>""",
            )
        }
        append("</trkseg></trk></gpx>")
    }.toByteArray()

    private fun gpxWithHeartRate(peak: Int): ByteArray =
        """
        <?xml version="1.0" encoding="UTF-8"?>
        <gpx version="1.1" creator="meucoach.test"
             xmlns="http://www.topografix.com/GPX/1/1"
             xmlns:gpxtpx="http://www.garmin.com/xmlschemas/TrackPointExtension/v1">
          <trk>
            <type>running</type>
            <trkseg>
              <trkpt lat="-5.79" lon="-35.21">
                <time>2026-11-06T10:00:00Z</time>
                <extensions>
                  <gpxtpx:TrackPointExtension>
                    <gpxtpx:hr>150</gpxtpx:hr>
                  </gpxtpx:TrackPointExtension>
                </extensions>
              </trkpt>
              <trkpt lat="-5.79" lon="-35.20">
                <time>2026-11-06T10:10:00Z</time>
                <extensions>
                  <gpxtpx:TrackPointExtension>
                    <gpxtpx:hr>$peak</gpxtpx:hr>
                  </gpxtpx:TrackPointExtension>
                </extensions>
              </trkpt>
            </trkseg>
          </trk>
        </gpx>
        """.trimIndent().toByteArray()

    private fun gpx(): ByteArray =
        """
        <?xml version="1.0" encoding="UTF-8"?>
        <gpx version="1.1" creator="meucoach.test" xmlns="http://www.topografix.com/GPX/1/1">
          <trk>
            <type>running</type>
            <trkseg>
              <trkpt lat="-5.79" lon="-35.21"><time>2026-10-24T08:17:10Z</time></trkpt>
              <trkpt lat="-5.79" lon="-35.20"><time>2026-10-24T08:18:10Z</time></trkpt>
            </trkseg>
          </trk>
        </gpx>
        """.trimIndent().toByteArray()
}
