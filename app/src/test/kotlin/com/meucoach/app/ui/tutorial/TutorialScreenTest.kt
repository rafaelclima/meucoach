package com.meucoach.app.ui.tutorial

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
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
class TutorialScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `walks through the five scenes and reaches the first action`() {
        var checkedIn = false
        setContent(onCheckIn = { checkedIn = true })

        compose.onNodeWithText("Rafael, sua semana está pronta.").assertIsDisplayed()

        compose.onNodeWithTag("tutorial-next").performClick()
        compose.onNodeWithText("Você corre. Eu ajusto.").assertIsDisplayed()

        compose.onNodeWithTag("tutorial-next").performClick()
        compose.onNodeWithText("Cinco lugares, um por pergunta.").assertIsDisplayed()
        compose.onNodeWithTag("tour-tab-coach").performClick()
        compose.onNodeWithText("Coach · Por que assim?").assertIsDisplayed()

        compose.onNodeWithTag("tutorial-next").performClick()
        compose.onNodeWithText("Quem decide é o plano. A IA só explica.").assertIsDisplayed()

        compose.onNodeWithTag("tutorial-next").performClick()
        compose.onNodeWithText("Comece com um check-in rápido.").assertIsDisplayed()
        compose.onNodeWithText("Fazer check-in agora").performClick()

