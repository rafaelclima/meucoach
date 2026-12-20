package com.meucoach.core.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// Room migration arriving at schema version 32 (ADR 0093/T-44, recent running problem context).
internal object DatabaseMigrationsV32 {
    /**
     * Version 32 adds the optional self-reported recent running problem to the
     * profile.
     *
     * The column is nullable and additive with no backfill: legacy profiles
     * stay `NULL` (not answered), never a presumed "no problem", and every
     * existing value is preserved. No other table is touched.
     */
    val MIGRATION_31_32 = object : Migration(31, 32) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE `athlete_profile` ADD COLUMN `recentRunningProblem` INTEGER",
            )
        }
    }
}
