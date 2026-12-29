package com.meucoach.core.data.repository

import androidx.room.withTransaction
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.db.dao.ActivityDao
import com.meucoach.core.data.db.entity.ActivityAlternateEntity
import com.meucoach.core.data.db.entity.ActivityEntity
import com.meucoach.core.data.db.entity.ImportJobEntity
import com.meucoach.core.data.db.entity.ImportJobStatus
import com.meucoach.core.data.db.entity.LapEntity
import com.meucoach.core.data.db.entity.SampleBlobEntity
import com.meucoach.core.data.id.UuidV7
import com.meucoach.core.data.importer.ImportErrorCode
import com.meucoach.core.data.samples.SampleBlobCodec
import com.meucoach.core.data.samples.SampleBlobException
import com.meucoach.core.domain.importer.ActivityDeduplicator
import com.meucoach.core.domain.retention.TrashPolicy
import com.meucoach.core.model.ActivityLap
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySample
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.Distance
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import com.meucoach.core.model.hasRealRoute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * Local source of truth for activities. Import adapters produce
 * [ImportedActivity]; this repository maps it to Room and back without
 * exposing persistence entities to the UI.
 */
class ActivityRepository(
    private val database: MeuCoachDatabase,
    private val codec: SampleBlobCodec = SampleBlobCodec(),
    private val clock: Clock = Clock.systemUTC(),
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    private val idGenerator: () -> String = { UuidV7.generate(clock) },
    private val alternateIdGenerator: () -> String = { UuidV7.generate(clock) },
    private val deduplicator: ActivityDeduplicator = ActivityDeduplicator(),
    /** Resolved at save time so imports follow the current profile timezone. */
    private val currentZone: () -> ZoneId = { zoneId },
) {
    fun observeActivitySummaries(): Flow<List<ActivitySummary>> = combine(
        database.activityDao().observeAll(),
        database.activityAlternateDao().observeSources(),
    ) { activities, sourceRows ->
        val sourcesByActivity = sourceRows.groupBy({ it.activityId }, { it.source })
        activities.map { it.toSummary(sourcesByActivity[it.id].orEmpty()) }
    }

    /** True when any non-trashed activity exists, whatever its date. */
    fun observeAny(): Flow<Boolean> = database.activityDao().observeAny()

    /** Windowed variant for the Hoje screen; trash and alternates follow the same window. */
    fun observeActivitySummariesSince(since: Instant): Flow<List<ActivitySummary>> = combine(
        database.activityDao().observeSince(since.toEpochMilli()),
        database.activityAlternateDao().observeSourcesSince(since.toEpochMilli()),
    ) { activities, sourceRows ->
        val sourcesByActivity = sourceRows.groupBy({ it.activityId }, { it.source })
        activities.map { it.toSummary(sourcesByActivity[it.id].orEmpty()) }
    }

    /** Most recent non-trashed activity, regardless of any caller window. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeLastActivitySummary(): Flow<ActivitySummary?> =
        database.activityDao().observeLast().flatMapLatest { entity ->
            if (entity == null) {
                flowOf(null)
            } else {
                database
                    .activityAlternateDao()
                    .observeSourcesForActivity(entity.id)
                    .map { rows -> entity.toSummary(rows.map { it.source }) }
            }
        }

    /** Oldest non-trashed activity start; keeps load coverage honest under a caller window. */
    fun observeFirstActivityAt(): Flow<Instant?> = database
        .activityDao()
        .observeFirstStartedAt()
        .map { millis -> millis?.let(Instant::ofEpochMilli) }

    suspend fun listActivitySummaries(): List<ActivitySummary> = database.withTransaction {
        val sourcesByActivity = database
            .activityAlternateDao()
            .getAllSources()
            .groupBy({ it.activityId }, { it.source })
        database
            .activityDao()
            .getAll()
            .map { it.toSummary(sourcesByActivity[it.id].orEmpty()) }
    }

    /** One canonical activity, without trashed rows. */
    suspend fun getActivitySummary(id: String): ActivitySummary? = database.withTransaction {
        val entity = database.activityDao().findById(id) ?: return@withTransaction null
        val alternates = database.activityAlternateDao().getForActivity(id).map { it.source }
        entity.toSummary(alternates)
    }

    /** Activities whose start time falls in the half-open interval, excluding the trash. */
    suspend fun listActivitySummariesBetween(from: Instant, to: Instant): List<ActivitySummary> =
        database.withTransaction {
            val sourcesByActivity = database
                .activityAlternateDao()
                .getAllSources()
                .groupBy({ it.activityId }, { it.source })
            database
                .activityDao()
                .findBetween(from.toEpochMilli(), to.toEpochMilli())
                .map { it.toSummary(sourcesByActivity[it.id].orEmpty()) }
        }

    /** Last time an activity was imported, used to decide whether load data is fresh. */
    fun observeLastImportedAt(): Flow<Instant?> = database
        .activityDao()
        .observeLastImportedAt()
        .map { millis -> millis?.let(Instant::ofEpochMilli) }

    suspend fun lastImportedAt(): Instant? = database
        .activityDao()
        .lastImportedAt()
        ?.let(Instant::ofEpochMilli)

    fun observeImportJobs(): Flow<List<ImportJobSummary>> = database
        .importJobDao()
        .observeAll()
        .onStart { runCatching { failInterruptedImportJobs() } }
        .map { jobs -> jobs.map { it.toSummary() } }

    suspend fun listImportJobs(): List<ImportJobSummary> {
        runCatching { failInterruptedImportJobs() }
        return database
            .importJobDao()
            .getAll()
            .map { it.toSummary() }
    }

    /**
     * Acknowledges and removes one import-job row (PRD-01). Only the audit
     * row disappears; the activity it may reference stays untouched.
     */
    suspend fun dismissImportJob(jobId: String): Boolean = database.importJobDao().deleteById(jobId) > 0

    /**
     * A job only leaves `QUEUED`/`PARSING` from inside the import pipeline. A
     * process killed mid-import never gets there, so the row would show "Lendo"
     * forever and a retry would pile up more ghosts. Readers close them first;
     * a job that is still running finishes long before the cutoff and its own
     * terminal write wins anyway.
     */
    suspend fun failInterruptedImportJobs(): Int {
        val now = clock.instant()
        return database.importJobDao().failInterrupted(
            createdBefore = now.minus(INTERRUPTED_IMPORT_AFTER).toEpochMilli(),
            finishedAt = now.toEpochMilli(),
            errorCode = ImportErrorCode.STORAGE_ERROR.name,
            message = INTERRUPTED_IMPORT_MESSAGE,
        )
    }

    suspend fun saveImportedActivity(
        imported: ImportedActivity,
        sourceFileSha256: String? = null,
        rawFilePath: String? = null,
        warnings: List<String> = emptyList(),
    ): SaveActivityResult = database.withTransaction {
        val sha = sourceFileSha256?.takeIf { it.isNotBlank() }
        if (sha != null) {
            database.activityDao().findBySha256IncludingDeleted(sha)?.let { existing ->
                if (existing.deletedAt != null) {
                    return@withTransaction SaveActivityResult.ConflictingTrash(existing.id)
                }
                return@withTransaction SaveActivityResult.Duplicate(existing.id)
            }
            database.activityAlternateDao().findBySha256(sha)?.let { alternate ->
                val parent = database.activityDao().findByIdIncludingDeleted(alternate.activityId)
                if (parent?.deletedAt != null) {
                    return@withTransaction SaveActivityResult.ConflictingTrash(alternate.activityId)
                }
                return@withTransaction SaveActivityResult.Duplicate(alternate.activityId)
            }
        }

        // ADR 0105: file-less Health Connect imports carry no sha; their
        // (source, sourceId) identity is the idempotency key. Without this
        // guard a re-sync would resurrect trashed rows (the window query
        // excludes deletes) and stack alternates on every sync.
        if (sha == null && imported.source == ActivitySource.HEALTH_CONNECT) {
            imported.sourceId?.takeIf { it.isNotBlank() }?.let { sourceId ->
                database.activityDao()
                    .findBySourceIncludingDeleted(ActivitySource.HEALTH_CONNECT, sourceId)
                    ?.let { existing ->
                        return@withTransaction if (existing.deletedAt != null) {
                            SaveActivityResult.ConflictingTrash(existing.id)
                        } else {
                            SaveActivityResult.Duplicate(existing.id)
                        }
                    }
                database.activityAlternateDao()
                    .findBySourceAndSourceId(ActivitySource.HEALTH_CONNECT, sourceId)
                    ?.let { alternate ->
                        val parent = database.activityDao().findByIdIncludingDeleted(alternate.activityId)
                        return@withTransaction if (parent?.deletedAt != null) {
                            SaveActivityResult.ConflictingTrash(alternate.activityId)
                        } else {
                            SaveActivityResult.Duplicate(alternate.activityId)
                        }
                    }
            }
        }

        val importedAt = clock.instant()
        val matching = findMatchingActivity(imported)
        if (matching == null) {
            val id = idGenerator()
            insertAggregate(imported, id, importedAt, sha, rawFilePath, warnings)
            return@withTransaction SaveActivityResult.Saved(id)
        }
        if (matching.deletedAt != null) {
            return@withTransaction SaveActivityResult.ConflictingTrash(matching.id)
        }

        val existing = matching.toImportedActivity(laps = emptyList(), samples = emptyList())
        val existingSampleCount = database.sampleBlobDao().getSampleCount(matching.id) ?: 0
        if (deduplicator.isPreferred(imported, existing, existingSampleCount)) {
            recordAlternate(matching)
            replaceAggregate(matching.id, imported, importedAt, sha, rawFilePath, warnings)
            SaveActivityResult.Replaced(matching.id, matching.source)
        } else {
            recordAlternate(
                activityId = matching.id,
                imported = imported,
                importedAt = importedAt,
                sourceFileSha256 = sha,
                rawFilePath = rawFilePath,
            )
            SaveActivityResult.Duplicate(matching.id)
        }
    }

    private suspend fun findMatchingActivity(imported: ImportedActivity): ActivityEntity? {
        val startUtc = imported.startTime.toEpochMilli()
        // Window query without a sport filter (ADR 0085): the semantic match
        // in the deduplicator decides compatibility, so RUNNING ≈ TREADMILL
        // across formats even when the lossy file lost its treadmill marker.
        // Trashed rows are included so a different format of a trashed run is
        // reported as a trash conflict instead of creating a duplicate.
        return database
            .activityDao()
            .findBetweenIncludingDeleted(
                fromUtc = startUtc - DEDUP_START_TOLERANCE_MS,
                toUtc = startUtc + DEDUP_START_TOLERANCE_MS + 1,
            )
            .firstOrNull { candidate ->
                deduplicator.matches(
                    candidate.toImportedActivity(laps = emptyList(), samples = emptyList()),
                    imported,
                )
            }
    }

    private suspend fun insertAggregate(
        imported: ImportedActivity,
        id: String,
        importedAt: Instant,
        sourceFileSha256: String?,
        rawFilePath: String?,
        warnings: List<String>,
    ) {
        database.activityDao().insert(
            imported.toEntity(
                id = id,
                importedAt = importedAt,
                sourceFileSha256 = sourceFileSha256,
                rawFilePath = rawFilePath,
                warnings = warnings,
            ),
        )
        insertChildren(id, imported)
    }

    private suspend fun replaceAggregate(
        id: String,
        imported: ImportedActivity,
        importedAt: Instant,
        sourceFileSha256: String?,
        rawFilePath: String?,
        warnings: List<String>,
    ) {
        database.activityDao().update(
            imported.toEntity(
                id = id,
                importedAt = importedAt,
                sourceFileSha256 = sourceFileSha256,
                rawFilePath = rawFilePath,
                warnings = warnings,
            ),
        )
        database.lapDao().deleteForActivity(id)
        database.sampleBlobDao().deleteForActivity(id)
        insertChildren(id, imported)
    }

    private suspend fun insertChildren(activityId: String, imported: ImportedActivity) {
        val laps = imported.laps.map { it.toEntity(activityId) }
        if (laps.isNotEmpty()) {
            database.lapDao().insertAll(laps)
        }

        if (imported.samples.isNotEmpty()) {
            database.sampleBlobDao().upsert(
                SampleBlobEntity(
                    activityId = activityId,
                    version = SampleBlobCodec.VERSION,
                    encoding = SampleBlobCodec.ENCODING,
                    bytes = codec.encode(imported.samples),
                    sampleCount = imported.samples.size,
                    startTimeUtc = imported.startTime.toEpochMilli(),
                ),
            )
        }
    }

    private suspend fun recordAlternate(existing: ActivityEntity) {
        val blob = database.sampleBlobDao().getForActivity(existing.id)
        recordAlternate(
            activityId = existing.id,
            source = existing.source,
            sourceId = existing.sourceId,
            sourceFileSha256 = existing.sourceFileSha256,
            rawFilePath = existing.rawFilePath,
            parserVersion = existing.parserVersion,
            importedAt = Instant.ofEpochMilli(existing.importedAt),
            sampleCount = blob?.sampleCount ?: 0,
            durationSec = existing.durationSec,
            distanceM = existing.distanceM.takeIf { existing.hasDistance },
            modality = existing.modality,
            modalitySource = existing.modalitySource,
        )
    }

    private suspend fun recordAlternate(
        activityId: String,
        imported: ImportedActivity,
        importedAt: Instant,
        sourceFileSha256: String?,
        rawFilePath: String?,
    ) {
        recordAlternate(
            activityId = activityId,
            source = imported.source,
            sourceId = imported.sourceId,
            sourceFileSha256 = sourceFileSha256,
            rawFilePath = rawFilePath,
            parserVersion = imported.parserVersion,
            importedAt = importedAt,
            sampleCount = imported.samples.size,
            durationSec = imported.durationSec,
            distanceM = imported.distanceM,
            modality = imported.modality,
            modalitySource = imported.modalitySource,
        )
    }

    private suspend fun recordAlternate(
        activityId: String,
        source: ActivitySource,
        sourceId: String?,
        sourceFileSha256: String?,
        rawFilePath: String?,
        parserVersion: String,
        importedAt: Instant,
        sampleCount: Int,
        durationSec: Int,
        distanceM: Double?,
        modality: ActivityModality = ActivityModality.UNKNOWN,
        modalitySource: ModalitySource? = null,
    ) {
        val alreadyRecorded = when {
            sourceFileSha256 != null ->
                database.activityAlternateDao().findBySha256(sourceFileSha256) != null

            source == ActivitySource.HEALTH_CONNECT && !sourceId.isNullOrBlank() ->
                database.activityAlternateDao().findBySourceAndSourceId(source, sourceId) != null

            else -> false
        }
        if (alreadyRecorded) return
        database.activityAlternateDao().insert(
            ActivityAlternateEntity(
                id = alternateIdGenerator(),
                activityId = activityId,
                source = source,
                sourceId = sourceId,
                sourceFileSha256 = sourceFileSha256,
                rawFilePath = rawFilePath,
                parserVersion = parserVersion,
                importedAt = importedAt.toEpochMilli(),
                sampleCount = sampleCount,
                durationSec = durationSec,
                distanceM = distanceM ?: 0.0,
                modality = modality,
                modalitySource = modalitySource,
                hasDistance = distanceM != null,
            ),
        )
    }

    /**
     * User correction of where the workout happened (ADR 0085): always stamps
     * provenance USER for a known modality and clears it (and the incline)
     * back to honest UNKNOWN. Incline only exists on the treadmill.
     */
    suspend fun updateModality(
        activityId: String,
        modality: ActivityModality,
        inclinePercent: Double? = null,
    ): Boolean {
        require(inclinePercent == null || modality == ActivityModality.TREADMILL) {
            "Incline only makes sense on a treadmill activity"
        }
        require(inclinePercent == null || inclinePercent in 0.0..30.0) {
            "Incline percent out of range"
        }
        val entity = database.activityDao().findById(activityId) ?: return false
        database.activityDao().update(
            entity.copy(
                modality = modality,
                modalitySource = if (modality == ActivityModality.UNKNOWN) {
                    null
                } else {
                    ModalitySource.USER
                },
                inclinePercent = if (modality == ActivityModality.TREADMILL) inclinePercent else null,
            ),
        )
        return true
    }

    /**
     * Heals a legacy UNKNOWN modality from route evidence (ADR 0085): activities
     * imported before route derivation carry their samples, and a real route
     * proves outdoor. Only UNKNOWN is healed — treadmill claims and user
     * corrections are never touched. Returns true when the row was updated.
     */
    suspend fun healModalityFromRoute(stored: StoredActivity): Boolean {
        val imported = stored.imported
        if (imported.modality != ActivityModality.UNKNOWN) return false
        if (!hasRealRoute(imported.samples, imported.distanceM)) return false
        val entity = database.activityDao().findById(stored.id) ?: return false
        database.activityDao().update(
            entity.copy(
                modality = ActivityModality.OUTDOOR,
                modalitySource = ModalitySource.PARSER,
                inclinePercent = null,
            ),
        )
        return true
    }

    /**
     * Records or clears the user's own RPE/note for an imported run (ADR 0107).
     * Record-only: never feeds sRPE/load (ADR 0039), and both null clears all
     * three columns. Returns false when missing or in the trash.
     */
    suspend fun updateUserFeedback(
        activityId: String,
        rpe: Int?,
        note: String?,
        recordedAt: Instant = clock.instant(),
    ): Boolean = saveUserFeedback(database.activityDao(), activityId, rpe, note, recordedAt)

    /**
     * Opens an activity reading its row, laps, alternates and compressed sample
     * blob in one short transaction; the GZIP decode and sample mapping run
     * afterwards, outside the transaction, on [Dispatchers.Default].
     */
    suspend fun openActivity(id: String): StoredActivity? {
        val snapshot = readActivitySnapshot(id) ?: return null
        return withContext(Dispatchers.Default) { decodeActivity(snapshot) }
    }

    /**
     * Same as [openActivity] but heals a legacy UNKNOWN modality with route
     * evidence from the already decoded samples, updating the row and the
     * returned model without decoding the blob a second time.
     */
    suspend fun openActivityWithModalityHeal(id: String): StoredActivity? {
        val snapshot = readActivitySnapshot(id) ?: return null
        val stored = withContext(Dispatchers.Default) { decodeActivity(snapshot) }
        val imported = stored.imported
        if (imported.modality != ActivityModality.UNKNOWN) return stored
        if (!hasRealRoute(imported.samples, imported.distanceM)) return stored
        val healed = database.withTransaction {
            val current = database.activityDao().findById(id) ?: return@withTransaction null
            if (current.modality != ActivityModality.UNKNOWN) {
                return@withTransaction current
            }
            val updated = current.copy(
                modality = ActivityModality.OUTDOOR,
                modalitySource = ModalitySource.PARSER,
                inclinePercent = null,
            )
            database.activityDao().update(updated)
            updated
        } ?: return stored
        return stored.copy(
            imported = imported.copy(
                modality = healed.modality,
                modalitySource = healed.modalitySource,
                inclinePercent = healed.inclinePercent,
            ),
        )
    }

    /**
     * Decodes the sample blobs of several activities with one batch query.
     * Missing, incompatible or corrupt blobs are skipped without throwing;
     * only ids with at least one decoded sample appear in the map. Laps and
     * alternates are not loaded.
     */
    suspend fun openSamples(activityIds: Collection<String>): Map<String, List<ActivitySample>> {
        val ids = activityIds.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return emptyMap()
        val blobs = database.sampleBlobDao().getForActivities(ids)
        return withContext(Dispatchers.Default) {
            buildMap {
                blobs.forEach { blob ->
                    val samples = decodeSamples(blob).samples
                    if (samples.isNotEmpty()) put(blob.activityId, samples)
                }
            }
        }
    }

    private suspend fun readActivitySnapshot(id: String): ActivitySnapshot? = database.withTransaction {
        val entity = database.activityDao().findById(id) ?: return@withTransaction null
        val laps = database.lapDao().getForActivity(id).map { it.toModel() }
        val alternates = database.activityAlternateDao().getForActivity(id).map { it.toStoredAlternate() }
        val blob = database.sampleBlobDao().getForActivity(id)
        ActivitySnapshot(entity = entity, laps = laps, alternates = alternates, blob = blob)
    }

    private fun decodeActivity(snapshot: ActivitySnapshot): StoredActivity {
        val entity = snapshot.entity
        val decoded = decodeSamples(snapshot.blob)
        val feedback = decodeUserFeedback(entity)
        return StoredActivity(
            id = entity.id,
            imported = entity.toImportedActivity(snapshot.laps, decoded.samples),
            importedAt = Instant.ofEpochMilli(entity.importedAt),
            rawFilePath = entity.rawFilePath,
            sourceFileSha256 = entity.sourceFileSha256,
            zoneId = entity.zoneId,
            localDate = LocalDate.parse(entity.localDate),
            sampleWarning = decoded.warning,
            alternates = snapshot.alternates,
            importWarnings = decodeImportWarnings(entity.importWarnings),
            userRpe = feedback.rpe,
            userNote = feedback.note,
            userFeedbackAt = feedback.at,
        )
    }

    private fun decodeSamples(blob: SampleBlobEntity?): DecodedSamples {
        if (blob == null) return DecodedSamples(emptyList(), null)
        if (blob.version != SampleBlobCodec.VERSION || blob.encoding != SampleBlobCodec.ENCODING) {
            return DecodedSamples(emptyList(), SAMPLE_FORMAT_WARNING)
        }
        return try {
            val samples = codec.decode(blob.bytes, Instant.ofEpochMilli(blob.startTimeUtc))
            val warning = if (samples.size != blob.sampleCount) SAMPLE_INCOMPLETE_WARNING else null
            DecodedSamples(samples, warning)
        } catch (error: SampleBlobException) {
            DecodedSamples(emptyList(), SAMPLE_READ_WARNING)
        }
    }

    private data class ActivitySnapshot(
        val entity: ActivityEntity,
        val laps: List<ActivityLap>,
        val alternates: List<StoredAlternate>,
        val blob: SampleBlobEntity?,
    )

    fun observeTrash(): Flow<List<TrashedActivity>> = database
        .activityDao()
        .observeTrash()
        .map { activities -> activities.map { it.toTrashed() } }

    suspend fun listTrash(): List<TrashedActivity> = database
        .activityDao()
        .getTrash()
        .map { it.toTrashed() }

    suspend fun restoreActivity(id: String): Boolean = database.withTransaction {
        val restored = database.activityDao().restore(id) > 0
        if (restored) {
            // ADR 0025: restoring the activity restores its evidence too.
            database.trainingPlanDao().restoreActivityEvidence(id)
        }
        restored
    }

    suspend fun deleteActivity(id: String, deletedAt: Instant = clock.instant()): Boolean = database.withTransaction {
        val deleted = database.activityDao().softDelete(id, deletedAt.toEpochMilli()) > 0
        if (deleted) {
            // The session keeps its history but stops counting as evidence.
            database.trainingPlanDao().suspendActivityEvidence(id)
        }
        deleted
    }

    suspend fun permanentlyDeleteActivity(id: String): Boolean = purgeActivity(id) != null

    /** Removes one trashed activity and its children/jobs; returns the raw file to clean. */
    suspend fun purgeActivity(id: String): PurgedActivity? = database.withTransaction {
        val entity = database.activityDao().findByIdIncludingDeleted(id) ?: return@withTransaction null
        if (entity.deletedAt == null) return@withTransaction null
        unlinkFromSession(id)
        database.importJobDao().deleteForActivity(id)
        val removed = database.activityDao().hardDelete(id) > 0
        if (removed) PurgedActivity(id = id, rawFilePath = entity.rawFilePath) else null
    }

    /** Purges every activity whose seven-day trash window expired before [now]. */
    suspend fun purgeTrashBefore(now: Instant): List<PurgedActivity> = database.withTransaction {
        val cutoff = now.minus(Duration.ofDays(TrashPolicy.RETENTION_DAYS))
        val expired = database.activityDao().getDeletedBefore(cutoff.toEpochMilli())
        if (expired.isEmpty()) return@withTransaction emptyList()
        expired.forEach { activity ->
            unlinkFromSession(activity.id)
            database.importJobDao().deleteForActivity(activity.id)
        }
        database.activityDao().hardDeleteBefore(cutoff.toEpochMilli())
        expired.map { PurgedActivity(id = it.id, rawFilePath = it.rawFilePath) }
    }

    /** ADR 0024/0025: the session keeps an honest, unverified record. */
    private suspend fun unlinkFromSession(activityId: String) {
        database.sessionExecutionDao().deleteForActivity(activityId)
        database.trainingPlanDao().purgeActivityLink(activityId)
    }

    private fun ImportedActivity.toEntity(
        id: String,
        importedAt: Instant,
        sourceFileSha256: String?,
        rawFilePath: String?,
        warnings: List<String>,
    ): ActivityEntity {
        val zone = currentZone()
        return ActivityEntity(
            id = id,
            source = source,
            sourceId = sourceId,
            sourceFileSha256 = sourceFileSha256,
            sport = sport,
            subSport = subSport,
            startTimeUtc = startTime.toEpochMilli(),
            zoneId = zone.id,
            localDate = startTime.atZone(zone).toLocalDate().toString(),
            durationSec = durationSec,
            movingTimeSec = movingTimeSec,
            distanceM = distanceM ?: 0.0,
            averagePaceSecPerKm = averagePace?.secondsPerKm?.toDouble(),
            bestPaceSecPerKm = null,
            averageHeartRate = averageHeartRate,
            maxHeartRate = maxHeartRate,
            averageCadenceSpm = averageCadenceSpm,
            maxCadenceSpm = maxCadenceSpm,
            averagePowerW = averagePowerW,
            maxPowerW = maxPowerW,
            averageStepLengthM = averageStepLengthM,
            elevationGainM = elevationGainM,
            elevationLossM = elevationLossM,
            calories = calories,
            trainingEffectAerobic = null,
            trainingEffectAnaerobic = null,
            trainingLoadPeak = null,
            deviceName = deviceName,
            rawFilePath = rawFilePath,
            parserVersion = parserVersion,
            importedAt = importedAt.toEpochMilli(),
            deletedAt = null,
            modality = modality,
            modalitySource = modalitySource,
            inclinePercent = inclinePercent,
            hasDistance = distanceM != null,
            importWarnings = encodeImportWarnings(warnings),
        )
    }

    private fun ActivityLap.toEntity(activityId: String) = LapEntity(
        activityId = activityId,
        lapIndex = index,
        startTimeUtc = startTime?.toEpochMilli(),
        durationSec = durationSec,
        distanceM = distanceM ?: 0.0,
        averageHeartRate = averageHeartRate,
        maxHeartRate = maxHeartRate,
        averagePaceSecPerKm = averagePace?.secondsPerKm?.toDouble(),
        averageCadenceSpm = averageCadenceSpm,
        averagePowerW = averagePowerW,
        elevationGainM = elevationGainM,
        hasDistance = distanceM != null,
    )

    private fun LapEntity.toModel() = ActivityLap(
        index = lapIndex,
        durationSec = durationSec,
        distanceM = distanceM.takeIf { hasDistance },
        startTime = startTimeUtc?.let(Instant::ofEpochMilli),
        averageHeartRate = averageHeartRate,
        maxHeartRate = maxHeartRate,
        averagePace = averagePaceSecPerKm.toPace(),
        averageCadenceSpm = averageCadenceSpm,
        averagePowerW = averagePowerW,
        elevationGainM = elevationGainM,
    )

    private fun ActivityAlternateEntity.toStoredAlternate() = StoredAlternate(
        source = source,
        sourceFileSha256 = sourceFileSha256,
        rawFilePath = rawFilePath,
        parserVersion = parserVersion,
        importedAt = Instant.ofEpochMilli(importedAt),
        sampleCount = sampleCount,
    )

    private fun ImportJobEntity.toSummary() = ImportJobSummary(
        id = id,
        fileName = fileName,
        status = status,
        activityId = activityId,
        errorCode = errorCode,
        errorMessage = errorMessage,
        createdAt = Instant.ofEpochMilli(createdAt),
        finishedAt = finishedAt?.let(Instant::ofEpochMilli),
    )
}

