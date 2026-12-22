package com.blife_os.bisto.ui.notes

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blife_os.bisto.BlifeApplication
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

    /** How a new page of this tab opens; every page can still override it for itself. */
    val pageStyle = prefs.notesPage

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

    fun delete(onDone: () -> Unit) {
        val note = _editing.value ?: return
        viewModelScope.launch {
            db.noteDao().delete(note)
            _editing.value = null
            onDone()
        }
    }
}
