package com.meucoach.app.coach

import com.meucoach.app.BuildConfig
import javax.inject.Inject

/**
 * Migration flag of the Coach Livre (ADR 0097 D-13, CL-05): the existing build
 * switch `COACH_LOCAL_ROUTING` decides whether the new conversation path is
 * active. Off returns to the legacy Coach/deterministic path untouched. The
 * class is open so JVM tests can exercise both sides with the same build.
 */
open class CoachLivreRouting @Inject constructor() {
    open val enabled: Boolean get() = BuildConfig.COACH_LOCAL_ROUTING
}
