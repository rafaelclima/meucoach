package com.meucoach.app.ui.activitydetail

import com.meucoach.app.application.SessionLinkEvidence
import com.meucoach.app.application.SessionLinkPreview
import com.meucoach.app.application.SessionLinkReceipt
import com.meucoach.app.application.SessionLinkTarget
import com.meucoach.core.data.repository.StoredActivity
import com.meucoach.core.data.repository.StoredAlternate
import com.meucoach.core.domain.feedback.ComparisonPlan
import com.meucoach.core.domain.feedback.SessionComparison
import com.meucoach.core.domain.feedback.SessionComparisonCalculator
import com.meucoach.core.domain.insights.ActivityInsightsCalculator
import com.meucoach.core.domain.prescription.HeartRateTarget
import com.meucoach.core.domain.prescription.PaceTarget
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.story.StoryPlanCalculator
import com.meucoach.core.domain.story.StoryRecipe
import com.meucoach.core.domain.story.routeData
import com.meucoach.core.domain.zones.HrZoneDistributionCalculator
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
import com.meucoach.core.model.modalitySourceForParser
import java.time.Instant
import java.time.LocalDate

internal object ActivityDetailTestData {
    fun state(
        comparison: SessionComparison? = null,
        storedActivity: StoredActivity? = null,
        importWarnings: List<String> = storedActivity?.importWarnings.orEmpty(),
        lthr: Int? = LTHR,
    ): ActivityDetailUiState {
        val activity = storedActivity ?: activity()
        val recipe = StoryRecipe()
        val plan = StoryPlanCalculator.calculate(
            activity = activity.imported,
            targetDurationSec = recipe.targetDurationSec(activity.imported.distanceM?.let { it / 1_000.0 }),
            lthrBpm = lthr,
        )?.copy(localDate = activity.localDate)
        val artPlan = plan ?: StoryPlanCalculator.calculateWithoutRoute(activity.imported)
            ?.copy(localDate = activity.localDate)
        return ActivityDetailUiState(
            isLoading = false,
            activity = activity,
            insights = ActivityInsightsCalculator().calculateForActivity(activity.imported),
            hrZones = lthr?.let { value ->
                HrZoneDistributionCalculator.calculate(activity.imported.samples, value)
            },
            lthr = lthr,
            comparison = comparison,
            chartData = chartData(activity.imported.samples, activity.imported.durationSec),
            routeData = routeData(activity.imported.samples),
            hasHeartRateSamples = activity.imported.samples.any { it.heartRate != null },
            importWarnings = importWarnings,
            storyStudio = StoryStudioUiState(
                recipe = recipe,
                plan = plan,
                artPlan = artPlan,
            ),
        )
    }

    fun linkedComparison(): SessionComparison = SessionComparisonCalculator.compare(
        linkedPlan = ComparisonPlan(
            title = "Fácil 30 min",
            type = WorkoutType.EASY,
            durationMin = 30,
            targets = PrescriptionTargets(
                pace = PaceTarget(fast = Pace.fromSecondsPerKm(350), slow = Pace.fromSecondsPerKm(390)),
                heartRate = HeartRateTarget(140, 155),
                zone = "Z2",
                distanceKm = 5.5,
                primary = TargetKind.HEART_RATE,
            ),
        ),
        activity = summary(),
        rpe = 5,
    )

    fun linkedComparisonWithNotes(): SessionComparison = SessionComparisonCalculator.compare(
        linkedPlan = ComparisonPlan(
            title = "Fácil 30 min",
            type = WorkoutType.EASY,
            durationMin = 30,
            targets = PrescriptionTargets(
                heartRate = HeartRateTarget(140, 155),
                distanceKm = 5.0,
                primary = TargetKind.HEART_RATE,
            ),
        ),
        activity = ActivitySummary(
            id = "activity-1",
            source = ActivitySource.FIT,
            sport = Sport.RUNNING,
            startTime = Instant.parse("2026-10-24T08:17:10Z"),
            durationSec = 2_400,
            distance = Distance(6_200.0),
            averageHeartRate = 168,
            maxHeartRate = 183,
            averagePace = Pace.fromSecondsPerKm(360),
        ),
        rpe = null,
    )

    fun freeRunComparison(): SessionComparison = SessionComparisonCalculator.compare(
        linkedPlan = null,
        activity = summary(),
        rpe = null,
    )

    private fun summary() = ActivitySummary(
        id = "activity-1",
        source = ActivitySource.FIT,
        sport = Sport.RUNNING,
        startTime = Instant.parse("2026-10-24T08:17:10Z"),
        durationSec = 1_800,
        distance = Distance(5_000.0),
        averageHeartRate = 150,
        maxHeartRate = 170,
        averagePace = Pace.fromSecondsPerKm(360),
    )

