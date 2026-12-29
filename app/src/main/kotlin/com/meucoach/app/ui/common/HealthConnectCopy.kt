package com.meucoach.app.ui.common

import com.meucoach.core.data.health.HealthConnectStatus
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SHORT_DATE = DateTimeFormatter.ofPattern("dd/MM", Locale.forLanguageTag("pt-BR"))

/**
 * One status vocabulary for the profile summary and the data screen. The user
 * sees the same words wherever Health Connect is mentioned, and the label
 * always says what to do next instead of only exposing the platform state.
 */
fun healthConnectStatusLabel(
    status: HealthConnectStatus,
    hasPermissions: Boolean,
    storedDays: Int = 0,
    compact: Boolean = false,
): String = when (status) {
    HealthConnectStatus.UNAVAILABLE -> "Indisponível neste aparelho"

    HealthConnectStatus.UPDATE_REQUIRED -> "Atualize o Health Connect"

    HealthConnectStatus.AVAILABLE -> when {
        !hasPermissions -> "Ainda não conectado"
        compact -> "Conectado"
        storedDays > 0 -> "Conectado · $storedDays dias"
        else -> "Conectado · sem dados ainda"
    }
}

/** One permission row of the daily Health Connect checklist (Saúde source card). */
data class HealthConnectPermissionRow(val key: String, val label: String, val granted: Boolean)

private const val GENERIC_PERMISSION_LABEL = "Permissão do Health Connect"

/**
 * Maps an opaque Health Connect permission string to its checklist label.
 * The platform strings come from `HealthPermission.getReadPermission` in
 * `HealthConnectDailySource` (`READ_SLEEP`, `READ_RESTING_HEART_RATE`,
 * `READ_HEART_RATE_VARIABILITY`, `READ_OXYGEN_SATURATION`); matching on the
 * suffix keeps short test doubles (`sleep`, `hrv`) working too. Exercise
 * permissions (`READ_EXERCISE`, `READ_DISTANCE`, `READ_HEART_RATE`) resolve
 * to their own labels. Unknown strings fall back to a generic label.
 */
fun healthConnectPermissionLabel(permission: String): String = healthConnectPermissionKey(permission)?.let { key ->
    (HEALTH_PERMISSION_LABELS + HEALTH_EXERCISE_PERMISSION_LABELS).first { it.first == key }.second
} ?: GENERIC_PERMISSION_LABEL

/**
 * Friendly pt-BR labels for a set of missing Health Connect permissions, in
 * canonical order (daily checklist first, then exercise), deduplicated by
 * metric. Unknown permissions collapse into one generic label at the end.
 * Sync messages use this so a partial sync names only what is still missing.
 */
fun healthPermissionLabels(permissions: Set<String>): List<String> {
    val keys = permissions.mapNotNull { healthConnectPermissionKey(it) }.toSet()
    val labels = (HEALTH_PERMISSION_LABELS + HEALTH_EXERCISE_PERMISSION_LABELS)
        .filter { (key, _) -> key in keys }
        .map { (_, label) -> label }
    val hasUnknown = permissions.any { healthConnectPermissionKey(it) == null }
    return if (hasUnknown) labels + GENERIC_PERMISSION_LABEL else labels
}

/**
 * The four daily permission rows in fixed order, granted when no string for
 * that metric is in [missingPermissions]. Permissions in neither set (short
 * test doubles) collapse into a single generic row, pending when missing.
 */
fun healthConnectPermissionRows(
    requiredPermissions: Set<String>,
    missingPermissions: Set<String>,
): List<HealthConnectPermissionRow> {
    val universe = requiredPermissions + missingPermissions
    val rows = HEALTH_PERMISSION_LABELS.map { (key, label) ->
        val granted = universe
            .filter { healthConnectPermissionKey(it) == key }
            .none { it in missingPermissions }
        HealthConnectPermissionRow(key = key, label = label, granted = granted)
    }
    val unknown = universe.filter { healthConnectPermissionKey(it) == null }
    return if (unknown.isEmpty()) {
        rows
    } else {
        rows + HealthConnectPermissionRow(
            key = "generic",
            label = GENERIC_PERMISSION_LABEL,
            granted = unknown.none { it in missingPermissions },
        )
    }
}

private val HEALTH_PERMISSION_LABELS = listOf(
    "sleep" to "Sono",
    "resting-heart-rate" to "FC de repouso",
    "hrv" to "Variabilidade cardíaca (HRV)",
    "spo2" to "Oxigenação (SpO₂)",
)

private val HEALTH_EXERCISE_PERMISSION_LABELS = listOf(
    "exercise" to "Exercício",
    "distance" to "Distância",
    "heart-rate" to "FC das corridas",
)

private fun healthConnectPermissionKey(permission: String): String? {
    val normalized = permission.uppercase(Locale.ROOT)
    return when {
        normalized.contains("SLEEP") -> "sleep"

        normalized.contains("RESTING") -> "resting-heart-rate"

        normalized.contains("VARIABILITY") || normalized == "HRV" -> "hrv"

        normalized.contains("OXYGEN") || normalized.contains("SPO2") -> "spo2"

        normalized.contains("EXERCISE") -> "exercise"

        normalized.contains("DISTANCE") -> "distance"

        // Exact "HR" stays the daily resting-heart-rate test double; any other
        // heart-rate string is the exercise permission (READ_HEART_RATE never
        // contains RESTING, which is matched first above).
        normalized == "HR" -> "resting-heart-rate"

        normalized.contains("HEART_RATE") || normalized.contains("HEART-RATE") ||
            normalized.contains("HEART RATE") -> "heart-rate"

        else -> null
    }
}

fun healthConnectLastSyncLabel(lastSyncedAt: Instant?, now: Instant, zone: ZoneId): String? =
    lastSyncedAt?.let { instant ->
        val elapsed = Duration.between(instant, now)
        when {
            elapsed.isNegative || elapsed < Duration.ofMinutes(1) -> "Atualizado agora"
            elapsed < Duration.ofHours(1) -> "Atualizado há ${elapsed.toMinutes()} min"
            elapsed < Duration.ofHours(24) -> "Atualizado há ${elapsed.toHours()} h"
            elapsed < Duration.ofHours(48) -> "Atualizado ontem"
            else -> "Atualizado em ${instant.atZone(zone).format(SHORT_DATE)}"
        }
    }

fun isHealthConnectConnected(status: HealthConnectStatus, hasPermissions: Boolean): Boolean =
    status == HealthConnectStatus.AVAILABLE && hasPermissions
