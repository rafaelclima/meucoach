package com.meucoach.core.coach.contract

/**
 * One Coach Livre tool in the pass-1 planner schema (ADR 0097 §2.3, CL-03).
 *
 * [parameters] are the argument field names exactly as validated by
 * `core:domain/coach/chat` into the gateway queries of CL-02 — the planner
 * schema and the typed queries must never drift apart (tested in both
 * modules). [required] is the subset that must be present.
 */
data class CoachLivreToolSpec(
    val name: String,
    val description: String,
    val parameters: List<String>,
    val required: List<String> = emptyList(),
)

/**
 * The 15 read-only tools of the Coach Livre (D-08/D-09: no write tool exists)
 * with short pt-BR descriptions. Descriptions stay short on purpose: the
 * CL-01 spike measured the verbose tool-calling declarations at ~1.609
 * tokens; in the two-pass design only pass 1 pays for this schema, and the
 * speaker (pass 2) never receives it.
 */
object CoachLivreTools {
    val ALL: List<CoachLivreToolSpec> = listOf(
        CoachLivreToolSpec(
            "get_profile",
            "Perfil: nome, meta, experiência, disponibilidade, cidade/fuso, limiares, zonas, VDOT, " +
                "estágio Começo. Ausente é null.",
            emptyList(),
        ),
        CoachLivreToolSpec(
            "search_activities",
            "Busca atividades por período, esporte e modalidade, recentes primeiro. Apagadas são excluídas.",
            listOf("from", "to", "sport", "modality", "limit", "cursor"),
        ),
        CoachLivreToolSpec(
            "get_activity",
            "Detalhe: workoutGrade, nota de aderência ao plano do dia (1–5 estrelas) " +
                "calculada pelo motor determinístico; não é desempenho nem satisfação do usuário; " +
                "stars nulo = sem nota (motivo em notGradedReason).",
            listOf("activityId"),
            listOf("activityId"),
        ),
        CoachLivreToolSpec(
            "get_activity_series",
            "Série agregada por km ou 5 min: pace, FC e cadência por bucket. Sem lat/lon.",
            listOf("activityId", "bucket", "limit", "cursor"),
            listOf("activityId"),
        ),
        CoachLivreToolSpec(
            "get_health",
            "Saúde diária, mais recentes primeiro: check-in (sono, fadiga, dor, estresse, " +
                "doença/lesão, calor), sono, FC repouso, HRV e SpO2. Ausente é null, nunca 0.",
            listOf("from", "to", "limit", "cursor"),
        ),
        CoachLivreToolSpec(
            "get_training_state",
            "Prontidão, carga, zonas e confiança pelas calculadoras do app, com regra/evidência quando houver.",
            listOf("date"),
        ),
        CoachLivreToolSpec(
            "get_plan",
            "Plano da semana (segunda-feira) e prescrição do dia, com alvos, estrutura e regra/evidência.",
            listOf("weekStart", "date"),
            listOf("weekStart"),
        ),
        CoachLivreToolSpec(
            "get_training_history",
            "Execuções e revisões do plano: o que foi feito e os diffs com motivo.",
            listOf("from", "to", "limit", "cursor"),
        ),
        CoachLivreToolSpec(
            "get_races",
            "Provas planejadas, concluídas e canceladas: metros, meta, projeção e previsão.",
            listOf("status", "limit", "cursor"),
        ),
        CoachLivreToolSpec(
            "get_progress",
            "Revisões semanais e progresso: volume, intensidade e aderência, mesmos números de Tendências.",
            listOf("weeks"),
        ),
        CoachLivreToolSpec(
            "get_weather",
            "Clima em cache local por data. Sem chave de localização precisa.",
            listOf("from", "to", "limit", "cursor"),
        ),
        CoachLivreToolSpec(
            "get_chat_history",
            "Turnos antigos da conversa por período ou termo buscado.",
            listOf("from", "to", "searchText", "limit", "cursor"),
        ),
        CoachLivreToolSpec(
            "get_knowledge",
            "Guia do app: conceito por tópico (vdot, acwr, taper, zonas, recuperação), com força e limites.",
            listOf("topic"),
            listOf("topic"),
        ),
        CoachLivreToolSpec(
            "get_app_state",
            "Estado resumido do app: modelo local, última sincronização/importação. " +
                "Sem caminhos nem IDs de dispositivo.",
            emptyList(),
        ),
        CoachLivreToolSpec(
            "calculate",
            "Conta de corrida: pace, tempo, distância ou metade do tempo (kind). Use para qualquer conta.",
            listOf("kind", "paceSecPerKm", "distanceM", "timeSec"),
            listOf("kind"),
        ),
    )

