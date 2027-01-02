package com.blife_os.bisto.ui.notes

import android.app.Application
import androidx.compose.ui.text.TextRange
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.core.AutosaveQueue
import com.blife_os.bisto.core.EditorAction
import com.blife_os.bisto.core.PageDefaults
import com.blife_os.bisto.core.PageField
import com.blife_os.bisto.core.PageOverrides
import com.blife_os.bisto.data.entity.DocumentGroupEntity
import com.blife_os.bisto.data.entity.NoteBlockEntity
import com.blife_os.bisto.data.entity.NotePageEntity
import com.blife_os.bisto.data.prefs.Preferences
import com.blife_os.bisto.data.repository.DocumentGroupRepository
import com.blife_os.bisto.data.repository.NoteBlockRepository
import com.blife_os.bisto.ui.components.TextHistory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** What the editor shows about the last write: never silent, failure carries a retry. */
enum class SaveState { SAVED, SAVING, FAILED }

/** Where the caret was on a page, so returning to it lands where the writer left. */
data class CaretState(val blockId: String, val selection: TextRange)

/**
 * The shared document engine's ViewModel: Notes and Ideas are the same pages/blocks editor
 * parameterised by [ownerKind], differing only in document-row metadata and preferences.
 * One implementation means an editor fix lands in both modules at once.
 *
 * Autosave contract: typing updates state immediately and queues the block write in an
 * [AutosaveQueue] keyed per block (a keystroke in one block can never drop another block's
 * pending write). Writes flush after 500 ms of quiet, and immediately on back, page switch,
 * editor dispose and [onCleared] — the final flush runs in a non-cancellable scope so
 * leaving the screen cannot cancel it. Failures re-queue the writes and surface as
 * [SaveState.FAILED] with [retrySave].
 */
