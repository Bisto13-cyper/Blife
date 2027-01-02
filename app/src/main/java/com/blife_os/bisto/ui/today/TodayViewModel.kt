package com.blife_os.bisto.ui.today

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.core.DayText
import com.blife_os.bisto.core.Feature
import com.blife_os.bisto.core.FocusPick
import com.blife_os.bisto.core.QuickCaptureParser
import com.blife_os.bisto.core.WhyNotTodayAction
import com.blife_os.bisto.core.model.Priority
import com.blife_os.bisto.core.model.TaskKind
import com.blife_os.bisto.core.model.TaskStatus
import com.blife_os.bisto.data.entity.TaskEntity
import com.blife_os.bisto.data.repository.TaskDraft
import com.blife_os.bisto.work.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class TodayUiState(
    val today: LocalDate,
    val tasks: List<TaskEntity> = emptyList(),
    val habits: List<TaskEntity> = emptyList(),
    val overdue: List<TaskEntity> = emptyList(),
    val asking: TaskEntity? = null,
    val loading: Boolean = true,
    val features: Map<Feature, Boolean> = Feature.entries.associateWith { it.defaultOn },
    val focus: TaskEntity? = null,
    val focusPinned: Boolean = false
)

class TodayViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as BlifeApplication).taskRepository
    private val preferences = (application as BlifeApplication).preferences
    val today: LocalDate = LocalDate.now()

    private val _message = MutableStateFlow<Int?>(null)
    val message: StateFlow<Int?> = _message

    private val _messageText = MutableStateFlow<String?>(null)
    val messageText: StateFlow<String?> = _messageText

    private val dismissed = MutableStateFlow<Set<Long>>(emptySet())

    private val base: StateFlow<TodayUiState> = combine(
        repository.observeForDate(today),
        repository.observeOverdue(today),
        repository.observeHabits(today),
        repository.observeWhyNotToday()
    ) { dayTasks, overdue, habits, asking ->
        TodayUiState(
            today = today,
            tasks = dayTasks.filter { it.kind != TaskKind.HABIT },
            habits = habits,
            overdue = overdue,
            asking = asking.firstOrNull { it.id !in dismissed.value },
            loading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TodayUiState(today = today)
    )

    /** The base day, plus the two switches that change what Today shows on top of it. */
    val uiState: StateFlow<TodayUiState> = combine(
        base,
        preferences.features,
        preferences.oneThing
    ) { state, features, pinned ->
        val open = (state.overdue + state.tasks)
        val pinnedId = pinned?.takeIf { it.day == today }?.taskId
        val focusEnabled = features[Feature.ONE_THING] == true
        val focusId = if (focusEnabled) {
            FocusPick.pick(
                open.map {
                    FocusPick.Candidate(
                        id = it.id,
                        priority = it.priority,
                        done = it.status == TaskStatus.DONE,
                        sortOrder = it.sortOrder
                    )
                },
                pinnedId
            )
        } else {
            null
        }
        state.copy(
            features = features,
            focus = open.firstOrNull { it.id == focusId },
            focusPinned = focusId != null && focusId == pinnedId
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TodayUiState(today = today)
    )

    init {
        // Roll yesterday over and materialise today's recurring tasks. Idempotent, so it is
        // safe to run on every app open as well as from the daily worker.
        viewModelScope.launch { repository.runDailyMaintenance(today) }
    }

    /**
     * Tomorrow's list, so tonight can be planned: repeating work is already materialised a day
     * ahead by the daily maintenance, and this is where he sees it.
     */
    val tomorrow: kotlinx.coroutines.flow.StateFlow<List<TaskEntity>> =
        repository.observeForDate(today.plusDays(1)).stateIn(
            viewModelScope,
            kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5_000),
            emptyList()
        )

    /** The last seven days, oldest first, as (day, tasks finished). */
    private val _week = MutableStateFlow<List<Pair<LocalDate, Int>>>(emptyList())
    val week: StateFlow<List<Pair<LocalDate, Int>>> = _week.asStateFlow()

    init { refreshWeek() }

    fun refreshWeek() {
        viewModelScope.launch {
            val from = today.minusDays(6)
            val counts = repository.completedPerDay(from).associate { it.date to it.total }
            _week.value = (0..6).map { offset ->
                val day = from.plusDays(offset.toLong())
                day to (counts[day] ?: 0)
            }
        }
    }

    fun toggle(task: TaskEntity) {
        viewModelScope.launch {
            repository.toggleStatus(task.id, task.status)
            refreshWeek()
        }
    }

    /**
     * One tap moves a task to tomorrow. An overdue task moves to the next day that is still ahead,
     * so pressing it twice does not land the task back in the past.
     */
    fun moveToTomorrow(task: TaskEntity) {
        val target = if (task.date.isAfter(today)) task.date.plusDays(1) else today.plusDays(1)
        viewModelScope.launch {
            repository.moveTo(task, target)
            refreshWeek()
            _message.value = R.string.task_moved_tomorrow
        }
    }

    fun closeDay() {
        viewModelScope.launch {
            repository.closeDay(today)
            _message.value = R.string.close_day_done
        }
    }

    /**
     * One line in, one task out. Everything the parser did not understand stays in the title,
     * so the worst case is a task with an odd name, never a lost thought.
     */
    fun quickAdd(text: String) {
        val result = QuickCaptureParser.parse(text, today, java.time.LocalTime.now())
        if (result.title.isBlank()) {
            _message.value = R.string.quick_capture_empty
            return
        }
        viewModelScope.launch {
            val notes = buildList {
                if (result.tags.isNotEmpty()) add(result.tags.joinToString(" ") { "#$it" })
                result.durationMinutes?.let { add("~${it}m") }
            }.joinToString("\n")
            val reminderAt = result.time?.let { time ->
                result.date.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }
            val id = repository.save(
                TaskDraft(
                    title = result.title,
                    notes = notes,
                    date = result.date,
                    priority = result.priority,
                    reminderAt = reminderAt
                )
            )
            if (reminderAt != null) {
                ReminderScheduler.enqueueReminder(getApplication(), id, reminderAt)
            }
            _messageText.value = describe(result)
        }
    }

    fun pinOneThing(task: TaskEntity) {
        preferences.pinOneThing(task.id, today)
    }

    fun unpinOneThing() {
        preferences.clearOneThing()
    }

    /** Today as a pasteable checklist. Empty when there is nothing to copy. */
    fun dayText(): String {
        val state = uiState.value
        val lines = (state.overdue + state.tasks + state.habits)
            .distinctBy { it.id }
            .map { DayText.Line(it.title, it.status == TaskStatus.DONE) }
        if (lines.isEmpty()) return ""
        val label = today.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))
        return DayText.build(label, lines)
    }

    fun reportEmptyCopy() {
        _message.value = R.string.copy_day_empty
    }

    fun consumeMessage() {
        _message.value = null
    }

    fun consumeMessageText() {
        _messageText.value = null
    }

    fun answerWhyNotToday(task: TaskEntity, action: WhyNotTodayAction, splitTitle: String? = null) {
        dismissed.value = dismissed.value + task.id
        viewModelScope.launch { repository.applyWhyNotToday(task.id, action, splitTitle) }
    }

    fun dismissWhyNotToday(task: TaskEntity) {
        dismissed.value = dismissed.value + task.id
    }

    private fun describe(result: com.blife_os.bisto.core.QuickCaptureResult): String {
        val app = getApplication<Application>()
        val parts = mutableListOf(
            result.date.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))
        )
        result.time?.let { parts += it.format(DateTimeFormatter.ofPattern("HH:mm")) }
        if (result.priority != Priority.NORMAL) parts += result.priority.name
        if (result.tags.isNotEmpty()) parts += result.tags.joinToString(" ") { "#$it" }
        result.durationMinutes?.let { parts += "${it}m" }
        return app.getString(R.string.quick_capture_added, parts.joinToString(" · "))
    }
}
