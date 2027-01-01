package com.blife_os.bisto.data

import com.blife_os.bisto.core.StableIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 32 -> 33 step (Phase 7: stable identity + relations) asserted as data:
 * eight additive identity columns, unique indexes only after the backfill,
 * one new relations table indexed in both directions, and the chain unbroken
 * from 1 to 36. The backfill rule itself is proven in RelationsTest; here we
 * prove the DDL can never fail an existing row.
 */
class Migration3233Test {

    private val sql = BlifeMigrations.MIGRATION_32_33_SQL

    @Test
    fun `every statement is additive`() {
        sql.forEach { statement ->
            assertTrue(
                statement,
                statement.contains(" ADD COLUMN ") ||
                    statement.startsWith("CREATE TABLE") ||
                    statement.startsWith("CREATE UNIQUE INDEX") ||
                    statement.startsWith("CREATE INDEX")
            )
            listOf("DROP", "DELETE", "RENAME").forEach { forbidden ->
                assertTrue("$forbidden in: $statement", forbidden !in statement)
            }
        }
    }

    @Test
    fun `exactly the plan tables gain a stable id column`() {
        val altered = sql.filter { it.contains(" ADD COLUMN ") }
            .map { it.substringAfter("ALTER TABLE `").substringBefore("`") }
        assertEquals(BlifeMigrations.STABLE_ID_TABLES, altered)
        assertEquals(
            listOf(
                "notes", "ideas", "sheets", "sheet_models",
                "people", "projects", "note_pages", "sheet_rows"
            ),
            altered
        )
        sql.filter { it.contains(" ADD COLUMN ") }.forEach { statement ->
            assertTrue(
                statement,
                statement.endsWith("ADD COLUMN `stableId` TEXT NOT NULL DEFAULT ''")
            )
        }
    }

    @Test
    fun `unique indexes come after every column so backfill runs first`() {
        val lastColumn = sql.indexOfLast { it.contains(" ADD COLUMN ") }
        val firstUnique = sql.indexOfFirst { it.startsWith("CREATE UNIQUE INDEX") }
        assertTrue(firstUnique > lastColumn)
        BlifeMigrations.STABLE_ID_TABLES.forEach { table ->
            assertTrue(
                table,
                sql.any {
                    it == "CREATE UNIQUE INDEX IF NOT EXISTS " +
                        "`index_${table}_stableId` ON `$table` (`stableId`)"
                }
            )
        }
    }

    @Test
    fun `relations table is indexed both directions with a unique link`() {
        assertTrue(sql.any { it.startsWith("CREATE TABLE IF NOT EXISTS `relations`") })
        assertTrue(sql.any {
            "index_relations_sourceKind_sourceStableId_targetKind_targetStableId_relationType" in it &&
                it.startsWith("CREATE UNIQUE INDEX")
        })
        assertTrue(sql.any { "index_relations_sourceKind_sourceStableId`" in it })
        assertTrue(sql.any { "index_relations_targetKind_targetStableId`" in it })
        // No foreign keys: modules stay independent, targets may arrive later.
        assertTrue(sql.none { "FOREIGN KEY" in it })
    }

    @Test
    fun `backfill gives every legacy row a distinct valid identity`() {
        val legacy = List(500) { "" }
        val landed = StableIds.backfill(legacy)
        assertEquals(500, landed.toSet().size)
        assertTrue(landed.all { StableIds.isValid(it) })
    }

    @Test
    fun `the chain runs unbroken from 1 to 40`() {
        val all = BlifeMigrations.ALL
        assertEquals(39, all.size)
        all.forEachIndexed { index, migration ->
            assertEquals(index + 1, migration.startVersion)
            assertEquals(index + 2, migration.endVersion)
        }
        assertEquals(32, BlifeMigrations.MIGRATION_32_33.startVersion)
        assertEquals(33, BlifeMigrations.MIGRATION_32_33.endVersion)
    }
}
