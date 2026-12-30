package com.blife_os.bisto.data.repository

import androidx.room.withTransaction
import com.blife_os.bisto.core.model.Priority
import com.blife_os.bisto.core.model.ProjectStatus
import com.blife_os.bisto.core.model.TaskKind
import com.blife_os.bisto.core.model.TaskStatus
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.entity.NoteEntity
import com.blife_os.bisto.data.entity.ProjectEntity
import com.blife_os.bisto.data.entity.PersonEntity
import com.blife_os.bisto.data.entity.PersonTagEntity
import com.blife_os.bisto.data.entity.PersonTagRow
import com.blife_os.bisto.data.entity.RelationTagEntity
import com.blife_os.bisto.data.entity.ProjectMemberEntity
import com.blife_os.bisto.data.entity.ProjectStepEntity
import com.blife_os.bisto.data.entity.QuickNoteEntity
import com.blife_os.bisto.data.entity.TaskEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Capture, the inbox, and the projects with their Markdown notes. */
class NotesRepository(
    private val db: BlifeDatabase,
    /** Settings-held file paths deletion must never take; see [FileDeletionGuard]. */
    private val protectedPaths: () -> Set<String>
) {

    private val quickNotes = db.quickNoteDao()
    private val projects = db.projectDao()
    private val notes = db.noteDao()
    private val tasks = db.taskDao()

    fun observeInbox(): Flow<List<QuickNoteEntity>> = quickNotes.observeInbox()

    fun observeProjects(): Flow<List<ProjectEntity>> = projects.observeAll()

    fun observeNotes(projectId: Long): Flow<List<NoteEntity>> = notes.observeForProject(projectId)

    suspend fun capture(text: String): Long {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return 0L
        return quickNotes.insert(QuickNoteEntity(text = trimmed))
    }

    suspend fun deleteQuickNote(note: QuickNoteEntity) = quickNotes.delete(note)

    /** Quick note -> idea (Phase 3), idempotent: a second tap returns the same idea. */
    suspend fun quickNoteToIdea(note: QuickNoteEntity): Long =
        IdeaRepository(db, protectedPaths).quickNoteToIdea(note)

    suspend fun quickNoteToTask(note: QuickNoteEntity): Long = db.withTransaction {
        val lines = note.text.trim().lines()
        val title = lines.first().take(120)
        val rest = lines.drop(1).joinToString("\n").trim()
        val id = tasks.insert(
            TaskEntity(
                title = title,
                notes = rest,
                date = LocalDate.now(),
                priority = Priority.NORMAL,
                status = TaskStatus.TODO,
                kind = TaskKind.TASK
            )
        )
        quickNotes.update(note.copy(convertedTo = "task:$id"))
        id
    }

    suspend fun quickNoteToProject(note: QuickNoteEntity): Long = db.withTransaction {
        val lines = note.text.trim().lines()
        val name = lines.first().take(120)
        val rest = lines.drop(1).joinToString("\n").trim()
        val id = projects.insert(
            ProjectEntity(
                name = name,
                description = rest,
                status = ProjectStatus.ACTIVE
            )
        )
        quickNotes.update(note.copy(convertedTo = "project:$id"))
        id
    }

    suspend fun createProject(name: String, description: String, status: ProjectStatus): Long {
        if (name.isBlank()) return 0L
        return projects.insert(ProjectEntity(name = name.trim(), description = description.trim(), status = status))
    }

    suspend fun project(id: Long): ProjectEntity? = projects.byId(id)

    suspend fun updateProject(project: ProjectEntity) = projects.update(project)

    suspend fun deleteProject(project: ProjectEntity) {
        db.withTransaction {
            projects.delete(project)
            db.relationDao().deleteForEntity("project", project.stableId)
        }
    }

    suspend fun addNote(projectId: Long, title: String, body: String): Long {
        val cleanTitle = title.trim().ifEmpty { body.trim().lines().firstOrNull()?.take(80).orEmpty() }
        if (cleanTitle.isBlank()) return 0L
        val id = notes.insert(NoteEntity(projectId = projectId, title = cleanTitle, bodyMarkdown = body))
        // Pages/blocks from the start, so the editor and the project dialog read the same truth.
        NoteBlockRepository(db, protectedPaths).ensureDocument(
            com.blife_os.bisto.data.entity.NotePageEntity.OWNER_NOTE, id, body
        )
        return id
    }

    fun observeMembers(projectId: Long): Flow<List<ProjectMemberEntity>> =
        db.projectMemberDao().observeForProject(projectId)

    fun observeProjectTasks(projectId: Long): Flow<List<TaskEntity>> = tasks.observeForProject(projectId)

    suspend fun addMember(projectId: Long, name: String, role: String, photoUri: String?): Long {
        if (name.isBlank()) return 0L
        val position = db.projectMemberDao().listAll().count { it.projectId == projectId }
        return db.projectMemberDao().insert(
            ProjectMemberEntity(projectId = projectId, name = name.trim(), role = role.trim(), photoUri = photoUri, position = position)
        )
    }

    suspend fun updateMember(member: ProjectMemberEntity) = db.projectMemberDao().update(member)

    suspend fun deleteMember(member: ProjectMemberEntity) = db.projectMemberDao().delete(member)

    suspend fun setProjectCover(project: ProjectEntity, uri: String?) =
        projects.update(project.copy(coverUri = uri, updatedAt = System.currentTimeMillis()))

    suspend fun setTaskPhoto(task: TaskEntity, uri: String?) =
        tasks.update(task.copy(photoUri = uri, updatedAt = System.currentTimeMillis()))

    // --- the people book ---

    fun observePeople(): Flow<List<PersonEntity>> = db.personDao().observeAll()

    /** One person, kept live, so their screen follows a save without going back to the list. */
    fun observePerson(personId: Long): Flow<PersonEntity?> = db.personDao().observeOne(personId)

    suspend fun person(personId: Long): PersonEntity? = db.personDao().find(personId)

    // --- relationship tags ---

    fun observeTags(): Flow<List<RelationTagEntity>> = db.relationTagDao().observeAll()

    fun observeAllPersonTags(): Flow<List<PersonTagRow>> = db.personTagDao().observeAll()

    fun observePersonTags(personId: Long): Flow<List<PersonTagRow>> = db.personTagDao().observeForPerson(personId)

    suspend fun tagsOf(personId: Long): List<RelationTagEntity> = db.personTagDao().tagsOf(personId)

    suspend fun addTag(name: String, colour: String): Long {
        val clean = name.trim()
        if (clean.isEmpty()) return 0L
        val existing = db.relationTagDao().listAll()
        if (existing.any { it.name.equals(clean, ignoreCase = true) }) return 0L
        return db.relationTagDao().insert(
            RelationTagEntity(name = clean, colour = colour, sortOrder = existing.size)
        )
    }

    suspend fun updateTag(tag: RelationTagEntity) = db.relationTagDao().update(tag)

    /** Deleting a tag takes it off everyone; the people themselves are untouched. */
    suspend fun deleteTag(tag: RelationTagEntity) {
        db.personTagDao().clearForTag(tag.id)
        db.relationTagDao().delete(tag)
    }

    suspend fun setPersonTags(personId: Long, tagIds: List<Long>) {
        db.personTagDao().clearForPerson(personId)
        tagIds.distinct().forEach { tagId -> db.personTagDao().insert(PersonTagEntity(personId, tagId)) }
    }

    suspend fun addPersonTag(personId: Long, tagId: Long) =
        db.personTagDao().insert(PersonTagEntity(personId, tagId))

    suspend fun removePersonTag(personId: Long, tagId: Long) = db.personTagDao().remove(personId, tagId)

    suspend fun addPerson(name: String, description: String, photoUri: String?, phone: String, note: String, tag: String): Long =
        addPerson(
            PersonEntity(
                name = name,
                description = description,
                photoUri = photoUri,
                phone = phone,
                note = note,
                tag = tag
            )
        )

    suspend fun addPerson(draft: PersonEntity): Long {
        if (draft.name.isBlank()) return 0L
        return db.personDao().insert(
            draft.copy(
                id = 0L,
                name = draft.name.trim(),
                description = draft.description.trim(),
                phone = draft.phone.trim(),
                note = draft.note.trim(),
                tag = draft.tag.trim(),
                phones = draft.phones.trim(),
                emails = draft.emails.trim(),
                links = draft.links.trim()
            )
        )
    }

    suspend fun updatePerson(person: PersonEntity) =
        db.personDao().update(person.copy(updatedAt = System.currentTimeMillis()))

    suspend fun deletePerson(person: PersonEntity) {
        db.withTransaction {
            db.personDao().delete(person)
            db.relationDao().deleteForEntity("person", person.stableId)
        }
    }

    fun observeAllMembers(): Flow<List<ProjectMemberEntity>> = db.projectMemberDao().observeAllMembers()

    /** Puts a person from the book on a project, carrying their name and face across. */
    suspend fun addPersonToProject(projectId: Long, person: PersonEntity): Long {
        val position = db.projectMemberDao().listAll().count { it.projectId == projectId }
        return db.projectMemberDao().insert(
            ProjectMemberEntity(
                projectId = projectId,
                name = person.name,
                role = person.tag,
                photoUri = person.photoUri,
                personId = person.id,
                position = position
            )
        )
    }

    // --- the numbered steps of a project ---

    fun observeSteps(projectId: Long): Flow<List<ProjectStepEntity>> =
        db.projectStepDao().observeForProject(projectId)

    suspend fun addStep(projectId: Long, title: String): Long {
        if (title.isBlank()) return 0L
        val position = db.projectStepDao().listAll().count { it.projectId == projectId }
        return db.projectStepDao().insert(
            ProjectStepEntity(projectId = projectId, title = title.trim(), position = position)
        )
    }

    suspend fun updateStep(step: ProjectStepEntity) = db.projectStepDao().update(step)

    suspend fun deleteStep(step: ProjectStepEntity) = db.projectStepDao().delete(step)

    suspend fun note(id: Long): NoteEntity? = notes.byId(id)

    /**
     * Project-note editing goes through pages/blocks, never only the derived body column:
     * writing the body alone was ignored by the editor and overwritten by the next sync.
     */
    suspend fun updateNote(note: NoteEntity) {
        db.withTransaction {
            notes.setTitle(note.id, note.title, System.currentTimeMillis())
            NoteBlockRepository(db, protectedPaths).replaceBody(
                com.blife_os.bisto.data.entity.NotePageEntity.OWNER_NOTE,
                note.id,
                note.bodyMarkdown
            )
        }
    }

    /** Deletes the note with pages/blocks; returns unreferenced image files for the caller. */
    suspend fun deleteNote(note: NoteEntity): Set<String> =
        NoteBlockRepository(db, protectedPaths).deleteDocument(
            com.blife_os.bisto.data.entity.NotePageEntity.OWNER_NOTE, note.id
        )
}
