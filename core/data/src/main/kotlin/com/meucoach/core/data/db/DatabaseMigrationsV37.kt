package com.meucoach.core.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// Room migration arriving at schema version 37 (ADR 0031 amendment).
internal object DatabaseMigrationsV37 {
    /**
     * Version 37 persists the last evaluated RaceEvent context so a change to
     * the active race, event dates or recovery window can trigger a revision.
     *
     * - `weekly_plans.lastEvaluatedRaceContextHash TEXT`: nullable additive
     *   column. Legacy rows stay `NULL` (baseline captured on next evaluation
     *   without firing a change), with no rebuild or backfill.
     */
    val MIGRATION_36_37 = object : Migration(36, 37) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE `weekly_plans` ADD COLUMN `lastEvaluatedRaceContextHash` TEXT",
            )
        }
    }
}
