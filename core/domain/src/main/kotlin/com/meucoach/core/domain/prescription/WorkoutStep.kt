package com.meucoach.core.domain.prescription

/**
 * One timed step of a guided session (ADR 0100 §2.2): the human-readable
 * label of the block plus the seconds it is expected to occupy. Steps are
 * copied from [WorkoutStructure] via [WorkoutStructure.timedSteps]; the
 * guided player never invents blocks of its own. [estimated] marks a
 * distance block whose seconds come from the planning estimate (ADR 0113):
 * the player turns by that time but the athlete follows the distance on
 * their watch/treadmill — no measured distance is ever implied.
 */
data class WorkoutStep(val label: String, val durationSec: Int, val estimated: Boolean = false) {
    init {
        require(label.isNotBlank()) { "Step label must not be blank" }
        require(durationSec > 0) { "Step duration must be positive" }
    }
}
