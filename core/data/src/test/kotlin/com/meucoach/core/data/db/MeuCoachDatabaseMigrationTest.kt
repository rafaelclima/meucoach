package com.meucoach.core.data.db

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.meucoach.core.data.db.entity.ActivityAlternateEntity
import com.meucoach.core.data.db.entity.AthleteProfileEntity
import com.meucoach.core.data.db.entity.ChatTurnEntity
import com.meucoach.core.data.db.entity.DailyCheckInEntity
import com.meucoach.core.data.db.entity.DailyMetricsEntity
import com.meucoach.core.data.db.entity.WeatherSnapshotEntity
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.DailyMetricsSource
import com.meucoach.core.model.Experience
import com.meucoach.core.model.Sex
import com.meucoach.core.model.Units
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MeuCoachDatabaseMigrationTest {
    private val databaseName = "migration-test.db"

    @get:Rule
    val helper =
        MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            MeuCoachDatabase::class.java,
            emptyList(),
            FrameworkSQLiteOpenHelperFactory(),
        )

    @Test
    fun `migration from 1 to 30 adds soft delete, alternates, profile and check-ins without losing data`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 1)
                .apply {
                    insertLegacyActivity(includeDeletedAt = false)
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_1_2,
                        MeuCoachDatabase.MIGRATION_2_3,
                        MeuCoachDatabase.MIGRATION_3_4,
                        MeuCoachDatabase.MIGRATION_4_5,
                        MeuCoachDatabase.MIGRATION_5_6,
                        MeuCoachDatabase.MIGRATION_6_7,
                        MeuCoachDatabase.MIGRATION_7_8,
                        MeuCoachDatabase.MIGRATION_8_9,
                        MeuCoachDatabase.MIGRATION_9_10,
                        MeuCoachDatabase.MIGRATION_10_11,
                        MeuCoachDatabase.MIGRATION_11_12,
                        MeuCoachDatabase.MIGRATION_12_13,
                        MeuCoachDatabase.MIGRATION_13_14,
                        MeuCoachDatabase.MIGRATION_14_15,
                        MeuCoachDatabase.MIGRATION_15_16,
                        MeuCoachDatabase.MIGRATION_16_17,
                        MeuCoachDatabase.MIGRATION_17_18,
                        MeuCoachDatabase.MIGRATION_18_19,
                        MeuCoachDatabase.MIGRATION_19_20,
                        MeuCoachDatabase.MIGRATION_20_21,
                        MeuCoachDatabase.MIGRATION_21_22,
                        MeuCoachDatabase.MIGRATION_22_23,
                        MeuCoachDatabase.MIGRATION_23_24,
                        MeuCoachDatabase.MIGRATION_24_25,
                        MeuCoachDatabase.MIGRATION_25_26,
                        MeuCoachDatabase.MIGRATION_26_27,
                        MeuCoachDatabase.MIGRATION_27_28,
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                val activity = migrated.activityDao().findById("legacy")
                assertThat(activity).isNotNull()
                assertThat(activity?.deletedAt).isNull()
                assertThat(activity?.distanceM).isEqualTo(5_000.0)
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                assertThat(migrated.profileDao().get()).isNull()

                assertThat(migrated.activityDao().softDelete("legacy", 99L)).isEqualTo(1)
                assertThat(migrated.activityDao().findByIdIncludingDeleted("legacy")?.deletedAt).isEqualTo(99L)
                assertThat(migrated.activityAlternateDao().getForActivity("legacy")).isEmpty()
                migrated.activityAlternateDao().insert(alternate())
                assertThat(migrated.activityAlternateDao().getForActivity("legacy")).hasSize(1)
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 2 to 30 creates alternates, profile and check-ins without losing data`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 2)
                .apply {
                    insertLegacyActivity(includeDeletedAt = true)
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_2_3,
                        MeuCoachDatabase.MIGRATION_3_4,
                        MeuCoachDatabase.MIGRATION_4_5,
                        MeuCoachDatabase.MIGRATION_5_6,
                        MeuCoachDatabase.MIGRATION_6_7,
                        MeuCoachDatabase.MIGRATION_7_8,
                        MeuCoachDatabase.MIGRATION_8_9,
                        MeuCoachDatabase.MIGRATION_9_10,
                        MeuCoachDatabase.MIGRATION_10_11,
                        MeuCoachDatabase.MIGRATION_11_12,
                        MeuCoachDatabase.MIGRATION_12_13,
                        MeuCoachDatabase.MIGRATION_13_14,
                        MeuCoachDatabase.MIGRATION_14_15,
                        MeuCoachDatabase.MIGRATION_15_16,
                        MeuCoachDatabase.MIGRATION_16_17,
                        MeuCoachDatabase.MIGRATION_17_18,
                        MeuCoachDatabase.MIGRATION_18_19,
                        MeuCoachDatabase.MIGRATION_19_20,
                        MeuCoachDatabase.MIGRATION_20_21,
                        MeuCoachDatabase.MIGRATION_21_22,
                        MeuCoachDatabase.MIGRATION_22_23,
                        MeuCoachDatabase.MIGRATION_23_24,
                        MeuCoachDatabase.MIGRATION_24_25,
                        MeuCoachDatabase.MIGRATION_25_26,
                        MeuCoachDatabase.MIGRATION_26_27,
                        MeuCoachDatabase.MIGRATION_27_28,
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                val activity = migrated.activityDao().findById("legacy")
                assertThat(activity).isNotNull()
                assertThat(activity?.deletedAt).isNull()
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                assertThat(migrated.activityAlternateDao().getForActivity("legacy")).isEmpty()

                migrated.activityAlternateDao().insert(alternate())
                assertThat(migrated.activityAlternateDao().findBySha256("alternate-sha")?.source)
                    .isEqualTo(ActivitySource.TCX)
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 3 to 30 creates the profile and check-in tables`() {
        runBlocking {
            helper.createDatabase(databaseName, 3).close()

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_3_4,
                        MeuCoachDatabase.MIGRATION_4_5,
                        MeuCoachDatabase.MIGRATION_5_6,
                        MeuCoachDatabase.MIGRATION_6_7,
                        MeuCoachDatabase.MIGRATION_7_8,
                        MeuCoachDatabase.MIGRATION_8_9,
                        MeuCoachDatabase.MIGRATION_9_10,
                        MeuCoachDatabase.MIGRATION_10_11,
                        MeuCoachDatabase.MIGRATION_11_12,
                        MeuCoachDatabase.MIGRATION_12_13,
                        MeuCoachDatabase.MIGRATION_13_14,
                        MeuCoachDatabase.MIGRATION_14_15,
                        MeuCoachDatabase.MIGRATION_15_16,
                        MeuCoachDatabase.MIGRATION_16_17,
                        MeuCoachDatabase.MIGRATION_17_18,
                        MeuCoachDatabase.MIGRATION_18_19,
                        MeuCoachDatabase.MIGRATION_19_20,
                        MeuCoachDatabase.MIGRATION_20_21,
                        MeuCoachDatabase.MIGRATION_21_22,
                        MeuCoachDatabase.MIGRATION_22_23,
                        MeuCoachDatabase.MIGRATION_23_24,
                        MeuCoachDatabase.MIGRATION_24_25,
                        MeuCoachDatabase.MIGRATION_25_26,
                        MeuCoachDatabase.MIGRATION_26_27,
                        MeuCoachDatabase.MIGRATION_27_28,
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                assertThat(migrated.profileDao().get()).isNull()
                assertThat(migrated.dailyCheckInDao().get("2026-10-30")).isNull()
                migrated.profileDao().upsert(profile())
                assertThat(migrated.profileDao().get()?.id).isEqualTo("athlete-1")
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 4 to 30 creates the check-in and metrics tables`() {
        runBlocking {
            helper.createDatabase(databaseName, 4).close()

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_4_5,
                        MeuCoachDatabase.MIGRATION_5_6,
                        MeuCoachDatabase.MIGRATION_6_7,
                        MeuCoachDatabase.MIGRATION_7_8,
                        MeuCoachDatabase.MIGRATION_8_9,
                        MeuCoachDatabase.MIGRATION_9_10,
                        MeuCoachDatabase.MIGRATION_10_11,
                        MeuCoachDatabase.MIGRATION_11_12,
                        MeuCoachDatabase.MIGRATION_12_13,
                        MeuCoachDatabase.MIGRATION_13_14,
                        MeuCoachDatabase.MIGRATION_14_15,
                        MeuCoachDatabase.MIGRATION_15_16,
                        MeuCoachDatabase.MIGRATION_16_17,
                        MeuCoachDatabase.MIGRATION_17_18,
                        MeuCoachDatabase.MIGRATION_18_19,
                        MeuCoachDatabase.MIGRATION_19_20,
                        MeuCoachDatabase.MIGRATION_20_21,
                        MeuCoachDatabase.MIGRATION_21_22,
                        MeuCoachDatabase.MIGRATION_22_23,
                        MeuCoachDatabase.MIGRATION_23_24,
                        MeuCoachDatabase.MIGRATION_24_25,
                        MeuCoachDatabase.MIGRATION_25_26,
                        MeuCoachDatabase.MIGRATION_26_27,
                        MeuCoachDatabase.MIGRATION_27_28,
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                assertThat(migrated.dailyCheckInDao().get("2026-10-30")).isNull()
                assertThat(migrated.dailyMetricsDao().get("2026-10-30")).isNull()
                migrated.dailyCheckInDao().upsert(checkIn())
                assertThat(migrated.dailyCheckInDao().get("2026-10-30")?.fatigue).isEqualTo(2)
                migrated.dailyMetricsDao().upsert(metrics())
                assertThat(migrated.dailyMetricsDao().get("2026-10-30")?.hrvRmssdMs).isEqualTo(60.0)
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 5 to 30 creates the metrics and plan tables`() {
        runBlocking {
            helper.createDatabase(databaseName, 5).close()

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_5_6,
                        MeuCoachDatabase.MIGRATION_6_7,
                        MeuCoachDatabase.MIGRATION_7_8,
                        MeuCoachDatabase.MIGRATION_8_9,
                        MeuCoachDatabase.MIGRATION_9_10,
                        MeuCoachDatabase.MIGRATION_10_11,
                        MeuCoachDatabase.MIGRATION_11_12,
                        MeuCoachDatabase.MIGRATION_12_13,
                        MeuCoachDatabase.MIGRATION_13_14,
                        MeuCoachDatabase.MIGRATION_14_15,
                        MeuCoachDatabase.MIGRATION_15_16,
                        MeuCoachDatabase.MIGRATION_16_17,
                        MeuCoachDatabase.MIGRATION_17_18,
                        MeuCoachDatabase.MIGRATION_18_19,
                        MeuCoachDatabase.MIGRATION_19_20,
                        MeuCoachDatabase.MIGRATION_20_21,
                        MeuCoachDatabase.MIGRATION_21_22,
                        MeuCoachDatabase.MIGRATION_22_23,
                        MeuCoachDatabase.MIGRATION_23_24,
                        MeuCoachDatabase.MIGRATION_24_25,
                        MeuCoachDatabase.MIGRATION_25_26,
                        MeuCoachDatabase.MIGRATION_26_27,
                        MeuCoachDatabase.MIGRATION_27_28,
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                assertThat(migrated.dailyMetricsDao().get("2026-10-30")).isNull()
                migrated.dailyMetricsDao().upsert(metrics())
                assertThat(migrated.dailyMetricsDao().get("2026-10-30")?.restingHeartRate).isEqualTo(58.0)
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 6 to 30 creates the plan and status tables`() {
        runBlocking {
            helper.createDatabase(databaseName, 6).close()

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_6_7,
                        MeuCoachDatabase.MIGRATION_7_8,
                        MeuCoachDatabase.MIGRATION_8_9,
                        MeuCoachDatabase.MIGRATION_9_10,
                        MeuCoachDatabase.MIGRATION_10_11,
                        MeuCoachDatabase.MIGRATION_11_12,
                        MeuCoachDatabase.MIGRATION_12_13,
                        MeuCoachDatabase.MIGRATION_13_14,
                        MeuCoachDatabase.MIGRATION_14_15,
                        MeuCoachDatabase.MIGRATION_15_16,
                        MeuCoachDatabase.MIGRATION_16_17,
                        MeuCoachDatabase.MIGRATION_17_18,
                        MeuCoachDatabase.MIGRATION_18_19,
                        MeuCoachDatabase.MIGRATION_19_20,
                        MeuCoachDatabase.MIGRATION_20_21,
                        MeuCoachDatabase.MIGRATION_21_22,
                        MeuCoachDatabase.MIGRATION_22_23,
                        MeuCoachDatabase.MIGRATION_23_24,
                        MeuCoachDatabase.MIGRATION_24_25,
                        MeuCoachDatabase.MIGRATION_25_26,
                        MeuCoachDatabase.MIGRATION_26_27,
                        MeuCoachDatabase.MIGRATION_27_28,
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                assertThat(migrated.trainingPlanDao().getPlan("2026-11-02")).isNull()
                assertThat(migrated.trainingPlanDao().getSessions("2026-11-02")).isEmpty()
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 7 to 30 adds session status and heat columns`() {
        runBlocking {
            helper.createDatabase(databaseName, 7).close()

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_7_8,
                        MeuCoachDatabase.MIGRATION_8_9,
                        MeuCoachDatabase.MIGRATION_9_10,
                        MeuCoachDatabase.MIGRATION_10_11,
                        MeuCoachDatabase.MIGRATION_11_12,
                        MeuCoachDatabase.MIGRATION_12_13,
                        MeuCoachDatabase.MIGRATION_13_14,
                        MeuCoachDatabase.MIGRATION_14_15,
                        MeuCoachDatabase.MIGRATION_15_16,
                        MeuCoachDatabase.MIGRATION_16_17,
                        MeuCoachDatabase.MIGRATION_17_18,
                        MeuCoachDatabase.MIGRATION_18_19,
                        MeuCoachDatabase.MIGRATION_19_20,
                        MeuCoachDatabase.MIGRATION_20_21,
                        MeuCoachDatabase.MIGRATION_21_22,
                        MeuCoachDatabase.MIGRATION_22_23,
                        MeuCoachDatabase.MIGRATION_23_24,
                        MeuCoachDatabase.MIGRATION_24_25,
                        MeuCoachDatabase.MIGRATION_25_26,
                        MeuCoachDatabase.MIGRATION_26_27,
                        MeuCoachDatabase.MIGRATION_27_28,
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                assertThat(migrated.trainingPlanDao().getSessions("2026-11-02")).isEmpty()
                migrated.openHelper.writableDatabase.execSQL(
                    "INSERT INTO weekly_plans (weekStart, createdAt, createdOn, confidence, rationale, " +
                        "weeklyMinutes, longRunMinutes, qualityCount, ruleIdsJson, evidenceIdsJson) " +
                        "VALUES ('2026-11-02', 1, '2026-11-02', 'MEDIUM', 'plano', 40, NULL, 0, '[]', '[]')",
                )
                migrated.openHelper.writableDatabase.execSQL(
                    "INSERT INTO planned_sessions (id, weekStart, date, type, title, durationMin, " +
                        "rationale, ruleIdsJson, evidenceIdsJson, targetsJson, status, skipReason, completedAt) " +
                        "VALUES ('2026-11-02-2026-11-02', '2026-11-02', '2026-11-02', 'EASY', " +
                        "'Fácil', 40, 'base', '[]', '[]', '{}', 'PLANNED', NULL, NULL)",
                )
                assertThat(migrated.trainingPlanDao().getSessions("2026-11-02").single().status.name)
                    .isEqualTo("PLANNED")
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 8 to 30 adds heat and treadmill columns with safe defaults`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 8)
                .apply {
                    execSQL(
                        "INSERT INTO daily_check_ins (date, sleepQuality, fatigue, soreness, stress, " +
                            "illnessOrInjury, createdAt, updatedAt) " +
                            "VALUES ('2026-10-30', 4, 2, 1, 2, 0, 1, 1)",
                    )
                    execSQL(
                        "INSERT INTO athlete_profile (id, birthDate, sex, heightCm, weightKg, " +
                            "restingHeartRate, maxHeartRateObserved, lactateThresholdHeartRate, " +
                            "thresholdPaceSecPerKm, vdot, experience, timezone, availabilityJson, " +
                            "goalJson, city, latitude, longitude, units, createdAt, updatedAt) " +
                            "VALUES ('athlete-1', '1988-01-01', 'MALE', NULL, NULL, 58, 187, NULL, " +
                            "NULL, NULL, 'BEGINNER', 'UTC', '[]', NULL, NULL, NULL, NULL, " +
                            "'METRIC', 1, 1)",
                    )
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_8_9,
                        MeuCoachDatabase.MIGRATION_9_10,
                        MeuCoachDatabase.MIGRATION_10_11,
                        MeuCoachDatabase.MIGRATION_11_12,
                        MeuCoachDatabase.MIGRATION_12_13,
                        MeuCoachDatabase.MIGRATION_13_14,
                        MeuCoachDatabase.MIGRATION_14_15,
                        MeuCoachDatabase.MIGRATION_15_16,
                        MeuCoachDatabase.MIGRATION_16_17,
                        MeuCoachDatabase.MIGRATION_17_18,
                        MeuCoachDatabase.MIGRATION_18_19,
                        MeuCoachDatabase.MIGRATION_19_20,
                        MeuCoachDatabase.MIGRATION_20_21,
                        MeuCoachDatabase.MIGRATION_21_22,
                        MeuCoachDatabase.MIGRATION_22_23,
                        MeuCoachDatabase.MIGRATION_23_24,
                        MeuCoachDatabase.MIGRATION_24_25,
                        MeuCoachDatabase.MIGRATION_25_26,
                        MeuCoachDatabase.MIGRATION_26_27,
                        MeuCoachDatabase.MIGRATION_27_28,
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                assertThat(migrated.dailyCheckInDao().get("2026-10-30")?.heatLevel)
                    .isEqualTo(com.meucoach.core.model.HeatLevel.NONE)
                assertThat(migrated.profileDao().get()?.treadmillAccess).isFalse()
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 10 to 30 adds prescriptions and preserves plan status`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 10)
                .apply {
                    execSQL(
                        "INSERT INTO weekly_plans (weekStart, createdAt, confidence, rationale, " +
                            "weeklyMinutes, longRunMinutes, qualityCount, ruleIdsJson, evidenceIdsJson) " +
                            "VALUES ('2026-11-02', 1, 'MEDIUM', 'plano', 40, NULL, 0, '[]', '[]')",
                    )
                    execSQL(
                        "INSERT INTO planned_sessions (id, weekStart, date, type, title, durationMin, " +
                            "rationale, ruleIdsJson, evidenceIdsJson, status, skipReason, completedAt) " +
                            "VALUES ('2026-11-02-2026-11-02', '2026-11-02', '2026-11-02', 'EASY', " +
                            "'Fácil', 40, 'base', '[]', '[]', 'DONE', NULL, 123)",
                    )
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_10_11,
                        MeuCoachDatabase.MIGRATION_11_12,
                        MeuCoachDatabase.MIGRATION_12_13,
                        MeuCoachDatabase.MIGRATION_13_14,
                        MeuCoachDatabase.MIGRATION_14_15,
                        MeuCoachDatabase.MIGRATION_15_16,
                        MeuCoachDatabase.MIGRATION_16_17,
                        MeuCoachDatabase.MIGRATION_17_18,
                        MeuCoachDatabase.MIGRATION_18_19,
                        MeuCoachDatabase.MIGRATION_19_20,
                        MeuCoachDatabase.MIGRATION_20_21,
                        MeuCoachDatabase.MIGRATION_21_22,
                        MeuCoachDatabase.MIGRATION_22_23,
                        MeuCoachDatabase.MIGRATION_23_24,
                        MeuCoachDatabase.MIGRATION_24_25,
                        MeuCoachDatabase.MIGRATION_25_26,
                        MeuCoachDatabase.MIGRATION_26_27,
                        MeuCoachDatabase.MIGRATION_27_28,
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                val plan = migrated.trainingPlanDao().getPlan("2026-11-02")
                assertThat(plan).isNotNull()
                assertThat(plan?.createdOn).isEqualTo("2026-11-02")
                val session = migrated.trainingPlanDao().getSessions("2026-11-02").single()
                assertThat(session.status.name).isEqualTo("DONE")
                assertThat(session.completedAt).isEqualTo(123)
                assertThat(session.targetsJson).isEqualTo("{}")
                assertThat(migrated.dailyPrescriptionDao().getAll()).isEmpty()
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 11 to 12 adds executions and marks legacy completions`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 11)
                .apply {
                    execSQL(
                        "INSERT INTO weekly_plans (weekStart, createdAt, createdOn, confidence, rationale, " +
                            "weeklyMinutes, longRunMinutes, qualityCount, ruleIdsJson, evidenceIdsJson) " +
                            "VALUES ('2026-11-02', 1, '2026-11-02', 'MEDIUM', 'plano', 40, NULL, 0, '[]', '[]')",
                    )
                    execSQL(
                        "INSERT INTO planned_sessions (id, weekStart, date, type, title, durationMin, " +
                            "rationale, ruleIdsJson, evidenceIdsJson, targetsJson, status, skipReason, completedAt) " +
                            "VALUES ('2026-11-02-2026-11-02', '2026-11-02', '2026-11-02', 'EASY', " +
                            "'Fácil', 40, 'base', '[]', '[]', '{}', 'DONE', NULL, 123)",
                    )
                    execSQL(
                        "INSERT INTO planned_sessions (id, weekStart, date, type, title, durationMin, " +
                            "rationale, ruleIdsJson, evidenceIdsJson, targetsJson, status, skipReason, completedAt) " +
                            "VALUES ('2026-11-02-2026-11-03', '2026-11-02', '2026-11-03', 'EASY', " +
                            "'Fácil', 40, 'base', '[]', '[]', '{}', 'SKIPPED', 'dor', NULL)",
                    )
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_11_12,
                        MeuCoachDatabase.MIGRATION_12_13,
                        MeuCoachDatabase.MIGRATION_13_14,
                        MeuCoachDatabase.MIGRATION_14_15,
                        MeuCoachDatabase.MIGRATION_15_16,
                        MeuCoachDatabase.MIGRATION_16_17,
                        MeuCoachDatabase.MIGRATION_17_18,
                        MeuCoachDatabase.MIGRATION_18_19,
                        MeuCoachDatabase.MIGRATION_19_20,
                        MeuCoachDatabase.MIGRATION_20_21,
                        MeuCoachDatabase.MIGRATION_21_22,
                        MeuCoachDatabase.MIGRATION_22_23,
                        MeuCoachDatabase.MIGRATION_23_24,
                        MeuCoachDatabase.MIGRATION_24_25,
                        MeuCoachDatabase.MIGRATION_25_26,
                        MeuCoachDatabase.MIGRATION_26_27,
                        MeuCoachDatabase.MIGRATION_27_28,
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                val sessions = migrated.trainingPlanDao().getSessions("2026-11-02")
                val done = sessions.first { it.date == "2026-11-02" }
                assertThat(done.status.name).isEqualTo("DONE")
                assertThat(done.completionEvidence?.name).isEqualTo("LEGACY_UNVERIFIED")
                assertThat(done.completedAt).isEqualTo(123)
                assertThat(done.activityId).isNull()
                val closed = sessions.first { it.date == "2026-11-03" }
                assertThat(closed.status.name).isEqualTo("CLOSED")
                assertThat(closed.closureReason?.name).isEqualTo("USER_SKIPPED")
                assertThat(closed.skipReason).isEqualTo("dor")
                assertThat(closed.closedAt).isNotNull()
                assertThat(migrated.sessionExecutionDao().getAll()).isEmpty()
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 12 to 30 adds version and profile metadata without rewriting plans`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 12)
                .apply {
                    execSQL(
                        "INSERT INTO weekly_plans (weekStart, createdAt, createdOn, confidence, rationale, " +
                            "weeklyMinutes, longRunMinutes, qualityCount, ruleIdsJson, evidenceIdsJson) " +
                            "VALUES ('2026-11-02', 1, '2026-11-04', 'MEDIUM', 'plano', 40, NULL, 0, '[]', '[]')",
                    )
                    execSQL(
                        "INSERT INTO planned_sessions (id, weekStart, date, type, title, durationMin, " +
                            "rationale, ruleIdsJson, evidenceIdsJson, targetsJson, status, skipReason, " +
                            "completedAt, completionEvidence) " +
                            "VALUES ('2026-11-02-2026-11-05', '2026-11-02', '2026-11-05', 'EASY', " +
                            "'Fácil', 40, 'base', '[]', '[]', '{\"zone\":\"Z2\"}', 'PLANNED', NULL, NULL, NULL)",
                    )
                    execSQL(
                        "INSERT INTO planned_sessions (id, weekStart, date, type, title, durationMin, " +
                            "rationale, ruleIdsJson, evidenceIdsJson, targetsJson, status, skipReason, " +
                            "completedAt, completionEvidence) " +
                            "VALUES ('2026-11-02-2026-11-03', '2026-11-02', '2026-11-03', 'EASY', " +
                            "'Fácil', 30, 'base', '[]', '[]', '{}', 'DONE', NULL, 123, 'LEGACY_UNVERIFIED')",
                    )
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_12_13,
                        MeuCoachDatabase.MIGRATION_13_14,
                        MeuCoachDatabase.MIGRATION_14_15,
                        MeuCoachDatabase.MIGRATION_15_16,
                        MeuCoachDatabase.MIGRATION_16_17,
                        MeuCoachDatabase.MIGRATION_17_18,
                        MeuCoachDatabase.MIGRATION_18_19,
                        MeuCoachDatabase.MIGRATION_19_20,
                        MeuCoachDatabase.MIGRATION_20_21,
                        MeuCoachDatabase.MIGRATION_21_22,
                        MeuCoachDatabase.MIGRATION_22_23,
                        MeuCoachDatabase.MIGRATION_23_24,
                        MeuCoachDatabase.MIGRATION_24_25,
                        MeuCoachDatabase.MIGRATION_25_26,
                        MeuCoachDatabase.MIGRATION_26_27,
                        MeuCoachDatabase.MIGRATION_27_28,
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                val plan = migrated.trainingPlanDao().getPlan("2026-11-02")
                assertThat(plan).isNotNull()
                assertThat(plan?.version).isEqualTo(1)
                assertThat(plan?.revisionReason).isNull()
                assertThat(plan?.revisedAt).isNull()
                assertThat(plan?.inputsHash).isNull()
                assertThat(plan?.availabilityHash).isNull()
                assertThat(plan?.generatedFromFingerprintVersion).isNull()
                assertThat(plan?.generatedFromFingerprint).isNull()
                assertThat(plan?.generatedFromProfileSnapshotJson).isNull()
                assertThat(plan?.lastEvaluatedFingerprintVersion).isNull()
                assertThat(plan?.lastEvaluatedFingerprint).isNull()
                assertThat(plan?.temporalContextHash).isNull()
                assertThat(plan?.createdOn).isEqualTo("2026-11-04")
                assertThat(plan?.weeklyMinutes).isEqualTo(40)

                val sessions = migrated.trainingPlanDao().getSessions("2026-11-02")
                assertThat(sessions).hasSize(2)
                val planned = sessions.first { it.status.name == "PLANNED" }
                assertThat(planned.date).isEqualTo("2026-11-05")
                assertThat(planned.targetsJson).isEqualTo("{\"zone\":\"Z2\"}")
                val done = sessions.first { it.status.name == "DONE" }
                assertThat(done.completedAt).isEqualTo(123)
                assertThat(done.completionEvidence?.name).isEqualTo("LEGACY_UNVERIFIED")
                assertThat(migrated.weeklyPlanRevisionDao().getAll()).isEmpty()

                migrated.weeklyPlanRevisionDao().insert(revision())
                assertThat(migrated.weeklyPlanRevisionDao().getForWeek("2026-11-02")).hasSize(1)
                assertThat(migrated.trainingPlanDao().deletePlan("2026-11-02")).isEqualTo(1)
                assertThat(migrated.weeklyPlanRevisionDao().getAll()).isEmpty()
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 13 to 30 preserves plans and revisions with unknown profile metadata`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 13)
                .apply {
                    execSQL(
                        "INSERT INTO weekly_plans (weekStart, createdAt, createdOn, confidence, rationale, " +
                            "weeklyMinutes, longRunMinutes, qualityCount, ruleIdsJson, evidenceIdsJson, " +
                            "version, revisionReason, revisedAt, inputsHash, availabilityHash) " +
                            "VALUES ('2026-11-02', 1, '2026-11-04', 'MEDIUM', 'plano', 40, NULL, 0, " +
                            "'[]', '[]', 2, 'revisão', 99, 'inputs-2', 'availability-2')",
                    )
                    execSQL(
                        "INSERT INTO planned_sessions (id, weekStart, date, type, title, durationMin, " +
                            "rationale, ruleIdsJson, evidenceIdsJson, targetsJson, status, skipReason, " +
                            "completedAt, completionEvidence, executionId, activityId, closureReason, closedAt) " +
                            "VALUES ('2026-11-02-2026-11-05', '2026-11-02', '2026-11-05', 'EASY', " +
                            "'Fácil', 40, 'base', '[]', '[]', '{\"zone\":\"Z2\"}', 'PLANNED', NULL, NULL, " +
                            "NULL, NULL, NULL, NULL, NULL)",
                    )
                    execSQL(
                        "INSERT INTO weekly_plan_revisions (id, weekStart, fromVersion, toVersion, " +
                            "fromInputsHash, toInputsHash, fromAvailabilityHash, toAvailabilityHash, " +
                            "generatorVersion, previousPlanJson, replacedSessionsJson, trigger, reason, " +
                            "ruleIdsJson, evidenceIdsJson, confidence, createdAt) " +
                            "VALUES ('2026-11-02-v2', '2026-11-02', 1, 2, NULL, 'inputs-2', NULL, " +
                            "'availability-2', 'weekly-plan-v1', '{}', '[]', 'USER_REQUEST', 'revisão', " +
                            "'[]', '[]', 'MEDIUM', 1)",
                    )
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_13_14,
                        MeuCoachDatabase.MIGRATION_14_15,
                        MeuCoachDatabase.MIGRATION_15_16,
                        MeuCoachDatabase.MIGRATION_16_17,
                        MeuCoachDatabase.MIGRATION_17_18,
                        MeuCoachDatabase.MIGRATION_18_19,
                        MeuCoachDatabase.MIGRATION_19_20,
                        MeuCoachDatabase.MIGRATION_20_21,
                        MeuCoachDatabase.MIGRATION_21_22,
                        MeuCoachDatabase.MIGRATION_22_23,
                        MeuCoachDatabase.MIGRATION_23_24,
                        MeuCoachDatabase.MIGRATION_24_25,
                        MeuCoachDatabase.MIGRATION_25_26,
                        MeuCoachDatabase.MIGRATION_26_27,
                        MeuCoachDatabase.MIGRATION_27_28,
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                val plan = migrated.trainingPlanDao().getPlan("2026-11-02")
                assertThat(plan?.version).isEqualTo(2)
                assertThat(plan?.inputsHash).isEqualTo("inputs-2")
                assertThat(plan?.availabilityHash).isEqualTo("availability-2")
                assertThat(plan?.generatedFromFingerprintVersion).isNull()
                assertThat(plan?.generatedFromFingerprint).isNull()
                assertThat(plan?.generatedFromProfileSnapshotJson).isNull()
                assertThat(plan?.lastEvaluatedFingerprintVersion).isNull()
                assertThat(plan?.lastEvaluatedFingerprint).isNull()
                assertThat(plan?.temporalContextHash).isNull()
                assertThat(migrated.trainingPlanDao().getSessions("2026-11-02")).hasSize(1)

                val revision = migrated.weeklyPlanRevisionDao().get("2026-11-02", 2)!!
                assertThat(revision.fromFingerprintVersion).isNull()
                assertThat(revision.fromFingerprint).isNull()
                assertThat(revision.fromProfileSnapshotJson).isNull()
                assertThat(revision.fromTemporalContextHash).isNull()
                assertThat(revision.toFingerprintVersion).isNull()
                assertThat(revision.toFingerprint).isNull()
                assertThat(revision.toProfileSnapshotJson).isNull()
                assertThat(revision.toTemporalContextHash).isNull()
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 14 to 30 creates an empty race events table without touching legacy data`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 14)
                .apply {
                    execSQL(
                        """
                        INSERT INTO activities (
                            id, source, sourceId, sourceFileSha256, sport, subSport, startTimeUtc,
                            zoneId, localDate, durationSec, movingTimeSec, distanceM,
                            averagePaceSecPerKm, bestPaceSecPerKm, averageHeartRate, maxHeartRate,
                            averageCadenceSpm, maxCadenceSpm, averagePowerW, maxPowerW,
                            averageStepLengthM, elevationGainM, elevationLossM, calories,
                            trainingEffectAerobic, trainingEffectAnaerobic, trainingLoadPeak,
                            deviceName, rawFilePath, parserVersion, importedAt, deletedAt
                        ) VALUES (
                            'legacy', 'FIT', 'source', 'sha', 'RUNNING', NULL, 1700000000000,
                            'UTC', '2023-11-14', 1800, 1750, 5000.0,
                            360.0, 340.0, 150, 170,
                            170, 180, NULL, NULL,
                            NULL, 20.0, 10.0, 300,
                            NULL, NULL, NULL,
                            NULL, NULL, '1.0.0', 1700000000000, NULL
                        )
                        """.trimIndent(),
                    )
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_14_15,
                        MeuCoachDatabase.MIGRATION_15_16,
                        MeuCoachDatabase.MIGRATION_16_17,
                        MeuCoachDatabase.MIGRATION_17_18,
                        MeuCoachDatabase.MIGRATION_18_19,
                        MeuCoachDatabase.MIGRATION_19_20,
                        MeuCoachDatabase.MIGRATION_20_21,
                        MeuCoachDatabase.MIGRATION_21_22,
                        MeuCoachDatabase.MIGRATION_22_23,
                        MeuCoachDatabase.MIGRATION_23_24,
                        MeuCoachDatabase.MIGRATION_24_25,
                        MeuCoachDatabase.MIGRATION_25_26,
                        MeuCoachDatabase.MIGRATION_26_27,
                        MeuCoachDatabase.MIGRATION_27_28,
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                assertThat(migrated.activityDao().findById("legacy")).isNotNull
                assertThat(migrated.raceEventDao().getAll()).isEmpty()
                assertThat(migrated.raceEventDao().findPlanned()).isNull()
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 15 to 30 adds completion source and calibration provenance without rewriting history`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 15)
                .apply {
                    execSQL(
                        """
                        INSERT INTO race_events (
                            id, distance, targetDate, targetTimeSec, status, activityId, activeKey,
                            createdAt, updatedAt, resolvedAt
                        ) VALUES (
                            'race-planned', 'TEN_K', '2026-12-06', 3000, 'PLANNED', NULL, 'ACTIVE',
                            1700000000000, 1700000000000, NULL
                        )
                        """.trimIndent(),
                    )
                    execSQL(
                        """
                        INSERT INTO race_events (
                            id, distance, targetDate, targetTimeSec, status, activityId, activeKey,
                            createdAt, updatedAt, resolvedAt
                        ) VALUES (
                            'race-completed', 'FIVE_K', '2026-11-08', NULL, 'COMPLETED', NULL, NULL,
                            1700000000000, 1700000000000, 1700000100000
                        )
                        """.trimIndent(),
                    )
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_15_16,
                        MeuCoachDatabase.MIGRATION_16_17,
                        MeuCoachDatabase.MIGRATION_17_18,
                        MeuCoachDatabase.MIGRATION_18_19,
                        MeuCoachDatabase.MIGRATION_19_20,
                        MeuCoachDatabase.MIGRATION_20_21,
                        MeuCoachDatabase.MIGRATION_21_22,
                        MeuCoachDatabase.MIGRATION_22_23,
                        MeuCoachDatabase.MIGRATION_23_24,
                        MeuCoachDatabase.MIGRATION_24_25,
                        MeuCoachDatabase.MIGRATION_25_26,
                        MeuCoachDatabase.MIGRATION_26_27,
                        MeuCoachDatabase.MIGRATION_27_28,
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                val events = migrated.raceEventDao().getAll()
                assertThat(events.map { it.id }).containsExactly("race-completed", "race-planned")
                assertThat(events).allMatch { it.completionSource == null }
                assertThat(migrated.raceEventDao().findPlanned()?.id).isEqualTo("race-planned")
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 16 to 30 adds calibration provenance as null for legacy profiles`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 16)
                .apply {
                    execSQL(
                        """
                        INSERT INTO athlete_profile (
                            id, birthDate, sex, heightCm, weightKg, restingHeartRate,
                            maxHeartRateObserved, lactateThresholdHeartRate, thresholdPaceSecPerKm,
                            vdot, experience, timezone, availabilityJson, goalJson, city,
                            latitude, longitude, units, treadmillAccess, name, avatarPath,
                            createdAt, updatedAt
                        ) VALUES (
                            'athlete-1', '1988-01-01', 'MALE', 174.0, 97.0, 58,
                            187, NULL, 416, 27.09, 'BEGINNER', 'America/Sao_Paulo', '{}', NULL,
                            'Natal', -5.79, -35.21, 'METRIC', 0, 'Rafael', NULL,
                            1, 2
                        )
                        """.trimIndent(),
                    )
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_16_17,
                        MeuCoachDatabase.MIGRATION_17_18,
                        MeuCoachDatabase.MIGRATION_18_19,
                        MeuCoachDatabase.MIGRATION_19_20,
                        MeuCoachDatabase.MIGRATION_20_21,
                        MeuCoachDatabase.MIGRATION_21_22,
                        MeuCoachDatabase.MIGRATION_22_23,
                        MeuCoachDatabase.MIGRATION_23_24,
                        MeuCoachDatabase.MIGRATION_24_25,
                        MeuCoachDatabase.MIGRATION_25_26,
                        MeuCoachDatabase.MIGRATION_26_27,
                        MeuCoachDatabase.MIGRATION_27_28,
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                val profile = migrated.profileDao().get()
                assertThat(profile?.vdot).isEqualTo(27.09)
                assertThat(profile?.vdotSource).isNull()
                assertThat(profile?.vdotCalibratedAt).isNull()
                assertThat(profile?.vdotReferenceDistanceM).isNull()
                assertThat(profile?.vdotReferenceDurationSec).isNull()
                assertThat(profile?.preferredTrainingTimeMinutes).isNull()
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 17 to 30 adds quality columns with safe defaults without losing data`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 17)
                .apply {
                    execSQL(
                        "INSERT INTO weekly_plans (weekStart, createdAt, createdOn, confidence, rationale, " +
                            "weeklyMinutes, longRunMinutes, qualityCount, ruleIdsJson, evidenceIdsJson, " +
                            "version, revisionReason, revisedAt, inputsHash, availabilityHash, " +
                            "generatedFromFingerprintVersion, generatedFromFingerprint, " +
                            "generatedFromProfileSnapshotJson, lastEvaluatedFingerprintVersion, " +
                            "lastEvaluatedFingerprint, temporalContextHash) " +
                            "VALUES ('2026-11-02', 1, '2026-11-02', 'MEDIUM', 'plano', 40, NULL, 0, " +
                            "'[]', '[]', 1, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL)",
                    )
                    execSQL(
                        "INSERT INTO planned_sessions (id, weekStart, date, type, title, durationMin, " +
                            "rationale, ruleIdsJson, evidenceIdsJson, targetsJson, status, skipReason, " +
                            "completedAt, completionEvidence, executionId, activityId, closureReason, " +
                            "closedAt) " +
                            "VALUES ('2026-11-02-2026-11-04', '2026-11-02', '2026-11-04', 'QUALITY', " +
                            "'Intervalado', 25, 'qualidade', '[]', '[]', '{}', 'DONE', NULL, 123, " +
                            "'MANUAL', 'exec-1', NULL, NULL, NULL)",
                    )
                    execSQL(
                        "INSERT INTO daily_prescriptions (id, date, plannedSessionId, plannedType, " +
                            "plannedTitle, plannedDurationMin, prescribedType, title, " +
                            "prescribedDurationMin, targetsJson, adjustment, rationale, ruleIdsJson, " +
                            "evidenceIdsJson, confidence, engineVersion, inputsHash, supersedesId, " +
                            "createdAt) " +
                            "VALUES ('rx-1', '2026-11-04', '2026-11-02-2026-11-04', 'QUALITY', " +
                            "'Intervalado', 25, 'EASY', 'Fácil, sem pressa', 20, '{}', 'DOWNGRADE', " +
                            "'rebaixada', '[]', '[]', 'MEDIUM', 'daily-prescription-v5', 'hash-1', " +
                            "NULL, 1)",
                    )
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_17_18,
                        MeuCoachDatabase.MIGRATION_18_19,
                        MeuCoachDatabase.MIGRATION_19_20,
                        MeuCoachDatabase.MIGRATION_20_21,
                        MeuCoachDatabase.MIGRATION_21_22,
                        MeuCoachDatabase.MIGRATION_22_23,
                        MeuCoachDatabase.MIGRATION_23_24,
                        MeuCoachDatabase.MIGRATION_24_25,
                        MeuCoachDatabase.MIGRATION_25_26,
                        MeuCoachDatabase.MIGRATION_26_27,
                        MeuCoachDatabase.MIGRATION_27_28,
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)

                val plan = migrated.trainingPlanDao().getPlan("2026-11-02")
                assertThat(plan).isNotNull()
                assertThat(plan?.generatorVersion).isEqualTo("weekly-plan-v6")
                assertThat(plan?.weeklyMinutes).isEqualTo(40)

                val session = migrated.trainingPlanDao().getSessions("2026-11-02").single()
                assertThat(session.status.name).isEqualTo("DONE")
                assertThat(session.completedAt).isEqualTo(123)
                assertThat(session.completionEvidence?.name).isEqualTo("MANUAL")
                assertThat(session.structureJson).isNull()
                assertThat(session.qualityKind).isNull()
                assertThat(session.planDecisionCode).isNull()
                assertThat(session.planDecisionDetail).isNull()

                val prescription = migrated.dailyPrescriptionDao().latest("2026-11-04")
                assertThat(prescription).isNotNull()
                assertThat(prescription?.adjustment?.name).isEqualTo("DOWNGRADE")
                assertThat(prescription?.inputsHash).isEqualTo("hash-1")
                assertThat(prescription?.structureJson).isNull()
                assertThat(prescription?.qualityBlockReason).isNull()
                assertThat(prescription?.decisionDetail).isNull()
                assertThat(prescription?.unlockHint).isNull()

                migrated.openHelper.writableDatabase.execSQL(
                    "UPDATE planned_sessions SET structureJson = '{\"version\":1}', " +
                        "qualityKind = 'INTERVALS', planDecisionCode = 'QUALITY_OPPORTUNITY', " +
                        "planDecisionDetail = 'terça' WHERE id = '2026-11-02-2026-11-04'",
                )
                val updated = migrated.trainingPlanDao().getSessions("2026-11-02").single()
                assertThat(updated.structureJson).isEqualTo("{\"version\":1}")
                assertThat(updated.qualityKind).isEqualTo("INTERVALS")
                assertThat(updated.planDecisionCode).isEqualTo("QUALITY_OPPORTUNITY")
                assertThat(updated.planDecisionDetail).isEqualTo("terça")

                migrated.openHelper.writableDatabase.execSQL(
                    "UPDATE daily_prescriptions SET qualityBlockReason = 'SUBJECTIVE_MISSING', " +
                        "decisionDetail = 'check-in', unlockHint = 'faça o check-in' WHERE id = 'rx-1'",
                )
                val updatedPrescription = migrated.dailyPrescriptionDao().latest("2026-11-04")
                assertThat(updatedPrescription?.qualityBlockReason).isEqualTo("SUBJECTIVE_MISSING")
                assertThat(updatedPrescription?.decisionDetail).isEqualTo("check-in")
                assertThat(updatedPrescription?.unlockHint).isEqualTo("faça o check-in")
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 18 to 30 creates the single coach table and preserves the existing plan`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 18)
                .apply {
                    execSQL(
                        "INSERT INTO weekly_plans (weekStart, createdAt, createdOn, confidence, rationale, " +
                            "weeklyMinutes, longRunMinutes, qualityCount, ruleIdsJson, evidenceIdsJson, " +
                            "generatorVersion) " +
                            "VALUES ('2026-11-02', 1, '2026-11-02', 'MEDIUM', 'plano', 40, NULL, 0, " +
                            "'[]', '[]', 'weekly-plan-v7')",
                    )
                    execSQL(
                        "INSERT INTO planned_sessions (id, weekStart, date, type, title, durationMin, " +
                            "rationale, ruleIdsJson, evidenceIdsJson, targetsJson, status, skipReason, " +
                            "completedAt) " +
                            "VALUES ('2026-11-02-2026-11-04', '2026-11-02', '2026-11-04', 'EASY', " +
                            "'Fácil', 40, 'base', '[]', '[]', '{}', 'PLANNED', NULL, NULL)",
                    )
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_18_19,
                        MeuCoachDatabase.MIGRATION_19_20,
                        MeuCoachDatabase.MIGRATION_20_21,
                        MeuCoachDatabase.MIGRATION_21_22,
                        MeuCoachDatabase.MIGRATION_22_23,
                        MeuCoachDatabase.MIGRATION_23_24,
                        MeuCoachDatabase.MIGRATION_24_25,
                        MeuCoachDatabase.MIGRATION_25_26,
                        MeuCoachDatabase.MIGRATION_26_27,
                        MeuCoachDatabase.MIGRATION_27_28,
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)

                val plan = migrated.trainingPlanDao().getPlan("2026-11-02")
                assertThat(plan?.weeklyMinutes).isEqualTo(40)
                assertThat(plan?.generatorVersion).isEqualTo("weekly-plan-v7")
                assertThat(migrated.trainingPlanDao().getSessions("2026-11-02")).hasSize(1)

                assertThat(migrated.chatTurnDao().getAll()).isEmpty()
                assertThat(droppedTables(migrated)).isEmpty()

                val first = chatTurn("message-1", "EXPLAIN", "hash-1")
                assertThat(migrated.chatTurnDao().insert(first)).isGreaterThanOrEqualTo(0)
                assertThat(migrated.chatTurnDao().getAll().single().body)
                    .isEqualTo("Vamos manter os 40 min.")
                assertThat(migrated.chatTurnDao().insert(first.copy(id = "other-id"))).isEqualTo(-1)
                assertThat(migrated.chatTurnDao().getAll()).hasSize(1)
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 19 to 30 backfills inputsHash and drops the v19 tables`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 19)
                .apply {
                    execSQL(
                        "INSERT INTO coach_messages (id, kind, inputsHash, title, body, bulletsJson, createdAt) " +
                            "VALUES ('m1', 'EXPLAIN', 'explain-1', 'Foco', " +
                            "'Vamos manter os 40 min.', '[\"Base\"]', 1000)",
                    )
                    execSQL(
                        "INSERT INTO coach_messages (id, kind, inputsHash, title, body, bulletsJson, createdAt) " +
                            "VALUES ('m2', 'REVIEW', 'review-1', 'Revisão', " +
                            "'{\"title\":\"x\"}', '[]', 2000)",
                    )
                    execSQL(
                        "INSERT INTO coach_summaries (weekStart, inputsHash, title, body, bulletsJson, createdAt) " +
                            "VALUES ('2026-11-09', 'review-1', 'Resumo', '3 de 4.', '[]', 3000)",
                    )
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_19_20,
                        MeuCoachDatabase.MIGRATION_20_21,
                        MeuCoachDatabase.MIGRATION_21_22,
                        MeuCoachDatabase.MIGRATION_22_23,
                        MeuCoachDatabase.MIGRATION_23_24,
                        MeuCoachDatabase.MIGRATION_24_25,
                        MeuCoachDatabase.MIGRATION_25_26,
                        MeuCoachDatabase.MIGRATION_26_27,
                        MeuCoachDatabase.MIGRATION_27_28,
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)

                val turns = migrated.chatTurnDao().getAll()
                assertThat(turns.map { it.id }).containsExactly("summary-2026-11-09", "message-m1")

                val explain = turns.single { it.id == "message-m1" }
                assertThat(explain.role).isEqualTo("COACH")
                assertThat(explain.origin).isEqualTo("EXPLAIN")
                assertThat(explain.inputsHash).isEqualTo("explain-1")
                assertThat(explain.weekStart).isNull()
                assertThat(explain.expiresAt).isEqualTo(1000L + 90L * 24 * 60 * 60 * 1000)

                val summary = turns.single { it.id == "summary-2026-11-09" }
                assertThat(summary.origin).isEqualTo("SUMMARY")
                assertThat(summary.inputsHash).isEqualTo("review-1")
                assertThat(summary.weekStart).isEqualTo("2026-11-09")
                assertThat(summary.expiresAt).isEqualTo(3000L + 180L * 24 * 60 * 60 * 1000)

                assertThat(droppedTables(migrated)).isEmpty()
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 21 to 30 keeps turns and allows null origin`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 21)
                .apply {
                    execSQL(
                        "INSERT INTO chat_turns (id, role, title, body, bulletsJson, origin, weekStart, " +
                            "createdAt, expiresAt, inputsHash) " +
                            "VALUES ('message-m1', 'COACH', 'Foco', 'Vamos manter os 40 min.', " +
                            "'[\"Base\"]', 'EXPLAIN', NULL, 1000, " +
                            "${1000L + 90L * 24 * 60 * 60 * 1000}, 'explain-1')",
                    )
                    execSQL(
                        "INSERT INTO chat_turns (id, role, title, body, bulletsJson, origin, weekStart, " +
                            "createdAt, expiresAt, inputsHash) " +
                            "VALUES ('summary-2026-11-09', 'COACH', 'Resumo', '3 de 4.', '[]', " +
                            "'SUMMARY', '2026-11-09', 3000, " +
                            "${3000L + 180L * 24 * 60 * 60 * 1000}, 'review-1')",
                    )
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_21_22,
                        MeuCoachDatabase.MIGRATION_22_23,
                        MeuCoachDatabase.MIGRATION_23_24,
                        MeuCoachDatabase.MIGRATION_24_25,
                        MeuCoachDatabase.MIGRATION_25_26,
                        MeuCoachDatabase.MIGRATION_26_27,
                        MeuCoachDatabase.MIGRATION_27_28,
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)

                val turns = migrated.chatTurnDao().getAll()
                assertThat(turns.map { it.id }).containsExactly("summary-2026-11-09", "message-m1")

                val explain = turns.single { it.id == "message-m1" }
                assertThat(explain.role).isEqualTo("COACH")
                assertThat(explain.origin).isEqualTo("EXPLAIN")
                assertThat(explain.inputsHash).isEqualTo("explain-1")
                assertThat(explain.expiresAt).isEqualTo(1000L + 90L * 24 * 60 * 60 * 1000)

                val summary = turns.single { it.id == "summary-2026-11-09" }
                assertThat(summary.origin).isEqualTo("SUMMARY")
                assertThat(summary.weekStart).isEqualTo("2026-11-09")

                val you = ChatTurnEntity(
                    id = "you-1",
                    role = "YOU",
                    title = "",
                    body = "perdi o treino",
                    bulletsJson = "[]",
                    origin = null,
                    weekStart = null,
                    createdAt = 4000,
                    expiresAt = 4000L + 90L * 24 * 60 * 60 * 1000,
                    inputsHash = null,
                )
                assertThat(migrated.chatTurnDao().insert(you)).isGreaterThanOrEqualTo(0)
                assertThat(migrated.chatTurnDao().getAll()).hasSize(3)

                val dupe = chatTurn("other-id", "EXPLAIN", "explain-1")
                assertThat(migrated.chatTurnDao().insert(dupe)).isEqualTo(-1)
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 23 to 30 creates an empty weather cache`() {
        runBlocking {
            helper.createDatabase(databaseName, 23).close()

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_23_24,
                        MeuCoachDatabase.MIGRATION_24_25,
                        MeuCoachDatabase.MIGRATION_25_26,
                        MeuCoachDatabase.MIGRATION_26_27,
                        MeuCoachDatabase.MIGRATION_27_28,
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                assertThat(migrated.weatherSnapshotDao().getAll()).isEmpty()

                val snapshot = WeatherSnapshotEntity(
                    locationKey = "natal",
                    validAtEpochSec = 3_600,
                    fetchedAtEpochSec = 1_000,
                    temperatureC = 31.2,
                    dewPointC = 23.4,
                    apparentTemperatureC = 35.0,
                    relativeHumidityPct = 70.0,
                    precipitationProbabilityPct = 10.0,
                    weatherCode = 1,
                    windSpeedKph = 12.0,
                    source = "OPEN_METEO",
                    timezone = "America/Fortaleza",
                )
                migrated.weatherSnapshotDao().replace(listOf(snapshot))
                assertThat(migrated.weatherSnapshotDao().get("natal", 3_600)?.temperatureC)
                    .isEqualTo(31.2)
                assertThat(migrated.weatherSnapshotDao().getAll()).hasSize(1)

                migrated.weatherSnapshotDao().replace(listOf(snapshot.copy(temperatureC = 32.0)))
                assertThat(migrated.weatherSnapshotDao().getAll()).hasSize(1)
                assertThat(migrated.weatherSnapshotDao().get("natal", 3_600)?.temperatureC)
                    .isEqualTo(32.0)
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 24 to 30 adds nullable heat provenance without rewriting rows`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 24)
                .apply {
                    execSQL(
                        """
                        INSERT INTO daily_prescriptions (
                            id, date, plannedType, plannedTitle, plannedDurationMin,
                            prescribedType, title, prescribedDurationMin, targetsJson,
                            adjustment, rationale, ruleIdsJson, evidenceIdsJson,
                            confidence, engineVersion, inputsHash, createdAt
                        ) VALUES (
                            'legacy-prescription', '2026-11-04', 'EASY', 'Rodagem', 40,
                            'EASY', 'Rodagem', 40, '{}',
                            'KEEP', 'Plano mantido.', '["R-ZONE-01"]', '["EV-SEILER-2010"]',
                            'MEDIUM', 'daily-prescription-v9', 'legacy-hash', 1
                        )
                        """.trimIndent(),
                    )
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_24_25,
                        MeuCoachDatabase.MIGRATION_25_26,
                        MeuCoachDatabase.MIGRATION_26_27,
                        MeuCoachDatabase.MIGRATION_27_28,
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                val legacy = migrated.dailyPrescriptionDao().latest("2026-11-04")
                assertThat(legacy).isNotNull()
                assertThat(legacy?.heatSource).isNull()
                assertThat(legacy?.heatValidAtEpochSec).isNull()
                assertThat(legacy?.heatFetchedAtEpochSec).isNull()
                assertThat(legacy?.heatTemperatureC).isNull()
                assertThat(legacy?.heatDewPointC).isNull()

                migrated.openHelper.writableDatabase.execSQL(
                    """
                    UPDATE daily_prescriptions SET
                        heatSource = 'FORECAST',
                        heatValidAtEpochSec = 1790000000,
                        heatFetchedAtEpochSec = 1789996400,
                        heatTemperatureC = 31.0,
                        heatDewPointC = 23.0
                    WHERE id = 'legacy-prescription'
                    """.trimIndent(),
                )
                val hot = migrated.dailyPrescriptionDao().latest("2026-11-04")
                assertThat(hot?.heatSource).isEqualTo("FORECAST")
                assertThat(hot?.heatValidAtEpochSec).isEqualTo(1_790_000_000)
                assertThat(hot?.heatFetchedAtEpochSec).isEqualTo(1_789_996_400)
                assertThat(hot?.heatTemperatureC).isEqualTo(31.0)
                assertThat(hot?.heatDewPointC).isEqualTo(23.0)
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 25 to 30 adds nullable day preferences without rewriting rows`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 25)
                .apply {
                    execSQL(
                        """
                        INSERT INTO athlete_profile (
                            id, birthDate, sex, heightCm, weightKg, restingHeartRate,
                            maxHeartRateObserved, lactateThresholdHeartRate, thresholdPaceSecPerKm,
                            vdot, experience, timezone, availabilityJson, goalJson, city,
                            latitude, longitude, units, treadmillAccess, name, avatarPath,
                            createdAt, updatedAt
                        ) VALUES (
                            'athlete-1', '1988-01-01', 'MALE', 174.0, 97.0, 58,
                            187, NULL, NULL, NULL, 'BEGINNER', 'America/Sao_Paulo',
                            '{"MONDAY":40}', NULL, 'Natal', -5.79, -35.21, 'METRIC',
                            0, 'Rafael', NULL, 1, 2
                        )
                        """.trimIndent(),
                    )
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_25_26,
                        MeuCoachDatabase.MIGRATION_26_27,
                        MeuCoachDatabase.MIGRATION_27_28,
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                val profile = migrated.profileDao().get()
                assertThat(profile).isNotNull()
                assertThat(profile?.id).isEqualTo("athlete-1")
                assertThat(profile?.city).isEqualTo("Natal")
                assertThat(profile?.availabilityJson).isEqualTo("{\"MONDAY\":40}")
                assertThat(profile?.dayPreferencesJson).isNull()

                migrated.openHelper.writableDatabase.execSQL(
                    "UPDATE athlete_profile SET dayPreferencesJson = " +
                        "'{\"longRunDay\":\"SATURDAY\",\"qualityDays\":[\"TUESDAY\"]}' " +
                        "WHERE id = 'athlete-1'",
                )
                assertThat(migrated.profileDao().get()?.dayPreferencesJson)
                    .isEqualTo("{\"longRunDay\":\"SATURDAY\",\"qualityDays\":[\"TUESDAY\"]}")
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 26 to 30 adds nullable provenance without rewriting turns`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 26)
                .apply {
                    execSQL(
                        """
                        INSERT INTO chat_turns (
                            id, role, title, body, bulletsJson, origin, weekStart,
                            createdAt, expiresAt, inputsHash
                        ) VALUES (
                            'message-legacy', 'COACH', 'Semana', 'Rodagem leve.', '[]',
                            'EXPLAIN', NULL, 1000, 2000, 'hash-legacy'
                        )
                        """.trimIndent(),
                    )
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_26_27,
                        MeuCoachDatabase.MIGRATION_27_28,
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                val legacy = migrated.chatTurnDao().getAll().single()
                assertThat(legacy.body).isEqualTo("Rodagem leve.")
                assertThat(legacy.transport).isNull()
                assertThat(legacy.model).isNull()

                migrated.chatTurnDao().insert(
                    ChatTurnEntity(
                        id = "message-local",
                        role = "COACH",
                        title = "Semana",
                        body = "No aparelho.",
                        bulletsJson = "[]",
                        origin = "EXPLAIN",
                        weekStart = null,
                        createdAt = 3000,
                        expiresAt = 4000,
                        inputsHash = "hash-local",
                        transport = "local",
                        model = "gemma3-1b-it-int4",
                    ),
                )
                val local = migrated.chatTurnDao().getAll().first { it.id == "message-local" }
                assertThat(local.transport).isEqualTo("local")
                assertThat(local.model).isEqualTo("gemma3-1b-it-int4")
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 28 to 31 clears implausible sleep without touching other metrics`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 28)
                .apply {
                    insertMetricsRow("2026-11-05", sleep = 26)
                    insertMetricsRow("2026-11-09", sleep = 36, rhr = 55.0, hrv = 60.0, spo2 = 97.0)
                    insertMetricsRow("2026-11-11", sleep = 37, source = "CSV")
                    insertMetricsRow("2026-11-12", sleep = 180)
                    insertMetricsRow("2026-11-13", sleep = 840)
                    insertMetricsRow("2026-11-14", sleep = 179)
                    insertMetricsRow("2026-11-15", sleep = 841)
                    insertMetricsRow("2026-11-16", sleep = 450, rhr = 58.0)
                    insertMetricsRow("2026-11-17", sleep = null, rhr = 59.0)
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                val dao = migrated.dailyMetricsDao()
                listOf("2026-11-05", "2026-11-09", "2026-11-11", "2026-11-14", "2026-11-15")
                    .forEach { date -> assertThat(dao.get(date)?.sleepDurationMin).isNull() }
                val partial = requireNotNull(dao.get("2026-11-09"))
                assertThat(partial.restingHeartRate).isEqualTo(55.0)
                assertThat(partial.hrvRmssdMs).isEqualTo(60.0)
                assertThat(partial.spo2Avg).isEqualTo(97.0)
                assertThat(partial.source).isEqualTo(DailyMetricsSource.HEALTH_CONNECT)
                assertThat(partial.createdAt).isEqualTo(1L)
                assertThat(dao.get("2026-11-12")?.sleepDurationMin).isEqualTo(180)
                assertThat(dao.get("2026-11-13")?.sleepDurationMin).isEqualTo(840)
                val preserved = requireNotNull(dao.get("2026-11-16"))
                assertThat(preserved.sleepDurationMin).isEqualTo(450)
                assertThat(preserved.restingHeartRate).isEqualTo(58.0)
                val absentSleep = requireNotNull(dao.get("2026-11-17"))
                assertThat(absentSleep.sleepDurationMin).isNull()
                assertThat(absentSleep.restingHeartRate).isEqualTo(59.0)
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    private fun androidx.sqlite.db.SupportSQLiteDatabase.insertMetricsRow(
        date: String,
        sleep: Int?,
        rhr: Double? = null,
        hrv: Double? = null,
        spo2: Double? = null,
        source: String = "HEALTH_CONNECT",
    ) {
        execSQL(
            "INSERT INTO daily_metrics " +
                "(date, sleepDurationMin, restingHeartRate, hrvRmssdMs, spo2Avg, source, createdAt, updatedAt) " +
                "VALUES ('$date', ${sleep ?: "NULL"}, ${rhr ?: "NULL"}, ${hrv ?: "NULL"}, " +
                "${spo2 ?: "NULL"}, '$source', 1, 1)",
        )
    }

    @Test
    fun `migration from 29 to 31 adds nullable pain columns and preserves legacy check-ins`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 29)
                .apply {
                    execSQL(
                        "INSERT INTO daily_check_ins (date, sleepQuality, fatigue, soreness, stress, " +
                            "illnessOrInjury, heatLevel, createdAt, updatedAt) " +
                            "VALUES ('2026-12-19', 4, 2, 5, 2, 0, 'NONE', 1, 1)",
                    )
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                val legacy = requireNotNull(migrated.dailyCheckInDao().get("2026-12-19"))
                assertThat(legacy.sleepQuality).isEqualTo(4)
                assertThat(legacy.fatigue).isEqualTo(2)
                assertThat(legacy.soreness).isEqualTo(5)
                assertThat(legacy.stress).isEqualTo(2)
                assertThat(legacy.painLevel0to10).isNull()
                assertThat(legacy.gaitAltered).isNull()
                assertThat(legacy.painWorseNextDay).isNull()

                migrated.dailyCheckInDao().upsert(
                    checkIn().copy(painLevel0to10 = 7, gaitAltered = true, painWorseNextDay = false),
                )
                val answered = requireNotNull(migrated.dailyCheckInDao().get("2026-10-30"))
                assertThat(answered.painLevel0to10).isEqualTo(7)
                assertThat(answered.gaitAltered).isTrue()
                assertThat(answered.painWorseNextDay).isFalse()
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 30 to 31 adds the low-impact marker and preserves legacy executions`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 30)
                .apply {
                    execSQL(
                        "INSERT INTO session_executions (id, plannedSessionId, activityId, startedAt, " +
                            "endedAt, pausesJson, durationSec, distanceM, rpe, source, createdAt, modality) " +
                            "VALUES ('exec-legacy', 'session-1', 'act-1', 1700000000000, 1700003600000, " +
                            "'[]', 3600, 8000.0, 6, 'ACTIVITY', 1700003600000, 'OUTDOOR')",
                    )
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                val legacy = requireNotNull(migrated.sessionExecutionDao().findById("exec-legacy"))
                assertThat(legacy.plannedSessionId).isEqualTo("session-1")
                assertThat(legacy.activityId).isEqualTo("act-1")
                assertThat(legacy.durationSec).isEqualTo(3600)
                assertThat(legacy.lowImpact).isFalse()

                migrated.sessionExecutionDao().insert(
                    com.meucoach.core.data.db.entity.SessionExecutionEntity(
                        id = "exec-walk",
                        plannedSessionId = "session-2",
                        activityId = null,
                        startedAt = null,
                        endedAt = null,
                        pausesJson = "[]",
                        durationSec = 2700,
                        distanceM = null,
                        rpe = 3,
                        source = com.meucoach.core.model.ExecutionSource.MANUAL,
                        createdAt = 1700003600000,
                        modality = com.meucoach.core.model.ActivityModality.TREADMILL,
                        lowImpact = true,
                    ),
                )
                val walk = requireNotNull(migrated.sessionExecutionDao().findById("exec-walk"))
                assertThat(walk.lowImpact).isTrue()
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 31 to 32 adds the recent running problem as unanswered and preserves the profile`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 31)
                .apply {
                    execSQL(
                        "INSERT INTO athlete_profile (id, birthDate, sex, experience, timezone, " +
                            "availabilityJson, units, treadmillAccess, createdAt, updatedAt) " +
                            "VALUES ('legacy-profile', '1990-01-01', 'FEMALE', 'BEGINNER', " +
                            "'America/Sao_Paulo', '{}', 'METRIC', 0, 1700000000000, 1700000000000)",
                    )
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                val legacy = requireNotNull(migrated.profileDao().get())
                assertThat(legacy.id).isEqualTo("legacy-profile")
                assertThat(legacy.recentRunningProblem).isNull()

                migrated.profileDao().upsert(legacy.copy(recentRunningProblem = true))
                assertThat(migrated.profileDao().get()?.recentRunningProblem).isTrue()
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 27 to 30 backfills modality only from stated sport and sub-sport`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 27)
                .apply {
                    insertActivityRow("act-treadmill", "TREADMILL", "treadmill")
                    insertActivityRow("act-street", "RUNNING", "street")
                    insertActivityRow("act-unknown", "RUNNING", null)
                    insertActivityRow("act-indoor-token", "RUNNING", "indoor_running")
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_27_28,
                        MeuCoachDatabase.MIGRATION_28_29,
                        MeuCoachDatabase.MIGRATION_29_30,
                        MeuCoachDatabase.MIGRATION_30_31,
                        MeuCoachDatabase.MIGRATION_31_32,
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                val treadmill = migrated.activityDao().findById("act-treadmill")
                assertThat(treadmill?.modality).isEqualTo(com.meucoach.core.model.ActivityModality.TREADMILL)
                assertThat(treadmill?.modalitySource).isEqualTo(com.meucoach.core.model.ModalitySource.PARSER)
                assertThat(treadmill?.inclinePercent).isNull()
                val street = migrated.activityDao().findById("act-street")
                assertThat(street?.modality).isEqualTo(com.meucoach.core.model.ActivityModality.OUTDOOR)
                val unknown = migrated.activityDao().findById("act-unknown")
                assertThat(unknown?.modality).isEqualTo(com.meucoach.core.model.ActivityModality.UNKNOWN)
                assertThat(unknown?.modalitySource).isNull()
                val indoorToken = migrated.activityDao().findById("act-indoor-token")
                assertThat(indoorToken?.modality).isEqualTo(com.meucoach.core.model.ActivityModality.TREADMILL)
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 32 to 34 backfills race distance meters and preserves the events`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 32)
                .apply {
                    execSQL(
                        "INSERT INTO race_events (id, distance, targetDate, targetTimeSec, status, " +
                            "activityId, completionSource, activeKey, createdAt, updatedAt, resolvedAt) " +
                            "VALUES " +
                            "('r5', 'FIVE_K', '2026-11-01', 1500, 'COMPLETED', NULL, 'USER', NULL, 1, 1, 2)," +
                            "('r10', 'TEN_K', '2026-11-02', NULL, 'PLANNED', NULL, NULL, 'ACTIVE', 3, 3, NULL)," +
                            "('rhalf', 'HALF_MARATHON', '2026-11-03', 6300, 'CANCELLED', NULL, NULL, NULL, 4, 4, 5)," +
                            "('r42', 'MARATHON', '2026-11-04', 12600, 'NO_SHOW', NULL, NULL, NULL, 6, 6, 7)",
                    )
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_32_33,
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                val rows = migrated.raceEventDao().getAll().associateBy { it.id }
                assertThat(rows.getValue("r5").distanceMeters).isEqualTo(5_000.0)
                assertThat(rows.getValue("r5").targetTimeSec).isEqualTo(1_500)
                assertThat(rows.getValue("r5").status).isEqualTo("COMPLETED")
                assertThat(rows.getValue("r5").resolvedAt).isEqualTo(2L)
                assertThat(rows.getValue("r10").distanceMeters).isEqualTo(10_000.0)
                assertThat(rows.getValue("r10").activeKey).isEqualTo("ACTIVE")
                assertThat(rows.getValue("r10").targetTimeSec).isNull()
                assertThat(rows.getValue("rhalf").distanceMeters).isEqualTo(21_097.5)
                assertThat(rows.getValue("rhalf").status).isEqualTo("CANCELLED")
                assertThat(rows.getValue("r42").distanceMeters).isEqualTo(42_195.0)
                assertThat(rows.getValue("r42").status).isEqualTo("NO_SHOW")
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 33 to 34 adds nullable traceJson and preserves legacy turns`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 33)
                .apply {
                    execSQL(
                        "INSERT INTO chat_turns (id, role, title, body, bulletsJson, origin, weekStart, " +
                            "createdAt, expiresAt, inputsHash, transport, model) VALUES " +
                            "('message-legacy', 'COACH', 'Foco', '40 min base', '[\"Base\"]', 'EXPLAIN', NULL, " +
                            "1700000000000, 1707776000000, 'hash-legacy', 'local', 'gemma4-e2b-it')," +
                            "('you-legacy', 'YOU', '', 'perdi o treino', '[]', NULL, NULL, " +
                            "1700000001000, 1707776001000, NULL, NULL, NULL)",
                    )
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_33_34,
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                val rows = migrated.chatTurnDao().getAll().associateBy { it.id }
                val legacy = rows.getValue("message-legacy")
                assertThat(legacy.role).isEqualTo("COACH")
                assertThat(legacy.origin).isEqualTo("EXPLAIN")
                assertThat(legacy.body).isEqualTo("40 min base")
                assertThat(legacy.bulletsJson).isEqualTo("[\"Base\"]")
                assertThat(legacy.inputsHash).isEqualTo("hash-legacy")
                assertThat(legacy.transport).isEqualTo("local")
                assertThat(legacy.model).isEqualTo("gemma4-e2b-it")
                assertThat(legacy.expiresAt).isEqualTo(1_707_776_000_000L)
                assertThat(legacy.traceJson).isNull()
                val you = rows.getValue("you-legacy")
                assertThat(you.role).isEqualTo("YOU")
                assertThat(you.origin).isNull()
                assertThat(you.traceJson).isNull()
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 34 to 35 adds hasDistance and importWarnings with zero backfill`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 34)
                .apply {
                    execSQL(
                        """
                        INSERT INTO activities (
                            id, source, sourceId, sourceFileSha256, sport, subSport,
                            startTimeUtc, zoneId, localDate, durationSec, movingTimeSec,
                            distanceM, averagePaceSecPerKm, bestPaceSecPerKm, averageHeartRate,
                            maxHeartRate, averageCadenceSpm, maxCadenceSpm, averagePowerW,
                            maxPowerW, averageStepLengthM, elevationGainM, elevationLossM,
                            calories, trainingEffectAerobic, trainingEffectAnaerobic,
                            trainingLoadPeak, deviceName, rawFilePath, parserVersion, importedAt,
                            deletedAt, modality, modalitySource, inclinePercent
                        ) VALUES
                            ('measured', 'FIT', 'serial-1', 'sha-measured', 'RUNNING', 'street',
                             1700000000000, 'UTC', '2023-11-14', 1800, 1750,
                             5000.0, 360.0, 320.0, 150,
                             170, 170, 180, 250,
                             300, 1.1, 40.0, 35.0,
                             320, NULL, NULL,
                             NULL, 'Watch', 'imports/a.fit', '1.0.0', 1700000100000,
                             NULL, 'OUTDOOR', 'PARSER', NULL),
                            ('missing', 'FIT', NULL, 'sha-missing', 'TREADMILL', 'treadmill',
                             1700000001000, 'UTC', '2023-11-14', 1800, NULL,
                             0.0, NULL, NULL, NULL,
                             NULL, NULL, NULL, NULL,
                             NULL, NULL, NULL, NULL,
                             NULL, NULL, NULL,
                             NULL, NULL, NULL, '1.0.0', 1700000101000,
                             NULL, 'TREADMILL', 'PARSER', NULL)
                        """.trimIndent(),
                    )
                    execSQL(
                        """
                        INSERT INTO laps (
                            activityId, lapIndex, startTimeUtc, durationSec, distanceM,
                            averageHeartRate, maxHeartRate, averagePaceSecPerKm,
                            averageCadenceSpm, averagePowerW, elevationGainM
                        ) VALUES
                            ('measured', 0, 1700000000000, 900, 2500.0, 148, 160, 360.0, 168, 240, 20.0),
                            ('missing', 0, 1700000001000, 900, 0.0, NULL, NULL, NULL, NULL, NULL, NULL)
                        """.trimIndent(),
                    )
                    execSQL(
                        """
                        INSERT INTO activity_alternates (
                            id, activityId, source, sourceId, sourceFileSha256, rawFilePath,
                            parserVersion, importedAt, sampleCount, durationSec, distanceM,
                            modality, modalitySource
                        ) VALUES
                            ('alt-measured', 'measured', 'TCX', 'tcx-1', 'sha-alt-measured', 'imports/a.tcx',
                             '1.0.0', 1700000200000, 100, 1800, 5000.0, 'OUTDOOR', 'PARSER'),
                            ('alt-missing', 'missing', 'TCX', 'tcx-2', 'sha-alt-missing', NULL,
                             '1.0.0', 1700000201000, 0, 1800, 0.0, 'TREADMILL', 'PARSER')
                        """.trimIndent(),
                    )
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(
                        MeuCoachDatabase.MIGRATION_34_35,
                        MeuCoachDatabase.MIGRATION_35_36,
                        MeuCoachDatabase.MIGRATION_36_37,
                    )
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                val measured = migrated.activityDao().findById("measured")
                assertThat(measured?.hasDistance).isTrue()
                assertThat(measured?.distanceM).isEqualTo(5_000.0)
                assertThat(measured?.importWarnings).isNull()
                val missing = migrated.activityDao().findById("missing")
                assertThat(missing?.hasDistance).isFalse()
                assertThat(missing?.distanceM).isEqualTo(0.0)
                assertThat(missing?.importWarnings).isNull()
                assertThat(migrated.lapDao().getForActivity("measured").single().hasDistance).isTrue()
                assertThat(migrated.lapDao().getForActivity("measured").single().distanceM).isEqualTo(2_500.0)
                assertThat(migrated.lapDao().getForActivity("missing").single().hasDistance).isFalse()
                val measuredAlternates = migrated.activityAlternateDao().getForActivity("measured")
                    .associateBy { it.id }
                assertThat(measuredAlternates.getValue("alt-measured").hasDistance).isTrue()
                val missingAlternates = migrated.activityAlternateDao().getForActivity("missing")
                    .associateBy { it.id }
                assertThat(missingAlternates.getValue("alt-missing").hasDistance).isFalse()
                migrated.openHelper.writableDatabase.execSQL(
                    "UPDATE activities SET importWarnings = " +
                        """'["O arquivo não trouxe a identificação do relógio."]' """ +
                        "WHERE id = 'measured'",
                )
                assertThat(migrated.activityDao().findById("measured")?.importWarnings)
                    .contains("identificação do relógio")
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 35 to 36 adds nullable user feedback columns and preserves data`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 35)
                .apply {
                    execSQL(
                        """
                        INSERT INTO activities (
                            id, source, sourceId, sourceFileSha256, sport, subSport,
                            startTimeUtc, zoneId, localDate, durationSec, movingTimeSec,
                            distanceM, averagePaceSecPerKm, bestPaceSecPerKm, averageHeartRate,
                            maxHeartRate, averageCadenceSpm, maxCadenceSpm, averagePowerW,
                            maxPowerW, averageStepLengthM, elevationGainM, elevationLossM,
                            calories, trainingEffectAerobic, trainingEffectAnaerobic,
                            trainingLoadPeak, deviceName, rawFilePath, parserVersion, importedAt,
                            deletedAt, modality, modalitySource, inclinePercent, hasDistance, importWarnings
                        ) VALUES (
                            'legacy-35', 'FIT', 'serial-35', 'sha-35', 'RUNNING', 'street',
                            1700000000000, 'UTC', '2023-11-14', 1800, 1750,
                            5000.0, 360.0, 320.0, 150,
                            170, 170, 180, 250,
                            300, 1.1, 40.0, 35.0,
                            320, NULL, NULL,
                            NULL, 'Watch 35', 'imports/a.fit', '1.0.0', 1700000100000,
                            NULL, 'OUTDOOR', 'PARSER', NULL, 1, NULL
                        )
                        """.trimIndent(),
                    )
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(MeuCoachDatabase.MIGRATION_35_36, MeuCoachDatabase.MIGRATION_36_37)
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                val legacy = migrated.activityDao().findById("legacy-35")
                assertThat(legacy).isNotNull()
                assertThat(legacy?.distanceM).isEqualTo(5_000.0)
                assertThat(legacy?.hasDistance).isTrue()
                assertThat(legacy?.sourceId).isEqualTo("serial-35")
                assertThat(legacy?.modalitySource?.name).isEqualTo("PARSER")
                assertThat(legacy?.userRpe).isNull()
                assertThat(legacy?.userNote).isNull()
                assertThat(legacy?.userFeedbackAt).isNull()

                migrated.activityDao().update(
                    checkNotNull(legacy).copy(userRpe = 6, userNote = "Boa corrida", userFeedbackAt = 1234L),
                )
                val updated = migrated.activityDao().findById("legacy-35")
                assertThat(updated?.userRpe).isEqualTo(6)
                assertThat(updated?.userNote).isEqualTo("Boa corrida")
                assertThat(updated?.userFeedbackAt).isEqualTo(1234L)
                assertThat(updated?.distanceM).isEqualTo(5_000.0)
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    @Test
    fun `migration from 36 to 37 adds nullable race context checkpoint and preserves data`() {
        runBlocking {
            helper
                .createDatabase(databaseName, 36)
                .apply {
                    execSQL(
                        """
                        INSERT INTO weekly_plans (
                            weekStart, createdAt, createdOn, confidence, rationale, weeklyMinutes,
                            longRunMinutes, qualityCount, ruleIdsJson, evidenceIdsJson, version,
                            revisionReason, revisedAt, inputsHash, availabilityHash,
                            generatedFromFingerprintVersion, generatedFromFingerprint,
                            generatedFromProfileSnapshotJson, lastEvaluatedFingerprintVersion,
                            lastEvaluatedFingerprint, temporalContextHash, generatorVersion
                        ) VALUES (
                            '2026-11-02', 1, '2026-11-02', 'MEDIUM', 'plano', 40,
                            NULL, 0, '[]', '[]', 1,
                            NULL, NULL, 'inputs-1', 'availability-1',
                            'planning-v1', 'fingerprint-1',
                            '{}', 'planning-v1',
                            'fingerprint-1', 'temporal-1', 'weekly-plan-v17'
                        )
                        """.trimIndent(),
                    )
                    close()
                }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val migrated =
                Room
                    .databaseBuilder(context, MeuCoachDatabase::class.java, databaseName)
                    .addMigrations(MeuCoachDatabase.MIGRATION_36_37)
                    .allowMainThreadQueries()
                    .build()

            try {
                assertThat(migrated.openHelper.writableDatabase.version).isEqualTo(37)
                val plan = migrated.trainingPlanDao().getPlan("2026-11-02")
                assertThat(plan).isNotNull()
                assertThat(plan?.inputsHash).isEqualTo("inputs-1")
                assertThat(plan?.availabilityHash).isEqualTo("availability-1")
                assertThat(plan?.lastEvaluatedFingerprint).isEqualTo("fingerprint-1")
                assertThat(plan?.temporalContextHash).isEqualTo("temporal-1")
                assertThat(plan?.lastEvaluatedRaceContextHash).isNull()

                migrated.openHelper.writableDatabase.execSQL(
                    "UPDATE weekly_plans SET lastEvaluatedRaceContextHash = 'race-1' " +
                        "WHERE weekStart = '2026-11-02'",
                )
                assertThat(migrated.trainingPlanDao().getPlan("2026-11-02")?.lastEvaluatedRaceContextHash)
                    .isEqualTo("race-1")
            } finally {
                migrated.close()
                context.deleteDatabase(databaseName)
            }
        }
    }

    private fun androidx.sqlite.db.SupportSQLiteDatabase.insertActivityRow(
        id: String,
        sport: String,
        subSport: String?,
    ) {
        execSQL(
            """
            INSERT INTO activities (
                id, source, sourceId, sourceFileSha256, sport, subSport,
                startTimeUtc, zoneId, localDate, durationSec, movingTimeSec,
                distanceM, averagePaceSecPerKm, bestPaceSecPerKm, averageHeartRate,
                maxHeartRate, averageCadenceSpm, maxCadenceSpm, averagePowerW,
                maxPowerW, averageStepLengthM, elevationGainM, elevationLossM,
                calories, trainingEffectAerobic, trainingEffectAnaerobic,
                trainingLoadPeak, deviceName, rawFilePath, parserVersion, importedAt
            ) VALUES (
                '$id', 'FIT', NULL, NULL, '$sport', ${subSport?.let { "'$it'" } ?: "NULL"},
                1700000000000, 'UTC', '2023-11-14', 1800, 1750,
                5000.0, 360.0, 320.0, 150,
                170, 170, 180, 250,
                300, 1.1, 40.0, 35.0,
                320, NULL, NULL,
                NULL, NULL, NULL, '1.0.0', 1700000100000
            )
            """.trimIndent(),
        )
    }

    private fun droppedTables(database: MeuCoachDatabase): List<String> {
        val found = mutableListOf<String>()
        database.openHelper.writableDatabase.query(
            "SELECT name FROM sqlite_master WHERE type = 'table' " +
                "AND name IN ('coach_messages', 'coach_summaries')",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                found.add(cursor.getString(0))
            }
        }
        return found
    }

    private fun androidx.sqlite.db.SupportSQLiteDatabase.insertLegacyActivity(includeDeletedAt: Boolean) {
        val deletedAtColumn = if (includeDeletedAt) ", deletedAt" else ""
        val deletedAtValue = if (includeDeletedAt) ", NULL" else ""
        execSQL(
            """
            INSERT INTO activities (
                id, source, sourceId, sourceFileSha256, sport, subSport,
                startTimeUtc, zoneId, localDate, durationSec, movingTimeSec,
                distanceM, averagePaceSecPerKm, bestPaceSecPerKm, averageHeartRate,
                maxHeartRate, averageCadenceSpm, maxCadenceSpm, averagePowerW,
                maxPowerW, averageStepLengthM, elevationGainM, elevationLossM,
                calories, trainingEffectAerobic, trainingEffectAnaerobic,
                trainingLoadPeak, deviceName, rawFilePath, parserVersion, importedAt$deletedAtColumn
            ) VALUES (
                'legacy', 'FIT', NULL, NULL, 'RUNNING', NULL,
                1700000000000, 'UTC', '2023-11-14', 1800, 1750,
                5000.0, 360.0, 320.0, 150,
                170, 170, 180, 250,
                300, 1.1, 40.0, 35.0,
                320, 3.2, 0.4,
                120.0, NULL, NULL, '1.0.0', 1700000100000$deletedAtValue
            )
            """.trimIndent(),
        )
    }

    private fun metrics() = DailyMetricsEntity(
        date = "2026-10-30",
        sleepDurationMin = 450,
        restingHeartRate = 58.0,
        hrvRmssdMs = 60.0,
        spo2Avg = 97.0,
        source = DailyMetricsSource.CSV,
        createdAt = 1L,
        updatedAt = 1L,
    )

    private fun checkIn() = DailyCheckInEntity(
        date = "2026-10-30",
        sleepQuality = 4,
        fatigue = 2,
        soreness = 1,
        stress = 2,
        illnessOrInjury = false,
        heatLevel = com.meucoach.core.model.HeatLevel.NONE,
        createdAt = 1L,
        updatedAt = 1L,
    )

    private fun profile() = AthleteProfileEntity(
        id = "athlete-1",
        birthDate = "1988-01-01",
        sex = Sex.MALE,
        heightCm = 174.0,
        weightKg = 97.0,
        restingHeartRate = 58,
        maxHeartRateObserved = 187,
        lactateThresholdHeartRate = null,
        thresholdPaceSecPerKm = null,
        vdot = null,
        vdotSource = null,
        vdotCalibratedAt = null,
        vdotReferenceDistanceM = null,
        vdotReferenceDurationSec = null,
        experience = Experience.BEGINNER,
        timezone = "America/Sao_Paulo",
        availabilityJson = "{}",
        goalJson = null,
        city = "Natal",
        latitude = -5.79,
        longitude = -35.21,
        units = Units.METRIC,
        treadmillAccess = false,
        name = "Rafael",
        avatarPath = null,
        createdAt = 1L,
        updatedAt = 2L,
    )

    private fun revision() = com.meucoach.core.data.db.entity.WeeklyPlanRevisionEntity(
        id = "2026-11-02-v2",
        weekStart = "2026-11-02",
        fromVersion = 1,
        toVersion = 2,
        fromInputsHash = null,
        toInputsHash = "inputs-2",
        fromAvailabilityHash = null,
        toAvailabilityHash = "availability-2",
        generatorVersion = "weekly-plan-v1",
        previousPlanJson = "{}",
        replacedSessionsJson = "[]",
        trigger = "USER_REQUEST",
        reason = "revisão",
        ruleIdsJson = "[]",
        evidenceIdsJson = "[]",
        confidence = com.meucoach.core.model.DataConfidence.MEDIUM,
        createdAt = 1L,
    )

    private fun alternate() = ActivityAlternateEntity(
        id = "alternate-1",
        activityId = "legacy",
        source = ActivitySource.TCX,
        sourceId = "tcx-source",
        sourceFileSha256 = "alternate-sha",
        rawFilePath = "imports/legacy.tcx",
        parserVersion = "1.0.0",
        importedAt = 1_700_000_200_000,
        sampleCount = 100,
        durationSec = 1_800,
        distanceM = 5_000.0,
    )

    private fun chatTurn(id: String, origin: String, inputsHash: String) = ChatTurnEntity(
        id = id,
        role = "COACH",
        title = "Foco",
        body = "Vamos manter os 40 min.",
        bulletsJson = "[\"Base\"]",
        origin = origin,
        inputsHash = inputsHash,
        weekStart = null,
        createdAt = 1L,
        expiresAt = 1L + 90L * 24 * 60 * 60 * 1000,
    )
}
