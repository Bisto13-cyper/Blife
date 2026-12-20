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

    fun save(existing: PersonEntity?, name: String, description: String, photo: String?, phone: String, note: String, tag: String) {
        viewModelScope.launch {
            if (existing == null) {
                repository.addPerson(name, description, photo, phone, note, tag)
            } else {
                repository.updatePerson(
                    existing.copy(
                        name = name.trim(),
                        description = description.trim(),
                        photoUri = photo,
                        phone = phone.trim(),
                        note = note.trim(),
                        tag = tag.trim()
                    )
                )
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