sealed interface SaveActivityResult {
    data class Saved(val id: String) : SaveActivityResult

    data class Duplicate(val id: String) : SaveActivityResult

    data class Replaced(val id: String, val previousSource: ActivitySource) : SaveActivityResult

    data class Restored(val id: String) : SaveActivityResult

    data class ConflictingTrash(val id: String) : SaveActivityResult
}

data class ImportJobSummary(
    val id: String,
    val fileName: String,
    val status: ImportJobStatus,
    val activityId: String?,
    val errorCode: String?,
    val errorMessage: String?,
    val createdAt: Instant,
    val finishedAt: Instant?,
)

data class StoredAlternate(
    val source: ActivitySource,
    val sourceFileSha256: String?,
    val rawFilePath: String?,
    val parserVersion: String,
    val importedAt: Instant,
    val sampleCount: Int,
)

data class StoredActivity(
    val id: String,
    val imported: ImportedActivity,
    val importedAt: Instant,
    val rawFilePath: String?,
    val sourceFileSha256: String?,
    val zoneId: String,
    val localDate: LocalDate,
    val sampleWarning: String? = null,
    val alternates: List<StoredAlternate> = emptyList(),
    /** Parser warnings persisted with the canonical import, in pt-BR (ADR 0101/DAD-11). */
    val importWarnings: List<String> = emptyList(),
    /** User-recorded RPE (1–10); record-only, never load (ADR 0107). */
    val userRpe: Int? = null,
    /** User note about the run (trimmed, max 200 chars); record-only, never load (ADR 0107). */
    val userNote: String? = null,
    /** When the user recorded RPE/note; present only when one of them exists (ADR 0107). */
    val userFeedbackAt: Instant? = null,
) {
    init {
        require(userRpe == null || userRpe in 1..10) { "User RPE must be between 1 and 10" }
        require(userNote == null || userNote.length <= MAX_USER_NOTE_LENGTH) {
            "User note must be at most $MAX_USER_NOTE_LENGTH characters"
        }
        require(userFeedbackAt == null || userRpe != null || userNote != null) {
            "User feedback timestamp requires RPE or note"
        }
    }
}

