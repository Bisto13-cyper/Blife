package com.blife_os.bisto.data

import com.blife_os.bisto.core.BackupCell
import com.blife_os.bisto.core.BackupData
import com.blife_os.bisto.core.BackupFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 36 -> 37 step (roadmap stable identity for @-mentions) asserted
 * as data: one additive column, backfilled per existing roadmap before
 * the unique index lands, chain unbroken from 1 to 40. Backup v2 is
 * generic over tables/columns, so the new column rides along with no
 * format change — proven by round-tripping a roadmap row carrying it,
 * and restore mints identities for older backups via
 * STABLE_ID_TABLES_CURRENT.
 */
class Migration3637Test {

    private val sql = BlifeMigrations.MIGRATION_36_37_SQL

    @Test
    fun `column lands blank before the unique index`() {
        assertEquals(
            listOf(
                "ALTER TABLE `roadmaps` ADD COLUMN `stableId` " +
                    "TEXT NOT NULL DEFAULT ''",
                "CREATE UNIQUE INDEX IF NOT EXISTS " +
                    "`index_roadmaps_stableId` ON `roadmaps` (`stableId`)"
            ),
            sql
        )
        sql.forEach { statement ->
            listOf("DROP", "DELETE", "RENAME", "UPDATE", "FOREIGN KEY")
                .forEach { forbidden ->
                    assertTrue("$forbidden in: $statement", forbidden !in statement)
                }
        }
    }

    @Test
    fun `the chain runs unbroken from 1 to 40`() {
        val all = BlifeMigrations.ALL
        assertEquals(39, all.size)
        all.forEachIndexed { index, migration ->
            assertEquals(index + 1, migration.startVersion)
            assertEquals(index + 2, migration.endVersion)
        }
        assertEquals(36, BlifeMigrations.MIGRATION_36_37.startVersion)
        assertEquals(37, BlifeMigrations.MIGRATION_36_37.endVersion)
    }

    @Test
    fun `roadmaps join the current stable-id tables only`() {
        // The 32 -> 33 migration must not try to backfill a column
        // roadmaps does not have yet; backup restore uses the current set.
        assertTrue("roadmaps" !in BlifeMigrations.STABLE_ID_TABLES)
        assertEquals(
            BlifeMigrations.STABLE_ID_TABLES + "roadmaps",
            BlifeMigrations.STABLE_ID_TABLES_CURRENT
        )
    }

    @Test
    fun `backup v2 carries the roadmap stable id with no format change`() {
        val stableId = "11111111-1111-4111-8111-111111111111"
        val data = BackupData(
            exportedAt = 1L,
            schemaVersion = 37,
            tables = mapOf(
                "roadmaps" to listOf(
                    mapOf(
                        "id" to BackupCell.number(4L),
                        "name" to BackupCell.text("German"),
                        "stableId" to BackupCell.text(stableId)
                    )
                )
            ),
            preferences = emptyMap(),
            assets = emptyList()
        )
        val decoded = BackupFormat.decode(BackupFormat.encode(data))
        assertEquals(data.tables, decoded.tables)
        assertEquals(
            stableId,
            decoded.tables.getValue("roadmaps").first()
                .getValue("stableId").value
        )
    }
}
