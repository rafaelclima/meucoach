package com.meucoach.core.data.coach

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class CoachTierPolicyTest {

    private fun inputs(
        userEnabled: Boolean = true,
        totalRamBytes: Long = 11_350_576_000L,
        freeStorageBytes: Long = 53_000_000_000L,
        isArm64: Boolean = true,
        isLowRamDevice: Boolean = false,
        nano: CoachNanoStatus? = null,
        localInstalled: Boolean = true,
        modelBytes: Long? = null,
        structuredAnalysis: Boolean = false,
    ) = CoachTierInputs(
        userEnabled = userEnabled,
        totalRamBytes = totalRamBytes,
        freeStorageBytes = freeStorageBytes,
        isArm64 = isArm64,
        isLowRamDevice = isLowRamDevice,
        nano = nano,
        localInstalled = localInstalled,
        modelId = null,
        modelBytes = modelBytes,
        structuredAnalysis = structuredAnalysis,
    )

    @Test
    fun `s24 ultra medido cai no LARGE com piso de 10 GB`() {
        assertThat(CoachTierPolicy.evaluate(inputs()).tier).isEqualTo(CoachRuntimeTier.LARGE_MODEL)
    }

    @Test
    fun `analise estruturada so vale no tier LARGE`() {
        assertThat(
            CoachTierPolicy.evaluate(inputs(structuredAnalysis = true)).structuredAnalysis,
        ).isTrue()
        assertThat(
            CoachTierPolicy.evaluate(
                inputs(totalRamBytes = 7_000_000_000L, structuredAnalysis = true),
            ).structuredAnalysis,
        ).isFalse()
        assertThat(CoachTierPolicy.evaluate(inputs(structuredAnalysis = false)).structuredAnalysis)
            .isFalse()
    }

    @Test
    fun `nano disponivel vence a RAM`() {
        val cap = CoachTierPolicy.evaluate(
            inputs(
                totalRamBytes = 4_000_000_000L,
                nano = CoachNanoStatus.Available(tokenLimit = 4096),
            ),
        )
        assertThat(cap.tier).isEqualTo(CoachRuntimeTier.NANO)
    }

    @Test
    fun `sem engine instalada o tier e OFF`() {
        val cap = CoachTierPolicy.evaluate(inputs(localInstalled = false))
        assertThat(cap.tier).isEqualTo(CoachRuntimeTier.OFF)
    }

    @Test
    fun `usuario desligou e OFF`() {
        val cap = CoachTierPolicy.evaluate(inputs(userEnabled = false))
        assertThat(cap.tier).isEqualTo(CoachRuntimeTier.OFF)
    }

    @Test
    fun `6 GB com espaco cai no SMALL`() {
        val cap = CoachTierPolicy.evaluate(
            inputs(totalRamBytes = 7_000_000_000L, freeStorageBytes = 3_000_000_000L),
        )
        assertThat(cap.tier).isEqualTo(CoachRuntimeTier.SMALL_MODEL)
    }

    @Test
    fun `sem espaco livre e OFF`() {
        val cap = CoachTierPolicy.evaluate(inputs(freeStorageBytes = 1_000_000_000L))
        assertThat(cap.tier).isEqualTo(CoachRuntimeTier.OFF)
    }

    @Test
    fun `modelo instalado conta no orcamento de espaco`() {
        val cap = CoachTierPolicy.evaluate(
            inputs(
                totalRamBytes = 7_000_000_000L,
                freeStorageBytes = 1_500_000_000L,
                modelBytes = 600_000_000L,
            ),
        )
        assertThat(cap.tier).isEqualTo(CoachRuntimeTier.SMALL_MODEL)
    }

    @Test
    fun `sem arm64 e OFF`() {
        val cap = CoachTierPolicy.evaluate(inputs(isArm64 = false))
        assertThat(cap.tier).isEqualTo(CoachRuntimeTier.OFF)
    }

    @Test
    fun `low ram e OFF`() {
        val cap = CoachTierPolicy.evaluate(inputs(isLowRamDevice = true))
        assertThat(cap.tier).isEqualTo(CoachRuntimeTier.OFF)
    }
}
