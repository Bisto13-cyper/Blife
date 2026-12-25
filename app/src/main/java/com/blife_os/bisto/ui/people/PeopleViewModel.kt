package com.blife_os.bisto.ui.people

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.core.DebtDirection
import com.blife_os.bisto.data.entity.DebtEntity
import com.blife_os.bisto.data.entity.PersonEntity
import com.blife_os.bisto.data.entity.PersonTagRow
import com.blife_os.bisto.data.entity.ProjectEntity
import com.blife_os.bisto.data.entity.ProjectMemberEntity
import com.blife_os.bisto.data.entity.RelationTagEntity
import com.blife_os.bisto.ui.profile.ProfileDraft
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PeopleViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as BlifeApplication).notesRepository
    private val side = (application as BlifeApplication).sideRepository
    private val roadmap = (application as BlifeApplication).roadmapRepository

    val people: StateFlow<List<PersonEntity>> = repository.observePeople()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val projects: StateFlow<List<ProjectEntity>> = repository.observeProjects()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val members: StateFlow<List<ProjectMemberEntity>> = repository.observeAllMembers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val debts: StateFlow<List<DebtEntity>> = side.observeDebts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val tags: StateFlow<List<RelationTagEntity>> = repository.observeTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Every tag on every person, so the list can draw them without a query per row. */
    val personTags: StateFlow<List<PersonTagRow>> = repository.observeAllPersonTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun person(personId: Long): Flow<PersonEntity?> = repository.observePerson(personId)

    /** The roadmaps a person is linked to, and every roadmap, so their profile can name them. */
    val roadmapLinks: StateFlow<List<com.blife_os.bisto.data.entity.RoadmapPersonEntity>> =
        roadmap.observeLinks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val roadmaps: StateFlow<List<com.blife_os.bisto.data.entity.RoadmapEntity>> =
        roadmap.observeRoadmaps().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun tagsOf(personId: Long): Flow<List<PersonTagRow>> = repository.observePersonTags(personId)

    // --- relationship tags ---

    fun addTag(name: String, colour: String) {
        viewModelScope.launch { repository.addTag(name, colour) }
    }

    fun updateTag(tag: RelationTagEntity) {
        viewModelScope.launch { repository.updateTag(tag) }
    }

    fun deleteTag(tag: RelationTagEntity) {
        viewModelScope.launch { repository.deleteTag(tag) }
    }

    fun setTags(personId: Long, tagIds: List<Long>) {
        viewModelScope.launch { repository.setPersonTags(personId, tagIds) }
    }

    // --- the person ---

    /** Saves a person from the page's draft; returns the row it wrote, so a new one can be opened. */
    fun save(existing: PersonEntity?, draft: ProfileDraft, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val clean = draft.clean()
            if (existing == null) {
                val id = repository.addPerson(
                    PersonEntity(
                        name = clean.name,
                        description = clean.description,
                        photoUri = clean.photo,
                        nickname = clean.nickname,
                        birthday = clean.birthday,
                        clouds = clean.clouds,
                        phones = clean.phones,
                        emails = clean.emails,
                        links = clean.links
                    )
                )
                onSaved(id)
            } else {
                repository.updatePerson(
                    existing.copy(
                        name = clean.name,
                        description = clean.description,
                        photoUri = clean.photo,
                        nickname = clean.nickname,
                        birthday = clean.birthday,
                        clouds = clean.clouds,
                        phones = clean.phones,
                        emails = clean.emails,
                        links = clean.links,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                onSaved(existing.id)
            }
        }
    }

    fun delete(person: PersonEntity) {
        viewModelScope.launch { repository.deletePerson(person) }
    }

    fun addToProject(person: PersonEntity, projectId: Long) {
        viewModelScope.launch { repository.addPersonToProject(projectId, person) }
    }

    fun addDebt(person: PersonEntity, amountMinor: Long, direction: DebtDirection) {
        viewModelScope.launch {
            side.addDebt(person.id, person.name, amountMinor, direction, "")
        }
    }
}

/** The draft with the stray spaces taken off, ready to be written to the people table. */
fun ProfileDraft.clean(): ProfileDraft = copy(
    name = name.trim(),
    nickname = nickname.trim(),
    birthday = birthday.trim(),
    description = description.trim(),
    clouds = com.blife_os.bisto.core.Clouds.format(com.blife_os.bisto.core.Clouds.parse(clouds)),
    phones = phones.trim(),
    emails = emails.trim(),
    links = links.trim()
)