    fun byName(name: String): CoachLivreToolSpec? = ALL.firstOrNull { it.name == name }

    /**
     * Bounded numeric parameters carry their validator range in the grammar
     * itself (gateway limit 1..20; progress weeks 1..20), and enum parameters
     * carry their valid values (mirroring the validated query enums; a
     * domain test guards the drift), so constrained decoding cannot emit a
     * value the typed query would discard whole. Every other parameter
     * stays untyped (`{}`): the validator remains the authority for types
     * and dates. Bounds carry no "type" key (compact); enums carry
     * `"type":"string"` — without it the grammar still let the planner emit
     * a non-string enum value the validator discarded (CL-09 eval r5).
     * ContextWindowPlannerTest pins the rendered ceiling.
     */
    private fun parameterSchema(parameter: String): String = when (parameter) {
        "limit", "weeks" -> """{"minimum":1,"maximum":20}"""

        "sport" -> enumSchema(listOf("RUNNING", "TREADMILL", "WALKING", "OTHER"))

        "modality" -> enumSchema(listOf("OUTDOOR", "TREADMILL", "UNKNOWN"))

        "status" -> enumSchema(listOf("PLANNED", "COMPLETED", "CANCELLED", "NO_SHOW"))

        "bucket" -> enumSchema(listOf("KM", "FIVE_MINUTES"))

        "kind" -> enumSchema(
            listOf(
                "PACE_FROM_TIME_DISTANCE",
                "TIME_FROM_PACE_DISTANCE",
                "DISTANCE_FROM_PACE_TIME",
                "HALF_TIME",
            ),
        )

        else -> "{}"
    }

    private fun enumSchema(values: List<String>): String =
        values.joinToString(",") { quote(it) }.let { """{"type":"string","enum":[$it]}""" }

    /**
     * Compact pass-1 schema sent with [CoachLivrePrompts.PLANNER_SYSTEM]:
     * tool names, short descriptions and argument names — deliberately far
     * shorter than the verbose CL-01 tool-calling declarations (~1.609
     * tokens), and paid only by pass 1. Dependency-free JSON building, like
     * the legacy schemas (no JSON library in the APK).
     */
    fun plannerSchemaJson(): String = buildString {
        append("""{"type":"object","properties":{"calls":{"type":"array","items":""")
        append("""{"type":"object","properties":{"tool":{"type":"string","enum":[""")
        append(ALL.joinToString(",") { quote(it.name) })
        append("]},\"arguments\":{\"type\":\"object\",\"properties\":{")
        ALL.forEachIndexed { index, tool ->
            if (index > 0) append(",")
            append(quote(tool.name))
            append(":{\"description\":")
            append(quote(tool.description))
            append(",\"parameters\":{\"type\":\"object\",\"properties\":{")
            append(
                tool.parameters.joinToString(",") { parameter ->
                    quote(parameter) + ":" + parameterSchema(parameter)
                },
            )
            append("},\"required\":[")
            append(tool.required.joinToString(",") { quote(it) })
            append("]}}")
        }
        append("""}}},"required":["tool","arguments"]}}},"required":["calls"]}""")
    }

    private fun quote(value: String): String = buildString {
        append('"')
        value.forEach { character ->
            when (character) {
                '"' -> append("\\\"")

                '\\' -> append("\\\\")

                '\n' -> append("\\n")

                '\r' -> append("\\r")

                '\t' -> append("\\t")

                else -> {
                    if (character < ' ') {
                        append("\\u")
                        append(character.code.toString(16).padStart(4, '0'))
                    } else {
                        append(character)
                    }
                }
            }
        }
        append('"')
    }

