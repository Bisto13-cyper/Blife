package com.blife_os.bisto.data.history

import androidx.room.withTransaction
import com.blife_os.bisto.core.DocumentDerived
import com.blife_os.bisto.core.FileReferences
import com.blife_os.bisto.core.HistoryCore
import com.blife_os.bisto.core.SheetHistory
import com.blife_os.bisto.core.SheetType
import com.blife_os.bisto.core.StableIds
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.entity.HistoryBlobEntity
import com.blife_os.bisto.data.entity.HistoryVersionEntity
import com.blife_os.bisto.data.entity.NoteBlockEntity
import com.blife_os.bisto.data.entity.NotePageEntity
import kotlinx.coroutines.flow.Flow
import java.io.File

/**
 * Bounded local version history for Notes/Ideas documents (Phase 8)
 * and Sheets, which reuse the same blob/manifest store with
 * ownerKind "sheet" (see [SheetHistory]).
 *
 * Capture reads the live document (metadata row + pages + blocks) and
 * stores a complete manifest plus only the block blobs that are not
 * already stored. Taking a version never touches live data. Restore first
 * captures the current state as a safety version, so restore is itself
 * reversible, then reconstructs pages/blocks/metadata in one transaction,
 * preserving the document's stableId (relations keep pointing at it) and
 * page/block identities where they are still free.
 *
 * Cleanup deletes manifests first, then blobs no surviving manifest
 * references, in one transaction; a crash mid-cleanup therefore leaves
 * either everything or a consistent remainder — orphaned blobs at worst,
 * which the next cleanup reclaims. Cleanup only ever names history rows;
 * live documents are not reachable from it.
 */
