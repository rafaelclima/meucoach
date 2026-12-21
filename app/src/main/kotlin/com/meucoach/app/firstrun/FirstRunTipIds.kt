package com.meucoach.app.firstrun

/** Stable ids for one-time first-run tips. */
object FirstRunTipIds {
    const val CHECK_IN = "first-win-checkin"

    /** Keeps the legacy key so an already-dismissed tip never reappears. */
    const val FIRST_IMPORT = "first-import"
    const val RUN_DETAIL_STORY = "run-detail-story"
    const val HEALTH_CONNECTED = "health-connected"
    const val COACH_FIRST_OPEN = "coach-first-open"
    const val CALIBRATION_HINT = "calibration-hint"
}