        assertThat(checkedIn).isTrue()
    }

    @Test
    fun `continues from the plan reveal`() {
        setContent()

        compose.onNodeWithTag("tutorial-next").performClick()

        compose.onNodeWithText("Você corre. Eu ajusto.").assertIsDisplayed()
    }

    @Test
    fun `shows a readable step progress`() {
        setContent()

        compose.onNodeWithTag("tutorial-progress").assertContentDescriptionEquals("Passo 1 de 5")

        compose.onNodeWithTag("tutorial-next").performClick()

        compose.onNodeWithTag("tutorial-progress").assertContentDescriptionEquals("Passo 2 de 5")
    }

    @Test
    fun `goes back to the previous scene`() {
        setContent()

        compose.onNodeWithTag("tutorial-next").performClick()
        compose.onNodeWithText("Você corre. Eu ajusto.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Voltar").performClick()

        compose.onNodeWithText("Rafael, sua semana está pronta.").assertIsDisplayed()
    }

    @Test
    fun `skip reports dismissal`() {
        var dismissed = false
        setContent(onDismiss = { dismissed = true })

        compose.onNodeWithTag("tutorial-skip").performClick()

        assertThat(dismissed).isTrue()
    }

    @Test
    fun `first action prioritizes the check-in`() {
        var checkedIn = false
        setContent(onCheckIn = { checkedIn = true })
        goToFirstAction()

        compose.onNodeWithText("Fazer check-in agora").assertIsDisplayed()
        compose.onNodeWithTag("tutorial-next").performClick()

        assertThat(checkedIn).isTrue()
    }

    @Test
    fun `first action switches to import after the check-in`() {
        var imported = false
        setContent(
            state = tutorialState(hasCheckedInToday = true, hasActivities = false),
            onImport = { imported = true },
        )
        goToFirstAction()

        compose.onNodeWithTag("tutorial-next").assertTextEquals("Importar uma corrida")
        compose.onNodeWithTag("tutorial-next").performClick()

        assertThat(imported).isTrue()
    }

    @Test
    fun `first action switches to health after check-in and activity`() {
        var health = false
        setContent(
            state = tutorialState(hasCheckedInToday = true, hasActivities = true, healthConnected = false),
            onHealth = { health = true },
        )
        goToFirstAction()

        compose.onNodeWithTag("tutorial-next").assertTextEquals("Conectar Health Connect")
        compose.onNodeWithTag("tutorial-next").performClick()

        assertThat(health).isTrue()
    }

    @Test
    fun `first action finishes when everything is done`() {
        var finished = false
        setContent(
            state = tutorialState(hasCheckedInToday = true, hasActivities = true, healthConnected = true),
            onFinish = { finished = true },
        )
        goToFirstAction()

        compose.onNodeWithText("Ver meu treino de hoje").assertIsDisplayed()
        compose.onNodeWithTag("tutorial-next").performClick()

        assertThat(finished).isTrue()
    }

    @Test
    fun `keeps the primary action visible at 200 percent font scale`() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                McTheme(darkTheme = true) {
                    TutorialContent(
                        state = tutorialState(
                            hasCheckedInToday = true,
                            hasActivities = true,
                            healthConnected = false,
                        ),
                        onFinish = {},
                        onDismiss = {},
                        onCheckIn = {},
                        onImport = {},
                        onHealth = {},
                        onRetry = {},
                    )
                }
            }
        }

        compose.onNodeWithTag("tutorial-next").assertIsDisplayed()
        repeat(4) { compose.onNodeWithTag("tutorial-next").performClick() }
        compose.onNodeWithTag("tutorial-page-5")
            .performScrollToNode(hasText("Conectar Health Connect"))
        compose.onNodeWithTag("tutorial-next").assertTextEquals("Conectar Health Connect")
    }

    @Test
    fun `shows an honest title while loading instead of a ready week`() {
        setContent(state = tutorialState(isLoading = true))

        // Title and spinner share the mounting copy; neither claims a ready week.
        compose.onAllNodesWithText("Montando sua semana…").assertCountEquals(2)
        compose.onNodeWithText("Sua semana está pronta.", substring = true).assertDoesNotExist()
    }

    @Test
    fun `shows the error fallback and retry`() {
        var retried = false
        setContent(state = tutorialState(error = "Falha ao carregar"), onRetry = { retried = true })

        // Scene title and error card share the honest copy.
        compose.onAllNodesWithText("Não consegui carregar seu plano agora.").assertCountEquals(2)
        compose.onNodeWithTag("tutorial-retry").performClick()

        assertThat(retried).isTrue()
    }

    @Test
    fun `shows an honest empty week with a direct action`() {
        var openedProfile = false
        setContent(
            state = tutorialState(planPreview = null, isCompetitionDay = false).copy(workoutPreview = null),
            onOpenProfile = { openedProfile = true },
        )

        compose.onNodeWithText("Sem dias escolhidos, sem semana montada.").assertIsDisplayed()
        compose.onNodeWithText("Sua semana está pronta.", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Escolher dias").performClick()

        assertThat(openedProfile).isTrue()
    }

    @Test
    fun `names race day instead of a training week`() {
        setContent(state = tutorialState(isCompetitionDay = true))

        compose.onNodeWithText("Hoje é dia de prova.").assertIsDisplayed()
        compose.onNodeWithText("Sua semana está pronta.", substring = true).assertDoesNotExist()
        compose.onNodeWithText("PRÓXIMO TREINO").assertDoesNotExist()
    }

    private fun goToFirstAction() {
        repeat(4) { compose.onNodeWithTag("tutorial-next").performClick() }
    }

    private fun setContent(
        state: TutorialUiState = tutorialState(),
        onFinish: () -> Unit = {},
        onDismiss: () -> Unit = {},
        onCheckIn: () -> Unit = {},
        onImport: () -> Unit = {},
        onHealth: () -> Unit = {},
        onRetry: () -> Unit = {},
        onOpenProfile: () -> Unit = {},
    ) {
        compose.setContent {
            McTheme(darkTheme = true) {
                TutorialContent(
                    state = state,
                    onFinish = onFinish,
                    onDismiss = onDismiss,
                    onCheckIn = onCheckIn,
                    onImport = onImport,
                    onHealth = onHealth,
                    onRetry = onRetry,
                    onOpenProfile = onOpenProfile,
                )
            }
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class TutorialSystemBackTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `system back on the first page dismisses the tutorial`() {
        var dismissed = false
        compose.setContent {
            McTheme(darkTheme = true) {
                TutorialContent(
                    state = tutorialState(),
                    onFinish = {},
                    onDismiss = { dismissed = true },
                    onCheckIn = {},
                    onImport = {},
                    onHealth = {},
                    onRetry = {},
                )
            }
        }

        compose.runOnUiThread {
            compose.activity.onBackPressedDispatcher.onBackPressed()
        }
        compose.waitForIdle()

        assertThat(dismissed).isTrue()
    }
}
