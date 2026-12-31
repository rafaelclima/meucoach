package com.meucoach.app.coach

import com.meucoach.app.coach.litert.LocalCoachMetrics

/** Process-wide handle to the local runtime, used by the settings screen on delete. */
interface CoachLocalRuntime {
    /** Metrics of the last generation; null when the transport has none. */
    val lastMetrics: LocalCoachMetrics?
        get() = null

    suspend fun warmUp()

    suspend fun close()
}
