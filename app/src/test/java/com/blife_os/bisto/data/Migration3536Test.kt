package com.blife_os.bisto.data

import com.blife_os.bisto.core.BackupCell
import com.blife_os.bisto.core.BackupData
import com.blife_os.bisto.core.BackupFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 35 -> 36 step (page margin/image/alignment overrides + Done archive
 * completion columns) asserted as data: additive columns only, existing
 * rows inherit/undated, chain unbroken from 1 to 36. Backup v2 is generic
 * over tables/columns, so the new columns ride along with no format
 * change — proven by round-tripping rows that carry them.
 */
class Migration3536Test {

    private val sql = BlifeMigrations.MIGRATION_35_36_SQL

    @Test
    fun `only additive columns are added`() {
        assertEquals(
            listOf(
                "ALTER TABLE `note_pages` ADD COLUMN `marginColor` TEXT",
                "ALTER TABLE `note_pages` ADD COLUMN `backgroundImage` TEXT",
                "ALTER TABLE `note_pages` ADD COLUMN `alignment` TEXT",
                "ALTER TABLE `ideas` ADD COLUMN `completedAt` INTEGER",
                "ALTER TABLE `ideas` ADD COLUMN `statusBeforeDone` TEXT NOT NULL DEFAULT ''"
            ),
            sql
        )
        sql.forEach { statement ->
            listOf("DROP", "DELETE", "RENAME", "UPDATE", "FOREIGN KEY").forEach { forbidden ->
                assertTrue("$forbidden in: $statement", forbidden !in statement)
            }
        }
    }

    @Test
    fun `the chain runs unbroken from 1 to 36`() {
        val all = BlifeMigrations.ALL
        assertEquals(35, all.size)
        all.forEachIndexed { index, migration ->
            assertEquals(index + 1, migration.startVersion)
            assertEquals(index + 2, migration.endVersion)
        }
        assertEquals(35, BlifeMigrations.MIGRATION_35_36.startVersion)
        assertEquals(36, BlifeMigrations.MIGRATION_35_36.endVersion)
    }

    @Test
    fun `backup v2 carries the new columns with no format change`() {
        val data = BackupData(
            exportedAt = 1L,
            schemaVersion = 36,
            tables = mapOf(
                "note_pages" to listOf(
                    mapOf(
                        "id" to BackupCell.number(7L),
                        "marginColor" to BackupCell.text("#112233"),
                        "backgroundImage" to BackupCell.text("images/page.jpg"),
                        "alignment" to BackupCell.text("CENTER")
                    )
                ),
                "ideas" to listOf(
                    mapOf(
                        "id" to BackupCell.number(3L),
                        "status" to BackupCell.text("DONE"),
                        "completedAt" to BackupCell.number(123456L),
                        "statusBeforeDone" to BackupCell.text("STARTED")
                    )
                )
            ),
            preferences = emptyMap(),
            assets = emptyList()
        )
        val decoded = BackupFormat.decode(BackupFormat.encode(data))
        assertEquals(data.tables, decoded.tables)
        assertEquals(
            "#112233",
            decoded.tables.getValue("note_pages").first().getValue("marginColor").value
        )
    }
}
