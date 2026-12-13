package com.meucoach.core.data.repository

import com.meucoach.core.data.db.entity.PlannedSessionEntity
import com.meucoach.core.data.db.entity.plannedSessionId
import com.meucoach.core.data.prescription.PrescriptionJson
import com.meucoach.core.data.prescription.WorkoutStructureJson
import com.meucoach.core.domain.prescription.PlanDecision
import com.meucoach.core.domain.prescription.PlanDecisionReason
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.QualityKind
import com.meucoach.core.domain.prescription.SessionStatus
import org.json.JSONArray
import java.time.Instant
import java.time.LocalDate

/** Shared session mapping for the plan writer and the anticipation writer. */
internal fun PlannedSessionEntity.toModel(): PlannedSession = PlannedSession(
    date = LocalDate.parse(date),
    type = type,
    title = title,
    durationMin = durationMin,
    rationale = rationale,
    ruleIds = ruleIdsJson.toList(),
    evidenceIds = evidenceIdsJson.toList(),
    targets = PrescriptionJson.targetsFromJson(targetsJson),
    status = status,
    skipReason = skipReason,
    completionEvidence = completionEvidence,
    executionId = executionId,
    activityId = activityId,
    closureReason = closureReason,
    closedAt = closedAt?.let(Instant::ofEpochMilli),
    qualityKind = qualityKind?.let { runCatching { QualityKind.valueOf(it) }.getOrNull() },
    planDecision = planDecisionCode?.let { code ->
        runCatching { PlanDecisionReason.valueOf(code) }.getOrNull()
            ?.let { PlanDecision(it, planDecisionDetail?.takeIf(String::isNotBlank)) }
    },
    structure = WorkoutStructureJson.fromJson(structureJson),
)

internal fun PlannedSession.toEntity(weekStart: LocalDate, nowMillis: Long): PlannedSessionEntity =
    PlannedSessionEntity(
        id = plannedSessionId(weekStart, date),
        weekStart = weekStart.toString(),
        date = date.toString(),
        type = type,
        title = title,
        durationMin = durationMin,
        rationale = rationale,
        ruleIdsJson = ruleIds.toJson(),
        evidenceIdsJson = evidenceIds.toJson(),
        targetsJson = PrescriptionJson.targetsToJson(targets),
        status = status,
        skipReason = skipReason,
        completedAt = if (status == SessionStatus.DONE) nowMillis else null,
        completionEvidence = completionEvidence,
        executionId = executionId,
        activityId = activityId,
        closureReason = closureReason,
        closedAt = closedAt?.toEpochMilli(),
        structureJson = structure?.let(WorkoutStructureJson::toJson),
        qualityKind = qualityKind?.name,
        planDecisionCode = planDecision?.reason?.name,
        planDecisionDetail = planDecision?.detail,
    )

/** Exact training content; date, status and provenance are intentionally excluded. */
internal fun PlannedSession.sameTrainingAs(other: PlannedSession): Boolean = type == other.type &&
    title == other.title &&
    durationMin == other.durationMin &&
    targets == other.targets &&
    structure == other.structure &&
    qualityKind == other.qualityKind &&
    planDecision == other.planDecision

internal fun List<String>.toJson(): String = JSONArray(this).toString()

internal fun String.toList(): List<String> {
    val array = JSONArray(this)
    return List(array.length()) { index -> array.getString(index) }
}
