package com.blife_os.bisto.ui.people

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.core.DebtDirection
import com.blife_os.bisto.data.entity.DebtEntity
import com.blife_os.bisto.data.entity.PersonEntity
import com.blife_os.bisto.data.entity.ProjectEntity
import com.blife_os.bisto.data.entity.ProjectMemberEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PeopleViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as BlifeApplication).notesRepository
    private val side = (application as BlifeApplication).sideRepository

    val people: StateFlow<List<PersonEntity>> = repository.observePeople()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val projects: StateFlow<List<ProjectEntity>> = repository.observeProjects()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val members: StateFlow<List<ProjectMemberEntity>> = repository.observeAllMembers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Saves the whole profile: the plain fields and the lists of numbers, emails and links. */
    fun save(existing: PersonEntity?, draft: PersonEntity) {
        viewModelScope.launch {
            val clean = draft.copy(
                name = draft.name.trim(),
                description = draft.description.trim(),
                phone = draft.phone.trim(),
                note = draft.note.trim(),
                tag = draft.tag.trim(),
                phones = draft.phones.trim(),
                emails = draft.emails.trim(),
                links = draft.links.trim()
            )
            if (existing == null) {
                repository.addPerson(clean)
            } else {
                repository.updatePerson(existing.copy(
                    name = clean.name,
                    description = clean.description,
                    photoUri = clean.photoUri,
                    phone = clean.phone,
                    note = clean.note,
                    tag = clean.tag,
                    phones = clean.phones,
                    emails = clean.emails,
                    links = clean.links,
                    updatedAt = System.currentTimeMillis()
                ))
            }
        }
    }

    fun delete(person: PersonEntity) {
        viewModelScope.launch { repository.deletePerson(person) }
    }

    fun addToProject(person: PersonEntity, projectId: Long) {
        viewModelScope.launch { repository.addPersonToProject(projectId, person) }
    }

    val debts: StateFlow<List<DebtEntity>> = side.observeDebts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addDebt(person: PersonEntity, amountMinor: Long, direction: DebtDirection) {
        viewModelScope.launch {
            side.addDebt(person.id, person.name, amountMinor, direction, "")
        }
    }
}
