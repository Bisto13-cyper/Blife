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
