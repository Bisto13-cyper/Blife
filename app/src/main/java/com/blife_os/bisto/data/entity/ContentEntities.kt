package com.blife_os.bisto.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.blife_os.bisto.core.model.GoalStatus
import com.blife_os.bisto.core.model.IdeaKind
import com.blife_os.bisto.core.model.IdeaStatus
import com.blife_os.bisto.core.model.Priority
import com.blife_os.bisto.core.model.ProjectStatus
import java.time.LocalDate

@Entity(tableName = "projects", indices = [Index(value = ["stableId"], unique = true)])
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val status: ProjectStatus = ProjectStatus.ACTIVE,
    val targetDate: LocalDate? = null,
    val coverUri: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    /** Stable UUID identity (Phase 7): survives rename/export/import; Long id stays internal. */
    @ColumnInfo(defaultValue = "''") val stableId: String = com.blife_os.bisto.core.StableIds.newId()
)

/** Someone who works on a project: a name, what they do on it, and a face. */
@Entity(tableName = "project_members", indices = [Index("projectId")])
data class ProjectMemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long,
    val name: String,
    val role: String = "",
    val photoUri: String? = null,
    /** Set when this worker came from the people book; null for a name typed straight in. */
    val personId: Long? = null,
    val position: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * A person he knows, kept once and lent to as many projects as he likes: name, a line about them,
 * a face, a number, a note and a tag.
 */
@Entity(tableName = "people", indices = [Index(value = ["stableId"], unique = true)])
data class PersonEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val photoUri: String? = null,
    val phone: String = "",
    val note: String = "",
    val tag: String = "",
    /** More numbers, each as `label|value`, one per line. */
    val phones: String = "",
    /** Emails, each as `label|value`, one per line. */
    val emails: String = "",
    /** Links, each as `label|value`, one per line. */
    val links: String = "",
    /** The nickname he has for this person (اللقب), shown beside the name. */
    val nickname: String = "",
    /** Birthday as an ISO day (yyyy-MM-dd), empty when it is not known. */
    val birthday: String = "",
    /** The emoji clouds above the picture, one comma-separated string. */
    val clouds: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    /** Stable UUID identity (Phase 7): survives rename/export/import; Long id stays internal. */
    @ColumnInfo(defaultValue = "''") val stableId: String = com.blife_os.bisto.core.StableIds.newId()
)

/** One numbered step of a project, with the same four states a task checkbox has. */
@Entity(tableName = "project_steps", indices = [Index("projectId")])
data class ProjectStepEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long,
    val title: String,
    val state: String = "NONE",
    val position: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "notes", indices = [Index("projectId"), Index(value = ["stableId"], unique = true)])
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long? = null,
    val title: String,
    val bodyMarkdown: String = "",
    val pinned: Boolean = false,
    /** Empty means "follow the Notes tab default"; otherwise a [com.blife_os.bisto.core.TextInk] key. */
    val ink: String = "",
    /** Zero means "follow the Notes tab default". */
    val fontSp: Float = 0f,
    /** Comma-separated tags, the way they are stored on the row. */
    val tags: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    /** The note group this note lives in, or 0 for ungrouped. See DocumentGroupEntity. */
    @ColumnInfo(defaultValue = "0") val groupId: Long = 0L,
    /** Cover picture shown in listings: a content URI or an `images/…` app file, null for none. */
    val coverUri: String? = null,
    /** A short visual identifier (an emoji, usually), empty when he has not picked one. */
    @ColumnInfo(defaultValue = "''") val icon: String = "",
    /** Order among the documents of its group. */
    @ColumnInfo(defaultValue = "0") val position: Int = 0,
    /** Stable UUID identity (Phase 7): survives rename/export/import; Long id stays internal. */
    @ColumnInfo(defaultValue = "''") val stableId: String = com.blife_os.bisto.core.StableIds.newId()
)

@Entity(tableName = "quick_notes")
data class QuickNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val text: String,
    val convertedTo: String? = null,
    val archived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ideas", indices = [Index(value = ["stableId"], unique = true)])
data class IdeaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val status: IdeaStatus = IdeaStatus.IDEA,
    /** Empty means "follow the Ideas tab default"; otherwise a [com.blife_os.bisto.core.TextInk] key. */
    val ink: String = "",
    /** Zero means "follow the Ideas tab default". */
    val fontSp: Float = 0f,
    /** Comma-separated tags, the way they are stored on the row. */
    val tags: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    /** The idea group this idea lives in, or 0 for ungrouped. See DocumentGroupEntity. */
    @ColumnInfo(defaultValue = "0") val groupId: Long = 0L,
    /** Cover picture shown in listings: a content URI or an `images/…` app file, null for none. */
    val coverUri: String? = null,
    /** A short visual identifier (an emoji, usually), empty when he has not picked one. */
    @ColumnInfo(defaultValue = "''") val icon: String = "",
    /** Order among the documents of its group. */
    @ColumnInfo(defaultValue = "0") val position: Int = 0,
    /** How much it matters, shown and filterable on the shelf. */
    @ColumnInfo(defaultValue = "'NORMAL'") val priority: Priority = Priority.NORMAL,
    /** One-line capture or a full document page; promoting changes only this. */
    @ColumnInfo(defaultValue = "'FULL'") val kind: IdeaKind = IdeaKind.FULL,
    /** When to remind about this idea, epoch millis; null for no reminder. */
    val reminderAt: Long? = null,
    /** True once the reminder has been shown; editing the reminder re-arms it. */
    @ColumnInfo(defaultValue = "0") val reminderFired: Boolean = false,
    /** Stable UUID identity (Phase 7): survives rename/export/import; Long id stays internal. */
    @ColumnInfo(defaultValue = "''") val stableId: String = com.blife_os.bisto.core.StableIds.newId(),
    /** When the idea was moved to the Done archive; null while active. */
    val completedAt: Long? = null,
    /** The status held before Done, so restoring returns the idea there. */
    @ColumnInfo(defaultValue = "''") val statusBeforeDone: String = ""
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
