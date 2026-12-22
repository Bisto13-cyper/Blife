package com.blife_os.bisto.data.repository

import androidx.room.withTransaction
import com.blife_os.bisto.core.CyclePlanParser
import com.blife_os.bisto.core.CyclePlanner
import com.blife_os.bisto.core.CycleStepTemplate
import com.blife_os.bisto.core.RecurrenceEngine
import com.blife_os.bisto.core.RolloverDecision
import com.blife_os.bisto.core.RolloverEngine
import com.blife_os.bisto.core.WhyNotTodayAction
import com.blife_os.bisto.core.model.CycleState
import com.blife_os.bisto.core.model.Priority
import com.blife_os.bisto.core.model.RecurrenceSpec
import com.blife_os.bisto.core.model.RecurrenceType
import com.blife_os.bisto.core.model.RolloverRules
import com.blife_os.bisto.core.model.TaskKind
import com.blife_os.bisto.core.model.TaskStatus
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.defaultSpecFor
import com.blife_os.bisto.data.entity.ChecklistItemEntity
import com.blife_os.bisto.data.entity.CycleStepTaskEntity
import com.blife_os.bisto.data.entity.TaskEntity
import com.blife_os.bisto.data.specToRule
import com.blife_os.bisto.data.toCycleState
import com.blife_os.bisto.data.toEntity
import com.blife_os.bisto.data.toSpec
import com.blife_os.bisto.data.toTaskLike
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

data class ChecklistDraft(val text: String, val done: Boolean = false)

data class TaskDraft(
    val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val date: LocalDate,
    val priority: Priority = Priority.NORMAL,
    val status: TaskStatus = TaskStatus.TODO,
    val kind: TaskKind = TaskKind.TASK,
    val recurrence: RecurrenceSpec = RecurrenceSpec(),
    val reminderAt: Long? = null,
    val existingRuleId: Long? = null,
    val projectId: Long? = null,
    val checklist: List<ChecklistDraft> = emptyList(),
    /** The raw cycle line the person typed, so each step keeps its own task list. */
    val cyclePlanRaw: String = ""
)

/**
 * All task work that touches the database. The decisions themselves live in core/ so they can be
 * tested without Android; this class only loads rows, asks the engine, and writes the answer back.
 */
class TaskRepository(private val db: BlifeDatabase) {

    private val tasks = db.taskDao()
    private val rules = db.recurrenceRuleDao()
    private val cycles = db.cycleStateDao()
    private val checklist = db.checklistItemDao()
    private val cycleSteps = db.cycleStepTaskDao()

    fun observeForDate(date: LocalDate): Flow<List<TaskEntity>> = tasks.observeForDate(date)

    fun observeOverdue(today: LocalDate): Flow<List<TaskEntity>> =
        tasks.observeOverdue(today, TaskStatus.TODO)

    fun observeHabits(date: LocalDate): Flow<List<TaskEntity>> =
        tasks.observeByKindAndDate(date, TaskKind.HABIT)

    fun observeWhyNotToday(): Flow<List<TaskEntity>> =
        tasks.observeWhyNotToday(TaskStatus.TODO, RolloverRules.ASK_AFTER)

    fun observeTask(id: Long): Flow<TaskEntity?> = tasks.observeById(id)

    fun observeChecklist(taskId: Long): Flow<List<ChecklistItemEntity>> = checklist.observeForTask(taskId)

    suspend fun task(id: Long): TaskEntity? = tasks.byId(id)

    /** How many tasks were finished on each day since [from], for the week's curve. */
    suspend fun completedPerDay(from: LocalDate): List<com.blife_os.bisto.data.dao.DayCountRow> =
        tasks.countsPerDay(TaskStatus.DONE, from)

    suspend fun checklistFor(taskId: Long): List<ChecklistItemEntity> = checklist.forTask(taskId)

    suspend fun ruleSpec(ruleId: Long): RecurrenceSpec? = rules.byId(ruleId)?.toSpec()

