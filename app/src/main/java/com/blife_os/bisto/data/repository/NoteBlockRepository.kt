package com.blife_os.bisto.data.repository

import androidx.room.withTransaction
import com.blife_os.bisto.core.BlockIdentity
import com.blife_os.bisto.core.BlockSafety
import com.blife_os.bisto.core.BlockSplit
import com.blife_os.bisto.core.DeleteCascade
import com.blife_os.bisto.core.DocumentDerived
import com.blife_os.bisto.core.NotePages
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.entity.NoteBlockEntity
import com.blife_os.bisto.data.entity.NotePageEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Pages as lists of blocks — the one source of truth for document text.
 *
 * Blocks are truth. `note_pages.text` and the document body (`notes.bodyMarkdown` /
 * `ideas.notes`) are derived copies that search, lists, backup and export read. Every
 * mutation here runs in ONE Room transaction that changes the blocks and regenerates both
 * derived copies with column-scoped updates, so the three copies can never diverge and a
 * title/tag edit can never revert a body (or the other way round).
 */
class NoteBlockRepository(
    private val db: BlifeDatabase,
    /**
     * App-file paths settings still point at (default covers, backgrounds);
     * deletion must never take one. Required: see [FileDeletionGuard].
     */
    protectedPaths: () -> Set<String>
) {

    private val blocks = db.noteBlockDao()
    private val pages = db.notePageDao()
    private val fileGuard = FileDeletionGuard(db, protectedPaths)

    /**
     * Pages whose stored text was kept because their blocks came back empty on a passive
     * sync. The editor surfaces this instead of quietly losing a note.
     */
    private val _heldBack = MutableStateFlow<Set<Long>>(emptySet())
    val heldBack: StateFlow<Set<Long>> = _heldBack

    fun observe(pageId: Long): Flow<List<NoteBlockEntity>> = blocks.observeFor(pageId)

    suspend fun forPage(pageId: Long): List<NoteBlockEntity> = blocks.forPage(pageId)

    suspend fun pagesFor(ownerKind: String, ownerId: Long): List<NotePageEntity> =
        pages.forOwner(ownerId, ownerKind)

    /** The page's text, exactly as joining its blocks gives it. */
    suspend fun textOf(pageId: Long): String =
        DocumentDerived.pageText(blocks.forPage(pageId).map { it.content })

    /**
     * Makes sure a document has pages and every page has blocks. A document written before
     * pages existed is split on its old page marker; a page written before blocks existed
     * is cut into blocks; an empty page gets one empty block so the editor is always in
     * block mode (there is no second whole-page editor any more).
     */
    suspend fun ensureDocument(ownerKind: String, ownerId: Long, legacyBody: String): List<NotePageEntity> =
        db.withTransaction {
            var existing = pages.forOwner(ownerId, ownerKind)
            if (existing.isEmpty()) {
                NotePages.split(legacyBody).forEachIndexed { index, text ->
                    pages.insert(
                        NotePageEntity(ownerId = ownerId, ownerKind = ownerKind, position = index, text = text)
                    )
                }
                existing = pages.forOwner(ownerId, ownerKind)
            }
            existing.forEach { page -> ensureBlocksLocked(page.id, page.text) }
            syncBodyLocked(ownerKind, ownerId)
            pages.forOwner(ownerId, ownerKind)
        }

    /** Gives a page blocks if it has none yet, including one empty block for an empty page. */
    suspend fun ensureBlocks(pageId: Long, text: String): List<NoteBlockEntity> =
        db.withTransaction { ensureBlocksLocked(pageId, text) }

    private suspend fun ensureBlocksLocked(
        pageId: Long,
        text: String,
        tableColors: List<com.blife_os.bisto.core.Tables.TableColors> = emptyList(),
        tableMerges: List<List<com.blife_os.bisto.core.CellSpan>> = emptyList()
    ): List<NoteBlockEntity> {
        val existing = blocks.forPage(pageId)
        if (existing.isNotEmpty()) return existing
        val seeds = BlockSplit.split(text)
        val made = if (seeds.isEmpty()) {
            listOf(
                NoteBlockEntity(
                    id = NoteBlockEntity.newId(), pageId = pageId, position = 0,
                    kind = BlockSplit.Kind.TEXT.name, content = ""
                )
            )
        } else {
            // Imported table colours and merged-cell spans land in
            // the table block's data, aligned by table order on the
            // page (MarkdownFile's tableColors/tableMerges); every
            // other block starts with no data, exactly as before.
            var tableIndex = 0
            seeds.mapIndexed { index, seed ->
                val tablesHere =
                    com.blife_os.bisto.core.Tables.tables(seed.content).size
                val colors = if (seed.kind == BlockSplit.Kind.TABLE) {
                    tableColors.getOrNull(tableIndex)
                } else {
                    null
                }
                val merges = if (seed.kind == BlockSplit.Kind.TABLE) {
                    tableMerges.getOrNull(tableIndex).orEmpty()
                } else {
                    emptyList()
                }
                tableIndex += tablesHere
                NoteBlockEntity(
                    id = NoteBlockEntity.newId(), pageId = pageId, position = index,
                    kind = seed.kind.name, content = seed.content,
                    data = com.blife_os.bisto.core.TableMerge.encode(
                        if (colors != null && colors.any) {
                            com.blife_os.bisto.core.Tables
                                .encodeColors("", colors)
                        } else {
                            ""
                        },
                        merges
                    )
                )
            }
        }
        blocks.insertAll(made)
        return made
    }

    /** Writes one block's text (and its kind, which follows the content) and regenerates derived copies. */
    suspend fun setContent(pageId: Long, blockId: String, content: String) {
        db.withTransaction {
            blocks.setContentAndKind(blockId, content, BlockSplit.kindOf(content).name)
            syncDerivedLocked(pageId, allowEmpty = true)
        }
    }

    /** Writes several blocks at once — one flush of the autosave queue is one transaction. */
    suspend fun setContents(writes: List<Triple<Long, String, String>>) {
        if (writes.isEmpty()) return
        db.withTransaction {
            writes.forEach { (_, blockId, content) ->
                blocks.setContentAndKind(blockId, content, BlockSplit.kindOf(content).name)
            }
            writes.map { it.first }.distinct().forEach { pageId ->
                syncDerivedLocked(pageId, allowEmpty = true)
            }
        }
    }

    /** A block's own data changed: a picture's width, a toggle's state. */
    suspend fun setData(pageId: Long, blockId: String, data: String) {
        db.withTransaction {
            blocks.setData(blockId, data)
            syncDerivedLocked(pageId, allowEmpty = true)
        }
    }

    /** A brand new block between two others, in flow order. */
    suspend fun insert(pageId: Long, index: Int, content: String): NoteBlockEntity =
        db.withTransaction {
            val existing = blocks.forPage(pageId)
            val at = index.coerceIn(0, existing.size)
            existing.drop(at).forEachIndexed { offset, block ->
                blocks.setPosition(block.id, at + offset + 1)
            }
            val made = NoteBlockEntity(
                id = NoteBlockEntity.newId(), pageId = pageId, position = at,
                kind = BlockSplit.kindOf(content).name, content = content
            )
            blocks.insert(made)
            syncDerivedLocked(pageId, allowEmpty = true)
            made
        }

    /**
     * Removes a block. Returns image files that are now unreferenced anywhere and may be
     * deleted by the caller (the repository has no Context, so it never touches files).
     */
    suspend fun remove(pageId: Long, blockId: String): Set<String> {
        val candidates = db.withTransaction {
            val block = blocks.byId(blockId) ?: return@withTransaction emptySet()
            blocks.delete(block)
            if (blocks.forPage(pageId).isEmpty()) {
                // A page always keeps one block to write on.
                blocks.insert(
                    NoteBlockEntity(
                        id = NoteBlockEntity.newId(), pageId = pageId, position = 0,
                        kind = BlockSplit.Kind.TEXT.name, content = ""
                    )
                )
            } else {
                renumberLocked(pageId)
            }
            syncDerivedLocked(pageId, allowEmpty = true)
            DeleteCascade.imageTargetsToDelete(
                deletedTexts = listOf(block.content),
                remainingTexts = pages.textsExceptPage(-1L)
            )
        }
        // History versions and settings may still reference a candidate
        // (a restore must show it; the default cover is shared by path).
        return fileGuard.unreferenced(candidates)
    }

    suspend fun move(pageId: Long, from: Int, to: Int) {
        db.withTransaction {
            val existing = blocks.forPage(pageId).toMutableList()
            if (from !in existing.indices || to !in existing.indices || from == to) return@withTransaction
            val moved = existing.removeAt(from)
            existing.add(to, moved)
            existing.forEachIndexed { index, block -> blocks.setPosition(block.id, index) }
            syncDerivedLocked(pageId, allowEmpty = true)
        }
    }

    /**
     * Replaces a page's blocks with a fresh cut of [text] — undo/redo and whole-page
     * transforms. Block UUIDs and `data` are preserved by [BlockIdentity] matching, so an
     * image keeps its size and a reference to a block still means that block afterwards.
     */
    suspend fun rewrite(pageId: Long, text: String): List<NoteBlockEntity> = db.withTransaction {
        val existing = blocks.forPage(pageId)
        val planned = BlockIdentity.plan(
            existing = existing.map {
                BlockIdentity.Existing(it.id, it.kind, it.content, it.data)
            },
            newText = text,
            newId = { NoteBlockEntity.newId() }
        )
        val keptIds = planned.map { it.id }.toSet()
        existing.filter { it.id !in keptIds }.forEach { blocks.deleteById(it.id) }
        val made = planned.mapIndexed { index, plan ->
            NoteBlockEntity(
                id = plan.id, pageId = pageId, position = index,
                kind = plan.kind, content = plan.content, data = plan.data
            )
        }
        if (made.isEmpty()) {
            val empty = NoteBlockEntity(
                id = NoteBlockEntity.newId(), pageId = pageId, position = 0,
                kind = BlockSplit.Kind.TEXT.name, content = ""
            )
            blocks.insert(empty)
            syncDerivedLocked(pageId, allowEmpty = true)
            listOf(empty)
        } else {
            blocks.insertAll(made)
            syncDerivedLocked(pageId, allowEmpty = true)
            made
        }
    }

    /**
     * Passive derived-copy sync (no user edit behind it). Refuses to replace real stored
     * text with nothing and records the page in [heldBack] so the refusal is visible.
     */
    suspend fun syncText(pageId: Long) {
        db.withTransaction { syncDerivedLocked(pageId, allowEmpty = false) }
    }

    private suspend fun syncDerivedLocked(pageId: Long, allowEmpty: Boolean) {
        val page = pages.byId(pageId) ?: return
        val text = DocumentDerived.pageText(blocks.forPage(pageId).map { it.content })
        if (!allowEmpty && !BlockSafety.mayReplaceText(page.text, text)) {
            _heldBack.value = _heldBack.value + pageId
            return
        }
        if (page.text != text) pages.setText(pageId, text)
        if (pageId in _heldBack.value) _heldBack.value = _heldBack.value - pageId
        syncBodyLocked(page.ownerKind, page.ownerId)
    }

    /** Regenerates the document body from its pages, column-scoped. Caller holds a transaction. */
    private suspend fun syncBodyLocked(ownerKind: String, ownerId: Long) {
        val joined = DocumentDerived.body(pages.forOwner(ownerId, ownerKind).map { it.text })
        val now = System.currentTimeMillis()
        when (ownerKind) {
            NotePageEntity.OWNER_IDEA -> {
                val idea = db.ideaDao().byId(ownerId) ?: return
                if (idea.notes != joined) db.ideaDao().setBody(ownerId, joined, now)
            }
            else -> {
                val note = db.noteDao().byId(ownerId) ?: return
                if (note.bodyMarkdown != joined) db.noteDao().setBody(ownerId, joined, now)
            }
        }
    }

    /** Public body regeneration for page-level operations done outside a block mutation. */
    suspend fun syncBody(ownerKind: String, ownerId: Long) {
        db.withTransaction { syncBodyLocked(ownerKind, ownerId) }
    }

    // ---------- page operations (all transactional, all regenerate the body) ----------

    /**
     * A new page after [afterIndex]. [templateText]/[templatePaper] are the
     * default page template's starting words and paper (spec §2.1K); the
     * paper is stored as this page's own override so the template is what
     * the page actually shows, and existing pages are never touched.
     */
    suspend fun addPage(
        ownerKind: String,
        ownerId: Long,
        afterIndex: Int,
        templateText: String = "",
        templatePaper: String? = null
    ): Int =
        db.withTransaction {
            val existing = pages.forOwner(ownerId, ownerKind)
            val at = (afterIndex + 1).coerceIn(0, existing.size)
            val id = pages.insert(
                NotePageEntity(
                    ownerId = ownerId, ownerKind = ownerKind, position = at,
                    text = templateText, paper = templatePaper
                )
            )
            ensureBlocksLocked(id, templateText)
            renumberPagesLocked(ownerKind, ownerId, insertAt = at, insertedId = id)
            syncBodyLocked(ownerKind, ownerId)
            at
        }

    /**
     * Copies a page including its blocks (new block UUIDs, data preserved), its appearance
     * overrides and its text. The copy is a new page, not a view of the old one: fresh row
     * id, fresh stableId (relations keep pointing at the original), copied blocks that share
     * no mutable state, and [copyTitle] ("Original (Copy)", built by the caller in the
     * screen's language) as its own title.
     */
    suspend fun duplicatePage(
        ownerKind: String,
        ownerId: Long,
        index: Int,
        copyTitle: String
    ): Int =
        db.withTransaction {
            val existing = pages.forOwner(ownerId, ownerKind)
            val source = existing.getOrNull(index) ?: return@withTransaction index
            ensureBlocksLocked(source.id, source.text)
            val at = index + 1
            val id = pages.insert(
                source.copy(
                    id = 0, position = at, title = copyTitle,
                    stableId = com.blife_os.bisto.core.StableIds.newId()
                )
            )
            val copies = blocks.forPage(source.id).map { block ->
                block.copy(id = NoteBlockEntity.newId(), pageId = id)
            }
            if (copies.isNotEmpty()) blocks.insertAll(copies)
            renumberPagesLocked(ownerKind, ownerId, insertAt = at, insertedId = id)
            syncBodyLocked(ownerKind, ownerId)
            at
        }

    /**
     * Deletes a page and its blocks, with the same cleanup as every other page-removing
     * path: its relation rows die with it, now-unreferenced image files are returned for
     * the caller, and document version history is left alone (it is the document's, and a
     * restore can still bring the page back). Deleting the only page replaces it with a
     * fresh empty untitled page in the same transaction, so the document always has a
     * valid page to show and write on. Returns now-unreferenced image files.
     */
    suspend fun deletePage(ownerKind: String, ownerId: Long, index: Int): Set<String> {
        val candidates = db.withTransaction {
            val existing = pages.forOwner(ownerId, ownerKind)
            val page = existing.getOrNull(index) ?: return@withTransaction emptySet()
            deletePagesLocked(ownerKind, ownerId, existing, listOf(page))
        }
        return fileGuard.unreferenced(candidates)
    }

    /**
     * Deletes exactly the pages named by [pageIds] — never an unselected page,
     * however the list changed since they were chosen — in one transaction with
     * the same cleanup as [deletePage]: blocks and relation rows die with each
     * page, now-unreferenced image files are returned, version history (the
     * document's) is left alone, and deleting every page leaves one fresh empty
     * page so the document always has a valid page to show.
     */
    suspend fun deletePages(
        ownerKind: String,
        ownerId: Long,
        pageIds: Collection<Long>
    ): Set<String> {
        val candidates = db.withTransaction {
            val existing = pages.forOwner(ownerId, ownerKind)
            val targets = existing.filter { it.id in pageIds }
            if (targets.isEmpty()) return@withTransaction emptySet()
            deletePagesLocked(ownerKind, ownerId, existing, targets)
        }
        return fileGuard.unreferenced(candidates)
    }

    /** Caller holds the transaction. [targets] must be pages of this document. */
    private suspend fun deletePagesLocked(
        ownerKind: String,
        ownerId: Long,
        existing: List<NotePageEntity>,
        targets: List<NotePageEntity>
    ): Set<String> {
        val deletedTexts = targets.flatMap { page ->
            listOf(page.text) + blocks.forPage(page.id).map { it.content }
        }
        targets.forEach { page ->
            blocks.deleteForPage(page.id)
            pages.delete(page)
            db.relationDao().deleteForEntity("note_page", page.stableId)
        }
        if (targets.size >= existing.size) {
            val freshId = pages.insert(
                NotePageEntity(ownerId = ownerId, ownerKind = ownerKind, position = 0, text = "")
            )
            ensureBlocksLocked(freshId, "")
        }
        renumberPagesLocked(ownerKind, ownerId)
        syncBodyLocked(ownerKind, ownerId)
        return DeleteCascade.imageTargetsToDelete(
            deletedTexts = deletedTexts,
            remainingTexts = pages.textsExceptPage(-1L)
        )
    }

    suspend fun movePage(ownerKind: String, ownerId: Long, from: Int, to: Int) {
        db.withTransaction {
            val existing = pages.forOwner(ownerId, ownerKind)
            val reordered = com.blife_os.bisto.core.PageOrder.moved(existing, from, to)
            if (reordered == existing) return@withTransaction
            reordered.forEachIndexed { index, page ->
                if (page.position != index) pages.setPosition(page.id, index)
            }
            syncBodyLocked(ownerKind, ownerId)
        }
    }

    /**
     * Appends imported pages (with blocks) after the last page; existing
     * pages untouched. [tableColors] and [tableMerges] align with
     * [texts] page by page.
     */
    suspend fun importPages(
        ownerKind: String,
        ownerId: Long,
        texts: List<String>,
        tableColors: List<List<com.blife_os.bisto.core.Tables.TableColors>> =
            emptyList(),
        tableMerges: List<List<List<com.blife_os.bisto.core.CellSpan>>> =
            emptyList()
    ): Int =
        db.withTransaction {
            if (texts.isEmpty()) return@withTransaction -1
            val existing = pages.forOwner(ownerId, ownerKind)
            var position = existing.size
            texts.forEachIndexed { pageIndex, text ->
                val id = pages.insert(
                    NotePageEntity(ownerId = ownerId, ownerKind = ownerKind, position = position++, text = text)
                )
                ensureBlocksLocked(
                    id, text,
                    tableColors.getOrElse(pageIndex) { emptyList() },
                    tableMerges.getOrElse(pageIndex) { emptyList() }
                )
            }
            syncBodyLocked(ownerKind, ownerId)
            existing.size
        }

    /**
     * Project-note editing routed through pages: the whole body is re-cut into pages/blocks
     * with identity preservation per page, instead of writing only the derived body column
     * (which the editor would ignore and the next sync would overwrite).
     */
    suspend fun replaceBody(ownerKind: String, ownerId: Long, body: String) {
        db.withTransaction {
            val texts = NotePages.split(body)
            var existing = pages.forOwner(ownerId, ownerKind)
            if (existing.isEmpty()) {
                ensureDocumentLocked(ownerKind, ownerId, body)
                return@withTransaction
            }
            texts.forEachIndexed { index, text ->
                val page = existing.getOrNull(index)
                if (page == null) {
                    val id = pages.insert(
                        NotePageEntity(ownerId = ownerId, ownerKind = ownerKind, position = index, text = text)
                    )
                    ensureBlocksLocked(id, text)
                } else if (page.text != text) {
                    ensureBlocksLocked(page.id, page.text)
                    rewriteLocked(page.id, text)
                }
            }
            if (existing.size > texts.size) {
                existing.drop(texts.size).forEach { page ->
                    // Same cleanup as deletePage: a truncated page must not
                    // leave relation rows pointing at a page that is gone.
                    db.relationDao().deleteForEntity("note_page", page.stableId)
                    blocks.deleteForPage(page.id)
                    pages.delete(page)
                }
            }
            renumberPagesLocked(ownerKind, ownerId)
            syncBodyLocked(ownerKind, ownerId)
            existing = pages.forOwner(ownerId, ownerKind)
        }
    }

    private suspend fun ensureDocumentLocked(ownerKind: String, ownerId: Long, legacyBody: String) {
        NotePages.split(legacyBody).forEachIndexed { index, text ->
            val id = pages.insert(
                NotePageEntity(ownerId = ownerId, ownerKind = ownerKind, position = index, text = text)
            )
            ensureBlocksLocked(id, text)
        }
        syncBodyLocked(ownerKind, ownerId)
    }

    private suspend fun rewriteLocked(pageId: Long, text: String) {
        val existing = blocks.forPage(pageId)
        val planned = BlockIdentity.plan(
            existing = existing.map { BlockIdentity.Existing(it.id, it.kind, it.content, it.data) },
            newText = text,
            newId = { NoteBlockEntity.newId() }
        )
        val keptIds = planned.map { it.id }.toSet()
        existing.filter { it.id !in keptIds }.forEach { blocks.deleteById(it.id) }
        if (planned.isEmpty()) {
            blocks.insert(
                NoteBlockEntity(
                    id = NoteBlockEntity.newId(), pageId = pageId, position = 0,
                    kind = BlockSplit.Kind.TEXT.name, content = ""
                )
            )
        } else {
            blocks.insertAll(
                planned.mapIndexed { index, plan ->
                    NoteBlockEntity(plan.id, pageId, index, plan.kind, plan.content, plan.data)
                }
            )
        }
        syncDerivedLocked(pageId, allowEmpty = true)
    }

    /**
     * Deletes a whole document: blocks, pages, then the document row, in one transaction.
     * Returns image files no remaining page references, for the caller to delete.
     */
    suspend fun deleteDocument(ownerKind: String, ownerId: Long): Set<String> {
        val candidates = db.withTransaction {
            val owned = pages.forOwner(ownerId, ownerKind)
            val pageIds = owned.map { it.id }
            val deletedTexts = owned.map { it.text } +
                if (pageIds.isEmpty()) emptyList() else blocks.forPages(pageIds).map { it.content }
            // The cover dies with the document row; its file only goes too when it is one of
            // ours (inside images/, never a content URI) and nothing else still points at it.
            val coverUri = when (ownerKind) {
                NotePageEntity.OWNER_IDEA -> db.ideaDao().byId(ownerId)?.coverUri
                else -> db.noteDao().byId(ownerId)?.coverUri
            }
            if (pageIds.isNotEmpty()) blocks.deleteForPages(pageIds)
            pages.deleteFor(ownerId, ownerKind)
            // Relations die with the document and its pages, same transaction;
            // snapshot cells elsewhere keep their copied labels untouched.
            owned.forEach { db.relationDao().deleteForEntity("note_page", it.stableId) }
            val docStableId = when (ownerKind) {
                NotePageEntity.OWNER_IDEA -> db.ideaDao().byId(ownerId)?.stableId
                else -> db.noteDao().byId(ownerId)?.stableId
            }
            if (!docStableId.isNullOrBlank()) {
                db.relationDao().deleteForEntity(
                    if (ownerKind == NotePageEntity.OWNER_IDEA) "idea" else "note",
                    docStableId
                )
                // Version history dies with its document (Phase 8 owner
                // default; delete dialogs warn with the version count).
                com.blife_os.bisto.data.history.HistoryRepository(db)
                    .deleteForDocument(ownerKind, docStableId)
            }
            when (ownerKind) {
                NotePageEntity.OWNER_IDEA -> db.ideaDao().deleteById(ownerId)
                else -> db.noteDao().deleteById(ownerId)
            }
            val remainingTexts = pages.textsExceptOwner(ownerId, ownerKind)
            val orphaned = DeleteCascade.imageTargetsToDelete(
                deletedTexts = deletedTexts,
                remainingTexts = remainingTexts
            ).toMutableSet()
            if (coverUri != null && coverUri.startsWith("images/") && ".." !in coverUri &&
                remainingTexts.none { coverUri in it } &&
                coverUri !in db.noteDao().allCoverUris() &&
                coverUri !in db.ideaDao().allCoverUris()
            ) {
                orphaned += coverUri
            }
            orphaned
        }
        // The document's own history died with it above; another document's
        // history, the default-cover setting, and live covers/backgrounds
        // elsewhere may still reference a candidate.
        return fileGuard.unreferenced(candidates)
    }

    /**
     * Copies a whole document's pages and blocks onto another document row (idea -> note
     * conversion), in one transaction. Page appearance overrides and block data travel;
     * blocks get fresh UUIDs because the copy is a new document, while image references
     * keep pointing at the same app files (delete cascade reference-counts by text, so
     * removing either document later cannot delete a file the other still shows).
     * The target must have no pages yet; the source is never touched.
     */
    suspend fun copyDocument(
        fromOwnerKind: String,
        fromOwnerId: Long,
        toOwnerKind: String,
        toOwnerId: Long,
        legacyBody: String
    ): Unit = db.withTransaction {
        ensureDocumentLocked(fromOwnerKind, fromOwnerId, legacyBody)
        val sourcePages = pages.forOwner(fromOwnerId, fromOwnerKind)
        check(pages.forOwner(toOwnerId, toOwnerKind).isEmpty()) {
            "copy target already has pages"
        }
        sourcePages.forEach { page ->
            val newPageId = pages.insert(
                page.copy(
                    id = 0L, ownerId = toOwnerId, ownerKind = toOwnerKind,
                    stableId = com.blife_os.bisto.core.StableIds.newId()
                )
            )
            val copied = blocks.forPage(page.id).map { block ->
                block.copy(id = NoteBlockEntity.newId(), pageId = newPageId)
            }
            if (copied.isNotEmpty()) blocks.insertAll(copied)
        }
        if (sourcePages.isEmpty()) {
            val pageId = pages.insert(
                NotePageEntity(ownerId = toOwnerId, ownerKind = toOwnerKind, position = 0, text = "")
            )
            ensureBlocksLocked(pageId, "")
        }
        syncBodyLocked(toOwnerKind, toOwnerId)
    }

    private suspend fun renumberLocked(pageId: Long) {
        blocks.forPage(pageId).forEachIndexed { index, block ->
            if (block.position != index) blocks.setPosition(block.id, index)
        }
    }

    private suspend fun renumberPagesLocked(
        ownerKind: String,
        ownerId: Long,
        insertAt: Int = -1,
        insertedId: Long = -1L
    ) {
        val all = pages.forOwner(ownerId, ownerKind).toMutableList()
        if (insertAt >= 0) {
            val inserted = all.firstOrNull { it.id == insertedId }
            if (inserted != null) {
                all.remove(inserted)
                all.add(insertAt.coerceIn(0, all.size), inserted)
            }
        }
        all.forEachIndexed { index, page ->
            if (page.position != index) pages.setPosition(page.id, index)
        }
    }
}
