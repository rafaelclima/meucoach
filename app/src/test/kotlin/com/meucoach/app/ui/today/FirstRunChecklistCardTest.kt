package com.meucoach.app.ui.today

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.theme.McTheme
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FirstRunChecklistCardTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `shows the milestones progress and triggers each action`() {
        var imported = false
        var health = false
        var dismissed = false
        setContent(
            state = FirstRunChecklistState(
                isLoading = false,
                started = true,
                hasCheckedIn = true,
                hasActivities = false,
                healthConnected = false,
            ),
            onImport = { imported = true },
            onHealth = { health = true },
            onDismiss = { dismissed = true },
        )

        compose.onNodeWithText("PRIMEIROS PASSOS").assertIsDisplayed()
        compose.onNodeWithText("1 de 2").assertIsDisplayed()
        compose.onNodeWithText("Fazer check-in").assertIsDisplayed()
        compose.onNodeWithText("Opcional").assertIsDisplayed()
        // A11Y-4: linhas do checklist com alvo mínimo de 48dp.
        compose.onNodeWithTag("checklist-import").assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("checklist-health").assertHeightIsAtLeast(48.dp)

        compose.onNodeWithTag("checklist-import").performClick()
        compose.onNodeWithTag("checklist-health").performClick()
        compose.onNodeWithTag("checklist-dismiss").performClick()

        assertThat(imported).isTrue()
        assertThat(health).isTrue()
        assertThat(dismissed).isTrue()
    }

    @Test
    fun `health connected does not change the milestones count`() {
        setContent(
            state = FirstRunChecklistState(
                isLoading = false,
                started = true,
                hasCheckedIn = true,
                hasActivities = true,
                healthConnected = true,
            ),
        )

        compose.onNodeWithText("2 de 2").assertIsDisplayed()
    }

    @Test
    fun `completed milestones show the closing line and no confetti`() {
        setContent(
            state = FirstRunChecklistState(
                isLoading = false,
                started = true,
                hasCheckedIn = true,
                hasActivities = true,
                healthConnected = false,
            ),
        )

        compose.onNodeWithTag("checklist-done-line").assertIsDisplayed()
        compose.onNodeWithText("Pronto para começar — o resto você liga quando quiser.").assertIsDisplayed()
    }

    @Test
    fun `pending milestones do not show the closing line`() {
        setContent(
            state = FirstRunChecklistState(
                isLoading = false,
                started = true,
                hasCheckedIn = true,
                hasActivities = false,
            ),
        )

        compose.onNodeWithTag("checklist-done-line").assertDoesNotExist()
        compose.onNodeWithText("Opcional").assertIsDisplayed()
    }

    @Test
    fun `hides when dismissed`() {
        setContent(
            state = FirstRunChecklistState(
                isLoading = false,
                started = true,
                dismissed = true,
            ),
        )

        compose.onNodeWithTag("first-run-checklist").assertDoesNotExist()
    }

    @Test
    fun `hides before a fresh profile seeds it`() {
        setContent(
            state = FirstRunChecklistState(
                isLoading = false,
                started = false,
                hasCheckedIn = true,
                hasActivities = true,
            ),
        )

        compose.onNodeWithTag("first-run-checklist").assertDoesNotExist()
    }

    @Test
    fun `hides when completed`() {
        setContent(
            state = FirstRunChecklistState(
                isLoading = false,
                started = true,
                hasCheckedIn = true,
                hasActivities = true,
                completed = true,
            ),
        )

        compose.onNodeWithTag("first-run-checklist").assertDoesNotExist()
    }

    private fun setContent(
        state: FirstRunChecklistState,
        onCheckIn: () -> Unit = {},
        onImport: () -> Unit = {},
        onHealth: () -> Unit = {},
        onDismiss: () -> Unit = {},
    ) {
        compose.setContent {
            McTheme(darkTheme = true) {
                FirstRunChecklistCard(
                    state = state,
                    onCheckIn = onCheckIn,
                    onImport = onImport,
                    onHealth = onHealth,
                    onDismiss = onDismiss,
                )
            }
        }
    }
}