data class TrashedActivity(
    val id: String,
    val sport: Sport,
    val startTime: Instant,
    val durationSec: Int,
    val distance: Distance,
    val deletedAt: Instant,
    /** False when the trashed activity had no distance (ADR 0101). */
    val hasDistance: Boolean = true,
)

data class PurgedActivity(val id: String, val rawFilePath: String?)

private fun ActivityEntity.toTrashed() = TrashedActivity(
    id = id,
    sport = sport,
    startTime = Instant.ofEpochMilli(startTimeUtc),
    durationSec = durationSec,
    distance = Distance(distanceM),
    deletedAt = Instant.ofEpochMilli(requireNotNull(deletedAt) { "Trash item must have deletedAt" }),
    hasDistance = hasDistance,
)

private fun ActivityEntity.toSummary(alternateSources: List<ActivitySource> = emptyList()) = ActivitySummary(
    id = id,
    source = source,
    sport = sport,
    startTime = Instant.ofEpochMilli(startTimeUtc),
    durationSec = durationSec,
    distance = Distance(distanceM),
    averageHeartRate = averageHeartRate,
    maxHeartRate = maxHeartRate,
    averagePace = averagePaceSecPerKm.toPace(),
    averageCadenceSpm = averageCadenceSpm?.takeIf { it > 0 },
    trainingLoad = null,
    // Canonical source first; alternates keep their import order.
    sources = (listOf(source) + alternateSources).distinct(),
    modality = modality,
    modalitySource = modalitySource,
    zoneId = zoneId,
    hasDistance = hasDistance,
)

