package com.blife_os.bisto.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Schema history. Version 1 is the first release, so there is nothing to migrate yet.
 *
 * When the schema changes: bump the version in BlifeDatabase, add a MIGRATION_1_2 here,
 * and add it to ALL. Destructive fallback is deliberately not enabled anywhere: a bad
 * migration must fail loudly in development, never silently drop the user's data.
 */
object BlifeMigrations {

    /** 1 -> 2: cycle steps gained their own task lists. */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `cycle_step_tasks` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`ruleId` INTEGER NOT NULL, " +
                    "`stepIndex` INTEGER NOT NULL, " +
                    "`title` TEXT NOT NULL, " +
                    "`position` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_cycle_step_tasks_ruleId` ON `cycle_step_tasks` (`ruleId`)"
            )
        }
    }

    /** 2 -> 3: an achievement can point at the project or task that earned it. */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `achievements` ADD COLUMN `sourceType` TEXT")
            db.execSQL("ALTER TABLE `achievements` ADD COLUMN `sourceId` INTEGER")
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
}
