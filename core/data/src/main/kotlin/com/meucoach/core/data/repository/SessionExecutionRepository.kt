package com.meucoach.core.data.repository

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.db.entity.SessionExecutionEntity
import com.meucoach.core.data.id.UuidV7
import com.meucoach.core.domain.prescription.SessionClosureReason
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.ExecutionPause
import com.meucoach.core.model.ExecutionSource
import com.meucoach.core.model.SessionExecution
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

/** What happened when trying to conclude a planned session. */
sealed interface CompletionOutcome {
    data class Recorded(val execution: SessionExecution) : CompletionOutcome

    data class Rejected(val reason: String) : CompletionOutcome

    data class AlreadyCompleted(val reason: String) : CompletionOutcome

    data class ActivityAlreadyLinked(val reason: String) : CompletionOutcome
}

/** Result of reverting a historical activity link (ADR 0106). */
sealed interface UndoActivityLinkOutcome {
    data object Undone : UndoActivityLinkOutcome

    data class Rejected(val reason: String) : UndoActivityLinkOutcome
}

/** Date encoded in an orphan NO_PLAN execution id (`noplan-<date>`), or null for regular ids. */
internal fun noPlanDateOf(plannedSessionId: String): LocalDate? {
    if (!plannedSessionId.startsWith(NO_PLAN_PREFIX)) return null
    return runCatching { LocalDate.parse(plannedSessionId.removePrefix(NO_PLAN_PREFIX)) }.getOrNull()
}

private const val NO_PLAN_PREFIX = "noplan-"

/**
 * Owns the session execution and the activity link (ADR 0024).
 *
 * Completion and the 1:1 link happen in one transaction. The unique indexes on
 * planned_sessions.activityId, session_executions.plannedSessionId and
 * session_executions.activityId are the last line of defence against two
 * activities reaching the same session (or the reverse).
 */
