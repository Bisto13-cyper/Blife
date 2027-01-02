package com.blife_os.bisto.core.engines.sections

/**
 * Section Registry engine (G1): the one place every section of the app
 * declares itself — identity, route, object kinds it exposes to search
 * and Main, commands and settings it owns, and which shell surfaces it
 * may appear on. Bottom bar, side navigation, More Actions, global
 * search and (later) Main placements are all generated from this
 * registry, so adding a section means registering a new [SectionDef],
 * never editing shell code.
 *
 * Pure Kotlin on purpose: no Android, no Compose, no R. The UI layer
 * maps [SectionDef.iconKey] and [SectionDef.id] to icons and string
 * resources. Hiding a section from a surface is a placement choice;
 * it never disables the section or touches its data.
 */
enum class SectionCapability {
    /** May occupy one of the four user slots around Main. */
    BOTTOM_SLOT,

    /** May appear in the optional side navigation (drawer / rail). */
    SIDE_NAV,

    /** May appear inside More Actions. */
    MORE_ACTIONS,

    /** Whole section (or its items) may be placed on Main. */
    MAIN_PLACEMENT,

    /** Its objects are returned by global search. */
    GLOBAL_SEARCH,

    /** It registers `/` commands. */
    COMMANDS,

    /** It owns a settings schema / screen. */
    SETTINGS,

    /** It can report a live badge / state for its slot. */
    BADGE
}

/**
 * Capability contract of one section (main.md §6.1). Optional
 * capabilities are explicit: absent means "not offered", never faked.
 *
 * @param id stable identity, never reused for another section.
 * @param route navigation route that opens the section itself.
 * @param openRoutePattern route template for one object, `{id}` inside,
 *   or null when objects open inside the section.
 * @param objectKinds object kinds exposed to search/Main (e.g. "note").
 * @param commandIds `/` command ids this section registers (G3).
 * @param settingsSchemaId settings schema owned by this section (G4).
 * @param isMain the central Main destination; exactly one, never a slot.
 */
data class SectionDef(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val iconKey: String,
    val route: String,
    val openRoutePattern: String? = null,
    val objectKinds: Set<String> = emptySet(),
    val capabilities: Set<SectionCapability> = emptySet(),
    val commandIds: List<String> = emptyList(),
    val settingsSchemaId: String? = null,
    val sortOrder: Int = 0,
    val isMain: Boolean = false
) {
    fun can(capability: SectionCapability): Boolean = capability in capabilities

    /** Route that opens one object of this section, if it has one. */
    fun openRoute(objectId: Long): String? =
        openRoutePattern?.replace("{id}", objectId.toString())
}

/**
 * Registry with registration-time validation: duplicate ids, duplicate
 * routes and a second Main are programming errors and fail fast, in
 * tests, instead of silently shadowing a section at runtime.
 */
class SectionRegistry {
    private val byId = LinkedHashMap<String, SectionDef>()

    fun register(def: SectionDef): SectionRegistry {
        require(def.id.isNotBlank()) { "section id must not be blank" }
        require(def.id !in byId) { "duplicate section id: ${def.id}" }
        require(byId.values.none { it.route == def.route }) {
            "duplicate section route: ${def.route}"
        }
        require(!def.isMain || byId.values.none { it.isMain }) {
            "only one Main section may be registered"
        }
        require(!def.isMain || !def.can(SectionCapability.BOTTOM_SLOT)) {
            "Main is central, never one of the four slots"
        }
        byId[def.id] = def
        return this
    }

    fun registerAll(defs: Iterable<SectionDef>): SectionRegistry {
        defs.forEach { register(it) }
        return this
    }

    /** All sections in declared order. */
    fun all(): List<SectionDef> =
        byId.values.sortedWith(compareBy({ it.sortOrder }, { it.id }))

    fun byId(id: String): SectionDef? = byId[id]

    fun byRoute(route: String): SectionDef? =
        byId.values.firstOrNull { it.route == route }

    fun main(): SectionDef? = byId.values.firstOrNull { it.isMain }

    fun withCapability(capability: SectionCapability): List<SectionDef> =
        all().filter { it.can(capability) }

    /** Sections whose objects global search may return. */
    fun searchable(): List<SectionDef> =
        withCapability(SectionCapability.GLOBAL_SEARCH)

    /** Section owning an object kind ("note" -> Notes), if any. */
    fun ownerOfKind(kind: String): SectionDef? =
        all().firstOrNull { kind in it.objectKinds }
}
