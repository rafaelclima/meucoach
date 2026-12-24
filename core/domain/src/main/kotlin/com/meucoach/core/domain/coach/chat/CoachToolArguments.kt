package com.meucoach.core.domain.coach.chat

import com.meucoach.core.coach.contract.CoachLivreTools
import com.meucoach.core.domain.coach.gateway.ActivityQuery
import com.meucoach.core.domain.coach.gateway.ActivitySeriesQuery
import com.meucoach.core.domain.coach.gateway.AppStateQuery
import com.meucoach.core.domain.coach.gateway.CalculateKind
import com.meucoach.core.domain.coach.gateway.CalculateQuery
import com.meucoach.core.domain.coach.gateway.ChatHistoryQuery
import com.meucoach.core.domain.coach.gateway.GatewayPagination
import com.meucoach.core.domain.coach.gateway.HealthQuery
import com.meucoach.core.domain.coach.gateway.KnowledgeQuery
import com.meucoach.core.domain.coach.gateway.PlanQuery
import com.meucoach.core.domain.coach.gateway.ProfileQuery
import com.meucoach.core.domain.coach.gateway.ProgressQuery
import com.meucoach.core.domain.coach.gateway.RacesQuery
import com.meucoach.core.domain.coach.gateway.SearchActivitiesQuery
import com.meucoach.core.domain.coach.gateway.SeriesBucket
import com.meucoach.core.domain.coach.gateway.TrainingHistoryQuery
import com.meucoach.core.domain.coach.gateway.TrainingStateQuery
import com.meucoach.core.domain.coach.gateway.WeatherQuery
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.RaceStatus
import com.meucoach.core.model.Sport
import kotlin.enums.enumEntries

/**
 * One validated read-only call of the Coach Livre (ADR 0097 §2.3): the
 * typed gateway query behind each of the 15 tools. No write variant exists.
 */
sealed interface CoachToolCall {
    val tool: String

    data class GetProfile(val query: ProfileQuery = ProfileQuery()) : CoachToolCall {
        override val tool: String = "get_profile"
    }

    data class SearchActivities(val query: SearchActivitiesQuery) : CoachToolCall {
        override val tool: String = "search_activities"
    }

    data class GetActivity(val query: ActivityQuery) : CoachToolCall {
        override val tool: String = "get_activity"
    }

    data class GetActivitySeries(val query: ActivitySeriesQuery) : CoachToolCall {
        override val tool: String = "get_activity_series"
    }

    data class GetHealth(val query: HealthQuery) : CoachToolCall {
        override val tool: String = "get_health"
    }

    data class GetTrainingState(val query: TrainingStateQuery = TrainingStateQuery()) : CoachToolCall {
        override val tool: String = "get_training_state"
    }

    data class GetPlan(val query: PlanQuery) : CoachToolCall {
        override val tool: String = "get_plan"
    }

    data class GetTrainingHistory(val query: TrainingHistoryQuery) : CoachToolCall {
        override val tool: String = "get_training_history"
    }

    data class GetRaces(val query: RacesQuery) : CoachToolCall {
        override val tool: String = "get_races"
    }

    data class GetProgress(val query: ProgressQuery = ProgressQuery()) : CoachToolCall {
        override val tool: String = "get_progress"
    }

    data class GetWeather(val query: WeatherQuery) : CoachToolCall {
        override val tool: String = "get_weather"
    }

    data class GetChatHistory(val query: ChatHistoryQuery) : CoachToolCall {
        override val tool: String = "get_chat_history"
    }

    data class GetKnowledge(val query: KnowledgeQuery) : CoachToolCall {
        override val tool: String = "get_knowledge"
    }

    data class GetAppState(val query: AppStateQuery = AppStateQuery()) : CoachToolCall {
        override val tool: String = "get_app_state"
    }

    data class Calculate(val query: CalculateQuery) : CoachToolCall {
        override val tool: String = "calculate"
    }
}

/** Structured validation outcome: a partial call is never produced. */
sealed interface CoachToolValidation {
    data class Valid(val call: CoachToolCall) : CoachToolValidation

    /** Field-named errors only; raw argument values never appear in them. */
    data class Invalid(val errors: List<String>) : CoachToolValidation
}

/**
 * Validates planner arguments (already parsed from JSON by the engine)
 * into typed gateway queries (CL-03). Unknown tool or field, wrong JSON
 * type, bad enum/date or out-of-range limit is a structured error and the
 * call is discarded whole — an invalid argument never becomes a silent
 * partial query. Nothing here logs arguments or results.
 */
object CoachToolArguments {

    fun validate(tool: String, arguments: Map<String, Any?>): CoachToolValidation {
        val spec = CoachLivreTools.byName(tool) ?: return CoachToolValidation.Invalid(listOf("unknown tool"))
        val errors = mutableListOf<String>()
        arguments.keys.filter { it !in spec.parameters }.forEach { field ->
            errors += "unknown field: $field"
        }
        spec.required.filter { arguments[it] == null }.forEach { field ->
            errors += "missing required field: $field"
        }
        if (errors.isNotEmpty()) return CoachToolValidation.Invalid(errors)
        return try {
            CoachToolValidation.Valid(build(tool, arguments))
        } catch (error: IllegalArgumentException) {
            CoachToolValidation.Invalid(listOf(error.message.orEmpty().ifBlank { "invalid arguments" }))
        }
    }

