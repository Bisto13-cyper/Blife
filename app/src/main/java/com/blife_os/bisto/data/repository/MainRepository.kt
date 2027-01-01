package com.blife_os.bisto.data.repository

import androidx.room.withTransaction
import com.blife_os.bisto.core.StableIds
import com.blife_os.bisto.core.model.TaskStatus
import com.blife_os.bisto.core.engines.main.MainConfigCodec
import com.blife_os.bisto.core.engines.main.MainGroup
import com.blife_os.bisto.core.engines.main.MainLayout
import com.blife_os.bisto.core.engines.main.MainLayoutCodec
import com.blife_os.bisto.core.engines.main.MainLayoutHistoryEntry
import com.blife_os.bisto.core.engines.main.MainLayoutMode
import com.blife_os.bisto.core.engines.main.MainPlacement
import com.blife_os.bisto.core.engines.main.MainPresets
import com.blife_os.bisto.core.engines.main.MainRules
import com.blife_os.bisto.core.engines.main.MainShape
import com.blife_os.bisto.core.engines.main.MainShapes
import com.blife_os.bisto.core.engines.main.MainTimeRule
import com.blife_os.bisto.core.engines.main.MainWorkspace
import com.blife_os.bisto.core.engines.main.SlotKind
import com.blife_os.bisto.core.engines.main.SlotSize
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.entity.MainGroupEntity
import com.blife_os.bisto.data.entity.MainLayoutHistoryEntity
import com.blife_os.bisto.data.entity.MainPlacementEntity
import com.blife_os.bisto.data.entity.MainWorkspaceEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/** One pickable item for a Main slot (item picker, MT6 dependency). */
data class MainPickerItem(
    val itemKind: String,
    val itemId: Long,
    val itemStableId: String = "",
    val sectionId: String,
    val title: String,
    val snippet: String = ""
)

/**
 * Main Workspace repository (G5): pages/groups/placements/history
 * over Room, seeded once, every structural change snapshot-first so
 * Undo Layout always has somewhere to go back to (max
 * [MainRules.HISTORY_LIMIT] per page). Deleting a placement deletes
 * only the placement; deleting a group ungroups its slots; deleting
 * a page removes only that page's Main rows. Originals are never
 * touched here. Vault is refused as a source at this boundary too.
 */
