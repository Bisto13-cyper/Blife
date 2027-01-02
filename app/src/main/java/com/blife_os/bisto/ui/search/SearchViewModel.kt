package com.blife_os.bisto.ui.search

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.core.ArabicText
import com.blife_os.bisto.core.Feature
import com.blife_os.bisto.data.repository.SearchHit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class SearchViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as BlifeApplication).searchRepository
    private val preferences = (application as BlifeApplication).preferences

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val results: StateFlow<List<SearchHit>> = _query
        .debounce(250)
        .flatMapLatest { text ->
            flow {
                // With the switch off this is exactly one search on the text as typed, which is
                // what 0.8.0 did. With it on, the folded form is searched too and the hits merge.
                val queries = if (preferences.isOn(Feature.SMART_SEARCH)) {
                    ArabicText.searchVariants(text).ifEmpty { listOf(text) }
                } else {
                    listOf(text)
                }
                val merged = LinkedHashMap<String, SearchHit>()
                queries.forEach { query ->
                    repository.search(query).forEach { hit ->
                        merged.putIfAbsent("${hit.kind}-${hit.id}", hit)
                    }
                }
                emit(merged.values.toList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun onQueryChange(value: String) {
        _query.value = value
    }
}
