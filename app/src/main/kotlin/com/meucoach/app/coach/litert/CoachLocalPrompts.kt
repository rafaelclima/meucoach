package com.meucoach.app.coach.litert

import com.meucoach.core.domain.coach.CoachAnswerMode
import com.meucoach.core.domain.coach.CoachFreeAnswerPrompt
import com.meucoach.core.domain.coach.CoachPrompt
import com.meucoach.core.domain.coach.CoachReviewPrompt
import org.json.JSONArray
import org.json.JSONObject

/**
 * Prompt and JSON Schema built locally for the LiteRT-LM transport (L3).
 *
 * The same contract as the proxy is requested (`title`, `body`, `bullets`; 3–4
 * sections and `factsUsed` for ANALYSIS/APPLY), so the existing
 * `CoachResponseValidator` remains the only authority. The shared
 * `core:coach-contract` module is the L4 step; this object is deliberately
 * small and has no Android dependency.
 */
object CoachLocalPrompts {
    const val CHAT_MAX_OUTPUT_TOKENS = 512
    const val ANALYSIS_MAX_OUTPUT_TOKENS = 1_200

    private const val SYSTEM_BASE =
        "Você é o MeuCoach, um treinador de corrida para iniciantes e intermediários. " +
            "Responda em português do Brasil, com linguagem simples e acolhedora. " +
            "Use apenas os fatos fornecidos. Nunca invente número, pace, frequência cardíaca, " +
            "carga, volume, VDOT ou ACWR; se um dado não estiver nos fatos, não escreva. " +
            "Nunca prescreva treino novo, nunca troque treinos e nunca dê diagnóstico, " +
            "orientação de nutrição, musculação ou emagrecimento. " +
            "Nunca escreva códigos internos (R-..., EV-..., MAIÚSCULAS_COM_UNDERSCORE). " +
            "O motor é a autoridade: explique o que ele já decidiu."

    fun explain(prompt: CoachPrompt): LocalCoachRequest {
        val user = buildString {
            appendLine("PEDIDO: explique a semana de treino para o atleta.")
            appendLine("SEMANA: ${prompt.weeklyMinutes} min planejados.")
            prompt.executedMinutes?.let { appendLine("EXECUTADO: $it min.") }
            prompt.adherenceRatio?.let { appendLine("ADESÃO: ${(it * 100).toInt()}%.") }
            appendLine("SESSÕES:")
            prompt.sessions.forEach { session ->
                append("- ${session.date}: ${session.type}")
                session.durationMin?.let { append(" · $it min") }
                appendLine(" · ${session.status}")
            }
            appendLine("MOTIVO DO MOTOR: ${prompt.rationale}")
            appendLine("REGRAS: ${prompt.ruleIds.joinToString(", ")}")
            appendLine("CONFIANÇA: ${prompt.confidence}")
            append(TASK_CHAT)
        }
        return chatRequest(user)
    }

    fun review(prompt: CoachReviewPrompt): LocalCoachRequest {
        val user = buildString {
            appendLine("PEDIDO: faça a revisão da semana fechada.")
            appendLine("PERÍODO: ${prompt.weekStart} a ${prompt.weekEnd} (${prompt.status}).")
            prompt.adherence?.let {
                appendLine(
                    "ADESÃO: ${it.done} de ${it.planned} treinos" +
                        (it.percent?.let { percent -> " ($percent%)" } ?: ""),
                )
            }
            prompt.volume?.let {
                appendLine(
                    "VOLUME: planejado ${it.plannedMin ?: "-"} min, executado ${it.executedMin ?: "-"} min" +
                        (it.percentOfPlan?.let { percent -> " ($percent%)" } ?: ""),
                )
            }
            prompt.quality?.let { appendLine("QUALIDADE: ${it.kept} de ${it.planned} mantidos.") }
            prompt.readiness?.let {
                appendLine(
                    "PRONTIDÃO: ${it.measuredDays} dias medidos, média ${it.averageScore ?: "-"}, " +
                        "${it.redDays} dias vermelhos.",
                )
            }
            prompt.sleep?.let {
                appendLine(
                    "SONO: ${it.measuredNights} noites medidas, média ${it.averageMinutes ?: "-"} min, " +
                        "${it.shortNights} noites curtas.",
                )
            }
            prompt.intensity?.let {
                appendLine("INTENSIDADE: ${it.easyPercent}% fácil em ${it.sessions} treinos.")
            }
            if (prompt.observations.isNotEmpty()) {
                appendLine("OBSERVAÇÕES DO MOTOR: ${prompt.observations.joinToString("; ")}")
            }
            appendLine("REGRAS: ${prompt.ruleIds.joinToString(", ")}")
            appendLine("CONFIANÇA: ${prompt.confidence}")
            append(TASK_CHAT)
        }
        return chatRequest(user)
    }

