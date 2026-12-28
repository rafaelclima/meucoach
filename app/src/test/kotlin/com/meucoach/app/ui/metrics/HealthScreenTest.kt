package com.meucoach.app.ui.metrics

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.core.data.health.HealthConnectStatus
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.importer.CsvRowError
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `shows the template and opens the picker`() {
        var picked = false
        setContent(MetricsImportUiState(), onPick = { picked = true })

        compose.onNodeWithText("Seus dados de saúde").assertIsDisplayed()
        compose.onNodeWithTag("metrics-import-list")
            .performScrollToNode(hasText("Sem Health Connect? Use um CSV"))
        compose.onNodeWithText("Sem Health Connect? Use um CSV").assertIsDisplayed()
        compose.onNodeWithText("date,sleep_minutes", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("metrics-import-list")
            .performScrollToNode(hasText("Ver formato do CSV"))
        compose.onNodeWithText("Ver formato do CSV").performClick()
        compose.onNodeWithTag("metrics-import-list")
            .performScrollToNode(hasText("date,sleep_minutes", substring = true))
        compose.onNodeWithText("date,sleep_minutes", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("metrics-import-list").performScrollToNode(hasText("Escolher CSV"))
        compose.onNodeWithText("Escolher CSV").performClick()

        assertThat(picked).isTrue()
    }

    @Test
    fun `top-level health screen has no back arrow`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                HealthContent(state = MetricsImportUiState(), onPick = {})
            }
        }

        compose.onNodeWithText("SAÚDE").assertIsDisplayed()
        compose.onNodeWithContentDescription("Voltar").assertDoesNotExist()
    }

    @Test
    fun `shows imported rows and errors`() {
        setContent(
            MetricsImportUiState(
                importedDays = 2,
                duplicateDates = 1,
                message = "2 dias importados.",
                errors = listOf(CsvRowError(3, "Data inválida.")),
            ),
        )

        compose.onNodeWithTag("metrics-import-list")
            .performScrollToNode(hasText("2 dias importados."))
        compose.onNodeWithText("2 dias importados.").assertIsDisplayed()
        compose.onNodeWithTag("metrics-import-list")
            .performScrollToNode(hasText("Linhas ignoradas"))
        compose.onNodeWithText("Linhas ignoradas").assertIsDisplayed()
        compose.onNodeWithTag("metrics-import-list")
            .performScrollToNode(hasText("Linha 3: Data inválida."))
        compose.onNodeWithText("Linha 3: Data inválida.").assertIsDisplayed()
    }

    @Test
    fun `shows the health-connected tip at the top while due`() {
        FirstRunTipStore(ApplicationProvider.getApplicationContext()).reset()
        compose.setContent {
            McTheme(darkTheme = true) {
                HealthContent(
                    state = MetricsImportUiState(),
                    onPick = {},
                    onBack = {},
                    healthState = HealthConnectUiState(showConnectedTip = true),
                )
            }
        }

        compose.onNodeWithTag("first-run-tip-health-connected").assertIsDisplayed()
        compose.onNodeWithText("Health Connect conectado").assertIsDisplayed()
        compose.onNodeWithText("Conectado. Sono e recuperação já entram na prontidão — sem você precisar abrir nada.")
            .assertIsDisplayed()
    }

    // ADR 0105: exercise import card on the Saúde screen.

    @Test
    fun `exercise card toggle reports the new enabled state`() {
        var enabled: Boolean? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                HealthContent(
                    state = MetricsImportUiState(),
                    onPick = {},
                    healthState = HealthConnectUiState(
                        isLoading = false,
                        status = HealthConnectStatus.AVAILABLE,
                        exerciseImportEnabled = false,
                    ),
                    onExerciseEnabledChange = { enabled = it },
                )
            }
        }

        compose.onNodeWithTag("metrics-import-list")
            .performScrollToNode(hasTestTag("exercise-import-toggle"))
        compose.onNodeWithTag("exercise-import-toggle").performClick()

        assertThat(enabled).isTrue()
    }

    @Test
    fun `exercise card asks for the run permissions before syncing`() {
        var authorized = false
        compose.setContent {
            McTheme(darkTheme = true) {
                HealthContent(
                    state = MetricsImportUiState(),
                    onPick = {},
                    healthState = HealthConnectUiState(
                        isLoading = false,
                        status = HealthConnectStatus.AVAILABLE,
                        exerciseImportEnabled = true,
                        exercisePermissionsGranted = false,
                    ),
                    onAuthorizeExercises = { authorized = true },
                )
            }
        }

        compose.onNodeWithTag("metrics-import-list")
            .performScrollToNode(hasText("Permitir leitura de corridas"))
        compose.onNodeWithText("Permitir leitura de corridas").performClick()

        assertThat(authorized).isTrue()
    }

    @Test
    fun `exercise card offers full history only while the history permission is missing`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                HealthContent(
                    state = MetricsImportUiState(),
                    onPick = {},
                    healthState = HealthConnectUiState(
                        isLoading = false,
                        status = HealthConnectStatus.AVAILABLE,
                        exerciseImportEnabled = true,
                        exercisePermissionsGranted = true,
                        historyGranted = false,
                    ),
                )
            }
        }

        compose.onNodeWithTag("metrics-import-list")
            .performScrollToNode(hasText("Importar histórico completo"))
        compose.onNodeWithText("Importar histórico completo").assertIsDisplayed()
        compose.onNodeWithTag("metrics-import-list")
            .performScrollToNode(hasText("Sincronizar corridas agora"))
        compose.onNodeWithText("Sincronizar corridas agora").assertIsDisplayed()
    }

    @Test
    fun `exercise card hides full history once the history permission is granted`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                HealthContent(
                    state = MetricsImportUiState(),
                    onPick = {},
                    healthState = HealthConnectUiState(
                        isLoading = false,
                        status = HealthConnectStatus.AVAILABLE,
                        exerciseImportEnabled = true,
                        exercisePermissionsGranted = true,
                        historyGranted = true,
                    ),
                )
            }
        }

        compose.onNodeWithTag("metrics-import-list")
            .performScrollToNode(hasText("Sincronizar corridas agora"))
        compose.onNodeWithText("Importar histórico completo").assertDoesNotExist()
        compose.onNodeWithText("Sincronizar corridas agora").assertIsDisplayed()
    }

    private fun setContent(state: MetricsImportUiState, onPick: () -> Unit = {}) {
        compose.setContent {
            McTheme(darkTheme = true) {
                HealthContent(state = state, onPick = onPick, onBack = {})
            }
        }
    }
}