class MainRepository(
    private val db: BlifeDatabase,
    private val search: SearchRepository? = null
) {
    private val dao get() = db.mainDao()

    fun observeWorkspaces(): Flow<List<MainWorkspace>> =
        dao.observeWorkspaces().map { rows -> rows.map { it.toModel() } }

    fun observeGroups(workspaceId: String): Flow<List<MainGroup>> =
        dao.observeGroups(workspaceId).map { rows -> rows.map { it.toModel() } }

    fun observePlacements(workspaceId: String): Flow<List<MainPlacement>> =
        dao.observePlacements(workspaceId).map { rows -> rows.map { it.toModel() } }

    fun observeHistory(workspaceId: String): Flow<List<MainLayoutHistoryEntry>> =
        dao.observeHistory(workspaceId).map { rows -> rows.map { it.toModel() } }

    suspend fun layout(workspaceId: String): MainLayout? {
        val workspace = dao.workspaceById(workspaceId)?.toModel() ?: return null
        return MainLayout(
            workspace = workspace,
            groups = dao.listGroups(workspaceId).map { it.toModel() },
            placements = dao.listPlacements(workspaceId).map { it.toModel() }
        )
    }

    /**
     * First run: one default page plus simple preset pages (Study,
     * Focus) the user can keep, duplicate or delete. Runs only when
     * no page exists, so restore/import can never be re-seeded over.
     */
    suspend fun seedIfEmpty(
        defaultName: String, studyName: String, focusName: String
    ): Boolean {
        if (dao.workspaceCount() > 0) return false
        val now = System.currentTimeMillis()
        val seeds = listOf(
            MainPresets.build(
                MainPresets.byId("classic")!!, StableIds::newId,
                defaultName, now, position = 0
            ),
            MainPresets.build(
                MainPresets.byId("study")!!, StableIds::newId,
                studyName, now, position = 1
            ).let { it.copy(workspace = it.workspace.copy(isPreset = true)) },
            MainPresets.build(
                MainPresets.byId("focus")!!, StableIds::newId,
                focusName, now, position = 2
            ).let { it.copy(workspace = it.workspace.copy(isPreset = true)) }
        )
        db.withTransaction { seeds.forEach { insertLayout(it) } }
        return true
    }

    /** Replace a page's whole layout (edit-session Done). Snapshot first. */
    suspend fun saveLayout(layout: MainLayout, historyLabel: String) {
        val current = layout(layout.workspace.id)
        db.withTransaction {
            if (current != null && current != layout) {
                recordHistoryLocked(current, historyLabel)
            }
            insertLayout(
                layout.copy(
                    workspace = layout.workspace.copy(
                        updatedAt = System.currentTimeMillis()
                    ),
                    placements = layout.placements.filter { MainRules.isValid(it) }
                ),
                replaceChildren = true
            )
        }
    }

    suspend fun createPage(
        name: String, mode: MainLayoutMode, presetId: String? = null
    ): MainWorkspace {
        val now = System.currentTimeMillis()
        val position = (dao.listWorkspaces().maxOfOrNull { it.position } ?: -1) + 1
        val preset = presetId?.let { MainPresets.byId(it) }
        val layout = if (preset != null) {
            MainPresets.build(preset, StableIds::newId, name, now, position)
                .let {
                    it.copy(workspace = it.workspace.copy(mode = mode))
                }
        } else {
            val workspace = MainWorkspace(
                id = StableIds.newId(), name = name, mode = mode,
                position = position, createdAt = now, updatedAt = now
            )
            MainLayout(
                workspace,
                placements = listOf(
                    MainPlacement(
                        id = StableIds.newId(), workspaceId = workspace.id,
                        kind = SlotKind.EMPTY, position = 0
                    )
                )
            )
        }
        db.withTransaction { insertLayout(layout) }
        return layout.workspace
    }

    /** Duplicate a page (MT22): fresh ids, sources referenced again. */
    suspend fun duplicatePage(workspaceId: String, nameSuffix: String): MainWorkspace? {
        val source = layout(workspaceId) ?: return null
        val copy = MainRules.duplicate(source, StableIds::newId, nameSuffix)
        val position = (dao.listWorkspaces().maxOfOrNull { it.position } ?: -1) + 1
        val placed = copy.copy(
            workspace = copy.workspace.copy(
                position = position,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        )
        db.withTransaction { insertLayout(placed) }
        return placed.workspace
    }

    /** Delete a page and only its Main rows. The last page stays. */
    suspend fun deletePage(workspaceId: String): Boolean {
        if (dao.workspaceCount() <= 1) return false
        db.withTransaction {
            dao.deletePlacementsOf(workspaceId)
            dao.deleteGroupsOf(workspaceId)
            dao.deleteHistoryOf(workspaceId)
            dao.deleteWorkspace(workspaceId)
        }
        return true
    }

    suspend fun updateWorkspace(workspace: MainWorkspace) {
        dao.updateWorkspace(
            workspace.copy(updatedAt = System.currentTimeMillis()).toEntity()
        )
    }

    /**
     * Apply a Main shape atomically (0.70.1 audit): one
     * transaction that reads the current layout from the DB
     * (never possibly-empty flow state), snapshots it for Undo
     * — including curated pages, whose shape change previously
     * recorded no history, so Undo consumed an older entry —
     * then writes mode+shape and, for a sparse page, the
     * populate placements. Rapid shape taps serialize through
     * Room's transaction queue instead of racing two launches.
     */
    suspend fun applyShape(
        workspaceId: String,
        shape: MainShape,
        eligibleSectionIds: List<String>
    ) {
        db.withTransaction {
            val current = layout(workspaceId) ?: return@withTransaction
            recordHistoryLocked(current, "shape")
            val applied = MainShapes.applyTo(current.workspace, shape)
            var placements = current.placements
            if (MainShapes.needsPopulating(current)) {
                val missing = MainShapes.missingSections(
                    current, eligibleSectionIds
                )
                var pos =
                    (placements.maxOfOrNull { it.position } ?: -1) + 1
                placements = placements + missing.map { sectionId ->
                    MainPlacement(
                        id = StableIds.newId(),
                        workspaceId = workspaceId,
                        kind = SlotKind.SECTION,
                        sectionId = sectionId,
                        position = pos++,
                        size = SlotSize.M
                    )
                }
            }
            insertLayout(
                MainLayout(
                    workspace = applied.copy(
                        updatedAt = System.currentTimeMillis()
                    ),
                    groups = current.groups,
                    placements = placements.filter { MainRules.isValid(it) }
                ),
                replaceChildren = true
            )
        }
    }

    /**
     * Display-state placement update (room open/pinned, MT2): stays
     * saved across returns, but is not a layout change, so no
     * history entry — like group collapse.
     */
    suspend fun updatePlacement(placement: MainPlacement) {
        if (MainRules.isValid(placement)) {
            dao.upsertPlacement(placement.toEntity())
        }
    }

    /** Collapse is display state, not a layout change: no history entry. */
    suspend fun setGroupCollapsed(group: MainGroup, collapsed: Boolean) {
        dao.upsertGroup(group.copy(collapsed = collapsed).toEntity())
    }

    suspend fun setTimeRule(workspaceId: String, rule: MainTimeRule) {
        val workspace = dao.workspaceById(workspaceId)?.toModel() ?: return
        updateWorkspace(workspace.copy(timeRule = rule))
    }

    /** Remove one slot. The original item/section is never deleted. */
    suspend fun deletePlacement(placementId: String, historyLabel: String) {
        val placement = dao.placementById(placementId) ?: return
        val current = layout(placement.workspaceId)
        db.withTransaction {
            if (current != null) recordHistoryLocked(current, historyLabel)
            dao.deletePlacement(placementId)
        }
    }

    /** Undo the last layout change on a page; false when no history. */
    suspend fun undo(workspaceId: String): Boolean {
        val latest = dao.listHistory(workspaceId).firstOrNull() ?: return false
        val snapshot = MainLayoutCodec.decode(latest.snapshotJson) ?: return false
        db.withTransaction {
            insertLayout(snapshot, replaceChildren = true)
            dao.deleteHistory(latest.id)
        }
        return true
    }

    /** Restore a chosen snapshot; current layout is kept in history. */
    suspend fun restoreHistory(entryId: String, workspaceId: String): Boolean {
        val entry = dao.listHistory(workspaceId)
            .firstOrNull { it.id == entryId } ?: return false
        val snapshot = MainLayoutCodec.decode(entry.snapshotJson) ?: return false
        val current = layout(workspaceId)
        db.withTransaction {
            if (current != null) recordHistoryLocked(current, "before-restore")
            insertLayout(snapshot, replaceChildren = true)
        }
        return true
    }

    suspend fun exportLayout(workspaceId: String): String? =
        layout(workspaceId)?.let { MainLayoutCodec.encode(it) }

    /**
     * Import a layout JSON as a new page with fresh ids — importing
     * never overwrites an existing page. Null when malformed.
     */
    suspend fun importLayout(json: String): MainWorkspace? {
        val decoded = MainLayoutCodec.decode(json) ?: return null
        val fresh = MainRules.duplicate(decoded, StableIds::newId, nameSuffix = "")
        val position = (dao.listWorkspaces().maxOfOrNull { it.position } ?: -1) + 1
        val placed = fresh.copy(
            workspace = fresh.workspace.copy(
                position = position,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            ),
            placements = fresh.placements.filter { MainRules.isValid(it) }
        )
        db.withTransaction { insertLayout(placed) }
        return placed.workspace
    }

    private suspend fun insertLayout(
        layout: MainLayout, replaceChildren: Boolean = false
    ) {
        dao.upsertWorkspace(layout.workspace.toEntity())
        if (replaceChildren) {
            dao.deletePlacementsOf(layout.workspace.id)
            dao.deleteGroupsOf(layout.workspace.id)
        }
        layout.groups.forEach { dao.upsertGroup(it.toEntity()) }
        layout.placements.forEach { dao.upsertPlacement(it.toEntity()) }
    }

    private suspend fun recordHistoryLocked(layout: MainLayout, label: String) {
        dao.insertHistory(
            MainLayoutHistoryEntity(
                id = StableIds.newId(),
                workspaceId = layout.workspace.id,
                createdAt = System.currentTimeMillis(),
                label = label,
                snapshotJson = MainLayoutCodec.encode(layout)
            )
        )
        val entries = dao.listHistory(layout.workspace.id).map { it.toModel() }
        val keep = MainRules.trimHistory(entries).map { it.id }.toSet()
        entries.filter { it.id !in keep }.forEach { dao.deleteHistory(it.id) }
    }

    // ---- Item picker + live state -------------------------------------

    /**
     * Picker data: search (Arabic/English, existing engine) when a
     * query is typed, otherwise recent items per kind. Notes and
     * Ideas stay separate kinds; vault never appears.
     */
    suspend fun pickerItems(query: String): List<MainPickerItem> {
        val q = query.trim()
        if (q.length >= 2 && search != null) {
            return search.search(q).mapNotNull { hit ->
                val kind = when (hit.kind) {
                    SearchKind.NOTE -> "note"
                    SearchKind.IDEA -> "idea"
                    SearchKind.SHEET -> "sheet"
                    SearchKind.PERSON -> "person"
                    SearchKind.PROJECT -> "project"
                    SearchKind.ROADMAP -> "roadmap"
                    SearchKind.TASK -> "task"
                    else -> return@mapNotNull null
                }
                MainPickerItem(
                    itemKind = kind, itemId = hit.id,
                    sectionId = hit.sectionId, title = hit.title,
                    snippet = hit.snippet
                )
            }
        }
        val items = mutableListOf<MainPickerItem>()
        db.noteDao().listAll().take(8).forEach {
            items += MainPickerItem("note", it.id, it.stableId, "notes", it.title)
        }
        db.ideaDao().listAll().take(8).forEach {
            items += MainPickerItem("idea", it.id, it.stableId, "ideas", it.title)
        }
        db.sheetDao().listAll().take(8).forEach {
            items += MainPickerItem("sheet", it.id, it.stableId, "sheets", it.title)
        }
        db.personDao().listAll().take(8).forEach {
            items += MainPickerItem("person", it.id, it.stableId, "people", it.name)
        }
        db.projectDao().listAll().take(8).forEach {
            items += MainPickerItem("project", it.id, it.stableId, "works", it.name)
        }
        db.roadmapDao().listAll().take(8).forEach {
            items += MainPickerItem("roadmap", it.id, it.stableId, "roadmap", it.name)
        }
        db.taskDao().listAll().take(8).forEach {
            items += MainPickerItem("task", it.id, "", "tasks", it.title)
        }
        return items
    }

    /** Live title of an item source, or null when it no longer exists. */
    suspend fun itemTitle(itemKind: String, itemId: Long): String? =
        when (itemKind) {
            "note" -> db.noteDao().listAll().firstOrNull { it.id == itemId }?.title
            "idea" -> db.ideaDao().listAll().firstOrNull { it.id == itemId }?.title
            "sheet" -> db.sheetDao().listAll().firstOrNull { it.id == itemId }?.title
            "person" -> db.personDao().listAll().firstOrNull { it.id == itemId }?.name
            "project" -> db.projectDao().listAll().firstOrNull { it.id == itemId }?.name
            "roadmap" -> db.roadmapDao().listAll().firstOrNull { it.id == itemId }?.name
            "task" -> db.taskDao().listAll().firstOrNull { it.id == itemId }?.title
            else -> null
        }

    /**
     * Live counts per section for badges / "the room tells your day"
     * (MT18). Tasks count today's open tasks; others count items.
     * No vault count, ever.
     */
    fun observeSectionCounts(): Flow<Map<String, Int>> = combine(
        db.taskDao().observeForDate(LocalDate.now()),
        db.noteDao().observeAll(),
        db.ideaDao().observeAll(),
        db.sheetDao().observeAll(),
        db.personDao().observeAll()
    ) { tasks, notes, ideas, sheets, people ->
        mapOf(
            "tasks" to tasks.count {
                it.status == TaskStatus.TODO
            },
            "notes" to notes.size,
            "ideas" to ideas.size,
            "sheets" to sheets.size,
            "people" to people.size
        )
    }.combine(
        combine(
            db.projectDao().observeAll(),
            db.roadmapDao().observeAll(),
            db.habitDao().observeActive(),
            db.clockDao().observeEnabledAlarms()
        ) { projects, roadmaps, habits, alarms ->
            mapOf(
                "works" to projects.size,
                "roadmap" to roadmaps.size,
                "habits" to habits.size,
                "clock" to alarms.size
            )
        }
    ) { a, b -> a + b }

    /** One-shot counts, for pull-to-refresh-local re-query (G7). */
    suspend fun sectionCountsOnce(): Map<String, Int> = mapOf(
        "tasks" to db.taskDao().listAll().count {
            it.date == LocalDate.now() && it.status == TaskStatus.TODO
        },
        "notes" to db.noteDao().listAll().size,
        "ideas" to db.ideaDao().listAll().size,
        "sheets" to db.sheetDao().listAll().size,
        "people" to db.personDao().listAll().size,
        "works" to db.projectDao().listAll().size,
        "roadmap" to db.roadmapDao().listAll().size,
        "clock" to db.clockDao().listAlarms().count { it.enabled }
    )
}

// ---- Entity <-> model mapping (unknown enum names degrade safely) ----

private fun MainWorkspaceEntity.toModel() = MainWorkspace(
    id = id, name = name,
    mode = runCatching { MainLayoutMode.valueOf(mode) }
        .getOrDefault(MainLayoutMode.DASHBOARD),
    position = position, isPreset = isPreset,
    timeRule = MainTimeRule.decode(timeRule),
    config = MainConfigCodec.decode(config),
    createdAt = createdAt, updatedAt = updatedAt
)

private fun MainWorkspace.toEntity() = MainWorkspaceEntity(
    id = id, name = name, mode = mode.name, position = position,
    isPreset = isPreset, timeRule = timeRule.encode(),
    config = MainConfigCodec.encode(config),
    createdAt = createdAt, updatedAt = updatedAt
)

private fun MainGroupEntity.toModel() = MainGroup(
    id = id, workspaceId = workspaceId, name = name,
    position = position, collapsed = collapsed,
    config = MainConfigCodec.decode(config)
)

private fun MainGroup.toEntity() = MainGroupEntity(
    id = id, workspaceId = workspaceId, name = name,
    position = position, collapsed = collapsed,
    config = MainConfigCodec.encode(config)
)

private fun MainPlacementEntity.toModel() = MainPlacement(
    id = id, workspaceId = workspaceId, groupId = groupId,
    kind = runCatching { SlotKind.valueOf(kind) }.getOrDefault(SlotKind.EMPTY),
    sectionId = sectionId, itemKind = itemKind, itemId = itemId,
    itemStableId = itemStableId, titleOverride = titleOverride,
    position = position,
    size = runCatching { SlotSize.valueOf(size) }.getOrDefault(SlotSize.M),
    config = MainConfigCodec.decode(config)
)

private fun MainPlacement.toEntity() = MainPlacementEntity(
    id = id, workspaceId = workspaceId, groupId = groupId,
    kind = kind.name, sectionId = sectionId, itemKind = itemKind,
    itemId = itemId, itemStableId = itemStableId,
    titleOverride = titleOverride, position = position,
    size = size.name, config = MainConfigCodec.encode(config)
)

private fun MainLayoutHistoryEntity.toModel() = MainLayoutHistoryEntry(
    id = id, workspaceId = workspaceId, createdAt = createdAt,
    label = label, snapshotJson = snapshotJson
)
