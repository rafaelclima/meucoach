package com.meucoach.core.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// Room migration arriving at schema version 30 (ADR 0091/T-40, R-START-02).
internal object DatabaseMigrationsV30 {
    /**
     * Version 30 adds the optional focal-pain report to the daily check-in.
     *
     * The three columns are additive and nullable with no backfill: legacy
     * rows read as not answered (`NULL`), never as 0 or false, and every
     * existing check-in value is preserved. No other table is touched.
     */
    val MIGRATION_29_30 = object : Migration(29, 30) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `daily_check_ins` ADD COLUMN `painLevel0to10` INTEGER")
            db.execSQL("ALTER TABLE `daily_check_ins` ADD COLUMN `gaitAltered` INTEGER")
            db.execSQL("ALTER TABLE `daily_check_ins` ADD COLUMN `painWorseNextDay` INTEGER")
        }
    }
}
