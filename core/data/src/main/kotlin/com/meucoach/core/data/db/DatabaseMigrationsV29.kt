package com.meucoach.core.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// Room migration arriving at schema version 29 (T-28/F-05).
internal object DatabaseMigrationsV29 {
    /**
     * Version 29 clears legacy implausible sleep durations (R-DATA-02, ADR 0049).
     *
     * Rows persisted before `SleepNightValidator` could store any duration;
     * values outside the plausible 180..840 minute range become `NULL`
     * (absent), never a short night. Only `sleepDurationMin` is touched and
     * only on rows already outside the range; plausible durations and every
     * other metric stay intact.
     */
    val MIGRATION_28_29 = object : Migration(28, 29) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "UPDATE `daily_metrics` SET `sleepDurationMin` = NULL " +
                    "WHERE `sleepDurationMin` IS NOT NULL " +
                    "AND (`sleepDurationMin` < 180 OR `sleepDurationMin` > 840)",
            )
        }
    }
}
