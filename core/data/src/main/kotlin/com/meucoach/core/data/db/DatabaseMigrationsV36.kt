package com.meucoach.core.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// Room migration arriving at schema version 36 (ADR 0107, PRD-08).
internal object DatabaseMigrationsV36 {
    /**
     * Version 36 stores the user's own RPE/note for an imported run as a
     * record-only feedback (ADR 0107):
     *
     * - `activities.userRpe INTEGER`: nullable 1–10.
     * - `activities.userNote TEXT`: nullable, trimmed, max 200 chars.
     * - `activities.userFeedbackAt INTEGER`: nullable epoch ms; present only
     *   when RPE or note exists.
     *
     * Additive columns only: no rebuild, no backfill (legacy rows stay `NULL`,
     * meaning no feedback recorded) and no `fallbackToDestructiveMigration`.
     */
    val MIGRATION_35_36 = object : Migration(35, 36) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `activities` ADD COLUMN `userRpe` INTEGER")
            db.execSQL("ALTER TABLE `activities` ADD COLUMN `userNote` TEXT")
            db.execSQL("ALTER TABLE `activities` ADD COLUMN `userFeedbackAt` INTEGER")
        }
    }
}
