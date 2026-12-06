package com.meucoach.app.ui.today

import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.HeatSignal
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.readiness.DailyMetricsReadinessBuilder
import com.meucoach.core.domain.readiness.ReadinessResult
import com.meucoach.core.model.DailyCheckIn
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.HeatLevel
import com.meucoach.core.model.ReadinessLevel
import com.meucoach.core.model.WeatherHeat
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.LocalDate

/**
 * The "Por quê?" sheet exposes the values behind the heat adjustment without
 * inventing numbers when the provenance is partial or legacy.
 */
class TodayExplanationHeatTest {
    private val today = LocalDate.of(2026, 12, 6)

    @Test
    fun `forecast heat shows the applied temperature and dew point`() {
        val explanation = explanation(
            heat = HeatSignal.forecast(
                level = WeatherHeat.HOT,
                validAtEpochSec = 1_796_000_000,
                fetchedAtEpochSec = 1_795_996_400,
                temperatureC = 31.4,
                dewPointC = 23.2,
            ),
        )

        assertThat(explanation.usedData)
            .contains("Calor previsto (Open-Meteo) · 31 °C, orvalho 23 °C")
    }

    @Test
    fun `a partial forecast never turns a missing value into zero`() {
        val explanation = explanation(
            heat = HeatSignal.forecast(
                level = WeatherHeat.HOT,
                validAtEpochSec = 1_796_000_000,
                fetchedAtEpochSec = 1_795_996_400,
                temperatureC = 31.0,
            ),
        )

        assertThat(explanation.usedData).contains("Calor previsto (Open-Meteo) · 31 °C")
        assertThat(explanation.usedData).noneMatch { it.contains("orvalho") }
    }

    @Test
    fun `a forecast without values keeps the source only`() {
        val explanation = explanation(
            heat = HeatSignal.forecast(
                level = WeatherHeat.HOT,
                validAtEpochSec = 1_796_000_000,
                fetchedAtEpochSec = 1_795_996_400,
            ),
        )

        assertThat(explanation.usedData).contains("Calor previsto (Open-Meteo)")
    }

    @Test
    fun `self-report has no measured temperature`() {
        val explanation = explanation(
            checkIn = DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
            heat = HeatSignal.selfReport(HeatLevel.HOT),
        )

        assertThat(explanation.usedData).contains("Calor informado no check-in")
        assertThat(explanation.usedData).noneMatch { it.contains("°C") }
    }

    @Test
    fun `legacy prescription keeps the old label`() {
        val explanation = explanation(
            checkIn = DailyCheckIn(
                today,
                sleepQuality = 4,
                fatigue = 2,
                soreness = 1,
                stress = 2,
                heatLevel = HeatLevel.HOT,
            ),
            heat = null,
        )

        assertThat(explanation.usedData).contains("Calor informado")
    }

    private fun explanation(checkIn: DailyCheckIn? = null, heat: HeatSignal?): TodayExplanationUi = buildExplanation(
        checkIn = checkIn,
        inputs = DailyMetricsReadinessBuilder.build(emptyList(), today),
        result = readiness(),
        prescription = prescription(heat),
        load = null,
    )

    private fun readiness() = ReadinessResult(
        score = 80,
        level = ReadinessLevel.GREEN,
        confidence = DataConfidence.MEDIUM,
        components = emptyMap(),
        missing = emptySet(),
        flags = emptySet(),
    )

    private fun prescription(heat: HeatSignal?) = DailyPrescription(
        date = today,
        plannedSessionId = "2026-12-06-2026-12-06",
        plannedType = WorkoutType.LONG,
        plannedTitle = "Corrida mais longa",
        plannedDurationMin = 30,
        prescribedType = WorkoutType.LONG,
        title = "Corrida mais longa",
        prescribedDurationMin = 30,
        targets = PrescriptionTargets(primary = TargetKind.RPE),
        adjustment = PrescriptionAdjustment.KEEP,
        rationale = "Plano mantido.",
        ruleIds = listOf("R-ZONE-01", "R-PLAN-07"),
        evidenceIds = listOf("EV-ELY-2007"),
        confidence = DataConfidence.MEDIUM,
        engineVersion = "daily-prescription-v10",
        inputsHash = "hash",
        appliedHeat = heat,
    )
}
