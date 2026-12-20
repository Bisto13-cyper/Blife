package com.blife_os.bisto.data.repository

import androidx.room.withTransaction
import com.blife_os.bisto.core.model.Priority
import com.blife_os.bisto.core.model.ProjectStatus
import com.blife_os.bisto.core.model.TaskKind
import com.blife_os.bisto.core.model.TaskStatus
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.entity.NoteEntity
import com.blife_os.bisto.data.entity.ProjectEntity
import com.blife_os.bisto.data.entity.ProjectMemberEntity
import com.blife_os.bisto.data.entity.QuickNoteEntity
import com.blife_os.bisto.data.entity.TaskEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Capture, the inbox, and the projects with their Markdown notes. */
class NotesRepository(private val db: BlifeDatabase) {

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

    suspend fun deleteProject(project: ProjectEntity) = projects.delete(project)

    suspend fun addNote(projectId: Long, title: String, body: String): Long {
        val cleanTitle = title.trim().ifEmpty { body.trim().lines().firstOrNull()?.take(80).orEmpty() }
        if (cleanTitle.isBlank()) return 0L
        return notes.insert(NoteEntity(projectId = projectId, title = cleanTitle, bodyMarkdown = body))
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

    suspend fun note(id: Long): NoteEntity? = notes.byId(id)

    suspend fun updateNote(note: NoteEntity) = notes.update(note)

    suspend fun deleteNote(note: NoteEntity) = notes.delete(note)
}
