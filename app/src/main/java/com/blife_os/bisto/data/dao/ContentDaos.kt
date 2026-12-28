package com.blife_os.bisto.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.blife_os.bisto.data.entity.GoalEntity
import com.blife_os.bisto.data.entity.IdeaEntity
import com.blife_os.bisto.data.entity.MilestoneEntity
import com.blife_os.bisto.data.entity.NoteEntity
import com.blife_os.bisto.data.entity.ProjectEntity
import com.blife_os.bisto.data.entity.PersonEntity
import com.blife_os.bisto.data.entity.ProjectMemberEntity
import com.blife_os.bisto.data.entity.ProjectStepEntity
import com.blife_os.bisto.core.model.IdeaKind
import com.blife_os.bisto.core.model.IdeaStatus
import com.blife_os.bisto.core.model.Priority
import com.blife_os.bisto.data.entity.QuickNoteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {

    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun byId(id: Long): ProjectEntity?

    @Query("SELECT * FROM projects WHERE stableId = :stableId")
    suspend fun byStableId(stableId: String): ProjectEntity?

    @Query("SELECT * FROM projects WHERE stableId = :stableId")
    fun observeByStableId(stableId: String): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects ORDER BY id ASC")
    suspend fun listAll(): List<ProjectEntity>

    @Query("SELECT * FROM projects WHERE name LIKE '%' || :query || '%' OR description LIKE '%' || :query || '%' LIMIT 20")
    suspend fun search(query: String): List<ProjectEntity>

    @Insert
    suspend fun insert(project: ProjectEntity): Long

    @Update
    suspend fun update(project: ProjectEntity)

    @Delete
    suspend fun delete(project: ProjectEntity)
}

@Dao
interface ProjectMemberDao {

    @Query("SELECT * FROM project_members WHERE projectId = :projectId ORDER BY position ASC, id ASC")
    fun observeForProject(projectId: Long): Flow<List<ProjectMemberEntity>>

    @Query("SELECT * FROM project_members ORDER BY id ASC")
    suspend fun listAll(): List<ProjectMemberEntity>

    @Query("SELECT * FROM project_members ORDER BY projectId ASC, position ASC, id ASC")
    fun observeAllMembers(): Flow<List<ProjectMemberEntity>>

    @Insert
    suspend fun insert(member: ProjectMemberEntity): Long

    @Update
    suspend fun update(member: ProjectMemberEntity)

    @Delete
    suspend fun delete(member: ProjectMemberEntity)
}

@Dao
interface PersonDao {

    @Query("SELECT * FROM people ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM people WHERE id = :id")
    fun observeOne(id: Long): Flow<PersonEntity?>

    @Query("SELECT * FROM people WHERE id = :id")
    suspend fun find(id: Long): PersonEntity?

    @Query("SELECT * FROM people WHERE stableId = :stableId")
    suspend fun byStableId(stableId: String): PersonEntity?

    @Query("SELECT * FROM people WHERE stableId = :stableId")
    fun observeByStableId(stableId: String): Flow<PersonEntity?>

    @Query("SELECT * FROM people ORDER BY id ASC")
    suspend fun listAll(): List<PersonEntity>

    @Query("SELECT * FROM people WHERE name LIKE '%' || :query || '%' OR tag LIKE '%' || :query || '%' OR note LIKE '%' || :query || '%' LIMIT 20")
    suspend fun search(query: String): List<PersonEntity>

    @Insert
    suspend fun insert(person: PersonEntity): Long

    @Update
    suspend fun update(person: PersonEntity)

    @Delete
    suspend fun delete(person: PersonEntity)
}

@Dao
interface ProjectStepDao {

    @Query("SELECT * FROM project_steps WHERE projectId = :projectId ORDER BY position ASC, id ASC")
    fun observeForProject(projectId: Long): Flow<List<ProjectStepEntity>>

    @Query("SELECT * FROM project_steps ORDER BY id ASC")
    suspend fun listAll(): List<ProjectStepEntity>

