package com.meucoach.core.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.db.entity.ImportJobStatus
import com.meucoach.core.data.db.testJob
import com.meucoach.core.data.health.HealthSyncStore
import com.meucoach.core.model.ActivityLap
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySample
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ActivityRepositoryTest {
    private lateinit var context: Context
    private lateinit var database: MeuCoachDatabase
    private lateinit var repository: ActivityRepository
    private lateinit var userData: UserDataRepository
    private val fixedClock = Clock.fixed(Instant.parse("2023-11-14T13:00:00Z"), ZoneOffset.UTC)
    private var nextId = 0
    private var nextAlternateId = 0

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database =
            Room
                .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        repository =
            ActivityRepository(
                database = database,
                clock = fixedClock,
                zoneId = ZoneId.of("America/Sao_Paulo"),
                idGenerator = { "activity-${++nextId}" },
                alternateIdGenerator = { "alternate-${++nextAlternateId}" },
            )
        userData =
            UserDataRepository(
                database,
                HealthSyncStore(context, prefsName = "activity-test-${System.nanoTime()}"),
                fixedClock,
            )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `saves lists and opens an imported activity`() {
        runBlocking {
            val imported = importedActivity()

            val saved = repository.saveImportedActivity(imported, "sha", "imports/activity.fit")

            assertThat(saved).isEqualTo(SaveActivityResult.Saved("activity-1"))
            val summaries = repository.listActivitySummaries()
            assertThat(summaries).hasSize(1)
            val summary = summaries.single()
            assertThat(summary.id).isEqualTo("activity-1")
            assertThat(summary.distance.meters).isEqualTo(5_000.0)
            assertThat(summary.hasDistance).isTrue()
            assertThat(summary.averagePace).isEqualTo(Pace.fromSecondsPerKm(360))
            assertThat(summary.zoneId).isEqualTo("America/Sao_Paulo")
            assertThat(repository.observeActivitySummaries().first()).hasSize(1)

            val stored = repository.openActivity("activity-1")
            assertThat(stored).isNotNull()
            assertThat(stored?.imported).isEqualTo(imported)
            assertThat(stored?.importedAt).isEqualTo(fixedClock.instant())
            assertThat(stored?.zoneId).isEqualTo("America/Sao_Paulo")
            assertThat(stored?.localDate).isEqualTo(LocalDate.of(2023, 11, 14))
            assertThat(stored?.rawFilePath).isEqualTo("imports/activity.fit")
            assertThat(stored?.sourceFileSha256).isEqualTo("sha")
            assertThat(stored?.sampleWarning).isNull()
            assertThat(stored?.importWarnings).isEmpty()
            assertThat(
                stored
                    ?.imported
                    ?.laps
                    ?.single()
                    ?.distanceM,
            ).isEqualTo(2_500.0)
        }
    }

    @Test
    fun `round-trips a missing distance as null with summary hasDistance false`() {
        runBlocking {
            val imported =
                importedActivity(distanceM = null).copy(
                    laps = listOf(ActivityLap(index = 0, durationSec = 900, distanceM = null)),
                )

            repository.saveImportedActivity(imported, "sha-no-distance", "imports/no-distance.fit")

            val summary = repository.listActivitySummaries().single()
            assertThat(summary.hasDistance).isFalse()
            assertThat(summary.distance.meters).isZero()
            assertThat(summary.calculatedPace).isNull()
            val stored = repository.openActivity("activity-1")
            assertThat(stored?.imported?.distanceM).isNull()
            assertThat(
                stored
                    ?.imported
                    ?.laps
                    ?.single()
                    ?.distanceM,
            ).isNull()
        }
    }

    @Test
    fun `persists import warnings and updates them on replacement`() {
        runBlocking {
            val tcx = importedActivity(source = ActivitySource.TCX)
            repository.saveImportedActivity(
                imported = tcx,
                sourceFileSha256 = "tcx-warning",
                warnings = listOf("Aviso inicial", "Aviso inicial", " "),
            )
            assertThat(repository.openActivity("activity-1")?.importWarnings)
                .containsExactly("Aviso inicial")

            val fit = importedActivity(source = ActivitySource.FIT)
            val replaced =
                repository.saveImportedActivity(
                    imported = fit,
                    sourceFileSha256 = "fit-warning",
                    warnings = listOf("O arquivo tinha mais de uma sessão; só a primeira foi importada."),
                )
            assertThat(replaced).isInstanceOf(SaveActivityResult.Replaced::class.java)
            assertThat(repository.openActivity("activity-1")?.importWarnings)
                .containsExactly("O arquivo tinha mais de uma sessão; só a primeira foi importada.")

            val entity = database.activityDao().findById("activity-1")!!
            database.activityDao().update(entity.copy(importWarnings = "{not-json"))
            assertThat(repository.openActivity("activity-1")?.importWarnings).isEmpty()
        }
    }

    @Test
    fun `round-trips treadmill modality source and incline`() {
        runBlocking {
            val imported =
                importedActivity().copy(
                    sport = Sport.TREADMILL,
                    subSport = "treadmill",
                    modality = ActivityModality.TREADMILL,
                    modalitySource = ModalitySource.USER,
                    inclinePercent = 1.0,
                )

            val saved = repository.saveImportedActivity(imported, "sha-treadmill")
            assertThat(saved).isInstanceOf(SaveActivityResult.Saved::class.java)

            val summary = repository.listActivitySummaries().single()
            assertThat(summary.modality).isEqualTo(ActivityModality.TREADMILL)
            assertThat(summary.modalitySource).isEqualTo(ModalitySource.USER)

            val stored = repository.openActivity((saved as SaveActivityResult.Saved).id)
            assertThat(stored?.imported).isEqualTo(imported)
        }
    }

    @Test
    fun `user correction of modality overwrites parser provenance and can be cleared`() {
        runBlocking {
            val imported =
                importedActivity().copy(
                    sport = Sport.TREADMILL,
                    subSport = "treadmill",
                    modality = ActivityModality.TREADMILL,
                    modalitySource = ModalitySource.PARSER,
                )
            repository.saveImportedActivity(imported, "sha-modality")

            assertThat(repository.updateModality("activity-1", ActivityModality.OUTDOOR)).isTrue()
            var stored = repository.openActivity("activity-1")
            assertThat(stored?.imported?.modality).isEqualTo(ActivityModality.OUTDOOR)
            assertThat(stored?.imported?.modalitySource).isEqualTo(ModalitySource.USER)

            assertThat(
                repository.updateModality("activity-1", ActivityModality.TREADMILL, inclinePercent = 1.5),
            ).isTrue()
            stored = repository.openActivity("activity-1")
            assertThat(stored?.imported?.modality).isEqualTo(ActivityModality.TREADMILL)
            assertThat(stored?.imported?.inclinePercent).isEqualTo(1.5)

            assertThat(repository.updateModality("activity-1", ActivityModality.UNKNOWN)).isTrue()
            stored = repository.openActivity("activity-1")
            assertThat(stored?.imported?.modality).isEqualTo(ActivityModality.UNKNOWN)
            assertThat(stored?.imported?.modalitySource).isNull()
            assertThat(stored?.imported?.inclinePercent).isNull()

            assertThat(repository.updateModality("missing", ActivityModality.OUTDOOR)).isFalse()
        }
    }

    @Test
    fun `heals an unknown legacy modality from route evidence`() {
        runBlocking {
            val imported = importedActivity(distanceM = 1_300.0).copy(samples = routeSamples())
            repository.saveImportedActivity(imported, "sha-heal")
            val stored = repository.openActivity("activity-1")!!

            assertThat(repository.healModalityFromRoute(stored)).isTrue()

            val healed = repository.openActivity("activity-1")
            assertThat(healed?.imported?.modality).isEqualTo(ActivityModality.OUTDOOR)
            assertThat(healed?.imported?.modalitySource).isEqualTo(ModalitySource.PARSER)
            assertThat(repository.healModalityFromRoute(healed!!)).isFalse()
        }
    }

    @Test
    fun `does not heal without route evidence or a claimed treadmill`() {
        runBlocking {
            repository.saveImportedActivity(importedActivity(), "sha-no-route")
            val noRoute = repository.openActivity("activity-1")!!
            assertThat(repository.healModalityFromRoute(noRoute)).isFalse()
            assertThat(repository.openActivity("activity-1")?.imported?.modality)
                .isEqualTo(ActivityModality.UNKNOWN)

            val treadmill =
                importedActivity(distanceM = 1_300.0).copy(
                    sport = Sport.TREADMILL,
                    modality = ActivityModality.TREADMILL,
                    modalitySource = ModalitySource.PARSER,
                    samples = routeSamples(),
                )
            repository.saveImportedActivity(treadmill, "sha-treadmill-route")
            val claimed = repository.openActivity("activity-2")!!
            assertThat(repository.healModalityFromRoute(claimed)).isFalse()
            assertThat(repository.openActivity("activity-2")?.imported?.modality)
                .isEqualTo(ActivityModality.TREADMILL)
        }
    }

    @Test
    fun `open with modality heal updates route evidence in the same read`() {
        runBlocking {
            val imported = importedActivity(distanceM = 1_300.0).copy(samples = routeSamples())
            repository.saveImportedActivity(imported, "sha-heal-open")

            val healed = repository.openActivityWithModalityHeal("activity-1")

            assertThat(healed?.imported?.modality).isEqualTo(ActivityModality.OUTDOOR)
            assertThat(healed?.imported?.modalitySource).isEqualTo(ModalitySource.PARSER)
            assertThat(healed?.imported?.samples).hasSize(imported.samples.size)
            assertThat(database.activityDao().findById("activity-1")?.modality)
                .isEqualTo(ActivityModality.OUTDOOR)
            assertThat(database.activityDao().findById("activity-1")?.modalitySource)
                .isEqualTo(ModalitySource.PARSER)
            assertThat(repository.openActivity("activity-1")?.imported?.modality)
                .isEqualTo(ActivityModality.OUTDOOR)

            val again = repository.openActivityWithModalityHeal("activity-1")
            assertThat(again?.imported?.modality).isEqualTo(ActivityModality.OUTDOOR)
            assertThat(repository.openActivityWithModalityHeal("missing")).isNull()
        }
    }

    @Test
    fun `open with modality heal leaves no route and treadmill rows untouched`() {
        runBlocking {
            repository.saveImportedActivity(importedActivity(), "sha-no-route-open")
            val noRoute = repository.openActivityWithModalityHeal("activity-1")
            assertThat(noRoute?.imported?.modality).isEqualTo(ActivityModality.UNKNOWN)
            assertThat(database.activityDao().findById("activity-1")?.modality)
                .isEqualTo(ActivityModality.UNKNOWN)

            val treadmill =
                importedActivity(distanceM = 1_300.0).copy(
                    sport = Sport.TREADMILL,
                    modality = ActivityModality.TREADMILL,
                    modalitySource = ModalitySource.PARSER,
                    samples = routeSamples(),
                )
            repository.saveImportedActivity(treadmill, "sha-treadmill-open")
            val claimed = repository.openActivityWithModalityHeal("activity-2")
            assertThat(claimed?.imported?.modality).isEqualTo(ActivityModality.TREADMILL)
            assertThat(claimed?.imported?.modalitySource).isEqualTo(ModalitySource.PARSER)
            assertThat(database.activityDao().findById("activity-2")?.modality)
                .isEqualTo(ActivityModality.TREADMILL)
        }
    }

    private fun routeSamples() = (0..11).map { index ->
        ActivitySample(
            offsetSec = index * 60,
            latitude = -5.79 + index * 0.001,
            longitude = -35.21,
            heartRate = 145,
        )
    }

    @Test
    fun `reports the last activity import for load freshness`() {
        runBlocking {
            assertThat(repository.lastImportedAt()).isNull()
            assertThat(repository.observeLastImportedAt().first()).isNull()

            val saved = repository.saveImportedActivity(importedActivity(), "sha") as SaveActivityResult.Saved

            assertThat(repository.lastImportedAt()).isEqualTo(fixedClock.instant())
            assertThat(repository.observeLastImportedAt().first()).isEqualTo(fixedClock.instant())

            repository.deleteActivity(saved.id)

            assertThat(repository.lastImportedAt()).isNull()
        }
    }

    @Test
    fun `observeAny is true only when a non-trashed activity exists`() {
        runBlocking {
            assertThat(repository.observeAny().first()).isFalse()

            val saved = repository.saveImportedActivity(importedActivity(), "sha-any") as SaveActivityResult.Saved

            assertThat(repository.observeAny().first()).isTrue()

            repository.deleteActivity(saved.id)

            assertThat(repository.observeAny().first()).isFalse()
        }
    }

    @Test
    fun `windowed summaries and global scalars ignore old and trashed rows`() {
        runBlocking {
            val oldStart = Instant.parse("2023-09-01T10:00:00Z")
            val recentStart = Instant.parse("2023-11-14T10:00:00Z")
            repository.saveImportedActivity(importedActivity(start = oldStart), "sha-old")
            repository.saveImportedActivity(
                importedActivity(source = ActivitySource.FIT, start = recentStart),
                "sha-recent-fit",
            )
            repository.saveImportedActivity(
                importedActivity(source = ActivitySource.GPX, start = recentStart),
                "sha-recent-gpx",
            )
            val trashed =
                repository.saveImportedActivity(
                    importedActivity(start = Instant.parse("2023-11-10T10:00:00Z")),
                    "sha-trashed",
                ) as SaveActivityResult.Saved
            repository.deleteActivity(trashed.id)

            val since = Instant.parse("2023-11-01T00:00:00Z")
            val windowed = repository.observeActivitySummariesSince(since).first()
            assertThat(windowed.map { it.id }).containsExactly("activity-2")
            assertThat(windowed.single().sources)
                .containsExactly(ActivitySource.FIT, ActivitySource.GPX)
            // Boundary is inclusive: since == startTime keeps the activity.
            assertThat(repository.observeActivitySummariesSince(recentStart).first().map { it.id })
                .containsExactly("activity-2")
            assertThat(repository.listActivitySummaries()).hasSize(2)

            assertThat(repository.observeLastActivitySummary().first()?.id).isEqualTo("activity-2")
            assertThat(repository.observeLastActivitySummary().first()?.sources)
                .containsExactly(ActivitySource.FIT, ActivitySource.GPX)
            assertThat(repository.observeFirstActivityAt().first()).isEqualTo(oldStart)

            // Window past every activity: the list empties but the scalars still answer.
            assertThat(
                repository.observeActivitySummariesSince(Instant.parse("2024-01-01T00:00:00Z")).first(),
            ).isEmpty()
            assertThat(repository.observeLastActivitySummary().first()?.startTime).isEqualTo(recentStart)
            assertThat(repository.observeFirstActivityAt().first()).isEqualTo(oldStart)
        }
    }

    @Test
    fun `duplicate file hash returns the existing activity`() {
        runBlocking {
            val imported = importedActivity()

            val first = repository.saveImportedActivity(imported, "same-hash")
            val second = repository.saveImportedActivity(imported, "same-hash")

            assertThat(first).isEqualTo(SaveActivityResult.Saved("activity-1"))
            assertThat(second).isEqualTo(SaveActivityResult.Duplicate("activity-1"))
            assertThat(repository.listActivitySummaries()).hasSize(1)
        }
    }

    @Test
    fun `treadmill fit and running gpx of the same session stay one activity`() {
        runBlocking {
            val fit =
                importedActivity(source = ActivitySource.FIT).copy(
                    sport = Sport.TREADMILL,
                    subSport = "treadmill",
                    modality = ActivityModality.TREADMILL,
                    modalitySource = ModalitySource.PARSER,
                )
            val gpx = importedActivity(source = ActivitySource.GPX)

            assertThat(repository.saveImportedActivity(fit, "fit-sha", "imports/run.fit"))
                .isEqualTo(SaveActivityResult.Saved("activity-1"))
            assertThat(repository.saveImportedActivity(gpx, "gpx-sha", "imports/run.gpx"))
                .isEqualTo(SaveActivityResult.Duplicate("activity-1"))

            val summaries = repository.listActivitySummaries()
            assertThat(summaries).hasSize(1)
            assertThat(summaries.single().sport).isEqualTo(Sport.TREADMILL)
            assertThat(summaries.single().modality).isEqualTo(ActivityModality.TREADMILL)
            assertThat(summaries.single().sources)
                .containsExactly(ActivitySource.FIT, ActivitySource.GPX)
            assertThat(repository.openActivity("activity-1")?.alternates).hasSize(1)
        }
    }

    @Test
    fun `replaces tcx with fit and keeps the previous file as alternate`() {
        runBlocking {
            val tcx = importedActivity(source = ActivitySource.TCX)
            val fit = importedActivity(source = ActivitySource.FIT, sampleCount = 10)

            assertThat(repository.saveImportedActivity(tcx, "tcx-sha", "imports/run.tcx"))
                .isEqualTo(SaveActivityResult.Saved("activity-1"))
            assertThat(repository.saveImportedActivity(fit, "fit-sha", "imports/run.fit"))
                .isEqualTo(SaveActivityResult.Replaced("activity-1", ActivitySource.TCX))

            assertThat(repository.listActivitySummaries()).hasSize(1)
            assertThat(repository.listActivitySummaries().single().sources)
                .containsExactly(ActivitySource.FIT, ActivitySource.TCX)
            assertThat(
                repository
                    .observeActivitySummaries()
                    .first()
                    .single()
                    .sources,
            ).containsExactly(ActivitySource.FIT, ActivitySource.TCX)
            val stored = repository.openActivity("activity-1")
            assertThat(stored?.imported?.source).isEqualTo(ActivitySource.FIT)
            assertThat(stored?.imported?.samples).hasSize(10)
            assertThat(stored?.sourceFileSha256).isEqualTo("fit-sha")
            assertThat(stored?.alternates).hasSize(1)
            val alternate = stored!!.alternates.single()
            assertThat(alternate.source).isEqualTo(ActivitySource.TCX)
            assertThat(alternate.sourceFileSha256).isEqualTo("tcx-sha")
            assertThat(alternate.rawFilePath).isEqualTo("imports/run.tcx")
            assertThat(alternate.sampleCount).isEqualTo(2)
            val exported = JSONObject(userData.exportJson()).getJSONArray("activities").getJSONObject(0)
            assertThat(exported.getJSONArray("alternates").length()).isEqualTo(1)
            assertThat(exported.getJSONArray("alternates").getJSONObject(0).getString("source"))
                .isEqualTo("TCX")
        }
    }

    @Test
    fun `keeps a lower priority file as alternate instead of replacing`() {
        runBlocking {
            val fit = importedActivity(source = ActivitySource.FIT, sampleCount = 10)
            val tcx = importedActivity(source = ActivitySource.TCX)

            assertThat(repository.saveImportedActivity(fit, "fit-sha", "imports/run.fit"))
                .isEqualTo(SaveActivityResult.Saved("activity-1"))
            assertThat(repository.saveImportedActivity(tcx, "tcx-sha", "imports/run.tcx"))
                .isEqualTo(SaveActivityResult.Duplicate("activity-1"))
            assertThat(repository.saveImportedActivity(tcx, "tcx-sha", "imports/run.tcx"))
                .isEqualTo(SaveActivityResult.Duplicate("activity-1"))

            val stored = repository.openActivity("activity-1")
            assertThat(stored?.imported?.source).isEqualTo(ActivitySource.FIT)
            assertThat(stored?.imported?.samples).hasSize(10)
            assertThat(stored?.alternates).hasSize(1)
            assertThat(stored!!.alternates.single().source).isEqualTo(ActivitySource.TCX)
            assertThat(repository.listActivitySummaries().single().sources)
                .containsExactly(ActivitySource.FIT, ActivitySource.TCX)
        }
    }

    @Test
    fun `replaces the same source when the new file has more samples`() {
        runBlocking {
            val sparse = importedActivity(source = ActivitySource.FIT, sampleCount = 2)
            val rich = importedActivity(source = ActivitySource.FIT, sampleCount = 5)

            repository.saveImportedActivity(sparse, "sparse-sha")
            assertThat(repository.saveImportedActivity(rich, "rich-sha"))
                .isEqualTo(SaveActivityResult.Replaced("activity-1", ActivitySource.FIT))

            val stored = repository.openActivity("activity-1")
            assertThat(stored?.imported?.samples).hasSize(5)
            assertThat(stored?.sourceFileSha256).isEqualTo("rich-sha")
            assertThat(stored?.alternates?.single()?.sampleCount).isEqualTo(2)
        }
    }

    @Test
    fun `keeps the same source with fewer samples as alternate`() {
        runBlocking {
            val rich = importedActivity(source = ActivitySource.FIT, sampleCount = 5)
            val sparse = importedActivity(source = ActivitySource.FIT, sampleCount = 2)

            repository.saveImportedActivity(rich, "rich-sha")
            assertThat(repository.saveImportedActivity(sparse, "sparse-sha"))
                .isEqualTo(SaveActivityResult.Duplicate("activity-1"))

            val stored = repository.openActivity("activity-1")
            assertThat(stored?.imported?.samples).hasSize(5)
            assertThat(stored?.sourceFileSha256).isEqualTo("rich-sha")
            assertThat(stored?.alternates?.single()?.sampleCount).isEqualTo(2)
            assertThat(repository.listActivitySummaries().single().sources)
                .containsExactly(ActivitySource.FIT)
        }
    }

    @Test
    fun `creates a new activity outside the dedup tolerance`() {
        runBlocking {
            val first = importedActivity()
            val later = importedActivity(start = Instant.parse("2023-11-14T10:00:02Z"))

            assertThat(repository.saveImportedActivity(first, "first-sha"))
                .isEqualTo(SaveActivityResult.Saved("activity-1"))
            assertThat(repository.saveImportedActivity(later, "later-sha"))
                .isEqualTo(SaveActivityResult.Saved("activity-2"))

            assertThat(repository.listActivitySummaries()).hasSize(2)
        }
    }

    @Test
    fun `reimporting a soft deleted file conflicts with the trash`() {
        runBlocking {
            val imported = importedActivity()
            val saved = repository.saveImportedActivity(imported, "sha") as SaveActivityResult.Saved
            assertThat(repository.deleteActivity(saved.id)).isTrue()
            assertThat(repository.listActivitySummaries()).isEmpty()
            assertThat(
                repository
                    .observeTrash()
                    .first()
                    .single()
                    .id,
            ).isEqualTo(saved.id)

            assertThat(repository.saveImportedActivity(imported, "sha"))
                .isEqualTo(SaveActivityResult.ConflictingTrash(saved.id))
            assertThat(repository.listActivitySummaries()).isEmpty()

            assertThat(repository.restoreActivity(saved.id)).isTrue()
            assertThat(repository.listActivitySummaries()).hasSize(1)
            assertThat(repository.openActivity(saved.id)?.sourceFileSha256).isEqualTo("sha")
        }
    }

    @Test
    fun `reimporting another format of a soft deleted activity conflicts with the trash`() {
        runBlocking {
            val fit = importedActivity(source = ActivitySource.FIT)
            val saved = repository.saveImportedActivity(fit, "fit-sha") as SaveActivityResult.Saved
            assertThat(repository.deleteActivity(saved.id)).isTrue()

            val tcx = importedActivity(source = ActivitySource.TCX)
            assertThat(repository.saveImportedActivity(tcx, "tcx-sha"))
                .isEqualTo(SaveActivityResult.ConflictingTrash(saved.id))
            val gpx = importedActivity(source = ActivitySource.GPX)
            assertThat(repository.saveImportedActivity(gpx, "gpx-sha"))
                .isEqualTo(SaveActivityResult.ConflictingTrash(saved.id))

            assertThat(repository.listActivitySummaries()).isEmpty()
            assertThat(repository.observeTrash().first()).hasSize(1)
            assertThat(database.activityDao().getAllIncludingDeleted()).hasSize(1)
            assertThat(repository.openActivity(saved.id)).isNull()
        }
    }

    @Test
    fun `reimporting another format of an active activity still deduplicates`() {
        runBlocking {
            val fit = importedActivity(source = ActivitySource.FIT)
            val saved = repository.saveImportedActivity(fit, "fit-sha") as SaveActivityResult.Saved

            val tcx = importedActivity(source = ActivitySource.TCX)
            assertThat(repository.saveImportedActivity(tcx, "tcx-sha"))
                .isEqualTo(SaveActivityResult.Duplicate(saved.id))
            assertThat(repository.listActivitySummaries()).hasSize(1)
        }
    }

    @Test
    fun `purges only trashed activities older than the cutoff`() {
        runBlocking {
            val saved = repository.saveImportedActivity(importedActivity()) as SaveActivityResult.Saved
            repository.deleteActivity(saved.id, Instant.parse("2026-11-01T12:00:00Z"))
            assertThat(database.activityDao().findByIdIncludingDeleted(saved.id)?.deletedAt)
                .isEqualTo(Instant.parse("2026-11-01T12:00:00Z").toEpochMilli())

            val tooEarly = repository.purgeTrashBefore(Instant.parse("2026-11-08T11:59:59Z"))
            assertThat(tooEarly).isEmpty()
            assertThat(repository.openActivity(saved.id)).isNull()
            assertThat(database.sampleBlobDao().getForActivity(saved.id)).isNotNull()

            val purged = repository.purgeTrashBefore(Instant.parse("2026-11-08T12:00:00Z"))
            assertThat(purged).hasSize(1)
            assertThat(purged.single().id).isEqualTo(saved.id)
            assertThat(database.activityDao().findByIdIncludingDeleted(saved.id)).isNull()
            assertThat(database.lapDao().getForActivity(saved.id)).isEmpty()
            assertThat(database.sampleBlobDao().getForActivity(saved.id)).isNull()
        }
    }

    // ADR 0105: file-less Health Connect imports key on (source, sourceId).

    @Test
    fun `health connect resync is idempotent without stacking alternates`() {
        runBlocking {
            val imported = importedActivity(source = ActivitySource.HEALTH_CONNECT, sampleCount = 0)
            val saved = repository.saveImportedActivity(imported) as SaveActivityResult.Saved

            assertThat(repository.saveImportedActivity(imported))
                .isEqualTo(SaveActivityResult.Duplicate(saved.id))
            assertThat(repository.listActivitySummaries()).hasSize(1)
            assertThat(repository.openActivity(saved.id)?.alternates).isEmpty()
        }
    }

    @Test
    fun `health connect resync conflicts with the trash instead of resurrecting`() {
        runBlocking {
            val imported = importedActivity(source = ActivitySource.HEALTH_CONNECT, sampleCount = 0)
            val saved = repository.saveImportedActivity(imported) as SaveActivityResult.Saved
            assertThat(repository.deleteActivity(saved.id)).isTrue()

            assertThat(repository.saveImportedActivity(imported))
                .isEqualTo(SaveActivityResult.ConflictingTrash(saved.id))
            assertThat(repository.listActivitySummaries()).isEmpty()
            assertThat(repository.observeTrash().first().single().id).isEqualTo(saved.id)
        }
    }

    @Test
    fun `fit replaces health connect and a resync does not stack its alternate`() {
        runBlocking {
            val health = importedActivity(source = ActivitySource.HEALTH_CONNECT, sampleCount = 0)
            val saved = repository.saveImportedActivity(health) as SaveActivityResult.Saved
            val fit = importedActivity(source = ActivitySource.FIT)

            assertThat(repository.saveImportedActivity(fit, "fit-sha"))
                .isEqualTo(SaveActivityResult.Replaced(saved.id, ActivitySource.HEALTH_CONNECT))
            assertThat(repository.openActivity(saved.id)?.alternates).hasSize(1)

            assertThat(repository.saveImportedActivity(health))
                .isEqualTo(SaveActivityResult.Duplicate(saved.id))
            assertThat(repository.openActivity(saved.id)?.alternates).hasSize(1)
            assertThat(repository.listActivitySummaries()).hasSize(1)
        }
    }

    @Test
    fun `a tcx file replaces its whole-kilometer health connect duplicate`() {
        // ADR 0105 amendment (device evidence): the Health Connect writer
        // floored 4.899 m to 4.000 m; same start and duration still identify
        // the run, and the richer file becomes canonical.
        runBlocking {
            val healthConnect = importedActivity(
                source = ActivitySource.HEALTH_CONNECT,
                durationSec = 1_750,
                distanceM = 4_000.0,
                sampleCount = 0,
            )
            val saved = repository.saveImportedActivity(healthConnect) as SaveActivityResult.Saved
            val tcx = importedActivity(
                source = ActivitySource.TCX,
                durationSec = 1_750,
                distanceM = 4_899.0,
            )

            assertThat(repository.saveImportedActivity(tcx, "tcx-sha"))
                .isEqualTo(SaveActivityResult.Replaced(saved.id, ActivitySource.HEALTH_CONNECT))
            assertThat(repository.listActivitySummaries()).hasSize(1)
            val opened = repository.openActivity(saved.id)
            assertThat(opened?.sourceFileSha256).isEqualTo("tcx-sha")
            assertThat(opened?.alternates?.map { it.source })
                .containsExactly(ActivitySource.HEALTH_CONNECT)
        }
    }

    @Test
    fun `permanent delete removes a trashed activity and its children`() {
        runBlocking {
            val saved = repository.saveImportedActivity(importedActivity()) as SaveActivityResult.Saved
            repository.deleteActivity(saved.id)

            val purged = repository.purgeActivity(saved.id)

            assertThat(purged?.id).isEqualTo(saved.id)
            assertThat(database.activityDao().findByIdIncludingDeleted(saved.id)).isNull()
            assertThat(database.lapDao().getForActivity(saved.id)).isEmpty()
            assertThat(database.sampleBlobDao().getForActivity(saved.id)).isNull()
            assertThat(repository.purgeActivity(saved.id)).isNull()
        }
    }

    @Test
    fun `corrupt sample blob keeps the activity and returns a warning`() {
        runBlocking {
            val saved = repository.saveImportedActivity(importedActivity()) as SaveActivityResult.Saved
            val blob = database.sampleBlobDao().getForActivity(saved.id)
            assertThat(blob).isNotNull()
            database.sampleBlobDao().upsert(blob!!.copy(bytes = byteArrayOf(1, 2, 3)))

            val stored = repository.openActivity(saved.id)

            assertThat(stored).isNotNull()
            assertThat(stored?.imported?.samples).isEmpty()
            assertThat(stored?.sampleWarning).contains("séries temporais")
            assertThat(repository.listActivitySummaries()).hasSize(1)
        }
    }

    @Test
    fun `unsupported sample blob encoding is ignored with a warning`() {
        runBlocking {
            val saved = repository.saveImportedActivity(importedActivity()) as SaveActivityResult.Saved
            val blob = database.sampleBlobDao().getForActivity(saved.id)!!
            database.sampleBlobDao().upsert(blob.copy(version = 2, encoding = "future-codec"))

            val stored = repository.openActivity(saved.id)

            assertThat(stored?.imported?.samples).isEmpty()
            assertThat(stored?.sampleWarning).contains("formato")
        }
    }

    @Test
    fun `openSamples decodes several activities and skips missing or broken blobs`() {
        runBlocking {
            val start = Instant.parse("2023-11-14T10:00:00Z")
            val first = importedActivity(start = start, sampleCount = 2)
            val second = importedActivity(start = start.plusSeconds(30), sampleCount = 4)
            val corrupt = importedActivity(start = start.plusSeconds(60))
            val unsupported = importedActivity(start = start.plusSeconds(90))
            val noSamples = importedActivity(start = start.plusSeconds(120), sampleCount = 0)
            repository.saveImportedActivity(first, "batch-sha-1")
            repository.saveImportedActivity(second, "batch-sha-2")
            repository.saveImportedActivity(corrupt, "batch-sha-3")
            repository.saveImportedActivity(unsupported, "batch-sha-4")
            repository.saveImportedActivity(noSamples, "batch-sha-5")

            val corruptBlob = database.sampleBlobDao().getForActivity("activity-3")!!
            database.sampleBlobDao().upsert(corruptBlob.copy(bytes = byteArrayOf(1, 2, 3)))
            val futureBlob = database.sampleBlobDao().getForActivity("activity-4")!!
            database.sampleBlobDao().upsert(futureBlob.copy(version = 2, encoding = "future-codec"))
            assertThat(database.sampleBlobDao().getForActivity("activity-5")).isNull()

            val samples = repository.openSamples(
                listOf("activity-1", "activity-2", "activity-3", "activity-4", "activity-5", "missing"),
            )

            assertThat(samples.keys).containsExactlyInAnyOrder("activity-1", "activity-2")
            assertThat(samples["activity-1"]).isEqualTo(first.samples)
            assertThat(samples["activity-2"]).isEqualTo(second.samples)
            assertThat(samples.containsKey("activity-3")).isFalse()
            assertThat(samples.containsKey("activity-4")).isFalse()
            assertThat(samples.containsKey("activity-5")).isFalse()
            assertThat(samples.containsKey("missing")).isFalse()
            assertThat(repository.openSamples(emptyList())).isEmpty()
        }
    }

    @Test
    fun `soft delete hides the activity and permanent delete removes children`() {
        runBlocking {
            val saved = repository.saveImportedActivity(importedActivity()) as SaveActivityResult.Saved

            assertThat(repository.deleteActivity(saved.id)).isTrue()
            assertThat(repository.deleteActivity(saved.id)).isFalse()
            assertThat(repository.listActivitySummaries()).isEmpty()
            assertThat(repository.openActivity(saved.id)).isNull()
            assertThat(database.lapDao().getForActivity(saved.id)).hasSize(1)
            assertThat(database.sampleBlobDao().getForActivity(saved.id)).isNotNull()

            assertThat(repository.permanentlyDeleteActivity(saved.id)).isTrue()
            assertThat(database.lapDao().getForActivity(saved.id)).isEmpty()
            assertThat(database.sampleBlobDao().getForActivity(saved.id)).isNull()
        }
    }

    @Test
    fun `observes import jobs as summaries`() {
        runBlocking {
            database.importJobDao().insert(testJob(activityId = null))

            val job = repository.observeImportJobs().first().single()

            assertThat(job.fileName).isEqualTo("activity.fit")
            assertThat(job.status).isEqualTo(ImportJobStatus.DONE)
            assertThat(job.activityId).isNull()
            assertThat(repository.listImportJobs()).hasSize(1)
        }
    }

    @Test
    fun `dismissing an import job removes only the job row`() {
        runBlocking {
            val saved = repository.saveImportedActivity(importedActivity()) as SaveActivityResult.Saved
            database.importJobDao().insert(testJob(activityId = saved.id))
            database.importJobDao().insert(testJob(activityId = null).copy(id = "job-2"))

            assertThat(repository.dismissImportJob("job-1")).isTrue()

            assertThat(repository.listImportJobs().map { it.id }).containsExactly("job-2")
            assertThat(repository.observeImportJobs().first().map { it.id }).containsExactly("job-2")
            assertThat(repository.listActivitySummaries().map { it.id }).containsExactly(saved.id)
            assertThat(repository.openActivity(saved.id)).isNotNull()
            assertThat(repository.dismissImportJob("job-2")).isTrue()
            assertThat(repository.listImportJobs()).isEmpty()
            assertThat(repository.observeImportJobs().first()).isEmpty()
            assertThat(repository.dismissImportJob("missing")).isFalse()
        }
    }

    @Test
    fun `closes jobs interrupted by a killed process`() {
        runBlocking {
            val stale =
                testJob(activityId = null).copy(
                    id = "job-stale",
                    status = ImportJobStatus.PARSING,
                    createdAt = fixedClock.instant().minus(Duration.ofHours(2)).toEpochMilli(),
                    finishedAt = null,
                )
            val recent =
                stale.copy(
                    id = "job-recent",
                    createdAt = fixedClock.instant().minus(Duration.ofMinutes(5)).toEpochMilli(),
                )
            database.importJobDao().insert(stale)
            database.importJobDao().insert(recent)

            val jobs = repository.observeImportJobs().first().associateBy { it.id }

            assertThat(jobs.getValue("job-stale").status).isEqualTo(ImportJobStatus.FAILED)
            assertThat(jobs.getValue("job-stale").errorMessage).contains("interrompida")
            assertThat(jobs.getValue("job-stale").finishedAt).isEqualTo(fixedClock.instant())
            assertThat(jobs.getValue("job-recent").status).isEqualTo(ImportJobStatus.PARSING)
        }
    }

    @Test
    fun `records trims updates and clears user feedback on an imported run`() {
        runBlocking {
            val saved = repository.saveImportedActivity(importedActivity(), "sha-feedback") as SaveActivityResult.Saved
            val recordedAt = Instant.parse("2023-11-15T08:30:00Z")

            assertThat(
                repository.updateUserFeedback(
                    activityId = saved.id,
                    rpe = 7,
                    note = "  corrida tranquila  ",
                    recordedAt = recordedAt,
                ),
            ).isTrue()

            val stored = repository.openActivity(saved.id)!!
            assertThat(stored.userRpe).isEqualTo(7)
            assertThat(stored.userNote).isEqualTo("corrida tranquila")
            assertThat(stored.userFeedbackAt).isEqualTo(recordedAt)
            // Other fields are preserved.
            assertThat(stored.imported).isEqualTo(importedActivity())
            assertThat(stored.importedAt).isEqualTo(fixedClock.instant())
            assertThat(stored.localDate).isEqualTo(LocalDate.of(2023, 11, 14))
            assertThat(repository.openActivityWithModalityHeal(saved.id)?.userRpe).isEqualTo(7)

            assertThat(repository.updateUserFeedback(saved.id, rpe = 6, note = "   ")).isTrue()
            val onlyRpe = repository.openActivity(saved.id)!!
            assertThat(onlyRpe.userRpe).isEqualTo(6)
            assertThat(onlyRpe.userNote).isNull()
            assertThat(onlyRpe.userFeedbackAt).isEqualTo(fixedClock.instant())

            assertThat(repository.updateUserFeedback(saved.id, rpe = null, note = "só nota")).isTrue()
            val onlyNote = repository.openActivity(saved.id)!!
            assertThat(onlyNote.userRpe).isNull()
            assertThat(onlyNote.userNote).isEqualTo("só nota")
            assertThat(onlyNote.userFeedbackAt).isEqualTo(fixedClock.instant())

            assertThat(repository.updateUserFeedback(saved.id, rpe = null, note = null)).isTrue()
            val cleared = repository.openActivity(saved.id)!!
            assertThat(cleared.userRpe).isNull()
            assertThat(cleared.userNote).isNull()
            assertThat(cleared.userFeedbackAt).isNull()
            val entity = database.activityDao().findById(saved.id)!!
            assertThat(entity.userRpe).isNull()
            assertThat(entity.userNote).isNull()
            assertThat(entity.userFeedbackAt).isNull()
        }
    }

    @Test
    fun `validates user feedback bounds and only updates existing non-trashed activities`() {
        runBlocking {
            val saved =
                repository.saveImportedActivity(
                    importedActivity(),
                    "sha-feedback-bounds",
                ) as SaveActivityResult.Saved

            assertThatThrownBy {
                runBlocking { repository.updateUserFeedback(saved.id, rpe = 0, note = null) }
            }.isInstanceOf(IllegalArgumentException::class.java)
            assertThatThrownBy {
                runBlocking { repository.updateUserFeedback(saved.id, rpe = 11, note = null) }
            }.isInstanceOf(IllegalArgumentException::class.java)
            assertThatThrownBy {
                runBlocking { repository.updateUserFeedback(saved.id, rpe = 5, note = "a".repeat(201)) }
            }.isInstanceOf(IllegalArgumentException::class.java)
            val untouched = repository.openActivity(saved.id)!!
            assertThat(untouched.userRpe).isNull()
            assertThat(untouched.userNote).isNull()
            assertThat(untouched.userFeedbackAt).isNull()

            assertThat(repository.updateUserFeedback(saved.id, rpe = 5, note = "a".repeat(200))).isTrue()
            assertThat(repository.openActivity(saved.id)?.userNote).hasSize(200)

            assertThat(repository.updateUserFeedback("missing", rpe = 5, note = null)).isFalse()

            repository.deleteActivity(saved.id)
            assertThat(repository.updateUserFeedback(saved.id, rpe = 8, note = "na lixeira")).isFalse()
            assertThat(database.activityDao().findByIdIncludingDeleted(saved.id)?.userRpe).isEqualTo(5)
        }
    }

    private fun importedActivity(
        source: ActivitySource = ActivitySource.FIT,
        start: Instant = Instant.parse("2023-11-14T10:00:00Z"),
        durationSec: Int = 1_800,
        distanceM: Double? = 5_000.0,
        sampleCount: Int = 2,
    ): ImportedActivity = ImportedActivity(
        source = source,
        sport = Sport.RUNNING,
        startTime = start,
        durationSec = durationSec,
        distanceM = distanceM,
        sourceId = "${source.name.lowercase()}-source",
        subSport = "street",
        movingTimeSec = 1_750,
        averageHeartRate = 150,
        maxHeartRate = 170,
        averagePace = Pace.fromSecondsPerKm(360),
        averageCadenceSpm = 170,
        maxCadenceSpm = 180,
        averagePowerW = 250,
        maxPowerW = 300,
        averageStepLengthM = 1.1,
        elevationGainM = 40.0,
        elevationLossM = 35.0,
        calories = 320,
        laps =
        listOf(
            ActivityLap(
                index = 0,
                durationSec = 900,
                distanceM = 2_500.0,
                startTime = start,
                averageHeartRate = 148,
                maxHeartRate = 160,
                averagePace = Pace.fromSecondsPerKm(360),
                averageCadenceSpm = 168,
                averagePowerW = 240,
                elevationGainM = 20.0,
            ),
        ),
        samples =
        List(sampleCount) { index ->
            ActivitySample(
                offsetSec = index,
                timestamp = start.plusSeconds(index.toLong()),
                latitude = if (index == 0) -5.79 else null,
                longitude = if (index == 0) -35.21 else null,
                altitudeM = if (index == 0) 30.0 else null,
                speedMps = 2.8 + index * 0.1,
                heartRate = 140 + index,
                cadenceSpm = 160 + index,
                powerW = if (index == 0) 220 else null,
                stepLengthM = if (index == 0) 1.1 else null,
                developerFields = if (index == 0) mapOf("temperature" to 27.5) else emptyMap(),
            )
        },
        deviceName = "Amazfit Balance",
        parserVersion = "1.0.0",
    )
}
