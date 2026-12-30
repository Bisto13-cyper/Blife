package com.blife_os.bisto.core

import java.io.File
import java.io.InputStream

/**
 * Copying a picked file into app storage, with the backup limit enforced
 * while copying.
 *
 * A stored file larger than [BackupFormat.MAX_ASSET_BYTES] can never be
 * included in a whole-app backup, so accepting it would silently guarantee
 * a future backup failure. The copy therefore counts bytes as it goes
 * (a provider's reported size can lie or be absent) and aborts past the
 * cap, deleting the partial file: nothing half-stored is left behind, and
 * the caller can tell the user exactly why.
 */
object StoredFiles {

    enum class CopyOutcome { STORED, TOO_LARGE, EMPTY }

    /**
     * Copies [input] into [target], refusing more than [maxBytes].
     * On TOO_LARGE/EMPTY the partial/empty target is deleted.
     */
    fun copyCapped(
        input: InputStream,
        target: File,
        maxBytes: Long = BackupFormat.MAX_ASSET_BYTES.toLong()
    ): CopyOutcome {
        var total = 0L
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        target.outputStream().use { output ->
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) {
                    output.close()
                    target.delete()
                    return CopyOutcome.TOO_LARGE
                }
                output.write(buffer, 0, read)
            }
        }
        if (total == 0L) {
            target.delete()
            return CopyOutcome.EMPTY
        }
        return CopyOutcome.STORED
    }

    /** True when a stored file of [bytes] could not be carried by a backup. */
    fun tooLargeForBackup(bytes: Long): Boolean =
        bytes > BackupFormat.MAX_ASSET_BYTES
}
