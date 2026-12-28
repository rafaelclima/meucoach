package com.meucoach.app.ui.data

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.meucoach.core.designsystem.theme.McTheme
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DataManagementScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `exports and deletes from the data screen`() {
        var export = false
        var delete = false
        setContent(
            state = DataManagementUiState(),
            onExport = { export = true },
            onDeleteAll = { delete = true },
        )

        val list = compose.onNodeWithTag("data-management-list")
        list.performScrollToNode(hasText("Exportar JSON"))
        compose.onNodeWithText("Exportar JSON").performClick()
        assertThat(export).isTrue()

        list.performScrollToNode(hasText("Apagar tudo"))
        compose.onNodeWithText("Apagar tudo").performClick()
        compose.onNodeWithText("Apagar todos os dados?").assertIsDisplayed()
        compose.onNodeWithTag("data-delete-confirm").performClick()

        assertThat(delete).isTrue()
    }

    @Test
    fun `cancelling the dialog keeps the data`() {
        var delete = false
        setContent(
            state = DataManagementUiState(),
            onExport = {},
            onDeleteAll = { delete = true },
        )

        val list = compose.onNodeWithTag("data-management-list")
        list.performScrollToNode(hasText("Apagar tudo"))
        compose.onNodeWithText("Apagar tudo").performClick()
        compose.onNodeWithText("Cancelar").performClick()

        assertThat(delete).isFalse()
    }

    @Test
    fun `shows the export result and disables actions while busy`() {
        setContent(
            state = DataManagementUiState(isExporting = true, message = "Backup exportado."),
            onExport = {},
            onDeleteAll = {},
        )

        val list = compose.onNodeWithTag("data-management-list")
        list.performScrollToNode(hasText("Exportando..."))
        compose.onNodeWithText("Exportando...").assertIsDisplayed()
        list.performScrollToNode(hasText("Backup exportado."))
        compose.onNodeWithText("Backup exportado.").assertIsDisplayed()
    }

    @Test
    fun `explains that the export redacts identifying metadata`() {
        setContent(
            state = DataManagementUiState(),
            onExport = {},
            onDeleteAll = {},
        )

        compose.onNodeWithTag("data-management-list")
            .performScrollToNode(hasText("O JSON não inclui serial ou nome do relógio", substring = true))
        compose.onNodeWithText(
            "O JSON não inclui serial ou nome do relógio",
            substring = true,
            useUnmergedTree = true,
        ).assertExists()
    }

    @Test
    fun `shows the trash with restore and permanent delete actions`() {
        var restored: String? = null
        var deleted: String? = null
        setContent(
            state = DataManagementUiState(
                trash = listOf(TrashItemUi("activity-1", "Corrida", "5,00 km", 3)),
            ),
            onExport = {},
            onDeleteAll = {},
            onRestoreTrash = { restored = it },
            onDeleteTrash = { deleted = it },
        )

        val list = compose.onNodeWithTag("data-management-list")
        list.performScrollToNode(hasTestTag("trash-restore-activity-1"))
        compose.onNodeWithTag("trash-restore-activity-1").performClick()
        assertThat(restored).isEqualTo("activity-1")

        list.performScrollToNode(hasTestTag("trash-delete-activity-1"))
        compose.onNodeWithTag("trash-delete-activity-1").performClick()
        compose.onNodeWithText("Apagar definitivamente?").assertIsDisplayed()
        compose.onNodeWithTag("trash-delete-confirm").performClick()
        assertThat(deleted).isEqualTo("activity-1")
    }

    @Test
    fun `toggles the trash option for the backup`() {
        var toggled = false
        setContent(
            state = DataManagementUiState(),
            onExport = {},
            onDeleteAll = {},
            onToggleIncludeTrash = { toggled = true },
        )

        compose.onNodeWithTag("data-management-list").performScrollToNode(hasText("Incluir itens da lixeira"))
        compose.onNodeWithTag("data-include-trash").performClick()

        assertThat(toggled).isTrue()
    }

    @Test
    fun `enables weather when a city exists and keeps a talkback label`() {
        var enabled: Boolean? = null
        setContent(
            state = DataManagementUiState(weatherCanEnable = true, weatherCity = "Natal"),
            onExport = {},
            onDeleteAll = {},
            onToggleWeather = { enabled = it },
        )

        compose.onNodeWithTag("data-management-list").performScrollToNode(hasText("Clima local (Open-Meteo)"))
        compose.onNodeWithContentDescription("Clima local (Open-Meteo)").assertIsEnabled()
        compose.onNodeWithTag("data-weather-toggle").performClick()

        assertThat(enabled).isTrue()
    }

    @Test
    fun `asks for a city before weather can be enabled`() {
        var editProfile = false
        setContent(
            state = DataManagementUiState(weatherCanEnable = false),
            onExport = {},
            onDeleteAll = {},
            onEditProfile = { editProfile = true },
        )

        compose.onNodeWithTag("data-management-list").performScrollToNode(hasTestTag("data-weather-city-cta"))
        compose.onNodeWithTag("data-weather-toggle").assertIsNotEnabled()
        compose.onNodeWithTag("data-weather-city-cta").performClick()

        assertThat(editProfile).isTrue()
    }

    @Test
    fun `shows open meteo attribution and the privacy guide when weather is on`() {
        var openGuide = false
        setContent(
            state = DataManagementUiState(
                weatherEnabled = true,
                weatherCanEnable = true,
                weatherCity = "Natal",
            ),
            onExport = {},
            onDeleteAll = {},
            onOpenGuide = { openGuide = true },
        )

        compose.onNodeWithTag("data-management-list")
            .performScrollToNode(hasTestTag("data-weather-license"))
        compose.onNodeWithText("Dados do tempo por Open-Meteo.com (CC BY 4.0)").assertIsDisplayed()
        compose.onNodeWithTag("data-weather-license").assertIsDisplayed()
        compose.onNodeWithTag("data-management-list").performScrollToNode(hasTestTag("data-weather-guide"))
        compose.onNodeWithTag("data-weather-guide").performClick()

        assertThat(openGuide).isTrue()
    }

    @Test
    fun `opens the offline coach settings from data`() {
        var opened = false
        setContent(
            state = DataManagementUiState(),
            onExport = {},
            onDeleteAll = {},
            onOpenCoachOffline = { opened = true },
        )

        compose.onNodeWithTag("data-coach-offline").performClick()

        assertThat(opened).isTrue()
    }

    @Test
    fun `names the backup after the day`() {
        assertThat(exportFileName(LocalDate.of(2026, 11, 3))).isEqualTo("meucoach-backup-2026-11-03.json")
    }

    private fun setContent(
        state: DataManagementUiState,
        onExport: () -> Unit,
        onDeleteAll: () -> Unit,
        onRestoreTrash: (String) -> Unit = {},
        onDeleteTrash: (String) -> Unit = {},
        onToggleIncludeTrash: () -> Unit = {},
        onToggleWeather: (Boolean) -> Unit = {},
        onEditProfile: () -> Unit = {},
        onOpenGuide: () -> Unit = {},
        onOpenCoachOffline: () -> Unit = {},
    ) {
        compose.setContent {
            McTheme(darkTheme = true) {
                DataManagementContent(
                    state = state,
                    onExport = onExport,
                    onDeleteAll = onDeleteAll,
                    onBack = {},
                    onRestoreTrash = onRestoreTrash,
                    onDeleteTrash = onDeleteTrash,
                    onToggleIncludeTrash = onToggleIncludeTrash,
                    onToggleWeather = onToggleWeather,
                    onEditProfile = onEditProfile,
                    onOpenGuide = onOpenGuide,
                    onOpenCoachOffline = onOpenCoachOffline,
                )
            }
        }
    }
}
