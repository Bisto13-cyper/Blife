package com.blife_os.bisto.ui.ideas

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.data.entity.IdeaEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class IdeasTabViewModel(application: Application) : AndroidViewModel(application) {

    private val db = (application as BlifeApplication).database
    private val prefs = (application as BlifeApplication).preferences

    /** How a new page of this tab opens; every page can still override it for itself. */
    val pageStyle = prefs.ideasPage

    /** The paper every new page of this tab opens on; a single page can change it for itself. */
    fun setPagePaper(key: String) = prefs.updateIdeasPage { it.copy(paper = key) }

    /** The lettering every new page of this tab opens with. */
    fun setPageFont(key: String) = prefs.updateIdeasPage { it.copy(font = key) }

    val ideas: StateFlow<List<IdeaEntity>> = db.ideaDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _editing = MutableStateFlow<IdeaEntity?>(null)
    val editing: StateFlow<IdeaEntity?> = _editing.asStateFlow()

    private var loadedId: Long = 0L

    fun create(onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val id = db.ideaDao().insert(IdeaEntity(title = ""))
            onCreated(id)
        }
    }

    fun load(ideaId: Long) {
        if (loadedId == ideaId) return
        loadedId = ideaId
        viewModelScope.launch {
            _editing.value = db.ideaDao().listAll().firstOrNull { it.id == ideaId }
        }
    }

    fun edit(block: (IdeaEntity) -> IdeaEntity) {
        val idea = _editing.value ?: return
        val next = block(idea).copy(updatedAt = System.currentTimeMillis())
        _editing.value = next
        viewModelScope.launch { db.ideaDao().update(next) }
    }

    fun delete(onDone: () -> Unit) {
        val idea = _editing.value ?: return
        viewModelScope.launch {
            db.ideaDao().delete(idea)
            _editing.value = null
            onDone()
        }
    }
}
