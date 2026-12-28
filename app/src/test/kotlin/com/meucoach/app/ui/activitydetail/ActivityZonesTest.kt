package com.meucoach.app.ui.activitydetail

import com.meucoach.core.domain.zones.HrZoneDistribution
import com.meucoach.core.domain.zones.HrZoneDuration
import com.meucoach.core.model.HeartRateZone
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class ActivityZonesTest {
    @Test
    fun `uses the canonical design-system labels`() {
        assertThat(HeartRateZone.entries.map(::zoneLabel)).containsExactly(
            "Recuperação",
            "Base",
            "Moderado",
            "Limiar",
            "VO2max",
        )
    }

    @Test
    fun `describes partial coverage on the elapsed time`() {
        val distribution = distribution(z2 = 120, z3 = 60, totalSec = 180, elapsedSec = 1_800)

        assertThat(zonesCoverageText(distribution))
            .isEqualTo(
                "Com FC em 3:00 de 30:00 (10%). Os percentuais usam só o tempo com FC.",
            )
    }

    @Test
    fun `rounds coverage percent`() {
        val distribution = distribution(z2 = 60, totalSec = 60, elapsedSec = 1_800)

        assertThat(zonesCoverageText(distribution)).startsWith("Com FC em 1:00 de 30:00 (3%).")
    }

    @Test
    fun `summarizes only zones with recorded time in the bar description`() {
        val distribution = distribution(z2 = 120, z3 = 60, totalSec = 180, elapsedSec = 1_800)

        assertThat(zonesBarDescription(distribution))
            .isEqualTo("Distribuição por zona: Z2 67%, Z3 33%.")
    }

    @Test
    fun `bar description covers all five zones when all have time`() {
        val distribution = HrZoneDistribution(
            zones = HeartRateZone.entries.map { zone -> HrZoneDuration(zone, 60) },
            totalSec = 300,
            elapsedSec = 300,
        )

        assertThat(zonesBarDescription(distribution))
            .isEqualTo("Distribuição por zona: Z1 20%, Z2 20%, Z3 20%, Z4 20%, Z5 20%.")
    }

    private fun distribution(
        z1: Int = 0,
        z2: Int = 0,
        z3: Int = 0,
        z4: Int = 0,
        z5: Int = 0,
        totalSec: Int,
        elapsedSec: Int,
    ): HrZoneDistribution = HrZoneDistribution(
        zones = listOf(
            HrZoneDuration(HeartRateZone.Z1, z1),
            HrZoneDuration(HeartRateZone.Z2, z2),
            HrZoneDuration(HeartRateZone.Z3, z3),
            HrZoneDuration(HeartRateZone.Z4, z4),
            HrZoneDuration(HeartRateZone.Z5, z5),
        ),
        totalSec = totalSec,
        elapsedSec = elapsedSec,
    )
}