class HistoryRepository(
    private val db: BlifeDatabase,
    /** App files dir, for labelling missing image/attachment references. */
    private val filesDir: File? = null
) {
    private val history = db.historyDao()
    private val pages = db.notePageDao()
    private val blocks = db.noteBlockDao()

    sealed interface CaptureResult {
        data class Saved(val versionId: Long, val addedBytes: Long) : CaptureResult
        /** Current state already is the newest version; nothing stored. */
        data object Unchanged : CaptureResult
        data object DocumentMissing : CaptureResult
        data object Disabled : CaptureResult
    }

    data class Usage(
        val totalBytes: Long,
        val blobBytes: Long,
        val manifestBytes: Long,
        val versionCount: Int,
        val blobCount: Int,
        val pinnedBytes: Long
    )

    data class RestoreResult(
        val safetyVersionId: Long?,
        val missingReferences: List<String>,
        val damagedBlocks: Int
    )

    suspend fun versions(kind: String, stableId: String): List<HistoryVersionEntity> =
        history.forDocument(kind, stableId)

    suspend fun versionCount(kind: String, stableId: String): Int =
        history.forDocument(kind, stableId).size

    suspend fun lastCaptureAt(kind: String, stableId: String): Long =
        history.latest(kind, stableId)?.createdAt ?: 0L

    /**
     * Capture the document's current state. [force] (manual/safety) skips
     * the enabled gate but never the identical-state dedupe.
     */
    suspend fun capture(
        kind: String,
        documentId: Long,
        policy: HistoryCore.Policy,
        trigger: HistoryCore.Trigger,
        label: String = "",
        now: Long = System.currentTimeMillis()
    ): CaptureResult {
        // Sheets have their own capture path; never snapshot one as a note.
        if (kind == SheetHistory.OWNER_KIND) return CaptureResult.DocumentMissing
        val snapshot = snapshotOf(kind, documentId) ?: return CaptureResult.DocumentMissing
        val (stableId, manifest, blockSnapshots) = snapshot
        if (!HistoryCore.shouldCapture(
                policy, trigger, lastCaptureAt(kind, stableId), now
            )
        ) {
            return CaptureResult.Disabled
        }
        return store(kind, stableId, manifest, blockSnapshots, label, now)
    }

    private suspend fun store(
        kind: String,
        stableId: String,
        manifest: HistoryCore.Manifest,
        blockSnapshots: List<HistoryCore.BlockSnapshot>,
        label: String,
        now: Long
    ): CaptureResult = db.withTransaction {
        val manifestJson = manifest.encode()
        val manifestHash = HistoryCore.sha256Hex(manifestJson.toByteArray(Charsets.UTF_8))
        val latest = history.latest(kind, stableId)
        if (latest != null && latest.manifestHash == manifestHash) {
            return@withTransaction CaptureResult.Unchanged
        }
        val existing = history.allBlobHashes().toSet()
        val newBlobs = blockSnapshots
            .distinctBy { it.hash }
            .filter { it.hash !in existing }
            .map { block ->
                val canonical = block.canonical()
                val stored = HistoryCore.compress(canonical)
                HistoryBlobEntity(
                    hash = block.hash,
                    content = stored,
                    size = stored.size.toLong(),
                    rawSize = canonical.size.toLong(),
                    createdAt = now
                )
            }
        if (newBlobs.isNotEmpty()) history.insertBlobs(newBlobs)
        val addedBytes = manifestJson.toByteArray(Charsets.UTF_8).size.toLong() +
            newBlobs.sumOf { it.size }
        val versionId = history.insertVersion(
            HistoryVersionEntity(
                ownerKind = kind,
                ownerStableId = stableId,
                createdAt = now,
                label = label,
                manifestJson = manifestJson,
                manifestHash = manifestHash,
                sizeBytes = addedBytes
            )
        )
        CaptureResult.Saved(versionId, addedBytes)
    }

    /** Current live state as a manifest + its blocks, or null if gone. */
    private suspend fun snapshotOf(
        kind: String,
        documentId: Long
    ): Triple<String, HistoryCore.Manifest, List<HistoryCore.BlockSnapshot>>? {
        val meta = documentMeta(kind, documentId) ?: return null
        val pageEntities = pages.forOwner(documentId, kind)
        val allBlocks = mutableListOf<HistoryCore.BlockSnapshot>()
        val pageSnapshots = pageEntities.map { page ->
            val pageBlocks = blocks.forPage(page.id).map { block ->
                HistoryCore.BlockSnapshot(block.id, block.kind, block.data, block.content)
            }
            allBlocks += pageBlocks
            HistoryCore.PageSnapshot(
                stableId = page.stableId,
                paper = page.paper,
                background = page.background,
                ink = page.ink,
                fontSp = page.fontSp,
                font = page.font,
                blocks = pageBlocks.map { it.id to it.hash },
                title = page.title,
                marginColor = page.marginColor,
                backgroundImage = page.backgroundImage,
                alignment = page.alignment,
                lineSpacing = page.lineSpacing,
                headingScale = page.headingScale,
                accentColor = page.accentColor
            )
        }
        val manifest = HistoryCore.Manifest(
            title = meta.title,
            tags = meta.tags,
            ink = meta.ink,
            fontSp = meta.fontSp,
            coverUri = meta.coverUri,
            icon = meta.icon,
            extra = meta.extra,
            pages = pageSnapshots
        )
        return Triple(meta.stableId, manifest, allBlocks)
    }

    private data class Meta(
        val stableId: String,
        val title: String,
        val tags: String,
        val ink: String,
        val fontSp: Float,
        val coverUri: String?,
        val icon: String,
        val extra: Map<String, String>
    )

    private suspend fun documentMeta(kind: String, documentId: Long): Meta? =
        if (kind == NotePageEntity.OWNER_IDEA) {
            db.ideaDao().byId(documentId)?.let { idea ->
                Meta(
                    stableId = idea.stableId,
                    title = idea.title,
                    tags = idea.tags,
                    ink = idea.ink,
                    fontSp = idea.fontSp,
                    coverUri = idea.coverUri,
                    icon = idea.icon,
                    extra = mapOf(
                        "status" to idea.status.name,
                        "priority" to idea.priority.name,
                        "kind" to idea.kind.name,
                        "groupId" to idea.groupId.toString()
                    )
                )
            }
        } else {
            db.noteDao().byId(documentId)?.let { note ->
                Meta(
                    stableId = note.stableId,
                    title = note.title,
                    tags = note.tags,
                    ink = note.ink,
                    fontSp = note.fontSp,
                    coverUri = note.coverUri,
                    icon = note.icon,
                    extra = mapOf(
                        "projectId" to (note.projectId?.toString() ?: ""),
                        "pinned" to note.pinned.toString(),
                        "groupId" to note.groupId.toString()
                    )
                )
            }
        }


    // -----------------------------------------------------------------
    // Sheets: same store, ownerKind "sheet". Retention, pinning, usage
    // and cleanup already cover these versions because a sheet version
    // is an ordinary manifest whose blobs are its rows.
    // -----------------------------------------------------------------

    /** The sheet's current state as a snapshot, or null if it is gone. */
    suspend fun snapshotSheet(sheetId: Long): SheetHistory.SheetSnapshot? {
        val sheet = db.sheetDao().byId(sheetId) ?: return null
        return SheetHistory.SheetSnapshot(
            stableId = sheet.stableId,
            title = sheet.title,
            type = sheet.type.name,
            coverUri = sheet.coverUri,
            columnsJson = sheet.columnsJson,
            bandsJson = sheet.bandsJson,
            restrictScores = sheet.restrictScores,
            tint = sheet.tint,
            groupId = sheet.groupId,
            themeJson = sheet.themeJson,
            note = sheet.note,
            specialRowsJson = sheet.specialRowsJson,
            sourceModelId = sheet.sourceModelId,
            rulesJson = sheet.rulesJson,
            rows = db.sheetRowDao().forSheet(sheetId).map { row ->
                SheetHistory.RowSnapshot(
                    stableId = row.stableId,
                    position = row.position,
                    cellsJson = row.cellsJson,
                    createdAt = row.createdAt,
                    updatedAt = row.updatedAt
                )
            },
            views = db.sheetViewDao().forSheet(sheetId).map { view ->
                SheetHistory.ViewSnapshot(
                    name = view.name,
                    kind = view.kind,
                    configJson = view.configJson,
                    position = view.position,
                    createdAt = view.createdAt,
                    updatedAt = view.updatedAt
                )
            }
        )
    }

    /** Capture the sheet's current state as a version. */
    suspend fun captureSheet(
        sheetId: Long,
        policy: HistoryCore.Policy,
        trigger: HistoryCore.Trigger,
        label: String = "",
        now: Long = System.currentTimeMillis()
    ): CaptureResult {
        val snapshot = snapshotSheet(sheetId)
            ?: return CaptureResult.DocumentMissing
        if (!HistoryCore.shouldCapture(
                policy, trigger,
                lastCaptureAt(SheetHistory.OWNER_KIND, snapshot.stableId), now
            )
        ) {
            return CaptureResult.Disabled
        }
        val (manifest, blobs) = SheetHistory.toManifest(snapshot)
        return store(
            SheetHistory.OWNER_KIND, snapshot.stableId, manifest, blobs,
            label, now
        )
    }

    /**
     * Restore a sheet version: safety-capture the current sheet first,
     * then replace its fields, rows and saved views in one transaction.
     * The sheet keeps its id and stableId; row identities are reused
     * where still free. Null when the version is not a sheet version,
     * the sheet is gone, or a row blob is damaged (nothing applied).
     */
    suspend fun restoreSheet(
        versionId: Long,
        policy: HistoryCore.Policy,
        now: Long = System.currentTimeMillis()
    ): RestoreResult? {
        val version = history.version(versionId) ?: return null
        if (version.ownerKind != SheetHistory.OWNER_KIND) return null
        val manifest = HistoryCore.decodeManifest(version.manifestJson)
            ?: return null
        val sheet = db.sheetDao().byStableId(version.ownerStableId)
            ?: return null
        val blobMap = loadBlobs(manifest.blobHashes)
        val snapshot = SheetHistory.fromManifest(manifest) { hash ->
            blobMap[hash]?.let { bytes ->
                HistoryCore.blockFromCanonical("", bytes)
            }
        } ?: return null

        val safety = captureSheet(
            sheet.id, policy, HistoryCore.Trigger.RESTORE_SAFETY,
            label = SAFETY_LABEL, now = now
        )
        val safetyId = (safety as? CaptureResult.Saved)?.versionId

        val missing = mutableListOf<String>()
        if (filesDir != null) {
            val referenced = snapshot.rows.flatMap { row ->
                FileReferences.extract(row.cellsJson)
            } + listOfNotNull(snapshot.coverUri)
            referenced.forEach { path ->
                if ((path.startsWith("images/") ||
                        path.startsWith("attachments/")) &&
                    !File(filesDir, path).exists()
                ) {
                    missing += path
                }
            }
        }
        db.withTransaction {
            db.sheetDao().update(
                sheet.copy(
                    title = snapshot.title,
                    type = runCatching { SheetType.valueOf(snapshot.type) }
                        .getOrDefault(sheet.type),
                    coverUri = snapshot.coverUri,
                    columnsJson = snapshot.columnsJson,
                    bandsJson = snapshot.bandsJson,
                    restrictScores = snapshot.restrictScores,
                    tint = snapshot.tint,
                    groupId = snapshot.groupId,
                    themeJson = snapshot.themeJson,
                    note = snapshot.note,
                    specialRowsJson = snapshot.specialRowsJson,
                    sourceModelId = snapshot.sourceModelId,
                    rulesJson = snapshot.rulesJson,
                    updatedAt = now
                )
            )
            db.sheetRowDao().deleteForSheet(sheet.id)
            val restoredRows = snapshot.rows.map { row ->
                val stableId = row.stableId.takeIf {
                    it.isNotBlank() && db.sheetRowDao().byStableId(it) == null
                } ?: StableIds.newId()
                com.blife_os.bisto.data.entity.SheetRowEntity(
                    sheetId = sheet.id,
                    position = row.position,
                    cellsJson = row.cellsJson,
                    createdAt = row.createdAt,
                    updatedAt = row.updatedAt,
                    stableId = stableId
                )
            }
            if (restoredRows.isNotEmpty()) {
                db.sheetRowDao().insertAll(restoredRows)
            }
            db.sheetViewDao().deleteForSheet(sheet.id)
            val restoredViews = snapshot.views.map { view ->
                com.blife_os.bisto.data.entity.SheetViewEntity(
                    sheetId = sheet.id,
                    name = view.name,
                    kind = view.kind,
                    configJson = view.configJson,
                    position = view.position,
                    createdAt = view.createdAt,
                    updatedAt = view.updatedAt
                )
            }
            if (restoredViews.isNotEmpty()) {
                db.sheetViewDao().insertAll(restoredViews)
            }
        }
        return RestoreResult(safetyId, missing.distinct(), damagedBlocks = 0)
    }

    /** Row-level summary of a sheet version against the sheet now. */
    suspend fun compareSheetWithCurrent(
        versionId: Long
    ): SheetHistory.SheetCompare? {
        val version = history.version(versionId) ?: return null
        if (version.ownerKind != SheetHistory.OWNER_KIND) return null
        val manifest = HistoryCore.decodeManifest(version.manifestJson)
            ?: return null
        val sheet = db.sheetDao().byStableId(version.ownerStableId)
            ?: return null
        val blobMap = loadBlobs(manifest.blobHashes)
        val before = SheetHistory.fromManifest(manifest) { hash ->
            blobMap[hash]?.let { bytes ->
                HistoryCore.blockFromCanonical("", bytes)
            }
        } ?: return null
        val now = snapshotSheet(sheet.id) ?: return null
        return SheetHistory.compare(before, now)
    }

    suspend fun setPinned(versionId: Long, pinned: Boolean) = history.setPinned(versionId, pinned)

    suspend fun setLabel(versionId: Long, label: String) = history.setLabel(versionId, label)

    /** Delete one version (explicit user action; pinned needs confirm in UI). */
    suspend fun deleteVersion(versionId: Long) {
        db.withTransaction {
            history.deleteVersions(listOf(versionId))
            collectOrphanBlobsLocked()
        }
    }

    /**
     * Restore [versionId] into its document. The current state is captured
     * first (labelled safety version) unless it already equals the newest
     * version, so the restore can itself be undone by restoring that.
     * Document identity, stableId and relations are untouched.
     */
    suspend fun restore(
        versionId: Long,
        policy: HistoryCore.Policy,
        now: Long = System.currentTimeMillis()
    ): RestoreResult? {
        val version = history.version(versionId) ?: return null
        if (version.ownerKind == SheetHistory.OWNER_KIND) return null
        val manifest = HistoryCore.decodeManifest(version.manifestJson) ?: return null
        val documentId = documentIdOf(version.ownerKind, version.ownerStableId) ?: return null

        val safety = capture(
            version.ownerKind, documentId, policy,
            HistoryCore.Trigger.RESTORE_SAFETY, label = SAFETY_LABEL, now = now
        )
        val safetyId = (safety as? CaptureResult.Saved)?.versionId

        val blobMap = loadBlobs(manifest.blobHashes)
        var damaged = 0
        val missing = mutableListOf<String>()
        if (filesDir != null) {
            // Cover and page backgrounds are applied from the manifest too;
            // a missing one is reported like a missing block image.
            val metaPaths = listOfNotNull(manifest.coverUri) +
                manifest.pages.mapNotNull { it.backgroundImage }
            metaPaths.filter { FileReferences.isAppFile(it) }.forEach { path ->
                if (!File(filesDir, path).exists()) missing += path
            }
        }
        db.withTransaction {
            // Pages/blocks of the live document are replaced wholesale;
            // identities are reused where still free (they are, for this
            // document's own pages/blocks, once its rows are deleted).
            val oldPages = pages.forOwner(documentId, version.ownerKind)
            if (oldPages.isNotEmpty()) {
                blocks.deleteForPages(oldPages.map { it.id })
                pages.deleteFor(documentId, version.ownerKind)
            }
            val pageTexts = mutableListOf<String>()
            manifest.pages.forEachIndexed { index, pageSnapshot ->
                val pageStableId = pageSnapshot.stableId.takeIf {
                    it.isNotBlank() && pages.byStableId(it) == null
                } ?: StableIds.newId()
                val pageId = pages.insert(
                    NotePageEntity(
                        ownerId = documentId,
                        ownerKind = version.ownerKind,
                        position = index,
                        text = "",
                        paper = pageSnapshot.paper,
                        background = pageSnapshot.background,
                        ink = pageSnapshot.ink,
                        fontSp = pageSnapshot.fontSp,
                        font = pageSnapshot.font,
                        stableId = pageStableId,
                        title = pageSnapshot.title,
                        marginColor = pageSnapshot.marginColor,
                        backgroundImage = pageSnapshot.backgroundImage,
                        alignment = pageSnapshot.alignment,
                        lineSpacing = pageSnapshot.lineSpacing,
                        headingScale = pageSnapshot.headingScale,
                        accentColor = pageSnapshot.accentColor
                    )
                )
                val restoredBlocks = pageSnapshot.blocks.mapIndexed { blockIndex, (id, hash) ->
                    val snapshot = blobMap[hash]?.let { bytes ->
                        HistoryCore.blockFromCanonical(id, bytes)
                    }
                    if (snapshot == null) damaged++
                    val content = snapshot?.content ?: ""
                    collectMissingReferences(snapshot, missing)
                    NoteBlockEntity(
                        id = if (blocks.byId(id) == null) id else NoteBlockEntity.newId(),
                        pageId = pageId,
                        position = blockIndex,
                        kind = snapshot?.kind ?: "text",
                        content = content,
                        data = snapshot?.data ?: ""
                    )
                }
                if (restoredBlocks.isNotEmpty()) blocks.insertAll(restoredBlocks)
                val text = DocumentDerived.pageText(restoredBlocks.map { it.content })
                pages.setText(pageId, text)
                pageTexts += text
            }
            if (manifest.pages.isEmpty()) {
                // A version of an empty document restores to one empty page,
                // the same shape ensureDocument would create.
                val pageId = pages.insert(
                    NotePageEntity(
                        ownerId = documentId,
                        ownerKind = version.ownerKind,
                        position = 0,
                        text = ""
                    )
                )
                blocks.insert(
                    NoteBlockEntity(
                        id = NoteBlockEntity.newId(), pageId = pageId,
                        position = 0, kind = "text", content = ""
                    )
                )
                pageTexts += ""
            }
            applyMeta(version.ownerKind, documentId, manifest, DocumentDerived.body(pageTexts), now)
        }
        return RestoreResult(safetyId, missing.distinct(), damaged)
    }

    private fun collectMissingReferences(
        block: HistoryCore.BlockSnapshot?,
        missing: MutableList<String>
    ) {
        if (block == null || filesDir == null) return
        // Image/attachment blocks reference app files (images/…,
        // attachments/…); names may contain spaces or Arabic.
        val candidates = listOf(block.data, block.content)
            .flatMap { text -> FileReferences.extract(text) }
        candidates.forEach { path ->
            if (!File(filesDir, path).exists()) missing += path
        }
    }

    private suspend fun applyMeta(
        kind: String,
        documentId: Long,
        manifest: HistoryCore.Manifest,
        body: String,
        now: Long
    ) {
        if (kind == NotePageEntity.OWNER_IDEA) {
            val idea = db.ideaDao().byId(documentId) ?: return
            db.ideaDao().update(
                idea.copy(
                    title = manifest.title,
                    notes = body,
                    tags = manifest.tags,
                    ink = manifest.ink,
                    fontSp = manifest.fontSp,
                    coverUri = manifest.coverUri,
                    icon = manifest.icon,
                    status = manifest.extra["status"]
                        ?.let { runCatching { com.blife_os.bisto.core.model.IdeaStatus.valueOf(it) }.getOrNull() }
                        ?: idea.status,
                    priority = manifest.extra["priority"]
                        ?.let { runCatching { com.blife_os.bisto.core.model.Priority.valueOf(it) }.getOrNull() }
                        ?: idea.priority,
                    kind = manifest.extra["kind"]
                        ?.let { runCatching { com.blife_os.bisto.core.model.IdeaKind.valueOf(it) }.getOrNull() }
                        ?: idea.kind,
                    updatedAt = now
                )
            )
        } else {
            val note = db.noteDao().byId(documentId) ?: return
            db.noteDao().update(
                note.copy(
                    title = manifest.title,
                    bodyMarkdown = body,
                    tags = manifest.tags,
                    ink = manifest.ink,
                    fontSp = manifest.fontSp,
                    coverUri = manifest.coverUri,
                    icon = manifest.icon,
                    pinned = manifest.extra["pinned"]?.toBooleanStrictOrNull() ?: note.pinned,
                    updatedAt = now
                )
            )
        }
    }

    private suspend fun documentIdOf(kind: String, stableId: String): Long? =
        if (kind == NotePageEntity.OWNER_IDEA) {
            db.ideaDao().byStableId(stableId)?.id
        } else {
            db.noteDao().byStableId(stableId)?.id
        }

    /** Compare a stored version against the document's current state. */
    suspend fun compareWithCurrent(versionId: Long): HistoryCore.Comparison? {
        val version = history.version(versionId) ?: return null
        if (version.ownerKind == SheetHistory.OWNER_KIND) return null
        val before = HistoryCore.decodeManifest(version.manifestJson) ?: return null
        val documentId = documentIdOf(version.ownerKind, version.ownerStableId) ?: return null
        val current = snapshotOf(version.ownerKind, documentId) ?: return null
        val blobMap = loadBlobs(before.blobHashes + current.second.blobHashes)
        val liveText = current.third.associate { it.hash to it.content }
        return HistoryCore.compare(before, current.second) { hash ->
            liveText[hash] ?: blobMap[hash]?.let { bytes ->
                HistoryCore.blockFromCanonical("", bytes)?.content
            }
        }
    }

    private suspend fun loadBlobs(hashes: Set<String>): Map<String, ByteArray> {
        if (hashes.isEmpty()) return emptyMap()
        return hashes.chunked(500).flatMap { chunk -> history.blobs(chunk) }
            .mapNotNull { blob ->
                // Verify content addressing on read: a blob whose bytes do
                // not hash to its key is damaged, never silently trusted.
                HistoryCore.decompress(blob.content)
                    ?.takeIf { HistoryCore.sha256Hex(it) == blob.hash }
                    ?.let { blob.hash to it }
            }.toMap()
    }

    /**
     * The subset of [candidates] still referenced by any surviving history
     * version, so file deletion never takes a file a restore would need.
     *
     * Manifests are searched as text first (cover and page-background paths
     * live there in clear text); block/row content lives in compressed
     * blobs, so unresolved candidates are then searched in the decompressed
     * canonical text of every blob a surviving manifest references.
     * Substring matching throughout: stored names may contain spaces or
     * Arabic, which regex extraction would truncate.
     *
     * Fails closed: an undecodable manifest, or a referenced blob that is
     * missing or fails decompress/hash verification, means the reference
     * set is not fully known, so every candidate is reported referenced
     * (a leaked file, never a lost one). Orphan blobs no manifest
     * references do not protect anything; cleanup reclaims them.
     */
    suspend fun referencedAmong(candidates: Set<String>): Set<String> {
        if (candidates.isEmpty()) return emptySet()
        val versions = history.allVersions()
        if (versions.isEmpty()) return emptySet()
        val found = FileReferences.referencedAmong(
            candidates, versions.map { it.manifestJson }
        ).toMutableSet()
        var remaining = candidates - found
        if (remaining.isEmpty()) return found
        val blobHashes = mutableSetOf<String>()
        for (version in versions) {
            val manifest = HistoryCore.decodeManifest(version.manifestJson)
                ?: return candidates
            blobHashes += manifest.blobHashes
        }
        for (chunk in blobHashes.chunked(500)) {
            if (remaining.isEmpty()) break
            val blobs = history.blobs(chunk)
            if (blobs.size != chunk.size) return candidates
            for (blob in blobs) {
                if (remaining.isEmpty()) break
                val bytes = HistoryCore.decompress(blob.content)
                    ?.takeIf { HistoryCore.sha256Hex(it) == blob.hash }
                    ?: return candidates
                val hit = FileReferences.referencedAmong(
                    remaining, listOf(String(bytes, Charsets.UTF_8))
                )
                found += hit
                remaining -= hit
            }
        }
        return found
    }

    suspend fun usage(): Usage {
        val blobBytes = history.totalBlobBytes()
        val manifestBytes = history.totalManifestBytes()
        val versions = history.allVersions()
        val pinnedHashes = versions.filter { it.pinned }
            .flatMap { version ->
                HistoryCore.decodeManifest(version.manifestJson)?.blobHashes ?: emptySet()
            }.toSet()
        val blobSizes = history.blobSizes().associate { it.hash to it.size }
        val pinnedBytes = pinnedHashes.sumOf { blobSizes[it] ?: 0L } +
            versions.filter { it.pinned }
                .sumOf { it.manifestJson.toByteArray(Charsets.UTF_8).size.toLong() }
        return Usage(
            totalBytes = blobBytes + manifestBytes,
            blobBytes = blobBytes,
            manifestBytes = manifestBytes,
            versionCount = versions.size,
            blobCount = history.blobCount(),
            pinnedBytes = pinnedBytes
        )
    }

    /** What cleanup would remove, without removing it (UI explains first). */
    suspend fun cleanupPreview(
        policy: HistoryCore.Policy,
        now: Long = System.currentTimeMillis()
    ): HistoryCore.CleanupPlan {
        val versions = history.allVersions()
        val metas = versions.map { version ->
            HistoryCore.VersionMeta(
                id = version.id,
                ownerKind = version.ownerKind,
                ownerStableId = version.ownerStableId,
                createdAt = version.createdAt,
                pinned = version.pinned,
                sizeBytes = version.sizeBytes,
                blobHashes = HistoryCore.decodeManifest(version.manifestJson)
                    ?.blobHashes ?: emptySet()
            )
        }
        return HistoryCore.planCleanup(
            versions = metas,
            blobSizes = history.blobSizes().associate { it.hash to it.size },
            manifestSizes = versions.associate {
                it.id to it.manifestJson.toByteArray(Charsets.UTF_8).size.toLong()
            },
            policy = policy,
            now = now
        )
    }

    /**
     * Run retention cleanup: manifests first, then orphaned blobs, one
     * transaction. Returns the plan that was applied.
     */
    suspend fun cleanup(
        policy: HistoryCore.Policy,
        now: Long = System.currentTimeMillis()
    ): HistoryCore.CleanupPlan {
        val plan = cleanupPreview(policy, now)
        if (plan.deleteVersionIds.isEmpty() && plan.deleteBlobHashes.isEmpty()) return plan
        db.withTransaction {
            plan.deleteVersionIds.chunked(500).forEach { history.deleteVersions(it) }
            plan.deleteBlobHashes.chunked(500).forEach { history.deleteBlobs(it) }
        }
        return plan
    }

    /**
     * Document deleted: its history goes with it (PLAN owner default; the
     * delete UI warns with the version count first). Call inside the
     * caller's transaction where possible; blob GC included.
     */
    suspend fun deleteForDocument(kind: String, stableId: String) {
        history.deleteForDocument(kind, stableId)
        collectOrphanBlobsLocked()
    }

    /** Move conversion: versions follow the document, nothing is lost. */
    suspend fun transfer(fromKind: String, fromStableId: String, toKind: String, toStableId: String) {
        if (fromStableId.isBlank() || toStableId.isBlank()) return
        history.rekey(fromKind, fromStableId, toKind, toStableId)
    }

    /** Delete blobs no surviving manifest references. Caller holds a txn. */
    private suspend fun collectOrphanBlobsLocked() {
        val referenced = history.allVersions()
            .flatMap { version ->
                HistoryCore.decodeManifest(version.manifestJson)?.blobHashes ?: emptySet()
            }.toSet()
        val orphaned = history.allBlobHashes().filter { it !in referenced }
        orphaned.chunked(500).forEach { history.deleteBlobs(it) }
    }

    /**
     * Remove versions whose manifest does not decode, then orphaned blobs.
     * Used after a generic backup restore. Returns versions removed.
     * Live documents are never touched.
     */
    suspend fun pruneDamaged(): Int = db.withTransaction {
        val damaged = history.allVersions()
            .filter { HistoryCore.decodeManifest(it.manifestJson) == null }
            .map { it.id }
        if (damaged.isNotEmpty()) {
            damaged.chunked(500).forEach { history.deleteVersions(it) }
        }
        collectOrphanBlobsLocked()
        damaged.size
    }

    companion object {
        const val SAFETY_LABEL = "Before restore"
    }
}
