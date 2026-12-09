package com.meucoach.app.ui.coach

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.coach.CoachProvenance
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CoachProvenanceBadgeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `local badge names the model`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                CoachProvenanceBadge(
                    CoachProvenance(CoachProvenance.TRANSPORT_LOCAL, "gemma4-e2b-it"),
                )
            }
        }

        compose.onNodeWithText("No aparelho · Gemma 4 E2B").assertIsDisplayed()
    }

    @Test
    fun `proxy badge says cloud`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                CoachProvenanceBadge(CoachProvenance(CoachProvenance.TRANSPORT_PROXY))
            }
        }

        compose.onNodeWithText("Na nuvem").assertIsDisplayed()
    }

    @Test
    fun `legacy turn stays unlabeled`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                CoachProvenanceBadge(null)
            }
        }

        compose.onNodeWithText("No aparelho").assertDoesNotExist()
        compose.onNodeWithText("Na nuvem").assertDoesNotExist()
    }
}
