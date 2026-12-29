package com.meucoach.app.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.BlockKind
import com.meucoach.core.domain.prescription.WorkoutBlock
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
class WorkoutStepsCardsTest {
    @get:Rule
    val compose = createComposeRule()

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

    @Test
    fun `renders one card per stage with the repetition cycle grouped`() {
        compose.setContent {
            McTheme(darkTheme = false) {
                WorkoutStepsCards(intervalSteps())
            }
        }

        compose.onNodeWithTag("workout-step-0").assertExists()
        compose.onNodeWithTag("workout-step-1").assertExists()
        compose.onNodeWithTag("workout-step-2").assertExists()
        compose.onNodeWithTag("workout-step-3").assertDoesNotExist()
        compose.onNodeWithText("Aquecimento", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Repetir 5 vezes", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("2a", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("2b", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Corra 3 min em ritmo de intervalado.", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Corra 2 min em ritmo leve.", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Repetir o ciclo 2a–2b até completar 5×.", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("3 min fortes, 2 min leves", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Desaquecimento", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `each card is one merged heading with a full spoken description`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                WorkoutStepsCards(intervalSteps())
            }
        }

        compose.onNodeWithContentDescription(
            "Etapa 2 de 3: Repetir 5 vezes.",
            substring = true,
        ).assertExists()
        compose.onNodeWithContentDescription(
            "2a: Corra 3 min em ritmo de intervalado.",
            substring = true,
        ).assertExists()
        compose.onNodeWithContentDescription("Etapa 3 de 3: Desaquecimento.", substring = true)
            .assertExists()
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

    @Test
    fun `peak steps show distance and pace metadata`() {
        compose.setContent {
            McTheme(darkTheme = false) {
                WorkoutStepsCards(peakSteps())
            }
        }

        compose.onNodeWithText("1 km · ritmo 5:30/km", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("ritmo 7:30–8:24/km", useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription("Etapa 2 de 3", substring = true).assertExists()
        compose.onNodeWithContentDescription("ritmo 5:30/km", substring = true).assertExists()
    }

    @Test
    fun `empty steps render nothing`() {
        compose.setContent {
            McTheme(darkTheme = false) {
                WorkoutStepsCards(emptyList())
            }
        }

        compose.onNodeWithTag("workout-step-0").assertDoesNotExist()
    }

    @Test
    fun `content wraps when the font scale is doubled`() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2f)) {
                McTheme(darkTheme = false) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        WorkoutStepsCards(intervalSteps())
                    }
                }
            }
        }

        compose.onNodeWithTag("workout-step-2").assertExists()
        compose.onNodeWithText("Corra 3 min em ritmo de intervalado.", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Desaquecimento", useUnmergedTree = true).assertExists()
    }
}
