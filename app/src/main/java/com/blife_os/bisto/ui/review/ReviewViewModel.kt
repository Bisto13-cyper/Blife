package com.blife_os.bisto.ui.review

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.core.DailyReviewSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

class ReviewViewModel(application: Application) : AndroidViewModel(application) {

    private val habits = (application as BlifeApplication).habitRepository
    private val tasks = (application as BlifeApplication).taskRepository
    val today: LocalDate = LocalDate.now()

    private val _review = MutableStateFlow<DailyReviewSummary?>(null)
    val review: StateFlow<DailyReviewSummary?> = _review.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch { _review.value = habits.reviewFor(today) }
    }

    fun closeDay() {
        viewModelScope.launch {
            tasks.closeDay(today)
            refresh()
        }
    }
}