    suspend fun save(draft: TaskDraft): Long = db.withTransaction {
        val now = System.currentTimeMillis()
        val title = draft.title.trim()
        require(title.isNotEmpty()) { "A task needs a title" }

        var ruleId = draft.existingRuleId
        if (draft.recurrence.type != RecurrenceType.NONE) {
            val anchored = if (draft.recurrence.isCycle && draft.recurrence.anchorDate == null) {
                draft.recurrence.copy(anchorDate = draft.date)
            } else {
                draft.recurrence
            }
            val rule = specToRule(
                spec = anchored,
                title = title,
                notes = draft.notes,
                kind = draft.kind,
                priority = draft.priority,
                projectId = draft.projectId,
                active = true,
                id = ruleId ?: 0L
            )
            ruleId = if (ruleId == null) rules.insert(rule) else { rules.update(rule); ruleId }
        } else if (ruleId != null) {
            rules.byId(ruleId)?.let { rules.update(it.copy(active = false)) }
            cycleSteps.deleteForRule(ruleId)
            ruleId = null
        }

        if (ruleId != null && (draft.recurrence.type == RecurrenceType.CYCLE ||
                draft.recurrence.type == RecurrenceType.ROTATING_TEMPLATE)
        ) {
            val templates = CyclePlanParser.parse(draft.cyclePlanRaw)
                .ifEmpty { draft.recurrence.steps.map { CycleStepTemplate(it) } }
            cycleSteps.deleteForRule(ruleId)
            templates.forEachIndexed { stepIndex, template ->
                template.tasks.forEachIndexed { position, taskTitle ->
                    cycleSteps.insert(
                        CycleStepTaskEntity(
                            ruleId = ruleId,
                            stepIndex = stepIndex,
                            title = taskTitle,
                            position = position
                        )
                    )
                }
            }
        }

        val entity = TaskEntity(
            id = draft.id,
            title = title,
            notes = draft.notes,
            date = draft.date,
            priority = draft.priority,
            status = draft.status,
            kind = draft.kind,
            rolloverCount = if (draft.id == 0L) 0 else 0,
            pinned = false,
            projectId = draft.projectId,
            ruleId = ruleId,
            reminderAt = draft.reminderAt,
            reminderFired = false,
            createdAt = if (draft.id == 0L) now else now,
            updatedAt = now
        )

        val taskId = if (draft.id == 0L) {
            tasks.insert(entity)
        } else {
            val existing = tasks.byId(draft.id)
            tasks.update(
                entity.copy(
                    rolloverCount = existing?.rolloverCount ?: 0,
                    pinned = existing?.pinned ?: false,
                    createdAt = existing?.createdAt ?: now
                )
            )
            draft.id
        }

        checklist.deleteForTask(taskId)
        draft.checklist.filter { it.text.isNotBlank() }.forEachIndexed { index, item ->
            checklist.insert(
                ChecklistItemEntity(
                    taskId = taskId,
                    text = item.text.trim(),
                    done = item.done,
                    position = index
                )
            )
        }
        taskId
    }

