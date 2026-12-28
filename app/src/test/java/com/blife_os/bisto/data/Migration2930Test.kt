package com.blife_os.bisto.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 29 -> 30 step (idea priority/kind/reminder) asserted as data: additive only,
 * every new NOT NULL column defaulted so existing ideas survive as full ideas of
 * normal priority with no reminder, and the chain still runs unbroken from 1 to 36.
 */
class Migration2930Test {

    private val sql = BlifeMigrations.MIGRATION_29_30_SQL

    @Test
    fun `every statement is an additive column on ideas`() {
        assertEquals(4, sql.size)
        sql.forEach { statement ->
            assertTrue(statement, statement.startsWith("ALTER TABLE `ideas` ADD COLUMN "))
            listOf("DROP", "DELETE", "UPDATE ", "RENAME").forEach { forbidden ->
                assertTrue("$forbidden in: $statement", forbidden !in statement)
            }
        }
    }

    @Test
    fun `new columns carry the defaults existing ideas effectively had`() {
        assertTrue(sql.any { "`priority` TEXT NOT NULL DEFAULT 'NORMAL'" in it })
        assertTrue(sql.any { "`kind` TEXT NOT NULL DEFAULT 'FULL'" in it })
        assertTrue(sql.any { it.endsWith("`reminderAt` INTEGER") })
        assertTrue(sql.any { "`reminderFired` INTEGER NOT NULL DEFAULT 0" in it })
    }

    @Test
    fun `the chain runs unbroken from 1 to 36`() {
        val all = BlifeMigrations.ALL
        assertEquals(35, all.size)
        all.forEachIndexed { index, migration ->
            assertEquals(index + 1, migration.startVersion)
            assertEquals(index + 2, migration.endVersion)
        }
        assertEquals(29, BlifeMigrations.MIGRATION_29_30.startVersion)
        assertEquals(30, BlifeMigrations.MIGRATION_29_30.endVersion)
    }
}
