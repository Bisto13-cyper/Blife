package com.blife_os.bisto.core.engines.room

import com.blife_os.bisto.core.engines.main.MainLayout
import com.blife_os.bisto.core.engines.main.MainPlacement
import com.blife_os.bisto.core.engines.main.SlotKind

/**
 * Furniture catalog + room interaction rules (G10), pure.
 *
 * Any furniture accepts any slot content: the catalog only carries
 * shape (footprint/height/zone), openable/container behavior and a
 * default material. Placement config keys: roomFurniture, roomZone,
 * roomX/roomZ, roomOpen, roomPinned, roomColor, roomMaterial,
 * roomAutoOpen, roomGroupId (inner group for non-group slots).
 *
 * Vault privacy: a SAFE may represent a section, but its contents
 * and counts are never shown in the room, and vault itself is
 * never a slot source (MainRules already refuses it).
 */
enum class FurnitureKind {
    DESK, SHELF, CUPBOARD, DRAWER, BOARD, SOFA, BED, PLANT,
    SAFE, CLOCK, RUG, WINDOW
}

data class FurnitureDef(
    val kind: FurnitureKind,
    /** Footprint width/depth (relative) and height units. */
    val w: Double,
    val d: Double,
    val h: Double,
    val defaultZone: RoomZone = RoomZone.FLOOR,
    val openable: Boolean = false,
    val container: Boolean = false,
    val material: RoomMaterial = RoomMaterial.WOOD
)

object FurnitureCatalog {
    val ALL: List<FurnitureDef> = listOf(
        FurnitureDef(FurnitureKind.DESK, 0.26, 0.18, 0.62),
        FurnitureDef(FurnitureKind.SHELF, 0.24, 0.12, 1.05, container = true),
        FurnitureDef(
            FurnitureKind.CUPBOARD, 0.26, 0.16, 1.15,
            openable = true, container = true
        ),
        FurnitureDef(
            FurnitureKind.DRAWER, 0.22, 0.16, 0.55,
            openable = true, container = true
        ),
        FurnitureDef(
            FurnitureKind.BOARD, 0.30, 0.04, 0.62,
            defaultZone = RoomZone.WALL_BACK, material = RoomMaterial.PAPER
        ),
        FurnitureDef(
            FurnitureKind.SOFA, 0.34, 0.20, 0.58,
            material = RoomMaterial.FABRIC
        ),
        FurnitureDef(
            FurnitureKind.BED, 0.34, 0.30, 0.42,
            material = RoomMaterial.FABRIC
        ),
        FurnitureDef(
            FurnitureKind.PLANT, 0.14, 0.14, 0.66,
            material = RoomMaterial.PLANT
        ),
        FurnitureDef(
            FurnitureKind.SAFE, 0.20, 0.18, 0.60,
            openable = true, container = true, material = RoomMaterial.METAL
        ),
        FurnitureDef(
            FurnitureKind.CLOCK, 0.18, 0.04, 0.42,
            defaultZone = RoomZone.WALL_BACK, material = RoomMaterial.PAPER
        ),
        FurnitureDef(
            FurnitureKind.RUG, 0.40, 0.30, 0.05,
            material = RoomMaterial.FABRIC
        ),
        FurnitureDef(
            FurnitureKind.WINDOW, 0.28, 0.04, 0.85,
            defaultZone = RoomZone.WALL_BACK, material = RoomMaterial.GLASS
        )
    )

    fun byKind(kind: FurnitureKind): FurnitureDef =
        ALL.first { it.kind == kind }

    fun fromName(name: String?): FurnitureDef? =
        ALL.firstOrNull { it.kind.name == name }

    /** Sensible starting furniture for a slot; user can change it. */
    fun defaultFor(placement: MainPlacement): FurnitureDef = when {
        placement.kind == SlotKind.GROUP -> byKind(FurnitureKind.CUPBOARD)
        placement.kind == SlotKind.CLOCK -> byKind(FurnitureKind.CLOCK)
        placement.kind == SlotKind.EMPTY -> byKind(FurnitureKind.PLANT)
        placement.kind == SlotKind.ACTION -> byKind(FurnitureKind.RUG)
        placement.sectionId == "tasks" -> byKind(FurnitureKind.BOARD)
        placement.sectionId == "notes" || placement.sectionId == "ideas" ->
            byKind(FurnitureKind.DESK)
        placement.sectionId == "debts" -> byKind(FurnitureKind.SAFE)
        placement.sectionId == "people" -> byKind(FurnitureKind.SOFA)
        placement.sectionId == "habits" -> byKind(FurnitureKind.PLANT)
        placement.sectionId == "sheets" || placement.sectionId == "works" ->
            byKind(FurnitureKind.SHELF)
        else -> byKind(FurnitureKind.DRAWER)
    }

    fun resolve(placement: MainPlacement): FurnitureDef =
        fromName(placement.config["roomFurniture"]) ?: defaultFor(placement)

    /**
     * Vault privacy in the room: SAFE contents/counts never show,
     * and a vault source (which MainRules refuses anyway) shows
     * nothing at all.
     */
    fun contentVisible(placement: MainPlacement): Boolean {
        if (placement.sectionId == "vault" ||
            placement.itemKind == "vault" ||
            placement.itemKind == "vault_entry"
        ) return false
        return resolve(placement).kind != FurnitureKind.SAFE
    }

    /** MT8 ready palettes (ARGB). Any color is allowed per object. */
    val PALETTES: List<Pair<String, List<Long>>> = listOf(
        "warm" to listOf(0xFFBCAAA4, 0xFFFFCC80, 0xFFEF9A9A, 0xFFD7CCC8),
        "calm" to listOf(0xFFA5D6A7, 0xFF90CAF9, 0xFFCE93D8, 0xFFB0BEC5),
        "bold" to listOf(0xFFE53935, 0xFF1E88E5, 0xFFFDD835, 0xFF43A047),
        "night" to listOf(0xFF5E548E, 0xFF37474F, 0xFF6D4C41, 0xFF263238)
    )

