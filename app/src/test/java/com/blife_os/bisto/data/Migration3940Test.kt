package com.blife_os.bisto.data

import com.blife_os.bisto.core.BackupCell
import com.blife_os.bisto.core.BackupData
import com.blife_os.bisto.core.BackupFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 39 -> 40 step (G11 Clock tables) asserted as data: two new
 * empty tables with UUID text keys, nothing destructive, chain
 * unbroken to 40. Backup v2 discovers tables from sqlite_master, so
 * clock rows ride along with no format change — proven by
 * round-tripping rows of each; after restore the scheduler re-arms
 * (BackupRepository hook), and an older backup without the tables
 * leaves Clock as it is, named in the restore warnings.
 */
class Migration3940Test {

    private val sql = BlifeMigrations.MIGRATION_39_40_SQL

    @Test
    fun `two new tables only, nothing destructive`() {
        val creates = sql.filter { it.startsWith("CREATE TABLE") }
        assertEquals(2, creates.size)
        listOf("clock_alarms", "clock_timers").forEach { table ->
            assertTrue(table, creates.any { "`$table`" in it })
        }
        sql.forEach { statement ->
            listOf("DROP", "DELETE", "RENAME", "ALTER", "FOREIGN KEY")
                .forEach { forbidden ->
                    assertTrue("$forbidden in: $statement", forbidden !in statement)
                }
        }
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
        assertEquals(39, BlifeMigrations.MIGRATION_39_40.startVersion)
        assertEquals(40, BlifeMigrations.MIGRATION_39_40.endVersion)
    }

    @Test
    fun `backup v2 carries clock tables with no format change`() {
        val data = BackupData(
            exportedAt = 1L,
            schemaVersion = 40,
            tables = mapOf(
                "clock_alarms" to listOf(
                    mapOf(
                        "id" to BackupCell.text("alarm-1"),
                        "hour" to BackupCell.number(7L),
                        "minute" to BackupCell.number(30L),
                        "label" to BackupCell.text("ألماني"),
                        "purpose" to BackupCell.text("جلسة الألماني"),
                        "repeatMask" to BackupCell.number(31L),
                        "enabled" to BackupCell.number(1L),
                        "targetKind" to BackupCell.text("HABIT"),
                        "targetId" to BackupCell.number(4L)
                    )
                ),
                "clock_timers" to listOf(
                    mapOf(
                        "id" to BackupCell.text("timer-1"),
                        "durationMs" to BackupCell.number(600_000L),
                        "state" to BackupCell.text("PAUSED"),
                        "remainingMs" to BackupCell.number(300_000L)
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
