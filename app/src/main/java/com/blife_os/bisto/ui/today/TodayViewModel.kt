package com.blife_os.bisto.ui.today

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.core.WhyNotTodayAction
import com.blife_os.bisto.core.model.TaskKind
import com.blife_os.bisto.data.entity.TaskEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class TodayUiState(
    val today: LocalDate,
    val tasks: List<TaskEntity> = emptyList(),
    val habits: List<TaskEntity> = emptyList(),
    val overdue: List<TaskEntity> = emptyList(),
    val asking: TaskEntity? = null,
    val loading: Boolean = true
)

class TodayViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as BlifeApplication).taskRepository
    val today: LocalDate = LocalDate.now()

    private val _message = MutableStateFlow<Int?>(null)
    val message: StateFlow<Int?> = _message

    private val dismissed = MutableStateFlow<Set<Long>>(emptySet())

    val uiState: StateFlow<TodayUiState> = combine(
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

    init {
        // Roll yesterday over and materialise today's recurring tasks. Idempotent, so it is
        // safe to run on every app open as well as from the daily worker.
        viewModelScope.launch { repository.runDailyMaintenance(today) }
    }

    fun toggle(task: TaskEntity) {
        viewModelScope.launch { repository.toggleStatus(task.id, task.status) }
    }

    fun closeDay() {
        viewModelScope.launch {
            repository.closeDay(today)
            _message.value = R.string.close_day_done
        }
    }

    fun consumeMessage() {
        _message.value = null
    }

    fun answerWhyNotToday(task: TaskEntity, action: WhyNotTodayAction, splitTitle: String? = null) {
        dismissed.value = dismissed.value + task.id
        viewModelScope.launch { repository.applyWhyNotToday(task.id, action, splitTitle) }
    }

    fun dismissWhyNotToday(task: TaskEntity) {
        dismissed.value = dismissed.value + task.id
    }
}
