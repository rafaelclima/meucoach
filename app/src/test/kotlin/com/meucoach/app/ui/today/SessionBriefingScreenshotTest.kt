package com.meucoach.app.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.briefing.SessionBriefing
import com.meucoach.core.domain.briefing.SessionBriefingEngine
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.HeartRateTarget
import com.meucoach.core.domain.prescription.PaceTarget
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WorkoutBlock
import com.meucoach.core.domain.prescription.WorkoutStructure
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Pace
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SessionBriefingScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun briefingDark() {
        capture(darkTheme = true, file = "src/test/screenshots/today-briefing-dark.png")
    }

    @Test
    fun briefingLight() {
        capture(darkTheme = false, file = "src/test/screenshots/today-briefing-light.png")
    }

    @Test
    fun briefingStepsDark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/today-briefing-steps-dark.png",
            briefing = structuredBriefing(),
            scrollToSteps = true,
        )
    }

    @Test
    fun briefingStepsLight() {
        capture(
            darkTheme = false,
            file = "src/test/screenshots/today-briefing-steps-light.png",
            briefing = structuredBriefing(),
            scrollToSteps = true,
        )
    }

    @Test
    fun briefingPeakDark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/today-briefing-peak-dark.png",
            briefing = peakBriefing(),
            scrollToSteps = true,
        )
    }

    @Test
    fun briefingPeakLight() {
        capture(
            darkTheme = false,
            file = "src/test/screenshots/today-briefing-peak-light.png",
            briefing = peakBriefing(),
            scrollToSteps = true,
        )
    }

    @Test
    fun briefingPeakNarrow200Dark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/today-briefing-peak-narrow-200-dark.png",
            briefing = peakBriefing(),
            scrollToSteps = true,
            fontScale = 2f,
        )
    }

    private fun capture(
        darkTheme: Boolean,
        file: String,
        briefing: SessionBriefing = briefing(),
        scrollToSteps: Boolean = false,
        fontScale: Float = 1f,
    ) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = fontScale)) {
                McTheme(darkTheme = darkTheme) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(McTheme.colors.surface),
                    ) {
                        SessionBriefingContent(
                            state = SessionBriefingSheetState.Ready(briefing),
                            onClose = {},
                        )
                    }
                }
            }
        }
        if (scrollToSteps) {
            compose.onNodeWithTag("briefing-steps").performScrollTo()
        }

        compose.onRoot().captureRoboImage(file)
    }

    private fun structuredBriefing(): SessionBriefing {
        val today = LocalDate.of(2026, 11, 10)
        val structure = WorkoutStructure(
            warmupMin = 10,
            blocks = listOf(
                WorkoutBlock(
                    kind = com.meucoach.core.domain.prescription.BlockKind.WORK,
                    repetitions = 5,
                    workSec = 180,
                    recoverySec = 120,
                    target = "I",
                    note = "3 min fortes, 2 min leves",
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
            targets = PrescriptionTargets(
                pace = PaceTarget(Pace.of(5, 20), Pace.of(5, 40)),
                heartRate = HeartRateTarget(minBpm = 165, maxBpm = 178),
                zone = "Z3–Z4",
                primary = TargetKind.PACE,
            ),
            adjustment = PrescriptionAdjustment.KEEP,
            rationale = "Plano mantido: Intervalos, 40 min.",
            ruleIds = listOf("R-PRESC-01"),
            evidenceIds = listOf("EV-DANIELS-2014"),
            confidence = DataConfidence.MEDIUM,
            engineVersion = "daily-prescription-v2",
            inputsHash = "inputs-hash",
            structure = structure,
        )
        return SessionBriefingEngine().brief(prescription, SessionStatus.PLANNED)!!
    }

    private fun peakBriefing(): SessionBriefing {
        val today = LocalDate.of(2026, 11, 10)
        val structure = WorkoutStructure(
            warmupMin = 10,
            blocks = listOf(
                WorkoutBlock(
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
        return SessionBriefingEngine().brief(prescription, SessionStatus.PLANNED)!!
    }

    private fun briefing(): SessionBriefing {
        val today = LocalDate.of(2026, 11, 10)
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
            rationale = "Plano mantido: fácil, 45 min, em ritmo fácil e conversável.",
            ruleIds = listOf("R-PRESC-01", "R-ZONE-01"),
            evidenceIds = listOf("EV-SEILER-2010"),
            confidence = DataConfidence.MEDIUM,
            engineVersion = "daily-prescription-v2",
            inputsHash = "inputs-hash",
        )
        return SessionBriefingEngine().brief(prescription, SessionStatus.PLANNED)!!
    }
}