    fun freeAnswer(prompt: CoachFreeAnswerPrompt): LocalCoachRequest {
        val user = buildString {
            appendLine("MODO: ${prompt.mode.name}.")
            appendLine("CONTEXTO DO MOTOR: ${prompt.engineContext}")
            prompt.question?.let { appendLine("PERGUNTA DO ATLETA: $it") }
            if (prompt.facts.isNotEmpty()) {
                appendLine("FATOS (use só estes e cite os IDs em factsUsed):")
                prompt.facts.forEach { fact ->
                    appendLine("[${fact.id}] ${fact.text}")
                    appendLine(
                        "  números: minutos=${fact.numbers.minutes.sorted()}, " +
                            "percentuais=${fact.numbers.percents.sorted()}, " +
                            "distâncias=${fact.numbers.distancesKm.sorted()}, " +
                            "contagens=${fact.numbers.counts.sorted()}",
                    )
                }
            }
            appendLine(
                "NÚMEROS PERMITIDOS: minutos=${prompt.allowedMinutes.sorted()}, " +
                    "percentuais=${prompt.allowedPercents.sorted()}, " +
                    "distâncias=${prompt.allowedDistancesKm.sorted()}, " +
                    "contagens=${prompt.allowedCounts.sorted()}.",
            )
            if (prompt.recentTurns.isNotEmpty()) {
                appendLine("CONVERSA DE HOJE:")
                prompt.recentTurns.forEach { turn ->
                    val speaker = if (turn.speaker.name == "YOU") "ATLETA" else "COACH"
                    appendLine("$speaker: ${turn.text}")
                }
            }
            if (prompt.mode == CoachAnswerMode.CHAT) {
                append(TASK_CHAT)
            } else {
                append(TASK_ANALYSIS)
            }
        }
        return LocalCoachRequest(
            systemInstruction = SYSTEM_BASE,
            userPrompt = user,
            jsonSchema = if (prompt.mode == CoachAnswerMode.CHAT) {
                chatSchema()
            } else {
                analysisSchema(prompt.facts.map { it.id })
            },
            maxOutputTokens = if (prompt.mode == CoachAnswerMode.CHAT) {
                CHAT_MAX_OUTPUT_TOKENS
            } else {
                ANALYSIS_MAX_OUTPUT_TOKENS
            },
        )
    }

    private fun chatRequest(user: String): LocalCoachRequest = LocalCoachRequest(
        systemInstruction = SYSTEM_BASE,
        userPrompt = user,
        jsonSchema = chatSchema(),
        maxOutputTokens = CHAT_MAX_OUTPUT_TOKENS,
    )

    private fun chatSchema(): String = JSONObject()
        .put("type", "object")
        .put(
            "properties",
            JSONObject()
                .put("title", JSONObject().put("type", "string"))
                .put("body", JSONObject().put("type", "string"))
                .put(
                    "bullets",
                    JSONObject()
                        .put("type", "array")
                        .put("maxItems", 3)
                        .put("items", JSONObject().put("type", "string")),
                ),
        )
        .put("required", JSONArray().put("title").put("body"))
        .toString()

    private fun analysisSchema(factIds: List<String>): String = JSONObject()
        .put("type", "object")
        .put(
            "properties",
            JSONObject()
                .put("title", JSONObject().put("type", "string"))
                .put("body", JSONObject().put("type", "string"))
                .put(
                    "sections",
                    JSONObject()
                        .put("type", "array")
                        .put("minItems", 3)
                        .put("maxItems", 4)
                        .put(
                            "items",
                            JSONObject()
                                .put("type", "object")
                                .put(
                                    "properties",
                                    JSONObject()
                                        .put("heading", JSONObject().put("type", "string"))
                                        .put("text", JSONObject().put("type", "string")),
                                )
                                .put("required", JSONArray().put("heading").put("text")),
                        ),
                )
                .put(
                    "factsUsed",
                    JSONObject()
                        .put("type", "array")
                        .put("minItems", if (factIds.isEmpty()) 0 else 1)
                        .put("items", JSONObject().put("type", "string").put("enum", JSONArray(factIds))),
                ),
        )
        .put(
            "required",
            JSONArray().put("title").put("body").put("sections").put("factsUsed"),
        )
        .toString()

    private const val TASK_CHAT =
        "TAREFA: responda em JSON com título curto, corpo de até 2 parágrafos e no máximo 3 bullets. " +
            "Não escreva fora do JSON."

    private const val TASK_ANALYSIS =
        "TAREFA: responda em JSON com título, corpo, 3 ou 4 seções (heading e text, cada text até 600 " +
            "caracteres) e factsUsed com os IDs dos fatos usados. Só cite números desses fatos. " +
            "Não escreva fora do JSON."
}
