package com.meucoach.proxy

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ApplyWorkoutPromptTest {
    private fun system(
        payload: String,
        kind: String = "free-answer",
        body: String = buildOpenRouterBody("some-model:free", kind, payload),
    ): String = Json.parseToJsonElement(body)
        .jsonObject["messages"]!!.jsonArray[0]
        .jsonObject["content"]!!.jsonPrimitive.content

    @Test
    fun `apply mode uses its own prompt`() {
        val apply = system("""{"mode":"APPLY","intent":"ASK_HOW_TO_RUN"}""")
        val analysis = system("""{"mode":"ANALYSIS","intent":"ANALYZE_LAST_RUN"}""")
        val chat = system("""{"mode":"CHAT","intent":"ASK_HOW_TO_RUN"}""")

        assertNotEquals(chat, apply)
        assertNotEquals(analysis, apply)
        assertTrue(apply.contains("factsUsed"), "apply must declare the packs it cites")
        assertTrue(apply.contains("`facts`"), "apply must read the fact packs")
        assertTrue(apply.contains("briefing"), "apply must explain today's briefing")
    }

    @Test
    fun `apply prompt keeps the engine authority and the taught structure`() {
        val prompt = system("""{"mode":"APPLY"}""")

        assertTrue(prompt.contains("ALVO"), "must label prescribed targets")
        assertTrue(prompt.contains("EXECUTADO"), "must label the executed reference")
        assertTrue(prompt.contains("SÓ os fatos"), "must answer only from cited facts")
        assertTrue(prompt.contains("Não crie treino"), "must never create a workout")
        assertTrue(prompt.contains("bloco"), "must never create a block")
        assertTrue(prompt.contains("ADJUST_WEEK"), "adjustments use the existing replan action")
        assertTrue(prompt.contains("2.500"), "must cap the answer")
        assertTrue(prompt.contains("Como executar"), "must use the first section title")
        assertTrue(prompt.contains("O que observar"), "must use the second section title")
        assertTrue(prompt.contains("Se apertar"), "must use the third section title")
    }

    @Test
    fun `apply prompt keeps the shared safety boundaries`() {
        val prompt = system("""{"mode":"APPLY"}""")

        assertTrue(prompt.contains("diagnóstico"), "must forbid diagnosis")
        assertTrue(prompt.contains("nutrição"), "must forbid nutrition")
        assertTrue(prompt.contains("musculação"), "must forbid strength training")
        assertTrue(prompt.contains("códigos internos"), "must forbid engine codes")
        assertTrue(prompt.contains("Não prometa memória"), "must not promise memory")
        assertTrue(prompt.contains("sem culpa"), "must keep the guilt-free voice")
    }

    @Test
    fun `apply prompt avoids naming symptoms so the validator keeps the narrative`() {
        val prompt = system("""{"mode":"APPLY"}""")

        assertTrue(prompt.contains("sem nomear sintoma"), "must tell the model not to name symptoms")
        assertTrue(prompt.contains("avaliação profissional"), "must phrase the referral without the barred word")
    }

    @Test
    fun `deepseek apply body uses the apply prompt`() {
        val body = buildDeepSeekBody(
            model = "deepseek-flash",
            kind = "free-answer",
            payload = """{"mode":"APPLY"}""",
        )
        val prompt = system("""{"mode":"APPLY"}""", body = body)

        assertTrue(prompt.contains("factsUsed"))
        assertTrue(prompt.contains("Se apertar"))
    }

    @Test
    fun `analysis and chat modes are untouched`() {
        val analysis = system("""{"mode":"ANALYSIS"}""")
        val chat = system("""{"mode":"CHAT"}""")

        assertTrue(analysis.contains("O que foi bem"))
        assertTrue(analysis.contains("O que observar"))
        assertTrue(analysis.contains("Como aplicar"))
        assertTrue(chat.contains("dossiê"))
    }

    @Test
    fun `mode parsing recognizes apply`() {
        assertEquals("APPLY", payloadMode("""{"mode":"apply"}"""))
    }
}
