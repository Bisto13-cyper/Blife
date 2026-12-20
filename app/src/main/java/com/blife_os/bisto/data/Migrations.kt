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

    /** 3 -> 4: the sheets area (Simple, Exames, Ber). New tables only, nothing touched. */
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `sheets` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`title` TEXT NOT NULL, " +
                    "`type` TEXT NOT NULL, " +
                    "`coverUri` TEXT, " +
                    "`columnsJson` TEXT NOT NULL, " +
                    "`bandsJson` TEXT NOT NULL, " +
                    "`note` TEXT NOT NULL, " +
                    "`position` INTEGER NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, " +
                    "`updatedAt` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `sheet_rows` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`sheetId` INTEGER NOT NULL, " +
                    "`position` INTEGER NOT NULL, " +
                    "`cellsJson` TEXT NOT NULL)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_sheet_rows_sheetId` ON `sheet_rows` (`sheetId`)"
            )
        }
    }

    /**
     * 4 -> 5: the Works tab grew people and pictures. Two nullable columns on existing tables,
     * which SQLite adds without rewriting a row, and one new table for the people.
     */
    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `projects` ADD COLUMN `coverUri` TEXT")
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `photoUri` TEXT")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `project_members` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`projectId` INTEGER NOT NULL, " +
                    "`name` TEXT NOT NULL, " +
                    "`role` TEXT NOT NULL, " +
                    "`photoUri` TEXT, " +
                    "`position` INTEGER NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_project_members_projectId` ON `project_members` (`projectId`)"
            )
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
}
