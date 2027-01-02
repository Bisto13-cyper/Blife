package com.blife_os.bisto.data

import com.blife_os.bisto.core.BackupCell
import com.blife_os.bisto.core.BackupData
import com.blife_os.bisto.core.BackupFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 38 -> 39 step (G5 Main Workspace tables) asserted as data:
 * four new empty tables with UUID text keys, nothing destructive,
 * chain unbroken from 1 to 39. Backup v2 discovers tables from
 * sqlite_master, so the new tables ride along with no format
 * change — proven by round-tripping rows of each; an older backup
 * without them restores with Main left as it is (restore only
 * replaces tables the backup carries, and names absent tables in
 * its warnings).
 */
class Migration3839Test {

    private val sql = BlifeMigrations.MIGRATION_38_39_SQL

    @Test
    fun `four new tables only, nothing destructive`() {
        val creates = sql.filter { it.startsWith("CREATE TABLE") }
        assertEquals(4, creates.size)
        listOf(
            "main_workspaces", "main_groups",
            "main_placements", "main_layout_history"
        ).forEach { table ->
            assertTrue(table, creates.any { "`$table`" in it })
        }
        sql.forEach { statement ->
            listOf("DROP", "DELETE", "RENAME", "ALTER", "FOREIGN KEY")
                .forEach { forbidden ->
                    assertTrue("$forbidden in: $statement", forbidden !in statement)
                }
        }
        // UUID identity: text primary keys, no autoincrement.
        creates.forEach { assertTrue("PRIMARY KEY(`id`)" in it) }
        assertTrue(sql.none { "AUTOINCREMENT" in it })
    }

    @Test
    fun `the chain runs unbroken from 1 to 40`() {
        val all = BlifeMigrations.ALL
        assertEquals(39, all.size)
        all.forEachIndexed { index, migration ->
            assertEquals(index + 1, migration.startVersion)
            assertEquals(index + 2, migration.endVersion)
        }
        assertEquals(38, BlifeMigrations.MIGRATION_38_39.startVersion)
        assertEquals(39, BlifeMigrations.MIGRATION_38_39.endVersion)
    }

    @Test
    fun `backup v2 carries main tables with no format change`() {
        val data = BackupData(
            exportedAt = 1L,
            schemaVersion = 39,
            tables = mapOf(
                "main_workspaces" to listOf(
                    mapOf(
                        "id" to BackupCell.text("w-1"),
                        "name" to BackupCell.text("بيتي"),
                        "mode" to BackupCell.text("DASHBOARD"),
                        "position" to BackupCell.number(0L),
                        "isPreset" to BackupCell.number(0L)
                    )
                ),
                "main_placements" to listOf(
                    mapOf(
                        "id" to BackupCell.text("p-1"),
                        "workspaceId" to BackupCell.text("w-1"),
                        "kind" to BackupCell.text("SECTION"),
                        "sectionId" to BackupCell.text("notes"),
                        "itemId" to BackupCell.number(0L)
                    )
                ),
                "main_groups" to emptyList(),
                "main_layout_history" to emptyList()
            ),
            preferences = emptyMap(),
            assets = emptyList()
        )
        val decoded = BackupFormat.decode(BackupFormat.encode(data))
        assertEquals(data.tables, decoded.tables)
    }
}
