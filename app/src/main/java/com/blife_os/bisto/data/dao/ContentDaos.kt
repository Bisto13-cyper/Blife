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
import com.blife_os.bisto.data.entity.QuickNoteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {

    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun byId(id: Long): ProjectEntity?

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
