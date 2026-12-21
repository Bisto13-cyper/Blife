package com.blife_os.bisto.ui.roadmap

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.core.RoadmapMath
import com.blife_os.bisto.data.entity.RoadmapBlockEntity
import com.blife_os.bisto.data.entity.RoadmapEntity
import com.blife_os.bisto.data.entity.RoadmapItemEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RoadmapViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as BlifeApplication).roadmapRepository

    val roadmaps: StateFlow<List<RoadmapEntity>> = repository.observeRoadmaps()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val blocks: StateFlow<List<RoadmapBlockEntity>> = repository.observeBlocks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val items: StateFlow<List<RoadmapItemEntity>> = repository.observeItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addRoadmap(name: String) {
        viewModelScope.launch { repository.addRoadmap(name) }
    }

    fun updateRoadmap(roadmap: RoadmapEntity) {
        viewModelScope.launch { repository.updateRoadmap(roadmap) }
    }

    fun deleteRoadmap(roadmap: RoadmapEntity) {
        viewModelScope.launch { repository.deleteRoadmap(roadmap) }
    }

    fun addBlock(roadmapId: Long, kind: String = "BLOCK") {
        viewModelScope.launch { repository.addBlock(roadmapId, title = "", kind = kind) }
    }

    fun updateBlock(block: RoadmapBlockEntity) {
        viewModelScope.launch { repository.updateBlock(block) }
    }

    fun deleteBlock(block: RoadmapBlockEntity) {
        viewModelScope.launch { repository.deleteBlock(block) }
    }

    fun moveBlock(roadmapId: Long, from: Int, to: Int) {
        viewModelScope.launch { repository.moveBlock(roadmapId, from, to) }
    }

    fun addItem(blockId: Long, title: String, weight: Double, number: Double?) {
        viewModelScope.launch { repository.addItem(blockId, title, weight, number) }
    }

    fun toggleItem(item: RoadmapItemEntity) {
        viewModelScope.launch {
            val block = blocks.value.firstOrNull { it.id == item.blockId }
            repository.toggleItem(item, block)
        }
    }

    fun deleteItem(item: RoadmapItemEntity) {
        viewModelScope.launch { repository.deleteItem(item) }
    }

    /** Percent per block id, computed from the lines inside it. */
    fun percents(): Map<Long, Double?> = items.value.groupBy { it.blockId }
        .mapValues { (_, lines) -> RoadmapMath.blockPercent(lines.map { it.done to it.weight }) }
}
