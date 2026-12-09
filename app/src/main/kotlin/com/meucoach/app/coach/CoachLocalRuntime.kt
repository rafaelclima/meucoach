package com.meucoach.app.coach

/** Process-wide handle to the local runtime, used by the settings screen on delete. */
interface CoachLocalRuntime {
    suspend fun warmUp()

    fun close()
}
