package com.meucoach.core.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// Room migration arriving at schema version 34 (ADR 0097, Coach Livre).
internal object DatabaseMigrationsV34 {
    /**
     * Version 34 is purely additive on `chat_turns`: `traceJson TEXT` holds
     * the closed D-11 trace of a Coach Livre `CHAT` answer. Every legacy row
     * is preserved untouched with `traceJson = NULL`; new origins
     * (`CHAT`/`CHAT_SUMMARY`) are plain strings and need no schema change,
     * and the D-06 no-expiry sentinel lives in `expiresAt` values, which
     * already exist. No `fallbackToDestructiveMigration`.
     */
    val MIGRATION_33_34 = object : Migration(33, 34) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE chat_turns ADD COLUMN traceJson TEXT")
        }
    }
}