class SessionExecutionRepository(
    private val database: MeuCoachDatabase,
    private val clock: Clock = Clock.systemUTC(),
    private val idGenerator: () -> String = { UuidV7.generate(clock) },
) {
    private val sessions = database.trainingPlanDao()
    private val executions = database.sessionExecutionDao()

    fun observeLinkedActivityIds(): Flow<Set<String>> = combine(
        sessions.observeLinkedActivityIds(),
        executions.observeLinkedActivityIds(),
    ) { fromSessions, fromExecutions -> (fromSessions + fromExecutions).toSet() }

    /** Linked ids whose session date is on or after [from]; old links are never suggested again. */
    fun observeLinkedActivityIdsSince(from: LocalDate): Flow<Set<String>> = combine(
        sessions.observeLinkedActivityIdsSince(from.toString()),
        executions.observeLinkedActivityIdsSince(from.toString()),
    ) { fromSessions, fromExecutions -> (fromSessions + fromExecutions).toSet() }

    /** All executions, oldest first. Used to feed subjective load (ADR 0039). */
    fun observeAll(): Flow<List<SessionExecution>> = executions
        .observeAll()
        .map { rows -> rows.map { it.toModel() } }

    /** Executions whose planned session date is on or after [from], oldest first. */
    fun observeSince(from: LocalDate): Flow<List<SessionExecution>> = executions
        .observeSince(from.toString())
        .map { rows -> rows.map { it.toModel() } }

    suspend fun getExecution(id: String): SessionExecution? = executions.findById(id)?.toModel()

    suspend fun getForSession(plannedSessionId: String): SessionExecution? =
        executions.findBySession(plannedSessionId)?.toModel()

    suspend fun getForActivity(activityId: String): SessionExecution? = executions.findByActivity(activityId)?.toModel()

    suspend fun listAll(): List<SessionExecution> = executions.getAll().map { it.toModel() }

    suspend fun recordActivityExecution(
        plannedSessionId: String,
        activityId: String,
        startedAt: Instant,
        durationSec: Int,
        distanceM: Double?,
        /**
         * Optional perceived effort (ADR 0039). The activity file does not carry
         * how the athlete felt; when it has no usable HR/pace, this becomes the
         * day's load. Never overrides an objective metric.
         */
        rpe: Int? = null,
        /** Where it happened (ADR 0085); UNKNOWN when unstated. */
        modality: ActivityModality = ActivityModality.UNKNOWN,
        /** Accepted low-impact walk of the day's prescription (ADR 0092). */
        lowImpact: Boolean = false,
    ): CompletionOutcome = runCatching {
        database.withTransaction {
            val session = sessions.getSession(plannedSessionId)
                ?: return@withTransaction CompletionOutcome.Rejected("Sessão planejada não encontrada.")
            if (session.status != SessionStatus.PLANNED) {
                return@withTransaction CompletionOutcome.AlreadyCompleted(
                    "Este treino já foi concluído ou encerrado.",
                )
            }
            if (sessions.getSessionByActivityId(activityId) != null ||
                executions.findByActivity(activityId) != null ||
                database.raceEventDao().findByActivity(activityId) != null
            ) {
                return@withTransaction CompletionOutcome.ActivityAlreadyLinked(
                    "Esta corrida já está vinculada a outro treino ou prova.",
                )
            }
            if (executions.findBySession(plannedSessionId) != null) {
                return@withTransaction CompletionOutcome.AlreadyCompleted(
                    "Este treino já tem uma execução registrada.",
                )
            }
            val execution = SessionExecution(
                id = idGenerator(),
                plannedSessionId = plannedSessionId,
                activityId = activityId,
                startedAt = startedAt,
                endedAt = startedAt.plusSeconds(durationSec.toLong()),
                durationSec = durationSec,
                distanceM = distanceM,
                rpe = rpe,
                source = ExecutionSource.ACTIVITY,
                createdAt = clock.instant(),
                modality = modality,
                lowImpact = lowImpact,
            )
            executions.insert(execution.toEntity())
            val updated = sessions.markDone(
                id = plannedSessionId,
                evidence = CompletionEvidence.ACTIVITY.name,
                executionId = execution.id,
                activityId = activityId,
                completedAt = clock.millis(),
            )
            if (updated != 1) throw SessionChangedException()
            CompletionOutcome.Recorded(execution)
        }
    }.getOrElse { error ->
        when (error) {
            is SQLiteConstraintException -> CompletionOutcome.ActivityAlreadyLinked(
                "Esta corrida já está vinculada a outro treino.",
            )

            is SessionChangedException -> CompletionOutcome.AlreadyCompleted(
                "Este treino já foi concluído ou encerrado.",
            )

            else -> throw error
        }
    }
    suspend fun recordManualExecution(
        plannedSessionId: String,
        durationMin: Int,
        rpe: Int,
        /** Where it happened (ADR 0085); UNKNOWN when unstated. */
        modality: ActivityModality = ActivityModality.UNKNOWN,
        /** Accepted low-impact walk of the day's prescription (ADR 0092). */
        lowImpact: Boolean = false,
    ): CompletionOutcome = runCatching {
        database.withTransaction {
            // Orphan manual completion of a NO_PLAN suggestion: no planned_sessions
            // row exists by design, so there is nothing to mark done; the
            // findBySession uniqueness check below still guards duplicates.
            val orphanDate = noPlanDateOf(plannedSessionId)
            if (orphanDate == null) {
                val session = sessions.getSession(plannedSessionId)
                    ?: return@withTransaction CompletionOutcome.Rejected("Sessão planejada não encontrada.")
                if (session.status != SessionStatus.PLANNED) {
                    return@withTransaction CompletionOutcome.AlreadyCompleted(
                        "Este treino já foi concluído ou encerrado.",
                    )
                }
            }
            if (executions.findBySession(plannedSessionId) != null) {
                return@withTransaction CompletionOutcome.AlreadyCompleted(
                    "Este treino já tem uma execução registrada.",
                )
            }
            val execution = SessionExecution(
                id = idGenerator(),
                plannedSessionId = plannedSessionId,
                activityId = null,
                startedAt = null,
                endedAt = null,
                durationSec = durationMin * SECONDS_PER_MINUTE,
                distanceM = null,
                rpe = rpe,
                source = ExecutionSource.MANUAL,
                createdAt = clock.instant(),
                modality = modality,
                lowImpact = lowImpact,
            )
            executions.insert(execution.toEntity())
            if (orphanDate == null) {
                val updated = sessions.markDone(
                    id = plannedSessionId,
                    evidence = CompletionEvidence.MANUAL.name,
                    executionId = execution.id,
                    activityId = null,
                    completedAt = clock.millis(),
                )
                if (updated != 1) throw SessionChangedException()
            }
            CompletionOutcome.Recorded(execution)
        }
    }.getOrElse { error ->
        when (error) {
            is SQLiteConstraintException -> CompletionOutcome.AlreadyCompleted(
                "Este treino já tem uma execução registrada.",
            )

            is SessionChangedException -> CompletionOutcome.AlreadyCompleted(
                "Este treino já foi concluído ou encerrado.",
            )

            else -> throw error
        }
    }

    /**
     * Records a guided execution (ADR 0100 §2.5) in one transaction, 1:1 with
     * a planned session, mirroring the activity path. There is no orphan
     * path: a guided run always belongs to a planned session, so an id
     * without a planned_sessions row (including `noplan-*`) is rejected.
     * Distance stays null — the player does not measure it.
     */
    suspend fun recordGuidedExecution(
        plannedSessionId: String,
        startedAt: Instant,
        endedAt: Instant,
        pauses: List<ExecutionPause>,
        durationSec: Int,
        rpe: Int,
        /** Where the guided session happened (ADR 0085); UNKNOWN when unstated. */
        modality: ActivityModality = ActivityModality.UNKNOWN,
    ): CompletionOutcome = runCatching {
        database.withTransaction {
            val session = sessions.getSession(plannedSessionId)
                ?: return@withTransaction CompletionOutcome.Rejected("Sessão planejada não encontrada.")
            if (session.status != SessionStatus.PLANNED) {
                return@withTransaction CompletionOutcome.AlreadyCompleted(
                    "Este treino já foi concluído ou encerrado.",
                )
            }
            if (executions.findBySession(plannedSessionId) != null) {
                return@withTransaction CompletionOutcome.AlreadyCompleted(
                    "Este treino já tem uma execução registrada.",
                )
            }
            val execution = SessionExecution(
                id = idGenerator(),
                plannedSessionId = plannedSessionId,
                activityId = null,
                startedAt = startedAt,
                endedAt = endedAt,
                pauses = pauses,
                durationSec = durationSec,
                distanceM = null,
                rpe = rpe,
                source = ExecutionSource.GUIDED,
                createdAt = clock.instant(),
                modality = modality,
            )
            executions.insert(execution.toEntity())
            val updated = sessions.markDone(
                id = plannedSessionId,
                evidence = CompletionEvidence.GUIDED.name,
                executionId = execution.id,
                activityId = null,
                completedAt = clock.millis(),
            )
            if (updated != 1) throw SessionChangedException()
            CompletionOutcome.Recorded(execution)
        }
    }.getOrElse { error ->
        when (error) {
            is SQLiteConstraintException -> CompletionOutcome.AlreadyCompleted(
                "Este treino já tem uma execução registrada.",
            )

            is SessionChangedException -> CompletionOutcome.AlreadyCompleted(
                "Este treino já foi concluído ou encerrado.",
            )

            else -> throw error
        }
    }

    /**
     * Corrects duration/RPE of an orphan NO_PLAN manual execution in place.
     *
     * The orphan (`noplan-<date>`) has no planned_sessions row, so there is
     * nothing to mark done or replace: only the execution row changes. Any
     * other execution (planned session, linked activity, unknown id) is
     * rejected — planned manual records keep their own correction path.
     */
    suspend fun correctManualExecution(executionId: String, durationSec: Int, rpe: Int): CompletionOutcome =
        runCatching {
            database.withTransaction {
                val execution = executions.findById(executionId)?.toModel()
                    ?: return@withTransaction CompletionOutcome.Rejected(
                        "Execução do registro manual não encontrada.",
                    )
                if (execution.source != ExecutionSource.MANUAL ||
                    execution.plannedSessionId?.let(::noPlanDateOf) == null
                ) {
                    return@withTransaction CompletionOutcome.Rejected(
                        "Este treino não tem um registro manual para corrigir.",
                    )
                }
                val updated = execution.copy(durationSec = durationSec, rpe = rpe)
                if (executions.update(updated.toEntity()) != 1) throw SessionChangedException()
                CompletionOutcome.Recorded(updated)
            }
        }.getOrElse { error ->
            when (error) {
                is SessionChangedException -> CompletionOutcome.Rejected(
                    "Não foi possível corrigir o registro. Tente novamente.",
                )

                else -> throw error
            }
        }

    /**
     * Replaces an explicit MANUAL completion with the real imported run.
     *
     * This is a correction, not a new completion: the manual duration is
     * discarded, the manual RPE is preserved (ADR 0107), the execution row is
     * upgraded in place and the session keeps its completion date. The 1:1
     * indexes still guarantee that an activity never points to two sessions.
     */
    suspend fun replaceManualWithActivity(
        plannedSessionId: String,
        activityId: String,
        startedAt: Instant,
        durationSec: Int,
        distanceM: Double?,
        /** Where the replacement run happened (ADR 0085). */
        modality: ActivityModality = ActivityModality.UNKNOWN,
    ): CompletionOutcome = runCatching {
        database.withTransaction {
            val session = sessions.getSession(plannedSessionId)
                ?: return@withTransaction CompletionOutcome.Rejected("Sessão planejada não encontrada.")
            if (session.status != SessionStatus.DONE ||
                session.completionEvidence != CompletionEvidence.MANUAL
            ) {
                return@withTransaction CompletionOutcome.Rejected(
                    "Este treino não tem um registro manual para substituir.",
                )
            }
            val execution = executions.findBySession(plannedSessionId)
                ?: return@withTransaction CompletionOutcome.Rejected(
                    "Execução do registro manual não encontrada.",
                )
            if (execution.source != ExecutionSource.MANUAL) {
                return@withTransaction CompletionOutcome.Rejected(
                    "Este treino não tem um registro manual para substituir.",
                )
            }
            if (sessions.getSessionByActivityId(activityId) != null ||
                executions.findByActivity(activityId) != null ||
                database.raceEventDao().findByActivity(activityId) != null
            ) {
                return@withTransaction CompletionOutcome.ActivityAlreadyLinked(
                    "Esta corrida já está vinculada a outro treino ou prova.",
                )
            }
            val updatedExecution = execution.copy(
                activityId = activityId,
                startedAt = startedAt.toEpochMilli(),
                endedAt = startedAt.plusSeconds(durationSec.toLong()).toEpochMilli(),
                durationSec = durationSec,
                distanceM = distanceM,
                // ADR 0107: the athlete declared this RPE; keep it after the correction.
                rpe = execution.rpe,
                source = ExecutionSource.ACTIVITY,
                modality = modality,
            )
            if (executions.update(updatedExecution) != 1) throw SessionChangedException()
            val updated = sessions.replaceManualEvidence(
                id = plannedSessionId,
                evidence = CompletionEvidence.ACTIVITY.name,
                executionId = execution.id,
                activityId = activityId,
                completedAt = session.completedAt ?: clock.millis(),
            )
            if (updated != 1) throw SessionChangedException()
            CompletionOutcome.Recorded(updatedExecution.toModel())
        }
    }.getOrElse { error ->
        when (error) {
            is SQLiteConstraintException -> CompletionOutcome.ActivityAlreadyLinked(
                "Esta corrida já está vinculada a outro treino.",
            )

            is SessionChangedException -> CompletionOutcome.Rejected(
                "Não foi possível substituir o registro. Tente novamente.",
            )

            else -> throw error
        }
    }

    /**
     * Repairs a same-day legacy completion with the imported run.
     *
     * The legacy row has no execution or activity link (migration or purge).
     * The repair creates the execution and keeps the original completion time;
     * only an unlinked `DONE` + `LEGACY_UNVERIFIED` row can be repaired, so the
     * migrated history from older days stays untouched (ADR 0050 §2.4).
     */
    suspend fun repairLegacyWithActivity(
        plannedSessionId: String,
        activityId: String,
        startedAt: Instant,
        durationSec: Int,
        distanceM: Double?,
        /** Where the imported run happened (ADR 0085). */
        modality: ActivityModality = ActivityModality.UNKNOWN,
        /** Accepted low-impact walk of the day's prescription (ADR 0092). */
        lowImpact: Boolean = false,
    ): CompletionOutcome = runCatching {
        database.withTransaction {
            val session = sessions.getSession(plannedSessionId)
                ?: return@withTransaction CompletionOutcome.Rejected("Sessão planejada não encontrada.")
            val isLegacyDone = session.status == SessionStatus.DONE &&
                session.completionEvidence == CompletionEvidence.LEGACY_UNVERIFIED
            val isUnlinked = session.activityId == null && session.executionId == null
            if (!isLegacyDone || !isUnlinked) {
                return@withTransaction CompletionOutcome.Rejected(
                    "Este treino não tem um registro legado sem vínculo para reparar.",
                )
            }
            if (executions.findBySession(plannedSessionId) != null) {
                return@withTransaction CompletionOutcome.Rejected(
                    "Este treino já tem uma execução registrada.",
                )
            }
            if (sessions.getSessionByActivityId(activityId) != null ||
                executions.findByActivity(activityId) != null ||
                database.raceEventDao().findByActivity(activityId) != null
            ) {
                return@withTransaction CompletionOutcome.ActivityAlreadyLinked(
                    "Esta corrida já está vinculada a outro treino ou prova.",
                )
            }
            val execution = SessionExecution(
                id = idGenerator(),
                plannedSessionId = plannedSessionId,
                activityId = activityId,
                startedAt = startedAt,
                endedAt = startedAt.plusSeconds(durationSec.toLong()),
                durationSec = durationSec,
                distanceM = distanceM,
                rpe = null,
                source = ExecutionSource.ACTIVITY,
                createdAt = clock.instant(),
                modality = modality,
                lowImpact = lowImpact,
            )
            executions.insert(execution.toEntity())
            val updated = sessions.repairLegacyEvidence(
                id = plannedSessionId,
                executionId = execution.id,
                activityId = activityId,
                completedAt = session.completedAt ?: clock.millis(),
            )
            if (updated != 1) throw SessionChangedException()
            CompletionOutcome.Recorded(execution)
        }
    }.getOrElse { error ->
        when (error) {
            is SQLiteConstraintException -> CompletionOutcome.ActivityAlreadyLinked(
                "Esta corrida já está vinculada a outro treino.",
            )

            is SessionChangedException -> CompletionOutcome.Rejected(
                "Não foi possível reparar o registro. Tente novamente.",
            )

            else -> throw error
        }
    }

    /**
     * Reverts a historical activity link created by `LinkImportedActivityToSession`
     * (ADR 0106): the execution row is deleted and the session returns to
     * PLANNED with completion fields cleared. Plan version/revisions are
     * untouched. Anything unexpected (wrong source/ids, trashed activity with
     * suspended evidence, session changed) rejects without changing data.
     */
    suspend fun undoActivityLink(
        plannedSessionId: String,
        executionId: String,
        activityId: String,
    ): UndoActivityLinkOutcome = runCatching {
        database.withTransaction {
            val execution = executions.findById(executionId)?.toModel()
            val session = sessions.getSession(plannedSessionId)
            val matches = execution != null &&
                execution.source == ExecutionSource.ACTIVITY &&
                execution.plannedSessionId == plannedSessionId &&
                execution.activityId == activityId &&
                session != null &&
                session.status == SessionStatus.DONE &&
                session.completionEvidence == CompletionEvidence.ACTIVITY &&
                session.activityId == activityId &&
                session.executionId == executionId
            if (!matches) {
                return@withTransaction UndoActivityLinkOutcome.Rejected(UNDO_LINK_CHANGED)
            }
            val updated = sessions.undoActivityCompletion(
                id = plannedSessionId,
                executionId = executionId,
                activityId = activityId,
            )
            if (updated != 1) throw SessionChangedException()
            if (executions.deleteById(executionId) != 1) throw SessionChangedException()
            UndoActivityLinkOutcome.Undone
        }
    }.getOrElse { error ->
        when (error) {
            is SessionChangedException, is SQLiteConstraintException ->
                UndoActivityLinkOutcome.Rejected(UNDO_LINK_CHANGED)

            else -> throw error
        }
    }

    /** Closes a day that will not be trained (rest, illness, skip, missed, replaced). */
    suspend fun closeSession(
        plannedSessionId: String,
        reason: SessionClosureReason,
        note: String? = null,
        closedAt: Instant = clock.instant(),
    ): Boolean = sessions.close(
        id = plannedSessionId,
        reason = reason.name,
        note = note?.trim()?.ifBlank { null },
        closedAt = closedAt.toEpochMilli(),
    ) > 0

    private fun SessionExecution.toEntity() = SessionExecutionEntity(
        id = id,
        plannedSessionId = plannedSessionId,
        activityId = activityId,
        startedAt = startedAt?.toEpochMilli(),
        endedAt = endedAt?.toEpochMilli(),
        pausesJson = pauses.toJson(),
        durationSec = durationSec,
        distanceM = distanceM,
        rpe = rpe,
        source = source,
        createdAt = createdAt.toEpochMilli(),
        modality = modality,
        lowImpact = lowImpact,
    )

    private fun SessionExecutionEntity.toModel() = SessionExecution(
        id = id,
        plannedSessionId = plannedSessionId,
        activityId = activityId,
        startedAt = startedAt?.let(Instant::ofEpochMilli),
        endedAt = endedAt?.let(Instant::ofEpochMilli),
        pauses = pausesJson.toPauses(),
        durationSec = durationSec,
        distanceM = distanceM,
        rpe = rpe,
        source = source,
        createdAt = Instant.ofEpochMilli(createdAt),
        modality = modality,
        lowImpact = lowImpact,
    )

    private fun List<ExecutionPause>.toJson(): String = JSONArray().apply {
        forEach { pause ->
            put(
                JSONObject()
                    .put("startedAt", pause.startedAt.toEpochMilli())
                    .put("endedAt", pause.endedAt.toEpochMilli()),
            )
        }
    }.toString()

    private fun String.toPauses(): List<ExecutionPause> {
        val array = runCatching { JSONArray(this) }.getOrElse { return emptyList() }
        return List(array.length()) { index ->
            val row = array.getJSONObject(index)
            ExecutionPause(
                startedAt = Instant.ofEpochMilli(row.getLong("startedAt")),
                endedAt = Instant.ofEpochMilli(row.getLong("endedAt")),
            )
        }
    }

    private companion object {
        const val SECONDS_PER_MINUTE = 60
        const val UNDO_LINK_CHANGED = "Não foi possível desfazer: o vínculo mudou depois."
    }
}

/** Raised inside the transaction when another writer already changed the session. */
private class SessionChangedException : RuntimeException("Session changed concurrently")
