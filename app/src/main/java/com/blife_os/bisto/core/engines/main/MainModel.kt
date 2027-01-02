package com.blife_os.bisto.core.engines.main

/**
 * Main Workspace engine (G5): one slot model behind Dashboard, Orbit
 * and Room. A workspace is one named Main page (unlimited pages,
 * YOUR-1); a placement is one slot on it; a group collects slots.
 * Placements reference their source (section id / item kind+id) —
 * never copy it — so the same object may appear many times, deleting
 * a placement never deletes the original, and a missing source is a
 * graceful state, not a crash.
 *
 * Pure Kotlin: no Android, no Compose, no Room. Persistence maps
 * these types to tables; renderers (G6/G7, later Orbit/Room) read
 * them. Vault content is never a slot source: [SlotKind] has no
 * vault kind and [MainRules.isAllowedSource] refuses it.
 */
enum class MainLayoutMode {
    DASHBOARD,
    ORBIT,

    /**
     * The House (round 3): a cutaway of one dwelling holding a list
     * of named places. It replaces Room as a product surface — the
     * mode name changed, the data did not: pages stored as "ROOM"
     * read back as [HOUSE] through [fromStored], and their
     * placements, groups, dragged positions and settings are all
     * still here, rendered inside the first dwelling.
     */
    HOUSE;

    companion object {
        /**
         * Stored / imported mode name to mode. "ROOM" is the pre-House
         * name of the same mode, so old rows and old layout exports
         * keep their page instead of falling back to a dashboard.
         * Unknown names return null; callers decide the fallback.
         */
        fun fromStored(raw: String?): MainLayoutMode? {
            val name = raw?.trim()?.uppercase() ?: return null
            if (name == "ROOM") return HOUSE
            return entries.firstOrNull { it.name == name }
        }
    }
}

enum class SlotKind {
    /** A whole section (sectionId set). */
    SECTION,

    /** One item inside a section (itemKind + itemId set). */
    ITEM,

    /** A Main group (groupId set) shown as one container slot. */
    GROUP,

    /** A saved view: section + filter text in config (Filter ≠ Search). */
    SAVED_VIEW,

    /** A registered action / quick action (actionId in config). */
    ACTION,

    /** Live clock (Clock section arrives in G11; the slot works now). */
    CLOCK,

    /** Intentionally empty — an invitation, not a hole. */
    EMPTY
}

enum class SlotSize { S, M, L }

/**
 * Flexible time rule for a page (YOUR-1): active on [days]
 * (1=Mon..7=Sun, empty = every day) between [startMinute] and
 * [endMinute] of the day. end <= start means the window crosses
 * midnight. Disabled rules never auto-select the page; the page
 * stays reachable by hand either way.
 */
data class MainTimeRule(
    val enabled: Boolean = false,
    val days: Set<Int> = emptySet(),
    val startMinute: Int = 0,
    val endMinute: Int = 24 * 60
) {
    fun matches(dayOfWeek: Int, minuteOfDay: Int): Boolean {
        if (!enabled) return false
        if (days.isNotEmpty() && dayOfWeek !in days) return false
        val start = startMinute.coerceIn(0, 24 * 60)
        val end = endMinute.coerceIn(0, 24 * 60)
        if (start == end) return true
        return if (end > start) minuteOfDay in start until end
        else minuteOfDay >= start || minuteOfDay < end
    }

    fun encode(): String =
        listOf(
            if (enabled) "1" else "0",
            days.sorted().joinToString(","),
            startMinute.toString(),
            endMinute.toString()
        ).joinToString("|")

    companion object {
        fun decode(raw: String?): MainTimeRule {
            if (raw.isNullOrBlank()) return MainTimeRule()
            val parts = raw.split("|")
            fun part(i: Int) = parts.getOrNull(i).orEmpty()
            return MainTimeRule(
                enabled = part(0) == "1",
                days = part(1).split(",").mapNotNull { it.toIntOrNull() }
                    .filter { it in 1..7 }.toSet(),
                startMinute = part(2).toIntOrNull()?.coerceIn(0, 24 * 60) ?: 0,
                endMinute = part(3).toIntOrNull()?.coerceIn(0, 24 * 60) ?: 24 * 60
            )
        }
    }
}

