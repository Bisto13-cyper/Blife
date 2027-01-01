package com.blife_os.bisto.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.blife_os.bisto.core.BlockSplit
import com.blife_os.bisto.core.NotePages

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

    /**
     * 5 -> 6: the people book and the numbered steps of a project. A worker can now point at a
     * person in the book; workers typed in before keep their own name and photo.
     */
    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `people` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, " +
                    "`description` TEXT NOT NULL, " +
                    "`photoUri` TEXT, " +
                    "`phone` TEXT NOT NULL, " +
                    "`note` TEXT NOT NULL, " +
                    "`tag` TEXT NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, " +
                    "`updatedAt` INTEGER NOT NULL)"
            )
            db.execSQL("ALTER TABLE `project_members` ADD COLUMN `personId` INTEGER")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `project_steps` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`projectId` INTEGER NOT NULL, " +
                    "`title` TEXT NOT NULL, " +
                    "`state` TEXT NOT NULL, " +
                    "`position` INTEGER NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_project_steps_projectId` ON `project_steps` (`projectId`)"
            )
        }
    }

    /**
     * 6 -> 7: the side bar's own rooms. Five new tables and nothing else: memorisation, rankings,
     * the important pages, and the debts. Every existing table is untouched.
     */
    val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `mem_groups` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `note` TEXT NOT NULL, `position` INTEGER NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `mem_cards` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `groupId` INTEGER NOT NULL, " +
                    "`title` TEXT NOT NULL, `required` REAL NOT NULL, `done` REAL NOT NULL, " +
                    "`position` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_mem_cards_groupId` ON `mem_cards` (`groupId`)")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `rank_groups` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                    "`note` TEXT NOT NULL, `position` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `rank_rows` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `groupId` INTEGER NOT NULL, " +
                    "`title` TEXT NOT NULL, `score` REAL NOT NULL, `pros` TEXT NOT NULL, " +
                    "`cons` TEXT NOT NULL, `position` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_rank_rows_groupId` ON `rank_rows` (`groupId`)")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `important_cards` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, " +
                    "`body` TEXT NOT NULL, `weight` REAL NOT NULL, `createdAt` INTEGER NOT NULL, " +
                    "`updatedAt` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `debts` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `personId` INTEGER, " +
                    "`personName` TEXT NOT NULL, `amountMinor` INTEGER NOT NULL, " +
                    "`currency` TEXT NOT NULL, `direction` TEXT NOT NULL, `note` TEXT NOT NULL, " +
                    "`date` TEXT NOT NULL, `settled` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_personId` ON `debts` (`personId`)")
        }
    }

    /** 7 -> 8: the roadmap maps, their blocks and the lines inside a block. New tables only. */
    val MIGRATION_7_8 = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `roadmaps` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                    "`tag` TEXT NOT NULL, `coverUri` TEXT, `note` TEXT NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `roadmap_blocks` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `roadmapId` INTEGER NOT NULL, " +
                    "`kind` TEXT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, " +
                    "`colorArgb` INTEGER NOT NULL, `placement` TEXT NOT NULL, `size` TEXT NOT NULL, " +
                    "`fillStyle` TEXT NOT NULL, `arrowShape` TEXT NOT NULL, `medal` TEXT NOT NULL, " +
                    "`position` INTEGER NOT NULL, `lastDoneAt` INTEGER, `createdAt` INTEGER NOT NULL, " +
                    "`updatedAt` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_roadmap_blocks_roadmapId` ON `roadmap_blocks` (`roadmapId`)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `roadmap_items` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `blockId` INTEGER NOT NULL, " +
                    "`title` TEXT NOT NULL, `done` INTEGER NOT NULL, `weight` REAL NOT NULL, " +
                    "`numberValue` REAL, `position` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, " +
                    "`doneAt` INTEGER)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_roadmap_items_blockId` ON `roadmap_items` (`blockId`)"
            )
        }
    }

    /** 8 -> 9: a block can carry its own height and a picture. Two nullable/defaulted columns. */
    val MIGRATION_8_9 = object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `roadmap_blocks` ADD COLUMN `heightPercent` REAL NOT NULL DEFAULT 40")
            db.execSQL("ALTER TABLE `roadmap_blocks` ADD COLUMN `imageUri` TEXT")
        }
    }

    /** 9 -> 10: a page's own text colour and text size, for notes and for ideas. */
    val MIGRATION_9_10 = object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `notes` ADD COLUMN `ink` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `notes` ADD COLUMN `fontSp` REAL NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `ideas` ADD COLUMN `ink` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `ideas` ADD COLUMN `fontSp` REAL NOT NULL DEFAULT 0")
        }
    }

    /** 10 -> 11: an Exams sheet can refuse a mark that is higher than its maximum. */
    val MIGRATION_10_11 = object : Migration(10, 11) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `sheets` ADD COLUMN `restrictScores` INTEGER NOT NULL DEFAULT 0")
        }
    }

    /** 11 -> 12: a note and an idea can carry tags, kept as one comma-separated string. */
    val MIGRATION_11_12 = object : Migration(11, 12) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `notes` ADD COLUMN `tags` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `ideas` ADD COLUMN `tags` TEXT NOT NULL DEFAULT ''")
        }
    }

    /** 12 -> 13: a person can carry more than one number, email and link. */
    val MIGRATION_12_13 = object : Migration(12, 13) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `people` ADD COLUMN `phones` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `people` ADD COLUMN `emails` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `people` ADD COLUMN `links` TEXT NOT NULL DEFAULT ''")
        }
    }

    /**
     * 13 -> 14: sheets can keep a shape he made himself, so a new sheet can start from it.
     * Additive only: one new table, nothing existing is touched.
     */
    val MIGRATION_13_14 = object : Migration(13, 14) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `sheet_models` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, " +
                    "`type` TEXT NOT NULL, " +
                    "`columnsJson` TEXT NOT NULL, " +
                    "`bandsJson` TEXT NOT NULL, " +
                    "`restrictScores` INTEGER NOT NULL DEFAULT 0, " +
                    "`createdAt` INTEGER NOT NULL DEFAULT 0)"
            )
        }
    }

    /** 14 -> 15: a sheet can be printed on its own colour. Additive: one column, defaulted. */
    val MIGRATION_14_15 = object : Migration(14, 15) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `sheets` ADD COLUMN `tint` TEXT NOT NULL DEFAULT 'auto'")
        }
    }

    /** 15 -> 16: sheets can be grouped. Additive: one new table, one defaulted column. */
    val MIGRATION_15_16 = object : Migration(15, 16) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `sheet_groups` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, " +
                    "`position` INTEGER NOT NULL DEFAULT 0, " +
                    "`createdAt` INTEGER NOT NULL DEFAULT 0)"
            )
            db.execSQL("ALTER TABLE `sheets` ADD COLUMN `groupId` INTEGER NOT NULL DEFAULT 0")
        }
    }

    /**
     * 16 -> 17: pages become real rows with their own identity and their own appearance.
     *
     * Additive only: one new table, and a backfill that reads the existing notes and ideas and
     * writes their pages into it. Nothing existing is altered or removed, so a note written in an
     * older build opens with the same words in the same order; the marker lines that used to stand
     * for page breaks are the only thing that does not come across, because they were never text.
     */
    val MIGRATION_16_17 = object : Migration(16, 17) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `note_pages` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`ownerId` INTEGER NOT NULL, " +
                    "`ownerKind` TEXT NOT NULL, " +
                    "`position` INTEGER NOT NULL DEFAULT 0, " +
                    "`text` TEXT NOT NULL, " +
                    "`paper` TEXT, `background` TEXT, `ink` TEXT, `fontSp` REAL, `font` TEXT)"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_note_pages_ownerId` ON `note_pages` (`ownerId`)")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_note_pages_ownerId_position` " +
                    "ON `note_pages` (`ownerId`, `position`)"
            )

            fun backfill(table: String, column: String, kind: String) {
                db.query("SELECT `id`, `$column` FROM `$table` ORDER BY `id` ASC").use { cursor ->
                    while (cursor.moveToNext()) {
                        val ownerId = cursor.getLong(0)
                        val body = if (cursor.isNull(1)) "" else cursor.getString(1)
                        NotePages.split(body).forEachIndexed { index, text ->
                            db.execSQL(
                                "INSERT INTO `note_pages` (`ownerId`, `ownerKind`, `position`, `text`) " +
                                    "VALUES (?, ?, ?, ?)",
                                arrayOf(ownerId, kind, index, text)
                            )
                        }
                    }
                }
            }
            backfill("notes", "bodyMarkdown", "note")
            backfill("ideas", "notes", "idea")
        }
    }


    /**
     * 17 -> 18: every page becomes a list of blocks that each have their own identity.
     *
     * The page's text is not touched and not replaced: it stays the derived copy that search,
     * export and the lists read. The blocks are cut out of it with the same splitter the editor
     * uses, which keeps every character - joining the blocks back in order gives the page exactly
     * as it was before this migration ran.
     */
    val MIGRATION_17_18 = object : Migration(17, 18) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `note_blocks` (" +
                    "`id` TEXT NOT NULL, " +
                    "`pageId` INTEGER NOT NULL, " +
                    "`position` INTEGER NOT NULL, " +
                    "`kind` TEXT NOT NULL, " +
                    "`content` TEXT NOT NULL, " +
                    "`data` TEXT NOT NULL DEFAULT '', " +
                    "PRIMARY KEY(`id`))"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_note_blocks_pageId` ON `note_blocks` (`pageId`)")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_note_blocks_pageId_position` " +
                    "ON `note_blocks` (`pageId`, `position`)"
            )

            db.query("SELECT `id`, `text` FROM `note_pages` ORDER BY `id` ASC").use { cursor ->
                while (cursor.moveToNext()) {
                    val pageId = cursor.getLong(0)
                    val body = if (cursor.isNull(1)) "" else cursor.getString(1)
                    BlockSplit.split(body).forEachIndexed { index, seed ->
                        db.execSQL(
                            "INSERT INTO `note_blocks` (`id`, `pageId`, `position`, `kind`, `content`, `data`) " +
                                "VALUES (?, ?, ?, ?, ?, '')",
                            arrayOf(
                                java.util.UUID.randomUUID().toString(),
                                pageId,
                                index,
                                seed.kind.name,
                                seed.content
                            )
                        )
                    }
                }
            }
        }
    }


    /**
     * 18 -> 19: groups can sit inside other groups.
     *
     * Additive only: every group that exists becomes a group on the shelf itself, so the shelf looks
     * exactly as it did the moment before this ran.
     */
    val MIGRATION_18_19 = object : Migration(18, 19) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `sheet_groups` ADD COLUMN `parentId` INTEGER NOT NULL DEFAULT 0")
        }
    }


    /**
     * 19 -> 20: a sheet can carry its own four colours.
     *
     * Additive and empty by default, so every existing sheet keeps the tint it already had.
     */
    val MIGRATION_19_20 = object : Migration(19, 20) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `sheets` ADD COLUMN `themeJson` TEXT NOT NULL DEFAULT ''")
        }
    }


    /**
     * 20 -> 21: a model says what it is for, and carries its special rows and its colours.
     *
     * Additive: every model he saved before today keeps working and simply has none of the three.
     */
    val MIGRATION_20_21 = object : Migration(20, 21) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `sheet_models` ADD COLUMN `description` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `sheet_models` ADD COLUMN `specialRowsJson` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `sheet_models` ADD COLUMN `themeJson` TEXT NOT NULL DEFAULT ''")
        }
    }

    /**
     * 21 -> 22: people get a nickname, a birthday and their clouds, and relationship tags get rows
     * of their own with a colour.
     *
     * Additive. Every person keeps every word he typed, `people.tag` stays exactly where it is and
     * keeps showing as a plain label, and no existing row changes.
     */
    val MIGRATION_21_22 = object : Migration(21, 22) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `people` ADD COLUMN `nickname` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `people` ADD COLUMN `birthday` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `people` ADD COLUMN `clouds` TEXT NOT NULL DEFAULT ''")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `relation_tags` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                    "`colour` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)"
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_relation_tags_name` ON `relation_tags` (`name`)")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `person_tags` (`personId` INTEGER NOT NULL, " +
                    "`tagId` INTEGER NOT NULL, PRIMARY KEY(`personId`, `tagId`))"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_person_tags_tagId` ON `person_tags` (`tagId`)")
        }
    }

    /**
     * 22 -> 23: the roadmap grows up.
     *
     * Blocks get a place on the map for a pinned note or picture, and the person who did them.
     * Items learn what they are - a line of text, a to-do, a counter, a percentage, a sheet or a
     * picture - and a roadmap remembers whether it is in work mode. People can be linked to a
     * roadmap. Every existing item becomes a to-do, which is exactly what it was.
     */
    val MIGRATION_22_23 = object : Migration(22, 23) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `roadmaps` ADD COLUMN `workMode` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `roadmap_blocks` ADD COLUMN `xPercent` REAL NOT NULL DEFAULT -1")
            db.execSQL("ALTER TABLE `roadmap_blocks` ADD COLUMN `yPercent` REAL NOT NULL DEFAULT -1")
            db.execSQL("ALTER TABLE `roadmap_blocks` ADD COLUMN `byPersonId` INTEGER")
            db.execSQL("ALTER TABLE `roadmap_items` ADD COLUMN `kind` TEXT NOT NULL DEFAULT 'TODO'")
            db.execSQL("ALTER TABLE `roadmap_items` ADD COLUMN `percent` REAL")
            db.execSQL("ALTER TABLE `roadmap_items` ADD COLUMN `sheetId` INTEGER")
            db.execSQL("ALTER TABLE `roadmap_items` ADD COLUMN `imageUri` TEXT")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `roadmap_people` (`roadmapId` INTEGER NOT NULL, " +
                    "`personId` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`roadmapId`, `personId`))"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roadmap_people_personId` ON `roadmap_people` (`personId`)")
        }
    }

    /**
     * 23 -> 24: arrows become real edges, and a line learns what kind of task it is.
     *
     * Additive. Every existing line stays a to-do with no target, which is exactly what it was, and
     * every existing map keeps its order - the map draws an edge for each pair it used to imply.
     */
    val MIGRATION_23_24 = object : Migration(23, 24) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `roadmap_items` ADD COLUMN `target` REAL NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `roadmap_items` ADD COLUMN `current` REAL NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `roadmap_items` ADD COLUMN `confirmed` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `roadmap_items` ADD COLUMN `resultValue` REAL")
            db.execSQL("ALTER TABLE `roadmap_items` ADD COLUMN `parentItemId` INTEGER")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `roadmap_edges` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`roadmapId` INTEGER NOT NULL, `fromId` INTEGER NOT NULL, `toId` INTEGER NOT NULL, " +
                    "`shape` TEXT NOT NULL, `dependency` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roadmap_edges_roadmapId` ON `roadmap_edges` (`roadmapId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roadmap_edges_fromId` ON `roadmap_edges` (`fromId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roadmap_edges_toId` ON `roadmap_edges` (`toId`)")
        }
    }

    /**
     * 24 -> 25: the roadmap's own sheets and note bodies.
     *
     * A sheet line gets a table that belongs to the roadmap, not one of the Sheets tab, and a note
     * line gets somewhere to keep its words. Both are created empty, so an existing roadmap simply
     * finds its lines still there.
     */
    val MIGRATION_24_25 = object : Migration(24, 25) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `roadmap_items` ADD COLUMN `body` TEXT NOT NULL DEFAULT ''")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `roadmap_sheets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`roadmapId` INTEGER NOT NULL, `title` TEXT NOT NULL, `columnsJson` TEXT NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roadmap_sheets_roadmapId` ON `roadmap_sheets` (`roadmapId`)")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `roadmap_sheet_rows` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`sheetId` INTEGER NOT NULL, `position` INTEGER NOT NULL, `cellsJson` TEXT NOT NULL)"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_roadmap_sheet_rows_sheetId` ON `roadmap_sheet_rows` (`sheetId`)")
        }
    }

    /** 25 -> 26: the roadmap's own backgrounds, which never touch the app's theme. */
    val MIGRATION_25_26 = object : Migration(25, 26) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `roadmaps` ADD COLUMN `outerColor` INTEGER")
            db.execSQL("ALTER TABLE `roadmaps` ADD COLUMN `innerColor` INTEGER")
            db.execSQL("ALTER TABLE `roadmaps` ADD COLUMN `innerImage` TEXT NOT NULL DEFAULT ''")
        }
    }

    /** 26 -> 27: whether a roadmap came in as Restricted. */
    val MIGRATION_26_27 = object : Migration(26, 27) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `roadmaps` ADD COLUMN `restricted` INTEGER NOT NULL DEFAULT 0")
        }
    }

    /** 27 -> 28: a sheet or a note line can be hung on the map and dragged there. */
    val MIGRATION_27_28 = object : Migration(27, 28) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `roadmap_items` ADD COLUMN `xPercent` REAL NOT NULL DEFAULT -1")
            db.execSQL("ALTER TABLE `roadmap_items` ADD COLUMN `yPercent` REAL NOT NULL DEFAULT -1")
        }
    }

    /**
     * The exact statements of the 28 -> 29 step, kept as data so a plain unit test can assert
     * they stay additive (new table, new defaulted columns, nothing dropped or rewritten)
     * without an Android database. The CREATE TABLE text matches Room's generated createSql
     * for DocumentGroupEntity (the entity declares the same defaults), and the ALTERs add the
     * four document columns to notes and ideas with the same defaults.
     */
    val MIGRATION_28_29_SQL: List<String> = listOf(
        "CREATE TABLE IF NOT EXISTS `document_groups` (" +
            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`ownerKind` TEXT NOT NULL, " +
            "`parentId` INTEGER NOT NULL DEFAULT 0, " +
            "`name` TEXT NOT NULL, " +
            "`icon` TEXT NOT NULL DEFAULT '', " +
            "`colour` TEXT NOT NULL DEFAULT '', " +
            "`position` INTEGER NOT NULL DEFAULT 0, " +
            "`createdAt` INTEGER NOT NULL)",
        "CREATE INDEX IF NOT EXISTS `index_document_groups_ownerKind` " +
            "ON `document_groups` (`ownerKind`)",
        "CREATE INDEX IF NOT EXISTS `index_document_groups_parentId` " +
            "ON `document_groups` (`parentId`)",
        "ALTER TABLE `notes` ADD COLUMN `groupId` INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE `notes` ADD COLUMN `coverUri` TEXT",
        "ALTER TABLE `notes` ADD COLUMN `icon` TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE `notes` ADD COLUMN `position` INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE `ideas` ADD COLUMN `groupId` INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE `ideas` ADD COLUMN `coverUri` TEXT",
        "ALTER TABLE `ideas` ADD COLUMN `icon` TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE `ideas` ADD COLUMN `position` INTEGER NOT NULL DEFAULT 0"
    )

    /**
     * 28 -> 29: notes and ideas can live in nested groups, and carry a cover and an icon.
     *
     * Additive only: one new table and four defaulted columns on each document table. Every
     * existing note and idea starts ungrouped (groupId 0) with no cover and no icon, exactly
     * as it looked the moment before this ran.
     */
    val MIGRATION_28_29 = object : Migration(28, 29) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_28_29_SQL.forEach { sql -> db.execSQL(sql) }
        }
    }

    /**
     * The exact statements of the 29 -> 30 step, as data for the plain unit test.
     * Four defaulted columns on `ideas` only: existing ideas become full ideas of normal
     * priority with no reminder, which is exactly what they were.
     */
    val MIGRATION_29_30_SQL: List<String> = listOf(
        "ALTER TABLE `ideas` ADD COLUMN `priority` TEXT NOT NULL DEFAULT 'NORMAL'",
        "ALTER TABLE `ideas` ADD COLUMN `kind` TEXT NOT NULL DEFAULT 'FULL'",
        "ALTER TABLE `ideas` ADD COLUMN `reminderAt` INTEGER",
        "ALTER TABLE `ideas` ADD COLUMN `reminderFired` INTEGER NOT NULL DEFAULT 0"
    )

    /** 29 -> 30: ideas learn priority, one-line/full kind, and a reminder. Additive only. */
    val MIGRATION_29_30 = object : Migration(29, 30) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_29_30_SQL.forEach { sql -> db.execSQL(sql) }
        }
    }

    /**
     * The exact statements of the 30 -> 31 step, as data for the plain unit test.
     * Sheets gain their own special rows and an informational source-model id; models
     * gain updatedAt so editing one stops resetting createdAt. Additive only.
     */
    val MIGRATION_30_31_SQL: List<String> = listOf(
        "ALTER TABLE `sheets` ADD COLUMN `specialRowsJson` TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE `sheets` ADD COLUMN `sourceModelId` INTEGER",
        "ALTER TABLE `sheet_models` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0"
    )

    /** 30 -> 31: sheet special rows + source model, model updatedAt. Additive only. */
    val MIGRATION_30_31 = object : Migration(30, 31) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_30_31_SQL.forEach { sql -> db.execSQL(sql) }
        }
    }

    /**
     * The exact statements of the 31 -> 32 step, as data for the plain unit test.
     * Phase 5: conditional rules on sheets/models, row timestamps, saved views.
     * Additive only; existing rows get 0 timestamps (unknown, shown blank).
     */
    val MIGRATION_31_32_SQL: List<String> = listOf(
        "ALTER TABLE `sheets` ADD COLUMN `rulesJson` TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE `sheet_models` ADD COLUMN `rulesJson` TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE `sheet_rows` ADD COLUMN `createdAt` INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE `sheet_rows` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0",
        "CREATE TABLE IF NOT EXISTS `sheet_views` (" +
            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`sheetId` INTEGER NOT NULL, " +
            "`name` TEXT NOT NULL, " +
            "`kind` TEXT NOT NULL DEFAULT 'GRID', " +
            "`configJson` TEXT NOT NULL DEFAULT '', " +
            "`position` INTEGER NOT NULL DEFAULT 0, " +
            "`createdAt` INTEGER NOT NULL, " +
            "`updatedAt` INTEGER NOT NULL)",
        "CREATE INDEX IF NOT EXISTS `index_sheet_views_sheetId` " +
            "ON `sheet_views` (`sheetId`)"
    )

    /** 31 -> 32: sheet rules, row timestamps, saved views. Additive only. */
    val MIGRATION_31_32 = object : Migration(31, 32) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_31_32_SQL.forEach { sql -> db.execSQL(sql) }
        }
    }


    /** Tables that gain a stable UUID identity in 32 -> 33 (PLAN §4 exact list). */
    val STABLE_ID_TABLES: List<String> = listOf(
        "notes", "ideas", "sheets", "sheet_models", "people", "projects",
        "note_pages", "sheet_rows"
    )

    /**
     * Every table carrying a stableId today (32 -> 33 list plus roadmaps
     * from 36 -> 37). Backup restore uses this to mint identities for
     * blank/duplicate ids; the 32 -> 33 migration itself must keep using
     * [STABLE_ID_TABLES], because roadmaps has no such column yet there.
     */
    val STABLE_ID_TABLES_CURRENT: List<String> = STABLE_ID_TABLES + "roadmaps"

    /**
     * The exact DDL of the 32 -> 33 step, as data for the plain unit test.
     * Order matters and is the safety story: columns land blank, the migration
     * backfills a distinct UUID per existing row (see [backfillStableIds]),
     * and only then do the unique indexes and the relations table arrive — so
     * no existing row can fail the index, and no row is rewritten beyond its
     * new identity column.
     */
    val MIGRATION_32_33_SQL: List<String> = listOf(
        "ALTER TABLE `notes` ADD COLUMN `stableId` TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE `ideas` ADD COLUMN `stableId` TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE `sheets` ADD COLUMN `stableId` TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE `sheet_models` ADD COLUMN `stableId` TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE `people` ADD COLUMN `stableId` TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE `projects` ADD COLUMN `stableId` TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE `note_pages` ADD COLUMN `stableId` TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE `sheet_rows` ADD COLUMN `stableId` TEXT NOT NULL DEFAULT ''",
        "CREATE TABLE IF NOT EXISTS `relations` (" +
            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`sourceKind` TEXT NOT NULL, " +
            "`sourceStableId` TEXT NOT NULL, " +
            "`targetKind` TEXT NOT NULL, " +
            "`targetStableId` TEXT NOT NULL, " +
            "`relationType` TEXT NOT NULL, " +
            "`createdAt` INTEGER NOT NULL)",
        "CREATE UNIQUE INDEX IF NOT EXISTS " +
            "`index_relations_sourceKind_sourceStableId_targetKind_targetStableId_relationType` " +
            "ON `relations` (`sourceKind`, `sourceStableId`, `targetKind`, " +
            "`targetStableId`, `relationType`)",
        "CREATE INDEX IF NOT EXISTS `index_relations_sourceKind_sourceStableId` " +
            "ON `relations` (`sourceKind`, `sourceStableId`)",
        "CREATE INDEX IF NOT EXISTS `index_relations_targetKind_targetStableId` " +
            "ON `relations` (`targetKind`, `targetStableId`)",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_notes_stableId` ON `notes` (`stableId`)",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_ideas_stableId` ON `ideas` (`stableId`)",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_sheets_stableId` ON `sheets` (`stableId`)",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_sheet_models_stableId` ON `sheet_models` (`stableId`)",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_people_stableId` ON `people` (`stableId`)",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_projects_stableId` ON `projects` (`stableId`)",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_note_pages_stableId` ON `note_pages` (`stableId`)",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_sheet_rows_stableId` ON `sheet_rows` (`stableId`)",
    )

    /**
     * Gives every blank (or duplicated) stableId in [table] a distinct UUID.
     * Ids are read first, then written, so the update never walks a cursor it
     * is changing; Room runs the whole migration in one transaction, so a
     * failure midway leaves the database exactly as it was. Existing valid,
     * unique ids are kept — backfill never re-identifies a row that already
     * has an identity.
     */
    fun backfillStableIds(db: SupportSQLiteDatabase, table: String) {
        val rows = mutableListOf<Pair<Long, String>>()
        db.query("SELECT `id`, `stableId` FROM `$table` ORDER BY `id` ASC").use { cursor ->
            while (cursor.moveToNext()) {
                rows += cursor.getLong(0) to (cursor.getString(1) ?: "")
            }
        }
        val landed = com.blife_os.bisto.core.StableIds.backfill(rows.map { it.second })
        rows.forEachIndexed { index, (id, before) ->
            if (landed[index] != before) {
                db.execSQL(
                    "UPDATE `$table` SET `stableId` = ? WHERE `id` = ?",
                    arrayOf<Any?>(landed[index], id)
                )
            }
        }
    }

    /**
     * 32 -> 33: stable identity + the shared relations table (Phase 7).
     * Additive only: eight identity columns backfilled per row, unique
     * indexes after the backfill, one new empty relations table. Every
     * existing note, idea, sheet, model, person, project, page and row keeps
     * its Long id and all its content; it simply gains the UUID that links
     * and references will use from now on.
     */
    val MIGRATION_32_33 = object : Migration(32, 33) {
        override fun migrate(db: SupportSQLiteDatabase) {
            val (columns, rest) = MIGRATION_32_33_SQL.partition {
                it.contains(" ADD COLUMN ")
            }
            columns.forEach { sql -> db.execSQL(sql) }
            STABLE_ID_TABLES.forEach { table -> backfillStableIds(db, table) }
            rest.forEach { sql -> db.execSQL(sql) }
        }
    }

    /**
     * The exact DDL of the 33 -> 34 step, as data for the plain unit test.
     * Two new empty tables only: content-addressable history blobs and
     * version manifests (Phase 8). No existing row is touched; history
     * starts empty and fills from the next edit.
     */
    val MIGRATION_33_34_SQL: List<String> = listOf(
        "CREATE TABLE IF NOT EXISTS `history_blobs` (" +
            "`hash` TEXT NOT NULL, " +
            "`content` BLOB NOT NULL, " +
            "`size` INTEGER NOT NULL, " +
            "`rawSize` INTEGER NOT NULL, " +
            "`createdAt` INTEGER NOT NULL, " +
            "PRIMARY KEY(`hash`))",
        "CREATE TABLE IF NOT EXISTS `history_versions` (" +
            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`ownerKind` TEXT NOT NULL, " +
            "`ownerStableId` TEXT NOT NULL, " +
            "`createdAt` INTEGER NOT NULL, " +
            "`label` TEXT NOT NULL, " +
            "`pinned` INTEGER NOT NULL, " +
            "`manifestJson` TEXT NOT NULL, " +
            "`manifestHash` TEXT NOT NULL, " +
            "`sizeBytes` INTEGER NOT NULL)",
        "CREATE INDEX IF NOT EXISTS " +
            "`index_history_versions_ownerKind_ownerStableId_createdAt` " +
            "ON `history_versions` (`ownerKind`, `ownerStableId`, `createdAt`)",
        "CREATE INDEX IF NOT EXISTS `index_history_versions_manifestHash` " +
            "ON `history_versions` (`manifestHash`)"
    )

    /** 33 -> 34: bounded local version history tables (Phase 8). Additive. */
    val MIGRATION_33_34 = object : Migration(33, 34) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_33_34_SQL.forEach { sql -> db.execSQL(sql) }
        }
    }

    /**
     * The exact DDL of the 34 -> 35 step, as data for the plain unit test.
     * Pages gain their own title for the page selector; existing pages start
     * untitled (blank) and nothing else about them changes. Additive only.
     * Backup v2 is generic (every table, every column), so the new column is
     * carried automatically; an older backup without it restores with the
     * blank default.
     */
    val MIGRATION_34_35_SQL: List<String> = listOf(
        "ALTER TABLE `note_pages` ADD COLUMN `title` TEXT NOT NULL DEFAULT ''"
    )

    /** 34 -> 35: a title of its own for every page. Additive only. */
    val MIGRATION_34_35 = object : Migration(34, 35) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_34_35_SQL.forEach { sql -> db.execSQL(sql) }
        }
    }

    /**
     * The exact DDL of the 35 -> 36 step, as data for the plain unit test.
     * Pages gain margin-colour, background-image and alignment overrides
     * (null = inherit, like every other page appearance field); ideas gain
     * the Done archive's completion date and origin status. Additive only:
     * existing pages inherit exactly as before, existing DONE ideas become
     * archived with no recorded date (shown last in the archive) and
     * restore to IDEA. Backup v2 is generic over tables/columns, so the
     * new columns are carried automatically.
     */
    val MIGRATION_35_36_SQL: List<String> = listOf(
        "ALTER TABLE `note_pages` ADD COLUMN `marginColor` TEXT",
        "ALTER TABLE `note_pages` ADD COLUMN `backgroundImage` TEXT",
        "ALTER TABLE `note_pages` ADD COLUMN `alignment` TEXT",
        "ALTER TABLE `ideas` ADD COLUMN `completedAt` INTEGER",
        "ALTER TABLE `ideas` ADD COLUMN `statusBeforeDone` TEXT NOT NULL DEFAULT ''"
    )

    /** 35 -> 36: page margin/image/alignment overrides + Done archive dates. Additive. */
    val MIGRATION_35_36 = object : Migration(35, 36) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_35_36_SQL.forEach { sql -> db.execSQL(sql) }
        }
    }

    /**
     * The exact DDL of the 36 -> 37 step, as data for the plain unit
     * test. Roadmaps gain the stable identity every other linkable
     * entity already has, so they can be @-mentioned: the column lands
     * blank, [backfillStableIds] mints a distinct UUID per existing
     * roadmap, and only then does the unique index arrive. Additive
     * only; no roadmap, block or item row is otherwise touched. Backup
     * v2 is generic over tables/columns, so the new column is carried
     * automatically, and restore mints ids for older backups without it
     * (see STABLE_ID_TABLES_CURRENT).
     */
    val MIGRATION_36_37_SQL: List<String> = listOf(
        "ALTER TABLE `roadmaps` ADD COLUMN `stableId` TEXT NOT NULL DEFAULT ''",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_roadmaps_stableId` " +
            "ON `roadmaps` (`stableId`)"
    )

    /** 36 -> 37: roadmap stable identity for @-mentions. Additive only. */
    val MIGRATION_36_37 = object : Migration(36, 37) {
        override fun migrate(db: SupportSQLiteDatabase) {
            val (columns, rest) = MIGRATION_36_37_SQL.partition {
                it.contains(" ADD COLUMN ")
            }
            columns.forEach { sql -> db.execSQL(sql) }
            backfillStableIds(db, "roadmaps")
            rest.forEach { sql -> db.execSQL(sql) }
        }
    }

    /**
     * The exact DDL of the 37 -> 38 step, as data for the plain unit
     * test. Pages gain line-spacing, heading-size and accent-colour
     * overrides (null = inherit, like every other page appearance
     * field), so those three settings can be scoped per page instead of
     * only section-wide. Additive only: existing pages inherit exactly
     * as before. Backup v2 is generic over tables/columns, so the new
     * columns are carried automatically.
     */
    val MIGRATION_37_38_SQL: List<String> = listOf(
        "ALTER TABLE `note_pages` ADD COLUMN `lineSpacing` REAL",
        "ALTER TABLE `note_pages` ADD COLUMN `headingScale` REAL",
        "ALTER TABLE `note_pages` ADD COLUMN `accentColor` TEXT"
    )

    /** 37 -> 38: per-page line-spacing/heading/accent overrides. Additive. */
    val MIGRATION_37_38 = object : Migration(37, 38) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_37_38_SQL.forEach { sql -> db.execSQL(sql) }
        }
    }

    /**
     * The exact DDL of the 38 -> 39 step, as data for the plain unit
     * test. Four new empty tables only (G5 Main Workspace): pages,
     * groups, placements, layout history, all with UUID text keys.
     * No existing row is touched; the first Main page is seeded by
     * MainRepository, not by migration, so a restored older backup
     * and a fresh install take the same path. Backup v2 is generic
     * over sqlite_master tables, so the new tables are carried
     * automatically; an older backup without them leaves Main as it
     * is and is named in the restore warnings (verified, not assumed:
     * restore only replaces tables the backup carries).
     */
    val MIGRATION_38_39_SQL: List<String> = listOf(
        "CREATE TABLE IF NOT EXISTS `main_workspaces` (" +
            "`id` TEXT NOT NULL, " +
            "`name` TEXT NOT NULL, " +
            "`mode` TEXT NOT NULL DEFAULT 'DASHBOARD', " +
            "`position` INTEGER NOT NULL DEFAULT 0, " +
            "`isPreset` INTEGER NOT NULL DEFAULT 0, " +
            "`timeRule` TEXT NOT NULL DEFAULT '', " +
            "`config` TEXT NOT NULL DEFAULT '', " +
            "`createdAt` INTEGER NOT NULL DEFAULT 0, " +
            "`updatedAt` INTEGER NOT NULL DEFAULT 0, " +
            "PRIMARY KEY(`id`))",
        "CREATE INDEX IF NOT EXISTS `index_main_workspaces_position` " +
            "ON `main_workspaces` (`position`)",
        "CREATE TABLE IF NOT EXISTS `main_groups` (" +
            "`id` TEXT NOT NULL, " +
            "`workspaceId` TEXT NOT NULL, " +
            "`name` TEXT NOT NULL, " +
            "`position` INTEGER NOT NULL DEFAULT 0, " +
            "`collapsed` INTEGER NOT NULL DEFAULT 0, " +
            "`config` TEXT NOT NULL DEFAULT '', " +
            "PRIMARY KEY(`id`))",
        "CREATE INDEX IF NOT EXISTS `index_main_groups_workspaceId` " +
            "ON `main_groups` (`workspaceId`)",
        "CREATE INDEX IF NOT EXISTS `index_main_groups_workspaceId_position` " +
            "ON `main_groups` (`workspaceId`, `position`)",
        "CREATE TABLE IF NOT EXISTS `main_placements` (" +
            "`id` TEXT NOT NULL, " +
            "`workspaceId` TEXT NOT NULL, " +
            "`groupId` TEXT, " +
            "`kind` TEXT NOT NULL DEFAULT 'EMPTY', " +
            "`sectionId` TEXT NOT NULL DEFAULT '', " +
            "`itemKind` TEXT NOT NULL DEFAULT '', " +
            "`itemId` INTEGER NOT NULL DEFAULT 0, " +
            "`itemStableId` TEXT NOT NULL DEFAULT '', " +
            "`titleOverride` TEXT NOT NULL DEFAULT '', " +
            "`position` INTEGER NOT NULL DEFAULT 0, " +
            "`size` TEXT NOT NULL DEFAULT 'M', " +
            "`config` TEXT NOT NULL DEFAULT '', " +
            "PRIMARY KEY(`id`))",
        "CREATE INDEX IF NOT EXISTS `index_main_placements_workspaceId` " +
            "ON `main_placements` (`workspaceId`)",
        "CREATE INDEX IF NOT EXISTS `index_main_placements_groupId` " +
            "ON `main_placements` (`groupId`)",
        "CREATE INDEX IF NOT EXISTS `index_main_placements_workspaceId_position` " +
            "ON `main_placements` (`workspaceId`, `position`)",
        "CREATE TABLE IF NOT EXISTS `main_layout_history` (" +
            "`id` TEXT NOT NULL, " +
            "`workspaceId` TEXT NOT NULL, " +
            "`createdAt` INTEGER NOT NULL, " +
            "`label` TEXT NOT NULL DEFAULT '', " +
            "`snapshotJson` TEXT NOT NULL, " +
            "PRIMARY KEY(`id`))",
        "CREATE INDEX IF NOT EXISTS " +
            "`index_main_layout_history_workspaceId_createdAt` " +
            "ON `main_layout_history` (`workspaceId`, `createdAt`)"
    )

    /** 38 -> 39: Main Workspace tables (G5). Additive only. */
    val MIGRATION_38_39 = object : Migration(38, 39) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_38_39_SQL.forEach { sql -> db.execSQL(sql) }
        }
    }

    /**
     * The exact DDL of the 39 -> 40 step, as data for the plain unit
     * test. Two new empty tables only (G11 Clock): alarms and timers,
     * UUID text keys like Main Workspace. No existing row is touched.
     * Backup v2 is generic over sqlite_master tables, so the new
     * tables are carried automatically; an older backup without them
     * leaves Clock as it is and is named in the restore warnings.
     * After a restore, ClockScheduler re-arms every enabled alarm
     * and running timer (BackupRepository hook, app start, boot).
     */
    val MIGRATION_39_40_SQL: List<String> = listOf(
        "CREATE TABLE IF NOT EXISTS `clock_alarms` (" +
            "`id` TEXT NOT NULL, " +
            "`hour` INTEGER NOT NULL, " +
            "`minute` INTEGER NOT NULL, " +
            "`label` TEXT NOT NULL DEFAULT '', " +
            "`purpose` TEXT NOT NULL DEFAULT '', " +
            "`repeatMask` INTEGER NOT NULL DEFAULT 0, " +
            "`enabled` INTEGER NOT NULL DEFAULT 1, " +
            "`targetKind` TEXT NOT NULL DEFAULT 'NONE', " +
            "`targetId` INTEGER NOT NULL DEFAULT 0, " +
            "`targetTitle` TEXT NOT NULL DEFAULT '', " +
            "`snoozeMinutes` INTEGER NOT NULL DEFAULT 5, " +
            "`snoozeMax` INTEGER NOT NULL DEFAULT 3, " +
            "`snoozesUsed` INTEGER NOT NULL DEFAULT 0, " +
            "`snoozedUntil` INTEGER NOT NULL DEFAULT 0, " +
            "`gentleWake` INTEGER NOT NULL DEFAULT 1, " +
            "`vibrate` INTEGER NOT NULL DEFAULT 1, " +
            "`nextTriggerAt` INTEGER NOT NULL DEFAULT 0, " +
            "`createdAt` INTEGER NOT NULL DEFAULT 0, " +
            "`updatedAt` INTEGER NOT NULL DEFAULT 0, " +
            "PRIMARY KEY(`id`))",
        "CREATE INDEX IF NOT EXISTS `index_clock_alarms_enabled` " +
            "ON `clock_alarms` (`enabled`)",
        "CREATE INDEX IF NOT EXISTS `index_clock_alarms_nextTriggerAt` " +
            "ON `clock_alarms` (`nextTriggerAt`)",
        "CREATE TABLE IF NOT EXISTS `clock_timers` (" +
            "`id` TEXT NOT NULL, " +
            "`label` TEXT NOT NULL DEFAULT '', " +
            "`durationMs` INTEGER NOT NULL, " +
            "`state` TEXT NOT NULL DEFAULT 'IDLE', " +
            "`endAtMs` INTEGER NOT NULL DEFAULT 0, " +
            "`remainingMs` INTEGER NOT NULL DEFAULT 0, " +
            "`position` INTEGER NOT NULL DEFAULT 0, " +
            "`createdAt` INTEGER NOT NULL DEFAULT 0, " +
            "`updatedAt` INTEGER NOT NULL DEFAULT 0, " +
            "PRIMARY KEY(`id`))",
        "CREATE INDEX IF NOT EXISTS `index_clock_timers_state` " +
            "ON `clock_timers` (`state`)",
        "CREATE INDEX IF NOT EXISTS `index_clock_timers_position` " +
            "ON `clock_timers` (`position`)"
    )

    /** 39 -> 40: Clock alarms/timers tables (G11). Additive only. */
    val MIGRATION_39_40 = object : Migration(39, 40) {
        override fun migrate(db: SupportSQLiteDatabase) {
            MIGRATION_39_40_SQL.forEach { sql -> db.execSQL(sql) }
        }
    }

    val ALL: Array<Migration> = arrayOf(
        MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7,
        MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12,
        MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24, MIGRATION_24_25, MIGRATION_25_26, MIGRATION_26_27, MIGRATION_27_28, MIGRATION_28_29, MIGRATION_29_30, MIGRATION_30_31, MIGRATION_31_32,
        MIGRATION_32_33, MIGRATION_33_34, MIGRATION_34_35, MIGRATION_35_36,
        MIGRATION_36_37, MIGRATION_37_38, MIGRATION_38_39, MIGRATION_39_40
    )
}
