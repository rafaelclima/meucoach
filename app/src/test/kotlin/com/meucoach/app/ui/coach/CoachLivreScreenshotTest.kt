package com.meucoach.app.ui.coach

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.coach.chat.CoachChatRole
import com.meucoach.core.domain.coach.chat.CoachTraceEntry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CoachLivreScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val zone: ZoneId = ZoneId.of("America/Sao_Paulo")

    @Test
    fun coachLivreEmptyDark() {
        capture(
            state = CoachLivreUiState(athleteName = "Marina"),
            darkTheme = true,
            fontScale = 1f,
            file = "src/test/screenshots/coach-livre-empty-dark.png",
        )
    }

    @Test
    fun coachLivreConversationLight() {
        capture(
            state = conversation(),
            darkTheme = false,
            fontScale = 1f,
            file = "src/test/screenshots/coach-livre-conversation-light.png",
        )
    }

    @Test
    fun coachLivreConversation200Dark() {
        capture(
            state = conversation(),
            darkTheme = true,
            fontScale = 2f,
            file = "src/test/screenshots/coach-livre-conversation-200-dark.png",
        )
    }

    private fun capture(state: CoachLivreUiState, darkTheme: Boolean, fontScale: Float, file: String) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = fontScale),
            ) {
                McTheme(darkTheme = darkTheme) {
                    CoachScreen(
                        consented = true,
                        showConsent = false,
                        explanation = CoachExplanationState.Unavailable,
                        onGrant = {},
                        onDismiss = {},
                        onRevoke = {},
                        onRetry = {},
                        today = LocalDate.of(2026, 12, 23),
                        zoneId = zone,
                        livreState = state,
                        modifier = Modifier.fillMaxSize().background(McTheme.colors.background),
                    )
                }
            }
        }

        compose.onNodeWithTag("coach-timeline").captureRoboImage(file)
    }

    private fun conversation(): CoachLivreUiState = CoachLivreUiState(
        athleteName = "Marina",
        messages = listOf(
            message("m1", CoachChatRole.USER, "Como corro hoje?", "2026-12-23T07:30:00"),
            message(
                "m2",
                CoachChatRole.ASSISTANT,
                "Hoje o treino é leve, **25 minutos** no seu ritmo fácil.\n" +
                    "Hidrate antes de sair e prefira sombra nesse calor.",
                "2026-12-23T07:31:00",
                trace = listOf(CoachTraceEntry("get_plan", 1, "2026-12")),
            ),
            message("m3", CoachChatRole.USER, "E o sono dessa semana?", "2026-12-23T07:32:00"),
        ),
    )

    private fun message(
        id: String,
        role: CoachChatRole,
        body: String,
        at: String,
        trace: List<CoachTraceEntry> = emptyList(),
    ) = CoachLivreMessage(
        id = id,
        role = role,
        body = body,
        createdAt = LocalDateTime.parse(at).atZone(zone).toInstant(),
        trace = trace,
    )
}