private fun ActivityEntity.toImportedActivity(laps: List<ActivityLap>, samples: List<ActivitySample>) =
    ImportedActivity(
        source = source,
        sport = sport,
        startTime = Instant.ofEpochMilli(startTimeUtc),
        durationSec = durationSec,
        distanceM = distanceM.takeIf { hasDistance },
        sourceId = sourceId,
        subSport = subSport,
        movingTimeSec = movingTimeSec,
        averageHeartRate = averageHeartRate,
        maxHeartRate = maxHeartRate,
        averagePace = averagePaceSecPerKm.toPace(),
        averageCadenceSpm = averageCadenceSpm,
        maxCadenceSpm = maxCadenceSpm,
        averagePowerW = averagePowerW,
        maxPowerW = maxPowerW,
        averageStepLengthM = averageStepLengthM,
        elevationGainM = elevationGainM,
        elevationLossM = elevationLossM,
        calories = calories,
        laps = laps,
        samples = samples,
        deviceName = deviceName,
        parserVersion = parserVersion,
        modality = modality,
        modalitySource = modalitySource,
        inclinePercent = inclinePercent,
    )

private fun Double?.toPace(): Pace? {
    val seconds = this?.takeIf { it.isFinite() && it > 0.0 }?.roundToInt() ?: return null
    return Pace.fromSecondsPerKm(seconds)
}

