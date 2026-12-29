package com.meucoach.app.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.printToString
import androidx.compose.ui.unit.Density
import com.meucoach.app.application.todayState
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.briefing.SessionBriefing
import com.meucoach.core.domain.briefing.SessionBriefingEngine
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.HeartRateTarget
import com.meucoach.core.domain.prescription.PaceTarget
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.SessionClosureReason
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DailyCheckIn
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Experience
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sex
import com.meucoach.core.model.WeeklyAvailability
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayBriefingTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 11, 10)

    @Test
    fun `briefing copies the persisted prescription and opens from the planned workout card`() {
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            plan = plan(status = SessionStatus.PLANNED),
            prescription = prescription(),
            load = null,
            today = today,
        )

        val prescription = state.workout.prescription!!
        val briefing = state.workout.briefing!!
        assertThat(briefing.date).isEqualTo(prescription.date)
        assertThat(briefing.title).isEqualTo(prescription.title)
        assertThat(briefing.durationMin).isEqualTo(prescription.prescribedDurationMin)
        assertThat(briefing.targets).isEqualTo(prescription.targets)
        assertThat(briefing.rationale).isEqualTo(prescription.rationale)
        assertThat(briefing.confidence).isEqualTo(prescription.confidence)

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        compose.onNodeWithTag("today-list").performScrollToNode(hasText("Como executar"))
        compose.onNodeWithTag("today-briefing-cta").performClick()

        compose.onNodeWithTag("briefing-sheet").assertIsDisplayed()
        compose.onNodeWithTag("briefing-title").assertTextEquals(prescription.title)
        compose.onNodeWithTag("briefing-focus").assertExists()
        compose.onNodeWithTag("briefing-target").assertExists()
        compose.onNodeWithTag("briefing-why").assertExists()
        compose.onNodeWithTag("briefing-how").assertExists()
        compose.onNodeWithTag("briefing-if-hard").assertExists()

        val tree = compose.onNodeWithTag("briefing-content").printToString()
        val focus = tree.indexOf("briefing-focus")
        val target = tree.indexOf("briefing-target")
        val why = tree.indexOf("briefing-why")
        val how = tree.indexOf("briefing-how")
        val hard = tree.indexOf("briefing-if-hard")
        assertThat(focus).isGreaterThanOrEqualTo(0)
        assertThat(focus).isLessThan(target)
        assertThat(target).isLessThan(why)
        assertThat(why).isLessThan(how)
        assertThat(how).isLessThan(hard)

        compose.onNodeWithTag("briefing-if-hard").performScrollTo().assertIsDisplayed()

        compose.onNodeWithText("R-", substring = true).assertDoesNotExist()
        compose.onNodeWithText("EV-", substring = true).assertDoesNotExist()

        compose.onNodeWithTag("briefing-close").performScrollTo().performClick()
        compose.onNodeWithTag("briefing-sheet").assertDoesNotExist()
    }

    @Test
    fun `hydration and nutrition sections show the approved copy without numbers`() {
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            plan = plan(status = SessionStatus.PLANNED),
            prescription = prescription(),
            today = today,
        )

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        compose.onNodeWithTag("today-list").performScrollToNode(hasText("Como executar"))
        compose.onNodeWithTag("today-briefing-cta").performClick()

        compose.onNodeWithTag("briefing-hydration").assertExists()
        compose.onNodeWithTag("briefing-nutrition").assertExists()

        val tree = compose.onNodeWithTag("briefing-content").printToString()
        val hard = tree.indexOf("briefing-if-hard")
        val hydration = tree.indexOf("briefing-hydration")
        val nutrition = tree.indexOf("briefing-nutrition")
        val close = tree.indexOf("briefing-close")
        assertThat(hard).isGreaterThanOrEqualTo(0)
        assertThat(hard).isLessThan(hydration)
        assertThat(hydration).isLessThan(nutrition)
        assertThat(nutrition).isLessThan(close)

        compose.onNodeWithText("Comece o treino já hidratado. Nos minutos antes, beba água com calma.")
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithTag("briefing-hydration-note")
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText(BriefingFuelContent.NUTRITION_REFERRAL)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `a done session has no briefing and keeps the persisted execution`() {
        val execution = TodayExecutionUi(
            duration = "45 min",
            distance = null,
            pace = null,
            rpe = 5,
            activityId = null,
            withoutRunData = true,
        )
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            plan = plan(status = SessionStatus.DONE, evidence = CompletionEvidence.MANUAL),
            today = today,
            todayExecution = execution,
        )

        assertThat(state.workout.briefing).isNull()

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        compose.onNodeWithTag("today-briefing-cta").assertDoesNotExist()
        compose.onNodeWithTag("today-list").performScrollToNode(hasTestTag("today-execution-summary"))
        compose.onNodeWithTag("today-execution-summary").assertIsDisplayed()
        compose.onNodeWithTag("today-done-badge").assertIsDisplayed()
    }

    @Test
    fun `a closed session has no briefing`() {
        val state = todayState(
            checkIn = checkIn(),
            profile = profile(),
            plan = plan(status = SessionStatus.CLOSED, closure = SessionClosureReason.USER_SKIPPED),
            today = today,
        )

        assertThat(state.workout.briefing).isNull()

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        compose.onNodeWithTag("today-briefing-cta").assertDoesNotExist()
        compose.onNodeWithTag("today-list").performScrollToNode(hasTestTag("today-closed-badge"))
        compose.onNodeWithTag("today-closed-badge").assertIsDisplayed()
    }

    @Test
    fun `hides the CTA when there is no prescription`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        workout = demoTodayUiState(today).workout.copy(briefing = null),
                    ),
                )
            }
        }

        compose.onNodeWithTag("today-briefing-cta").assertDoesNotExist()
    }

    @Test
    fun `without calibration shows only the existing RPE target`() {
        val state = todayState(
            checkIn = null,
            profile = profile(calibrated = false),
            prescription = prescription(rpeOnly = true),
            today = today,
        )

        assertThat(state.workout.briefing).isNotNull
        val briefing = state.workout.briefing!!
        assertThat(briefing.targets.rpe).isEqualTo(4)
        assertThat(briefing.targets.pace).isNull()
        assertThat(briefing.targets.heartRate).isNull()

        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(onMissingProfile = {}, state = state)
            }
        }

        compose.onNodeWithTag("today-list").performScrollToNode(hasText("Como executar"))
        compose.onNodeWithTag("today-briefing-cta").performClick()

        compose.onNodeWithTag("briefing-target-rpe").assertIsDisplayed()
        compose.onNodeWithText("4/10").assertIsDisplayed()
        compose.onNodeWithTag("briefing-target-pace").assertDoesNotExist()
        compose.onNodeWithTag("briefing-target-heart-rate").assertDoesNotExist()
        compose
            .onNodeWithText("Use o esforço percebido 4/10 como guia.", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `sheet shows a loading state`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                SessionBriefingContent(
                    state = SessionBriefingSheetState.Loading,
                    onClose = {},
                )
            }
        }

        compose.onNodeWithTag("briefing-loading").assertIsDisplayed()
        compose.onNodeWithText("Preparando o briefing…").assertIsDisplayed()
    }

    @Test
    fun `sheet shows an empty state without a prescription`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                SessionBriefingContent(
                    state = SessionBriefingSheetState.Empty,
                    onClose = {},
                )
            }
        }

        compose.onNodeWithTag("briefing-empty").assertIsDisplayed()
        compose.onNodeWithText("Ainda não há prescrição para hoje").assertIsDisplayed()
    }

    @Test
    fun `sheet shows an error state with a recoverable message`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                SessionBriefingContent(
                    state = SessionBriefingSheetState.Failed("A prescrição de hoje não pôde ser lida."),
                    onClose = {},
                )
            }
        }

        compose.onNodeWithTag("briefing-error").assertIsDisplayed()
        compose.onNodeWithText("A prescrição de hoje não pôde ser lida.").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun `content remains reachable at a 200 percent font scale on a narrow screen`() {
        val briefing = briefing()
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = density.density, fontScale = 2f),
            ) {
                McTheme(darkTheme = true) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(McTheme.colors.background),
                    ) {
                        SessionBriefingContent(
                            state = SessionBriefingSheetState.Ready(briefing),
                            onClose = {},
                        )
                    }
                }
            }
        }

        compose.onNodeWithTag("briefing-how").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("briefing-if-hard").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("briefing-nutrition").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("briefing-close").performScrollTo().assertIsDisplayed()
    }

    private fun checkIn() = DailyCheckIn(
        date = today,
        sleepQuality = 4,
        fatigue = 2,
        soreness = 1,
        stress = 2,
    )

    private fun plan(
        status: SessionStatus,
        evidence: CompletionEvidence? = null,
        closure: SessionClosureReason? = null,
    ) = WeeklyPlan(
        weekStart = today.minusDays(today.dayOfWeek.value - 1L),
        sessions = listOf(
            PlannedSession(
                date = today,
                type = WorkoutType.EASY,
                title = "Fácil e conversável",
                durationMin = 45,
                rationale = "Base aeróbica em ritmo fácil.",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
                status = status,
                completionEvidence = evidence,
                closureReason = closure,
                closedAt = if (status == SessionStatus.CLOSED) Instant.parse("2026-11-10T10:00:00Z") else null,
            ),
        ),
        weeklyMinutes = 45,
        longRunMinutes = null,
        qualityCount = 0,
        rationale = "Semana conservadora.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-03"),
        evidenceIds = listOf("EV-SEILER-2010"),
        createdOn = today,
    )

    private fun profile(calibrated: Boolean = true) = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        restingHeartRate = 58,
        maxHeartRateObserved = 187,
        lactateThresholdHeartRate = if (calibrated) 180 else null,
        thresholdPace = if (calibrated) Pace.fromSecondsPerKm(360) else null,
        experience = Experience.INTERMEDIATE,
        timezone = "America/Sao_Paulo",
        weeklyAvailability = WeeklyAvailability(mapOf(DayOfWeek.TUESDAY to 45)),
    )

    private fun prescription(rpeOnly: Boolean = false) = DailyPrescription(
        date = today,
        plannedSessionId = "plan-$today",
        plannedType = WorkoutType.EASY,
        plannedTitle = "Fácil e conversável",
        plannedDurationMin = 45,
        prescribedType = WorkoutType.EASY,
        title = "Fácil e conversável",
        prescribedDurationMin = 45,
        targets = if (rpeOnly) {
            PrescriptionTargets(rpe = 4, primary = TargetKind.RPE)
        } else {
            PrescriptionTargets(
                pace = PaceTarget(Pace.of(7, 30), Pace.of(8, 24)),
                heartRate = HeartRateTarget(minBpm = 146, maxBpm = 161),
                zone = "Z2",
                distanceKm = 6.0,
                primary = TargetKind.HEART_RATE,
            )
        },
        adjustment = PrescriptionAdjustment.KEEP,
        rationale = "Plano mantido: fácil, 45 min, em ritmo fácil e conversável.",
        ruleIds = listOf("R-PRESC-01", "R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
        confidence = DataConfidence.MEDIUM,
        engineVersion = "daily-prescription-v2",
        inputsHash = "inputs-hash",
    )

    private fun briefing(): SessionBriefing = SessionBriefingEngine().brief(prescription(), SessionStatus.PLANNED)!!

    @Test
    fun `structured quality shows the step by step without extra time`() {
        val structure = com.meucoach.core.domain.prescription.WorkoutStructure(
            warmupMin = 10,
            blocks = listOf(
                com.meucoach.core.domain.prescription.WorkoutBlock(
                    kind = com.meucoach.core.domain.prescription.BlockKind.WORK,
                    repetitions = 5,
                    workSec = 180,
                    recoverySec = 120,
                    target = "I",
                ),
            ),
            cooldownMin = 5,
            totalMin = 40,
        )
        val prescription = DailyPrescription(
            date = today,
            plannedSessionId = "plan-$today",
            plannedType = WorkoutType.QUALITY,
            plannedTitle = "Intervalos",
            plannedDurationMin = 40,
            prescribedType = WorkoutType.QUALITY,
            title = "Intervalos",
            prescribedDurationMin = 40,
            targets = PrescriptionTargets(primary = TargetKind.RPE),
            adjustment = PrescriptionAdjustment.KEEP,
            rationale = "Plano mantido: Intervalos, 40 min.",
            ruleIds = listOf("R-PRESC-01"),
            evidenceIds = listOf("EV-DANIELS-2014"),
            confidence = DataConfidence.MEDIUM,
            engineVersion = "daily-prescription-v2",
            inputsHash = "inputs-hash",
            structure = structure,
        )
        val briefing = SessionBriefingEngine().brief(prescription, SessionStatus.PLANNED)!!

        assertThat(briefing.steps).isNotEmpty
        assertThat(briefing.structure?.totalMin).isEqualTo(40)

        compose.setContent {
            McTheme(darkTheme = true) {
                SessionBriefingContent(
                    state = SessionBriefingSheetState.Ready(briefing),
                    onClose = {},
                )
            }
        }

        compose.onNodeWithTag("briefing-steps").assertIsDisplayed()
        compose.onNodeWithTag("briefing-step-0").assertIsDisplayed()
        compose.onNodeWithTag("briefing-step-1").assertIsDisplayed()
        compose.onNodeWithTag("briefing-steps-summary").assertTextEquals("40 min no total · 3 etapas")
        compose.onNodeWithText("Aqueça 10 min", substring = true, useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Repetir 5 vezes", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithContentDescription(
            "Etapa 2 de 3: Repetir 5 vezes.",
            substring = true,
        ).assertExists()
        compose.onNodeWithText("sem tempo extra", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `peak briefing summary names the total distance`() {
        val structure = com.meucoach.core.domain.prescription.WorkoutStructure(
            warmupMin = 10,
            blocks = listOf(
                com.meucoach.core.domain.prescription.WorkoutBlock(
                    kind = com.meucoach.core.domain.prescription.BlockKind.RACE_PACE,
                    repetitions = 5,
                    workDistanceM = 1_000,
                    workEstSec = 330,
                    recoverySec = 120,
                    target = "GOAL_5K",
                ),
            ),
            cooldownMin = 5,
            totalMin = 53,
        )
        val prescription = DailyPrescription(
            date = today,
            plannedSessionId = "plan-$today",
            plannedType = WorkoutType.QUALITY,
            plannedTitle = "Pace de prova 5K",
            plannedDurationMin = 53,
            prescribedType = WorkoutType.QUALITY,
            title = "Pace de prova 5K",
            prescribedDurationMin = 53,
            targets = PrescriptionTargets(
                pace = PaceTarget(Pace.fromSecondsPerKm(330), Pace.fromSecondsPerKm(330)),
                primary = TargetKind.PACE,
                blockPaces = listOf(PaceTarget(Pace.fromSecondsPerKm(330), Pace.fromSecondsPerKm(330))),
                warmupPace = PaceTarget(Pace.fromSecondsPerKm(450), Pace.fromSecondsPerKm(504)),
                cooldownPace = PaceTarget(Pace.fromSecondsPerKm(450), Pace.fromSecondsPerKm(504)),
            ),
            adjustment = PrescriptionAdjustment.KEEP,
            rationale = "Plano mantido: Pace de prova 5K.",
            ruleIds = listOf("R-PER-04"),
            evidenceIds = listOf("EV-DANIELS-2014"),
            confidence = DataConfidence.MEDIUM,
            engineVersion = "daily-prescription-v15",
            inputsHash = "inputs-hash",
            structure = structure,
        )
        val briefing = SessionBriefingEngine().brief(prescription, SessionStatus.PLANNED)!!

        compose.setContent {
            McTheme(darkTheme = true) {
                SessionBriefingContent(
                    state = SessionBriefingSheetState.Ready(briefing),
                    onClose = {},
                )
            }
        }

        compose.onNodeWithTag("briefing-steps-summary")
            .assertTextEquals("53 min no total · 3 etapas · 5 km")
        compose.onNodeWithText("1 km · ritmo 5:30/km", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `easy day without structure hides the step by step`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                SessionBriefingContent(
                    state = SessionBriefingSheetState.Ready(briefing()),
                    onClose = {},
                )
            }
        }

        compose.onNodeWithTag("briefing-steps").assertDoesNotExist()
    }

    @Test
    fun `easy targets lead with heart rate and name it principal`() {
        val prescription = DailyPrescription(
            date = today,
            plannedSessionId = "plan-$today",
            plannedType = WorkoutType.EASY,
            plannedTitle = "Fácil e conversável",
            plannedDurationMin = 45,
            prescribedType = WorkoutType.EASY,
            title = "Fácil e conversável",
            prescribedDurationMin = 45,
            targets = PrescriptionTargets(
                pace = PaceTarget(Pace.of(7, 30), Pace.of(8, 24)),
                heartRate = HeartRateTarget(minBpm = 146, maxBpm = 161),
                zone = "Z2",
                distanceKm = 6.0,
                primary = TargetKind.HEART_RATE,
            ),
            adjustment = PrescriptionAdjustment.KEEP,
            rationale = "Plano mantido.",
            ruleIds = listOf("R-PRESC-01", "R-ZONE-01"),
            evidenceIds = listOf("EV-SEILER-2010"),
            confidence = DataConfidence.MEDIUM,
            engineVersion = "daily-prescription-v5",
            inputsHash = "inputs-hash",
        )
        val briefing = SessionBriefingEngine().brief(prescription, SessionStatus.PLANNED)!!

        compose.setContent {
            McTheme(darkTheme = true) {
                SessionBriefingContent(
                    state = SessionBriefingSheetState.Ready(briefing),
                    onClose = {},
                )
            }
        }

        compose.onNodeWithTag("briefing-target-primary-note")
            .assertTextEquals("Principal: FC e esforço; o ritmo é referência.")
        val tree = compose.onNodeWithTag("briefing-content").printToString()
        assertThat(tree.indexOf("briefing-target-heart-rate"))
            .isLessThan(tree.indexOf("briefing-target-pace"))
    }

    @Test
    fun `quality targets lead with pace and name it principal`() {
        val prescription = DailyPrescription(
            date = today,
            plannedSessionId = "plan-$today",
            plannedType = WorkoutType.QUALITY,
            plannedTitle = "Ritmo forte",
            plannedDurationMin = 40,
            prescribedType = WorkoutType.QUALITY,
            title = "Ritmo forte",
            prescribedDurationMin = 40,
            targets = PrescriptionTargets(
                pace = PaceTarget(Pace.of(5, 20), Pace.of(5, 40)),
                heartRate = HeartRateTarget(minBpm = 165, maxBpm = 178),
                zone = "Z3–Z4",
                primary = TargetKind.PACE,
            ),
            adjustment = PrescriptionAdjustment.KEEP,
            rationale = "Plano mantido.",
            ruleIds = listOf("R-PRESC-01", "R-ZONE-01"),
            evidenceIds = listOf("EV-SEILER-2010", "EV-DANIELS-2014"),
            confidence = DataConfidence.MEDIUM,
            engineVersion = "daily-prescription-v5",
            inputsHash = "inputs-hash",
        )
        val briefing = SessionBriefingEngine().brief(prescription, SessionStatus.PLANNED)!!

        compose.setContent {
            McTheme(darkTheme = true) {
                SessionBriefingContent(
                    state = SessionBriefingSheetState.Ready(briefing),
                    onClose = {},
                )
            }
        }

        compose.onNodeWithTag("briefing-target-primary-note")
            .assertTextEquals("Principal: ritmo do bloco; a FC confirma.")
        val tree = compose.onNodeWithTag("briefing-content").printToString()
        assertThat(tree.indexOf("briefing-target-pace"))
            .isLessThan(tree.indexOf("briefing-target-heart-rate"))
    }
}
