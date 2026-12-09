package com.meucoach.core.data.coach

/**
 * Tiers e capability da IA local (ADR 0084, PRD_IA_LOCAL §6.2).
 *
 * Puro e testável: a leitura do sistema (RAM, storage, ABI) vive na borda
 * (`DeviceCoachCapabilitySource` no app); a decisão vive aqui.
 */
enum class CoachRuntimeTier {
    OFF,
    NANO,
    SMALL_MODEL,
    LARGE_MODEL,
}

/** Estado do Gemini Nano sem depender do ML Kit (a dependência real chega no L2). */
sealed interface CoachNanoStatus {
    data class Available(val tokenLimit: Int) : CoachNanoStatus

    data object Downloadable : CoachNanoStatus

    data class Unavailable(val reason: String) : CoachNanoStatus
}

/** Provedor do estado do Nano; o L2 injeta a leitura real via ML Kit. */
interface CoachNanoStatusProvider {
    suspend fun status(): CoachNanoStatus
}

data class CoachDeviceCapability(
    val tier: CoachRuntimeTier,
    val totalRamBytes: Long,
    val freeStorageBytes: Long,
    val isArm64: Boolean,
    val isLowRamDevice: Boolean,
    val nanoStatus: CoachNanoStatus?,
    val modelId: String?,
    val modelBytes: Long?,
    /**
     * True only when the installed model passed the L4 structured-analysis
     * eval (Gemma 4 E2B). A LARGE device with the 1B model keeps ANALYSIS and
     * APPLY on the proxy instead of accepting a weak local narrative.
     */
    val structuredAnalysis: Boolean = false,
)

interface CoachCapabilitySource {
    suspend fun evaluate(): CoachDeviceCapability
}

/** Entrada da decisão de tier (evita LongParameterList; os valores vêm da borda). */
data class CoachTierInputs(
    val userEnabled: Boolean,
    val totalRamBytes: Long,
    val freeStorageBytes: Long,
    val isArm64: Boolean,
    val isLowRamDevice: Boolean,
    val nano: CoachNanoStatus?,
    val localInstalled: Boolean,
    val modelId: String?,
    val modelBytes: Long?,
    val structuredAnalysis: Boolean = false,
)

/** Regras de tier por ordem de avaliação (PRD_IA_LOCAL §6.2, piso LARGE em 10 GB). */
object CoachTierPolicy {
    const val LARGE_RAM_BYTES = 10_000_000_000L
    const val LARGE_STORAGE_BYTES = 4_000_000_000L
    const val SMALL_RAM_BYTES = 6_000_000_000L
    const val SMALL_STORAGE_BYTES = 2_000_000_000L

    fun evaluate(inputs: CoachTierInputs): CoachDeviceCapability {
        // Once installed, the model already occupies its bytes on disk. The
        // storage floor is about hosting it (plus runtime scratch), so the
        // installed model counts toward the budget instead of turning the
        // tier OFF right after a successful download on a small device.
        val storageBudget = inputs.freeStorageBytes +
            if (inputs.localInstalled) (inputs.modelBytes ?: 0L) else 0L
        val tier = when {
            !inputs.userEnabled -> CoachRuntimeTier.OFF

            inputs.nano is CoachNanoStatus.Available -> CoachRuntimeTier.NANO

            !inputs.localInstalled -> CoachRuntimeTier.OFF

            !inputs.isArm64 || inputs.isLowRamDevice -> CoachRuntimeTier.OFF

            inputs.totalRamBytes >= LARGE_RAM_BYTES &&
                storageBudget >= LARGE_STORAGE_BYTES ->
                CoachRuntimeTier.LARGE_MODEL

            inputs.totalRamBytes >= SMALL_RAM_BYTES &&
                storageBudget >= SMALL_STORAGE_BYTES ->
                CoachRuntimeTier.SMALL_MODEL

            else -> CoachRuntimeTier.OFF
        }
        return CoachDeviceCapability(
            tier = tier,
            totalRamBytes = inputs.totalRamBytes,
            freeStorageBytes = inputs.freeStorageBytes,
            isArm64 = inputs.isArm64,
            isLowRamDevice = inputs.isLowRamDevice,
            nanoStatus = inputs.nano,
            modelId = inputs.modelId,
            modelBytes = inputs.modelBytes,
            structuredAnalysis = inputs.structuredAnalysis && tier == CoachRuntimeTier.LARGE_MODEL,
        )
    }
}
