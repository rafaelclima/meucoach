package com.meucoach.core.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// Room migration arriving at schema version 33 (ADR 0095, custom race distances).
internal object DatabaseMigrationsV33 {
    /**
     * Version 33 replaces the closed `distance` enum text in `race_events` with
     * exact `distanceMeters` (REAL), backfilling the four canonical distances:
     * 5,000 / 10,000 / 21,097.5 / 42,195 m. Every other column is preserved.
     */
    val MIGRATION_32_33 = object : Migration(32, 33) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `race_events_new` (
                    `id` TEXT NOT NULL,
                    `distanceMeters` REAL NOT NULL,
                    `targetDate` TEXT NOT NULL,
                    `targetTimeSec` INTEGER,
                    `status` TEXT NOT NULL,
                    `activityId` TEXT,
                    `completionSource` TEXT,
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
                """
                INSERT INTO `race_events_new` (
                    `id`, `distanceMeters`, `targetDate`, `targetTimeSec`, `status`,
                    `activityId`, `completionSource`, `activeKey`, `createdAt`, `updatedAt`, `resolvedAt`
                )
                SELECT
                    `id`,
                    CASE `distance`
                        WHEN 'FIVE_K' THEN 5000.0
                        WHEN 'TEN_K' THEN 10000.0
                        WHEN 'HALF_MARATHON' THEN 21097.5
                        WHEN 'MARATHON' THEN 42195.0
                        ELSE 10000.0
                    END,
                    `targetDate`, `targetTimeSec`, `status`, `activityId`, `completionSource`,
                    `activeKey`, `createdAt`, `updatedAt`, `resolvedAt`
                FROM `race_events`
                """.trimIndent(),
            )
            db.execSQL("DROP TABLE `race_events`")
            db.execSQL("ALTER TABLE `race_events_new` RENAME TO `race_events`")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_race_events_targetDate` ON `race_events` (`targetDate`)",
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
}