    fun activity(
        importWarnings: List<String> = emptyList(),
        distanceM: Double? = 5_000.0,
        modality: ActivityModality = ActivityModality.UNKNOWN,
        modalitySource: ModalitySource? = modalitySourceForParser(modality),
        inclinePercent: Double? = null,
        averageHeartRate: Int? = 150,
        maxHeartRate: Int? = 170,
        source: ActivitySource = ActivitySource.FIT,
        laps: List<ActivityLap> = defaultLaps(distanceM),
        samples: List<ActivitySample> = defaultSamples(),
        alternates: List<StoredAlternate> = emptyList(),
        elevationGainM: Double? = 40.0,
        userRpe: Int? = null,
        userNote: String? = null,
        userFeedbackAt: Instant? = null,
    ): StoredActivity {
        val start = Instant.parse("2026-10-24T08:17:10Z")
        val imported = ImportedActivity(
            source = source,
            sport = Sport.RUNNING,
            startTime = start,
            durationSec = 1_800,
            distanceM = distanceM,
            averageHeartRate = averageHeartRate,
            maxHeartRate = maxHeartRate,
            averagePace = distanceM?.let { Pace.fromSecondsPerKm(360) },
            averageCadenceSpm = 170,
            averagePowerW = 250,
            elevationGainM = elevationGainM,
            laps = laps,
            samples = samples,
            parserVersion = "1.0.0",
            modality = modality,
            modalitySource = modalitySource,
            inclinePercent = inclinePercent,
        )
        return StoredActivity(
            id = "activity-1",
            imported = imported,
            importedAt = Instant.parse("2026-10-30T12:00:00Z"),
            rawFilePath = null,
            sourceFileSha256 = null,
            zoneId = "America/Sao_Paulo",
            localDate = LocalDate.parse("2026-10-24"),
            alternates = alternates,
            importWarnings = importWarnings,
            userRpe = userRpe,
            userNote = userNote,
            userFeedbackAt = userFeedbackAt,
        )
    }

    fun linkPreview(sessionTitle: String = "Fácil 40 min", otherSameDayRuns: Int = 0): SessionLinkPreview =
        SessionLinkPreview(
            target = SessionLinkTarget(
                sessionDate = LocalDate.parse("2026-10-24"),
                title = sessionTitle,
                durationMin = 40,
                type = WorkoutType.EASY,
            ),
            evidence = SessionLinkEvidence(
                activityId = "activity-1",
                startTime = Instant.parse("2026-10-24T08:17:10Z"),
                durationSec = 1_800,
                hasDistance = true,
                distanceM = 5_000.0,
                averagePaceSecPerKm = 360.0,
                modality = ActivityModality.UNKNOWN,
            ),
            otherSameDayRuns = otherSameDayRuns,
        )

    fun linkReceipt(sessionTitle: String = "Fácil 40 min"): SessionLinkReceipt = SessionLinkReceipt(
        plannedSessionId = "planned-session",
        executionId = "execution-1",
        activityId = "activity-1",
        sessionDate = LocalDate.parse("2026-10-24"),
        sessionTitle = sessionTitle,
    )

    fun alternate(source: ActivitySource): StoredAlternate = StoredAlternate(
        source = source,
        sourceFileSha256 = null,
        rawFilePath = null,
        parserVersion = "1.0.0",
        importedAt = Instant.parse("2026-10-30T12:00:00Z"),
        sampleCount = 100,
    )

    fun defaultLaps(distanceM: Double?): List<ActivityLap> {
        val lapDistanceM = distanceM?.let { it / 2.0 }
        return listOf(
            ActivityLap(index = 0, durationSec = 900, distanceM = lapDistanceM, averageHeartRate = 148),
            ActivityLap(index = 1, durationSec = 900, distanceM = lapDistanceM, averageHeartRate = 152),
        )
    }

    fun defaultSamples(): List<ActivitySample> = listOf(
        ActivitySample(offsetSec = 0, speedMps = 2.7, heartRate = 140, latitude = -5.79, longitude = -35.21),
        ActivitySample(offsetSec = 900, speedMps = 2.8, heartRate = 150, latitude = -5.78, longitude = -35.20),
        ActivitySample(
            offsetSec = 1_800,
            speedMps = 2.9,
            heartRate = 160,
            latitude = -5.77,
            longitude = -35.19,
        ),
    )

    private const val LTHR = 180
}
