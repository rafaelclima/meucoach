package com.meucoach.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.BlockKind
import com.meucoach.core.domain.prescription.WorkoutBlock
import com.meucoach.core.domain.prescription.WorkoutStepDescriptor
import com.meucoach.core.domain.prescription.WorkoutStepKind
import com.meucoach.core.domain.prescription.WorkoutStructure
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WorkoutStepsCardsScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun stepsDark() {
        capture(darkTheme = true, file = "src/test/screenshots/workout-steps-dark.png")
    }

    @Test
    fun stepsLight() {
        capture(darkTheme = false, file = "src/test/screenshots/workout-steps-light.png")
    }

    @Test
    fun stepsPeakDark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/workout-steps-peak-dark.png",
            steps = peakSteps(),
        )
    }

    @Test
    fun stepsPeakLight() {
        capture(
            darkTheme = false,
            file = "src/test/screenshots/workout-steps-peak-light.png",
            steps = peakSteps(),
        )
    }

    private fun capture(darkTheme: Boolean, file: String, steps: List<WorkoutStepDescriptor> = intervalSteps()) {
        compose.setContent {
            McTheme(darkTheme = darkTheme) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(McTheme.colors.surface),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        WorkoutStepsCards(steps)
                    }
                }
            }
        }

        compose.onRoot().captureRoboImage(file)
    }

    private fun peakSteps() = WorkoutStructure(
        warmupMin = 10,
        blocks = listOf(
            WorkoutBlock(
                kind = BlockKind.RACE_PACE,
                repetitions = 5,
                workDistanceM = 1_000,
                workEstSec = 330,
                recoverySec = 120,
                target = "GOAL_5K",
            ),
        ),
        cooldownMin = 5,
        totalMin = 53,
    ).stepDescriptors().map { descriptor ->
        when (descriptor.kind) {
            WorkoutStepKind.WARMUP -> descriptor.copy(paceLabel = "7:30–8:24/km")

            else -> descriptor.copy(
                children = descriptor.children.mapIndexed { childIndex, child ->
                    if (childIndex == 0) child.copy(paceLabel = "5:30/km") else child
                },
            )
        }
    }

    private fun intervalSteps() = WorkoutStructure(
        warmupMin = 10,
        blocks = listOf(
            WorkoutBlock(
                kind = BlockKind.WORK,
                repetitions = 5,
                workSec = 180,
                recoverySec = 120,
                target = "I",
                note = "3 min fortes, 2 min leves",
            ),
        ),
        cooldownMin = 5,
        totalMin = 40,
    ).stepDescriptors()
}
