package com.meucoach.core.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// Room migration arriving at schema version 31 (ADR 0092/T-42, low-impact walk).
internal object DatabaseMigrationsV31 {
    /**
     * Version 31 adds the accepted low-impact walk marker to session executions.
     *
     * The column is additive with default 0 and no backfill: legacy executions
     * are runs, never walks promoted retroactively, and every existing value
     * is preserved. No other table is touched.
     */
    val MIGRATION_30_31 = object : Migration(30, 31) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE `session_executions` ADD COLUMN `lowImpact` INTEGER NOT NULL DEFAULT 0",
            )
        }
    }
}
