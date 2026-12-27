package com.meucoach.app.ui.data.coach

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import com.meucoach.app.coach.CoachDeviceBudget
import com.meucoach.app.coach.CoachLivreRoutingPreference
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

    @Test
    fun coachOfflineCloudActive200Dark() {
        capture(
            darkTheme = true,
            state = downloadable().copy(
                modelState = CoachModelState.Installed(installedInfo()),
                preference = CoachLivreRoutingPreference.AUTO,
                cloudActivated = true,
            ),
            file = "src/test/screenshots/coach-offline-cloud-200-dark.png",
            fontScale = 2f,
        )
    }

    private fun capture(darkTheme: Boolean, state: CoachOfflineUiState, file: String, fontScale: Float = 1f) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = fontScale)) {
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
        cloudConfigured = true,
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
