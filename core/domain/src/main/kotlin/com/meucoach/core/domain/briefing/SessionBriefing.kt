package com.meucoach.core.domain.briefing

import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.WorkoutStepDescriptor
import com.meucoach.core.domain.prescription.WorkoutStepKind
import com.meucoach.core.domain.prescription.WorkoutStructure
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.prescription.totalDurationSecOrNull
import com.meucoach.core.model.DataConfidence
import java.time.LocalDate

/**
 * Read-only briefing of the day, derived from the persisted DailyPrescription (C3-03).
 *
 * Every number is copied from the prescription: the briefing never recalculates a
 * target, never adds a block/interval/warm-up and never rewrites a finished day.
 * The rule/evidence IDs stay in the contract for audit and are not part of the
 * common UI surface.
 */
data class SessionBriefing(
    val date: LocalDate,
    val title: String,
    val workoutType: WorkoutType,
    val durationMin: Int?,
    val targets: PrescriptionTargets,
    val rationale: String,
    val confidence: DataConfidence,
    /** Persisted prescription IDs, copied unchanged (stop rule only if already cited). */
    val ruleIds: List<String>,
    val evidenceIds: List<String>,
    /** Generic guidance compatible with the prescribed type and targets. */
    val howToRun: String,
    /** Conservative guidance without numbers or an unevaluated alternative workout. */
    val ifHard: String,
    /**
     * Executable structure copied from the prescription (ADR 0047 §2.1, C4-19).
     * Null when the day has no shape; when present, [steps] and
     * [stepDescriptors] list the same work in order and never promise more
     * than [durationMin].
     */
    val structure: WorkoutStructure? = null,
    /** Ordered steps derived from [structure]; empty when there is no shape. */
    val steps: List<String> = emptyList(),
    /**
     * Structured projection of the same steps, so the UI can group a
     * repetition block without parsing text. Empty when there is no shape.
     */
    val stepDescriptors: List<WorkoutStepDescriptor> = emptyList(),
    /** Identifies the briefing template version; the text itself is not persisted. */
    val engineVersion: String = SessionBriefingEngine.ENGINE_VERSION,
) {
    init {
        require(title.isNotBlank()) { "Briefing title must not be blank" }
        require(rationale.isNotBlank()) { "Briefing must have a rationale" }
        require(ruleIds.isNotEmpty()) { "Briefing must cite at least one rule" }
        require(evidenceIds.isNotEmpty()) { "Briefing must cite at least one evidence" }
        require(howToRun.isNotBlank()) { "Briefing must explain how to run" }
        require(ifHard.isNotBlank()) { "Briefing must explain what to do when it is hard" }
        require(engineVersion.isNotBlank()) { "Briefing engine version must not be blank" }
        require(structure == null || durationMin != null) {
            "A structured briefing requires a duration"
        }
        require(structure == null || structure.totalMin == durationMin) {
            "Briefing structure must fit the briefing duration"
        }
        require((structure == null) == steps.isEmpty()) {
            "Briefing steps must come from the structure"
        }
        require((structure == null) == stepDescriptors.isEmpty()) {
            "Briefing step descriptors must come from the structure"
        }
        require(structure == null || stepDescriptors.map { it.detail } == steps) {
            "Briefing step descriptors must mirror the briefing steps"
        }
    }

    val isRest: Boolean get() = workoutType == WorkoutType.REST

    /**
     * Planned seconds of every step, counted once at the top level. Null
     * when the day has no shape — absence is never reported as zero.
     */
    val totalStepsDurationSec: Long? get() = stepDescriptors.totalDurationSecOrNull()

    /**
     * Total prescribed meters of every work block (ADR 0113). Null when the
     * day has no work block or any work block is prescribed by duration —
     * a partial distance is never presented as the session total.
     */
    val totalDistanceMeters: Int?
        get() {
            val workSteps = stepDescriptors.filter { descriptor ->
                descriptor.kind == WorkoutStepKind.WORK || descriptor.kind == WorkoutStepKind.RACE_PACE
            }
            if (workSteps.isEmpty()) return null
            var total = 0
            for (step in workSteps) {
                val perRepetition = step.distanceMeters ?: return null
                total += if (step.repetitions != null) perRepetition * step.repetitions else perRepetition
            }
            return total
        }
}
