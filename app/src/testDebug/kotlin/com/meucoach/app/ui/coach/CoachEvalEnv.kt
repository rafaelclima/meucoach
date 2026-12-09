package com.meucoach.app.ui.coach

import com.meucoach.core.data.coach.HttpCoachApi
import java.io.File

/** Opt-in proxy configuration for the debug-only eval tests. */
internal object CoachEvalEnv {
    fun token(): String? {
        val direct = System.getenv("COACH_EVAL_TOKEN")?.trim()?.takeIf { it.isNotEmpty() }
        if (direct != null) return direct
        val file = System.getenv("COACH_EVAL_TOKEN_FILE")?.takeIf { it.isNotBlank() } ?: return null
        return File(file).takeIf { it.isFile }?.readText()?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun only(): Set<String>? = System.getenv("COACH_EVAL_ONLY")
        ?.split(',')
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
        ?.toSet()

    fun proxy(token: String): HttpCoachApi = HttpCoachApi(
        baseUrl = System.getenv("COACH_EVAL_URL")
            ?.takeIf { it.isNotBlank() }
            ?: "https://meucoach-api.hojeafestaenossa.site",
        token = token,
        freeAnswerTimeoutMs = 25_000,
    )
}
