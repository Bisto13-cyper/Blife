package com.blife_os.bisto.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 30 -> 31 step (sheet special rows + informational source model, model
 * updatedAt) asserted as data: additive only, defaults that leave every existing
 * sheet and model exactly as it was, and the chain unbroken from 1 to 36.
 */
class Migration3031Test {

    private val sql = BlifeMigrations.MIGRATION_30_31_SQL

    @Test
    fun `every statement is an additive defaulted column`() {
        assertEquals(3, sql.size)
        sql.forEach { statement ->
            assertTrue(statement, statement.contains(" ADD COLUMN "))
            listOf("DROP", "DELETE", "UPDATE ", "RENAME").forEach { forbidden ->
                assertTrue("$forbidden in: $statement", forbidden !in statement)
            }
        }
    }

    @Test
    fun `new columns carry the defaults existing rows effectively had`() {
        assertTrue(sql.any { it == "ALTER TABLE `sheets` ADD COLUMN `specialRowsJson` TEXT NOT NULL DEFAULT ''" })
        assertTrue(sql.any { it == "ALTER TABLE `sheets` ADD COLUMN `sourceModelId` INTEGER" })
        assertTrue(sql.any { it == "ALTER TABLE `sheet_models` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0" })
    }

    @Test
    fun `the chain runs unbroken from 1 to 40`() {
        val all = BlifeMigrations.ALL
        assertEquals(39, all.size)
        all.forEachIndexed { index, migration ->
            assertEquals(index + 1, migration.startVersion)
            assertEquals(index + 2, migration.endVersion)
        }
        assertEquals(30, BlifeMigrations.MIGRATION_30_31.startVersion)
        assertEquals(31, BlifeMigrations.MIGRATION_30_31.endVersion)
    }
}
