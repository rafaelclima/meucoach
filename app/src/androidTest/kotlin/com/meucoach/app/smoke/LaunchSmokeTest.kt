package com.meucoach.app.smoke

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.meucoach.app.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * T-09 smoke: the real app process boots on a real Android runtime and, with
 * no profile stored, lands on onboarding. Everything past this point
 * (import → Hoje → concluir) needs a seeded profile and is covered on the
 * JVM/Robolectric side; this test only proves the instrumented path itself:
 * Hilt graph, Room file, navigation gate and first composition.
 */
@RunWith(AndroidJUnit4::class)
class LaunchSmokeTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun freshInstallLandsOnOnboarding() {
        compose.waitUntil(timeoutMillis = 15_000) {
            compose.onAllNodesWithTag("onboarding-list").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("onboarding-list").assertIsDisplayed()
    }
}
