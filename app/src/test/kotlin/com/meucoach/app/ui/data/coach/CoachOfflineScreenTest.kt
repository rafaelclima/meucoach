package com.meucoach.app.ui.data.coach

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.meucoach.app.coach.CoachDeviceBudget
import com.meucoach.app.coach.CoachLivreCloudConsent
import com.meucoach.app.coach.CoachLivreRoutingPreference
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
    fun `build without local routing keeps offline coach disabled and explains routing choice`() {
        setContent(
            state = baseState(
                modelState = CoachModelState.Installed(installedInfo()),
                localRoutingBuildEnabled = false,
            ),
        )

        compose.onNodeWithText("o Coach offline fica desligado", substring = true)
            .assertIsDisplayed()
        compose.onNodeWithTag("coach-offline-list")
            .performScrollToNode(hasTestTag("coach-offline-enable"))
        compose.onNodeWithText("Desligado nesta versão: o modelo local não é ligado.")
            .assertIsDisplayed()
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

        compose.onNodeWithTag("coach-offline-list").performScrollToNode(
            hasText("Seu aparelho não comporta o Coach offline. O Coach responde no aparelho", substring = true),
        )
        compose.onNodeWithText(
            "Seu aparelho não comporta o Coach offline. O Coach responde no aparelho com " +
                "um erro explicando o que faltou ou usa a nuvem apenas no modo Automático ativado e configurado.",
        ).assertIsDisplayed()
        compose.onNodeWithTag("coach-offline-download").assertDoesNotExist()
    }

    @Test
    fun `default routing section selects prefer device and shows both options`() {
        setContent(state = baseState())

        compose.onNodeWithText("Onde o Coach responde").assertIsDisplayed()
        compose.onNodeWithText("Preferir no aparelho").assertIsDisplayed()
        compose.onNodeWithText("Automático (DeepSeek quando disponível)").assertIsDisplayed()
        compose.onNodeWithTag("coach-routing-local").assertIsSelected()
        compose.onNodeWithTag("coach-routing-local").assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("coach-routing-auto").assertIsNotSelected()
        assertThat(
            compose.onNodeWithTag("coach-routing-local").fetchSemanticsNode()
                .config[SemanticsProperties.Role],
        ).isEqualTo(Role.RadioButton)
        assertThat(
            compose.onNodeWithTag("coach-routing-auto").fetchSemanticsNode()
                .config[SemanticsProperties.Role],
        ).isEqualTo(Role.RadioButton)
        compose.onNodeWithTag("coach-routing-local").assertTextContains("Preferir no aparelho", substring = true)
        compose.onNodeWithTag("coach-routing-auto").assertTextContains("Automático (DeepSeek", substring = true)
        compose.onNodeWithText("Preferir no aparelho: nada do Coach é enviado.", substring = true)
            .assertIsDisplayed()
    }

    @Test
    fun `selecting automatic asks for cloud consent and does not pretend it is active`() {
        var selected: CoachLivreRoutingPreference? = null
        setContent(state = baseState(), onSelectRouting = { selected = it })

        compose.onNodeWithTag("coach-routing-auto").performClick()

        assertThat(selected).isEqualTo(CoachLivreRoutingPreference.AUTO)
        compose.onNodeWithTag("coach-cloud-consent-dialog").assertDoesNotExist()
    }

    @Test
    fun `persisted AUTO without accepted consent asks to read updated notice`() {
        var selected: CoachLivreRoutingPreference? = null
        setContent(
            state = baseState(preference = CoachLivreRoutingPreference.AUTO, cloudActivated = false),
            onSelectRouting = { selected = it },
        )

        compose.onNodeWithText(
            "O aviso de nuvem ainda não foi aceito. Até lá, o Coach responde no aparelho.",
            substring = true,
        ).assertIsDisplayed()
        compose.onNodeWithTag("coach-routing-review-consent").assertHeightIsAtLeast(48.dp).performClick()
        assertThat(selected).isEqualTo(CoachLivreRoutingPreference.AUTO)
    }

    @Test
    fun `cloud consent dialog shows full versioned text and buttons invoke callbacks`() {
        var accepted = 0
        var declined = 0
        setContent(
            state = baseState(showCloudConsent = true),
            onAcceptCloudConsent = { accepted++ },
            onDeclineCloudConsent = { declined++ },
        )

        compose.onNodeWithTag("coach-cloud-consent-dialog").assertExists()
        compose.onNodeWithText("Ativar o Coach na nuvem?").assertIsDisplayed()
        compose.onNodeWithText("DeepSeek, pelo servidor do Coach", substring = true).assertExists()
        compose.onNodeWithText("retenção e o processamento pela DeepSeek são desconhecidos", substring = true)
            .assertExists()
        compose.onNodeWithText("Preferir no aparelho, nada é enviado", substring = true).assertExists()
        compose.onNodeWithText("não é o antigo consentimento v4", substring = true).assertExists()
        compose.onNodeWithTag("coach-cloud-consent-version")
            .assertTextContains("Versão do aviso: ${CoachLivreCloudConsent.CURRENT_VERSION}")
        compose.onNodeWithTag("coach-cloud-consent-accept")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        compose.onNodeWithTag("coach-cloud-consent-decline")
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertThat(accepted).isEqualTo(1)
        assertThat(declined).isEqualTo(1)
    }

    @Test
    fun `active cloud mode discloses sending retention and offers revoke`() {
        var revoked = 0
        setContent(
            state = baseState(
                preference = CoachLivreRoutingPreference.AUTO,
                cloudActivated = true,
            ),
            onRevokeCloudConsent = { revoked++ },
        )

        compose.onNodeWithTag("coach-routing-auto").assertIsSelected()
        compose.onNodeWithText("vão para a DeepSeek", substring = true).assertIsDisplayed()
        compose.onNodeWithText("retenção no provedor é desconhecida", substring = true).assertIsDisplayed()
        compose.onNodeWithText("No modo Preferir no aparelho, nada é enviado", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("coach-offline-list")
            .performScrollToNode(hasTestTag("coach-cloud-revoke"))
        compose.onNodeWithText("Revogar uso da nuvem").assertIsDisplayed()
        compose.onNodeWithTag("coach-cloud-revoke")
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertThat(revoked).isEqualTo(1)
    }

    @Test
    fun `local preference with cloud consent still says nothing leaves and allows revoke`() {
        setContent(
            state = baseState(
                preference = CoachLivreRoutingPreference.LOCAL,
                cloudActivated = true,
            ),
        )

        compose.onNodeWithTag("coach-routing-local").assertIsSelected()
        compose.onNodeWithText("A nuvem está ativada pelo aviso aceito", substring = true).assertExists()
        compose.onNodeWithTag("coach-offline-list")
            .performScrollToNode(hasTestTag("coach-cloud-revoke"))
        compose.onNodeWithTag("coach-cloud-revoke").assertExists()
    }

    @Test
    fun `cloud not configured explains honest state and disables automatic`() {
        var selected: CoachLivreRoutingPreference? = null
        setContent(
            state = baseState(cloudConfigured = false),
            onSelectRouting = { selected = it },
        )

        compose.onNodeWithTag("coach-routing-auto").assertIsNotEnabled()
        compose.onNodeWithText(
            "A nuvem não está configurada nesta versão. O Coach responde no aparelho;",
            substring = true,
        ).assertIsDisplayed()
        compose.onNodeWithTag("coach-routing-review-consent").assertDoesNotExist()
        assertThat(selected).isNull()
    }

    @Test
    fun `missing local model explains missing-model error and deterministic cards`() {
        setContent(state = baseState())

        compose.onNodeWithText(
            "Nenhum modelo local instalado: o Automático não tem o modelo local como reserva",
            substring = true,
        ).assertIsDisplayed()
        compose.onNodeWithTag("coach-routing-local-unavailable")
            .assertTextContains("erro explicando o que faltou", substring = true)
            .assertTextContains("cards e resumos determinísticos do app", substring = true)
    }

    @Test
    fun `disabled local model explains missing-model error`() {
        setContent(
            state = baseState(
                modelState = CoachModelState.Installed(installedInfo()),
                enabled = false,
            ),
        )

        compose.onNodeWithText(
            "Coach offline desligado: o Automático não tem o modelo local como reserva",
            substring = true,
        )
            .assertIsDisplayed()
    }

    @Test
    fun `routing options and revoke stay reachable at 200 percent`() {
        var revoked = 0
        setContent(
            state = baseState(
                modelState = CoachModelState.Installed(installedInfo()),
                preference = CoachLivreRoutingPreference.AUTO,
                cloudActivated = true,
            ),
            onRevokeCloudConsent = { revoked++ },
            fontScale = 2f,
        )

        compose.onNodeWithTag("coach-routing-auto").assertExists()
        compose.onNodeWithTag("coach-offline-list")
            .performScrollToNode(hasTestTag("coach-cloud-revoke"))
        compose.onNodeWithTag("coach-cloud-revoke")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertThat(revoked).isEqualTo(1)
    }

    @Test
    fun `consent dialog actions remain 48 dp at 200 percent`() {
        setContent(
            state = baseState(showCloudConsent = true),
            fontScale = 2f,
        )

        compose.onNodeWithTag("coach-cloud-consent-accept").assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("coach-cloud-consent-decline").assertHeightIsAtLeast(48.dp)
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
        preference: CoachLivreRoutingPreference = CoachLivreRoutingPreference.LOCAL,
        cloudActivated: Boolean = false,
        cloudConfigured: Boolean = true,
        showCloudConsent: Boolean = false,
        enabled: Boolean = true,
    ) = CoachOfflineUiState(
        loading = false,
        device = device,
        modelState = modelState,
        showLicense = showLicense,
        localRoutingBuildEnabled = localRoutingBuildEnabled,
        preference = preference,
        cloudActivated = cloudActivated,
        cloudConfigured = cloudConfigured,
        showCloudConsent = showCloudConsent,
        enabled = enabled,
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
        onSelectRouting: (CoachLivreRoutingPreference) -> Unit = {},
        onAcceptCloudConsent: () -> Unit = {},
        onDeclineCloudConsent: () -> Unit = {},
        onRevokeCloudConsent: () -> Unit = {},
        fontScale: Float = 1f,
    ) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = fontScale)) {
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
                        onSelectRouting = onSelectRouting,
                        onAcceptCloudConsent = onAcceptCloudConsent,
                        onDeclineCloudConsent = onDeclineCloudConsent,
                        onRevokeCloudConsent = onRevokeCloudConsent,
                    )
                }
            }
        }
    }
}
