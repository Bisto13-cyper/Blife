package com.blife_os.bisto.ui.notes

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.data.entity.NotePageEntity
import com.blife_os.bisto.data.entity.NoteEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NotesTabViewModel(application: Application) : AndroidViewModel(application) {

    private val db = (application as BlifeApplication).database
    private val prefs = (application as BlifeApplication).preferences

    // ---------- real pages ----------

    private val _pages = MutableStateFlow<List<NotePageEntity>>(emptyList())

    /** The note's pages, in order. Empty until [loadPages] has run for the open note. */
    val pages: StateFlow<List<NotePageEntity>> = _pages.asStateFlow()

    private val _pageIndex = MutableStateFlow(0)
    val pageIndex: StateFlow<Int> = _pageIndex.asStateFlow()

    /** The document's defaults: paper, ink, size, lettering, and which way the pages turn. */
    val pageDefaults = prefs.pageDefaults

    private suspend fun refreshPages(noteId: Long) {
        _pages.value = db.notePageDao().forOwner(noteId, NotePageEntity.OWNER_NOTE)
        if (_pageIndex.value !in _pages.value.indices) {
            _pageIndex.value = _pages.value.lastIndex.coerceAtLeast(0)
        }
    }

    /**
     * Makes sure a note always has at least one page to write on, then reads them. A note written
     * before pages existed is split on its old page marker, so nothing he wrote is left behind.
     */
    fun loadPages(noteId: Long) {
        viewModelScope.launch {
            val existing = db.notePageDao().forOwner(noteId, NotePageEntity.OWNER_NOTE)
            if (existing.isEmpty()) {
                val note = db.noteDao().byId(noteId)
                val texts = com.blife_os.bisto.core.NotePages.split(note?.bodyMarkdown.orEmpty())
                texts.forEachIndexed { index, text ->
                    db.notePageDao().insert(
                        NotePageEntity(
                            ownerId = noteId,
                            ownerKind = NotePageEntity.OWNER_NOTE,
                            position = index,
                            text = text
                        )
                    )
                }
                _pageIndex.value = 0
            }
            refreshPages(noteId)
        }
    }


    // ---------- blocks ----------
    //
    // A page is a list of blocks with identities of their own. The page's text column is rebuilt
    // from them on every write, so search, export and the lists keep reading one string while the
    // editor works on the structure.

    private val blockRepo = com.blife_os.bisto.data.repository.NoteBlockRepository(
        db.noteBlockDao(),
        db.notePageDao()
    )

    private var blockWriteJob: kotlinx.coroutines.Job? = null
    private var pendingBlockWrite: Triple<Long, String, String>? = null

    private val _blocks = MutableStateFlow<List<com.blife_os.bisto.data.entity.NoteBlockEntity>>(emptyList())

    /** The open page's blocks, in flow order. */
    val blocks: StateFlow<List<com.blife_os.bisto.data.entity.NoteBlockEntity>> = _blocks.asStateFlow()

    /** Reads a page's blocks, cutting them out of its text first if it has none yet. */
    fun loadBlocks(pageId: Long, text: String) {
        viewModelScope.launch {
            blockRepo.ensureBlocks(pageId, text)
            _blocks.value = blockRepo.forPage(pageId)
        }
    }

    /**
     * A block's text changed. The screen shows it at once; the row is written half a second after
     * the last keystroke, the same way the page's own text is, so long typing stays light. A write
     * that is still waiting when the next keystroke arrives is flushed first, never dropped.
     */
    fun setBlockContent(pageId: Long, blockId: String, content: String) {
        _blocks.value = _blocks.value.map {
            if (it.id == blockId) it.copy(content = content) else it
        }
        val previous = pendingBlockWrite
        pendingBlockWrite = Triple(pageId, blockId, content)
        blockWriteJob?.cancel()
        blockWriteJob = viewModelScope.launch {
            previous?.let { (page, id, text) -> blockRepo.setContent(page, id, text) }
            kotlinx.coroutines.delay(500)
            val waiting = pendingBlockWrite
            if (waiting != null) {
                blockRepo.setContent(waiting.first, waiting.second, waiting.third)
                pendingBlockWrite = null
            }
        }
    }

    /** A new block at [index], between the blocks that are already there. */
    fun insertBlock(pageId: Long, index: Int, content: String, onCreated: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            val made = blockRepo.insert(pageId, index, content)
            _blocks.value = blockRepo.forPage(pageId)
            onCreated?.invoke(made.id)
        }
    }

    fun deleteBlock(pageId: Long, blockId: String) {
        viewModelScope.launch {
            blockRepo.remove(pageId, blockId)
            _blocks.value = blockRepo.forPage(pageId)
        }
    }

    /** A block's own data changed: a picture's width, a toggle's state. */
    fun setBlockData(pageId: Long, blockId: String, data: String) {
        _blocks.value = _blocks.value.map { if (it.id == blockId) it.copy(data = data) else it }
        viewModelScope.launch { blockRepo.setData(pageId, blockId, data) }
    }

    /** After an undo or redo: the page's text changed, so its blocks are cut again from it. */
    fun rewriteBlocks(pageId: Long, text: String) {
        viewModelScope.launch {
            blockRepo.rewrite(pageId, text)
            _blocks.value = blockRepo.forPage(pageId)
        }
    }

    fun moveBlock(pageId: Long, from: Int, to: Int) {
        viewModelScope.launch {
            blockRepo.move(pageId, from, to)
            _blocks.value = blockRepo.forPage(pageId)
        }
    }

    /** Keeps the note's one-string body in step with its pages, so search and the list still work. */
    private suspend fun syncBody(noteId: Long) {
        val pages = db.notePageDao().forOwner(noteId, NotePageEntity.OWNER_NOTE)
        val note = db.noteDao().byId(noteId) ?: return
        val joined = com.blife_os.bisto.core.NotePages.join(pages.map { it.text })
        if (joined != note.bodyMarkdown) {
            db.noteDao().update(note.copy(bodyMarkdown = joined, updatedAt = System.currentTimeMillis()))
        }
    }

    /** Changes the document's defaults, which every page that never overrode them follows. */
    fun updatePageDefaults(block: (com.blife_os.bisto.core.PageDefaults.Document) -> com.blife_os.bisto.core.PageDefaults.Document) =
        prefs.updatePageDefaults(block)

    fun goToPage(index: Int) {
        if (_pages.value.isEmpty()) return
        _pageIndex.value = index.coerceIn(0, _pages.value.lastIndex)
    }

    /** Saves one page's words. The rest of the note is rebuilt from the pages, not patched by hand. */
    fun setPageText(noteId: Long, pageId: Long, text: String) {
        val page = _pages.value.firstOrNull { it.id == pageId } ?: return
        if (page.text == text) return
        val updated = page.copy(text = text)
        _pages.value = _pages.value.map { if (it.id == pageId) updated else it }
        viewModelScope.launch {
            db.notePageDao().update(updated)
            syncBody(noteId)
        }
    }

    /** Adds a page after the current one and goes to it. */
    /**
     * Adds pages that came from a Markdown file. Nothing already in the note is touched: the file's
     * pages go after the last one, and the note's own text is rebuilt from the whole set.
     */
    fun importPages(noteId: Long, pages: List<String>) {
        if (pages.isEmpty()) return
        viewModelScope.launch {
            val existing = db.notePageDao().forOwner(noteId, NotePageEntity.OWNER_NOTE)
            var position = existing.size
            pages.forEach { text ->
                db.notePageDao().insert(
                    NotePageEntity(
                        ownerId = noteId,
                        ownerKind = NotePageEntity.OWNER_NOTE,
                        position = position++,
                        text = text
                    )
                )
            }
            refreshPages(noteId)
            _pageIndex.value = existing.size.coerceAtMost(pages.size + existing.size - 1)
            syncBody(noteId)
        }
    }

    fun addPage(noteId: Long, afterIndex: Int = _pageIndex.value) {
        viewModelScope.launch {
            val pages = db.notePageDao().forOwner(noteId, NotePageEntity.OWNER_NOTE).toMutableList()
            val at = (afterIndex + 1).coerceIn(0, pages.size)
            val id = db.notePageDao().insert(
                NotePageEntity(
                    ownerId = noteId,
                    ownerKind = NotePageEntity.OWNER_NOTE,
                    position = at,
                    text = ""
                )
            )
            val ordered = pages.toMutableList().apply {
                add(at, NotePageEntity(id = id, ownerId = noteId, ownerKind = NotePageEntity.OWNER_NOTE, position = at))
            }
            renumber(ordered)
            refreshPages(noteId)
            _pageIndex.value = at
            syncBody(noteId)
        }
    }

    /** Copies a page, with everything it chose for itself, right after itself. */
    fun duplicatePage(noteId: Long, index: Int) {
        viewModelScope.launch {
            val pages = db.notePageDao().forOwner(noteId, NotePageEntity.OWNER_NOTE)
            val source = pages.getOrNull(index) ?: return@launch
            val at = index + 1
            val id = db.notePageDao().insert(
                source.copy(id = 0, position = at)
            )
            val ordered = pages.toMutableList().apply { add(at, source.copy(id = id, position = at)) }
            renumber(ordered)
            refreshPages(noteId)
            _pageIndex.value = at
            syncBody(noteId)
        }
    }

    /** Removes a page, never the last one, and leaves the note on a page that still exists. */
    fun deletePage(noteId: Long, index: Int) {
        viewModelScope.launch {
            val pages = db.notePageDao().forOwner(noteId, NotePageEntity.OWNER_NOTE)
            if (pages.size <= 1) return@launch
            val page = pages.getOrNull(index) ?: return@launch
            db.notePageDao().delete(page)
            renumber(pages.filterNot { it.id == page.id })
            refreshPages(noteId)
            _pageIndex.value = index.coerceAtMost(_pages.value.lastIndex)
            syncBody(noteId)
        }
    }

    fun movePage(noteId: Long, from: Int, to: Int) {
        viewModelScope.launch {
            val pages = db.notePageDao().forOwner(noteId, NotePageEntity.OWNER_NOTE)
            val reordered = com.blife_os.bisto.core.PageOrder.moved(pages, from, to)
            if (reordered == pages) return@launch
            renumber(reordered)
            refreshPages(noteId)
            _pageIndex.value = to.coerceIn(0, _pages.value.lastIndex)
        }
    }

    /** Sets one appearance field on one page, or clears it back to inherited. */
    fun setPageOverride(
        noteId: Long,
        pageId: Long,
        field: com.blife_os.bisto.core.PageField,
        value: String?
    ) {
        val page = _pages.value.firstOrNull { it.id == pageId } ?: return
        val updated = when (field) {
            com.blife_os.bisto.core.PageField.PAPER -> page.copy(paper = value)
            com.blife_os.bisto.core.PageField.BACKGROUND -> page.copy(background = value)
            com.blife_os.bisto.core.PageField.INK -> page.copy(ink = value)
            com.blife_os.bisto.core.PageField.SIZE -> page.copy(fontSp = value?.toFloatOrNull())
            com.blife_os.bisto.core.PageField.FONT -> page.copy(font = value)
        }
        _pages.value = _pages.value.map { if (it.id == pageId) updated else it }
        viewModelScope.launch { db.notePageDao().update(updated) }
    }

    /**
     * Applies one appearance field to several pages at once. [mode] decides whether the pages that
     * chose their own value are rewritten or spared, which is the whole point of asking first.
     */
    fun applyBulk(
        noteId: Long,
        pageIds: List<Long>,
        field: com.blife_os.bisto.core.PageField,
        value: String?,
        mode: com.blife_os.bisto.core.PageDefaults.BulkMode
    ) {
        val chosen = _pages.value.filter { it.id in pageIds }
        val pairs = chosen.map { it.id to overridesOf(it) }
        val targets = com.blife_os.bisto.core.PageDefaults.targets(pairs, field, mode).toSet()
        viewModelScope.launch {
            chosen.filter { it.id in targets }.forEach { page ->
                db.notePageDao().update(
                    when (field) {
                        com.blife_os.bisto.core.PageField.PAPER -> page.copy(paper = value)
                        com.blife_os.bisto.core.PageField.BACKGROUND -> page.copy(background = value)
                        com.blife_os.bisto.core.PageField.INK -> page.copy(ink = value)
                        com.blife_os.bisto.core.PageField.SIZE -> page.copy(fontSp = value?.toFloatOrNull())
                        com.blife_os.bisto.core.PageField.FONT -> page.copy(font = value)
                    }
                )
            }
            refreshPages(noteId)
        }
    }

    /** True when any of these pages chose its own value for this field. */
    fun hasCustomisation(pageIds: List<Long>, field: com.blife_os.bisto.core.PageField): Boolean =
        _pages.value.filter { it.id in pageIds }
            .any { field in com.blife_os.bisto.core.PageDefaults.overridden(overridesOf(it)) }

    private fun overridesOf(page: NotePageEntity) = com.blife_os.bisto.core.PageOverrides(
        paper = page.paper,
        background = page.background,
        ink = page.ink,
        fontSp = page.fontSp,
        font = page.font
    )

    private suspend fun renumber(pages: List<NotePageEntity>) {
        pages.forEachIndexed { index, page ->
            if (page.position != index) db.notePageDao().update(page.copy(position = index))
        }
    }

    /** How a new page of this tab opens; every page can still override it for itself. */
    val pageStyle = prefs.notesPage

    /** Which buttons the strip under the page shows in this tab; he chooses them himself. */
    val bar = prefs.notesBar

    fun setBar(actions: List<com.blife_os.bisto.core.EditorAction>) = prefs.setNotesBar(actions)

    fun updatePage(block: (com.blife_os.bisto.data.prefs.Preferences.PageStyle) -> com.blife_os.bisto.data.prefs.Preferences.PageStyle) =
        prefs.updateNotesPage(block)

    /** The paper every new page of this tab opens on; a single page can change it for itself. */
    fun setPagePaper(key: String) = prefs.updateNotesPage { it.copy(paper = key) }

    /** The lettering every new page of this tab opens with. */
    fun setPageFont(key: String) = prefs.updateNotesPage { it.copy(font = key) }

    val notes: StateFlow<List<NoteEntity>> = db.noteDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _editing = MutableStateFlow<NoteEntity?>(null)
    val editing: StateFlow<NoteEntity?> = _editing.asStateFlow()

    private var loadedId: Long = 0L

    fun create(onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val id = db.noteDao().insert(NoteEntity(title = ""))
            onCreated(id)
        }
    }

    fun load(noteId: Long) {
        if (loadedId == noteId) return
        loadedId = noteId
        viewModelScope.launch { _editing.value = db.noteDao().byId(noteId) }
    }

    fun edit(block: (NoteEntity) -> NoteEntity) {
        val note = _editing.value ?: return
        val next = block(note).copy(updatedAt = System.currentTimeMillis())
        _editing.value = next
        viewModelScope.launch { db.noteDao().update(next) }
    }

    /** Deletes everything that was selected, one row at a time so a single failure cannot stop it. */
    fun deleteMany(ids: List<Long>) {
        viewModelScope.launch {
            ids.forEach { id -> db.noteDao().byId(id)?.let { db.noteDao().delete(it) } }
        }
    }

    /** Gives one tag to every selected row, without dropping the tags they already carry. */
    fun tagMany(ids: List<Long>, tag: String) {
        viewModelScope.launch {
            ids.forEach { id ->
                db.noteDao().byId(id)?.let { row ->
                    db.noteDao().update(
                        row.copy(
                            tags = com.blife_os.bisto.core.Tags.add(row.tags, tag),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            }
        }
    }

    fun delete(onDone: () -> Unit) {
        val note = _editing.value ?: return
        viewModelScope.launch {
            db.noteDao().delete(note)
            _editing.value = null
            onDone()
        }
    }
}
