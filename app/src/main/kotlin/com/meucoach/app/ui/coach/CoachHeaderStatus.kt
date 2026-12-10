package com.meucoach.app.ui.coach

/** Default route shown in the Coach header; the per-answer footer keeps the exact transport. */
enum class CoachTransport {
    LOCAL,
    CLOUD,
    PLAN_ONLY,
}

data class CoachHeaderStatus(
    val transport: CoachTransport = CoachTransport.PLAN_ONLY,
    val modelName: String? = null,
    val loading: Boolean = false,
) {
    val label: String
        get() = when {
            loading -> "Verificando…"

            transport == CoachTransport.LOCAL -> {
                modelName?.let { "No aparelho · $it" } ?: "No aparelho"
            }

            transport == CoachTransport.CLOUD -> "Na nuvem"

            else -> "Plano no aparelho"
        }
}
