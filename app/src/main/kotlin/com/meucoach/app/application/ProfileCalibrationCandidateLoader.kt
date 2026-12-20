package com.meucoach.app.application

import com.meucoach.app.ui.calibration.recentEffortActivities
import com.meucoach.app.ui.calibration.toCalibrationEfforts
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.calibration.CalibrationCalculator
import com.meucoach.core.domain.calibration.CalibrationInput
import com.meucoach.core.domain.calibration.CalibrationResult
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.AthleteProfile
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/**
 * Loads the deterministic Tier B candidate from recent outdoor efforts.
 *
 * Used by the profile edit flow to detect a manual LTHR/threshold-pace edit
 * that diverges from what the app would estimate (ADR 0089). Read-only: it
 * never saves a profile or a calibration.
 */
class ProfileCalibrationCandidateLoader @Inject constructor(
    private val activities: ActivityRepository,
    private val plans: TrainingPlanRepository,
) {
    suspend fun load(profile: AthleteProfile, today: LocalDate, zone: ZoneId): CalibrationResult? {
        val recent = recentEffortActivities(activities.listActivitySummaries(), zone, today)
        val linked = plans.getLinkedSessionsByActivityId(recent.map { it.id })
        val efforts = recent.toCalibrationEfforts(zone, linked)
        val outdoor = efforts.count { it.modality == ActivityModality.OUTDOOR }
        val result = CalibrationCalculator.calibrate(
            CalibrationInput(
                profile = profile,
                today = today,
                performance = null,
                recentActivitiesWithHeartRateAndPace = outdoor,
                trainingEfforts = efforts,
            ),
        )
        return result.takeIf { it.lthr != null || it.thresholdPace != null }
    }
}
