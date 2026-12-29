package com.meucoach.app.ui.metrics

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.meucoach.core.data.health.HealthConnectStatus
import com.meucoach.core.designsystem.theme.McTheme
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
class HealthConnectContentTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `explains what health connect is and shows unavailable status`() {
        setContent(
            HealthConnectUiState(
                isLoading = false,
                status = HealthConnectStatus.UNAVAILABLE,
            ),
        )

        compose.onNodeWithText("Indisponível neste aparelho").assertIsDisplayed()
        compose.onNodeWithText("É o app de saúde do Android", substring = true).assertIsDisplayed()
    }

    @Test
    fun `requests permissions when they are missing`() {
        var authorized = false
        setContent(
            HealthConnectUiState(
                isLoading = false,
                status = HealthConnectStatus.AVAILABLE,
                requiredPermissions = setOf("sleep", "hr"),
                missingPermissions = setOf("sleep", "hr"),
            ),
            onAuthorize = { authorized = true },
        )

        compose.onNodeWithText("Ainda não conectado").assertIsDisplayed()
        compose.onNodeWithText("Conectar Health Connect").performClick()

        assertThat(authorized).isTrue()
    }

    @Test
    fun `syncs when permissions are granted`() {
        var synced = false
        setContent(
            HealthConnectUiState(
                isLoading = false,
                status = HealthConnectStatus.AVAILABLE,
                requiredPermissions = setOf("sleep", "hr"),
                missingPermissions = emptySet(),
            ),
            storedDays = 12,
            onSync = { synced = true },
        )

        compose.onNodeWithText("Conectado").assertIsDisplayed()
        compose.onNodeWithText("Atualizar agora").performClick()

        assertThat(synced).isTrue()
    }

    @Test
    fun `syncing keeps the label and shows the loading spinner`() {
        setContent(
            HealthConnectUiState(
                isLoading = false,
                status = HealthConnectStatus.AVAILABLE,
                missingPermissions = emptySet(),
                isSyncing = true,
            ),
        )

        compose.onNodeWithTag("health-connect-sync-loading").assertIsDisplayed()
        compose.onNodeWithText("Sincronizando...").assertDoesNotExist()
        compose.onNodeWithText("Atualizar agora").assertIsDisplayed()
    }

    @Test
    fun `offers installation when the provider is missing`() {
        var installed = false
        setContent(
            HealthConnectUiState(
                isLoading = false,
                status = HealthConnectStatus.UNAVAILABLE,
            ),
            onInstall = { installed = true },
        )

        compose.onNodeWithText("Instalar o Health Connect").performClick()

        assertThat(installed).isTrue()
    }

    // The passive error and sync-message captions moved to the single
    // feedback slot in HealthScreenTest (feedback único below the header).

    @Test
    fun `checklist marks each daily permission granted or pending`() {
        setContent(
            HealthConnectUiState(
                isLoading = false,
                status = HealthConnectStatus.AVAILABLE,
                requiredPermissions = setOf(
                    "android.permission.health.READ_SLEEP",
                    "android.permission.health.READ_RESTING_HEART_RATE",
                    "android.permission.health.READ_HEART_RATE_VARIABILITY",
                    "android.permission.health.READ_OXYGEN_SATURATION",
                ),
                missingPermissions = setOf(
                    "android.permission.health.READ_SLEEP",
                    "android.permission.health.READ_OXYGEN_SATURATION",
                ),
            ),
        )

        compose.onNodeWithTag("health-permission-sleep").assertIsDisplayed()
        compose.onNodeWithTag("health-permission-resting-heart-rate").assertIsDisplayed()
        compose.onNodeWithTag("health-permission-hrv").assertIsDisplayed()
        compose.onNodeWithTag("health-permission-spo2").assertIsDisplayed()
        compose.onNodeWithText("Sono").assertIsDisplayed()
        compose.onNodeWithText("FC de repouso").assertIsDisplayed()
        compose.onAllNodesWithText("Pendente").assertCountEquals(2)
        compose.onAllNodesWithText("Concedida").assertCountEquals(2)
    }

    @Test
    fun `checklist shows a generic pending row for an unknown permission`() {
        setContent(
            HealthConnectUiState(
                isLoading = false,
                status = HealthConnectStatus.AVAILABLE,
                requiredPermissions = setOf("com.example.UNKNOWN"),
                missingPermissions = setOf("com.example.UNKNOWN"),
            ),
        )

        compose.onNodeWithTag("health-permission-generic").assertIsDisplayed()
        compose.onNodeWithText("Permissão do Health Connect").assertIsDisplayed()
    }

    @Test
    fun `opens the health connect settings`() {
        var opened = false
        setContent(
            HealthConnectUiState(
                isLoading = false,
                status = HealthConnectStatus.AVAILABLE,
                missingPermissions = emptySet(),
            ),
            onOpenHealthConnect = { opened = true },
        )

        compose.onNodeWithText("Abrir Health Connect").performClick()

        assertThat(opened).isTrue()
    }

    private fun setContent(
        state: HealthConnectUiState,
        storedDays: Int = 0,
        onAuthorize: () -> Unit = {},
        onSync: () -> Unit = {},
        onInstall: () -> Unit = {},
        onOpenHealthConnect: () -> Unit = {},
    ) {
        compose.setContent {
            McTheme(darkTheme = true) {
                HealthConnectContent(
                    state = state,
                    storedDays = storedDays,
                    onAuthorize = onAuthorize,
                    onSync = onSync,
                    onInstall = onInstall,
                    onOpenHealthConnect = onOpenHealthConnect,
                )
            }
        }
    }
}
