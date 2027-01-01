package com.blife_os.bisto.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 33 -> 34 step (Phase 8: version history) asserted as data: two new
 * empty tables and their indexes, nothing existing touched, chain unbroken
 * from 1 to 36.
 */
class Migration3334Test {

    private val sql = BlifeMigrations.MIGRATION_33_34_SQL

    @Test
    fun `every statement only creates`() {
        sql.forEach { statement ->
            assertTrue(
                statement,
                statement.startsWith("CREATE TABLE IF NOT EXISTS") ||
                    statement.startsWith("CREATE INDEX IF NOT EXISTS")
            )
            listOf("DROP", "DELETE", "RENAME", "ALTER", "FOREIGN KEY").forEach { forbidden ->
                assertTrue("$forbidden in: $statement", forbidden !in statement)
            }
        }
    }

    @Test
    fun `history tables carry blobs and manifests keyed by stable id`() {
        val blobs = sql.single { it.contains("`history_blobs`") && it.startsWith("CREATE TABLE") }
        assertTrue(blobs.contains("`hash` TEXT NOT NULL"))
        assertTrue(blobs.contains("`content` BLOB NOT NULL"))
        assertTrue(blobs.contains("PRIMARY KEY(`hash`)"))
        val versions =
            sql.single { it.contains("`history_versions`") && it.startsWith("CREATE TABLE") }
        listOf(
            "`ownerKind`", "`ownerStableId`", "`createdAt`", "`label`", "`pinned`",
            "`manifestJson`", "`manifestHash`", "`sizeBytes`"
        ).forEach { column -> assertTrue(column, column in versions) }
        assertTrue(sql.any {
            "index_history_versions_ownerKind_ownerStableId_createdAt" in it
        })
        assertTrue(sql.any { "index_history_versions_manifestHash" in it })
    }

    @Test
    fun `the chain runs unbroken from 1 to 38`() {
        val all = BlifeMigrations.ALL
        assertEquals(38, all.size)
        all.forEachIndexed { index, migration ->
            assertEquals(index + 1, migration.startVersion)
            assertEquals(index + 2, migration.endVersion)
        }
        assertEquals(33, BlifeMigrations.MIGRATION_33_34.startVersion)
        assertEquals(34, BlifeMigrations.MIGRATION_33_34.endVersion)
    }
}
