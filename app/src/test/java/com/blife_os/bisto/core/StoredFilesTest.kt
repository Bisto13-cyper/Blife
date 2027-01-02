package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files

/**
 * The attach-time cap: a file that could never enter a backup is refused
 * while copying, with no partial file left behind. Small caps here; the
 * real 32 MiB boundary is tested as a predicate, not by allocating it.
 */
class StoredFilesTest {

    private fun tempTarget(): File =
        Files.createTempDirectory("blife-stored").resolve("copy.bin").toFile()

    @Test
    fun copy_under_cap_is_stored_whole() {
        val target = tempTarget()
        val outcome = StoredFiles.copyCapped(
            ByteArrayInputStream(ByteArray(100) { 7 }), target, maxBytes = 100
        )
        assertEquals(StoredFiles.CopyOutcome.STORED, outcome)
        assertEquals(100L, target.length())
    }

    @Test
    fun copy_over_cap_is_refused_and_partial_deleted() {
        val target = tempTarget()
        val outcome = StoredFiles.copyCapped(
            ByteArrayInputStream(ByteArray(101) { 7 }), target, maxBytes = 100
        )
        assertEquals(StoredFiles.CopyOutcome.TOO_LARGE, outcome)
        assertFalse(target.exists())
    }

    @Test
    fun empty_copy_is_refused_and_deleted() {
        val target = tempTarget()
        val outcome = StoredFiles.copyCapped(
            ByteArrayInputStream(ByteArray(0)), target, maxBytes = 100
        )
        assertEquals(StoredFiles.CopyOutcome.EMPTY, outcome)
        assertFalse(target.exists())
    }

    @Test
    fun backup_size_boundary_is_strictly_greater() {
        assertFalse(StoredFiles.tooLargeForBackup(BackupFormat.MAX_ASSET_BYTES.toLong()))
        assertTrue(StoredFiles.tooLargeForBackup(BackupFormat.MAX_ASSET_BYTES + 1L))
    }
}