private data class DecodedSamples(val samples: List<ActivitySample>, val warning: String?)

private data class DecodedUserFeedback(val rpe: Int?, val note: String?, val at: Instant?)

private fun decodeUserFeedback(entity: ActivityEntity): DecodedUserFeedback {
    val rpe = entity.userRpe?.takeIf { it in 1..10 }
    val note = entity.userNote?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_USER_NOTE_LENGTH)
    val at = entity.userFeedbackAt?.takeIf { rpe != null || note != null }?.let(Instant::ofEpochMilli)
    return DecodedUserFeedback(rpe, note, at)
}

private suspend fun saveUserFeedback(
    dao: ActivityDao,
    activityId: String,
    rpe: Int?,
    note: String?,
    recordedAt: Instant,
): Boolean {
    require(rpe == null || rpe in 1..10) { "RPE must be between 1 and 10" }
    val trimmed = note?.trim()?.takeIf { it.isNotEmpty() }
    require(trimmed == null || trimmed.length <= MAX_USER_NOTE_LENGTH) {
        "User note must be at most $MAX_USER_NOTE_LENGTH characters"
    }
    val entity = dao.findById(activityId) ?: return false
    val hasFeedback = rpe != null || trimmed != null
    dao.update(
        entity.copy(
            userRpe = rpe,
            userNote = trimmed,
            userFeedbackAt = if (hasFeedback) recordedAt.toEpochMilli() else null,
        ),
    )
    return true
}

