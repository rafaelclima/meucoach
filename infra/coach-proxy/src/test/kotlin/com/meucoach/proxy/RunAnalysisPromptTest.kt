package com.meucoach.proxy

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class RunAnalysisPromptTest {
    private fun system(
        payload: String,
        kind: String = "free-answer",
        body: String = buildOpenRouterBody("some-model:free", kind, payload),
    ): String = Json.parseToJsonElement(body)
        .jsonObject["messages"]!!.jsonArray[0]
        .jsonObject["content"]!!.jsonPrimitive.content

    @Test
    fun `analysis mode uses its own prompt instead of the chat dossier`() {
        val analysis = system("""{"mode":"ANALYSIS","intent":"ANALYZE_LAST_RUN"}""")
        val chat = system("""{"mode":"CHAT","intent":"ASK_WEEK"}""")

        assertNotEquals(chat, analysis)
        assertTrue(analysis.contains("factsUsed"), "analysis must declare the packs it cites")
        assertTrue(analysis.contains("`facts`"), "analysis must read the fact packs")
    }

    @Test
    fun `analysis prompt enforces the engine authority and the red line`() {
        val prompt = system("""{"mode":"ANALYSIS"}""")

        assertTrue(prompt.contains("ALVO"), "must label targets")
        assertTrue(prompt.contains("EXECUTADO"), "must label executed values")
        assertTrue(prompt.contains("SÓ os fatos"), "must answer only from cited facts")
        assertTrue(prompt.contains("ADJUST_WEEK"), "adjustments must use the existing replan action")
        assertTrue(prompt.contains("não prescreva treino novo"), "must never prescribe")
        assertTrue(prompt.contains("não altere o plano"), "must never change the plan")
        assertTrue(prompt.contains("2.500"), "must cap the answer")
        assertTrue(prompt.contains("450 por seção"), "must leave room below the validator ceiling")
        assertTrue(prompt.contains("O que foi bem"), "must use the three section titles")
        assertTrue(prompt.contains("O que observar"), "must use the three section titles")
        assertTrue(prompt.contains("Como aplicar"), "must use the three section titles")
    }

    @Test
    fun `analysis prompt keeps the shared safety boundaries`() {
        val prompt = system("""{"mode":"ANALYSIS"}""")

        assertTrue(prompt.contains("diagnóstico"), "must forbid diagnosis")
        assertTrue(prompt.contains("nutrição"), "must forbid nutrition")
        assertTrue(prompt.contains("musculação"), "must forbid strength training")
        assertTrue(prompt.contains("códigos internos"), "must forbid engine codes")
        assertTrue(prompt.contains("Não prometa memória"), "must not promise memory")
        assertTrue(prompt.contains("sem culpa"), "must keep the guilt-free voice")
    }

    @Test
    fun `chat and missing mode keep the existing free-answer prompt`() {
        val chat = system("""{"intent":"ASK_WEEK"}""")
        val explicitChat = system("""{"mode":"CHAT","intent":"ASK_WEEK"}""")

        assertTrue(chat.contains("dossiê"), "legacy payload stays on the chat prompt")
        assertEquals(chat, explicitChat)
    }

    @Test
    fun `deepseek analysis body uses the same run analysis prompt`() {
        val body = buildDeepSeekBody(
            model = "deepseek-flash",
            kind = "free-answer",
            payload = """{"mode":"ANALYSIS"}""",
        )
        val prompt = system("""{"mode":"ANALYSIS"}""", body = body)

        assertTrue(prompt.contains("factsUsed"))
        assertTrue(prompt.contains("O que foi bem"))
    }

    @Test
    fun `mode parsing is defensive and case insensitive`() {
        assertEquals("ANALYSIS", payloadMode("""{"mode":"analysis"}"""))
        assertEquals(null, payloadMode("not-json"))
        assertEquals(null, payloadMode("{}"))
    }
}
