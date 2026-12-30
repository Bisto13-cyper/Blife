package com.blife_os.bisto.ui.ideas

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.blife_os.bisto.core.EditorAction
import com.blife_os.bisto.core.IdeaInterfaces
import com.blife_os.bisto.core.IdeaWorkflows
import com.blife_os.bisto.core.model.IdeaKind
import com.blife_os.bisto.core.RelatedItemsSource
import com.blife_os.bisto.core.model.IdeaStatus
import com.blife_os.bisto.core.model.Priority
import com.blife_os.bisto.data.prefs.Preferences
import com.blife_os.bisto.data.repository.IdeaRepository
import com.blife_os.bisto.data.relation.RelationRepository
import com.blife_os.bisto.work.ReminderScheduler
import com.blife_os.bisto.data.entity.IdeaEntity
import com.blife_os.bisto.data.entity.NotePageEntity
import com.blife_os.bisto.ui.notes.DocumentTabViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Ideas on the shared document engine ([DocumentTabViewModel] with ownerKind "idea").
 * Only idea-row metadata lives here; pages, blocks, autosave and history are shared with Notes.
 */
class IdeasTabViewModel(application: Application) :
    DocumentTabViewModel(application, NotePageEntity.OWNER_IDEA) {

    override val pageStyle: StateFlow<Preferences.PageStyle> = prefs.ideasPage
    override val bar: StateFlow<List<EditorAction>> = prefs.ideasBar
    override fun setBar(actions: List<EditorAction>) = prefs.setIdeasBar(actions)
    override fun updatePage(block: (Preferences.PageStyle) -> Preferences.PageStyle) =
        prefs.updateIdeasPage(block)
    override fun setPagePaper(key: String) = prefs.updateIdeasPage { it.copy(paper = key) }
    override fun setPageFont(key: String) = prefs.updateIdeasPage { it.copy(font = key) }

    override suspend fun documentBody(documentId: Long): String =
        db.ideaDao().byId(documentId)?.notes.orEmpty()

    override suspend fun writeTags(documentId: Long, tags: String) =
        db.ideaDao().setTags(documentId, tags, System.currentTimeMillis())

    override suspend fun readTags(documentId: Long): String? = db.ideaDao().byId(documentId)?.tags

    override suspend fun writeCoverIcon(documentId: Long, coverUri: String?, icon: String) {
        val now = System.currentTimeMillis()
        db.ideaDao().setCover(documentId, coverUri, now)
        db.ideaDao().setIcon(documentId, icon, now)
        _editing.value?.takeIf { it.id == documentId }?.let {
            _editing.value = it.copy(coverUri = coverUri, icon = icon, updatedAt = now)
        }
    }

    override suspend fun insertDocument(title: String, groupId: Long): Long {
        val position = (ideas.value.filter { it.groupId == groupId }
            .maxOfOrNull { it.position } ?: -1) + 1
        return db.ideaDao().insert(
            IdeaEntity(
                title = title, groupId = groupId, position = position,
                icon = prefs.ideasDefaultIcon.value,
                coverUri = prefs.ideasDefaultCover.value
            )
        )
    }

    private val ideaRepo = IdeaRepository(db) { prefs.protectedFilePaths() }

    /** Related items read through the shared source; Phase 7 backs it with relations. */
    val relatedSource: RelatedItemsSource = RelationRepository(db)

    /** Shelf layout (list/grid/board), remembered across visits. */
    val viewMode: StateFlow<Preferences.IdeasView> = prefs.ideasView

    fun setViewMode(mode: Preferences.IdeasView) = prefs.setIdeasView(mode)

    override fun onDocumentsDeleted(ids: List<Long>) {
        ids.forEach { ReminderScheduler.cancelIdeaReminder(getApplication(), it) }
        // Their to-do list configurations go with them, so deleted lists
        // leave no orphaned settings behind (or in backups). Read from
        // the loaded list now, before the rows themselves are deleted.
        ideas.value.filter { it.id in ids }.forEach {
            prefs.removeTodoListConfig(it.stableId)
        }
    }

    private fun applyReminder(ideaId: Long, decision: IdeaWorkflows.ReminderDecision) {
        ReminderScheduler.applyIdeaDecision(getApplication(), ideaId, decision)
    }

    val ideas: StateFlow<List<IdeaEntity>> = db.ideaDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _loaded = MutableStateFlow(false)
    /** False until the first list arrives, so the tab can say loading instead of empty. */
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    init {
        viewModelScope.launch { ideas.collect { _loaded.value = true } }
    }

    private val _editing = MutableStateFlow<IdeaEntity?>(null)
    val editing: StateFlow<IdeaEntity?> = _editing.asStateFlow()

    private var loadedId: Long = 0L

    fun create(groupId: Long = 0L, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            onCreated(
                ideaRepo.createFull(
                    groupId = groupId,
                    icon = prefs.ideasDefaultIcon.value,
                    coverUri = prefs.ideasDefaultCover.value
                )
            )
        }
    }

    /**
     * A to-do idea (kind TODO since Round 15): it opens in the dedicated task
     * interface with an empty list and the add field ready. Tasks are stored
     * as checklist lines on its page, exactly where the old seeded full-idea
     * to-do lists kept them, so backup/export/convert see the same data.
     */
    fun createTodo(groupId: Long = 0L, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val id = ideaRepo.createTodo(
                groupId = groupId,
                icon = prefs.ideasDefaultIcon.value,
                coverUri = prefs.ideasDefaultCover.value
            )
            // New lists use the current Todo defaults (spec §3.3): the list
            // keeps its own snapshot, so later default changes never
            // rewrite it. The reminder preset, when enabled, is armed once.
            val defaults = prefs.todoDefaults.value
            db.ideaDao().byId(id)?.let { idea ->
                prefs.setTodoListConfig(idea.stableId, defaults)
            }
            if (defaults.remindersEnabled) {
                val now = System.currentTimeMillis()
                val startOfToday = java.util.Calendar.getInstance().apply {
                    timeInMillis = now
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                    set(java.util.Calendar.MILLISECOND, 0)
                }.timeInMillis
                val at = com.blife_os.bisto.core.TodoDefaultsCodec.reminderAt(
                    defaults, now, startOfToday
                )
                if (at != null) applyReminder(id, ideaRepo.setReminder(id, at))
            }
            onCreated(id)
        }
    }

    /** Per-list Todo configurations, keyed by idea stable id (spec §3.3). */
    val todoLists = prefs.todoLists

    fun setTodoListConfig(stableId: String, config: com.blife_os.bisto.core.TodoDefaults) =
        prefs.setTodoListConfig(stableId, config)

    /**
     * Move an idea to the Done archive (spec §4): retained with content,
     * attachments and metadata; the reminder is cancelled by the decision.
     */
    fun moveToDone(ideaId: Long) {
        _editing.value?.takeIf { it.id == ideaId }?.let {
            _editing.value = it.copy(
                status = IdeaStatus.DONE,
                completedAt = System.currentTimeMillis(),
                statusBeforeDone = it.status.name,
                updatedAt = System.currentTimeMillis()
            )
        }
        viewModelScope.launch {
            applyReminder(ideaId, ideaRepo.moveToDone(ideaId))
        }
    }

    /** Restore an archived idea intact, to the status it was completed from. */
    fun restoreFromDone(ideaId: Long) {
        viewModelScope.launch {
            applyReminder(ideaId, ideaRepo.restoreFromDone(ideaId))
            db.ideaDao().byId(ideaId)?.let { fresh ->
                if (_editing.value?.id == ideaId) _editing.value = fresh
            }
        }
    }

    /** Permanently delete one idea by id (archive delete; confirmed by the caller). */
    fun deleteIdea(ideaId: Long, onDone: () -> Unit = {}) {
        flushNow()
        ReminderScheduler.cancelIdeaReminder(getApplication(), ideaId)
        runSave {
            val stableId = db.ideaDao().byId(ideaId)?.stableId
            val orphaned = blockRepo.deleteDocument(ownerKind, ideaId)
            deleteImageFiles(orphaned)
            if (stableId != null) prefs.removeTodoListConfig(stableId)
            if (_editing.value?.id == ideaId) {
                _editing.value = null
                loadedId = 0L
                documentLoadedId = 0L
                todoLoadedId = 0L
            }
            onDone()
        }
    }

    /**
     * One-line quick capture: one insert and done — no editor opens, no pages are made.
     * [onCaptured] gets the new id, or 0 when the text was blank.
     */
    fun captureOneLine(text: String, groupId: Long = 0L, onCaptured: (Long) -> Unit = {}) {
        viewModelScope.launch {
            onCaptured(
                ideaRepo.captureOneLine(
                    text, groupId,
                    icon = prefs.ideasDefaultIcon.value,
                    coverUri = prefs.ideasDefaultCover.value
                )
            )
        }
    }

    /**
     * Promote a one-line/to-do idea to a full idea in place: same id, same
     * everything. The override marker stops a legacy checklist-only body
     * from being guessed back into the to-do face (see IdeaInterfaces).
     */
    fun promote(ideaId: Long, onPromoted: (Long) -> Unit = {}) {
        _editing.value?.takeIf { it.id == ideaId }?.let {
            prefs.setIdeaFullOverride(it.stableId, true)
            _editing.value = it.copy(kind = IdeaKind.FULL, updatedAt = System.currentTimeMillis())
        }
        viewModelScope.launch {
            val idea = db.ideaDao().byId(ideaId)
            if (idea != null) prefs.setIdeaFullOverride(idea.stableId, true)
            ideaRepo.promote(ideaId)
            onPromoted(ideaId)
        }
    }

    /** Stable ids of legacy to-do ideas the owner promoted to full ideas. */
    val fullOverrides: StateFlow<Set<String>> = prefs.ideaFullOverrides

    fun setStatus(ideaId: Long, status: IdeaStatus) {
        _editing.value?.takeIf { it.id == ideaId }?.let {
            _editing.value = if (status == IdeaStatus.DONE) {
                it.copy(
                    status = status,
                    completedAt = System.currentTimeMillis(),
                    statusBeforeDone = it.status.name,
                    updatedAt = System.currentTimeMillis()
                )
            } else {
                it.copy(
                    status = status,
                    completedAt = null,
                    statusBeforeDone = "",
                    updatedAt = System.currentTimeMillis()
                )
            }
        }
        viewModelScope.launch {
            applyReminder(ideaId, ideaRepo.setStatus(ideaId, status))
        }
    }

    fun setPriority(ideaId: Long, priority: Priority) {
        _editing.value?.takeIf { it.id == ideaId }?.let {
            _editing.value = it.copy(priority = priority, updatedAt = System.currentTimeMillis())
        }
        viewModelScope.launch { ideaRepo.setPriority(ideaId, priority) }
    }

    /** Setting re-arms the reminder; null clears and cancels its work. */
    fun setReminder(ideaId: Long, atMillis: Long?) {
        _editing.value?.takeIf { it.id == ideaId }?.let {
            _editing.value = it.copy(
                reminderAt = atMillis,
                reminderFired = false,
                updatedAt = System.currentTimeMillis()
            )
        }
        viewModelScope.launch {
            applyReminder(ideaId, ideaRepo.setReminder(ideaId, atMillis))
        }
    }

    /**
     * Copy or move this idea into Notes. [onDone] gets the new note id; for a move the
     * idea is gone and its reminder work is cancelled.
     */
    fun convertToNote(
        ideaId: Long,
        mode: IdeaWorkflows.ConvertMode,
        onDone: (Long?) -> Unit
    ) {
        flushNow()
        runSave {
            val result = ideaRepo.convertToNote(ideaId, mode)
            if (result == null) {
                onDone(null)
            } else {
                val (noteId, decision) = result
                applyReminder(ideaId, decision)
                deleteImageFiles(ideaRepo.lastMoveOrphans)
                if (mode == IdeaWorkflows.ConvertMode.MOVE && _editing.value?.id == ideaId) {
                    _editing.value = null
                    loadedId = 0L
                }
                onDone(noteId)
            }
        }
    }

    /**
     * Loads the idea row only. Which face it opens with (one-line, to-do or
     * full page) is decided from the row; the document pages load only for
     * the full face, so opening a one-line idea never materialises pages.
     */
    fun load(ideaId: Long) {
        if (loadedId == ideaId && _editing.value?.id == ideaId) { reopenDocument(); return }
        loadedId = ideaId
        _todoPages.value = emptyList()
        todoLoadedId = 0L
        viewModelScope.launch { _editing.value = db.ideaDao().byId(ideaId) }
    }

    private var documentLoadedId: Long = 0L

    /** The full face: load pages/blocks through the shared document engine. */
    fun openFullDocument(ideaId: Long) {
        if (documentLoadedId == ideaId) { reopenDocument(); return }
        documentLoadedId = ideaId
        loadDocument(ideaId)
    }

    // ---------- one-line face ----------

    /** Saves the compact entry: first line is the title, any rest is the body. */
    fun saveOneLine(text: String) {
        val idea = _editing.value ?: return
        val (title, body) = IdeaInterfaces.splitOneLine(text)
        if (title.isEmpty()) return
        _editing.value = idea.copy(
            title = title, notes = body, updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            db.ideaDao().setTitle(idea.id, title, now)
            // A one-line idea that somehow has pages keeps them in step, so a
            // later promotion cannot resurrect the old body over this edit.
            if (blockRepo.pagesFor(ownerKind, idea.id).isEmpty()) {
                db.ideaDao().setBody(idea.id, body, now)
            } else {
                blockRepo.replaceBody(ownerKind, idea.id, body)
            }
        }
    }

    // ---------- to-do face ----------

    /** Page texts of the open to-do idea; rows derive from these in the UI. */
    private val _todoPages = MutableStateFlow<List<Pair<Long, String>>>(emptyList())
    val todoPages: StateFlow<List<Pair<Long, String>>> = _todoPages.asStateFlow()
    private var todoLoadedId: Long = 0L

    fun loadTodo(ideaId: Long) {
        if (todoLoadedId == ideaId) return
        todoLoadedId = ideaId
        viewModelScope.launch {
            val idea = db.ideaDao().byId(ideaId)
            val pages = blockRepo.ensureDocument(ownerKind, ideaId, idea?.notes.orEmpty())
            _todoPages.value = pages.map { it.id to it.text }
        }
    }

    /** First edit in the to-do face makes a legacy list's kind explicit. */
    private fun markTodoKind() {
        val idea = _editing.value ?: return
        if (idea.kind == IdeaKind.TODO) return
        prefs.setIdeaFullOverride(idea.stableId, false)
        _editing.value = idea.copy(kind = IdeaKind.TODO, updatedAt = System.currentTimeMillis())
        viewModelScope.launch { ideaRepo.setKind(idea.id, IdeaKind.TODO) }
    }

    private fun rewriteTodoPage(pageId: Long, newText: String) {
        _todoPages.value = _todoPages.value.map {
            if (it.first == pageId) pageId to newText else it
        }
        markTodoKind()
        runSave { blockRepo.rewrite(pageId, newText) }
    }

    fun toggleTodo(pageId: Long, lineIndex: Int) {
        val text = _todoPages.value.firstOrNull { it.first == pageId }?.second ?: return
        rewriteTodoPage(pageId, IdeaInterfaces.toggleTask(text, lineIndex))
    }

    fun setTodoText(pageId: Long, lineIndex: Int, text: String) {
        val page = _todoPages.value.firstOrNull { it.first == pageId }?.second ?: return
        rewriteTodoPage(pageId, IdeaInterfaces.setTaskText(page, lineIndex, text))
    }

    fun removeTodo(pageId: Long, lineIndex: Int) {
        val page = _todoPages.value.firstOrNull { it.first == pageId }?.second ?: return
        rewriteTodoPage(pageId, IdeaInterfaces.removeTask(page, lineIndex))
    }

    fun clearCompletedTodo() {
        _todoPages.value.forEach { (pageId, text) ->
            val next = IdeaInterfaces.clearCompleted(text)
            if (next != text) rewriteTodoPage(pageId, next)
        }
    }

    /** Adds a task to the last page (or the first, materialised, page). */
    fun addTodo(text: String) {
        if (text.isBlank()) return
        val idea = _editing.value ?: return
        val last = _todoPages.value.lastOrNull()
        if (last == null) {
            viewModelScope.launch {
                val pages = blockRepo.ensureDocument(ownerKind, idea.id, idea.notes)
                _todoPages.value = pages.map { it.id to it.text }
                addTodo(text)
            }
            return
        }
        rewriteTodoPage(last.first, IdeaInterfaces.appendTask(last.second, text))
    }

    fun setTitle(title: String) {
        val idea = _editing.value ?: return
        _editing.value = idea.copy(title = title, updatedAt = System.currentTimeMillis())
        viewModelScope.launch {
            db.ideaDao().setTitle(idea.id, title, System.currentTimeMillis())
        }
    }

    fun setTags(tags: String) {
        val idea = _editing.value ?: return
        _editing.value = idea.copy(tags = tags, updatedAt = System.currentTimeMillis())
        viewModelScope.launch { writeTags(idea.id, tags) }
    }

    fun setInkFont(ink: String, fontSp: Float) {
        val idea = _editing.value ?: return
        _editing.value = idea.copy(ink = ink, fontSp = fontSp, updatedAt = System.currentTimeMillis())
        viewModelScope.launch {
            db.ideaDao().setInkFont(idea.id, ink, fontSp, System.currentTimeMillis())
        }
    }

    /** Deletes the idea with its pages, blocks and unreferenced image files. */
    fun delete(onDone: () -> Unit) {
        val idea = _editing.value ?: return
        flushNow()
        ReminderScheduler.cancelIdeaReminder(getApplication(), idea.id)
        runSave {
            val orphaned = blockRepo.deleteDocument(ownerKind, idea.id)
            deleteImageFiles(orphaned)
            prefs.removeTodoListConfig(idea.stableId)
            _editing.value = null
            loadedId = 0L
            documentLoadedId = 0L
            todoLoadedId = 0L
            onDone()
        }
    }

}