/** One named Main page. [config] holds per-page settings (level 3). */
data class MainWorkspace(
    val id: String,
    val name: String,
    val mode: MainLayoutMode = MainLayoutMode.DASHBOARD,
    val position: Int = 0,
    val isPreset: Boolean = false,
    val timeRule: MainTimeRule = MainTimeRule(),
    val config: Map<String, String> = emptyMap(),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

/** A named collection of slots on one page; collapse is display only. */
data class MainGroup(
    val id: String,
    val workspaceId: String,
    val name: String,
    val position: Int = 0,
    val collapsed: Boolean = false,
    val config: Map<String, String> = emptyMap()
)

/**
 * One slot. [groupId] null = directly on the page. [config] holds
 * per-slot settings (level 4) and kind payload (actionId, filter…).
 * [titleOverride] blank = use the source's own title.
 */
data class MainPlacement(
    val id: String,
    val workspaceId: String,
    val groupId: String? = null,
    val kind: SlotKind = SlotKind.EMPTY,
    val sectionId: String = "",
    val itemKind: String = "",
    val itemId: Long = 0L,
    val itemStableId: String = "",
    val titleOverride: String = "",
    val position: Int = 0,
    val size: SlotSize = SlotSize.M,
    val config: Map<String, String> = emptyMap()
) {
    /** Identity of the referenced source, for missing-source checks. */
    val sourceKey: String
        get() = when (kind) {
            SlotKind.SECTION, SlotKind.SAVED_VIEW -> "section:$sectionId"
            SlotKind.ITEM -> "item:$itemKind:$itemId"
            SlotKind.GROUP -> "group:${groupId ?: config["groupId"].orEmpty()}"
            SlotKind.ACTION -> "action:${config["actionId"].orEmpty()}"
            SlotKind.CLOCK -> "clock"
            SlotKind.EMPTY -> "empty"
        }
}

/** One saved layout snapshot (undo / history, MT25). */
data class MainLayoutHistoryEntry(
    val id: String,
    val workspaceId: String,
    val createdAt: Long,
    val label: String,
    val snapshotJson: String
)

/** A whole page as one value: the unit of export/import/undo/duplicate. */
data class MainLayout(
    val workspace: MainWorkspace,
    val groups: List<MainGroup> = emptyList(),
    val placements: List<MainPlacement> = emptyList()
) {
    /** Top-level slots in order (group members render inside groups). */
    fun topLevel(): List<MainPlacement> =
        placements.filter { it.groupId == null }
            .sortedWith(compareBy({ it.position }, { it.id }))

    fun inGroup(groupId: String): List<MainPlacement> =
        placements.filter { it.groupId == groupId }
            .sortedWith(compareBy({ it.position }, { it.id }))

    fun sortedGroups(): List<MainGroup> =
        groups.sortedWith(compareBy({ it.position }, { it.id }))
}

object MainRules {
    /** Undo/history depth (plan §3: history 10, after drop). */
    const val HISTORY_LIMIT = 10

    /** Vault privacy: vault is never a Main source, in any form. */
    fun isAllowedSource(sectionId: String, itemKind: String = ""): Boolean =
        sectionId != "vault" && itemKind != "vault" && itemKind != "vault_entry"

    /** A placement is structurally sound for its kind. */
    fun isValid(p: MainPlacement): Boolean {
        if (p.id.isBlank() || p.workspaceId.isBlank()) return false
        if (!isAllowedSource(p.sectionId, p.itemKind)) return false
        return when (p.kind) {
            SlotKind.SECTION, SlotKind.SAVED_VIEW -> p.sectionId.isNotBlank()
            SlotKind.ITEM -> p.itemKind.isNotBlank() && p.itemId > 0L
            SlotKind.GROUP ->
                (p.groupId ?: p.config["groupId"]).isNullOrBlank().not()
            SlotKind.ACTION -> p.config["actionId"].isNullOrBlank().not()
            SlotKind.CLOCK, SlotKind.EMPTY -> true
        }
    }

    /** Page auto-selected by time rules at [dayOfWeek]/[minuteOfDay]. */
    fun pageForTime(
        pages: List<MainWorkspace>, dayOfWeek: Int, minuteOfDay: Int
    ): MainWorkspace? = pages
        .sortedWith(compareBy({ it.position }, { it.id }))
        .firstOrNull { it.timeRule.matches(dayOfWeek, minuteOfDay) }

    /**
     * Duplicate a page with fresh ids everywhere (MT22): group
     * references are remapped, sources are referenced again (not
     * copied), the copy is a normal page, never a preset.
     */
    fun duplicate(
        layout: MainLayout, newId: () -> String, nameSuffix: String = " copy"
    ): MainLayout {
        val workspaceId = newId()
        val groupIds = layout.groups.associate { it.id to newId() }
        return MainLayout(
            workspace = layout.workspace.copy(
                id = workspaceId,
                name = layout.workspace.name + nameSuffix,
                isPreset = false
            ),
            groups = layout.groups.map {
                it.copy(id = groupIds.getValue(it.id), workspaceId = workspaceId)
            },
            placements = layout.placements.map { p ->
                p.copy(
                    id = newId(),
                    workspaceId = workspaceId,
                    groupId = p.groupId?.let { groupIds[it] },
                    config = if (p.kind == SlotKind.GROUP) {
                        val ref = p.config["groupId"]
                        if (ref != null && groupIds.containsKey(ref)) {
                            p.config + ("groupId" to groupIds.getValue(ref))
                        } else p.config
                    } else p.config
                )
            }
        )
    }

    /** Keep the newest [HISTORY_LIMIT] entries, oldest dropped first. */
    fun trimHistory(
        entries: List<MainLayoutHistoryEntry>
    ): List<MainLayoutHistoryEntry> =
        entries.sortedByDescending { it.createdAt }.take(HISTORY_LIMIT)

    /** Human diff summary before restoring a snapshot (MT25). */
    fun diffSummary(before: MainLayout, after: MainLayout): LayoutDiff {
        val beforeIds = before.placements.map { it.id }.toSet()
        val afterIds = after.placements.map { it.id }.toSet()
        val beforeById = before.placements.associateBy { it.id }
        val changed = after.placements.count { p ->
            val old = beforeById[p.id]
            old != null && old != p
        }
        return LayoutDiff(
            added = (afterIds - beforeIds).size,
            removed = (beforeIds - afterIds).size,
            changed = changed,
            groupsBefore = before.groups.size,
            groupsAfter = after.groups.size
        )
    }
}

data class LayoutDiff(
    val added: Int, val removed: Int, val changed: Int,
    val groupsBefore: Int, val groupsAfter: Int
) {
    val isEmpty: Boolean
        get() = added == 0 && removed == 0 && changed == 0 &&
            groupsBefore == groupsAfter
}

/** What a slot's badge shows after rules are applied. */
sealed interface BadgeState {
    data object None : BadgeState
    data object Dot : BadgeState
    data class Count(val text: String) : BadgeState
}

/**
 * Badge rules (G6): counts may be hidden, reduced to a dot
 * (shape-only mode, MT19), thresholded, or capped. Zero hides by
 * default — a finished thing stops asking for attention.
 */
data class BadgeRule(
    val show: Boolean = true,
    val dotOnly: Boolean = false,
    val hideWhenZero: Boolean = true,
    val threshold: Int = 0,
    val cap: Int = 99
) {
    fun resolve(count: Int, shapeOnly: Boolean = false): BadgeState {
        if (!show || count <= threshold) return BadgeState.None
        if (count == 0 && hideWhenZero) return BadgeState.None
        if (dotOnly || shapeOnly) return BadgeState.Dot
        return BadgeState.Count(if (count > cap) "$cap+" else count.toString())
    }

    companion object {
        /** Read a rule from resolved Main settings (see [MainSettings]). */
        fun fromSettings(values: Map<String, String>): BadgeRule = BadgeRule(
            show = values[MainSettings.SHOW_BADGES] != "0",
            dotOnly = values[MainSettings.BADGE_DOT] == "1",
            hideWhenZero = values[MainSettings.BADGE_HIDE_ZERO] != "0",
            threshold = values[MainSettings.BADGE_THRESHOLD]?.toIntOrNull() ?: 0
        )
    }
}

/**
 * Per-type / per-page / per-slot settings levels (G6), resolved with
 * the app-wide precedence: slot > page > type(mode) > app > default.
 * A default change never rewrites an override; removing a key at a
 * level falls back to the level above (reset to inherited).
 */
object MainSettings {

    /**
     * Per-type settings for a mode. The House kept the Room's data, so
     * a page whose type settings were saved under the old "ROOM" name
     * still resolves them instead of falling back to the app defaults.
     */
    fun typeValues(
        all: Map<String, Map<String, String>>,
        mode: MainLayoutMode
    ): Map<String, String> = when (mode) {
        MainLayoutMode.HOUSE -> all["HOUSE"] ?: all["ROOM"].orEmpty()
        else -> all[mode.name].orEmpty()
    }
    /** Chosen Main shape id (MainShapes), page level; mode follows it. */
    const val SHAPE = "shapeId"
    const val SHOW_LABELS = "showLabels"
    const val SHOW_BADGES = "showBadges"
    const val BADGE_DOT = "badgeDot"
    const val BADGE_HIDE_ZERO = "badgeHideZero"
    const val BADGE_THRESHOLD = "badgeThreshold"
    const val SHAPE_ONLY = "shapeOnly"
    const val CLOCK_24H = "clock24h"
    const val SHOW_CLOCK_SECONDS = "clockSeconds"
    const val PREVIEW_ON_TAP = "previewOnTap"

    // Orbit (G8). Auto-rotate is OFF by default (MT38); zoom and
    // center are page-level in practice but resolve at every level.
    const val ORBIT_AUTO_ROTATE = "orbitAutoRotate"
    const val ORBIT_SPEED = "orbitSpeed"
    const val ORBIT_CENTER = "orbitCenter"
    const val ORBIT_ZOOM = "orbitZoom"
    const val ORBIT_MOONS = "orbitMoons"
    const val ORBIT_TIMELINE = "orbitTimeline"
    const val ORBIT_CALM = "orbitCalm"

    // Room scene (G9). Placement config keys: roomX/roomZ (relative
    // position), roomZone (explicit zone override, MT33).
    const val ROOM_SHELL = "roomShell"

    /** House: draw the dwelling's shell (walls, roof, floors). "0" hides it. */
    const val HOUSE_SHELL = "houseShell"
    const val ROOM_CAMERA = "roomCamera"
    const val ROOM_FOLLOW_LOOK = "roomFollowLook"
    const val ROOM_FLOOR_MAT = "roomFloorMat"
    const val ROOM_WALL_MAT = "roomWallMat"
    const val ROOM_GRID = "roomGrid"
    const val ROOM_SCALE = "roomScale"
    const val ROOM_LIGHT_TIME = "roomLightTime"
    const val ROOM_LAMP = "roomLamp"
    const val ROOM_LIGHT_ROOM = "roomLightRoom"

    // Room furniture/interaction (G10). Placement config keys:
    // roomFurniture/roomOpen/roomPinned/roomColor/roomMaterial/
    // roomAutoOpen/roomGroupId (see FurnitureCatalog).
    const val ROOM_LIVING = "roomLiving"
    const val ROOM_SEASON = "roomSeason"
    const val ROOM_PET = "roomPet"
    const val ROOM_PET_ALLOWED = "roomPetAllowed"
    const val ROOM_PET_FREE = "roomPetFree"

    val DEFAULTS: Map<String, String> = mapOf(
        SHAPE to "",
        SHOW_LABELS to "1",
        SHOW_BADGES to "1",
        BADGE_DOT to "0",
        BADGE_HIDE_ZERO to "1",
        BADGE_THRESHOLD to "0",
        SHAPE_ONLY to "0",
        CLOCK_24H to "1",
        SHOW_CLOCK_SECONDS to "0",
        PREVIEW_ON_TAP to "1",
        ORBIT_AUTO_ROTATE to "0",
        ORBIT_SPEED to "4",
        ORBIT_CENTER to "",
        ORBIT_ZOOM to "1",
        ORBIT_MOONS to "1",
        ORBIT_TIMELINE to "0",
        ORBIT_CALM to "1",
        ROOM_SHELL to "STUDIO",
        ROOM_CAMERA to "",
        ROOM_FOLLOW_LOOK to "0",
        ROOM_FLOOR_MAT to "",
        ROOM_WALL_MAT to "",
        ROOM_GRID to "0",
        ROOM_SCALE to "medium",
        ROOM_LIGHT_TIME to "1",
        ROOM_LAMP to "auto",
        ROOM_LIGHT_ROOM to "auto",
        ROOM_LIVING to "1",
        ROOM_SEASON to "off",
        ROOM_PET to "1",
        ROOM_PET_ALLOWED to "all",
        ROOM_PET_FREE to "1"
    )

    fun resolve(
        app: Map<String, String> = emptyMap(),
        type: Map<String, String> = emptyMap(),
        page: Map<String, String> = emptyMap(),
        slot: Map<String, String> = emptyMap()
    ): Map<String, String> {
        val out = LinkedHashMap(DEFAULTS)
        listOf(app, type, page, slot).forEach { level ->
            level.forEach { (k, v) -> if (k in DEFAULTS) out[k] = v }
        }
        return out
    }

    /** Config key under which a mode's type-level settings live. */
    fun typeConfigKey(mode: MainLayoutMode): String = "type:${mode.name}"
}

/** Small string-map codec for config columns (escaped k=v;k=v). */
object MainConfigCodec {
    fun encode(map: Map<String, String>): String =
        map.entries.sortedBy { it.key }
            .joinToString(";") { "${escape(it.key)}=${escape(it.value)}" }

    fun decode(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        raw.split(";").forEach { pair ->
            val eq = pair.indexOf('=')
            if (eq > 0) out[unescape(pair.substring(0, eq))] =
                unescape(pair.substring(eq + 1))
        }
        return out
    }

    private fun escape(s: String): String = s
        .replace("%", "%25").replace("=", "%3D")
        .replace(";", "%3B").replace("\n", "%0A")

    private fun unescape(s: String): String = s
        .replace("%0A", "\n").replace("%3B", ";")
        .replace("%3D", "=").replace("%25", "%")
}

/**
 * Simple presets (Presets by Context): starting points the builder
 * offers; applying one creates a normal editable page. Full manual
 * editing is never removed by a preset.
 */
object MainPresets {
    data class Preset(
        val id: String, val nameEn: String, val nameAr: String,
        val mode: MainLayoutMode, val sectionIds: List<String>,
        val withClock: Boolean = true, val withQuickActions: Boolean = true
    )

    val ALL: List<Preset> = listOf(
        Preset(
            // Phone-feedback round: the seeded page carries the
            // main sections, not five — Orbit/Room opened sparse
            // because the page itself was sparse.
            "classic", "Classic", "الكلاسيكي", MainLayoutMode.DASHBOARD,
            listOf(
                "tasks", "notes", "ideas", "sheets", "works",
                "habits", "people", "roadmap", "memorization",
                "important", "debts", "pomodoro"
            )
        ),
        Preset(
            "focus", "Focus", "التركيز", MainLayoutMode.DASHBOARD,
            listOf("tasks", "habits", "pomodoro", "notes")
        ),
        Preset(
            "study", "Study", "المذاكرة", MainLayoutMode.DASHBOARD,
            listOf("notes", "sheets", "memorization", "roadmap", "ideas")
        ),
        Preset(
            "people", "People & work", "الناس والعمل", MainLayoutMode.DASHBOARD,
            listOf("people", "works", "debts", "roadmap", "tasks")
        ),
        Preset(
            "calm", "Calm", "الهادئ", MainLayoutMode.DASHBOARD,
            listOf("tasks", "notes"), withQuickActions = false
        )
    )

    fun byId(id: String): Preset? = ALL.firstOrNull { it.id == id }

    /** Materialize a preset as a layout with fresh ids. */
    fun build(
        preset: Preset, newId: () -> String, name: String, now: Long,
        position: Int = 0
    ): MainLayout {
        val workspace = MainWorkspace(
            id = newId(), name = name, mode = preset.mode,
            position = position, isPreset = false,
            config = mapOf("presetId" to preset.id),
            createdAt = now, updatedAt = now
        )
        val placements = mutableListOf<MainPlacement>()
        var pos = 0
        if (preset.withClock) {
            placements += MainPlacement(
                id = newId(), workspaceId = workspace.id,
                kind = SlotKind.CLOCK, position = pos++, size = SlotSize.L
            )
        }
        if (preset.withQuickActions) {
            placements += MainPlacement(
                id = newId(), workspaceId = workspace.id,
                kind = SlotKind.ACTION, position = pos++, size = SlotSize.L,
                config = mapOf("actionId" to "quick_actions")
            )
        }
        preset.sectionIds.forEach { sectionId ->
            placements += MainPlacement(
                id = newId(), workspaceId = workspace.id,
                kind = SlotKind.SECTION, sectionId = sectionId,
                position = pos++, size = SlotSize.M
            )
        }
        placements += MainPlacement(
            id = newId(), workspaceId = workspace.id,
            kind = SlotKind.EMPTY, position = pos, size = SlotSize.M
        )
        return MainLayout(workspace, emptyList(), placements)
    }
}

/**
 * Return-to-Main state (G6): which page, which mode (Work/Customize
 * is session-only and deliberately not here), scroll position and
 * whether the first-run builder was completed. App-level and
 * type-level Main settings ride along as config maps so the four
 * settings levels resolve from one stored value; page/slot levels
 * live on the workspace/placement rows themselves.
 */
data class MainReturnState(
    val workspaceId: String = "",
    val scrollIndex: Int = 0,
    val scrollOffset: Int = 0,
    val builderDone: Boolean = false,
    val listTwin: Boolean = false,
    val appSettings: Map<String, String> = emptyMap(),
    /** mode name -> type-level settings map. */
    val typeSettings: Map<String, Map<String, String>> = emptyMap()
) {
    fun encode(): String = listOf(
        workspaceId,
        scrollIndex.toString(),
        scrollOffset.toString(),
        if (builderDone) "1" else "0",
        if (listTwin) "1" else "0",
        MainConfigCodec.encode(appSettings),
        MainConfigCodec.encode(
            typeSettings.mapValues { MainConfigCodec.encode(it.value) }
        )
    ).joinToString("\n")

    companion object {
        fun decode(raw: String?): MainReturnState {
            if (raw.isNullOrBlank()) return MainReturnState()
            val parts = raw.split("\n")
            fun part(i: Int) = parts.getOrNull(i).orEmpty()
            return MainReturnState(
                workspaceId = part(0),
                scrollIndex = part(1).toIntOrNull()?.coerceAtLeast(0) ?: 0,
                scrollOffset = part(2).toIntOrNull()?.coerceAtLeast(0) ?: 0,
                builderDone = part(3) == "1",
                listTwin = part(4) == "1",
                appSettings = MainConfigCodec.decode(part(5)),
                typeSettings = MainConfigCodec.decode(part(6))
                    .mapValues { MainConfigCodec.decode(it.value) }
            )
        }
    }
}
