package com.meucoach.core.domain.coach

/**
 * Where one validated Coach narrative came from (ADR 0084 D13/L5).
 *
 * [transport] is `local` when the response was generated on the device and
 * `proxy` when it came from the Coach proxy. [model] is the local model id
 * when known; remote/legacy rows stay `null`. The UI shows this only after
 * the response passed the shared validator, so the badge describes a real
 * answered turn, not an attempted one.
 */
data class CoachProvenance(val transport: String, val model: String? = null) {
    val isLocal: Boolean get() = transport == TRANSPORT_LOCAL

    companion object {
        const val TRANSPORT_LOCAL = "local"
        const val TRANSPORT_PROXY = "proxy"
    }
}
