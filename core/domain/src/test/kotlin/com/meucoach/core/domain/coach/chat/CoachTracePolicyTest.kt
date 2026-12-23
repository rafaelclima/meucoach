package com.meucoach.core.domain.coach.chat

import com.meucoach.core.domain.coach.gateway.GatewayMeta
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatIllegalArgumentException
import org.junit.Test

class CoachTracePolicyTest {

    private fun call(tool: String, args: Map<String, Any?> = emptyMap()): CoachToolCall =
        (CoachToolArguments.validate(tool, args) as CoachToolValidation.Valid).call

    @Test
    fun `trace carries tool count and month bucket only`() {
        val health = call("get_health", mapOf("from" to "2026-12-01", "to" to "2026-12-23"))
        val entry = CoachTracePolicy.entry(health, GatewayMeta(count = 7))
        assertThat(entry.tool).isEqualTo("get_health")
        assertThat(entry.count).isEqualTo(7)
        assertThat(entry.periodBucket).isEqualTo("2026-12")
    }

    @Test
    fun `plan weekstart and training state date bucket by month`() {
        val plan = call("get_plan", mapOf("weekStart" to "2026-12-21"))
        assertThat(CoachTracePolicy.entry(plan, GatewayMeta(1)).periodBucket).isEqualTo("2026-12")
        val state = call("get_training_state", mapOf("date" to "2026-11-05"))
        assertThat(CoachTracePolicy.entry(state, GatewayMeta(1)).periodBucket).isEqualTo("2026-11")
    }

    @Test
    fun `undated queries trace a null bucket never a fabricated period`() {
        val profile = call("get_profile")
        assertThat(CoachTracePolicy.entry(profile, GatewayMeta(1)).periodBucket).isNull()
        val races = call("get_races", mapOf("status" to "PLANNED"))
        assertThat(CoachTracePolicy.entry(races, GatewayMeta(2)).periodBucket).isNull()
    }

    @Test
    fun `search text activity id and topic never enter the trace json`() {
        val chat = call(
            "get_chat_history",
            mapOf("from" to "2026-12-01", "searchText" to "minha prova secreta"),
        )
        val activity = call("get_activity", mapOf("activityId" to "act-secreta-123"))
        val knowledge = call("get_knowledge", mapOf("topic" to "vdot pessoal"))
        val json = CoachTracePolicy.toJson(
            CoachTracePolicy.entries(
                listOf(
                    chat to GatewayMeta(count = 2),
                    activity to GatewayMeta(count = 1),
                    knowledge to GatewayMeta(count = 3),
                ),
            ),
        )
        assertThat(json).doesNotContain("minha prova secreta", "act-secreta-123", "vdot pessoal", "searchText")
        assertThat(json).contains("\"tool\":\"get_chat_history\"", "\"count\":2", "\"period\":\"2026-12\"")
    }

    @Test
    fun `json shape is closed with explicit null period`() {
        val json = CoachTracePolicy.toJson(listOf(CoachTraceEntry("get_profile", 1, null)))
        assertThat(json).isEqualTo("[{\"tool\":\"get_profile\",\"count\":1,\"period\":null}]")
        assertThat(CoachTracePolicy.toJson(emptyList())).isEqualTo("[]")
    }

    @Test
    fun `truncated meta keeps its count and the bucket`() {
        val search = call("search_activities", mapOf("from" to "2026-01-15"))
        val entry = CoachTracePolicy.entry(
            search,
            GatewayMeta(count = 20, truncated = true, nextCursor = "20"),
        )
        assertThat(entry.count).isEqualTo(20)
        assertThat(entry.periodBucket).isEqualTo("2026-01")
    }

    @Test
    fun `trace entry rejects counts and buckets outside the closed shape`() {
        assertThatIllegalArgumentException().isThrownBy { CoachTraceEntry("get_health", -1) }
        assertThatIllegalArgumentException().isThrownBy { CoachTraceEntry("get_health", 0, "2026-12-01") }
        assertThatIllegalArgumentException().isThrownBy { CoachTraceEntry("get_health", 0, "dezembro") }
    }
}
