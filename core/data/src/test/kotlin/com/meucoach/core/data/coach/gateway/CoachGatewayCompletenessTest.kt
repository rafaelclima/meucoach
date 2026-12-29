package com.meucoach.core.data.coach.gateway

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.domain.coach.gateway.CoachDataGateway
import com.meucoach.core.domain.coach.gateway.CoachGatewayCoverage
import org.assertj.core.api.Assertions.assertThat
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CoachGatewayCompletenessTest {

    /**
     * The exported Room schema is the source of truth (`@Database` itself has
     * BINARY retention and cannot be reflected at runtime). Room regenerates
     * it on compile, so a new entity/table/column always shows up here first.
     */
    @Test
    fun `every Room entity column has a mapped gateway destination`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val schemaText = context.assets
            .open("com.meucoach.core.data.db.MeuCoachDatabase/${MeuCoachDatabase.VERSION}.json")
            .bufferedReader().use { it.readText() }
        val schema = JSONObject(schemaText).getJSONObject("database")
        assertThat(schema.getInt("version")).isEqualTo(MeuCoachDatabase.VERSION)
        val entities = schema.getJSONArray("entities")
        assertThat(entities.length()).isGreaterThan(0)

        val unmapped = mutableListOf<String>()
        for (index in 0 until entities.length()) {
            val entity = entities.getJSONObject(index)
            val table = entity.getString("tableName")
            val coverage = CoachGatewayCoverage.tables[table]
            if (coverage == null) {
                unmapped += "$table (table missing from CoachGatewayCoverage)"
                continue
            }
            val fields = entity.getJSONArray("fields")
            val columns = (0 until fields.length())
                .map { fields.getJSONObject(it).getString("columnName") }
                .toSet()
            val missing = columns - coverage.columns.keys
            val stale = coverage.columns.keys - columns
            if (missing.isNotEmpty()) unmapped += "$table missing $missing"
            if (stale.isNotEmpty()) unmapped += "$table stale registry entries $stale"
        }
        assertThat(unmapped).isEmpty()
        assertThat(CoachGatewayCoverage.deferredToCl02b).isEmpty()
    }

    @Test
    fun `gateway DTOs carry no denylisted field names`() {
        val denied = setOf(
            "latitude",
            "longitude",
            "locationKey",
            "sourceId",
            "sourceFileSha256",
            "deviceName",
            "rawFilePath",
            "avatarPath",
            "deletedAt",
            "fileName",
            "sha256",
            "errorMessage",
            "errorCode",
            "bytes",
            "previousPlanJson",
            "replacedSessionsJson",
            "fromProfileSnapshotJson",
            "toProfileSnapshotJson",
            "generatedFromProfileSnapshotJson",
            "inputsHash",
            "availabilityHash",
            "activeKey",
            "pausesJson",
            "bulletsJson",
            "expiresAt",
            "traceJson",
            "startTimeUtc",
            "modelPath",
            "modelSha256",
            "coachModelSha256",
            "errorCodeMessage",
        )
        val dtoClasses = listOf(
            "com.meucoach.core.domain.coach.gateway.ProfileDto",
            "com.meucoach.core.domain.coach.gateway.DailyHealthDto",
            "com.meucoach.core.domain.coach.gateway.CheckInDto",
            "com.meucoach.core.domain.coach.gateway.TrainingStateDto",
            "com.meucoach.core.domain.coach.gateway.WeeklyPlanDto",
            "com.meucoach.core.domain.coach.gateway.PlannedSessionDto",
            "com.meucoach.core.domain.coach.gateway.PrescriptionDto",
            "com.meucoach.core.domain.coach.gateway.TrainingHistoryDto",
            "com.meucoach.core.domain.coach.gateway.SessionExecutionDto",
            "com.meucoach.core.domain.coach.gateway.PlanRevisionDto",
            "com.meucoach.core.domain.coach.gateway.RaceDto",
            "com.meucoach.core.domain.coach.gateway.ProgressDto",
            "com.meucoach.core.domain.coach.gateway.WeeklyProgressDto",
            "com.meucoach.core.domain.coach.gateway.WeatherDto",
            "com.meucoach.core.domain.coach.gateway.KnowledgeDto",
            "com.meucoach.core.domain.coach.gateway.CalculateDto",
            "com.meucoach.core.domain.coach.gateway.ActivitySummaryDto",
            "com.meucoach.core.domain.coach.gateway.ActivityDetailDto",
            "com.meucoach.core.domain.coach.gateway.WorkoutGradeDto",
            "com.meucoach.core.domain.coach.gateway.ActivityLapDto",
            "com.meucoach.core.domain.coach.gateway.ActivitySplitDto",
            "com.meucoach.core.domain.coach.gateway.ActivityHalvesDto",
            "com.meucoach.core.domain.coach.gateway.ActivityInsightDto",
            "com.meucoach.core.domain.coach.gateway.ActivityAlternateDto",
            "com.meucoach.core.domain.coach.gateway.ActivitySeriesBucketDto",
            "com.meucoach.core.domain.coach.gateway.ChatTurnDto",
            "com.meucoach.core.domain.coach.gateway.AppStateDto",
            "com.meucoach.core.domain.coach.gateway.HealthSyncSnapshot",
            "com.meucoach.core.domain.coach.gateway.CoachModelSnapshot",
            "com.meucoach.core.domain.coach.gateway.CoachLocalSnapshot",
            "com.meucoach.core.domain.coach.gateway.AppStateInput",
        )
        for (name in dtoClasses) {
            val clazz = Class.forName(name)
            val fields = clazz.declaredFields.filter { !it.isSynthetic }.map { it.name }.toSet()
            assertThat(fields.intersect(denied))
                .describedAs("$name must not expose denylisted fields")
                .isEmpty()
        }
    }

    @Test
    fun `gateway interface is read-only and exposes no DAO or entity type`() {
        val methods = CoachDataGateway::class.java.methods
            .filter { !it.isSynthetic }
            .map { it.name }
            .toSet()
        assertThat(methods).containsExactlyInAnyOrder(
            "getProfile",
            "getHealth",
            "getTrainingState",
            "getPlan",
            "getTrainingHistory",
            "getRaces",
            "getProgress",
            "getWeather",
            "getKnowledge",
            "calculate",
            "searchActivities",
            "getActivity",
            "getActivitySeries",
            "getChatHistory",
            "getAppState",
        )
        val writeVerbs = listOf(
            "insert", "update", "delete", "save", "upsert", "replace", "clear", "record", "create", "complete",
        )
        for (methodName in methods) {
            assertThat(writeVerbs.any { methodName.startsWith(it, ignoreCase = true) })
                .describedAs("write-like method $methodName")
                .isFalse()
        }
        for (method in CoachDataGateway::class.java.methods) {
            for (type in method.parameterTypes + method.returnType) {
                val typeName = type.name
                assertThat(typeName).doesNotContain("Dao")
                assertThat(typeName).doesNotContain("Entity")
                assertThat(type.name.startsWith("com.meucoach.core.data")).isFalse()
            }
        }
    }
}
