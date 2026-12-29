package com.meucoach.app.ui.today

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.meucoach.app.application.ReplanChangeKind
import com.meucoach.app.application.todayState
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.app.ui.replan.ReplanChangeUi
import com.meucoach.app.ui.replan.ReplanUiState
import com.meucoach.app.ui.replan.ReplanVersionChangeUi
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.feedback.WorkoutFeedback
import com.meucoach.core.domain.feedback.WorkoutFeedbackReason
import com.meucoach.core.domain.feedback.WorkoutStars
import com.meucoach.core.domain.load.LoadSnapshot
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.QualityBlockReason
import com.meucoach.core.domain.prescription.QualityKind
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.today.TodayDecision
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DailyCheckIn
import com.meucoach.core.model.DailyMetrics
import com.meucoach.core.model.DailyMetricsSource
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Experience
import com.meucoach.core.model.Pace
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.RaceEvent
import com.meucoach.core.model.Sex
import com.meucoach.core.model.WeeklyAvailability
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalTime

/** Greeting (0), readiness (1), next workout hero (2). */
private const val WORKOUT_CARD_INDEX = 2

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun clearTips() {
        ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences(FirstRunTipStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun todayDark() {
        capture(darkTheme = true, file = "src/test/screenshots/today-dark.png")
    }

    @Test
    fun todayLight() {
        capture(darkTheme = false, file = "src/test/screenshots/today-light.png")
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun todayNarrowDark() {
        capture(darkTheme = true, file = "src/test/screenshots/today-narrow-dark.png")
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun todayNarrow200Dark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/today-narrow-200-dark.png",
            fontScale = 2f,
        )
    }

    @Test
    fun todayCheckinPendingDark() {
        capture(
            darkTheme = true,
            pendingCheckIn = true,
            file = "src/test/screenshots/today-checkin-pending-dark.png",
        )
    }

    @Test
    fun todayCheckinPendingLight() {
        capture(
            darkTheme = false,
            pendingCheckIn = true,
            file = "src/test/screenshots/today-checkin-pending-light.png",
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun todayCheckinPendingNarrow200Dark() {
        capture(
            darkTheme = true,
            pendingCheckIn = true,
            fontScale = 2f,
            file = "src/test/screenshots/today-checkin-pending-narrow-200-dark.png",
        )
    }

    @Test
    fun todayChecklistDark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/today-checklist-dark.png",
            checklistState = FirstRunChecklistState(
                isLoading = false,
                started = true,
                hasCheckedIn = true,
                hasActivities = false,
                healthConnected = false,
            ),
            scrollTo = "PRIMEIROS PASSOS",
        )
    }

    @Test
    fun todayRaceDark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/today-race-dark.png",
            raceEvent = raceEvent(),
            scrollToTag = "race-day-card",
        )
    }

    @Test
    fun todayRaceLight() {
        capture(
            darkTheme = false,
            file = "src/test/screenshots/today-race-light.png",
            raceEvent = raceEvent(),
            scrollToTag = "race-day-card",
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun todayRaceNarrowDark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/today-race-narrow-dark.png",
            raceEvent = raceEvent(),
            scrollToTag = "race-day-card",
        )
    }

    @Test
    fun todayPlanDark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/today-plan-dark.png",
            replan = revisedPlan(),
            scrollTo = "PLANO DA SEMANA",
        )
    }

    @Test
    fun todayPlanLight() {
        capture(
            darkTheme = false,
            file = "src/test/screenshots/today-plan-light.png",
            replan = revisedPlan(),
            scrollTo = "PLANO DA SEMANA",
        )
    }

    @Test
    fun todayPlanAdjustedDark() {
        val today = LocalDate.of(2026, 10, 27)
        val weekStart = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        val tuesday = weekStart.plusDays(1)
        capture(
            darkTheme = true,
            file = "src/test/screenshots/today-plan-adjusted-dark.png",
            customPlan = planWithStatuses(today),
            prescription = adjustedPrescription(today),
            weekPrescriptions = mapOf(tuesday to adjustedPrescription(tuesday)),
            recovery = RecoveryUi(dayOfWindow = 1, totalDays = 5, until = today.plusDays(4)),
            scrollTo = "PLANO DA SEMANA",
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun todayPlanAdjustedNarrow200Dark() {
        val today = LocalDate.of(2026, 10, 27)
        val weekStart = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        val tuesday = weekStart.plusDays(1)
        capture(
            darkTheme = true,
            file = "src/test/screenshots/today-plan-adjusted-narrow-200-dark.png",
            customPlan = planWithStatuses(today),
            prescription = adjustedPrescription(today),
            weekPrescriptions = mapOf(tuesday to adjustedPrescription(tuesday)),
            recovery = RecoveryUi(dayOfWindow = 1, totalDays = 5, until = today.plusDays(4)),
            scrollTo = "PLANO DA SEMANA",
            fontScale = 2f,
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun todayPlanAdjustedNarrow200Light() {
        val today = LocalDate.of(2026, 10, 27)
        val weekStart = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        val tuesday = weekStart.plusDays(1)
        capture(
            darkTheme = false,
            file = "src/test/screenshots/today-plan-adjusted-narrow-200-light.png",
            customPlan = planWithStatuses(today),
            prescription = adjustedPrescription(today),
            weekPrescriptions = mapOf(tuesday to adjustedPrescription(tuesday)),
            recovery = RecoveryUi(dayOfWindow = 1, totalDays = 5, until = today.plusDays(4)),
            scrollTo = "PLANO DA SEMANA",
            fontScale = 2f,
        )
    }

    @Test
    fun todayLowImpactOfferDark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/today-low-impact-offer-dark.png",
            lowImpactOffer = true,
            completionMessage = "Plano atualizado: nova versão do coach.",
            scrollTo = "Entendi",
        )
    }

    @Test
    fun todayLowImpactOfferLight() {
        capture(
            darkTheme = false,
            file = "src/test/screenshots/today-low-impact-offer-light.png",
            lowImpactOffer = true,
            completionMessage = "Plano atualizado: nova versão do coach.",
            scrollTo = "Entendi",
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun todayLowImpactOfferNarrow200Dark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/today-low-impact-offer-narrow-200-dark.png",
            lowImpactOffer = true,
            completionMessage = "Plano atualizado: nova versão do coach.",
            scrollTo = "Entendi",
            fontScale = 2f,
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun todayWorkoutHeaderNarrowDark() {
        val today = LocalDate.of(2026, 10, 30)
        capture(
            darkTheme = true,
            file = "src/test/screenshots/today-workout-header-narrow-dark.png",
            prescription = adjustedPrescription(today),
            scrollToIndex = WORKOUT_CARD_INDEX,
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun todayWorkoutHeaderNarrowLight() {
        val today = LocalDate.of(2026, 10, 30)
        capture(
            darkTheme = false,
            file = "src/test/screenshots/today-workout-header-narrow-light.png",
            prescription = adjustedPrescription(today),
            scrollToIndex = WORKOUT_CARD_INDEX,
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun todayWorkoutHeaderNarrow200Dark() {
        val today = LocalDate.of(2026, 10, 30)
        capture(
            darkTheme = true,
            file = "src/test/screenshots/today-workout-header-narrow-200-dark.png",
            prescription = adjustedPrescription(today),
            scrollToIndex = WORKOUT_CARD_INDEX,
            fontScale = 2f,
        )
    }

    @Test
    fun todayTreadmillHeatOffDark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/today-treadmill-heat-off-dark.png",
            weather = weatherForecast(),
            treadmillHeatOverrideAvailable = true,
            scrollTo = "Correr na esteira hoje",
        )
    }

    @Test
    fun todayTreadmillHeatOnLight() {
        capture(
            darkTheme = false,
            file = "src/test/screenshots/today-treadmill-heat-on-light.png",
            weather = weatherForecast(),
            treadmillHeatOverrideAvailable = true,
            treadmillHeatOverride = true,
            scrollTo = "Correr na esteira hoje",
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun todayTreadmillHeatOffNarrow200Dark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/today-treadmill-heat-off-narrow-200-dark.png",
            weather = weatherForecast(),
            treadmillHeatOverrideAvailable = true,
            scrollTo = "Correr na esteira hoje",
            fontScale = 2f,
        )
    }

    @Test
    fun todayNextWeekDark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/today-next-week-dark.png",
            nextWeekPlan = nextWeekPlan(LocalDate.of(2026, 10, 30)),
            scrollTo = "Prévia pronta",
        )
    }

    @Test
    fun todayDoneRatingDark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/today-done-rating-dark.png",
            customPlan = planWithDoneToday(LocalDate.of(2026, 10, 30)),
            prescription = adjustedPrescription(LocalDate.of(2026, 10, 30)),
            doneRating = true,
            scrollToTag = "today-done-rating",
        )
    }

    @Test
    fun todayDoneRatingLight() {
        capture(
            darkTheme = false,
            file = "src/test/screenshots/today-done-rating-light.png",
            customPlan = planWithDoneToday(LocalDate.of(2026, 10, 30)),
            prescription = adjustedPrescription(LocalDate.of(2026, 10, 30)),
            doneRating = true,
            scrollToTag = "today-done-rating",
        )
    }

    @Test
    fun todayPlanWeekRatingDark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/today-plan-week-rating-dark.png",
            customPlan = planWithStatuses(LocalDate.of(2026, 10, 30)),
            weekGrades = weekRatingGrades(),
            expandPlanWeek = true,
            scrollTo = "PLANO DA SEMANA",
        )
    }

    @Test
    fun todayPlanWeekRatingLight() {
        capture(
            darkTheme = false,
            file = "src/test/screenshots/today-plan-week-rating-light.png",
            customPlan = planWithStatuses(LocalDate.of(2026, 10, 30)),
            weekGrades = weekRatingGrades(),
            expandPlanWeek = true,
            scrollTo = "PLANO DA SEMANA",
        )
    }

    @Test
    fun todayWeatherDark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/today-weather-dark.png",
            weather = weatherForecast(),
            scrollToTag = "today-weather-line",
        )
    }

    @Test
    fun todayWeatherLight() {
        capture(
            darkTheme = false,
            file = "src/test/screenshots/today-weather-light.png",
            weather = weatherForecast(),
            scrollToTag = "today-weather-line",
        )
    }

    @Test
    fun todayWeatherStaleDark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/today-weather-stale-dark.png",
            weather = weatherForecast(stale = true),
            scrollToTag = "today-weather-line",
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    fun todayWeatherNarrow200Dark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/today-weather-narrow-200-dark.png",
            weather = weatherForecast(stale = true),
            fontScale = 2f,
            scrollToTag = "today-weather-line",
        )
    }

    private fun capture(
        darkTheme: Boolean,
        file: String,
        checklistState: FirstRunChecklistState = FirstRunChecklistState(
            isLoading = false,
            dismissed = true,
        ),
        replan: ReplanUiState = ReplanUiState(),
        scrollTo: String? = null,
        raceEvent: RaceEvent? = null,
        nextWeekPlan: WeeklyPlan? = null,
        customPlan: WeeklyPlan? = null,
        weekPrescriptions: Map<LocalDate, DailyPrescription> = emptyMap(),
        prescription: DailyPrescription? = null,
        scrollToIndex: Int? = null,
        fontScale: Float = 1f,
        weather: TodayWeatherUi? = null,
        treadmillHeatOverrideAvailable: Boolean = false,
        treadmillHeatOverride: Boolean = false,
        lowImpactOffer: Boolean = false,
        completionMessage: String? = null,
        recovery: RecoveryUi? = null,
        pendingCheckIn: Boolean = false,
        doneRating: Boolean = false,
        scrollToTag: String? = null,
        weekGrades: Map<LocalDate, WorkoutFeedback> = emptyMap(),
        expandPlanWeek: Boolean = false,
    ) {
        val today = LocalDate.of(2026, 10, 30)
        val baseState = todayState(
            checkIn = if (pendingCheckIn) null else checkIn(today),
            metrics = metrics(today),
            profile = profile(today),
            today = today,
            // Fixed time so the greeting does not change the golden during the day.
            now = LocalTime.of(8, 0),
            plan = customPlan ?: plan(today),
            prescription = prescription,
            load = loadSnapshot(),
            kmByDay = mapOf(today.minusDays(2) to 5.11, today to 6.2),
            weeklyLoadKm = 11.31,
        )
        val raced = raceEvent?.let { event ->
            baseState.copy(
                workout = baseState.workout.copy(
                    decision = TodayDecision.Competition(event),
                    prescription = null,
                    briefing = null,
                    raceProjection = com.meucoach.core.domain.race.RaceTargetProjector.project(
                        event.distance,
                        event.targetTimeSec,
                    ),
                    racePrediction = com.meucoach.core.domain.race.RaceTimePredictor.predict(
                        vdot = 29.6477,
                        confidence = com.meucoach.core.model.DataConfidence.HIGH,
                        calibratedAt = today,
                        reference = com.meucoach.core.domain.race.RaceReference(
                            distanceM = 5_000.0,
                            durationSec = 1_859,
                        ),
                        distance = event.distance,
                        today = today,
                    ),
                ),
                plan = baseState.plan.copy(
                    eventDates = setOf(event.targetDate),
                ),
            )
        } ?: baseState
        val state = raced.copy(
            plan = raced.plan.copy(
                nextWeekPlan = nextWeekPlan,
                weekPrescriptions = weekPrescriptions,
                weekGrades = weekGrades,
                recovery = recovery,
            ),
            weather = weather,
            header = raced.header.copy(
                cityLabel = if (weather != null) "Natal" else raced.header.cityLabel,
            ),
            workout = raced.workout.copy(
                treadmillHeatOverrideAvailable = treadmillHeatOverrideAvailable,
                treadmillHeatOverride = treadmillHeatOverride,
                lowImpactOfferDate = if (lowImpactOffer) today else null,
            ),
            completionMessage = completionMessage,
        )
        val ratedState = if (!doneRating) {
            state
        } else {
            state.copy(
                workout = state.workout.copy(
                    todayExecution = TodayExecutionUi(
                        duration = "30:00",
                        distance = "5,10",
                        pace = "5:53",
                        rpe = 5,
                        activityId = "activity-1",
                        withoutRunData = false,
                    ),
                ),
                workoutFeedback = WorkoutFeedback(
                    stars = WorkoutStars(4),
                    notGradedReason = null,
                    dimensions = emptyList(),
                    reasons = listOf(WorkoutFeedbackReason.VOLUME_WITHIN_PLAN),
                    confidence = DataConfidence.HIGH,
                ),
            )
        }
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = fontScale),
            ) {
                McTheme(darkTheme = darkTheme) {
                    TodayScreen(
                        onMissingProfile = {},
                        state = ratedState,
                        checklistState = checklistState,
                        replan = replan,
                    )
                }
            }
        }
        if (scrollToIndex != null) {
            compose.onNodeWithTag("today-list").performScrollToIndex(scrollToIndex)
        } else if (scrollToTag != null) {
            compose.onNodeWithTag("today-list").performScrollToNode(hasTestTag(scrollToTag))
        } else if (scrollTo != null) {
            compose.onNodeWithTag("today-list").performScrollToNode(hasText(scrollTo))
        }
        if (expandPlanWeek) {
            compose.onNodeWithTag("today-list").performScrollToNode(hasTestTag("plan-week-toggle"))
            compose.onNodeWithTag("plan-week-toggle").performClick()
            // O DONE avaliado é a terça do plano de status (título único da semana).
            compose.onNodeWithTag("today-list").performScrollToNode(hasText("Intervalado"))
        }

        compose.onRoot().captureRoboImage(file)
    }

    private fun weatherForecast(stale: Boolean = false) = TodayWeatherUi.Forecast(
        targetHourLabel = "18h",
        temperatureC = 31,
        apparentTemperatureC = 35,
        collectedAtLabel = if (stale) "09:10" else "15:20",
        stale = stale,
        hours = listOf(
            WeatherHourUi(
                hourLabel = "16h",
                temperatureC = 30,
                apparentTemperatureC = 34,
                humidityPct = 70,
                precipitationPct = 10,
                isTarget = false,
            ),
            WeatherHourUi(
                hourLabel = "18h",
                temperatureC = 31,
                apparentTemperatureC = 35,
                humidityPct = 75,
                precipitationPct = 5,
                isTarget = true,
            ),
            WeatherHourUi(
                hourLabel = "20h",
                temperatureC = 28,
                apparentTemperatureC = 30,
                humidityPct = 80,
                precipitationPct = null,
                isTarget = false,
            ),
        ),
    )

    private fun raceEvent() = RaceEvent(
        id = "race-1",
        distance = RaceDistance.TEN_K,
        targetDate = LocalDate.of(2026, 10, 30),
        targetTimeSec = 3_000,
        createdAt = java.time.Instant.parse("2026-10-01T12:00:00Z"),
        updatedAt = java.time.Instant.parse("2026-10-01T12:00:00Z"),
    )

    private fun revisedPlan() = ReplanUiState(
        planVersion = 2,
        lastChange = ReplanVersionChangeUi(
            fromVersion = 1,
            toVersion = 2,
            reason = "Revisão pedida por você.",
            changes = listOf(
                ReplanChangeUi(
                    date = LocalDate.of(2026, 10, 31),
                    kind = ReplanChangeKind.MODIFIED,
                    kindLabel = "Muda",
                    previousLabel = "Tempo · 30 min",
                    nextLabel = "Fácil e conversável · 30 min",
                ),
            ),
        ),
    )

    private fun loadSnapshot() = LoadSnapshot(
        daily = emptyList(),
        ctlSeries = emptyList(),
        atlSeries = emptyList(),
        ctl = 24.0,
        atl = 31.0,
        tsb = -7.0,
        acuteAverage7d = 31.0,
        chronicAverage28d = 24.0,
        acwr = 1.29,
        monotony = 1.4,
        missingDays = 2,
        coverage = coverage(),
    )

    private fun coverage() = com.meucoach.core.domain.load.LoadCoverage(
        daysInWindow = 28,
        daysWithLoad = 12,
        daysWithoutActivity = 16,
        daysWithoutData = 0,
        lastActivityAt = java.time.Instant.parse("2026-10-29T10:00:00Z"),
        sourceFresh = true,
    )

    private fun plan(today: LocalDate): WeeklyPlan {
        val monday = today.minusDays(4)
        return WeeklyPlan(
            weekStart = monday,
            sessions = listOf(
                PlannedSession(
                    date = monday,
                    type = WorkoutType.EASY,
                    title = "Fácil e conversável",
                    durationMin = 40,
                    rationale = "Base.",
                    ruleIds = listOf("R-ZONE-01"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                ),
                PlannedSession(
                    date = monday.plusDays(2),
                    type = WorkoutType.QUALITY,
                    title = "Qualidade",
                    durationMin = 35,
                    rationale = "Qualidade.",
                    ruleIds = listOf("R-PLAN-02"),
                    evidenceIds = listOf("EV-DANIELS-2014"),
                ),
                PlannedSession(
                    date = today,
                    type = WorkoutType.EASY,
                    title = "Fácil e conversável",
                    durationMin = 45,
                    rationale = "Base.",
                    ruleIds = listOf("R-ZONE-01", "R-PLAN-06"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                ),
                PlannedSession(
                    date = monday.plusDays(5),
                    type = WorkoutType.LONG,
                    title = "Longão",
                    durationMin = 60,
                    rationale = "Longo.",
                    ruleIds = listOf("R-PLAN-03"),
                    evidenceIds = listOf("EV-PFITZINGER-2008"),
                ),
            ),
            weeklyMinutes = 180,
            longRunMinutes = 60,
            qualityCount = 1,
            rationale = "Sem progressão até existir histórico de conclusão.",
            confidence = DataConfidence.MEDIUM,
            ruleIds = listOf("R-PLAN-03"),
            evidenceIds = listOf("EV-PFITZINGER-2008"),
        )
    }

    /** Same week as [plan] with today's session already done via a linked run. */
    private fun planWithDoneToday(today: LocalDate): WeeklyPlan {
        val base = plan(today)
        return base.copy(
            sessions = base.sessions.map { session ->
                if (session.date == today) {
                    session.copy(
                        status = SessionStatus.DONE,
                        completionEvidence = com.meucoach.core.model.CompletionEvidence.ACTIVITY,
                        activityId = "activity-1",
                    )
                } else {
                    session
                }
            },
        )
    }

    /** Grade da terça DONE do [planWithStatuses] (2026-10-27); a quinta DONE fica sem nota. */
    private fun weekRatingGrades() = mapOf(
        LocalDate.of(2026, 10, 27) to WorkoutFeedback(
            stars = WorkoutStars(4),
            notGradedReason = null,
            dimensions = emptyList(),
            reasons = listOf(WorkoutFeedbackReason.VOLUME_WITHIN_PLAN),
            confidence = DataConfidence.HIGH,
        ),
    )

    private fun planWithStatuses(today: LocalDate): WeeklyPlan {
        val monday = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        return WeeklyPlan(
            weekStart = monday,
            sessions = listOf(
                PlannedSession(
                    date = monday.plusDays(1),
                    type = WorkoutType.QUALITY,
                    title = "Intervalado",
                    durationMin = 40,
                    rationale = "Estímulo.",
                    ruleIds = listOf("R-PER-04"),
                    evidenceIds = listOf("EV-DANIELS-2014"),
                    status = SessionStatus.DONE,
                    qualityKind = QualityKind.INTERVALS,
                    completionEvidence = com.meucoach.core.model.CompletionEvidence.ACTIVITY,
                    activityId = "activity-1",
                ),
                PlannedSession(
                    date = monday.plusDays(3),
                    type = WorkoutType.EASY,
                    title = "Rodagem com progressão e cadência controlada no final do treino",
                    durationMin = 40,
                    rationale = "Base.",
                    ruleIds = listOf("R-ZONE-01"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                    status = SessionStatus.DONE,
                    completionEvidence = com.meucoach.core.model.CompletionEvidence.ACTIVITY,
                    activityId = "activity-2",
                ),
                PlannedSession(
                    date = monday.plusDays(6),
                    type = WorkoutType.LONG,
                    title = "Corrida mais longa",
                    durationMin = 40,
                    rationale = "Longo.",
                    ruleIds = listOf("R-PLAN-03"),
                    evidenceIds = listOf("EV-PFITZINGER-2008"),
                ),
            ),
            weeklyMinutes = 120,
            longRunMinutes = 40,
            qualityCount = 1,
            rationale = "Sem progressão até existir histórico.",
            confidence = DataConfidence.MEDIUM,
            ruleIds = listOf("R-PLAN-03"),
            evidenceIds = listOf("EV-PFITZINGER-2008"),
        )
    }

    private fun adjustedPrescription(date: LocalDate) = DailyPrescription(
        date = date,
        plannedSessionId = "week-$date",
        plannedType = WorkoutType.QUALITY,
        plannedTitle = "Intervalado",
        plannedDurationMin = 40,
        prescribedType = WorkoutType.EASY,
        title = "Hoje é fácil",
        prescribedDurationMin = 28,
        targets = PrescriptionTargets(zone = "Z2", rpe = 4, primary = TargetKind.RPE),
        adjustment = PrescriptionAdjustment.DOWNGRADE,
        rationale = "Planejado: Intervalado (40 min). Hoje: fácil, 28 min.",
        ruleIds = listOf("R-PER-04", "R-READY-03"),
        evidenceIds = listOf("EV-DANIELS-2014"),
        confidence = DataConfidence.MEDIUM,
        engineVersion = "daily-prescription-v6",
        inputsHash = "inputs-hash",
        qualityBlockReason = QualityBlockReason.LOW_READINESS,
        decisionDetail = "prontidão moderada (score 66)",
        unlockHint = "Recupere até a prontidão ficar verde e confirme no check-in.",
    )

    private fun nextWeekPlan(today: LocalDate): WeeklyPlan {
        val monday = today.plusDays(3)
        return WeeklyPlan(
            weekStart = monday,
            sessions = listOf(
                PlannedSession(
                    date = monday,
                    type = WorkoutType.QUALITY,
                    title = "Ritmo forte",
                    durationMin = 40,
                    rationale = "Estímulo.",
                    ruleIds = listOf("R-PER-04"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                ),
                PlannedSession(
                    date = monday.plusDays(2),
                    type = WorkoutType.EASY,
                    title = "Fácil e conversável",
                    durationMin = 40,
                    rationale = "Base.",
                    ruleIds = listOf("R-ZONE-01"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                ),
                PlannedSession(
                    date = monday.plusDays(6),
                    type = WorkoutType.LONG,
                    title = "Longão",
                    durationMin = 70,
                    rationale = "Longo.",
                    ruleIds = listOf("R-PLAN-03"),
                    evidenceIds = listOf("EV-PFITZINGER-2008"),
                ),
            ),
            weeklyMinutes = 150,
            longRunMinutes = 70,
            qualityCount = 1,
            rationale = "Prévia da próxima semana.",
            confidence = DataConfidence.MEDIUM,
            ruleIds = listOf("R-PER-04"),
            evidenceIds = listOf("EV-SEILER-2010"),
            createdOn = today.plusDays(2),
        )
    }

    private fun checkIn(today: LocalDate) = DailyCheckIn(
        date = today,
        sleepQuality = 4,
        fatigue = 2,
        soreness = 1,
        stress = 2,
    )

    /** Enough nights to show sleep, HRV and resting heart rate in the readiness card. */
    private fun metrics(today: LocalDate) = (0..30).map { daysAgo ->
        DailyMetrics(
            date = today.minusDays(daysAgo.toLong()),
            sleepDurationMin = if (daysAgo == 0) 553 else 450,
            restingHeartRate = 52.0,
            hrvRmssdMs = 60.0,
            source = DailyMetricsSource.HEALTH_CONNECT,
        )
    }

    private fun profile(today: LocalDate) = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        restingHeartRate = 58,
        maxHeartRateObserved = 187,
        lactateThresholdHeartRate = 180,
        thresholdPace = Pace.fromSecondsPerKm(360),
        experience = Experience.INTERMEDIATE,
        timezone = "America/Sao_Paulo",
        weeklyAvailability = WeeklyAvailability(mapOf(today.dayOfWeek to 45)),
    )
}
