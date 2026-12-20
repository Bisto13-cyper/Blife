package com.blife_os.bisto.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.blife_os.bisto.core.model.GoalStatus
import com.blife_os.bisto.core.model.IdeaStatus
import com.blife_os.bisto.core.model.ProjectStatus
import java.time.LocalDate

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val status: ProjectStatus = ProjectStatus.ACTIVE,
    val targetDate: LocalDate? = null,
    val coverUri: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/** Someone who works on a project: a name, what they do on it, and a face. */
@Entity(tableName = "project_members", indices = [Index("projectId")])
data class ProjectMemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long,
    val name: String,
    val role: String = "",
    val photoUri: String? = null,
    val position: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "notes", indices = [Index("projectId")])
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long? = null,
    val title: String,
    val bodyMarkdown: String = "",
    val pinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "quick_notes")
data class QuickNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val text: String,
    val convertedTo: String? = null,
    val archived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ideas")
data class IdeaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val status: IdeaStatus = IdeaStatus.IDEA,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val status: GoalStatus = GoalStatus.OPEN,
    val targetDate: LocalDate? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "milestones", indices = [Index("goalId")])
data class MilestoneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val goalId: Long,
    val title: String,
    val done: Boolean = false,
    val dueDate: LocalDate? = null,
    val position: Int = 0
)
