package com.blife_os.bisto.ui.roadmap

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.core.ItemKind
import com.blife_os.bisto.core.RoadmapMath
import com.blife_os.bisto.core.Blr
import com.blife_os.bisto.data.entity.RoadmapBlockEntity
import com.blife_os.bisto.data.entity.RoadmapEntity
import com.blife_os.bisto.data.entity.PersonEntity
import com.blife_os.bisto.data.entity.RoadmapEdgeEntity
import com.blife_os.bisto.data.entity.RoadmapItemEntity
import com.blife_os.bisto.data.entity.RoadmapSheetEntity
import com.blife_os.bisto.data.entity.RoadmapSheetRowEntity
import com.blife_os.bisto.data.entity.RoadmapPersonEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RoadmapViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as BlifeApplication).roadmapRepository
    private val notes = (application as BlifeApplication).notesRepository

    /** Everyone in the book, for linking to a roadmap and for saying who did an achievement. */
    val people: StateFlow<List<PersonEntity>> = notes.observePeople()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The arrows of every map. */
    val edges: StateFlow<List<RoadmapEdgeEntity>> = repository.observeEdges()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Which people are linked to which roadmap. */
    val links: StateFlow<List<RoadmapPersonEntity>> = repository.observeLinks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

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

    fun addBlock(roadmapId: Long, kind: String = "BLOCK", small: Boolean = false) {
        viewModelScope.launch {
            repository.addBlock(roadmapId, title = "", kind = kind, size = if (small) "SMALL" else "BIG")
        }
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

    // --- work mode ---

    /** Work mode is kept on the roadmap itself, so leaving the map does not silently unlock it. */
    /**
     * Changing an arrow's shape changes the edge that owns the arrow, creating that edge when the
     * two blocks did not have one yet, so what he picks is what the map draws.
     */
    fun setArrowShape(roadmapId: Long, fromId: Long, toId: Long, shape: String) {
        viewModelScope.launch {
            val existing = edges.value.firstOrNull { it.fromId == fromId && it.toId == toId }
            if (existing == null) {
                repository.addEdge(roadmapId, fromId, toId, shape, "NONE")
            } else {
                repository.updateEdge(existing.id, shape, existing.dependency)
            }
        }
    }

    fun setWorkMode(roadmap: RoadmapEntity, on: Boolean) {
        viewModelScope.launch { repository.setWorkMode(roadmap, on) }
    }

    // --- pinned notes and pictures ---

    fun pinBlock(block: RoadmapBlockEntity, xPercent: Double, yPercent: Double) {
        viewModelScope.launch { repository.pinBlock(block, xPercent, yPercent) }
    }

    // --- the new line kinds ---

    fun addLine(
        blockId: Long,
        title: String,
        kind: ItemKind,
        weight: Double = 1.0,
        number: Double? = null,
        target: Double = 0.0,
        result: Double? = null,
        parentItemId: Long? = null
    ) {
        viewModelScope.launch { repository.addItem(blockId, title, kind, weight, number, target, result, parentItemId) }
    }

    // ---- the roadmap's own sheet, note body and picture ----

    fun ensureSheet(item: RoadmapItemEntity, roadmapId: Long, onId: (Long) -> Unit) {
        viewModelScope.launch { onId(repository.ensureSheet(item, roadmapId)) }
    }

    fun observeSheet(id: Long) = repository.observeSheet(id)

    fun observeSheetRows(id: Long) = repository.observeSheetRows(id)

    fun setSheetTitle(sheet: RoadmapSheetEntity, title: String) {
        viewModelScope.launch { repository.setSheetTitle(sheet, title) }
    }

    fun setCell(row: RoadmapSheetRowEntity, index: Int, value: String) {
        viewModelScope.launch { repository.setCell(row, index, value) }
    }

    fun addSheetRow(sheetId: Long) {
        viewModelScope.launch { repository.addSheetRow(sheetId) }
    }

    fun deleteSheetRow(row: RoadmapSheetRowEntity) {
        viewModelScope.launch { repository.deleteSheetRow(row) }
    }

    fun addSheetColumn(sheet: RoadmapSheetEntity, name: String) {
        viewModelScope.launch { repository.addSheetColumn(sheet, name) }
    }

    fun pinItem(item: RoadmapItemEntity, xPercent: Double, yPercent: Double) {
        viewModelScope.launch { repository.pinItem(item, xPercent, yPercent) }
    }

    fun setNoteBody(item: RoadmapItemEntity, body: String) {
        viewModelScope.launch { repository.setNoteBody(item, body) }
    }

    fun setPicture(item: RoadmapItemEntity, storedPath: String) {
        viewModelScope.launch { repository.setPicture(item, storedPath) }
    }

    // ---- BLR ----

    fun exportBlr(
        roadmap: RoadmapEntity,
        withProgress: Boolean,
        readAsset: (String) -> ByteArray?,
        onReady: (ByteArray, List<String>) -> Unit,
        onFailed: (String) -> Unit
    ) {
        viewModelScope.launch {
            runCatching { repository.exportBlueprint(roadmap, withProgress, readAsset) }
                .onSuccess { (file, missing) -> onReady(Blr.encode(file), missing) }
                .onFailure { onFailed(it.message ?: "export failed") }
        }
    }

    fun importBlr(
        file: Blr.File,
        restricted: Boolean,
        storeAsset: (String, ByteArray) -> String?,
        onImported: (Long) -> Unit,
        onFailed: (String) -> Unit
    ) {
        viewModelScope.launch {
            runCatching { repository.importBlueprint(file, restricted, storeAsset) }
                .onSuccess(onImported)
                .onFailure { onFailed(it.message ?: "import failed") }
        }
    }

    fun confirmRequired(item: RoadmapItemEntity) {
        viewModelScope.launch { repository.confirmRequired(item) }
    }

    fun recordResult(item: RoadmapItemEntity, result: Double?) {
        viewModelScope.launch { repository.recordResult(item, result) }
    }

    fun moveCounter(item: RoadmapItemEntity, by: Double) {
        viewModelScope.launch { repository.moveCounter(item, by) }
    }

    fun bumpCounter(item: RoadmapItemEntity, by: Double) {
        viewModelScope.launch { repository.bumpCounter(item, by) }
    }

    fun setPercent(item: RoadmapItemEntity, percent: Double) {
        viewModelScope.launch { repository.setPercent(item, percent) }
    }

    // --- who did it ---

    fun setBlockOwner(block: RoadmapBlockEntity, personId: Long?) {
        viewModelScope.launch { repository.setBlockOwner(block, personId) }
    }

    // --- the people linked to a roadmap ---

    fun linkPerson(roadmapId: Long, personId: Long) {
        viewModelScope.launch { repository.linkPerson(roadmapId, personId) }
    }

    fun unlinkPerson(roadmapId: Long, personId: Long) {
        viewModelScope.launch { repository.unlinkPerson(roadmapId, personId) }
    }

    /** Percent per block id, computed from the lines inside it. */
    fun percents(): Map<Long, Double?> = items.value.groupBy { it.blockId }
        .mapValues { (_, lines) -> com.blife_os.bisto.core.ItemProgress.blockPercent(
            lines = lines.map { line ->
                Triple(
                    com.blife_os.bisto.core.ItemKind.entries.firstOrNull { it.name == line.kind }
                        ?: com.blife_os.bisto.core.ItemKind.TODO,
                    line.done,
                    if (line.percent != null) line.percent else line.numberValue
                )
            },
            weights = lines.map { it.weight }
        ) }
}
