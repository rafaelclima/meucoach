package com.meucoach.core.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// Room migration arriving at schema version 35 (ADR 0101, DAD-02/DAD-11).
internal object DatabaseMigrationsV35 {
    /**
     * Version 35 makes missing distance explicit and persists parser warnings.
     *
     * - `activities.hasDistance` and `laps.hasDistance` and
     *   `activity_alternates.hasDistance`: additive `INTEGER NOT NULL DEFAULT 1`.
     *   Legacy parsers wrote `0.0` as the absence sentinel, so rows with
     *   `distanceM <= 0.0` are backfilled to `hasDistance = 0`; measured
     *   distances stay `1`.
     * - `activities.importWarnings TEXT`: JSON array of pt-BR parser warnings;
     *   legacy rows stay `NULL` (no warnings recorded).
     *
     * No table is rebuilt and no value is lost; no `fallbackToDestructiveMigration`.
     */
    val MIGRATION_34_35 = object : Migration(34, 35) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE `activities` ADD COLUMN `hasDistance` INTEGER NOT NULL DEFAULT 1",
            )
            db.execSQL("ALTER TABLE `activities` ADD COLUMN `importWarnings` TEXT")
            db.execSQL(
                "ALTER TABLE `laps` ADD COLUMN `hasDistance` INTEGER NOT NULL DEFAULT 1",
            )
            db.execSQL(
                "ALTER TABLE `activity_alternates` ADD COLUMN `hasDistance` INTEGER NOT NULL DEFAULT 1",
            )
            db.execSQL("UPDATE `activities` SET `hasDistance` = 0 WHERE `distanceM` <= 0.0")
            db.execSQL("UPDATE `laps` SET `hasDistance` = 0 WHERE `distanceM` <= 0.0")
            db.execSQL("UPDATE `activity_alternates` SET `hasDistance` = 0 WHERE `distanceM` <= 0.0")
        }
    }
}
