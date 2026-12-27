package com.blife_os.bisto.data

import com.blife_os.bisto.core.BackupCell
import com.blife_os.bisto.core.BackupData
import com.blife_os.bisto.core.BackupFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 34 -> 35 step (page titles for the selector) asserted as data: one
 * additive column, existing pages untitled, nothing else touched, chain
 * unbroken from 1 to 35. Backup v2 is generic over tables/columns, so the
 * new column rides along with no format change — proven by round-tripping a
 * note_pages row that carries a title.
 */
class Migration3435Test {

    private val sql = BlifeMigrations.MIGRATION_34_35_SQL

    @Test
    fun `the only statement adds a blank-default title column to note_pages`() {
        assertEquals(
            listOf("ALTER TABLE `note_pages` ADD COLUMN `title` TEXT NOT NULL DEFAULT ''"),
            sql
        )
        sql.forEach { statement ->
            listOf("DROP", "DELETE", "RENAME", "UPDATE", "FOREIGN KEY").forEach { forbidden ->
                assertTrue("$forbidden in: $statement", forbidden !in statement)
            }
        }
    }

    @Test
    fun `the chain runs unbroken from 1 to 35`() {
        val all = BlifeMigrations.ALL
        assertEquals(34, all.size)
        all.forEachIndexed { index, migration ->
            assertEquals(index + 1, migration.startVersion)
            assertEquals(index + 2, migration.endVersion)
        }
        assertEquals(34, BlifeMigrations.MIGRATION_34_35.startVersion)
        assertEquals(35, BlifeMigrations.MIGRATION_34_35.endVersion)
    }

    @Test
    fun `backup v2 carries a page title with no format change`() {
        val data = BackupData(
            exportedAt = 1L,
            schemaVersion = 35,
            tables = mapOf(
                "note_pages" to listOf(
                    mapOf(
                        "id" to BackupCell.number(7L),
                        "ownerId" to BackupCell.number(3L),
                        "ownerKind" to BackupCell.text("note"),
                        "position" to BackupCell.number(0),
                        "text" to BackupCell.text("words"),
                        "stableId" to BackupCell.text("page-uuid"),
                        "title" to BackupCell.text("Shopping (Copy)")
                    ),
                    mapOf(
                        "id" to BackupCell.number(8L),
                        "ownerId" to BackupCell.number(3L),
                        "ownerKind" to BackupCell.text("note"),
                        "position" to BackupCell.number(1),
                        "text" to BackupCell.text(""),
                        "stableId" to BackupCell.text("page-uuid-2"),
                        "title" to BackupCell.text("")
                    )
                )
            ),
            preferences = emptyMap(),
            assets = emptyList()
        )
        val decoded = BackupFormat.decode(BackupFormat.encode(data))
        assertEquals(data.tables, decoded.tables)
        assertEquals(
            "Shopping (Copy)",
            decoded.tables.getValue("note_pages").first().getValue("title").value
        )
    }
}
