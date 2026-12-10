package com.meucoach.app.ui.data.coach

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.meucoach.app.coach.CoachDeviceBudget
import com.meucoach.app.coach.CoachModel
import com.meucoach.app.coach.CoachModelCatalog
import com.meucoach.app.coach.CoachModelInfo
import com.meucoach.app.coach.CoachModelState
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
class CoachOfflineScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `downloadable model asks to download`() {
        var downloaded = false
        setContent(state = baseState(), onDownload = { downloaded = true })

        compose.onNodeWithTag("coach-offline-list").performScrollToNode(hasTestTag("coach-offline-download"))
        compose.onNodeWithTag("coach-offline-download").performClick()

        assertThat(downloaded).isTrue()
    }

    @Test
    fun `license dialog confirms the download`() {
        var accepted = false
        setContent(
            state = baseState(showLicense = true),
            onAcceptLicense = { accepted = true },
        )

        compose.onNodeWithTag("coach-offline-license-confirm").performClick()

        assertThat(accepted).isTrue()
    }

    @Test
    fun `downloading shows progress and cancels`() {
        var cancelled = false
        val model = CoachModelCatalog.default
        setContent(
            state = baseState(
                modelState = CoachModelState.Downloading(
                    downloadedBytes = model.bytes / 2,
                    totalBytes = model.bytes,
                ),
            ),
            onCancelDownload = { cancelled = true },
        )

        compose.onNodeWithTag("coach-offline-list").performScrollToNode(hasTestTag("coach-offline-cancel"))
        compose.onNodeWithTag("coach-offline-progress").assertIsDisplayed()
        compose.onNodeWithTag("coach-offline-cancel").performClick()

        assertThat(cancelled).isTrue()
    }

    @Test
    fun `installed model toggles and deletes after confirmation`() {
        var toggled: Boolean? = null
        var deleted = false
        setContent(
            state = baseState(modelState = CoachModelState.Installed(installedInfo())),
            onToggleEnabled = { toggled = it },
            onDelete = { deleted = true },
        )

        compose.onNodeWithTag("coach-offline-list").performScrollToNode(hasTestTag("coach-offline-enable"))
        compose.onNodeWithTag("coach-offline-enable").performClick()
        assertThat(toggled).isFalse()

        compose.onNodeWithTag("coach-offline-list").performScrollToNode(hasTestTag("coach-offline-delete"))
        compose.onNodeWithTag("coach-offline-delete").performClick()
        compose.onNodeWithText("Apagar o modelo?").assertIsDisplayed()
        compose.onNodeWithTag("coach-offline-delete-confirm").performClick()
        assertThat(deleted).isTrue()
    }

    @Test
    fun `build without local routing explains the cloud mode and disables the switch`() {
        setContent(
            state = baseState(
                modelState = CoachModelState.Installed(installedInfo()),
                localRoutingBuildEnabled = false,
            ),
        )

        compose.onNodeWithText("Este build está configurado para usar a nuvem", substring = true)
            .assertIsDisplayed()
        compose.onNodeWithTag("coach-offline-list")
            .performScrollToNode(hasTestTag("coach-offline-enable"))
        compose.onNodeWithText("Desligado neste build: o Coach usa a nuvem.").assertIsDisplayed()
        compose.onNodeWithTag("coach-offline-enable").assertIsNotEnabled()
    }

    @Test
    fun `model picker selects E2B`() {
        var selected: CoachModel? = null
        setContent(
            state = baseState(),
            onSelectModel = { selected = it },
        )

        compose.onNodeWithTag("coach-offline-list")
            .performScrollToNode(hasTestTag("coach-model-${CoachModelCatalog.Gemma4_E2B.id}"))
        compose.onNodeWithTag("coach-model-${CoachModelCatalog.Gemma4_E2B.id}").performClick()

        assertThat(selected?.id).isEqualTo(CoachModelCatalog.Gemma4_E2B.id)
    }

    @Test
    fun `unsupported device explains and hides the download`() {
        setContent(
            state = baseState(
                device = CoachDeviceBudget(
                    totalRamBytes = 3_000_000_000L,
                    freeStorageBytes = 1_000_000_000L,
                    isArm64 = true,
                    isLowRamDevice = true,
                ),
            ),
        )

        compose.onNodeWithText(
            "Seu aparelho não comporta o Coach offline; ele continua funcionando na nuvem.",
        ).assertIsDisplayed()
        compose.onNodeWithTag("coach-offline-download").assertDoesNotExist()
    }

    private fun baseState(
        modelState: CoachModelState = CoachModelState.NotInstalled,
        device: CoachDeviceBudget = CoachDeviceBudget(
            totalRamBytes = 11_350_000_000L,
            freeStorageBytes = 53_000_000_000L,
            isArm64 = true,
            isLowRamDevice = false,
        ),
        showLicense: Boolean = false,
        localRoutingBuildEnabled: Boolean = true,
    ) = CoachOfflineUiState(
        loading = false,
        device = device,
        modelState = modelState,
        showLicense = showLicense,
        localRoutingBuildEnabled = localRoutingBuildEnabled,
    )

    private fun installedInfo() = CoachModelInfo(
        id = CoachModelCatalog.default.id,
        version = CoachModelCatalog.default.version,
        sha256 = CoachModelCatalog.default.sha256,
        bytes = CoachModelCatalog.default.bytes,
        path = "/tmp/model.litertlm",
        license = CoachModelCatalog.default.license,
    )

    private fun setContent(
        state: CoachOfflineUiState,
        onDownload: () -> Unit = {},
        onCancelDownload: () -> Unit = {},
        onDelete: () -> Unit = {},
        onToggleEnabled: (Boolean) -> Unit = {},
        onSelectModel: (CoachModel) -> Unit = {},
        onAcceptLicense: () -> Unit = {},
        onDismissLicense: () -> Unit = {},
    ) {
        compose.setContent {
            McTheme(darkTheme = true) {
                CoachOfflineContent(
                    state = state,
                    onBack = {},
                    onDownload = onDownload,
                    onCancelDownload = onCancelDownload,
                    onDelete = onDelete,
                    onToggleEnabled = onToggleEnabled,
                    onSelectModel = onSelectModel,
                    onAcceptLicense = onAcceptLicense,
                    onDismissLicense = onDismissLicense,
                )
            }
        }
    }
}