private const val DEDUP_START_TOLERANCE_MS = 1_000L
private const val MAX_IMPORT_WARNINGS = 20
private const val MAX_IMPORT_WARNING_LENGTH = 300
private const val MAX_USER_NOTE_LENGTH = 200
private const val SAMPLE_FORMAT_WARNING =
    "As séries temporais desta atividade estão em um formato que esta versão não lê."
private const val SAMPLE_INCOMPLETE_WARNING = "As séries temporais desta atividade estão incompletas."
private const val SAMPLE_READ_WARNING = "Não foi possível ler as séries temporais desta atividade."

/** A parse takes seconds; anything older than this was interrupted, not slow. */
private val INTERRUPTED_IMPORT_AFTER: Duration = Duration.ofHours(1)
private const val INTERRUPTED_IMPORT_MESSAGE = "A importação foi interrompida. Importe o arquivo de novo."

private fun encodeImportWarnings(warnings: List<String>): String? {
    val cleaned = warnings
        .map { it.trim().take(MAX_IMPORT_WARNING_LENGTH) }
        .filter { it.isNotEmpty() }
        .distinct()
        .take(MAX_IMPORT_WARNINGS)
    return if (cleaned.isEmpty()) null else JSONArray(cleaned).toString()
}

private fun decodeImportWarnings(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { index ->
            (array.opt(index) as? String)?.trim()?.takeIf { it.isNotEmpty() }
        }.distinct().take(MAX_IMPORT_WARNINGS)
    }.getOrElse { emptyList() }
}
