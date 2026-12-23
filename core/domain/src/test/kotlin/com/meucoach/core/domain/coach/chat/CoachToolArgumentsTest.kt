package com.meucoach.core.domain.coach.chat

import com.meucoach.core.coach.contract.CoachLivreTools
import com.meucoach.core.domain.coach.gateway.CalculateKind
import com.meucoach.core.domain.coach.gateway.SeriesBucket
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.RaceStatus
import com.meucoach.core.model.Sport
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class CoachToolArgumentsTest {

    private fun valid(tool: String, args: Map<String, Any?> = emptyMap()): CoachToolCall =
        (CoachToolArguments.validate(tool, args) as CoachToolValidation.Valid).call

    private fun invalid(tool: String, args: Map<String, Any?>): List<String> =
        (CoachToolArguments.validate(tool, args) as CoachToolValidation.Invalid).errors

    @Test
    fun `every contract tool validates with its minimal arguments`() {
        CoachLivreTools.ALL.forEach { spec ->
            val args = minimalArgs(spec.name)
            val result = CoachToolArguments.validate(spec.name, args)
            assertThat(result).isInstanceOf(CoachToolValidation.Valid::class.java)
        }
    }

    @Test
    fun `typed queries carry the validated values`() {
        val search = valid(
            "search_activities",
            mapOf(
                "from" to "2026-12-01",
                "to" to "2026-12-23",
                "sport" to "RUNNING",
                "modality" to "TREADMILL",
                "limit" to 10,
                "cursor" to "10",
            ),
        ) as CoachToolCall.SearchActivities
        assertThat(search.query.sport).isEqualTo(Sport.RUNNING)
        assertThat(search.query.modality).isEqualTo(ActivityModality.TREADMILL)
        assertThat(search.query.limit).isEqualTo(10)

        val races = valid("get_races", mapOf("status" to "PLANNED")) as CoachToolCall.GetRaces
        assertThat(races.query.status).isEqualTo(RaceStatus.PLANNED)

        val series = valid("get_activity_series", mapOf("activityId" to "a1")) as CoachToolCall.GetActivitySeries
        assertThat(series.query.bucket).isEqualTo(SeriesBucket.KM)

        val calc = valid(
            "calculate",
            mapOf("kind" to "TIME_FROM_PACE_DISTANCE", "paceSecPerKm" to 330, "distanceM" to 5000.0),
        ) as CoachToolCall.Calculate
        assertThat(calc.query.kind).isEqualTo(CalculateKind.TIME_FROM_PACE_DISTANCE)
        assertThat(calc.query.distanceM).isEqualTo(5000.0)
    }

    @Test
    fun `unknown tool and unknown field are structured errors not partial calls`() {
        assertThat(invalid("delete_all", emptyMap())).containsExactly("unknown tool")
        val errors = invalid("get_health", mapOf("lattitude" to "-5.8", "limit" to 5))
        assertThat(errors).containsExactly("unknown field: lattitude")
        assertThat(errors.joinToString()).doesNotContain("-5.8")
    }

    @Test
    fun `missing required field is an error`() {
        assertThat(invalid("get_activity", emptyMap())).containsExactly("missing required field: activityId")
        assertThat(invalid("get_activity", mapOf("activityId" to null)))
            .containsExactly("missing required field: activityId")
        assertThat(invalid("get_plan", mapOf("date" to "2026-12-23")))
            .containsExactly("missing required field: weekStart")
    }

    @Test
    fun `wrong json types and bad enums are errors without echoed values`() {
        assertThat(invalid("get_health", mapOf("limit" to "five"))).isNotEmpty()
        assertThat(invalid("search_activities", mapOf("sport" to "swimming"))).isNotEmpty()
        assertThat(invalid("search_activities", mapOf("sport" to "swimming")).joinToString())
            .doesNotContain("swimming")
        assertThat(invalid("calculate", mapOf("kind" to "pace_from_time_distance"))).isNotEmpty()
        assertThat(invalid("get_health", mapOf("limit" to 2.5))).isNotEmpty()
    }

    @Test
    fun `dates must be iso local and ranges ordered`() {
        assertThat(invalid("get_health", mapOf("from" to "23/12/2026"))).isNotEmpty()
        assertThat(invalid("get_health", mapOf("from" to "2026-12-23T10:00:00Z"))).isNotEmpty()
        assertThat(invalid("get_health", mapOf("from" to "2026-12-23", "to" to "2026-12-01"))).isNotEmpty()
        assertThat(invalid("get_plan", mapOf("weekStart" to "2026-12-23"))).isNotEmpty()
    }

    @Test
    fun `pagination limits come from the gateway queries`() {
        assertThat(invalid("get_health", mapOf("limit" to 0))).isNotEmpty()
        assertThat(invalid("get_health", mapOf("limit" to 21))).isNotEmpty()
        assertThat(invalid("get_health", mapOf("cursor" to "-1"))).isNotEmpty()
        assertThat(invalid("get_chat_history", mapOf("searchText" to "x".repeat(101)))).isNotEmpty()
        assertThat(invalid("get_progress", mapOf("weeks" to 21))).isNotEmpty()
    }

    @Test
    fun `calculate requirements per kind are enforced`() {
        assertThat(invalid("calculate", mapOf("kind" to "HALF_TIME"))).isNotEmpty()
        assertThat(invalid("calculate", mapOf("kind" to "PACE_FROM_TIME_DISTANCE", "timeSec" to 1500))).isNotEmpty()
        val ok = valid("calculate", mapOf("kind" to "HALF_TIME", "timeSec" to 3600)) as CoachToolCall.Calculate
        assertThat(ok.query.timeSec).isEqualTo(3600)
    }

    @Test
    fun `explicit json null on optional field stays absent`() {
        val call = valid("get_health", mapOf("from" to null, "limit" to null)) as CoachToolCall.GetHealth
        assertThat(call.query.from).isNull()
        assertThat(call.query.limit).isEqualTo(5)
    }

    private fun minimalArgs(tool: String): Map<String, Any?> = when (tool) {
        "get_activity", "get_activity_series" -> mapOf("activityId" to "act-1")
        "get_plan" -> mapOf("weekStart" to "2026-12-21")
        "get_knowledge" -> mapOf("topic" to "vdot")
        "calculate" -> mapOf("kind" to "HALF_TIME", "timeSec" to 1800)
        else -> emptyMap()
    }
}
