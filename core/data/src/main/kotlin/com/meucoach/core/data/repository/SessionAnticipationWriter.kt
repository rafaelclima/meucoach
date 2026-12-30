package com.meucoach.core.data.repository

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.db.entity.PlannedSessionEntity
import com.meucoach.core.data.db.entity.WeeklyPlanEntity
import com.meucoach.core.data.db.entity.WeeklyPlanRevisionEntity
import com.meucoach.core.data.prescription.PlanJson
import com.meucoach.core.data.prescription.PlanningSnapshotJson
import com.meucoach.core.data.profile.toModel
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.SessionRelocator
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.replan.PlanningFingerprints
import com.meucoach.core.domain.replan.ReplanSuggestion
import com.meucoach.core.model.AthleteProfile
import java.time.Clock
import java.time.LocalDate

/**
 * Transactional writer of the explicit anticipation to today (ADR 0086).
 *
 * The generic replanner protects today; this path is the sole exception and
 * records the previous today/origin sessions in an append-only revision so
 * `undo` can restore them before completion. Only the origin and today are
 * touched; every other session is preserved and the aggregates are recomputed
 * from the stored rows.
 */
internal class SessionAnticipationWriter(
    private val database: MeuCoachDatabase,
    private val clock: Clock = Clock.systemUTC(),
) {
    private val plans = database.trainingPlanDao()
    private val revisions = database.weeklyPlanRevisionDao()

    suspend fun apply(
        suggestion: ReplanSuggestion,
        candidate: WeeklyPlan,
        today: LocalDate,
        currentInputsHash: String?,
    ): ReplanApplyOutcome = runCatching {
        database.withTransaction {
            when (val header = validateHeader(suggestion, candidate, today, currentInputsHash)) {
                is Header.Failed -> header.outcome

                is Header.Ready -> when (val rows = validateRows(header.stored, suggestion, candidate, today)) {
                    is Rows.Failed -> rows.outcome
                    is Rows.Ready -> persist(header.stored, rows, suggestion, candidate)
                }
            }
        }
    }.getOrElse { error ->
        when (error) {
            is SQLiteConstraintException, is IllegalArgumentException -> ReplanApplyOutcome.Failed(
                ReplanApplyFailure.INVALID_CANDIDATE,
                "A antecipação conflitou com o estado atual; nada foi alterado.",
            )

            else -> throw error
        }
    }

    suspend fun undo(weekStart: LocalDate, today: LocalDate, expectedVersion: Int): ReplanUndoOutcome = runCatching {
        database.withTransaction {
            when (val context = validateUndo(weekStart, today, expectedVersion)) {
                is Undo.Failed -> context.outcome
                is Undo.Ready -> persistUndo(context, weekStart)
            }
        }
    }.getOrElse { error ->
        when (error) {
            is SQLiteConstraintException, is IllegalArgumentException -> ReplanUndoOutcome.Failed(
                ReplanApplyFailure.INVALID_CANDIDATE,
                "O cancelamento conflitou com o estado atual; nada foi alterado.",
            )

            else -> throw error
        }
    }

    private suspend fun validateHeader(
        suggestion: ReplanSuggestion,
        candidate: WeeklyPlan,
        today: LocalDate,
        currentInputsHash: String?,
    ): Header {
        val move = suggestion.intent.sessionMove
            ?: return applyFailure(
                ReplanApplyFailure.INVALID_CANDIDATE,
                "A antecipação exige um movimento de treino explícito.",
            )
        if (move.toDate != today || !move.fromDate.isAfter(today)) {
            return applyFailure(
                ReplanApplyFailure.INVALID_CANDIDATE,
                "A antecipação só move um treino futuro para hoje.",
            )
        }
        if (candidate.weekStart != suggestion.weekStart) {
            return applyFailure(
                ReplanApplyFailure.INVALID_CANDIDATE,
                "A sugestão pertence a outra semana.",
            )
        }
        val stored = plans.getPlan(suggestion.weekStart.toString())
            ?: return applyFailure(ReplanApplyFailure.NO_PLAN, "O plano desta semana não existe mais.")
        if (stored.version != suggestion.expectedVersion) {
            return applyFailure(
                ReplanApplyFailure.STALE_VERSION,
                "O plano mudou desde esta sugestão. Avalie novamente.",
            )
        }
        val profile = database.profileDao().get()?.toModel()
            ?: return applyFailure(
                ReplanApplyFailure.STALE_PROFILE,
                "O perfil mudou desde esta sugestão. Avalie novamente.",
            )
        if (!matchesFingerprint(profile, suggestion)) {
            return applyFailure(
                ReplanApplyFailure.STALE_PROFILE,
                "O perfil ou o fuso mudou desde esta sugestão. Avalie novamente.",
            )
        }
        if (currentInputsHash != null && currentInputsHash != suggestion.expectedInputsHash) {
            return applyFailure(
                ReplanApplyFailure.STALE_INPUTS,
                "Os dados usados na sugestão mudaram. Avalie novamente.",
            )
        }
        if (!matchesAvailability(stored, suggestion)) {
            return applyFailure(
                ReplanApplyFailure.STALE_AVAILABILITY,
                "Sua disponibilidade mudou desde esta sugestão. Avalie novamente.",
            )
        }
        if (!citesMoveRule(candidate, suggestion)) {
            return applyFailure(
                ReplanApplyFailure.INVALID_CANDIDATE,
                "A sugestão não cita a regra do movimento de treino.",
            )
        }
        return Header.Ready(stored)
    }

    private suspend fun validateRows(
        stored: WeeklyPlanEntity,
        suggestion: ReplanSuggestion,
        candidate: WeeklyPlan,
        today: LocalDate,
    ): Rows {
        val move = requireNotNull(suggestion.intent.sessionMove) { "Move validated before rows" }
        val storedSessions = plans.getSessions(stored.weekStart)
        val origin = storedSessions.firstOrNull { it.date == move.fromDate.toString() }
            ?: return rowsFailure(
                ReplanApplyFailure.INVALID_CANDIDATE,
                "Treino de origem não encontrado nesta semana.",
            )
        val todayRow = storedSessions.firstOrNull { it.date == today.toString() }
        val candidateToday = candidate.sessions
            .filter { it.date == today }
            .singleOrNull()
            ?: return rowsFailure(
                ReplanApplyFailure.INVALID_CANDIDATE,
                "A sugestão precisa conter exatamente o treino de hoje.",
            )
        val failure = when {
            !origin.isTrainableOrigin() -> rowsFailure(
                ReplanApplyFailure.INVALID_CANDIDATE,
                "O treino de origem não está planejado e treinável.",
            )

            todayRow != null && !todayRow.isPlannedRest() -> rowsFailure(
                ReplanApplyFailure.PROTECTED_CONFLICT,
                "Hoje já tem um treino planejado ou encerrado; nada foi alterado.",
            )

            candidate.sessions.any { it.date == move.fromDate } -> rowsFailure(
                ReplanApplyFailure.INVALID_CANDIDATE,
                "A sugestão ainda mantém o treino no dia de origem.",
            )

            !candidateToday.isCleanPlanned() -> rowsFailure(
                ReplanApplyFailure.INVALID_CANDIDATE,
                "O treino de hoje não é uma sessão planejada limpa.",
            )

            !candidateToday.sameTrainingAs(origin.toModel()) -> rowsFailure(
                ReplanApplyFailure.INVALID_CANDIDATE,
                "O treino de hoje não corresponde ao conteúdo do dia de origem.",
            )

            else -> null
        }
        return failure ?: Rows.Ready(origin = origin, todayRow = todayRow, candidateToday = candidateToday)
    }

    private suspend fun persist(
        stored: WeeklyPlanEntity,
        rows: Rows.Ready,
        suggestion: ReplanSuggestion,
        candidate: WeeklyPlan,
    ): ReplanApplyOutcome {
        val weekStart = LocalDate.parse(stored.weekStart)
        val todayEntity = rows.candidateToday.toEntity(weekStart, clock.millis())
        if (rows.todayRow == null) {
            plans.insertRevisionSessions(listOf(todayEntity))
        } else {
            check(plans.updateSession(todayEntity) == 1) { "Today row disappeared during anticipation" }
        }
        check(plans.deletePlannedSession(rows.origin.id) == 1) { "Origin row disappeared during anticipation" }

        val mergedSessions = plans.getSessions(stored.weekStart)
        val toVersion = stored.version + 1
        val revision = WeeklyPlanRevisionEntity(
            id = "${stored.weekStart}-v$toVersion",
            weekStart = stored.weekStart,
            fromVersion = stored.version,
            toVersion = toVersion,
            fromInputsHash = stored.inputsHash,
            toInputsHash = suggestion.expectedInputsHash,
            fromAvailabilityHash = stored.availabilityHash,
            toAvailabilityHash = suggestion.availabilityHash,
            fromFingerprintVersion = stored.generatedFromFingerprintVersion,
            fromFingerprint = stored.generatedFromFingerprint,
            fromProfileSnapshotJson = stored.generatedFromProfileSnapshotJson,
            fromTemporalContextHash = stored.temporalContextHash,
            toFingerprintVersion = suggestion.expectedFingerprintVersion,
            toFingerprint = suggestion.expectedFingerprint,
            toProfileSnapshotJson = PlanningSnapshotJson.toJson(suggestion.profileSnapshot),
            toTemporalContextHash = suggestion.expectedTemporalContextHash,
            generatorVersion = stored.generatorVersion,
            previousPlanJson = PlanJson.planMetadataToJson(stored).toString(),
            replacedSessionsJson = PlanJson.sessionsToJson(listOfNotNull(rows.todayRow, rows.origin)),
            trigger = TrainingPlanRepository.ANTICIPATION_TRIGGER,
            reason = suggestion.rationale,
            ruleIdsJson = suggestion.ruleIds.toJson(),
            evidenceIdsJson = suggestion.evidenceIds.toJson(),
            confidence = suggestion.confidence,
            createdAt = clock.millis(),
        )
        revisions.insert(revision)
        val updated = stored.copy(
            version = toVersion,
            revisionReason = suggestion.rationale,
            revisedAt = clock.millis(),
            inputsHash = suggestion.expectedInputsHash,
            availabilityHash = suggestion.availabilityHash,
            generatedFromFingerprintVersion = suggestion.expectedFingerprintVersion,
            generatedFromFingerprint = suggestion.expectedFingerprint,
            generatedFromProfileSnapshotJson = PlanningSnapshotJson.toJson(suggestion.profileSnapshot),
            lastEvaluatedFingerprintVersion = suggestion.expectedFingerprintVersion,
            lastEvaluatedFingerprint = suggestion.expectedFingerprint,
            temporalContextHash = suggestion.expectedTemporalContextHash,
            lastEvaluatedRaceContextHash = suggestion.raceContextHash
                ?: stored.lastEvaluatedRaceContextHash,
            weeklyMinutes = mergedSessions.sumOf { it.durationMin ?: 0 },
            longRunMinutes = mergedSessions.firstOrNull { it.type == WorkoutType.LONG }?.durationMin,
            qualityCount = mergedSessions.count { it.type == WorkoutType.QUALITY },
            rationale = candidate.rationale,
            confidence = candidate.confidence,
            ruleIdsJson = candidate.ruleIds.toJson(),
            evidenceIdsJson = candidate.evidenceIds.toJson(),
        )
        check(plans.updatePlan(updated) == 1) { "Plan row disappeared during anticipation" }
        return ReplanApplyOutcome.Applied(version = toVersion, revisionId = revision.id)
    }

    private suspend fun validateUndo(weekStart: LocalDate, today: LocalDate, expectedVersion: Int): Undo {
        val stored = plans.getPlan(weekStart.toString())
        val revision = revisions.getForWeek(weekStart.toString()).lastOrNull()
        val headerFailure = when {
            stored == null -> undoFailure(
                ReplanApplyFailure.NO_PLAN,
                "O plano desta semana não existe mais.",
            )

            stored.version != expectedVersion -> undoFailure(
                ReplanApplyFailure.STALE_VERSION,
                "O plano mudou desde este ajuste. Nada foi desfeito.",
            )

            revision == null -> undoFailure(
                ReplanApplyFailure.NOTHING_TO_UNDO,
                "Não há uma antecipação para cancelar nesta semana.",
            )

            revision.toVersion != stored.version ||
                revision.trigger != TrainingPlanRepository.ANTICIPATION_TRIGGER ->
                undoFailure(
                    ReplanApplyFailure.NOTHING_TO_UNDO,
                    "Não há uma antecipação para cancelar nesta semana.",
                )

            else -> null
        }
        if (headerFailure != null) return headerFailure
        val readyStored = requireNotNull(stored)
        val readyRevision = requireNotNull(revision)
        val previousSessions = PlanJson.sessionsFromJson(readyRevision.replacedSessionsJson, weekStart.toString())
        val previousToday = previousSessions.firstOrNull { it.date == today.toString() }
        val previousOrigin = previousSessions.firstOrNull { it.date != today.toString() }
            ?: return undoFailure(
                ReplanApplyFailure.INVALID_CANDIDATE,
                "A antecipação não tem o treino de origem para restaurar.",
            )
        val currentSessions = plans.getSessions(weekStart.toString())
        val currentToday = currentSessions.firstOrNull { it.date == today.toString() }
            ?: return undoFailure(
                ReplanApplyFailure.NOTHING_TO_UNDO,
                "O treino de hoje não está mais no plano.",
            )
        val rowsFailure = when {
            currentToday.status != SessionStatus.PLANNED -> undoFailure(
                ReplanApplyFailure.PROTECTED_CONFLICT,
                "Não é possível cancelar uma antecipação depois de concluída ou encerrada.",
            )

            currentSessions.any { it.date == previousOrigin.date } -> undoFailure(
                ReplanApplyFailure.PROTECTED_CONFLICT,
                "O dia de origem já tem uma sessão; nada foi desfeito.",
            )

            !currentToday.toModel().sameTrainingAs(previousOrigin.toModel()) ||
                SessionRelocator.MOVE_RULE_ID !in currentToday.ruleIdsJson.toList() ->
                undoFailure(
                    ReplanApplyFailure.PROTECTED_CONFLICT,
                    "O treino de hoje mudou desde a antecipação; nada foi desfeito.",
                )

            else -> null
        }
        return rowsFailure ?: Undo.Ready(
            stored = readyStored,
            revision = readyRevision,
            previousToday = previousToday,
            previousOrigin = previousOrigin,
            currentToday = currentToday,
        )
    }

    private suspend fun persistUndo(context: Undo.Ready, weekStart: LocalDate): ReplanUndoOutcome {
        if (context.previousToday == null) {
            check(plans.deletePlannedSession(context.currentToday.id) == 1) {
                "Today row disappeared during anticipation undo"
            }
        } else {
            check(plans.updateSession(context.previousToday.copy(weekStart = weekStart.toString())) == 1) {
                "Today row disappeared during anticipation undo"
            }
        }
        val restoredOrigin = context.previousOrigin.copy(weekStart = weekStart.toString())
        plans.insertRevisionSessions(listOf(restoredOrigin))
        val mergedSessions = plans.getSessions(weekStart.toString())
        val toVersion = context.stored.version + 1
        val undoRevision = WeeklyPlanRevisionEntity(
            id = "$weekStart-v$toVersion",
            weekStart = weekStart.toString(),
            fromVersion = context.stored.version,
            toVersion = toVersion,
            fromInputsHash = context.stored.inputsHash,
            toInputsHash = context.revision.fromInputsHash ?: context.stored.generatorVersion,
            fromAvailabilityHash = context.stored.availabilityHash,
            toAvailabilityHash = context.revision.fromAvailabilityHash ?: context.stored.generatorVersion,
            fromFingerprintVersion = context.stored.generatedFromFingerprintVersion,
            fromFingerprint = context.stored.generatedFromFingerprint,
            fromProfileSnapshotJson = context.stored.generatedFromProfileSnapshotJson,
            fromTemporalContextHash = context.stored.temporalContextHash,
            toFingerprintVersion = context.revision.fromFingerprintVersion,
            toFingerprint = context.revision.fromFingerprint,
            toProfileSnapshotJson = context.revision.fromProfileSnapshotJson,
            toTemporalContextHash = context.revision.fromTemporalContextHash,
            generatorVersion = context.stored.generatorVersion,
            previousPlanJson = PlanJson.planMetadataToJson(context.stored).toString(),
            replacedSessionsJson = PlanJson.sessionsToJson(listOf(context.currentToday)),
            trigger = TrainingPlanRepository.UNDO_TRIGGER,
            reason = TrainingPlanRepository.ANTICIPATION_UNDO_REASON,
            ruleIdsJson = context.stored.ruleIdsJson,
            evidenceIdsJson = context.stored.evidenceIdsJson,
            confidence = context.stored.confidence,
            createdAt = clock.millis(),
        )
        revisions.insert(undoRevision)
        val updated = context.stored.copy(
            version = toVersion,
            revisionReason = TrainingPlanRepository.ANTICIPATION_UNDO_REASON,
            revisedAt = clock.millis(),
            inputsHash = context.revision.fromInputsHash,
            availabilityHash = context.revision.fromAvailabilityHash,
            generatedFromFingerprintVersion = context.revision.fromFingerprintVersion,
            generatedFromFingerprint = context.revision.fromFingerprint,
            generatedFromProfileSnapshotJson = context.revision.fromProfileSnapshotJson,
            lastEvaluatedFingerprintVersion = context.revision.fromFingerprintVersion,
            lastEvaluatedFingerprint = context.revision.fromFingerprint,
            temporalContextHash = context.revision.fromTemporalContextHash,
            weeklyMinutes = mergedSessions.sumOf { it.durationMin ?: 0 },
            longRunMinutes = mergedSessions.firstOrNull { it.type == WorkoutType.LONG }?.durationMin,
            qualityCount = mergedSessions.count { it.type == WorkoutType.QUALITY },
            rationale = TrainingPlanRepository.ANTICIPATION_UNDO_REASON,
        )
        check(plans.updatePlan(updated) == 1) { "Plan row disappeared during anticipation undo" }
        return ReplanUndoOutcome.Applied(version = toVersion, revisionId = undoRevision.id)
    }

    private fun matchesFingerprint(profile: AthleteProfile, suggestion: ReplanSuggestion): Boolean {
        val fingerprint = PlanningFingerprints.of(profile)
        return fingerprint.version == suggestion.expectedFingerprintVersion &&
            fingerprint.hash == suggestion.expectedFingerprint &&
            PlanningFingerprints.temporalContextHash(profile) == suggestion.expectedTemporalContextHash
    }

    private fun matchesAvailability(stored: WeeklyPlanEntity, suggestion: ReplanSuggestion): Boolean =
        stored.availabilityHash == null ||
            suggestion.expectedAvailabilityHash == null ||
            stored.availabilityHash == suggestion.expectedAvailabilityHash

    private fun citesMoveRule(candidate: WeeklyPlan, suggestion: ReplanSuggestion): Boolean =
        SessionRelocator.MOVE_RULE_ID in candidate.ruleIds &&
            SessionRelocator.MOVE_RULE_ID in suggestion.ruleIds

    private fun applyFailure(failure: ReplanApplyFailure, message: String): Header =
        Header.Failed(ReplanApplyOutcome.Failed(failure, message))

    private fun rowsFailure(failure: ReplanApplyFailure, message: String): Rows =
        Rows.Failed(ReplanApplyOutcome.Failed(failure, message))

    private fun undoFailure(failure: ReplanApplyFailure, message: String): Undo =
        Undo.Failed(ReplanUndoOutcome.Failed(failure, message))

    private sealed interface Header {
        data class Ready(val stored: WeeklyPlanEntity) : Header

        data class Failed(val outcome: ReplanApplyOutcome) : Header
    }

    private sealed interface Rows {
        data class Ready(
            val origin: PlannedSessionEntity,
            val todayRow: PlannedSessionEntity?,
            val candidateToday: PlannedSession,
        ) : Rows

        data class Failed(val outcome: ReplanApplyOutcome) : Rows
    }

    private sealed interface Undo {
        data class Ready(
            val stored: WeeklyPlanEntity,
            val revision: WeeklyPlanRevisionEntity,
            val previousToday: PlannedSessionEntity?,
            val previousOrigin: PlannedSessionEntity,
            val currentToday: PlannedSessionEntity,
        ) : Undo

        data class Failed(val outcome: ReplanUndoOutcome) : Undo
    }
}

private fun PlannedSessionEntity.isTrainableOrigin(): Boolean = status == SessionStatus.PLANNED &&
    type != WorkoutType.REST &&
    durationMin != null

private fun PlannedSessionEntity.isPlannedRest(): Boolean = status == SessionStatus.PLANNED && type == WorkoutType.REST

private fun PlannedSession.isCleanPlanned(): Boolean = status == SessionStatus.PLANNED &&
    completionEvidence == null &&
    executionId == null &&
    activityId == null &&
    closureReason == null &&
    closedAt == null
