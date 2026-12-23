package com.meucoach.core.domain.coach

import com.meucoach.core.domain.feedback.SessionComparison
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.Pace
import java.time.LocalDate

/**
 * What the athlete actually did, reduced to deterministic facts.
 *
 * Pace/FC are deliberately absent: the comparison carries only verdicts
 * (`WITHIN`/`ABOVE`/`BELOW`), and the exact numbers stay in the deterministic
 * card/Today. A manual completion has duration/RPE but no comparison.
 * (Extracted in CL-08 from the removed open-answer dossier; the sources
 * and cards still consume it.)
 */
data class CoachExecution(
    /** Day the session was executed, so the source can say today vs. the last one. */
    val date: LocalDate,
    val durationMin: Int,
    val distanceKm: Double? = null,
    val rpe: Int? = null,
    val evidence: CompletionEvidence? = null,
    val comparison: SessionComparison? = null,
) {
    init {
        require(durationMin > 0) { "Executed duration must be positive" }
        require(distanceKm == null || (distanceKm.isFinite() && distanceKm >= 0.0)) {
            "Executed distance must be finite and non-negative"
        }
        require(rpe == null || rpe in 1..10) { "Executed RPE must be between 1 and 10" }
    }
}

/**
 * Last run of the same workout type used as a reference for today's session.
 *
 * The source chooses it; it is executed data (what the athlete did), never a
 * target invented for the current day. (Extracted in CL-08 from the
 * removed fact-pack builder; the source and card still consume it.)
 */
data class CoachApplyReference(
    val date: LocalDate,
    val workoutType: WorkoutType,
    val distanceKm: Double,
    val durationSec: Int,
    val averagePace: Pace? = null,
    val averageHeartRate: Int? = null,
    val rpe: Int? = null,
) {
    init {
        require(distanceKm.isFinite() && distanceKm >= 0.0) { "Distance must be finite and non-negative" }
        require(durationSec > 0) { "Duration must be positive" }
        require(averageHeartRate == null || averageHeartRate in 30..250) { "Heart rate out of range" }
        require(rpe == null || rpe in 1..10) { "RPE must be between 1 and 10" }
    }
}
