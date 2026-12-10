package com.meucoach.app.ui.coach

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.meucoach.core.designsystem.theme.McTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CoachCollapsibleAnswerTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `resposta longa mostra tres bolhas e abre o resto`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                CoachCollapsibleAnswer(
                    stateKey = "long",
                    texts = listOf("Um", "Dois", "Três", "Quatro", "Cinco"),
                    testTag = "long-answer",
                    provenance = null,
                )
            }
        }

        compose.onNodeWithText("Um").assertIsDisplayed()
        compose.onNodeWithText("Três").assertIsDisplayed()
        compose.onNodeWithText("Quatro").assertDoesNotExist()
        compose.onNodeWithTag("long-answer-details").performClick()
        compose.onNodeWithText("Quatro").assertIsDisplayed()
        compose.onNodeWithText("Cinco").assertIsDisplayed()
        compose.onNodeWithText("Mostrar menos").assertIsDisplayed()
    }

    @Test
    fun `resposta curta nao mostra o toggle`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                CoachCollapsibleAnswer(
                    stateKey = "short",
                    texts = listOf("Um", "Dois"),
                    testTag = "short-answer",
                    provenance = null,
                )
            }
        }

        compose.onNodeWithText("Dois").assertIsDisplayed()
        compose.onNodeWithTag("short-answer-details").assertDoesNotExist()
    }
}