    @Insert
    suspend fun insert(step: ProjectStepEntity): Long

    @Update
    suspend fun update(step: ProjectStepEntity)

    @Delete
    suspend fun delete(step: ProjectStepEntity)
}

@Dao
interface NoteDao {

    @Query("SELECT * FROM notes ORDER BY pinned DESC, updatedAt DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE projectId = :projectId ORDER BY updatedAt DESC")
    fun observeForProject(projectId: Long): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun byId(id: Long): NoteEntity?

    @Query("SELECT * FROM notes WHERE stableId = :stableId")
    suspend fun byStableId(stableId: String): NoteEntity?

    @Query("SELECT * FROM notes WHERE stableId = :stableId")
    fun observeByStableId(stableId: String): Flow<NoteEntity?>

    @Query("SELECT * FROM notes ORDER BY id ASC")
    suspend fun listAll(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE title LIKE '%' || :query || '%' OR bodyMarkdown LIKE '%' || :query || '%' LIMIT 20")
    suspend fun search(query: String): List<NoteEntity>

    @Insert
    suspend fun insert(note: NoteEntity): Long

    @Update
    suspend fun update(note: NoteEntity)

    @Delete
    suspend fun delete(note: NoteEntity)

    // Column-scoped writes: a title/tag/pin edit must never revert the body an autosave just
    // wrote, and a body sync must never revert a title typed at the same moment.
    @Query("UPDATE notes SET bodyMarkdown = :body, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setBody(id: Long, body: String, updatedAt: Long)

    @Query("UPDATE notes SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setTitle(id: Long, title: String, updatedAt: Long)

    @Query("UPDATE notes SET tags = :tags, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setTags(id: Long, tags: String, updatedAt: Long)

    @Query("UPDATE notes SET pinned = :pinned, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean, updatedAt: Long)

    @Query("UPDATE notes SET ink = :ink, fontSp = :fontSp, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setInkFont(id: Long, ink: String, fontSp: Float, updatedAt: Long)

    // Groups, cover and icon (Phase 2). Moving/reordering is organisation, not an edit, so
    // setGroup/setPosition deliberately leave updatedAt alone: recency-ordered lists must not
    // jump because a note was filed away. Cover/icon are visible edits and do bump it.
    @Query("SELECT * FROM notes WHERE groupId = :groupId ORDER BY position ASC, id ASC")
    fun observeInGroup(groupId: Long): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE groupId = :groupId ORDER BY position ASC, id ASC")
    suspend fun listInGroup(groupId: Long): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE groupId IN (:groupIds) ORDER BY position ASC, id ASC")
    suspend fun listInGroups(groupIds: List<Long>): List<NoteEntity>

    @Query(
        "SELECT * FROM notes WHERE groupId IN (:groupIds) AND " +
            "(title LIKE '%' || :query || '%' OR bodyMarkdown LIKE '%' || :query || '%') LIMIT 20"
    )
    suspend fun searchInGroups(query: String, groupIds: List<Long>): List<NoteEntity>

    @Query("SELECT MAX(position) FROM notes WHERE groupId = :groupId")
    suspend fun maxPositionInGroup(groupId: Long): Int?

    @Query("UPDATE notes SET groupId = :groupId, position = :position WHERE id = :id")
    suspend fun setGroup(id: Long, groupId: Long, position: Int)

    @Query("UPDATE notes SET position = :position WHERE id = :id")
    suspend fun setPosition(id: Long, position: Int)

    @Query("UPDATE notes SET coverUri = :coverUri, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setCover(id: Long, coverUri: String?, updatedAt: Long)

    @Query("UPDATE notes SET icon = :icon, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setIcon(id: Long, icon: String, updatedAt: Long)

    /** Moves every note of one group to another, used when a group is removed. */
    @Query("UPDATE notes SET groupId = :to WHERE groupId = :from")
    suspend fun moveAllFromGroup(from: Long, to: Long)

    @Query("SELECT coverUri FROM notes WHERE coverUri IS NOT NULL")
    suspend fun allCoverUris(): List<String>

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface QuickNoteDao {

    @Query("SELECT * FROM quick_notes WHERE archived = 0 ORDER BY createdAt DESC")
    fun observeInbox(): Flow<List<QuickNoteEntity>>

    @Query("SELECT * FROM quick_notes WHERE text LIKE '%' || :query || '%' LIMIT 20")
    suspend fun search(query: String): List<QuickNoteEntity>

    @Query("SELECT * FROM quick_notes ORDER BY id ASC")
    suspend fun listAll(): List<QuickNoteEntity>

    @Insert
    suspend fun insert(note: QuickNoteEntity): Long

    @Update
    suspend fun update(note: QuickNoteEntity)

    @Delete
    suspend fun delete(note: QuickNoteEntity)
}

@Dao
interface IdeaDao {

    @Query("SELECT * FROM ideas ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<IdeaEntity>>

    @Query("SELECT * FROM ideas WHERE id = :id")
    suspend fun byId(id: Long): IdeaEntity?

    @Query("SELECT * FROM ideas WHERE stableId = :stableId")
    suspend fun byStableId(stableId: String): IdeaEntity?

    @Query("SELECT * FROM ideas WHERE stableId = :stableId")
    fun observeByStableId(stableId: String): Flow<IdeaEntity?>

    @Query("SELECT * FROM ideas ORDER BY id ASC")
    suspend fun listAll(): List<IdeaEntity>

    @Query("SELECT * FROM ideas WHERE title LIKE '%' || :query || '%' OR notes LIKE '%' || :query || '%' LIMIT 20")
    suspend fun search(query: String): List<IdeaEntity>

    @Insert
    suspend fun insert(idea: IdeaEntity): Long

    @Update
    suspend fun update(idea: IdeaEntity)

    @Delete
    suspend fun delete(idea: IdeaEntity)

    @Query("UPDATE ideas SET notes = :body, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setBody(id: Long, body: String, updatedAt: Long)

    @Query("UPDATE ideas SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setTitle(id: Long, title: String, updatedAt: Long)

    @Query("UPDATE ideas SET tags = :tags, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setTags(id: Long, tags: String, updatedAt: Long)

    @Query("UPDATE ideas SET ink = :ink, fontSp = :fontSp, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setInkFont(id: Long, ink: String, fontSp: Float, updatedAt: Long)

    // Groups, cover and icon (Phase 2); same updatedAt rules as the note side.
    @Query("SELECT * FROM ideas WHERE groupId = :groupId ORDER BY position ASC, id ASC")
    fun observeInGroup(groupId: Long): Flow<List<IdeaEntity>>

    @Query("SELECT * FROM ideas WHERE groupId = :groupId ORDER BY position ASC, id ASC")
    suspend fun listInGroup(groupId: Long): List<IdeaEntity>

    @Query("SELECT * FROM ideas WHERE groupId IN (:groupIds) ORDER BY position ASC, id ASC")
    suspend fun listInGroups(groupIds: List<Long>): List<IdeaEntity>

    @Query(
        "SELECT * FROM ideas WHERE groupId IN (:groupIds) AND " +
            "(title LIKE '%' || :query || '%' OR notes LIKE '%' || :query || '%') LIMIT 20"
    )
    suspend fun searchInGroups(query: String, groupIds: List<Long>): List<IdeaEntity>

    @Query("SELECT MAX(position) FROM ideas WHERE groupId = :groupId")
    suspend fun maxPositionInGroup(groupId: Long): Int?

    @Query("UPDATE ideas SET groupId = :groupId, position = :position WHERE id = :id")
    suspend fun setGroup(id: Long, groupId: Long, position: Int)

    @Query("UPDATE ideas SET position = :position WHERE id = :id")
    suspend fun setPosition(id: Long, position: Int)

    @Query("UPDATE ideas SET coverUri = :coverUri, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setCover(id: Long, coverUri: String?, updatedAt: Long)

    @Query("UPDATE ideas SET icon = :icon, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setIcon(id: Long, icon: String, updatedAt: Long)

    /** Moves every idea of one group to another, used when a group is removed. */
    @Query("UPDATE ideas SET groupId = :to WHERE groupId = :from")
    suspend fun moveAllFromGroup(from: Long, to: Long)

    @Query("SELECT coverUri FROM ideas WHERE coverUri IS NOT NULL")
    suspend fun allCoverUris(): List<String>

    @Query("DELETE FROM ideas WHERE id = :id")
    suspend fun deleteById(id: Long)

    // Idea workflow metadata (Phase 3): column-scoped, so a status tap can never revert
    // body text an autosave just wrote, and vice versa.
    @Query("UPDATE ideas SET status = :status, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setStatus(id: Long, status: IdeaStatus, updatedAt: Long)

    /**
     * Done-archive move/restore in one column-scoped write: status, the
     * completion date and the status it came from travel together, so the
     * archive can never show a completed idea with no date or lose where
     * restoring should return it.
     */
    @Query(
        "UPDATE ideas SET status = :status, completedAt = :completedAt, " +
            "statusBeforeDone = :statusBeforeDone, updatedAt = :updatedAt WHERE id = :id"
    )
    suspend fun setCompletion(
        id: Long,
        status: IdeaStatus,
        completedAt: Long?,
        statusBeforeDone: String,
        updatedAt: Long
    )

    @Query("UPDATE ideas SET priority = :priority, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setPriority(id: Long, priority: Priority, updatedAt: Long)

    /** Promotion: kind only. Id, group, tags, dates and reminder are untouched. */
    @Query("UPDATE ideas SET kind = :kind, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setKind(id: Long, kind: IdeaKind, updatedAt: Long)

    @Query(
        "UPDATE ideas SET reminderAt = :reminderAt, reminderFired = :reminderFired, " +
            "updatedAt = :updatedAt WHERE id = :id"
    )
    suspend fun setReminder(id: Long, reminderAt: Long?, reminderFired: Boolean, updatedAt: Long)

    /** The sweep's candidates: set, unfired, not done, due by [toMillis]. */
    @Query(
        "SELECT * FROM ideas WHERE reminderAt IS NOT NULL AND reminderFired = 0 " +
            "AND status != 'DONE' AND reminderAt <= :toMillis ORDER BY reminderAt ASC"
    )
    suspend fun dueReminders(toMillis: Long): List<IdeaEntity>

    /** Every reminder that should have work scheduled; used after a backup restore. */
    @Query(
        "SELECT * FROM ideas WHERE reminderAt IS NOT NULL AND reminderFired = 0 " +
            "AND status != 'DONE' ORDER BY reminderAt ASC"
    )
    suspend fun pendingReminders(): List<IdeaEntity>

    @Query("UPDATE ideas SET reminderFired = 1 WHERE id = :id")
    suspend fun markReminderFired(id: Long)
}

@Dao
interface GoalDao {

    @Query("SELECT * FROM goals ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals ORDER BY id ASC")
    suspend fun listAll(): List<GoalEntity>

    @Insert
    suspend fun insert(goal: GoalEntity): Long

    @Update
    suspend fun update(goal: GoalEntity)

    @Delete
    suspend fun delete(goal: GoalEntity)
}

@Dao
interface MilestoneDao {

    @Query("SELECT * FROM milestones WHERE goalId = :goalId ORDER BY position ASC, id ASC")
    fun observeForGoal(goalId: Long): Flow<List<MilestoneEntity>>

    @Query("SELECT * FROM milestones ORDER BY id ASC")
    suspend fun listAll(): List<MilestoneEntity>

    @Query("SELECT * FROM milestones WHERE goalId = :goalId ORDER BY position ASC, id ASC")
    suspend fun forGoal(goalId: Long): List<MilestoneEntity>

    @Insert
    suspend fun insert(milestone: MilestoneEntity): Long

    @Update
    suspend fun update(milestone: MilestoneEntity)

    @Delete
    suspend fun delete(milestone: MilestoneEntity)
}
