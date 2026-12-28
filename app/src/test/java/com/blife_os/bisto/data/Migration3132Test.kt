package com.blife_os.bisto.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 31 -> 32 step (Phase 5: conditional rules, row timestamps, saved views)
 * asserted as data: additive only, defaults that leave every existing sheet,
 * model and row exactly as it was, and the chain unbroken from 1 to 36.
 */
class Migration3132Test {

    private val sql = BlifeMigrations.MIGRATION_31_32_SQL

    @Test
    fun `every statement is additive`() {
        assertEquals(6, sql.size)
        sql.forEach { statement ->
            assertTrue(
                statement,
                statement.contains(" ADD COLUMN ") ||
                    statement.startsWith("CREATE TABLE") ||
                    statement.startsWith("CREATE INDEX")
            )
            listOf("DROP", "DELETE", "UPDATE ", "RENAME").forEach { forbidden ->
                assertTrue("$forbidden in: $statement", forbidden !in statement)
            }
        }
    }

    @Test
    fun `new columns and table carry safe defaults`() {
        assertTrue(sql.any { it == "ALTER TABLE `sheets` ADD COLUMN `rulesJson` TEXT NOT NULL DEFAULT ''" })
        assertTrue(sql.any { it == "ALTER TABLE `sheet_models` ADD COLUMN `rulesJson` TEXT NOT NULL DEFAULT ''" })
        assertTrue(sql.any { it == "ALTER TABLE `sheet_rows` ADD COLUMN `createdAt` INTEGER NOT NULL DEFAULT 0" })
        assertTrue(sql.any { it == "ALTER TABLE `sheet_rows` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0" })
        assertTrue(sql.any { it.startsWith("CREATE TABLE IF NOT EXISTS `sheet_views`") })
        assertTrue(sql.any { "index_sheet_views_sheetId" in it })
    }

    @Test
    fun `the chain runs unbroken from 1 to 36`() {
        val all = BlifeMigrations.ALL
        assertEquals(35, all.size)
        all.forEachIndexed { index, migration ->
            assertEquals(index + 1, migration.startVersion)
            assertEquals(index + 2, migration.endVersion)
        }
        assertEquals(31, BlifeMigrations.MIGRATION_31_32.startVersion)
        assertEquals(32, BlifeMigrations.MIGRATION_31_32.endVersion)
    }
}
