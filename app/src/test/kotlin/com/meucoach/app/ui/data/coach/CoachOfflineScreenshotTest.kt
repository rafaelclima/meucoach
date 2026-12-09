package com.meucoach.app.ui.data.coach

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.meucoach.app.coach.CoachDeviceBudget
import com.meucoach.app.coach.CoachModelCatalog
import com.meucoach.app.coach.CoachModelInfo
import com.meucoach.app.coach.CoachModelState
import com.meucoach.core.designsystem.theme.McTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CoachOfflineScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun coachOfflineDark() {
        capture(darkTheme = true, state = downloadable(), file = "src/test/screenshots/coach-offline-dark.png")
    }

    @Test
    fun coachOfflineInstalledLight() {
        capture(
            darkTheme = false,
            state = downloadable().copy(modelState = CoachModelState.Installed(installedInfo())),
            file = "src/test/screenshots/coach-offline-installed-light.png",
        )
    }

    private fun capture(darkTheme: Boolean, state: CoachOfflineUiState, file: String) {
        compose.setContent {
            McTheme(darkTheme = darkTheme) {
                CoachOfflineContent(
                    state = state,
                    onBack = {},
                    onDownload = {},
                    onCancelDownload = {},
                    onDelete = {},
                    onToggleEnabled = {},
                    onAcceptLicense = {},
                    onDismissLicense = {},
                )
            }
        }

        compose.onRoot().captureRoboImage(file)
    }

    private fun downloadable() = CoachOfflineUiState(
        loading = false,
        device = CoachDeviceBudget(
            totalRamBytes = 11_350_000_000L,
            freeStorageBytes = 53_000_000_000L,
            isArm64 = true,
            isLowRamDevice = false,
        ),
        modelState = CoachModelState.NotInstalled,
    )

    private fun installedInfo() = CoachModelInfo(
        id = CoachModelCatalog.default.id,
        version = CoachModelCatalog.default.version,
        sha256 = CoachModelCatalog.default.sha256,
        bytes = CoachModelCatalog.default.bytes,
        path = "/tmp/model.litertlm",
        license = CoachModelCatalog.default.license,
    )
}
