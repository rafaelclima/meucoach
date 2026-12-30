package com.meucoach.core.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.meucoach.core.data.db.dao.ActivityAlternateDao
import com.meucoach.core.data.db.dao.ActivityDao
import com.meucoach.core.data.db.dao.AthleteProfileDao
import com.meucoach.core.data.db.dao.ChatTurnDao
import com.meucoach.core.data.db.dao.DailyCheckInDao
import com.meucoach.core.data.db.dao.DailyMetricsDao
import com.meucoach.core.data.db.dao.DailyPrescriptionDao
import com.meucoach.core.data.db.dao.ImportJobDao
import com.meucoach.core.data.db.dao.LapDao
import com.meucoach.core.data.db.dao.RaceEventDao
import com.meucoach.core.data.db.dao.SampleBlobDao
import com.meucoach.core.data.db.dao.SessionExecutionDao
import com.meucoach.core.data.db.dao.TrainingPlanDao
import com.meucoach.core.data.db.dao.WeatherSnapshotDao
import com.meucoach.core.data.db.dao.WeeklyPlanRevisionDao
import com.meucoach.core.data.db.entity.ActivityAlternateEntity
import com.meucoach.core.data.db.entity.ActivityEntity
import com.meucoach.core.data.db.entity.AthleteProfileEntity
import com.meucoach.core.data.db.entity.ChatTurnEntity
import com.meucoach.core.data.db.entity.DailyCheckInEntity
import com.meucoach.core.data.db.entity.DailyMetricsEntity
import com.meucoach.core.data.db.entity.DailyPrescriptionEntity
import com.meucoach.core.data.db.entity.ImportJobEntity
import com.meucoach.core.data.db.entity.LapEntity
import com.meucoach.core.data.db.entity.PlannedSessionEntity
import com.meucoach.core.data.db.entity.RaceEventEntity
import com.meucoach.core.data.db.entity.SampleBlobEntity
import com.meucoach.core.data.db.entity.SessionExecutionEntity
import com.meucoach.core.data.db.entity.WeatherSnapshotEntity
import com.meucoach.core.data.db.entity.WeeklyPlanEntity
import com.meucoach.core.data.db.entity.WeeklyPlanRevisionEntity

@Database(
    entities = [
        ActivityEntity::class,
        LapEntity::class,
        SampleBlobEntity::class,
        ImportJobEntity::class,
        ActivityAlternateEntity::class,
        AthleteProfileEntity::class,
        DailyCheckInEntity::class,
        DailyMetricsEntity::class,
        WeeklyPlanEntity::class,
        PlannedSessionEntity::class,
        DailyPrescriptionEntity::class,
        SessionExecutionEntity::class,
        WeeklyPlanRevisionEntity::class,
        RaceEventEntity::class,
        ChatTurnEntity::class,
        WeatherSnapshotEntity::class,
    ],
    version = MeuCoachDatabase.VERSION,
    exportSchema = true,
)
abstract class MeuCoachDatabase : RoomDatabase() {
    abstract fun activityDao(): ActivityDao

    abstract fun activityAlternateDao(): ActivityAlternateDao

    abstract fun lapDao(): LapDao

    abstract fun sampleBlobDao(): SampleBlobDao

    abstract fun importJobDao(): ImportJobDao

    abstract fun profileDao(): AthleteProfileDao

    abstract fun dailyCheckInDao(): DailyCheckInDao

    abstract fun dailyMetricsDao(): DailyMetricsDao

    abstract fun trainingPlanDao(): TrainingPlanDao

    abstract fun dailyPrescriptionDao(): DailyPrescriptionDao

    abstract fun sessionExecutionDao(): SessionExecutionDao

    abstract fun weeklyPlanRevisionDao(): WeeklyPlanRevisionDao

    abstract fun raceEventDao(): RaceEventDao

    abstract fun chatTurnDao(): ChatTurnDao

    abstract fun weatherSnapshotDao(): WeatherSnapshotDao

