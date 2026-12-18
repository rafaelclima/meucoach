package com.meucoach.core.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// Room migrations arriving at schema versions 19..28, split by range (T-17 slice 5).
// MeuCoachDatabase.MIGRATION_* vals delegate here; bodies unchanged.
internal object DatabaseMigrationsV19ToV28 {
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
}