    private val cloudEnumValues: Map<String, List<String>> = mapOf(
        "sport" to listOf("RUNNING", "TREADMILL", "WALKING", "OTHER"),
        "modality" to listOf("OUTDOOR", "TREADMILL", "UNKNOWN"),
        "status" to listOf("PLANNED", "COMPLETED", "CANCELLED", "NO_SHOW"),
        "bucket" to listOf("KM", "FIVE_MINUTES"),
        "kind" to listOf(
            "PACE_FROM_TIME_DISTANCE",
            "TIME_FROM_PACE_DISTANCE",
            "DISTANCE_FROM_PACE_TIME",
            "HALF_TIME",
        ),
    )

    /**
     * Full JSON Schema of the 15 read-only tools for native function calling
     * (DeepSeek Chat Completions `tools` format, ADR 0099 DP-07). Every
     * parameters object carries `additionalProperties:false`; `strict` is
     * deliberately absent (optional tool fields were not redesigned for
     * strict beta). Compact dependency-free JSON, like the local planner
     * schema; types/enums/bounds mirror [CoachLivreToolSpec] and the final
     * authority stays `CoachToolArguments` in `core:domain` (anti-drift
     * tested there).
     */
    fun cloudToolsJson(): String = buildString {
        append('[')
        ALL.forEachIndexed { index, tool ->
            if (index > 0) append(',')
            append("""{"type":"function","function":{"name":""")
            append(quote(tool.name))
            append(""","description":""")
            append(quote(tool.description))
            append(""","parameters":{"type":"object","properties":{""")
            tool.parameters.forEachIndexed { parameterIndex, parameter ->
                if (parameterIndex > 0) append(',')
                append(quote(parameter))
                append(':')
                append(cloudParameterSchema(parameter))
            }
            append("},\"additionalProperties\":false")
            if (tool.required.isNotEmpty()) {
                append(",\"required\":[")
                append(tool.required.joinToString(",") { quote(it) })
                append(']')
            }
            append("}}}")
        }
        append(']')
    }

    private fun cloudParameterSchema(parameter: String): String {
        cloudEnumValues[parameter]?.let { values ->
            val description = when (parameter) {
                "kind" -> "Tipo de conta de corrida."
                "sport" -> "Esporte da atividade; omita se não pedido."
                "modality" -> "Modalidade; omita se a pergunta não pediu."
                "status" -> "Status da prova."
                else -> "Bucket da série."
            }
            return buildString {
                append("""{"type":"string","enum":[""")
                append(values.joinToString(",") { quote(it) })
                append("""],"description":""")
                append(quote(description))
                append('}')
            }
        }
        return when (parameter) {
            "limit", "weeks" -> {
                val description = if (parameter == "limit") {
                    "Limite de itens (1 a 20)."
                } else {
                    "Semanas de progresso (1 a 20)."
                }
                """{"type":"integer","minimum":1,"maximum":20,"description":${quote(description)}}"""
            }

            "from", "to", "date" -> stringCloudSchema("Data local no formato yyyy-MM-dd.")

            "weekStart" -> stringCloudSchema("Segunda-feira da semana no formato yyyy-MM-dd.")

            "activityId" -> stringCloudSchema(
                "ID da atividade obtido em search_activities ou get_training_history; nunca invente.",
            )

            "cursor" -> stringCloudSchema("Cursor opaco da página anterior.")

            "searchText" -> stringCloudSchema("Termo de busca no histórico de conversa.")

            "topic" -> stringCloudSchema("Tópico do guia do app (ex.: vdot, acwr, taper, zonas, recuperação).")

            "paceSecPerKm" -> integerCloudSchema("Pace em segundos por quilômetro.")

            "timeSec" -> integerCloudSchema("Tempo em segundos.")

            "distanceM" -> """{"type":"number","description":${quote("Distância em metros.")}}"""

            else -> """{"type":"string"}"""
        }
    }

    private fun stringCloudSchema(description: String): String =
        """{"type":"string","description":${quote(description)}}"""

    private fun integerCloudSchema(description: String): String =
        """{"type":"integer","description":${quote(description)}}"""
}
