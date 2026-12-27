package com.meucoach.app.coach

/**
 * Build-time cloud proxy presence for the Coach Livre UI (ADR 0099 DP-19).
 * Only exposes a boolean: the proxy URL/token values are never copied into
 * state, logs or UI copy.
 */
data class CoachLivreCloudConfig(val proxyConfigured: Boolean)
