package com.blife_os.bisto.ui.task

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.core.CyclePlanParser
import com.blife_os.bisto.core.CycleStepTemplate
import com.blife_os.bisto.core.model.Priority
import com.blife_os.bisto.core.model.RecurrenceSpec
import com.blife_os.bisto.core.model.RecurrenceType
import com.blife_os.bisto.core.model.TaskKind
import com.blife_os.bisto.core.model.TaskStatus
import com.blife_os.bisto.core.model.defaultMissedPolicy
import com.blife_os.bisto.data.repository.ChecklistDraft
import com.blife_os.bisto.data.repository.TaskDraft
import com.blife_os.bisto.work.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class EditorState(
    val id: Long = 0L,
    val title: String = "",
    val notes: String = "",
    val date: LocalDate = LocalDate.now(),
    val priority: Priority = Priority.NORMAL,
    val status: TaskStatus = TaskStatus.TODO,
    val kind: TaskKind = TaskKind.TASK,
    val recurrenceType: RecurrenceType = RecurrenceType.NONE,
    val weekdays: Set<DayOfWeek> = emptySet(),
    val cycleSteps: String = "",
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0,
    val checklist: List<ChecklistDraft> = emptyList(),
    val newChecklistText: String = "",
    val ruleId: Long? = null,
    val errorRes: Int? = null,
    val saved: Boolean = false
) {
    val isEditing: Boolean get() = id != 0L
}

class TaskEditorViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as BlifeApplication).taskRepository

    private val _state = MutableStateFlow(EditorState())
    val state: StateFlow<EditorState> = _state.asStateFlow()

    fun load(taskId: Long) {
        if (taskId == 0L) return
        if (_state.value.id == taskId) return
        viewModelScope.launch {
            val task = repository.task(taskId) ?: return@launch
            val checklist = repository.checklistFor(taskId)
            val rule = task.ruleId?.let { repository.ruleSpec(it) }
            val reminderTime = task.reminderAt
                ?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalTime() }
            _state.value = EditorState(
                id = task.id,
                title = task.title,
                notes = task.notes,
                date = task.date,
                priority = task.priority,
                status = task.status,
                kind = task.kind,
                recurrenceType = rule?.type ?: RecurrenceType.NONE,
                weekdays = rule?.weekdays ?: emptySet(),
                cycleSteps = rule?.steps?.joinToString(", ") ?: "",
                reminderEnabled = task.reminderAt != null,
                reminderHour = reminderTime?.hour ?: 9,
                reminderMinute = reminderTime?.minute ?: 0,
                checklist = checklist.map { ChecklistDraft(it.text, it.done) },
                ruleId = task.ruleId
            )
        }
    }

    fun setTitle(value: String) = update { it.copy(title = value, errorRes = null) }
    fun setNotes(value: String) = update { it.copy(notes = value) }
    fun setDate(value: LocalDate) = update { it.copy(date = value) }
    fun setPriority(value: Priority) = update { it.copy(priority = value) }
    fun setStatus(value: TaskStatus) = update { it.copy(status = value) }

    fun setKind(value: TaskKind) = update {
        val type = if (value == TaskKind.CYCLE) RecurrenceType.CYCLE else it.recurrenceType
        it.copy(kind = value, recurrenceType = type)
    }

    fun setRecurrenceType(value: RecurrenceType) = update {
        it.copy(
            recurrenceType = value,
            kind = when {
                value == RecurrenceType.CYCLE -> TaskKind.CYCLE
                it.kind == TaskKind.CYCLE -> TaskKind.TASK
                else -> it.kind
            }
        )
    }

    fun toggleWeekday(day: DayOfWeek) = update {
        val days = if (it.weekdays.contains(day)) it.weekdays - day else it.weekdays + day
        it.copy(weekdays = days)
    }

    fun setCycleSteps(value: String) = update { it.copy(cycleSteps = value) }
    fun toggleReminder() = update { it.copy(reminderEnabled = !it.reminderEnabled) }
    fun setReminderTime(hour: Int, minute: Int) = update {
        it.copy(reminderEnabled = true, reminderHour = hour, reminderMinute = minute)
    }

    fun setNewChecklistText(value: String) = update { it.copy(newChecklistText = value) }

    fun addChecklistItem() = update {
        if (it.newChecklistText.isBlank()) it
        else it.copy(checklist = it.checklist + ChecklistDraft(it.newChecklistText.trim()), newChecklistText = "")
    }

    fun removeChecklistItem(index: Int) = update {
        it.copy(checklist = it.checklist.filterIndexed { i, _ -> i != index })
    }

    fun toggleChecklistItem(index: Int) = update {
        it.copy(
            checklist = it.checklist.mapIndexed { i, item ->
                if (i == index) item.copy(done = !item.done) else item
            }
        )
    }

    fun save() {
        val current = _state.value
        if (current.title.isBlank()) {
            _state.value = current.copy(errorRes = R.string.error_title_required)
            return
        }
        if (current.recurrenceType == RecurrenceType.WEEKLY && current.weekdays.isEmpty()) {
            _state.value = current.copy(errorRes = R.string.error_pick_weekday)
            return
        }
        if (current.recurrenceType == RecurrenceType.CYCLE && parseCycle(current.cycleSteps).isEmpty()) {
            _state.value = current.copy(errorRes = R.string.error_cycle_steps)
            return
        }

        viewModelScope.launch {
            val reminderAt = if (current.reminderEnabled) {
                current.date.atTime(current.reminderHour, current.reminderMinute)
                    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            } else {
                null
            }
            val id = repository.save(
                TaskDraft(
                    id = current.id,
                    title = current.title,
                    notes = current.notes,
                    date = current.date,
                    priority = current.priority,
                    status = current.status,
                    kind = current.kind,
                    recurrence = buildSpec(current),
                    reminderAt = reminderAt,
                    existingRuleId = current.ruleId,
                    checklist = current.checklist,
                    cyclePlanRaw = current.cycleSteps
                )
            )
            if (reminderAt != null) {
                ReminderScheduler.enqueueReminder(getApplication(), id, reminderAt)
            }
            _state.value = _state.value.copy(saved = true)
        }
    }

    fun delete() {
        val current = _state.value
        if (current.id == 0L) return
        viewModelScope.launch {
            repository.task(current.id)?.let { repository.delete(it) }
            _state.value = _state.value.copy(saved = true)
        }
    }

    private fun buildSpec(state: EditorState): RecurrenceSpec {
        val policy = defaultMissedPolicy(state.kind)
        val steps = parseCycle(state.cycleSteps).map { it.label }
        return when (state.recurrenceType) {
            RecurrenceType.NONE -> RecurrenceSpec(RecurrenceType.NONE, missedPolicy = policy)
            RecurrenceType.DAILY -> RecurrenceSpec(RecurrenceType.DAILY, missedPolicy = policy)
            RecurrenceType.WEEKLY -> RecurrenceSpec(
                type = RecurrenceType.WEEKLY,
                weekdays = state.weekdays,
                missedPolicy = policy
            )
            RecurrenceType.CYCLE -> RecurrenceSpec(
                type = RecurrenceType.CYCLE,
                steps = steps,
                anchorDate = state.date,
                missedPolicy = policy
            )
            RecurrenceType.ROTATING_TEMPLATE -> RecurrenceSpec(
                type = RecurrenceType.ROTATING_TEMPLATE,
                steps = steps,
                anchorDate = state.date,
                missedPolicy = policy
            )
        }
    }

    /** "Push: bench, ohp; Rest" -> two steps, the first carrying its own task list. */
    private fun parseCycle(raw: String): List<CycleStepTemplate> = CyclePlanParser.parse(raw)

    private fun update(block: (EditorState) -> EditorState) {
        _state.value = block(_state.value)
    }
}
