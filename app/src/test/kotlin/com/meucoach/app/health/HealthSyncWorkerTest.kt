package com.meucoach.app.health

import androidx.work.ListenableWorker
import com.meucoach.core.data.health.HealthSyncResult
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.LocalDate

/**
 * The worker itself delegates to [healthSyncWorkResult]; a null from
 * `syncIfStale` (fresh success or failure backoff) must settle as success
 * without ever running the unconditional full sync.
 */
class HealthSyncWorkerTest {
    @Test
    fun `fresh or backed-off syncIfStale result settles as success`() {
        assertThat(healthSyncWorkResult(null))
            .isInstanceOf(ListenableWorker.Result.Success::class.java)
    }

    @Test
    fun `error without missing permissions keeps the retry classification`() {
        val result = healthSyncWorkResult(
            syncResult(error = "Falha de leitura.", missingPermissions = emptySet()),
        )

        assertThat(result).isInstanceOf(ListenableWorker.Result.Retry::class.java)
    }

    @Test
    fun `error with missing permissions settles as success`() {
        val result = healthSyncWorkResult(
            syncResult(error = "Health Connect indisponível.", missingPermissions = setOf("sleep")),
        )

        assertThat(result).isInstanceOf(ListenableWorker.Result.Success::class.java)
    }

    @Test
    fun `successful sync settles as success`() {
        assertThat(healthSyncWorkResult(syncResult(error = null, missingPermissions = emptySet())))
            .isInstanceOf(ListenableWorker.Result.Success::class.java)
    }

    private fun syncResult(error: String?, missingPermissions: Set<String>) = HealthSyncResult(
        importedDays = 0,
        missingPermissions = missingPermissions,
        error = error,
        from = LocalDate.of(2026, 10, 30),
        to = LocalDate.of(2026, 10, 30),
        incremental = false,
    )
}