    companion object {
        const val VERSION = 37
        const val NAME = "meucoach.db"

        // Migration bodies live in DatabaseMigrationsV* by version range
        // (T-17 slice 5); these vals keep the historical API used by tests.
        val MIGRATION_1_2: Migration = DatabaseMigrationsV1ToV9.MIGRATION_1_2

        val MIGRATION_2_3: Migration = DatabaseMigrationsV1ToV9.MIGRATION_2_3

        val MIGRATION_3_4: Migration = DatabaseMigrationsV1ToV9.MIGRATION_3_4

        val MIGRATION_4_5: Migration = DatabaseMigrationsV1ToV9.MIGRATION_4_5

        val MIGRATION_5_6: Migration = DatabaseMigrationsV1ToV9.MIGRATION_5_6

        val MIGRATION_6_7: Migration = DatabaseMigrationsV1ToV9.MIGRATION_6_7

        val MIGRATION_7_8: Migration = DatabaseMigrationsV1ToV9.MIGRATION_7_8

        val MIGRATION_8_9: Migration = DatabaseMigrationsV1ToV9.MIGRATION_8_9

        val MIGRATION_9_10: Migration = DatabaseMigrationsV10ToV18.MIGRATION_9_10

        val MIGRATION_10_11: Migration = DatabaseMigrationsV10ToV18.MIGRATION_10_11

        val MIGRATION_11_12: Migration = DatabaseMigrationsV10ToV18.MIGRATION_11_12

        val MIGRATION_12_13: Migration = DatabaseMigrationsV10ToV18.MIGRATION_12_13

        val MIGRATION_13_14: Migration = DatabaseMigrationsV10ToV18.MIGRATION_13_14

        val MIGRATION_14_15: Migration = DatabaseMigrationsV10ToV18.MIGRATION_14_15

        val MIGRATION_15_16: Migration = DatabaseMigrationsV10ToV18.MIGRATION_15_16

        val MIGRATION_16_17: Migration = DatabaseMigrationsV10ToV18.MIGRATION_16_17

        val MIGRATION_17_18: Migration = DatabaseMigrationsV10ToV18.MIGRATION_17_18

        val MIGRATION_18_19: Migration = DatabaseMigrationsV19ToV28.MIGRATION_18_19

        val MIGRATION_19_20: Migration = DatabaseMigrationsV19ToV28.MIGRATION_19_20

        val MIGRATION_20_21: Migration = DatabaseMigrationsV19ToV28.MIGRATION_20_21

        val MIGRATION_21_22: Migration = DatabaseMigrationsV19ToV28.MIGRATION_21_22

        val MIGRATION_22_23: Migration = DatabaseMigrationsV19ToV28.MIGRATION_22_23

        val MIGRATION_23_24: Migration = DatabaseMigrationsV19ToV28.MIGRATION_23_24

        val MIGRATION_24_25: Migration = DatabaseMigrationsV19ToV28.MIGRATION_24_25

        val MIGRATION_25_26: Migration = DatabaseMigrationsV19ToV28.MIGRATION_25_26

        val MIGRATION_26_27: Migration = DatabaseMigrationsV19ToV28.MIGRATION_26_27

        val MIGRATION_27_28: Migration = DatabaseMigrationsV19ToV28.MIGRATION_27_28

        val MIGRATION_28_29: Migration = DatabaseMigrationsV29.MIGRATION_28_29

        val MIGRATION_29_30: Migration = DatabaseMigrationsV30.MIGRATION_29_30

        val MIGRATION_30_31: Migration = DatabaseMigrationsV31.MIGRATION_30_31

        val MIGRATION_31_32: Migration = DatabaseMigrationsV32.MIGRATION_31_32

        val MIGRATION_32_33: Migration = DatabaseMigrationsV33.MIGRATION_32_33

        val MIGRATION_33_34: Migration = DatabaseMigrationsV34.MIGRATION_33_34

        val MIGRATION_34_35: Migration = DatabaseMigrationsV35.MIGRATION_34_35

        val MIGRATION_35_36: Migration = DatabaseMigrationsV36.MIGRATION_35_36

        val MIGRATION_36_37: Migration = DatabaseMigrationsV37.MIGRATION_36_37

        fun create(context: Context): MeuCoachDatabase = Room
            .databaseBuilder(context, MeuCoachDatabase::class.java, NAME)
            .addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8,
                MIGRATION_8_9,
                MIGRATION_9_10,
                MIGRATION_10_11,
                MIGRATION_11_12,
                MIGRATION_12_13,
                MIGRATION_13_14,
                MIGRATION_14_15,
                MIGRATION_15_16,
                MIGRATION_16_17,
                MIGRATION_17_18,
                MIGRATION_18_19,
                MIGRATION_19_20,
                MIGRATION_20_21,
                MIGRATION_21_22,
                MIGRATION_22_23,
                MIGRATION_23_24,
                MIGRATION_24_25,
                MIGRATION_25_26,
                MIGRATION_26_27,
                MIGRATION_27_28,
                MIGRATION_28_29,
                MIGRATION_29_30,
                MIGRATION_30_31,
                MIGRATION_31_32,
                MIGRATION_32_33,
                MIGRATION_33_34,
                MIGRATION_34_35,
                MIGRATION_35_36,
                MIGRATION_36_37,
            )
            .build()
    }
}
