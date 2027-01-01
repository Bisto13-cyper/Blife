package com.blife_os.bisto.data

import com.blife_os.bisto.core.BackupCell
import com.blife_os.bisto.core.BackupData
import com.blife_os.bisto.core.BackupFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 37 -> 38 step (per-page line-spacing, heading-size and accent
 * overrides) asserted as data: three additive nullable columns on
 * note_pages, nothing destructive, chain unbroken from 1 to 38.
 * Backup v2 is generic over tables/columns, so the new columns ride
 * along with no format change — proven by round-tripping a page row
 * carrying them; an older backup without them restores as inherit.
 */
class Migration3738Test {

    private val sql = BlifeMigrations.MIGRATION_37_38_SQL

    @Test
    fun `three nullable override columns, nothing destructive`() {
        assertEquals(
            listOf(
                "ALTER TABLE `note_pages` ADD COLUMN `lineSpacing` REAL",
                "ALTER TABLE `note_pages` ADD COLUMN `headingScale` REAL",
                "ALTER TABLE `note_pages` ADD COLUMN `accentColor` TEXT"
            ),
            sql
        )
        sql.forEach { statement ->
            listOf("DROP", "DELETE", "RENAME", "UPDATE", "FOREIGN KEY", "NOT NULL")
                .forEach { forbidden ->
                    assertTrue("$forbidden in: $statement", forbidden !in statement)
                }
        }
    }

    @Test
    fun `the chain runs unbroken from 1 to 38`() {
        val all = BlifeMigrations.ALL
        assertEquals(38, all.size)
        all.forEachIndexed { index, migration ->
            assertEquals(index + 1, migration.startVersion)
            assertEquals(index + 2, migration.endVersion)
        }
        assertEquals(37, BlifeMigrations.MIGRATION_37_38.startVersion)
        assertEquals(38, BlifeMigrations.MIGRATION_37_38.endVersion)
    }

    @Test
    fun `backup v2 carries the page overrides with no format change`() {
        val data = BackupData(
            exportedAt = 1L,
            schemaVersion = 38,
            tables = mapOf(
                "note_pages" to listOf(
                    mapOf(
                        "id" to BackupCell.number(7L),
                        "lineSpacing" to BackupCell.number(1.75),
                        "headingScale" to BackupCell.number(1.15),
                        "accentColor" to BackupCell.text("#3366FF")
                    )
                )
            ),
            preferences = emptyMap(),
            assets = emptyList()
        )
        val decoded = BackupFormat.decode(BackupFormat.encode(data))
        assertEquals(data.tables, decoded.tables)
    }
}