    fun parseColor(raw: String?): Long? =
        raw?.removePrefix("#")?.toLongOrNull(16)?.let {
            if (it <= 0xFFFFFF) it or 0xFF000000 else it
        }
}

/** Inner contents of a container object (MT4/MT12/MT23). */
object RoomContainers {
    /** Group whose members live inside this placement, if any. */
    fun innerGroupId(layout: MainLayout, placement: MainPlacement): String? =
        when {
            placement.kind == SlotKind.GROUP ->
                placement.config["groupId"] ?: placement.groupId
            else -> placement.config["roomGroupId"]?.takeIf { it.isNotBlank() }
        }

    fun innerItems(
        layout: MainLayout, placement: MainPlacement
    ): List<MainPlacement> =
        innerGroupId(layout, placement)?.let { layout.inGroup(it) }
            ?: emptyList()

    /** MT4 nested counter; null when contents must not show. */
    fun counter(layout: MainLayout, placement: MainPlacement): Int? {
        if (!FurnitureCatalog.contentVisible(placement)) return null
        val inner = innerItems(layout, placement)
        return if (inner.isEmpty()) null else inner.size
    }

    /**
     * MT12: the drawer knows what's inside — dominant inner section
     * drives its accent color/icon. Null when empty or private.
     */
    fun dominantSection(
        layout: MainLayout, placement: MainPlacement
    ): String? {
        if (!FurnitureCatalog.contentVisible(placement)) return null
        return innerItems(layout, placement)
            .map { it.sectionId }
            .filter { it.isNotBlank() }
            .groupingBy { it }.eachCount()
            .maxByOrNull { it.value }?.key
    }

    /** MT23 glow: something inside needs attention (live counts). */
    fun glows(
        layout: MainLayout,
        placement: MainPlacement,
        counts: Map<String, Int>
    ): Boolean {
        if (!FurnitureCatalog.contentVisible(placement)) return false
        val own = counts[placement.sectionId] ?: 0
        if (own > 0 && placement.kind == SlotKind.SECTION) return true
        return innerItems(layout, placement).any {
            (counts[it.sectionId] ?: 0) > 0
        }
    }

    /** MT2: open state persists in config and stays open on return. */
    fun isOpen(placement: MainPlacement): Boolean =
        placement.config["roomOpen"] == "1"

    /** MT17: auto-open on app start, off unless explicitly set. */
    fun autoOpen(layout: MainLayout): MainPlacement? =
        layout.placements.firstOrNull { it.config["roomAutoOpen"] == "1" }
}

object RoomArranging {
    /** MT29: suggest grouping once the room passes this many things. */
    const val GROUPING_LIMIT = 12

    data class GroupingSuggestion(
        val candidateIds: List<String>,
        val reason: String
    )

    fun groupingSuggestion(layout: MainLayout): GroupingSuggestion? {
        val top = layout.topLevel()
        if (top.size <= GROUPING_LIMIT) return null
        // Suggest grouping the plain section slots beyond the limit.
        val candidates = top.drop(GROUPING_LIMIT / 2)
            .filter { it.kind == SlotKind.SECTION }
            .map { it.id }
        if (candidates.size < 2) return null
        return GroupingSuggestion(candidates, "over-limit")
    }

    /**
     * MT16 tidy: wall things along the back, containers to the
     * sides, desks/sofas center-front, rugs center. Deterministic;
     * caller snapshots before applying (undo/history).
     */
    fun tidy(
        layout: MainLayout
    ): Map<String, Pair<Double, Double>> {
        val top = layout.topLevel()
        val wall = top.filter {
            FurnitureCatalog.resolve(it).defaultZone != RoomZone.FLOOR ||
                it.config["roomZone"]?.startsWith("WALL") == true
        }
        val floor = top - wall.toSet()
        val out = mutableMapOf<String, Pair<Double, Double>>()
        wall.forEachIndexed { i, p ->
            val x = if (wall.size == 1) 0.5
            else 0.18 + 0.64 * i / (wall.size - 1)
            out[p.id] = x to 0.06
        }
        floor.forEachIndexed { i, p ->
            val def = FurnitureCatalog.resolve(p)
            val (x, z) = when {
                def.kind == FurnitureKind.RUG -> 0.5 to 0.62
                def.container && i % 2 == 0 -> 0.14 to (0.35 + (i / 2) * 0.22)
                def.container -> 0.86 to (0.35 + (i / 2) * 0.22)
                else -> {
                    val cols = 3
                    val col = i % cols
                    val row = i / cols
                    (0.28 + col * 0.22) to (0.48 + row * 0.24)
                }
            }
            out[p.id] = x.coerceIn(0.06, 0.94) to z.coerceIn(0.08, 0.92)
        }
        return out
    }

    /** MT15 room search: matches titles (ar/en, case-insensitive). */
    fun search(
        query: String,
        titles: Map<String, String>
    ): List<String> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return titles.entries
            .filter { it.value.lowercase().contains(q) }
            .map { it.key }
    }

    /** Seasonal decor by the user's schedule (month 1..12). */
    fun seasonForMonth(month: Int): String = when (month) {
        12, 1, 2 -> "winter"
        3, 4, 5 -> "spring"
        6, 7, 8 -> "summer"
        else -> "autumn"
    }

    fun resolveSeason(setting: String?, month: Int): String? = when (setting) {
        null, "", "off" -> null
        "auto" -> seasonForMonth(month)
        else -> setting
    }
}
