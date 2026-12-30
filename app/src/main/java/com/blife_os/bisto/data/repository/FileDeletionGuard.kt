package com.blife_os.bisto.data.repository

import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.history.HistoryRepository

/**
 * The last check before an app file (`images/…`, `attachments/…`) is deleted.
 *
 * Callers compute orphan candidates from the live content they just removed
 * (remaining page texts, remaining sheet rows). That universe is incomplete:
 * a file can still be referenced by a surviving history version (restoring
 * it must show the file), by settings (the default cover is shared by path
 * with every document created from it; section/page-default/theme
 * backgrounds likewise), or as another row's cover/background image.
 * Deleting it then is silent data loss, so every deletion path filters its
 * candidates through [unreferenced] first.
 *
 * [protectedPaths] is required, never defaulted: a caller that cannot say
 * what settings point at must not delete files. It is a provider so the
 * current preference values are read at deletion time, not captured stale.
 */
class FileDeletionGuard(
    private val db: BlifeDatabase,
    private val protectedPaths: () -> Set<String>
) {

    /** The subset of [candidates] nothing surviving references any more. */
    suspend fun unreferenced(candidates: Set<String>): Set<String> {
        if (candidates.isEmpty()) return emptySet()
        val kept = mutableSetOf<String>()
        kept += candidates intersect protectedPaths()
        if (kept.size < candidates.size) {
            kept += HistoryRepository(db).referencedAmong(candidates - kept)
        }
        if (kept.size < candidates.size) {
            kept += candidates intersect liveCoverAndBackgroundPaths()
        }
        return candidates - kept
    }

    /**
     * Cover/background fields on live rows. Page texts and sheet cells are
     * the callers' own still-used check; these fields are not in either.
     */
    private suspend fun liveCoverAndBackgroundPaths(): Set<String> {
        val paths = mutableSetOf<String>()
        paths += db.noteDao().allCoverUris()
        paths += db.ideaDao().allCoverUris()
        db.sheetDao().listAll().mapNotNullTo(paths) { it.coverUri }
        db.projectDao().listAll().mapNotNullTo(paths) { it.coverUri }
        db.roadmapDao().listAll().mapNotNullTo(paths) { it.coverUri }
        db.roadmapBlockDao().listAll().mapNotNullTo(paths) { it.imageUri }
        db.roadmapItemDao().listAll().mapNotNullTo(paths) { it.imageUri }
        db.notePageDao().listAll().mapNotNullTo(paths) { it.backgroundImage }
        return paths
    }
}
