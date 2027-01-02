package com.blife_os.bisto.ui.habits

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.core.model.RecurrenceSpec
import com.blife_os.bisto.core.model.RecurrenceType
import com.blife_os.bisto.core.model.TaskKind
import com.blife_os.bisto.core.model.defaultMissedPolicy
import com.blife_os.bisto.data.repository.HabitView
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate

class HabitsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as BlifeApplication).habitRepository
    val today: LocalDate = LocalDate.now()

    val habits: StateFlow<List<HabitView>> = repository.observeHabits()
        .map { repository.views(today) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun toggle(view: HabitView) {
        viewModelScope.launch { repository.toggleToday(view.habit, today) }
    }

    fun add(title: String, weekly: Boolean, days: Set<DayOfWeek>) {
        if (title.isBlank()) return
        val spec = RecurrenceSpec(
            type = if (weekly) RecurrenceType.WEEKLY else RecurrenceType.DAILY,
            weekdays = if (weekly) days else emptySet(),
            missedPolicy = defaultMissedPolicy(TaskKind.HABIT)
        )
        viewModelScope.launch { repository.create(title, spec) }
    }

    fun delete(view: HabitView) {
        viewModelScope.launch { repository.delete(view.habit) }
    }
}
