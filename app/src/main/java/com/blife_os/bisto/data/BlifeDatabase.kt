package com.blife_os.bisto.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.blife_os.bisto.data.dao.AchievementDao
import com.blife_os.bisto.data.dao.BudgetDao
import com.blife_os.bisto.data.dao.ChecklistItemDao
import com.blife_os.bisto.data.dao.CycleStateDao
import com.blife_os.bisto.data.dao.CycleStepTaskDao
import com.blife_os.bisto.data.dao.DebtDao
import com.blife_os.bisto.data.dao.ExpenseDao
import com.blife_os.bisto.data.dao.ImportantCardDao
import com.blife_os.bisto.data.dao.MemCardDao
import com.blife_os.bisto.data.dao.MemGroupDao
import com.blife_os.bisto.data.dao.RankGroupDao
import com.blife_os.bisto.data.dao.RoadmapBlockDao
import com.blife_os.bisto.data.dao.RoadmapDao
import com.blife_os.bisto.data.dao.RoadmapEdgeDao
import com.blife_os.bisto.data.dao.RoadmapSheetDao
import com.blife_os.bisto.data.dao.RoadmapPersonDao
import com.blife_os.bisto.data.dao.RoadmapItemDao
import com.blife_os.bisto.data.dao.RankRowDao
import com.blife_os.bisto.data.dao.GoalDao
import com.blife_os.bisto.data.dao.HabitDao
import com.blife_os.bisto.data.dao.IdeaDao
import com.blife_os.bisto.data.dao.MilestoneDao
import com.blife_os.bisto.data.dao.NoteDao
import com.blife_os.bisto.data.dao.PotDao
import com.blife_os.bisto.data.dao.ProjectDao
import com.blife_os.bisto.data.dao.PersonDao
import com.blife_os.bisto.data.dao.PersonTagDao
import com.blife_os.bisto.data.dao.RelationTagDao
import com.blife_os.bisto.data.dao.ProjectMemberDao
import com.blife_os.bisto.data.dao.ProjectStepDao
import com.blife_os.bisto.data.dao.QuickNoteDao
import com.blife_os.bisto.data.dao.RecurrenceRuleDao
import com.blife_os.bisto.data.dao.DocumentGroupDao
import com.blife_os.bisto.data.dao.NoteBlockDao
import com.blife_os.bisto.data.dao.NotePageDao
import com.blife_os.bisto.data.dao.RelationDao
import com.blife_os.bisto.data.dao.HistoryDao
import com.blife_os.bisto.data.dao.MainDao
import com.blife_os.bisto.data.dao.ClockDao
import com.blife_os.bisto.data.entity.DocumentGroupEntity
import com.blife_os.bisto.data.entity.RelationEntity
import com.blife_os.bisto.data.entity.HistoryBlobEntity
import com.blife_os.bisto.data.entity.HistoryVersionEntity
import com.blife_os.bisto.data.entity.NoteBlockEntity
import com.blife_os.bisto.data.entity.NotePageEntity
import com.blife_os.bisto.data.dao.SheetDao
import com.blife_os.bisto.data.dao.SheetViewDao
import com.blife_os.bisto.data.dao.SheetGroupDao
import com.blife_os.bisto.data.dao.SheetModelDao
import com.blife_os.bisto.data.dao.SheetRowDao
import com.blife_os.bisto.data.dao.SleepLogDao
import com.blife_os.bisto.data.dao.TaskDao
import com.blife_os.bisto.data.dao.TimeEntryDao
import com.blife_os.bisto.data.dao.VaultEntryDao
import com.blife_os.bisto.data.entity.AchievementEntity
import com.blife_os.bisto.data.entity.BudgetEntity
import com.blife_os.bisto.data.entity.ChecklistItemEntity
import com.blife_os.bisto.data.entity.CycleStateEntity
import com.blife_os.bisto.data.entity.CycleStepTaskEntity
import com.blife_os.bisto.data.entity.DebtEntity
import com.blife_os.bisto.data.entity.ExpenseEntity
import com.blife_os.bisto.data.entity.ImportantCardEntity
import com.blife_os.bisto.data.entity.MemCardEntity
import com.blife_os.bisto.data.entity.MemGroupEntity
import com.blife_os.bisto.data.entity.RankGroupEntity
import com.blife_os.bisto.data.entity.RoadmapBlockEntity
import com.blife_os.bisto.data.entity.PersonTagEntity
import com.blife_os.bisto.data.entity.RelationTagEntity
import com.blife_os.bisto.data.entity.RoadmapEntity
import com.blife_os.bisto.data.entity.RoadmapEdgeEntity
import com.blife_os.bisto.data.entity.RoadmapSheetEntity
import com.blife_os.bisto.data.entity.RoadmapSheetRowEntity
import com.blife_os.bisto.data.entity.RoadmapPersonEntity
import com.blife_os.bisto.data.entity.RoadmapItemEntity
import com.blife_os.bisto.data.entity.RankRowEntity
import com.blife_os.bisto.data.entity.GoalEntity
import com.blife_os.bisto.data.entity.HabitEntity
import com.blife_os.bisto.data.entity.IdeaEntity
import com.blife_os.bisto.data.entity.MilestoneEntity
import com.blife_os.bisto.data.entity.NoteEntity
import com.blife_os.bisto.data.entity.PotEntity
import com.blife_os.bisto.data.entity.ProjectEntity
import com.blife_os.bisto.data.entity.PersonEntity
import com.blife_os.bisto.data.entity.ProjectMemberEntity
import com.blife_os.bisto.data.entity.ProjectStepEntity
import com.blife_os.bisto.data.entity.QuickNoteEntity
import com.blife_os.bisto.data.entity.RecurrenceRuleEntity
import com.blife_os.bisto.data.entity.SheetEntity
import com.blife_os.bisto.data.entity.SheetViewEntity
import com.blife_os.bisto.data.entity.SheetGroupEntity
import com.blife_os.bisto.data.entity.SheetModelEntity
import com.blife_os.bisto.data.entity.SheetRowEntity
import com.blife_os.bisto.data.entity.SleepLogEntity
import com.blife_os.bisto.data.entity.TaskEntity
import com.blife_os.bisto.data.entity.TimeEntryEntity
import com.blife_os.bisto.data.entity.VaultEntryEntity
import com.blife_os.bisto.data.entity.MainGroupEntity
import com.blife_os.bisto.data.entity.MainLayoutHistoryEntity
import com.blife_os.bisto.data.entity.MainPlacementEntity
import com.blife_os.bisto.data.entity.MainWorkspaceEntity
import com.blife_os.bisto.data.entity.ClockAlarmEntity
import com.blife_os.bisto.data.entity.ClockTimerEntity

