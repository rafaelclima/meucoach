package com.meucoach.app.coach

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local Coach preferences that share one lifecycle: the AI consent and the
 * new-run analysis state. Grouping them keeps the ViewModel constructor small
 * without mixing preference storage into the read-only sources.
 */
@Singleton
class CoachPreferences @Inject constructor(val consent: CoachConsentStore, val newRuns: CoachNewRunStore)
