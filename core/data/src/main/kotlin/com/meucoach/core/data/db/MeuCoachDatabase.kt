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
        const val VERSION = 28
        const val NAME = "meucoach.db"

        /**
         * Version 1 was the initial local schema without the soft-delete marker.
         * Keeping the migration explicit prevents destructive upgrades when the
         * app is installed over an early build.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE activities ADD COLUMN deletedAt INTEGER")
            }
        }

        /**
         * Version 3 records files that describe an already stored activity.
         * Keeping them separate lets the canonical row be replaced by a richer
         * format without losing provenance.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `activity_alternates` (
                        `id` TEXT NOT NULL,
                        `activityId` TEXT NOT NULL,
                        `source` TEXT NOT NULL,
                        `sourceId` TEXT,
                        `sourceFileSha256` TEXT,
                        `rawFilePath` TEXT,
                        `parserVersion` TEXT NOT NULL,
                        `importedAt` INTEGER NOT NULL,
                        `sampleCount` INTEGER NOT NULL,
                        `durationSec` INTEGER NOT NULL,
                        `distanceM` REAL NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`activityId`) REFERENCES `activities`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_activity_alternates_activityId` " +
                        "ON `activity_alternates` (`activityId`)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_activity_alternates_sourceFileSha256` " +
                        "ON `activity_alternates` (`sourceFileSha256`)",
                )
            }
        }

        /**
         * Version 4 adds the single local athlete profile. It has no foreign
         * keys so it can be created safely on any existing install.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `athlete_profile` (
                        `id` TEXT NOT NULL,
                        `birthDate` TEXT NOT NULL,
                        `sex` TEXT NOT NULL,
                        `heightCm` REAL,
                        `weightKg` REAL,
                        `restingHeartRate` INTEGER,
                        `maxHeartRateObserved` INTEGER,
                        `lactateThresholdHeartRate` INTEGER,
                        `thresholdPaceSecPerKm` INTEGER,
                        `vdot` REAL,
                        `experience` TEXT NOT NULL,
                        `timezone` TEXT NOT NULL,
                        `availabilityJson` TEXT NOT NULL,
                        `goalJson` TEXT,
                        `city` TEXT,
                        `latitude` REAL,
                        `longitude` REAL,
                        `units` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
            }
        }

        /**
         * Version 5 stores the daily subjective check-in by local date.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_check_ins` (
                        `date` TEXT NOT NULL,
                        `sleepQuality` INTEGER NOT NULL,
                        `fatigue` INTEGER NOT NULL,
                        `soreness` INTEGER NOT NULL,
                        `stress` INTEGER NOT NULL,
                        `illnessOrInjury` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`date`)
                    )
                    """.trimIndent(),
                )
            }
        }

        /**
         * Version 6 stores daily sleep, RHR, HRV and SpO2 from CSV/Health Connect.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_metrics` (
                        `date` TEXT NOT NULL,
                        `sleepDurationMin` INTEGER,
                        `restingHeartRate` REAL,
                        `hrvRmssdMs` REAL,
                        `spo2Avg` REAL,
                        `source` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`date`)
                    )
                    """.trimIndent(),
                )
            }
        }

        /**
         * Version 7 persists the generated weekly plan and its sessions.
         */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `weekly_plans` (
                        `weekStart` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `confidence` TEXT NOT NULL,
                        `rationale` TEXT NOT NULL,
                        `weeklyMinutes` INTEGER NOT NULL,
                        `longRunMinutes` INTEGER,
                        `qualityCount` INTEGER NOT NULL,
                        `ruleIdsJson` TEXT NOT NULL,
                        `evidenceIdsJson` TEXT NOT NULL,
                        PRIMARY KEY(`weekStart`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `planned_sessions` (
                        `id` TEXT NOT NULL,
                        `weekStart` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `durationMin` INTEGER,
                        `rationale` TEXT NOT NULL,
                        `ruleIdsJson` TEXT NOT NULL,
                        `evidenceIdsJson` TEXT NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`weekStart`) REFERENCES `weekly_plans`(`weekStart`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_planned_sessions_weekStart` " +
                        "ON `planned_sessions` (`weekStart`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_planned_sessions_date` " +
                        "ON `planned_sessions` (`date`)",
                )
            }
        }

        /**
         * Version 8 records the completion state of each planned session.
         */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `planned_sessions` ADD COLUMN `status` TEXT NOT NULL DEFAULT 'PLANNED'",
                )
                db.execSQL("ALTER TABLE `planned_sessions` ADD COLUMN `skipReason` TEXT")
                db.execSQL("ALTER TABLE `planned_sessions` ADD COLUMN `completedAt` INTEGER")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `daily_check_ins` ADD COLUMN `heatLevel` TEXT NOT NULL DEFAULT 'NONE'",
                )
                db.execSQL(
                    "ALTER TABLE `athlete_profile` ADD COLUMN `treadmillAccess` INTEGER NOT NULL DEFAULT 0",
                )
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `athlete_profile` ADD COLUMN `name` TEXT")
                db.execSQL("ALTER TABLE `athlete_profile` ADD COLUMN `avatarPath` TEXT")
            }
        }

        /**
         * Version 11 adds the single daily prescription (ADR 0023), the plan
         * creation date used to cut adherence (N-02) and objective targets on
         * planned sessions (N-01). Legacy plans fall back to their week start,
         * which never hides a session that already existed.
         */
        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_prescriptions` (
                        `id` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `plannedSessionId` TEXT,
                        `plannedType` TEXT,
                        `plannedTitle` TEXT,
                        `plannedDurationMin` INTEGER,
                        `prescribedType` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `prescribedDurationMin` INTEGER,
                        `targetsJson` TEXT NOT NULL,
                        `adjustment` TEXT NOT NULL,
                        `rationale` TEXT NOT NULL,
                        `ruleIdsJson` TEXT NOT NULL,
                        `evidenceIdsJson` TEXT NOT NULL,
                        `confidence` TEXT NOT NULL,
                        `engineVersion` TEXT NOT NULL,
                        `inputsHash` TEXT NOT NULL,
                        `supersedesId` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_daily_prescriptions_date` " +
                        "ON `daily_prescriptions` (`date`)",
                )
                db.execSQL(
                    "ALTER TABLE `weekly_plans` ADD COLUMN `createdOn` TEXT NOT NULL DEFAULT ''",
                )
                db.execSQL("UPDATE `weekly_plans` SET `createdOn` = `weekStart` WHERE `createdOn` = ''")
                db.execSQL(
                    "ALTER TABLE `planned_sessions` ADD COLUMN `targetsJson` TEXT NOT NULL DEFAULT '{}'",
                )
            }
        }

        /**
         * Version 12 introduces session executions and completion evidence
         * (ADR 0024). Historical `DONE` rows are not rewritten as truth: they
         * become `LEGACY_UNVERIFIED`. `SKIPPED` becomes `CLOSED/USER_SKIPPED`.
         */
        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `session_executions` (
                        `id` TEXT NOT NULL,
                        `plannedSessionId` TEXT,
                        `activityId` TEXT,
                        `startedAt` INTEGER,
                        `endedAt` INTEGER,
                        `pausesJson` TEXT NOT NULL,
                        `durationSec` INTEGER NOT NULL,
                        `distanceM` REAL,
                        `rpe` INTEGER,
                        `source` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_session_executions_plannedSessionId` " +
                        "ON `session_executions` (`plannedSessionId`)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_session_executions_activityId` " +
                        "ON `session_executions` (`activityId`)",
                )
                db.execSQL("ALTER TABLE `planned_sessions` ADD COLUMN `completionEvidence` TEXT")
                db.execSQL("ALTER TABLE `planned_sessions` ADD COLUMN `executionId` TEXT")
                db.execSQL("ALTER TABLE `planned_sessions` ADD COLUMN `activityId` TEXT")
                db.execSQL("ALTER TABLE `planned_sessions` ADD COLUMN `closureReason` TEXT")
                db.execSQL("ALTER TABLE `planned_sessions` ADD COLUMN `closedAt` INTEGER")
                db.execSQL(
                    "UPDATE `planned_sessions` SET `completionEvidence` = 'LEGACY_UNVERIFIED' " +
                        "WHERE `status` = 'DONE'",
                )
                db.execSQL(
                    "UPDATE `planned_sessions` SET `status` = 'CLOSED', " +
                        "`closureReason` = 'USER_SKIPPED', " +
                        "`closedAt` = COALESCE(`completedAt`, " +
                        "CAST(strftime('%s', 'now') AS INTEGER) * 1000) " +
                        "WHERE `status` = 'SKIPPED'",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_planned_sessions_activityId` " +
                        "ON `planned_sessions` (`activityId`)",
                )
            }
        }

        /**
         * Version 13 adds versioned plan revisions (ADR 0028). Legacy plans keep
         * `version = 1` and unknown hashes; migration never invents a historical
         * inputs or availability hash. The availability baseline is captured
         * explicitly after the migration, when the current profile is known.
         */
        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `weekly_plans` ADD COLUMN `version` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `weekly_plans` ADD COLUMN `revisionReason` TEXT")
                db.execSQL("ALTER TABLE `weekly_plans` ADD COLUMN `revisedAt` INTEGER")
                db.execSQL("ALTER TABLE `weekly_plans` ADD COLUMN `inputsHash` TEXT")
                db.execSQL("ALTER TABLE `weekly_plans` ADD COLUMN `availabilityHash` TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `weekly_plan_revisions` (
                        `id` TEXT NOT NULL,
                        `weekStart` TEXT NOT NULL,
                        `fromVersion` INTEGER NOT NULL,
                        `toVersion` INTEGER NOT NULL,
                        `fromInputsHash` TEXT,
                        `toInputsHash` TEXT NOT NULL,
                        `fromAvailabilityHash` TEXT,
                        `toAvailabilityHash` TEXT NOT NULL,
                        `generatorVersion` TEXT NOT NULL,
                        `previousPlanJson` TEXT NOT NULL,
                        `replacedSessionsJson` TEXT NOT NULL,
                        `trigger` TEXT NOT NULL,
                        `reason` TEXT NOT NULL,
                        `ruleIdsJson` TEXT NOT NULL,
                        `evidenceIdsJson` TEXT NOT NULL,
                        `confidence` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`weekStart`) REFERENCES `weekly_plans`(`weekStart`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_weekly_plan_revisions_weekStart` " +
                        "ON `weekly_plan_revisions` (`weekStart`)",
                )
            }
        }

        /**
         * Version 14 separates planning provenance from the last evaluated
         * checkpoint and records the temporal context hash (ADR 0031). Legacy
         * plans/revisions keep every new field `NULL`: migration never invents a
         * fingerprint that was not evaluated.
         */
        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `weekly_plans` ADD COLUMN `generatedFromFingerprintVersion` TEXT")
                db.execSQL("ALTER TABLE `weekly_plans` ADD COLUMN `generatedFromFingerprint` TEXT")
                db.execSQL("ALTER TABLE `weekly_plans` ADD COLUMN `generatedFromProfileSnapshotJson` TEXT")
                db.execSQL("ALTER TABLE `weekly_plans` ADD COLUMN `lastEvaluatedFingerprintVersion` TEXT")
                db.execSQL("ALTER TABLE `weekly_plans` ADD COLUMN `lastEvaluatedFingerprint` TEXT")
                db.execSQL("ALTER TABLE `weekly_plans` ADD COLUMN `temporalContextHash` TEXT")
                db.execSQL("ALTER TABLE `weekly_plan_revisions` ADD COLUMN `fromFingerprintVersion` TEXT")
                db.execSQL("ALTER TABLE `weekly_plan_revisions` ADD COLUMN `fromFingerprint` TEXT")
                db.execSQL("ALTER TABLE `weekly_plan_revisions` ADD COLUMN `fromProfileSnapshotJson` TEXT")
                db.execSQL("ALTER TABLE `weekly_plan_revisions` ADD COLUMN `fromTemporalContextHash` TEXT")
                db.execSQL("ALTER TABLE `weekly_plan_revisions` ADD COLUMN `toFingerprintVersion` TEXT")
                db.execSQL("ALTER TABLE `weekly_plan_revisions` ADD COLUMN `toFingerprint` TEXT")
                db.execSQL("ALTER TABLE `weekly_plan_revisions` ADD COLUMN `toProfileSnapshotJson` TEXT")
                db.execSQL("ALTER TABLE `weekly_plan_revisions` ADD COLUMN `toTemporalContextHash` TEXT")
            }
        }

        /**
         * Version 15 adds race events (ADR 0030 / C3-G1).
         *
         * The table starts empty: `TrainingGoal` is a declared objective, not a
         * performed race, so the migration never infers an event or a completion.
         * `activeKey` enforces at most one PLANNED event and `activityId` is
         * cleared by the foreign key when an activity is permanently deleted.
         */
        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `race_events` (
                        `id` TEXT NOT NULL,
                        `distance` TEXT NOT NULL,
                        `targetDate` TEXT NOT NULL,
                        `targetTimeSec` INTEGER,
                        `status` TEXT NOT NULL,
                        `activityId` TEXT,
                        `activeKey` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `resolvedAt` INTEGER,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`activityId`) REFERENCES `activities`(`id`)
                            ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_race_events_targetDate` " +
                        "ON `race_events` (`targetDate`)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_race_events_activityId` " +
                        "ON `race_events` (`activityId`)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_race_events_activeKey` " +
                        "ON `race_events` (`activeKey`)",
                )
            }
        }

        /**
         * Version 16 adds the completion source to race events (ADR 0032).
         *
         * The column is nullable on purpose: completed events created before
         * C3-06 were always explicit, so `NULL` is read as `USER` and the
         * migration does not rewrite history. New explicit completions write
         * `USER`; inferred ones write `AUTO_IMPORT`.
         */
        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `race_events` ADD COLUMN `completionSource` TEXT")
            }
        }

        /**
         * Version 17 adds calibration provenance for race prediction (ADR 0036).
         *
         * All columns are nullable: a legacy VDOT has unknown source/date and
         * therefore does not generate a prediction until the user recalibrates.
         */
        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `athlete_profile` ADD COLUMN `vdotSource` TEXT")
                db.execSQL("ALTER TABLE `athlete_profile` ADD COLUMN `vdotCalibratedAt` TEXT")
                db.execSQL("ALTER TABLE `athlete_profile` ADD COLUMN `vdotReferenceDistanceM` REAL")
                db.execSQL("ALTER TABLE `athlete_profile` ADD COLUMN `vdotReferenceDurationSec` INTEGER")
            }
        }

        /**
         * Version 18 persists the quality decision trail (ADR 0048 §2.3).
         *
         * All columns are additive and nullable except `generatorVersion`,
         * which defaults to the last v6 engine: legacy plans read as
         * generator-made, never as unknown. No row is rewritten.
         *
         * `qualityKind` is not in the ADR table but the round-trip needs it:
         * without the column the kind would be silently dropped on every
         * read. It is nullable and additive like the other decision columns.
         */
        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `weekly_plans` ADD COLUMN `generatorVersion` " +
                        "TEXT NOT NULL DEFAULT 'weekly-plan-v6'",
                )
                db.execSQL("ALTER TABLE `planned_sessions` ADD COLUMN `structureJson` TEXT")
                db.execSQL("ALTER TABLE `planned_sessions` ADD COLUMN `qualityKind` TEXT")
                db.execSQL("ALTER TABLE `planned_sessions` ADD COLUMN `planDecisionCode` TEXT")
                db.execSQL("ALTER TABLE `planned_sessions` ADD COLUMN `planDecisionDetail` TEXT")
                db.execSQL("ALTER TABLE `daily_prescriptions` ADD COLUMN `structureJson` TEXT")
                db.execSQL("ALTER TABLE `daily_prescriptions` ADD COLUMN `qualityBlockReason` TEXT")
                db.execSQL("ALTER TABLE `daily_prescriptions` ADD COLUMN `decisionDetail` TEXT")
                db.execSQL("ALTER TABLE `daily_prescriptions` ADD COLUMN `unlockHint` TEXT")
            }
        }

        /**
         * Version 19 adds the local IA Coach memory (ADR 0052).
         *
         * Both tables start empty: no historical conversation is invented by the
         * migration, and no existing table is rewritten. Revoking the opt-in
         * deletes only these rows; export/delete include them explicitly.
         */
        val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `coach_messages` (
                        `id` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `inputsHash` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `body` TEXT NOT NULL,
                        `bulletsJson` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_coach_messages_createdAt` " +
                        "ON `coach_messages` (`createdAt`)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_coach_messages_kind_inputsHash` " +
                        "ON `coach_messages` (`kind`, `inputsHash`)",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `coach_summaries` (
                        `weekStart` TEXT NOT NULL,
                        `inputsHash` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `body` TEXT NOT NULL,
                        `bulletsJson` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`weekStart`)
                    )
                    """.trimIndent(),
                )
            }
        }

        /**
         * Version 20 unifies the Coach memory into `chat_turns` (ADR 0054).
         *
         * The table is created empty and backfilled from `coach_messages`
         * (90 d TTL) and `coach_summaries` (180 d TTL). Corrupted rows — blank
         * title/body or a provider payload stored as a JSON object — are
         * skipped, mirroring the repository filters; the v19 tables stay
         * untouched for a safe downgrade.
         */
        val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `chat_turns` (
                        `id` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `body` TEXT NOT NULL,
                        `bulletsJson` TEXT NOT NULL,
                        `origin` TEXT NOT NULL,
                        `weekStart` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        `expiresAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_chat_turns_createdAt` " +
                        "ON `chat_turns` (`createdAt`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_chat_turns_expiresAt` " +
                        "ON `chat_turns` (`expiresAt`)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_chat_turns_origin_weekStart` " +
                        "ON `chat_turns` (`origin`, `weekStart`)",
                )
                db.execSQL(
                    """
                    INSERT INTO `chat_turns`
                        (`id`, `role`, `title`, `body`, `bulletsJson`, `origin`,
                         `weekStart`, `createdAt`, `expiresAt`)
                    SELECT 'message-' || `id`, 'COACH', `title`, `body`, `bulletsJson`,
                        `kind`, NULL, `createdAt`, `createdAt` + 7776000000
                    FROM `coach_messages`
                    WHERE TRIM(`title`) != ''
                        AND TRIM(`body`) != ''
                        AND TRIM(`body`) NOT LIKE '{%'
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO `chat_turns`
                        (`id`, `role`, `title`, `body`, `bulletsJson`, `origin`,
                         `weekStart`, `createdAt`, `expiresAt`)
                    SELECT 'summary-' || `weekStart`, 'COACH', `title`, `body`, `bulletsJson`,
                        'SUMMARY', `weekStart`, `createdAt`, `createdAt` + 15552000000
                    FROM `coach_summaries`
                    WHERE TRIM(`title`) != ''
                        AND TRIM(`body`) != ''
                        AND TRIM(`body`) NOT LIKE '{%'
                    """.trimIndent(),
                )
            }
        }

        /**
         * Version 21 retires the v19 tables: `chat_turns` is the single Coach
         * memory (ADR 0055).
         *
         * `inputsHash` is added first and backfilled from the v19 tables while
         * they still exist — they are the only source of the motor context for
         * legacy rows, and the visibility rules need it. Rows the backfill
         * cannot match keep `NULL`, which never hides a turn. The unique
         * `(origin, inputsHash)` index restores the v19 write-once guarantee
         * (`NULL` rows never conflict in SQLite); v20 states reachable through
         * the dual write cannot violate it, because the v19 unique
         * `(kind, inputsHash)` allowed only one message per context.
         */
        val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `chat_turns` ADD COLUMN `inputsHash` TEXT")
                db.execSQL(
                    """
                    UPDATE `chat_turns`
                    SET `inputsHash` = (
                        SELECT `m`.`inputsHash` FROM `coach_messages` AS `m`
                        WHERE `chat_turns`.`id` = 'message-' || `m`.`id`
                    )
                    WHERE `origin` IN ('EXPLAIN', 'REVIEW')
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    UPDATE `chat_turns`
                    SET `inputsHash` = (
                        SELECT `s`.`inputsHash` FROM `coach_summaries` AS `s`
                        WHERE `chat_turns`.`id` = 'summary-' || `s`.`weekStart`
                    )
                    WHERE `origin` = 'SUMMARY'
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_chat_turns_origin_inputsHash` " +
                        "ON `chat_turns` (`origin`, `inputsHash`)",
                )
                db.execSQL("DROP TABLE `coach_messages`")
                db.execSQL("DROP TABLE `coach_summaries`")
            }
        }

        /**
         * Version 22 persists the athlete's typed turns (ADR 0056 fatia 5).
         *
         * `origin` becomes nullable for `YOU` rows, which SQLite cannot do in
         * place, so the table is rebuilt: same columns in the same order,
         * rows copied verbatim, then the four indexes recreated. Coach rows
         * are untouched and the unique `(origin, …)` indexes keep working
         * (`NULL` never conflicts in SQLite).
         */
        val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE `chat_turns_new` (
                        `id` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `body` TEXT NOT NULL,
                        `bulletsJson` TEXT NOT NULL,
                        `origin` TEXT,
                        `weekStart` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        `expiresAt` INTEGER NOT NULL,
                        `inputsHash` TEXT,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "INSERT INTO `chat_turns_new` " +
                        "(`id`, `role`, `title`, `body`, `bulletsJson`, `origin`, " +
                        "`weekStart`, `createdAt`, `expiresAt`, `inputsHash`) " +
                        "SELECT `id`, `role`, `title`, `body`, `bulletsJson`, `origin`, " +
                        "`weekStart`, `createdAt`, `expiresAt`, `inputsHash` " +
                        "FROM `chat_turns`",
                )
                db.execSQL("DROP TABLE `chat_turns`")
                db.execSQL("ALTER TABLE `chat_turns_new` RENAME TO `chat_turns`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_chat_turns_createdAt` " +
                        "ON `chat_turns` (`createdAt`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_chat_turns_expiresAt` " +
                        "ON `chat_turns` (`expiresAt`)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_chat_turns_origin_weekStart` " +
                        "ON `chat_turns` (`origin`, `weekStart`)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_chat_turns_origin_inputsHash` " +
                        "ON `chat_turns` (`origin`, `inputsHash`)",
                )
            }
        }

        /**
         * Version 23 stores the athlete's usual training time so reminders can
         * run before the workout instead of at a fixed hour. Legacy rows keep
         * `NULL`; the app then keeps its previous 07:00/18:00 schedule.
         */
        val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `athlete_profile` " +
                        "ADD COLUMN `preferredTrainingTimeMinutes` INTEGER",
                )
            }
        }

        /**
         * Version 24 caches hourly weather for a city centroid (ADR 0079).
         * The table starts empty; no historical weather is invented for
         * profiles that already existed.
         */
        val MIGRATION_23_24 = object : Migration(23, 24) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `weather_snapshots` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `locationKey` TEXT NOT NULL,
                        `validAtEpochSec` INTEGER NOT NULL,
                        `fetchedAtEpochSec` INTEGER NOT NULL,
                        `temperatureC` REAL,
                        `dewPointC` REAL,
                        `apparentTemperatureC` REAL,
                        `relativeHumidityPct` REAL,
                        `precipitationProbabilityPct` REAL,
                        `weatherCode` INTEGER,
                        `windSpeedKph` REAL,
                        `source` TEXT NOT NULL,
                        `timezone` TEXT NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS " +
                        "`index_weather_snapshots_locationKey_validAtEpochSec` " +
                        "ON `weather_snapshots` (`locationKey`, `validAtEpochSec`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_weather_snapshots_fetchedAtEpochSec` " +
                        "ON `weather_snapshots` (`fetchedAtEpochSec`)",
                )
            }
        }

        /**
         * Version 25 persists the provenance of the heat adjustment actually
         * applied to a prescription (ADR 0079 §2.3/B3). Legacy rows keep every
         * column `NULL`: the migration never invents a source or a forecast
         * value, and the rationale remains the only historical trace.
         */
        val MIGRATION_24_25 = object : Migration(24, 25) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `daily_prescriptions` ADD COLUMN `heatSource` TEXT")
                db.execSQL("ALTER TABLE `daily_prescriptions` ADD COLUMN `heatValidAtEpochSec` INTEGER")
                db.execSQL("ALTER TABLE `daily_prescriptions` ADD COLUMN `heatFetchedAtEpochSec` INTEGER")
                db.execSQL("ALTER TABLE `daily_prescriptions` ADD COLUMN `heatTemperatureC` REAL")
                db.execSQL("ALTER TABLE `daily_prescriptions` ADD COLUMN `heatDewPointC` REAL")
            }
        }

        val MIGRATION_25_26 = object : Migration(25, 26) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `athlete_profile` ADD COLUMN `dayPreferencesJson` TEXT")
            }
        }

        /**
         * Version 27 adds provenance to the Coach memory (ADR 0084 D13).
         * Both columns are nullable and additive: legacy turns keep `NULL`
         * and the migration never invents a transport or model.
         */
        val MIGRATION_26_27 = object : Migration(26, 27) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `chat_turns` ADD COLUMN `transport` TEXT")
                db.execSQL("ALTER TABLE `chat_turns` ADD COLUMN `model` TEXT")
            }
        }

        /**
         * Version 28 adds workout modality (ADR 0085): where each activity,
         * alternate and execution happened, with who stated it. Additive with
         * honest UNKNOWN defaults; the backfill only claims what the stored
         * sport/sub-sport already states — anything unstated stays UNKNOWN
         * instead of being affirmed as outdoor. Alternates have no sport
         * column, so they stay UNKNOWN until a future import records theirs.
         */
        val MIGRATION_27_28 = object : Migration(27, 28) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `activities` ADD COLUMN `modality` TEXT NOT NULL DEFAULT 'UNKNOWN'",
                )
                db.execSQL("ALTER TABLE `activities` ADD COLUMN `modalitySource` TEXT")
                db.execSQL("ALTER TABLE `activities` ADD COLUMN `inclinePercent` REAL")
                db.execSQL(
                    "UPDATE `activities` SET `modality` = 'TREADMILL', `modalitySource` = 'PARSER' " +
                        "WHERE `sport` = 'TREADMILL' " +
                        "OR lower(`subSport`) IN ('treadmill', 'indoor_running')",
                )
                db.execSQL(
                    "UPDATE `activities` SET `modality` = 'OUTDOOR', `modalitySource` = 'PARSER' " +
                        "WHERE `modality` = 'UNKNOWN' AND `sport` = 'RUNNING' " +
                        "AND lower(`subSport`) IN ('street', 'track', 'trail')",
                )
                db.execSQL(
                    "ALTER TABLE `activity_alternates` ADD COLUMN `modality` TEXT NOT NULL DEFAULT 'UNKNOWN'",
                )
                db.execSQL("ALTER TABLE `activity_alternates` ADD COLUMN `modalitySource` TEXT")
                db.execSQL(
                    "ALTER TABLE `session_executions` ADD COLUMN `modality` TEXT NOT NULL DEFAULT 'UNKNOWN'",
                )
            }
        }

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
            )
            .build()
    }
}
