package com.meucoach.app.coach.cloud

import com.meucoach.app.BuildConfig
import com.meucoach.app.ui.coach.CoachLivreChatController
import com.meucoach.app.ui.coach.CoachViewModel
import com.meucoach.app.ui.data.coach.CoachOfflineViewModel
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DeepSeekLivreWiringTest {

    @Test
    fun `deep seek engine and client stay out of the default controller and view model graph`() {
        val forbidden = setOf(
            "DeepSeekCoachLivreEngine",
            "DeepSeekLivreClient",
            "CoachLivreCloudClient",
            "RoutingCoachLivreEngine",
            "CoachLivreRoutingStore",
            "CoachLivreCloudConsentStore",
            "CoachLivreCloudActivation",
            "CoachLivreCloudConfig",
        )
        val vmParams = CoachViewModel::class.java.constructors.flatMap { it.parameterTypes.toList() }
        val controllerParams = CoachLivreChatController::class.java.constructors.flatMap { it.parameterTypes.toList() }

        assertThat(vmParams.map { it.simpleName }).doesNotContainAnyElementsOf(forbidden)
        assertThat(controllerParams.map { it.simpleName }).doesNotContainAnyElementsOf(forbidden)
    }

    @Test
    fun `offline settings view model only sees local stores and never http deepseek or coach api`() {
        val forbidden = setOf(
            "DeepSeekCoachLivreEngine",
            "DeepSeekLivreClient",
            "CoachLivreCloudClient",
            "CoachApi",
            "HttpCoachApi",
            "CoachLivreCloudActivation",
        )
        val params = CoachOfflineViewModel::class.java.constructors.flatMap { it.parameterTypes.toList() }

        assertThat(params.map { it.simpleName }).doesNotContainAnyElementsOf(forbidden)
    }

    @Test
    fun `build config exposes only proxy url and token never the deepseek api key`() {
        val fields = BuildConfig::class.java.declaredFields.map { it.name }

        assertThat(fields).contains("COACH_PROXY_URL", "COACH_PROXY_TOKEN", "COACH_LOCAL_ROUTING")
        assertThat(fields).doesNotContain("DEEPSEEK_API_KEY")
    }
}
