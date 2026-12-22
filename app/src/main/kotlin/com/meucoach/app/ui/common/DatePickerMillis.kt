package com.meucoach.app.ui.common

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Material 3 DatePicker exposes `selectedDateMillis` as the start of the picked
 * day in UTC. The form stores a local [LocalDate], so both directions stay on
 * UTC midnight and never pass through the device time zone.
 */
internal fun LocalDate.toDatePickerUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun datePickerUtcMillisToLocalDate(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
