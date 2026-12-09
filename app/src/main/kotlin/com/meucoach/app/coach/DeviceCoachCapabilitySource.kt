package com.meucoach.app.coach

import com.meucoach.core.data.coach.CoachCapabilitySource
import com.meucoach.core.data.coach.CoachDeviceCapability
import com.meucoach.core.data.coach.CoachNanoStatus
import com.meucoach.core.data.coach.CoachNanoStatusProvider
import com.meucoach.core.data.coach.CoachTierInputs
import com.meucoach.core.data.coach.CoachTierPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Capability real do aparelho (L1/L3, ADR 0084).
 *
 * Nano continua indisponível no release (sem ML Kit); o tier local vem do
 * `CoachModelStore` + do switch do usuário. Sem modelo instalado o tier é OFF e
 * o roteamento preserva o comportamento por proxy/determinístico.
 */
class DeviceCoachCapabilitySource @Inject constructor(
    private val nanoStatus: CoachNanoStatusProvider,
    private val modelStore: CoachModelStore,
    private val localSettings: CoachLocalSettings,
    private val deviceProbe: CoachDeviceProbe,
) : CoachCapabilitySource {

    override suspend fun evaluate(): CoachDeviceCapability = withContext(Dispatchers.IO) {
        val budget = deviceProbe.evaluate()
        val nano = runCatching { nanoStatus.status() }.getOrNull()
        val installed = runCatching { modelStore.installed() }.getOrNull()
        val model = installed?.id?.let(CoachModelCatalog::byId)
        CoachTierPolicy.evaluate(
            CoachTierInputs(
                userEnabled = localSettings.isEnabled(),
                totalRamBytes = budget.totalRamBytes,
                freeStorageBytes = budget.freeStorageBytes,
                isArm64 = budget.isArm64,
                isLowRamDevice = budget.isLowRamDevice,
                nano = nano,
                localInstalled = installed != null,
                modelId = installed?.id,
                modelBytes = installed?.bytes,
                structuredAnalysis = model?.structuredAnalysis == true,
            ),
        )
    }
}

/** L2 injeta a leitura real via ML Kit; até lá, Nano indisponível por construção. */
class L2PendingNanoStatusProvider @Inject constructor() : CoachNanoStatusProvider {
    override suspend fun status(): CoachNanoStatus =
        CoachNanoStatus.Unavailable("L2 pendente (probe L0: UNAVAILABLE no S24U)")
}
