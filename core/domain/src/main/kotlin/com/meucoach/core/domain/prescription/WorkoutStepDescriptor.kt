package com.meucoach.core.domain.prescription

/** Role of one step in the structured projection of a [WorkoutStructure]. */
enum class WorkoutStepKind {
    WARMUP,
    WORK,
    RECOVERY,
    STRIDES,
    RACE_PACE,
    WALK,
    COOLDOWN,
    EASY_REMAINING,
}

/**
 * One step of a workout shown to the athlete before the session starts:
 * the same sentence as [WorkoutStructure.steps] plus its role and duration.
 *
 * A leaf is a single step ([repetitions] null, no [children]). A group is a
 * repetition block: [repetitions] is the cycle count, [durationSec] covers
 * every cycle including the recovery after the last one (mirroring
 * [WorkoutBlock.plannedSeconds]), and [children] holds one work/recovery
 * cycle as flat leaves. [verbalTarget] is the short intensity phrase of a
 * WORK/RACE_PACE block target, or null when the block carries no target.
 * [distanceMeters] is the prescribed meters of one repetition (ADR 0113);
 * [paceLabel] is the display-ready pace text resolved by the briefing from
 * the day's targets, or null without calibration. This is a pure projection
 * of the structure: nothing here is persisted.
 */
data class WorkoutStepDescriptor(
    val kind: WorkoutStepKind,
    val title: String,
    val detail: String,
    val durationSec: Int,
    val repetitions: Int? = null,
    val children: List<WorkoutStepDescriptor> = emptyList(),
    val verbalTarget: String? = null,
    val note: String? = null,
    /** Prescribed meters of one repetition; null for duration blocks (ADR 0113). */
    val distanceMeters: Int? = null,
    /** Display-ready pace text resolved by the briefing; null when absent (ADR 0113). */
    val paceLabel: String? = null,
) {
    init {
        require(title.isNotBlank()) { "Step title must not be blank" }
        require(detail.isNotBlank()) { "Step detail must not be blank" }
        require(durationSec > 0) { "Step duration must be positive" }
        require(verbalTarget == null || verbalTarget.isNotBlank()) {
            "Step verbal target must not be blank"
        }
        require(note == null || note.isNotBlank()) { "Step note must not be blank" }
        if (repetitions == null) {
            require(children.isEmpty()) { "A leaf step cannot carry children" }
        } else {
            require(repetitions >= 2) { "A repetition group needs at least two repetitions" }
            require(children.size in 1..2) { "A repetition group carries one work/recovery cycle" }
            require(children.all { it.repetitions == null && it.children.isEmpty() }) {
                "Repetition children are flat leaves"
            }
        }
    }
}

/**
 * Total planned seconds of a descriptor list, counting each top-level step
 * once (group children are a per-cycle mould, not extra time). Null when
 * there is no structure to describe — absence is never reported as zero.
 */
fun List<WorkoutStepDescriptor>.totalDurationSecOrNull(): Long? =
    if (isEmpty()) null else sumOf { it.durationSec.toLong() }
