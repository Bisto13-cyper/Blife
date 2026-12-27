package com.blife_os.bisto.ui.ideas

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.blife_os.bisto.core.EditorAction
import com.blife_os.bisto.core.IdeaWorkflows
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
        return db.ideaDao().insert(IdeaEntity(title = title, groupId = groupId, position = position))
    }

    private val ideaRepo = IdeaRepository(db)

    /** Related items read through the shared source; Phase 7 backs it with relations. */
    val relatedSource: RelatedItemsSource = RelationRepository(db)

    /** Shelf layout (list/grid/board), remembered across visits. */
    val viewMode: StateFlow<Preferences.IdeasView> = prefs.ideasView

    fun setViewMode(mode: Preferences.IdeasView) = prefs.setIdeasView(mode)

    override fun onDocumentsDeleted(ids: List<Long>) {
        ids.forEach { ReminderScheduler.cancelIdeaReminder(getApplication(), it) }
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
            onCreated(ideaRepo.createFull(groupId = groupId))
        }
    }

    /**
     * A to-do list idea: a full idea whose first page is seeded with empty checklist
     * blocks, ready to type into and tick off. Each "- [ ] " line is separated by a
     * blank line, so [com.blife_os.bisto.core.BlockSplit] cuts it into its own CHECK
     * block; the trailing space keeps the line a checklist line once words follow it.
     * Seeding goes through the block repository's page import, so blocks, page text and
     * the derived idea body are written in one transaction like any other document.
     */
    fun createTodo(groupId: Long = 0L, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val id = ideaRepo.createFull(groupId = groupId)
            blockRepo.importPages(ownerKind, id, listOf(TODO_SEED))
            onCreated(id)
        }
    }

    /**
     * One-line quick capture: one insert and done — no editor opens, no pages are made.
     * [onCaptured] gets the new id, or 0 when the text was blank.
     */
    fun captureOneLine(text: String, groupId: Long = 0L, onCaptured: (Long) -> Unit = {}) {
        viewModelScope.launch {
            onCaptured(ideaRepo.captureOneLine(text, groupId))
        }
    }

    /** Promote a one-line idea in place, then open it: same id, same everything. */
    fun promote(ideaId: Long, onPromoted: (Long) -> Unit) {
        viewModelScope.launch {
            ideaRepo.promote(ideaId)
            onPromoted(ideaId)
        }
    }

    fun setStatus(ideaId: Long, status: IdeaStatus) {
        _editing.value?.takeIf { it.id == ideaId }?.let {
            _editing.value = it.copy(status = status, updatedAt = System.currentTimeMillis())
        }
        viewModelScope.launch {
            applyReminder(ideaId, ideaRepo.setStatus(ideaId, status))
        }
    }

    fun cycleStatus(ideaId: Long) {
        viewModelScope.launch {
            val decision = ideaRepo.cycleStatus(ideaId)
            applyReminder(ideaId, decision)
            _editing.value?.takeIf { it.id == ideaId }?.let {
                _editing.value = db.ideaDao().byId(ideaId)
            }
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

    fun load(ideaId: Long) {
        if (loadedId == ideaId && _editing.value?.id == ideaId) { reopenDocument(); return }
        loadedId = ideaId
        viewModelScope.launch { _editing.value = db.ideaDao().byId(ideaId) }
        loadDocument(ideaId)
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
            _editing.value = null
            loadedId = 0L
            onDone()
        }
    }

    companion object {
        /** Three empty checklist blocks: type in one, tick it, move to the next. */
        const val TODO_SEED: String = "- [ ] \n\n- [ ] \n\n- [ ] "
    }
}
