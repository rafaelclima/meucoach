package com.meucoach.core.data.weather

import com.meucoach.core.data.db.entity.WeatherSnapshotEntity
import com.meucoach.core.model.WeatherSnapshot
import com.meucoach.core.model.WeatherSource

internal fun WeatherSnapshotEntity.toModel(): WeatherSnapshot = WeatherSnapshot(
    locationKey = locationKey,
    validAtEpochSec = validAtEpochSec,
    fetchedAtEpochSec = fetchedAtEpochSec,
    temperatureC = temperatureC,
    dewPointC = dewPointC,
    apparentTemperatureC = apparentTemperatureC,
    relativeHumidityPct = relativeHumidityPct,
    precipitationProbabilityPct = precipitationProbabilityPct,
    weatherCode = weatherCode,
    windSpeedKph = windSpeedKph,
    source = WeatherSource.valueOf(source),
    timezone = timezone,
)

internal fun WeatherSnapshot.toEntity(): WeatherSnapshotEntity = WeatherSnapshotEntity(
    locationKey = locationKey,
    validAtEpochSec = validAtEpochSec,
    fetchedAtEpochSec = fetchedAtEpochSec,
    temperatureC = temperatureC,
    dewPointC = dewPointC,
    apparentTemperatureC = apparentTemperatureC,
    relativeHumidityPct = relativeHumidityPct,
    precipitationProbabilityPct = precipitationProbabilityPct,
    weatherCode = weatherCode,
    windSpeedKph = windSpeedKph,
    source = source.name,
    timezone = timezone,
)
