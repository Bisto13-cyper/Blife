package com.blife_os.bisto.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 28 -> 29 step (document groups, cover/icon/position on notes and ideas) asserted as
 * data: additive only, every new NOT NULL column defaulted so existing rows survive, and the
 * migration chain still runs unbroken from 1 to 36. The SQL itself runs against a real
 * database only on a device/CI; this guards its shape in the plain unit-test layer.
 *
 * Note: this test reads the data layer, so the /tmp plain-core compile script must exclude
 * app/src/test/.../data (Gradle unit tests see the main source set and run it as-is).
 */
class Migration2829Test {

    private val sql = BlifeMigrations.MIGRATION_28_29_SQL

    @Test
    fun `every statement is additive`() {
        assertEquals(11, sql.size)
        sql.forEach { statement ->
            val additive = statement.startsWith("CREATE TABLE IF NOT EXISTS") ||
                statement.startsWith("CREATE INDEX IF NOT EXISTS") ||
                (statement.startsWith("ALTER TABLE") && " ADD COLUMN " in statement)
            assertTrue("not additive: $statement", additive)
            listOf("DROP", "DELETE", "UPDATE ", "RENAME").forEach { forbidden ->
                assertTrue("$forbidden in: $statement", forbidden !in statement)
            }
        }
    }

    @Test
    fun `document_groups is created with both indices`() {
        val create = sql.single { it.startsWith("CREATE TABLE") }
        listOf(
            "`document_groups`",
            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL",
            "`ownerKind` TEXT NOT NULL",
            "`parentId` INTEGER NOT NULL DEFAULT 0",
            "`name` TEXT NOT NULL",
            "`icon` TEXT NOT NULL DEFAULT ''",
            "`colour` TEXT NOT NULL DEFAULT ''",
            "`position` INTEGER NOT NULL DEFAULT 0",
            "`createdAt` INTEGER NOT NULL"
        ).forEach { fragment -> assertTrue("$fragment missing from $create", fragment in create) }

        assertTrue(sql.any { "index_document_groups_ownerKind" in it })
        assertTrue(sql.any { "index_document_groups_parentId" in it })
    }

    @Test
    fun `notes and ideas each gain the four document columns, defaulted`() {
        listOf("notes", "ideas").forEach { table ->
            val alters = sql.filter { it.startsWith("ALTER TABLE `$table`") }
            assertEquals(4, alters.size)
            assertTrue(alters.any { "`groupId` INTEGER NOT NULL DEFAULT 0" in it })
            assertTrue(alters.any { it.endsWith("`coverUri` TEXT") })
            assertTrue(alters.any { "`icon` TEXT NOT NULL DEFAULT ''" in it })
            assertTrue(alters.any { "`position` INTEGER NOT NULL DEFAULT 0" in it })
        }
    }

    @Test
    fun `the chain runs unbroken from 1 to 38 with no destructive step`() {
        val all = BlifeMigrations.ALL
        assertEquals(38, all.size)
        all.forEachIndexed { index, migration ->
            assertEquals(index + 1, migration.startVersion)
            assertEquals(index + 2, migration.endVersion)
        }
        assertEquals(28, BlifeMigrations.MIGRATION_28_29.startVersion)
        assertEquals(29, BlifeMigrations.MIGRATION_28_29.endVersion)
    }
}
