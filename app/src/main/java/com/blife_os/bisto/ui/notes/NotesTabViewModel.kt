package com.blife_os.bisto.ui.notes

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.blife_os.bisto.core.EditorAction
import com.blife_os.bisto.data.entity.NoteEntity
import com.blife_os.bisto.data.entity.NotePageEntity
import com.blife_os.bisto.data.prefs.Preferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Notes on the shared document engine ([DocumentTabViewModel] with ownerKind "note").
 * Only note-row metadata lives here; pages, blocks, autosave and history are shared with Ideas.
 * Metadata writes are column-scoped so they can never revert the derived body, or vice versa.
 */
class NotesTabViewModel(application: Application) :
    DocumentTabViewModel(application, NotePageEntity.OWNER_NOTE) {

    override val pageStyle: StateFlow<Preferences.PageStyle> = prefs.notesPage
    override val bar: StateFlow<List<EditorAction>> = prefs.notesBar
    override fun setBar(actions: List<EditorAction>) = prefs.setNotesBar(actions)
    override fun updatePage(block: (Preferences.PageStyle) -> Preferences.PageStyle) =
        prefs.updateNotesPage(block)
    override fun setPagePaper(key: String) = prefs.updateNotesPage { it.copy(paper = key) }
    override fun setPageFont(key: String) = prefs.updateNotesPage { it.copy(font = key) }

    override suspend fun documentBody(documentId: Long): String =
        db.noteDao().byId(documentId)?.bodyMarkdown.orEmpty()

    override suspend fun writeTags(documentId: Long, tags: String) =
        db.noteDao().setTags(documentId, tags, System.currentTimeMillis())

    override suspend fun readTags(documentId: Long): String? = db.noteDao().byId(documentId)?.tags

    override suspend fun writeCoverIcon(documentId: Long, coverUri: String?, icon: String) {
        val now = System.currentTimeMillis()
        db.noteDao().setCover(documentId, coverUri, now)
        db.noteDao().setIcon(documentId, icon, now)
        _editing.value?.takeIf { it.id == documentId }?.let {
            _editing.value = it.copy(coverUri = coverUri, icon = icon, updatedAt = now)
        }
    }

    override suspend fun insertDocument(title: String, groupId: Long): Long {
        val position = (notes.value.filter { it.groupId == groupId }
            .maxOfOrNull { it.position } ?: -1) + 1
        return db.noteDao().insert(
            NoteEntity(
                title = title, groupId = groupId, position = position,
                icon = prefs.defaultIcon.value,
                coverUri = prefs.defaultCover.value
            )
        )
    }

    val notes: StateFlow<List<NoteEntity>> = db.noteDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _loaded = MutableStateFlow(false)
    /** False until the first list arrives, so the tab can say loading instead of empty. */
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    init {
        viewModelScope.launch { notes.collect { _loaded.value = true } }
    }

    private val _editing = MutableStateFlow<NoteEntity?>(null)
    val editing: StateFlow<NoteEntity?> = _editing.asStateFlow()

    private var loadedId: Long = 0L

    fun create(groupId: Long = 0L, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            onCreated(insertDocument("", groupId))
        }
    }

    fun load(noteId: Long) {
        if (loadedId == noteId && _editing.value?.id == noteId) { reopenDocument(); return }
        loadedId = noteId
        viewModelScope.launch { _editing.value = db.noteDao().byId(noteId) }
        loadDocument(noteId)
    }

    fun setTitle(title: String) {
        val note = _editing.value ?: return
        _editing.value = note.copy(title = title, updatedAt = System.currentTimeMillis())
        viewModelScope.launch {
            db.noteDao().setTitle(note.id, title, System.currentTimeMillis())
        }
    }

    fun setTags(tags: String) {
        val note = _editing.value ?: return
        _editing.value = note.copy(tags = tags, updatedAt = System.currentTimeMillis())
        viewModelScope.launch { writeTags(note.id, tags) }
    }

    fun setPinned(pinned: Boolean) {
        val note = _editing.value ?: return
        _editing.value = note.copy(pinned = pinned, updatedAt = System.currentTimeMillis())
        viewModelScope.launch {
            db.noteDao().setPinned(note.id, pinned, System.currentTimeMillis())
        }
    }

    fun setInkFont(ink: String, fontSp: Float) {
        val note = _editing.value ?: return
        _editing.value = note.copy(ink = ink, fontSp = fontSp, updatedAt = System.currentTimeMillis())
        viewModelScope.launch {
            db.noteDao().setInkFont(note.id, ink, fontSp, System.currentTimeMillis())
        }
    }

    /** Deletes the note with its pages, blocks and unreferenced image files. */
    fun delete(onDone: () -> Unit) {
        val note = _editing.value ?: return
        flushNow()
        runSave {
            val orphaned = blockRepo.deleteDocument(ownerKind, note.id)
            deleteImageFiles(orphaned)
            _editing.value = null
            loadedId = 0L
            onDone()
        }
    }
}
