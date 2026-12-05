package com.meucoach.core.domain.prescription

import com.meucoach.core.model.HeatLevel
import com.meucoach.core.model.WeatherHeat
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test

class HeatSignalTest {
    private val validAt = 1_790_000_000L
    private val fetchedAt = validAt - 3_600L

    @Test
    fun `none is the absence of a signal`() {
        val signal = HeatSignal.NONE

        assertThat(signal.level).isEqualTo(WeatherHeat.NONE)
        assertThat(signal.source).isEqualTo(HeatSource.NONE)
        assertThat(signal.appliesHeat).isFalse()
        assertThat(signal.effectiveLevel).isEqualTo(HeatLevel.NONE)
        assertThat(signal.validAtEpochSec).isNull()
    }

    @Test
    fun `a self-report maps the check-in level without forecast provenance`() {
        val hot = HeatSignal.selfReport(HeatLevel.HOT)
        val none = HeatSignal.selfReport(HeatLevel.NONE)

        assertThat(hot.level).isEqualTo(WeatherHeat.HOT)
        assertThat(hot.source).isEqualTo(HeatSource.SELF_REPORT)
        assertThat(hot.effectiveLevel).isEqualTo(HeatLevel.HOT)
        assertThat(hot.validAtEpochSec).isNull()
        assertThat(none.level).isEqualTo(WeatherHeat.NONE)
        assertThat(none.source).isEqualTo(HeatSource.SELF_REPORT)
        assertThat(none.effectiveLevel).isEqualTo(HeatLevel.NONE)
    }

    @Test
    fun `a forecast carries its hour and values`() {
        val signal = HeatSignal.forecast(
            level = WeatherHeat.HOT,
            validAtEpochSec = validAt,
            fetchedAtEpochSec = fetchedAt,
            temperatureC = 31.0,
            dewPointC = 23.0,
        )

        assertThat(signal.source).isEqualTo(HeatSource.FORECAST)
        assertThat(signal.appliesHeat).isTrue()
        assertThat(signal.validAtEpochSec).isEqualTo(validAt)
        assertThat(signal.fetchedAtEpochSec).isEqualTo(fetchedAt)
        assertThat(signal.temperatureC).isEqualTo(31.0)
        assertThat(signal.dewPointC).isEqualTo(23.0)
    }

    @Test
    fun `unknown is represented but never reaches the engine`() {
        val unknown = HeatSignal.forecast(WeatherHeat.UNKNOWN, validAt, fetchedAt)

        assertThat(unknown.appliesHeat).isFalse()
        assertThat(unknown.effectiveLevel).isEqualTo(HeatLevel.NONE)
    }

    @Test
    fun `self-report wins when the athlete says it is hot`() {
        val resolved = HeatPolicy.resolve(
            selfReport = HeatLevel.HOT,
            forecast = HeatSignal.forecast(WeatherHeat.NONE, validAt, fetchedAt),
        )

        assertThat(resolved.source).isEqualTo(HeatSource.SELF_REPORT)
        assertThat(resolved.level).isEqualTo(WeatherHeat.HOT)
    }

    @Test
    fun `self-report none beats a hot forecast`() {
        val resolved = HeatPolicy.resolve(
            selfReport = HeatLevel.NONE,
            forecast = HeatSignal.forecast(WeatherHeat.HOT, validAt, fetchedAt, 31.0, 23.0),
        )

        assertThat(resolved.source).isEqualTo(HeatSource.SELF_REPORT)
        assertThat(resolved.level).isEqualTo(WeatherHeat.NONE)
        assertThat(resolved.appliesHeat).isFalse()
    }

    @Test
    fun `without a check-in the hot forecast fills the signal`() {
        val forecast = HeatSignal.forecast(WeatherHeat.HOT, validAt, fetchedAt, 31.0, 23.0)

        val resolved = HeatPolicy.resolve(selfReport = null, forecast = forecast)

        assertThat(resolved).isEqualTo(forecast)
        assertThat(resolved.source).isEqualTo(HeatSource.FORECAST)
        assertThat(resolved.appliesHeat).isTrue()
    }

    @Test
    fun `an unknown forecast becomes no signal`() {
        val resolved = HeatPolicy.resolve(
            selfReport = null,
            forecast = HeatSignal.forecast(WeatherHeat.UNKNOWN, validAt, fetchedAt),
        )

        assertThat(resolved).isEqualTo(HeatSignal.NONE)
    }

    @Test
    fun `a treadmill override suppresses the outdoor forecast`() {
        val forecast = HeatSignal.forecast(WeatherHeat.HOT, validAt, fetchedAt, 31.0, 23.0)

        val resolved = HeatPolicy.resolve(selfReport = null, forecast = forecast, treadmill = true)

        assertThat(resolved).isEqualTo(HeatSignal.NONE)
    }

    @Test
    fun `a saved check-in still wins over the treadmill override`() {
        val resolved = HeatPolicy.resolve(
            selfReport = HeatLevel.HOT,
            forecast = HeatSignal.forecast(WeatherHeat.HOT, validAt, fetchedAt, 31.0, 23.0),
            treadmill = true,
        )

        assertThat(resolved.source).isEqualTo(HeatSource.SELF_REPORT)
        assertThat(resolved.level).isEqualTo(WeatherHeat.HOT)
    }

    @Test
    fun `treadmill with a non-hot forecast stays without a signal`() {
        val resolved = HeatPolicy.resolve(
            selfReport = null,
            forecast = HeatSignal.forecast(WeatherHeat.NONE, validAt, fetchedAt, 22.0, 12.0),
            treadmill = true,
        )

        assertThat(resolved).isEqualTo(HeatSignal.NONE)
    }

    @Test
    fun `without check-in or forecast there is no signal`() {
        assertThat(HeatPolicy.resolve(selfReport = null, forecast = null)).isEqualTo(HeatSignal.NONE)
    }

    @Test
    fun `invalid provenance is rejected`() {
        assertThatThrownBy { HeatSignal(level = WeatherHeat.HOT, source = HeatSource.NONE) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy {
            HeatSignal(level = WeatherHeat.NONE, source = HeatSource.NONE, temperatureC = 31.0)
        }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { HeatSignal(level = WeatherHeat.UNKNOWN, source = HeatSource.SELF_REPORT) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { HeatSignal(level = WeatherHeat.HOT, source = HeatSource.FORECAST) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy {
            HeatSignal.forecast(WeatherHeat.HOT, validAtEpochSec = -1, fetchedAtEpochSec = fetchedAt)
        }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy {
            HeatSignal.forecast(WeatherHeat.HOT, validAt, fetchedAt, temperatureC = Double.NaN)
        }.isInstanceOf(IllegalArgumentException::class.java)
    }
}