    /** Puts a task on another day: it leaves today's list and waits for that day. */
    suspend fun moveTo(task: TaskEntity, date: LocalDate) {
        tasks.update(
            task.copy(
                date = date,
                status = TaskStatus.TODO,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun delete(task: TaskEntity) = db.withTransaction {
        checklist.deleteForTask(task.id)
        tasks.delete(task)
    }

    suspend fun setStatus(id: Long, status: TaskStatus) {
        tasks.setStatus(id, status, System.currentTimeMillis())
    }

    suspend fun toggleStatus(id: Long, current: TaskStatus) {
        setStatus(id, if (current == TaskStatus.DONE) TaskStatus.TODO else TaskStatus.DONE)
    }

    suspend fun setChecklistItemDone(item: ChecklistItemEntity, done: Boolean) {
        checklist.update(item.copy(done = done))
    }

    suspend fun addChecklistItem(taskId: Long, text: String) {
        val existing = checklist.forTask(taskId)
        checklist.insert(
            ChecklistItemEntity(taskId = taskId, text = text.trim(), position = existing.size)
        )
    }

    /** Runs once per app open and once a day from the worker. Idempotent by construction. */
    suspend fun runDailyMaintenance(today: LocalDate) = db.withTransaction {
        materializeRecurring(today)
        rolloverClosing(today.minusDays(1))
    }

    /** Manual "close my day": unfinished tasks dated today move to tomorrow. */
    suspend fun closeDay(day: LocalDate) = db.withTransaction {
        rolloverClosing(day)
    }

    private suspend fun rolloverClosing(day: LocalDate) {
        val ruleMap = rules.allRules().associateBy { it.id }
        val unfinished = tasks.unfinishedUpTo(day, TaskStatus.TODO)
        if (unfinished.isEmpty()) return
        val now = System.currentTimeMillis()
        val likes = unfinished.map { entity ->
            val spec = entity.ruleId?.let { id -> ruleMap[id]?.toSpec() } ?: defaultSpecFor(entity.kind)
            entity.toTaskLike(spec)
        }
        RolloverEngine.closeDay(day, likes).forEach { result ->
            when (val decision = result.decision) {
                RolloverDecision.Keep -> Unit
                is RolloverDecision.RollOver ->
                    tasks.moveTo(result.taskId, decision.newDate, decision.newCount, now)
                is RolloverDecision.MarkMissed ->
                    tasks.markMissed(result.taskId, TaskStatus.SKIPPED, decision.newCount, now)
            }
        }
    }

    /**
     * Turns active rules into today's and tomorrow's tasks. A cycle rule contributes its step for
     * the day and skips rest days, so a 3-on-1-off plan produces nothing on the rest day.
     */
    private suspend fun materializeRecurring(today: LocalDate) {
        val active = rules.activeRules()
        if (active.isEmpty()) return
        for (rule in active) {
            val spec = rule.toSpec()
            val stored = cycles.byRule(rule.id)
            val anchor = stored?.startedAt ?: rule.anchorDate ?: today
            val state = CycleState(
                currentStepIndex = stored?.currentStepIndex ?: 0,
                startedAt = anchor
            )
            val stepTasks = if (spec.isCycle) cycleSteps.forRule(rule.id) else emptyList()

            for (offset in 0L..1L) {
                val date = today.plusDays(offset)
                if (!RecurrenceEngine.occursOn(spec, date)) continue
                val titles: List<String> = if (spec.isCycle) {
                    val step = RecurrenceEngine.cycleStepFor(spec, state, date) ?: continue
                    val listed = stepTasks.filter { it.stepIndex == step.index }
                        .sortedBy { it.position }
                        .map { it.title }
                    CyclePlanner.tasksFor(CycleStepTemplate(step.label, listed))
                } else {
                    listOf(rule.title)
                }
                if (titles.isEmpty()) continue
                if (tasks.forRuleOnDate(rule.id, date).isEmpty()) {
                    val now = System.currentTimeMillis()
                    titles.forEachIndexed { index, title ->
                        tasks.insert(
                            TaskEntity(
                                title = title,
                                notes = rule.notes,
                                date = date,
                                priority = rule.priority,
                                status = TaskStatus.TODO,
                                kind = rule.kind,
                                ruleId = rule.id,
                                projectId = rule.projectId,
                                sortOrder = index,
                                createdAt = now,
                                updatedAt = now
                            )
                        )
                    }
                }
            }

            if (spec.isCycle) {
                val advanced = RecurrenceEngine.advance(state, spec, today)
                cycles.upsert(advanced.toEntity(rule.id))
            }
        }
    }

    suspend fun applyWhyNotToday(
        taskId: Long,
        action: WhyNotTodayAction,
        splitTitle: String? = null
    ) = db.withTransaction {
        val entity = tasks.byId(taskId) ?: return@withTransaction
        val spec = entity.ruleId?.let { id -> rules.byId(id)?.toSpec() } ?: defaultSpecFor(entity.kind)
        val outcome = RolloverEngine.applyWhyNotToday(
            task = entity.toTaskLike(spec),
            action = action,
            today = LocalDate.now(),
            splitTitle = splitTitle
        )
        tasks.update(
            entity.copy(
                status = outcome.status,
                pinned = outcome.pinned,
                updatedAt = System.currentTimeMillis()
            )
        )
        outcome.splitInto?.let { split ->
            tasks.insert(
                TaskEntity(
                    title = split.title,
                    notes = entity.notes,
                    date = split.date,
                    priority = entity.priority,
                    status = TaskStatus.TODO,
                    kind = TaskKind.TASK,
                    rolloverCount = 0,
                    projectId = entity.projectId,
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun dueReminders(from: Long, to: Long): List<TaskEntity> =
        tasks.dueReminders(from, to, TaskStatus.TODO)

    suspend fun markReminderFired(id: Long) = tasks.markReminderFired(id)
}
