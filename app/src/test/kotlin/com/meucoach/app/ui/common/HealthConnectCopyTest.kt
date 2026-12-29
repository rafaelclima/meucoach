package com.meucoach.app.ui.common

import com.meucoach.core.data.health.HealthConnectStatus
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

class HealthConnectCopyTest {
    @Test
    fun `explains an unavailable device`() {
        assertThat(
            healthConnectStatusLabel(
                status = HealthConnectStatus.UNAVAILABLE,
                hasPermissions = false,
            ),
        ).isEqualTo("Indisponível neste aparelho")
    }

    @Test
    fun `asks for an update when the provider is outdated`() {
        assertThat(
            healthConnectStatusLabel(
                status = HealthConnectStatus.UPDATE_REQUIRED,
                hasPermissions = false,
            ),
        ).isEqualTo("Atualize o Health Connect")
    }

    @Test
    fun `distinguishes connected with and without data`() {
        assertThat(
            healthConnectStatusLabel(
                status = HealthConnectStatus.AVAILABLE,
                hasPermissions = true,
                storedDays = 0,
            ),
        ).isEqualTo("Conectado · sem dados ainda")

        assertThat(
            healthConnectStatusLabel(
                status = HealthConnectStatus.AVAILABLE,
                hasPermissions = true,
                storedDays = 42,
            ),
        ).isEqualTo("Conectado · 42 dias")
    }

    @Test
    fun `says the connection is missing before permissions`() {
        assertThat(
            healthConnectStatusLabel(
                status = HealthConnectStatus.AVAILABLE,
                hasPermissions = false,
                storedDays = 42,
            ),
        ).isEqualTo("Ainda não conectado")
    }

    @Test
    fun `formats the last read relative to now`() {
        val now = Instant.parse("2026-11-03T18:00:00Z")

        assertThat(healthConnectLastSyncLabel(now.minusSeconds(10), now, ZoneOffset.UTC)).isEqualTo("Atualizado agora")
        assertThat(healthConnectLastSyncLabel(now.minus(Duration.ofMinutes(12)), now, ZoneOffset.UTC))
            .isEqualTo("Atualizado há 12 min")
        assertThat(healthConnectLastSyncLabel(now.minus(Duration.ofHours(3)), now, ZoneOffset.UTC))
            .isEqualTo("Atualizado há 3 h")
        assertThat(healthConnectLastSyncLabel(now.minus(Duration.ofDays(1)), now, ZoneOffset.UTC))
            .isEqualTo("Atualizado ontem")
        assertThat(
            healthConnectLastSyncLabel(
                lastSyncedAt = now.minus(Duration.ofDays(8)),
                now = now,
                zone = ZoneOffset.UTC,
            ),
        ).isEqualTo("Atualizado em 26/10")
        assertThat(healthConnectLastSyncLabel(null, now, ZoneOffset.UTC)).isNull()
    }

    @Test
    fun `labels missing permissions in canonical order regardless of input order`() {
        assertThat(healthPermissionLabels(setOf("spo2", "sleep")))
            .containsExactly("Sono", "Oxigenação (SpO₂)")
        assertThat(healthPermissionLabels(setOf("android.permission.health.READ_OXYGEN_SATURATION")))
            .containsExactly("Oxigenação (SpO₂)")
        assertThat(healthPermissionLabels(emptySet<String>())).isEmpty()
    }

    @Test
    fun `deduplicates labels by metric`() {
        assertThat(
            healthPermissionLabels(
                setOf("hr", "android.permission.health.READ_RESTING_HEART_RATE"),
            ),
        ).containsExactly("FC de repouso")
    }

    @Test
    fun `labels exercise permissions separately from daily heart rate`() {
        assertThat(healthPermissionLabels(setOf("heart-rate"))).containsExactly("FC das corridas")
        assertThat(healthPermissionLabels(setOf("android.permission.health.READ_HEART_RATE")))
            .containsExactly("FC das corridas")
        assertThat(
            healthPermissionLabels(
                setOf(
                    "android.permission.health.READ_EXERCISE",
                    "android.permission.health.READ_DISTANCE",
                    "android.permission.health.READ_HEART_RATE",
                ),
            ),
        ).containsExactly("Exercício", "Distância", "FC das corridas")
    }

    @Test
    fun `unknown permissions collapse into the generic label`() {
        assertThat(healthPermissionLabels(setOf("something-else", "another-unknown")))
            .containsExactly("Permissão do Health Connect")
    }

    @Test
    fun `only counts as connected when permissions were granted`() {
        assertThat(isHealthConnectConnected(HealthConnectStatus.AVAILABLE, true)).isTrue()
        assertThat(isHealthConnectConnected(HealthConnectStatus.AVAILABLE, false)).isFalse()
        assertThat(isHealthConnectConnected(HealthConnectStatus.UNAVAILABLE, true)).isFalse()
    }
}