/**
 * Every block of the plan has its table here, including the blocks that ship later,
 * so a later phase adds screens and DAOs, not a schema rewrite.
 */
@Database(
    entities = [
        TaskEntity::class,
        ChecklistItemEntity::class,
        HabitEntity::class,
        RecurrenceRuleEntity::class,
        CycleStateEntity::class,
        CycleStepTaskEntity::class,
        ProjectEntity::class,
        NoteEntity::class,
        QuickNoteEntity::class,
        IdeaEntity::class,
        GoalEntity::class,
        MilestoneEntity::class,
        SleepLogEntity::class,
        ExpenseEntity::class,
        PotEntity::class,
        BudgetEntity::class,
        TimeEntryEntity::class,
        AchievementEntity::class,
        VaultEntryEntity::class,
        SheetEntity::class,
        SheetRowEntity::class,
        SheetModelEntity::class,
        SheetGroupEntity::class,
        SheetViewEntity::class,
        NotePageEntity::class,
        NoteBlockEntity::class,
        ProjectMemberEntity::class,
        PersonEntity::class,
        ProjectStepEntity::class,
        MemGroupEntity::class,
        MemCardEntity::class,
        RankGroupEntity::class,
        RankRowEntity::class,
        ImportantCardEntity::class,
        DebtEntity::class,
        RoadmapEntity::class,
        RoadmapBlockEntity::class,
        RoadmapItemEntity::class,
        RelationTagEntity::class,
        PersonTagEntity::class,
        RoadmapPersonEntity::class,
        RoadmapEdgeEntity::class,
        RoadmapSheetEntity::class,
        RoadmapSheetRowEntity::class,
        DocumentGroupEntity::class,
        RelationEntity::class,
        HistoryBlobEntity::class,
        HistoryVersionEntity::class,
        MainWorkspaceEntity::class,
        MainGroupEntity::class,
        MainPlacementEntity::class,
        MainLayoutHistoryEntity::class,
        ClockAlarmEntity::class,
        ClockTimerEntity::class
    ],
    version = 40,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class BlifeDatabase : RoomDatabase() {

    abstract fun taskDao(): TaskDao
    abstract fun checklistItemDao(): ChecklistItemDao
    abstract fun habitDao(): HabitDao
    abstract fun recurrenceRuleDao(): RecurrenceRuleDao
    abstract fun cycleStateDao(): CycleStateDao
    abstract fun cycleStepTaskDao(): CycleStepTaskDao
    abstract fun projectDao(): ProjectDao
    abstract fun noteDao(): NoteDao
    abstract fun quickNoteDao(): QuickNoteDao
    abstract fun ideaDao(): IdeaDao
    abstract fun goalDao(): GoalDao
    abstract fun milestoneDao(): MilestoneDao
    abstract fun sleepLogDao(): SleepLogDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun potDao(): PotDao
    abstract fun budgetDao(): BudgetDao
    abstract fun timeEntryDao(): TimeEntryDao
    abstract fun achievementDao(): AchievementDao
    abstract fun vaultEntryDao(): VaultEntryDao
    abstract fun sheetDao(): SheetDao
    abstract fun sheetRowDao(): SheetRowDao
    abstract fun sheetViewDao(): SheetViewDao
    abstract fun projectMemberDao(): ProjectMemberDao
    abstract fun personDao(): PersonDao
    abstract fun projectStepDao(): ProjectStepDao
    abstract fun memGroupDao(): MemGroupDao
    abstract fun memCardDao(): MemCardDao
    abstract fun rankGroupDao(): RankGroupDao
    abstract fun rankRowDao(): RankRowDao
    abstract fun importantCardDao(): ImportantCardDao
    abstract fun debtDao(): DebtDao
    abstract fun roadmapDao(): RoadmapDao
    abstract fun roadmapBlockDao(): RoadmapBlockDao
    abstract fun roadmapItemDao(): RoadmapItemDao

    abstract fun roadmapPersonDao(): RoadmapPersonDao

    abstract fun roadmapEdgeDao(): RoadmapEdgeDao
    abstract fun roadmapSheetDao(): RoadmapSheetDao

    abstract fun sheetModelDao(): SheetModelDao

    abstract fun sheetGroupDao(): SheetGroupDao

    abstract fun notePageDao(): NotePageDao

    abstract fun noteBlockDao(): NoteBlockDao

    abstract fun relationTagDao(): RelationTagDao

    abstract fun documentGroupDao(): DocumentGroupDao

    abstract fun personTagDao(): PersonTagDao

    abstract fun relationDao(): RelationDao

    abstract fun historyDao(): HistoryDao

    abstract fun mainDao(): MainDao

    abstract fun clockDao(): ClockDao

    companion object {
        const val NAME = "blife.db"

        @Volatile
        private var instance: BlifeDatabase? = null

        fun get(context: Context): BlifeDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    BlifeDatabase::class.java,
                    NAME
                )
                    .addMigrations(*BlifeMigrations.ALL)
                    .build()
                    .also { instance = it }
            }
    }
}
