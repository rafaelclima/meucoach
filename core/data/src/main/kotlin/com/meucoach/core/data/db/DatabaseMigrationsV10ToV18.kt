package com.meucoach.core.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// Room migrations arriving at schema versions 10..18, split by range (T-17 slice 5).
// MeuCoachDatabase.MIGRATION_* vals delegate here; bodies unchanged.
internal object DatabaseMigrationsV10ToV18 {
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
}