abstract class DocumentTabViewModel(
    application: Application,
    val ownerKind: String
) : AndroidViewModel(application) {

    protected val db = (application as BlifeApplication).database
    protected val prefs = (application as BlifeApplication).preferences
    protected val blockRepo = NoteBlockRepository(db) { prefs.protectedFilePaths() }
    protected val groupRepo = DocumentGroupRepository(db)
    protected val historyRepo = com.blife_os.bisto.data.history.HistoryRepository(
        db, (application as BlifeApplication).filesDir
    )

    // ---------- per-kind configuration ----------

    abstract val pageStyle: StateFlow<Preferences.PageStyle>
    abstract val bar: StateFlow<List<EditorAction>>
    abstract fun setBar(actions: List<EditorAction>)
    abstract fun updatePage(block: (Preferences.PageStyle) -> Preferences.PageStyle)
    abstract fun setPagePaper(key: String)
    abstract fun setPageFont(key: String)

    /** The document's derived body, for first-open page splitting. */
    protected abstract suspend fun documentBody(documentId: Long): String

    /** Column-scoped tag write for bulk tagging. */
    protected abstract suspend fun writeTags(documentId: Long, tags: String)
    protected abstract suspend fun readTags(documentId: Long): String?

    /** Column-scoped cover/icon write for the document row. */
    abstract suspend fun writeCoverIcon(documentId: Long, coverUri: String?, icon: String)

    /** Creates a document row (in [groupId]) and returns its id, for Markdown import. */
    abstract suspend fun insertDocument(title: String, groupId: Long): Long

    // ---------- pages & blocks ----------

    private val _pages = MutableStateFlow<List<NotePageEntity>>(emptyList())
    val pages: StateFlow<List<NotePageEntity>> = _pages.asStateFlow()

    private val _pageIndex = MutableStateFlow(0)
    val pageIndex: StateFlow<Int> = _pageIndex.asStateFlow()

    private val _blocks = MutableStateFlow<List<NoteBlockEntity>>(emptyList())
    val blocks: StateFlow<List<NoteBlockEntity>> = _blocks.asStateFlow()

    /**
     * Which page [blocks] actually belongs to. A page switch moves [pageIndex] first and the
     * blocks follow from the database, so for a moment the two disagree; the editor animates
     * (and accepts edits) only once they agree again, which is what stops the outgoing page's
     * words ever being shown — or written — as the incoming page's. 0 = nothing loaded yet.
     */
    private val _blocksPageId = MutableStateFlow(0L)
    val blocksPageId: StateFlow<Long> = _blocksPageId.asStateFlow()

    /** This section's own defaults store (Notes and Ideas are separate). */
    val section: com.blife_os.bisto.core.DocumentSection =
        com.blife_os.bisto.core.DocumentSection.fromOwnerKind(ownerKind)

    val pageDefaults = prefs.pageDefaultsFor(section)

    /** Pages whose passive sync was refused to protect stored text; surfaced in the editor. */
    val heldBack: StateFlow<Set<Long>> = blockRepo.heldBack

    private var openDocumentId: Long = 0L

    // ---------- autosave ----------

    private val queue = AutosaveQueue()
    private val flushMutex = Mutex()
    private var debounceJob: Job? = null

    private val _saveState = MutableStateFlow(SaveState.SAVED)
    val saveState: StateFlow<SaveState> = _saveState.asStateFlow()

    private val _saveError = MutableStateFlow<String?>(null)
    val saveError: StateFlow<String?> = _saveError.asStateFlow()

    /**
     * Blocks of pages already loaded in this document, by page id (spec §8).
     * Returning to a page reuses them instead of reloading from the database
     * and recreating the page, which was the visible pause-and-replay on
     * settle. The cache is kept honest by every write path below: text edits
     * update it in place, structural writes refresh the affected page, and
     * it is dropped when another document opens or a version is restored.
     */
    private val blocksCache = mutableMapOf<Long, List<NoteBlockEntity>>()

    private fun cacheBlocks(pageId: Long, blocks: List<NoteBlockEntity>) {
        if (pageId != 0L) blocksCache[pageId] = blocks
    }

    private fun showBlocks(pageId: Long, blocks: List<NoteBlockEntity>) {
        cacheBlocks(pageId, blocks)
        _blocks.value = blocks
        _blocksPageId.value = pageId
    }

    /** Per-page scroll + caret + history, restored when the writer returns to a page. */
    val scrollByPage = mutableMapOf<Long, Int>()
    val caretByPage = mutableMapOf<Long, CaretState>()
    private val histories = mutableMapOf<Long, TextHistory>()
    private val startedHistories = mutableSetOf<Long>()

    /** One undo history per page, started once from the page's loaded text. */
    fun historyFor(pageId: Long, initialText: String): TextHistory {
        val history = histories.getOrPut(pageId) { TextHistory() }
        if (startedHistories.add(pageId)) history.start(initialText)
        return history
    }

    /** Returning to a stacked editor: the next real close must capture again. */
    fun reopenDocument() {
        closedForId = 0L
    }

    fun loadDocument(documentId: Long) {
        if (documentId != openDocumentId) blocksCache.clear()
        openDocumentId = documentId
        closedForId = 0L
        startHistoryInterval()
        refreshVersions()
        viewModelScope.launch {
            runSave {
                val body = documentBody(documentId)
                _pages.value = blockRepo.ensureDocument(ownerKind, documentId, body)
                if (_pageIndex.value !in _pages.value.indices) _pageIndex.value = 0
                loadBlocksLocked()
            }
        }
    }

    private suspend fun loadBlocksLocked() {
        val page = _pages.value.getOrNull(_pageIndex.value) ?: run {
            _blocks.value = emptyList()
            _blocksPageId.value = 0L
            return
        }
        // Already-loaded page: show its blocks as they were left, in the
        // same frame the index changed — no database round trip, no blank
        // or frozen interval, no recreated page. The database copy is the
        // same blocks (every write above keeps cache and store in step);
        // a page never opened in this document still loads for real.
        val cached = blocksCache[page.id]
        if (cached != null) {
            _blocks.value = cached
            _blocksPageId.value = page.id
            return
        }
        showBlocks(page.id, blockRepo.ensureBlocks(page.id, page.text))
    }

    private suspend fun refreshPagesLocked() {
        if (openDocumentId == 0L) return
        _pages.value = blockRepo.pagesFor(ownerKind, openDocumentId)
        // A deleted page's cached blocks must never resurrect it.
        val liveIds = _pages.value.map { it.id }.toSet()
        blocksCache.keys.retainAll(liveIds)
        if (_pageIndex.value !in _pages.value.indices) {
            _pageIndex.value = _pages.value.lastIndex.coerceAtLeast(0)
        }
    }

    /** A block's text changed: show it now, queue the write, flush after a quiet half second. */
    fun setBlockContent(pageId: Long, blockId: String, content: String) {
        // A late callback from the page just left must never write into the page now open.
        if (_blocksPageId.value != 0L && _blocksPageId.value != pageId) return
        _blocks.value = _blocks.value.map {
            if (it.id == blockId) {
                it.copy(content = content, kind = com.blife_os.bisto.core.BlockSplit.kindOf(content).name)
            } else it
        }
        cacheBlocks(pageId, _blocks.value)
        queue.put(pageId, blockId, content)
        _saveState.value = SaveState.SAVING
        debounceJob?.cancel()
        debounceJob = viewModelScope.launch {
            delay(500)
            flushLocked()
        }
    }

    /** Flush every pending block write now. Safe to call on back/page-switch/dispose. */
    fun flushNow() {
        debounceJob?.cancel()
        viewModelScope.launch { flushLocked() }
    }

    fun retrySave() = flushNow()

    private suspend fun flushLocked() {
        flushMutex.withLock {
            val pending = queue.drain()
            if (pending.isEmpty()) {
                if (_saveState.value == SaveState.SAVING) _saveState.value = SaveState.SAVED
                return
            }
            _saveState.value = SaveState.SAVING
            try {
                blockRepo.setContents(pending.map { Triple(it.pageId, it.blockId, it.content) })
                // Derived copies changed in the DB; keep the in-memory page text honest too.
                refreshPagesLocked()
                _saveError.value = null
                _saveState.value = if (queue.isEmpty) SaveState.SAVED else SaveState.SAVING
            } catch (cancelled: CancellationException) {
                pending.forEach { queue.put(it.pageId, it.blockId, it.content) }
                throw cancelled
            } catch (failure: Exception) {
                // Nothing is dropped: the writes go back in the queue and the failure shows.
                pending.forEach { queue.put(it.pageId, it.blockId, it.content) }
                _saveError.value = failure.message ?: failure.javaClass.simpleName
                _saveState.value = SaveState.FAILED
            }
        }
    }

    override fun onCleared() {
        // The last flush must survive the ViewModel: run it non-cancellably off the main scope.
        if (!queue.isEmpty) {
            val pending = queue.drain()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                withContext(NonCancellable) {
                    runCatching {
                        blockRepo.setContents(pending.map { Triple(it.pageId, it.blockId, it.content) })
                    }
                }
            }
        }
        super.onCleared()
    }

    /** Runs a write, surfacing failure as save state instead of swallowing it. */
    protected fun runSave(block: suspend () -> Unit) {
        viewModelScope.launch {
            _saveState.value = SaveState.SAVING
            try {
                flushLocked()
                block()
                _saveError.value = null
                if (queue.isEmpty) _saveState.value = SaveState.SAVED
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                _saveError.value = failure.message ?: failure.javaClass.simpleName
                _saveState.value = SaveState.FAILED
            }
        }
    }

    // ---------- block operations ----------

    /** True when [pageId] is the page whose blocks are on screen right now. */
    private fun isCurrentPage(pageId: Long): Boolean =
        _blocksPageId.value == pageId &&
            _pages.value.getOrNull(_pageIndex.value)?.id == pageId

    fun insertBlock(pageId: Long, index: Int, content: String, onCreated: ((String) -> Unit)? = null) {
        runSave {
            val made = blockRepo.insert(pageId, index, content)
            if (isCurrentPage(pageId)) showBlocks(pageId, blockRepo.forPage(pageId))
            else blocksCache.remove(pageId)
            refreshPagesLocked()
            if (isCurrentPage(pageId)) onCreated?.invoke(made.id)
        }
    }

    fun deleteBlock(pageId: Long, blockId: String) {
        runSave {
            val orphanedImages = blockRepo.remove(pageId, blockId)
            if (isCurrentPage(pageId)) showBlocks(pageId, blockRepo.forPage(pageId))
            else blocksCache.remove(pageId)
            refreshPagesLocked()
            deleteImageFiles(orphanedImages)
        }
    }

    fun setBlockData(pageId: Long, blockId: String, data: String) {
        if (_blocksPageId.value != 0L && _blocksPageId.value != pageId) return
        _blocks.value = _blocks.value.map { if (it.id == blockId) it.copy(data = data) else it }
        cacheBlocks(pageId, _blocks.value)
        runSave {
            blockRepo.setData(pageId, blockId, data)
            refreshPagesLocked()
        }
    }

    /** Undo/redo/whole-page transform: identity-preserving rewrite through the repository. */
    fun rewriteBlocks(pageId: Long, text: String, onDone: ((List<NoteBlockEntity>) -> Unit)? = null) {
        runSave {
            val made = blockRepo.rewrite(pageId, text)
            // The rewrite always lands on its own page in the database; it is only shown
            // (and its caret restored) when that page is still the one being read, so an
            // undo that finishes after a page switch can never paint over the new page.
            val stillCurrent = isCurrentPage(pageId)
            cacheBlocks(pageId, made)
            if (stillCurrent) _blocks.value = made
            refreshPagesLocked()
            if (stillCurrent) onDone?.invoke(made)
        }
    }

    fun moveBlock(pageId: Long, from: Int, to: Int) {
        runSave {
            blockRepo.move(pageId, from, to)
            if (isCurrentPage(pageId)) showBlocks(pageId, blockRepo.forPage(pageId))
            else blocksCache.remove(pageId)
            refreshPagesLocked()
        }
    }

    // ---------- page operations ----------

    /**
     * Jump to a page by index. An out-of-range index is refused outright — never clamped
     * onto a different page — so a bad "Go to Page" entry cannot move the reader.
     */
    fun goToPage(index: Int) {
        if (index !in _pages.value.indices) return
        if (index == _pageIndex.value) return
        flushNow()
        _pageIndex.value = index
        viewModelScope.launch { loadBlocksLocked() }
    }

    /**
     * Rename one page. Only its title column is written (blank = untitled again), so its
     * stableId, position, content and relations are untouched. Shown immediately, then
     * persisted; a failure surfaces as save state like every other write.
     */
    fun renamePage(pageId: Long, rawTitle: String) {
        val title = com.blife_os.bisto.core.PageOrder.cleanTitle(rawTitle)
        _pages.value = _pages.value.map { page ->
            if (page.id == pageId) page.copy(title = title) else page
        }
        viewModelScope.launch {
            runCatching { db.notePageDao().setTitle(pageId, title) }
                .onFailure { failure ->
                    _saveError.value = failure.message
                    _saveState.value = SaveState.FAILED
                }
        }
    }

    fun addPage(documentId: Long, afterIndex: Int = _pageIndex.value) {
        runSave {
            val template = prefs.pageTemplateFor(section).value
            val at = blockRepo.addPage(
                ownerKind, documentId, afterIndex,
                templateText = template.content,
                templatePaper = template.paper.takeIf {
                    template != com.blife_os.bisto.core.PageTemplate.BLANK
                }
            )
            refreshPagesLocked()
            _pageIndex.value = at
            loadBlocksLocked()
        }
    }

    fun duplicatePage(documentId: Long, index: Int) {
        if (index !in _pages.value.indices) return
        // "Original (Copy)" in the screen's language, from the title the selector shows.
        val app = getApplication<android.app.Application>()
        val sourceTitle = _pages.value.getOrNull(index)?.title.orEmpty()
        // An automatically named page (Page 2) copies as another automatic page,
        // so both renumber with position; only a custom name earns "(Copy)".
        val copyTitle = if (com.blife_os.bisto.core.PageOrder.isAutoTitle(sourceTitle)) {
            ""
        } else {
            com.blife_os.bisto.core.PageOrder.copyTitle(
                title = sourceTitle,
                untitledLabel = app.getString(com.blife_os.bisto.R.string.page_untitled),
                copySuffix = app.getString(com.blife_os.bisto.R.string.page_copy_suffix)
            )
        }
        runSave {
            val at = blockRepo.duplicatePage(ownerKind, documentId, index, copyTitle)
            refreshPagesLocked()
            _pageIndex.value = at.coerceIn(0, _pages.value.lastIndex.coerceAtLeast(0))
            loadBlocksLocked()
        }
    }

    fun deletePage(documentId: Long, index: Int) {
        if (index !in _pages.value.indices) return
        val countBefore = _pages.value.size
        val currentBefore = _pageIndex.value
        val deletedId = _pages.value.getOrNull(index)?.id
        runSave {
            val orphanedImages = blockRepo.deletePage(ownerKind, documentId, index)
            if (deletedId != null) {
                // Nothing may resurrect the deleted page's caret/scroll/undo state.
                caretByPage.remove(deletedId)
                scrollByPage.remove(deletedId)
                histories.remove(deletedId)
                startedHistories.remove(deletedId)
            }
            refreshPagesLocked()
            // Adjacent valid page when the current one went; the same page stays current
            // otherwise. Deleting the only page lands on its fresh empty replacement.
            _pageIndex.value = com.blife_os.bisto.core.PageOrder
                .indexAfterDelete(countBefore, index, currentBefore)
                .coerceIn(0, _pages.value.lastIndex.coerceAtLeast(0))
            loadBlocksLocked()
            deleteImageFiles(orphanedImages)
        }
    }

    /**
     * Deletes exactly the selected pages, with the same cleanup as deleting one:
     * caret/scroll/undo state of the deleted pages is dropped, relations and
     * orphaned images are handled in the repository, and the current page after
     * is the same page if it survived, else the next surviving page (or the
     * previous, or the fresh empty page when everything was selected).
     */
    fun deletePages(documentId: Long, pageIds: List<Long>) {
        val chosen = pageIds.toSet()
        if (chosen.isEmpty()) return
        val countBefore = _pages.value.size
        val currentBefore = _pageIndex.value
        val deletedIndices = _pages.value.mapIndexedNotNull { index, page ->
            if (page.id in chosen) index else null
        }.toSet()
        if (deletedIndices.isEmpty()) return
        runSave {
            val orphanedImages = blockRepo.deletePages(ownerKind, documentId, chosen)
            chosen.forEach { deletedId ->
                caretByPage.remove(deletedId)
                scrollByPage.remove(deletedId)
                histories.remove(deletedId)
                startedHistories.remove(deletedId)
            }
            refreshPagesLocked()
            _pageIndex.value = com.blife_os.bisto.core.PageOrder
                .indexAfterDeleteMany(countBefore, deletedIndices, currentBefore)
                .coerceIn(0, _pages.value.lastIndex.coerceAtLeast(0))
            loadBlocksLocked()
            deleteImageFiles(orphanedImages)
        }
    }

    fun movePage(documentId: Long, from: Int, to: Int) {
        if (from !in _pages.value.indices || to !in _pages.value.indices) return
        val count = _pages.value.size
        val currentBefore = _pageIndex.value
        runSave {
            blockRepo.movePage(ownerKind, documentId, from, to)
            refreshPagesLocked()
            // Reorder changes order only: the page being read stays the page being read.
            _pageIndex.value = com.blife_os.bisto.core.PageOrder
                .indexAfterMove(count, currentBefore, from, to)
                .coerceIn(0, _pages.value.lastIndex.coerceAtLeast(0))
            loadBlocksLocked()
        }
    }

    fun importPages(
        documentId: Long,
        texts: List<String>,
        tableColors: List<List<com.blife_os.bisto.core.Tables.TableColors>> =
            emptyList(),
        tableMerges: List<List<List<com.blife_os.bisto.core.CellSpan>>> =
            emptyList()
    ) {
        if (texts.isEmpty()) return
        runSave {
            val firstImported = blockRepo.importPages(
                ownerKind, documentId, texts, tableColors, tableMerges
            )
            refreshPagesLocked()
            if (firstImported >= 0) {
                _pageIndex.value = firstImported.coerceAtMost(_pages.value.lastIndex)
                loadBlocksLocked()
            }
        }
    }

    fun setPageOverride(documentId: Long, pageId: Long, field: PageField, value: String?) {
        _pages.value = _pages.value.map { page ->
            if (page.id != pageId) page else when (field) {
                PageField.PAPER -> page.copy(paper = value)
                PageField.BACKGROUND -> page.copy(background = value)
                PageField.INK -> page.copy(ink = value)
                PageField.SIZE -> page.copy(fontSp = value?.toFloatOrNull())
                PageField.FONT -> page.copy(font = value)
                PageField.MARGIN_COLOR -> page.copy(marginColor = value)
                PageField.BACKGROUND_IMAGE -> page.copy(backgroundImage = value)
                PageField.ALIGNMENT -> page.copy(alignment = value)
                PageField.LINE_SPACING ->
                    page.copy(lineSpacing = value?.toFloatOrNull())
                PageField.HEADING_SIZE ->
                    page.copy(headingScale = value?.toFloatOrNull())
                PageField.ACCENT_COLOR -> page.copy(accentColor = value)
            }
        }
        viewModelScope.launch {
            runCatching {
                val dao = db.notePageDao()
                when (field) {
                    PageField.PAPER -> dao.setPaper(pageId, value)
                    PageField.BACKGROUND -> dao.setBackground(pageId, value)
                    PageField.INK -> dao.setInk(pageId, value)
                    PageField.SIZE -> dao.setFontSp(pageId, value?.toFloatOrNull())
                    PageField.FONT -> dao.setFont(pageId, value)
                    PageField.MARGIN_COLOR -> dao.setMarginColor(pageId, value)
                    PageField.BACKGROUND_IMAGE -> dao.setBackgroundImage(pageId, value)
                    PageField.ALIGNMENT -> dao.setAlignment(pageId, value)
                    PageField.LINE_SPACING ->
                        dao.setLineSpacing(pageId, value?.toFloatOrNull())
                    PageField.HEADING_SIZE ->
                        dao.setHeadingScale(pageId, value?.toFloatOrNull())
                    PageField.ACCENT_COLOR -> dao.setAccentColor(pageId, value)
                }
            }.onFailure { failure ->
                _saveError.value = failure.message
                _saveState.value = SaveState.FAILED
            }
        }
    }

    fun applyBulk(
        documentId: Long,
        pageIds: List<Long>,
        field: PageField,
        value: String?,
        mode: PageDefaults.BulkMode
    ) {
        val chosen = _pages.value.filter { it.id in pageIds }
        val targets = PageDefaults.targets(chosen.map { it.id to overridesOf(it) }, field, mode).toSet()
        // Optimistic, like setPageOverride: the settings session's dirty
        // check must see an All-pages change at once, not only after the
        // async save lands (otherwise Cancel/Back can slip past it).
        _pages.value = _pages.value.map { page ->
            if (page.id !in targets) page else when (field) {
                PageField.PAPER -> page.copy(paper = value)
                PageField.BACKGROUND -> page.copy(background = value)
                PageField.INK -> page.copy(ink = value)
                PageField.SIZE -> page.copy(fontSp = value?.toFloatOrNull())
                PageField.FONT -> page.copy(font = value)
                PageField.MARGIN_COLOR -> page.copy(marginColor = value)
                PageField.BACKGROUND_IMAGE -> page.copy(backgroundImage = value)
                PageField.ALIGNMENT -> page.copy(alignment = value)
                PageField.LINE_SPACING ->
                    page.copy(lineSpacing = value?.toFloatOrNull())
                PageField.HEADING_SIZE ->
                    page.copy(headingScale = value?.toFloatOrNull())
                PageField.ACCENT_COLOR -> page.copy(accentColor = value)
            }
        }
        runSave {
            val dao = db.notePageDao()
            chosen.filter { it.id in targets }.forEach { page ->
                when (field) {
                    PageField.PAPER -> dao.setPaper(page.id, value)
                    PageField.BACKGROUND -> dao.setBackground(page.id, value)
                    PageField.INK -> dao.setInk(page.id, value)
                    PageField.SIZE -> dao.setFontSp(page.id, value?.toFloatOrNull())
                    PageField.FONT -> dao.setFont(page.id, value)
                    PageField.MARGIN_COLOR -> dao.setMarginColor(page.id, value)
                    PageField.BACKGROUND_IMAGE -> dao.setBackgroundImage(page.id, value)
                    PageField.ALIGNMENT -> dao.setAlignment(page.id, value)
                    PageField.LINE_SPACING ->
                        dao.setLineSpacing(page.id, value?.toFloatOrNull())
                    PageField.HEADING_SIZE ->
                        dao.setHeadingScale(page.id, value?.toFloatOrNull())
                    PageField.ACCENT_COLOR -> dao.setAccentColor(page.id, value)
                }
            }
            refreshPagesLocked()
        }
    }

    fun hasCustomisation(pageIds: List<Long>, field: PageField): Boolean =
        _pages.value.filter { it.id in pageIds }
            .any { field in PageDefaults.overridden(overridesOf(it)) }

    private fun overridesOf(page: NotePageEntity) = PageOverrides(
        paper = page.paper, background = page.background, ink = page.ink,
        fontSp = page.fontSp, font = page.font,
        marginColor = page.marginColor, backgroundImage = page.backgroundImage,
        alignment = page.alignment, lineSpacing = page.lineSpacing,
        headingScale = page.headingScale, accentColor = page.accentColor
    )

    // ---- cancellable document-scope applies (settings session) ----

    private val documentScopeUndo = com.blife_os.bisto.core.DocumentScopeUndo()
    private var documentScopeDocumentId: Long? = null
    private val _hasDocumentScopeUndo = MutableStateFlow(false)

    /** True once this session wrote to all pages; makes the session dirty. */
    val hasDocumentScopeUndo: StateFlow<Boolean> = _hasDocumentScopeUndo.asStateFlow()

    /**
     * "All pages in this document" scope: writes one field to every page
     * of the open document (bulk ALL), leaving other documents and the
     * section defaults untouched. The first such write in a settings
     * session snapshots every page's style fields first, so the
     * session's Cancel can undo it (theme applies included: they are
     * eight of these writes). Page-overview bulk edits are not session
     * edits and never enter this snapshot.
     */
    fun applyFieldToDocument(field: PageField, value: String?) {
        if (documentScopeDocumentId != openDocumentId) {
            documentScopeUndo.clear()
            documentScopeDocumentId = openDocumentId
        }
        documentScopeUndo.recordBeforeWrite(
            _pages.value.map { it.id to overridesOf(it) }
        )
        _hasDocumentScopeUndo.value = true
        applyBulk(
            openDocumentId, _pages.value.map { it.id }, field, value,
            PageDefaults.BulkMode.ALL
        )
    }

    /**
     * Settings Cancel: write back every page style field the session's
     * document-scope applies changed, then drop the snapshot. Runs
     * before the session snapshot restore, so the current page ends at
     * its session-opening values even if it was edited on its own first.
     */
    fun cancelDocumentScope() {
        if (!documentScopeUndo.hasSnapshot) return
        val writes = documentScopeUndo.restoreWrites(
            _pages.value.map { it.id to overridesOf(it) }
        )
        documentScopeUndo.clear()
        documentScopeDocumentId = null
        _hasDocumentScopeUndo.value = false
        writes.forEach { (pageId, field, value) ->
            setPageOverride(openDocumentId, pageId, field, value)
        }
    }

    /** Settings Done: the document-scope changes stand; drop the snapshot. */
    fun commitDocumentScope() {
        documentScopeUndo.clear()
        documentScopeDocumentId = null
        _hasDocumentScopeUndo.value = false
    }

    /** The bottom bar back to this section's own default tool set. */
    fun resetBar() {
        setBar(
            if (section == com.blife_os.bisto.core.DocumentSection.IDEAS) {
                com.blife_os.bisto.core.EditorToolbarModel.ideasDefault
            } else {
                com.blife_os.bisto.core.EditorToolbarModel.notesDefault
            }
        )
    }

    fun updatePageDefaults(block: (PageDefaults.Document) -> PageDefaults.Document) =
        prefs.updatePageDefaultsFor(section, block)

    /** Back to the factory default page look; navigation/separator choices are kept. */
    fun resetDefaultPageLook() =
        prefs.updatePageDefaultsFor(section) {
            it.copy(look = com.blife_os.bisto.core.PageLook())
        }

    /**
     * "Reset page to defaults": clears every stored override of this one page, so it
     * inherits again. Other pages, content, relations and history are untouched.
     */
    fun resetPageOverrides(pageId: Long) {
        _pages.value = _pages.value.map { page ->
            if (page.id != pageId) page else page.copy(
                paper = null, background = null, ink = null, fontSp = null, font = null,
                marginColor = null, backgroundImage = null, alignment = null,
                lineSpacing = null, headingScale = null, accentColor = null
            )
        }
        viewModelScope.launch {
            runCatching {
                val dao = db.notePageDao()
                dao.setPaper(pageId, null)
                dao.setBackground(pageId, null)
                dao.setInk(pageId, null)
                dao.setFontSp(pageId, null)
                dao.setFont(pageId, null)
                dao.setMarginColor(pageId, null)
                dao.setBackgroundImage(pageId, null)
                dao.setAlignment(pageId, null)
                dao.setLineSpacing(pageId, null)
                dao.setHeadingScale(pageId, null)
                dao.setAccentColor(pageId, null)
            }.onFailure { failure ->
                _saveError.value = failure.message
                _saveState.value = SaveState.FAILED
            }
        }
    }

    // ---------- Notes/Ideas-wide editor settings (full-screen settings) ----------

    val pageMarginDp: StateFlow<Int> = prefs.pageMarginDpFor(section)
    fun setPageMarginDp(dp: Int) = prefs.setPageMarginDpFor(section, dp)

    val lineSpacing: StateFlow<Float> = prefs.lineSpacingFor(section)
    fun setLineSpacing(spacing: Float) = prefs.setLineSpacingFor(section, spacing)

    val toolbarCompact: StateFlow<Boolean> = prefs.toolbarCompactFor(section)
    fun setToolbarCompact(compact: Boolean) =
        prefs.setToolbarCompactFor(section, compact)

    val pageAnimations: StateFlow<Boolean> = prefs.pageAnimationsFor(section)
    fun setPageAnimations(enabled: Boolean) =
        prefs.setPageAnimationsFor(section, enabled)

    val historySettings: StateFlow<com.blife_os.bisto.core.HistoryCore.Policy> =
        prefs.historySettings

    fun setHistoryEnabled(enabled: Boolean) =
        prefs.updateHistorySettings { it.copy(enabled = enabled) }

    // Notes settings spec stores, exposed for the settings screen/editor.
    val pageMovingMode = prefs.pageMovingModeFor(section)
    fun setPageMovingMode(mode: com.blife_os.bisto.core.PageMovingMode) =
        prefs.setPageMovingModeFor(section, mode)

    val transitionStyle = prefs.transitionStyleFor(section)
    fun setTransitionStyle(style: com.blife_os.bisto.core.TransitionStyle) =
        prefs.setTransitionStyleFor(section, style)

    val transitionSpeed = prefs.transitionSpeedFor(section)
    fun setTransitionSpeed(speed: com.blife_os.bisto.core.TransitionSpeed) =
        prefs.setTransitionSpeedFor(section, speed)

    val notesExternalColor = prefs.externalColorFor(section)
    fun setNotesExternalColor(hex: String?) =
        prefs.setExternalColorFor(section, hex)

    val notesExternalImage = prefs.externalImageFor(section)
    fun setNotesExternalImage(path: String?) =
        prefs.setExternalImageFor(section, path)

    val topToolbarColor = prefs.topToolbarColorFor(section)
    fun setTopToolbarColor(hex: String?) =
        prefs.setTopToolbarColorFor(section, hex)

    val toolbarColor = prefs.toolbarColorFor(section)
    fun setToolbarColor(hex: String?) = prefs.setToolbarColorFor(section, hex)

    val toolbarIconSize = prefs.toolbarIconSizeFor(section)
    fun setToolbarIconSize(size: com.blife_os.bisto.core.ToolbarIconSize) =
        prefs.setToolbarIconSizeFor(section, size)

    val confirmDelete = prefs.confirmDeleteFor(section)
    fun setConfirmDelete(enabled: Boolean) =
        prefs.setConfirmDeleteFor(section, enabled)

    val pageTemplate = prefs.pageTemplateFor(section)
    fun setPageTemplate(template: com.blife_os.bisto.core.PageTemplate) =
        prefs.setPageTemplateFor(section, template)

    /** Icon/cover new documents in this section start with. */
    val defaultIcon = prefs.defaultIconFor(section)
    fun setDefaultIcon(icon: String) = prefs.setDefaultIconFor(section, icon)

    val defaultCover = prefs.defaultCoverFor(section)
    fun setDefaultCover(path: String?) = prefs.setDefaultCoverFor(section, path)

    /** Saved themes are global: one store shared by Notes and Ideas. */
    val notesThemes = prefs.notesThemes
    fun setNotesThemes(themes: List<com.blife_os.bisto.core.NotesTheme>) =
        prefs.setNotesThemes(themes)

    val themeCategories = prefs.themeCategories
    fun setThemeCategories(categories: List<String>) =
        prefs.setThemeCategories(categories)

    val savedLooks = prefs.savedLooks
    val currentLook = prefs.look
    fun setLook(look: com.blife_os.bisto.core.Look) = prefs.setLook(look)
    fun saveLook(look: com.blife_os.bisto.core.Look) = prefs.saveLook(look)
    fun deleteLook(name: String) = prefs.deleteLook(name)

    val todoDefaults = prefs.todoDefaults
    fun setTodoDefaults(defaults: com.blife_os.bisto.core.TodoDefaults) =
        prefs.setTodoDefaults(defaults)

    val editorAssist = prefs.editorAssistFor(section)
    fun setEditorAssist(settings: com.blife_os.bisto.core.EditorAssistSettings) =
        prefs.setEditorAssistFor(section, settings)

    val interactions = prefs.interactionsFor(section)
    fun setInteractions(settings: com.blife_os.bisto.core.InteractionSettings) =
        prefs.setInteractionsFor(section, settings)

    val readingMood = prefs.readingMoodFor(section)
    fun setReadingMood(settings: com.blife_os.bisto.core.ReadingMoodSettings) =
        prefs.setReadingMoodFor(section, settings)

    // Smart Colors / Tables defaults, exposed so the Notes-settings
    // session snapshot can restore them on Cancel exactly like every
    // other setting edited there (the section itself writes via prefs).
    val smartColors = prefs.smartColors
    fun setSmartColors(settings: com.blife_os.bisto.core.SmartColorSettings) =
        prefs.setSmartColors(settings)

    val tableDefaultStyle = prefs.tableDefaultStyle
    fun setTableDefaultStyle(
        colors: com.blife_os.bisto.core.Tables.TableColors
    ) = prefs.setTableDefaultStyle(colors)

    fun notesSettingsSnapshot(): Map<String, Any?> = prefs.notesSettingsSnapshot()
    fun restoreNotesSettings(values: Map<String, Any?>) =
        prefs.restoreNotesSettings(values)
    fun resetNotesSettings() = prefs.resetNotesSettings()

    /** Real Notes storage numbers for the Storage category. */
    suspend fun notesStorageCounts(): Pair<Int, Long> {
        val dao = db.notePageDao()
        return dao.countForKind(ownerKind) to dao.textBytesForKind(ownerKind)
    }

    // ---------- swipe + groups ----------

    /** Whether swiping on the page itself turns pages (the strip and buttons always work). */
    val swipeEnabled: StateFlow<Boolean> = prefs.pageSwipeEnabledFor(section)

    fun setSwipeEnabled(enabled: Boolean) =
        prefs.setPageSwipeEnabledFor(section, enabled)

    /** This module's groups, flat; the tree shape is core's [com.blife_os.bisto.core.DocumentGroups]. */
    val groups: StateFlow<List<DocumentGroupEntity>> = groupRepo.observeGroups(ownerKind)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _groupError = MutableStateFlow<String?>(null)
    val groupError: StateFlow<String?> = _groupError.asStateFlow()

    fun consumeGroupError() {
        _groupError.value = null
    }

    private fun groupWrite(block: suspend () -> Unit) {
        viewModelScope.launch {
            runCatching { block() }
                .onFailure { _groupError.value = it.message ?: it.javaClass.simpleName }
        }
    }

    fun createGroup(parentId: Long, name: String, icon: String, colour: String) = groupWrite {
        groupRepo.create(ownerKind, name.trim(), parentId, icon.trim(), colour)
    }

    fun renameGroup(id: Long, name: String) = groupWrite {
        groupRepo.rename(id, name.trim())
    }

    fun editGroup(id: Long, name: String, icon: String, colour: String) = groupWrite {
        groupRepo.rename(id, name.trim())
        groupRepo.setAppearance(id, icon.trim(), colour)
    }

    fun moveGroup(id: Long, newParentId: Long) = groupWrite {
        if (!groupRepo.reparent(id, newParentId)) {
            _groupError.value = "move refused"
        }
    }

    /** [orderedIds] are the siblings under [parentId] in their new order, top first. */
    fun reorderGroups(parentId: Long, orderedIds: List<Long>) = groupWrite {
        groupRepo.reorder(ownerKind, parentId, orderedIds)
    }

    /** Deleting a group never deletes documents: children and documents move up. */
    fun deleteGroup(id: Long) = groupWrite {
        groupRepo.delete(id)
    }

    fun moveDocumentToGroup(documentId: Long, groupId: Long) = groupWrite {
        groupRepo.moveDocument(ownerKind, documentId, groupId)
    }

    /** [orderedIds] are the documents in [groupId] in their new order, top first. */
    fun reorderDocuments(groupId: Long, orderedIds: List<Long>) = groupWrite {
        groupRepo.reorderDocuments(ownerKind, groupId, orderedIds)
    }

    fun setCoverIcon(documentId: Long, coverUri: String?, icon: String) = groupWrite {
        writeCoverIcon(documentId, coverUri, icon)
    }

    // ---------- import / export helpers ----------

    /**
     * Live mention titles for [texts] (`kind:stableId` -> title, null =
     * unavailable), so export/PDF/search render `@Title` and never the
     * raw token. Themes resolve from preferences, the rest from tables.
     */
    suspend fun mentionLabelsFor(texts: List<String>): Map<String, String?> =
        com.blife_os.bisto.data.relation.MentionRepository(db) {
            prefs.notesThemes.value
        }.labelsFor(texts)

    /** Every page's text for a document that may not be open (group export). */
    suspend fun pagesTexts(documentId: Long): List<String> {
        val pages = blockRepo.pagesFor(ownerKind, documentId)
        if (pages.isNotEmpty()) return pages.map { it.text }
        val body = documentBody(documentId)
        return if (body.isBlank()) listOf("") else listOf(body)
    }

    /**
     * Table colours aligned with a page's tables in order, read from the
     * table blocks' data. A table that is not a table block (typed into
     * a text block, inside a toggle) aligns as empty colours.
     */
    private fun tableColorsOf(
        blocks: List<NoteBlockEntity>
    ): List<com.blife_os.bisto.core.Tables.TableColors> {
        val colors = mutableListOf<com.blife_os.bisto.core.Tables.TableColors>()
        blocks.forEach { block ->
            val tablesHere =
                com.blife_os.bisto.core.Tables.tables(block.content).size
            repeat(tablesHere) { index ->
                colors += if (index == 0 &&
                    block.kind ==
                    com.blife_os.bisto.core.BlockSplit.Kind.TABLE.name
                ) {
                    com.blife_os.bisto.core.Tables.parseColors(block.data)
                } else {
                    com.blife_os.bisto.core.Tables.TableColors()
                }
            }
        }
        return colors
    }

    /**
     * The open document's table colours, one list per page aligned with
     * [pages]. The open page reads its in-memory blocks (exact, even
     * before autosave lands); other pages read their stored blocks.
     */
    suspend fun tableColorsForOpenDocument():
        List<List<com.blife_os.bisto.core.Tables.TableColors>> =
        _pages.value.map { page ->
            val pageBlocks = if (page.id == _blocksPageId.value) {
                _blocks.value
            } else {
                blockRepo.forPage(page.id)
            }
            tableColorsOf(pageBlocks)
        }

    /**
     * Every colour the open document already uses, for the colour
     * picker's eyedropper: ink in the text, table colours, page
     * choices, section defaults, external/toolbar colours and saved
     * themes. Read fresh each call; nothing is stored for this.
     */
    suspend fun documentColors(): List<String> {
        val pages = _pages.value
        val defaults = pageDefaults.value.look
        return com.blife_os.bisto.core.DocumentColors.collect(
            pageTexts = pages.map { it.text },
            tableColors = tableColorsForOpenDocument().flatten(),
            pageOverrides = pages.map { overridesOf(it) },
            extra = listOf(
                defaults.background, defaults.marginColor,
                defaults.accentColor,
                com.blife_os.bisto.core.BlifeColor.normalize(defaults.ink),
                notesExternalColor.value, topToolbarColor.value,
                toolbarColor.value
            ) + com.blife_os.bisto.core.DocumentColors
                .ofThemes(notesThemes.value)
        )
    }

    /** Table colours for a document that may not be open (group export). */
    suspend fun tableColorsForDocument(documentId: Long):
        List<List<com.blife_os.bisto.core.Tables.TableColors>> =
        blockRepo.pagesFor(ownerKind, documentId).map { page ->
            tableColorsOf(blockRepo.forPage(page.id))
        }

    /** Merged-cell spans aligned like [tableColorsOf]. */
    private fun tableMergesOf(
        blocks: List<NoteBlockEntity>
    ): List<List<com.blife_os.bisto.core.CellSpan>> {
        val merges = mutableListOf<List<com.blife_os.bisto.core.CellSpan>>()
        blocks.forEach { block ->
            val tablesHere =
                com.blife_os.bisto.core.Tables.tables(block.content).size
            repeat(tablesHere) { index ->
                merges += if (index == 0 &&
                    block.kind ==
                    com.blife_os.bisto.core.BlockSplit.Kind.TABLE.name
                ) {
                    com.blife_os.bisto.core.TableMerge.parse(block.data)
                } else {
                    emptyList()
                }
            }
        }
        return merges
    }

    /** The open document's merged-cell spans, aligned like its colours. */
    suspend fun tableMergesForOpenDocument():
        List<List<List<com.blife_os.bisto.core.CellSpan>>> =
        _pages.value.map { page ->
            val pageBlocks = if (page.id == _blocksPageId.value) {
                _blocks.value
            } else {
                blockRepo.forPage(page.id)
            }
            tableMergesOf(pageBlocks)
        }

    /** Merged-cell spans for a document that may not be open. */
    suspend fun tableMergesForDocument(documentId: Long):
        List<List<List<com.blife_os.bisto.core.CellSpan>>> =
        blockRepo.pagesFor(ownerKind, documentId).map { page ->
            tableMergesOf(blockRepo.forPage(page.id))
        }

    /**
     * Every note with its pages and table colours, for "Export all
     * notes" (spec §2.6). Notes only, whichever tab asks; a note with no
     * page rows exports its body.
     */
    /** One note ready for Markdown export, colours and merges aligned. */
    data class ExportNote(
        val title: String,
        val pages: List<String>,
        val tableColors: List<List<com.blife_os.bisto.core.Tables.TableColors>>,
        val tableMerges: List<List<List<com.blife_os.bisto.core.CellSpan>>>
    )

    suspend fun allNotesForExport(): List<ExportNote> =
        db.noteDao().listAll().map { note ->
            val pages = blockRepo.pagesFor(NotePageEntity.OWNER_NOTE, note.id)
            val pageBlocks = pages.map { page -> blockRepo.forPage(page.id) }
            ExportNote(
                note.title,
                if (pages.isNotEmpty()) {
                    pages.map { it.text }
                } else {
                    listOf(note.bodyMarkdown)
                },
                pageBlocks.map { tableColorsOf(it) },
                pageBlocks.map { tableMergesOf(it) }
            )
        }

    /** Markdown import as a brand new document in [groupId]; [onCreated] gets its id. */
    fun importAsNewDocument(
        title: String,
        groupId: Long,
        texts: List<String>,
        tableColors: List<List<com.blife_os.bisto.core.Tables.TableColors>> =
            emptyList(),
        tableMerges: List<List<List<com.blife_os.bisto.core.CellSpan>>> =
            emptyList(),
        onCreated: (Long) -> Unit = {}
    ) {
        runSave {
            val id = insertDocument(title, groupId)
            if (texts.isNotEmpty()) {
                blockRepo.importPages(
                    ownerKind, id, texts, tableColors, tableMerges
                )
            }
            onCreated(id)
        }
    }

    // ---------- version history (Phase 8) ----------

    private val _versions = MutableStateFlow<List<com.blife_os.bisto.data.entity.HistoryVersionEntity>>(emptyList())
    val versions: StateFlow<List<com.blife_os.bisto.data.entity.HistoryVersionEntity>> =
        _versions.asStateFlow()

    private var historyIntervalJob: Job? = null
    private var closedForId: Long = 0L

    private suspend fun openStableId(): String? {
        if (openDocumentId == 0L) return null
        return if (ownerKind == NotePageEntity.OWNER_IDEA) {
            db.ideaDao().byId(openDocumentId)?.stableId
        } else {
            db.noteDao().byId(openDocumentId)?.stableId
        }
    }

    fun refreshVersions() {
        viewModelScope.launch {
            val stableId = openStableId() ?: return@launch
            _versions.value = historyRepo.versions(ownerKind, stableId)
        }
    }

    /**
     * Capture a version of the open document. Flushes pending autosave
     * first, so a version never snapshots stale blocks; identical states
     * dedupe in the repository, so this is safe to call on every close.
     */
    suspend fun captureVersion(
        trigger: com.blife_os.bisto.core.HistoryCore.Trigger,
        label: String = ""
    ): com.blife_os.bisto.data.history.HistoryRepository.CaptureResult {
        if (openDocumentId == 0L) {
            return com.blife_os.bisto.data.history.HistoryRepository.CaptureResult.DocumentMissing
        }
        flushLocked()
        // Hashing/compression off the main thread: a large document must
        // never jank the editor for a background version.
        val result = withContext(Dispatchers.Default) {
            historyRepo.capture(
                ownerKind, openDocumentId, prefs.historySettings.value, trigger, label
            )
        }
        if (result is com.blife_os.bisto.data.history.HistoryRepository.CaptureResult.Saved) {
            // Retention runs after a capture, never on a timer of its own:
            // bounded work, only when history actually grew.
            runCatching { historyRepo.cleanup(prefs.historySettings.value) }
            refreshVersions()
        }
        return result
    }

    fun saveVersionNow(label: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val result = runCatching {
                captureVersion(com.blife_os.bisto.core.HistoryCore.Trigger.MANUAL, label)
            }.getOrNull()
            onResult(
                result is com.blife_os.bisto.data.history.HistoryRepository.CaptureResult.Saved
            )
        }
    }

    private fun startHistoryInterval() {
        historyIntervalJob?.cancel()
        historyIntervalJob = viewModelScope.launch {
            while (true) {
                val minutes = prefs.historySettings.value.intervalMinutes
                delay((if (minutes > 0) minutes else 10) * 60_000L)
                if (openDocumentId != 0L) {
                    runCatching {
                        captureVersion(com.blife_os.bisto.core.HistoryCore.Trigger.INTERVAL)
                    }
                }
            }
        }
    }

    /**
     * Editor is leaving (top-bar back or dispose; both may fire, the guard
     * dedupes). Capture-on-close runs non-cancellably like the final
     * autosave flush, because the nav pop can cancel viewModelScope.
     */
    fun closeDocument() {
        val documentId = openDocumentId
        if (documentId == 0L || closedForId == documentId) return
        closedForId = documentId
        historyIntervalJob?.cancel()
        val pending = queue.drain()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            withContext(NonCancellable) {
                runCatching {
                    if (pending.isNotEmpty()) {
                        blockRepo.setContents(
                            pending.map { Triple(it.pageId, it.blockId, it.content) }
                        )
                    }
                    val result = historyRepo.capture(
                        ownerKind, documentId, prefs.historySettings.value,
                        com.blife_os.bisto.core.HistoryCore.Trigger.CLOSE
                    )
                    if (result is com.blife_os.bisto.data.history.HistoryRepository.CaptureResult.Saved) {
                        historyRepo.cleanup(prefs.historySettings.value)
                    }
                }
            }
        }
    }

    fun setVersionPinned(versionId: Long, pinned: Boolean) {
        viewModelScope.launch {
            historyRepo.setPinned(versionId, pinned)
            refreshVersions()
        }
    }

    fun deleteVersion(versionId: Long) {
        viewModelScope.launch {
            historyRepo.deleteVersion(versionId)
            refreshVersions()
        }
    }

    suspend fun compareVersionWithCurrent(
        versionId: Long
    ): com.blife_os.bisto.core.HistoryCore.Comparison? {
        flushLocked()
        return historyRepo.compareWithCurrent(versionId)
    }

    /**
     * Restore a version into the open document. The repository captures a
     * safety version of the current state first; undo/caret/scroll state
     * is cleared so nothing resurrects pre-restore text.
     */
    fun restoreVersion(
        versionId: Long,
        onDone: (com.blife_os.bisto.data.history.HistoryRepository.RestoreResult?) -> Unit = {}
    ) {
        viewModelScope.launch {
            flushLocked()
            val result = runCatching {
                historyRepo.restore(versionId, prefs.historySettings.value)
            }.getOrNull()
            if (result != null) {
                histories.clear()
                blocksCache.clear()
                startedHistories.clear()
                caretByPage.clear()
                scrollByPage.clear()
                _pageIndex.value = 0
                refreshPagesLocked()
                loadBlocksLocked()
                refreshVersions()
            }
            onDone(result)
        }
    }

    /** Saved-version count for delete warnings; 0 when history is empty. */
    suspend fun historyCountFor(ids: List<Long>): Int {
        var total = 0
        ids.forEach { id ->
            val stableId = if (ownerKind == NotePageEntity.OWNER_IDEA) {
                db.ideaDao().byId(id)?.stableId
            } else {
                db.noteDao().byId(id)?.stableId
            }
            if (!stableId.isNullOrBlank()) total += historyRepo.versionCount(ownerKind, stableId)
        }
        return total
    }

    // ---------- document operations ----------

    /** Hook for per-kind cleanup when documents are deleted (idea reminders cancel here). */
    protected open fun onDocumentsDeleted(ids: List<Long>) = Unit

    /** Deletes documents with their pages, blocks and now-unreferenced image files. */
    fun deleteMany(ids: List<Long>) {
        onDocumentsDeleted(ids)
        runSave {
            val orphaned = mutableSetOf<String>()
            ids.forEach { id -> orphaned += blockRepo.deleteDocument(ownerKind, id) }
            deleteImageFiles(orphaned)
        }
    }

    fun tagMany(ids: List<Long>, tag: String) {
        runSave {
            ids.forEach { id ->
                val current = readTags(id) ?: return@forEach
                writeTags(id, com.blife_os.bisto.core.Tags.add(current, tag))
            }
        }
    }

    /** Only app-relative image copies are ever deleted, and only once unreferenced. */
    protected suspend fun deleteImageFiles(targets: Set<String>) {
        if (targets.isEmpty()) return
        // Undo/redo snapshots of this document's pages may still reference
        // a candidate (deleting a block records its text first); those
        // files survive until the snapshot is evicted. History versions,
        // settings and live covers were already checked by the repository
        // guard before these targets reached here.
        val undoReferenced = com.blife_os.bisto.core.FileReferences.referencedAmong(
            targets,
            histories.values.flatMap { it.snapshotTexts() }
        )
        val deletable = targets - undoReferenced
        if (deletable.isEmpty()) return
        withContext(Dispatchers.IO) {
            deletable.forEach { target ->
                if ((target.startsWith("images/") || target.startsWith("attachments/")) &&
                    ".." !in target
                ) {
                    runCatching {
                        java.io.File(getApplication<android.app.Application>().filesDir, target).delete()
                    }
                }
            }
        }
    }
}