    private fun build(tool: String, args: Map<String, Any?>): CoachToolCall = when (tool) {
        "get_profile" -> CoachToolCall.GetProfile()

        "search_activities" -> CoachToolCall.SearchActivities(
            SearchActivitiesQuery(
                from = str(args, "from"),
                to = str(args, "to"),
                sport = enumOrNull<Sport>(args, "sport"),
                modality = enumOrNull<ActivityModality>(args, "modality"),
                limit = intOrDefault(args, "limit"),
                cursor = str(args, "cursor"),
            ),
        )

        "get_activity" -> CoachToolCall.GetActivity(ActivityQuery(reqStr(args, "activityId")))

        "get_activity_series" -> CoachToolCall.GetActivitySeries(
            ActivitySeriesQuery(
                activityId = reqStr(args, "activityId"),
                bucket = enumOrNull<SeriesBucket>(args, "bucket") ?: SeriesBucket.KM,
                limit = intOrDefault(args, "limit"),
                cursor = str(args, "cursor"),
            ),
        )

        "get_health" -> CoachToolCall.GetHealth(
            HealthQuery(
                from = str(args, "from"),
                to = str(args, "to"),
                limit = intOrDefault(args, "limit"),
                cursor = str(args, "cursor"),
            ),
        )

        "get_training_state" -> CoachToolCall.GetTrainingState(TrainingStateQuery(date = str(args, "date")))

        "get_plan" -> CoachToolCall.GetPlan(
            PlanQuery(weekStart = reqStr(args, "weekStart"), date = str(args, "date")),
        )

        "get_training_history" -> CoachToolCall.GetTrainingHistory(
            TrainingHistoryQuery(
                from = str(args, "from"),
                to = str(args, "to"),
                limit = intOrDefault(args, "limit"),
                cursor = str(args, "cursor"),
            ),
        )

        "get_races" -> CoachToolCall.GetRaces(
            RacesQuery(
                status = enumOrNull<RaceStatus>(args, "status"),
                limit = intOrDefault(args, "limit"),
                cursor = str(args, "cursor"),
            ),
        )

        "get_progress" -> CoachToolCall.GetProgress(ProgressQuery(weeks = intOrDefault(args, "weeks", 4)))

        "get_weather" -> CoachToolCall.GetWeather(
            WeatherQuery(
                from = str(args, "from"),
                to = str(args, "to"),
                limit = intOrDefault(args, "limit"),
                cursor = str(args, "cursor"),
            ),
        )

        "get_chat_history" -> CoachToolCall.GetChatHistory(
            ChatHistoryQuery(
                from = str(args, "from"),
                to = str(args, "to"),
                searchText = str(args, "searchText"),
                limit = intOrDefault(args, "limit"),
                cursor = str(args, "cursor"),
            ),
        )

        "get_knowledge" -> CoachToolCall.GetKnowledge(KnowledgeQuery(topic = reqStr(args, "topic")))

        "get_app_state" -> CoachToolCall.GetAppState()

        "calculate" -> CoachToolCall.Calculate(
            CalculateQuery(
                kind = reqEnum<CalculateKind>(args, "kind"),
                paceSecPerKm = intOrNull(args, "paceSecPerKm"),
                distanceM = doubleOrNull(args, "distanceM"),
                timeSec = intOrNull(args, "timeSec"),
            ),
        )

        else -> throw IllegalArgumentException("unknown tool")
    }

    private fun str(args: Map<String, Any?>, field: String): String? {
        val value = args[field]
        require(value == null || value is String) { "$field must be a string" }
        return value
    }

    private fun reqStr(args: Map<String, Any?>, field: String): String =
        requireNotNull(str(args, field)) { "missing required field: $field" }

    private fun intOrNull(args: Map<String, Any?>, field: String): Int? {
        val value = args[field] ?: return null
        require(value is Number) { "$field must be an integer" }
        val asDouble = value.toDouble()
        require(!asDouble.isInfinite() && asDouble % 1.0 == 0.0) { "$field must be an integer" }
        return value.toInt()
    }

    private fun intOrDefault(
        args: Map<String, Any?>,
        field: String,
        default: Int = GatewayPagination.DEFAULT_LIMIT,
    ): Int = intOrNull(args, field) ?: default

    private fun doubleOrNull(args: Map<String, Any?>, field: String): Double? {
        val value = args[field] ?: return null
        require(value is Number) { "$field must be a number" }
        return value.toDouble()
    }

    private inline fun <reified T : Enum<T>> enumOrNull(args: Map<String, Any?>, field: String): T? {
        val raw = str(args, field) ?: return null
        val match = enumEntries<T>().firstOrNull { it.name == raw }
        require(match != null) {
            "$field must be a valid value (${enumEntries<T>().joinToString(", ") { it.name }})"
        }
        return match
    }

    private inline fun <reified T : Enum<T>> reqEnum(args: Map<String, Any?>, field: String): T =
        requireNotNull(enumOrNull<T>(args, field)) { "missing required field: $field" }
}
