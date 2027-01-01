package com.blife_os.bisto.core.engines.navigation

import java.util.Base64

/**
 * Navigation engine (G2): where sections live in the shell. Main is
 * always central, larger and raised; the user owns the four slots
 * around it, More Actions and side navigation. Hiding a section from
 * every surface never deletes or disables it — global search still
 * reaches it. Pure Kotlin; the UI renders, this decides.
 */
enum class NavMode {
    /** Slot, slot, MAIN, slot, slot. */
    MAIN_PLUS_4,

    /** Slot, slot, MAIN, slot, More Actions. */
    MAIN_PLUS_3_MORE
}

/** Main presentation modes (renderers land in G7–G10; choice persists now, MT50). */
enum class MainMode { DASHBOARD, ORBIT, ROOM }

data class NavigationConfig(
    /** Exactly four user slots around Main; null = intentionally empty (MT5). */
    val slots: List<String?> = listOf(null, null, null, null),
    val mode: NavMode = NavMode.MAIN_PLUS_4,
    /** Ordered More Actions entries (section ids). */
    val moreEntries: List<String> = emptyList(),
    /** Entries kept in More but hidden from its list until unhidden. */
    val moreHidden: Set<String> = emptySet(),
    /** Ordered side-navigation entries (drawer on phone, rail when wide). */
    val sideEntries: List<String> = emptyList(),
    val sideEnabled: Boolean = true,
    /** Section shown first on launch; Main by default. */
    val startSectionId: String = "main",
    /** Last Main mode used, restored on return (MT50). */
    val lastMainMode: MainMode = MainMode.DASHBOARD,
    /** User-renamed slot labels by section id (Navigation You Choose). */
    val customLabels: Map<String, String> = emptyMap(),
    /** User-chosen icon keys by section id. */
    val customIcons: Map<String, String> = emptyMap()
) {
    /**
     * Repairs a config against the sections that actually exist:
     * unknown ids and Main-in-a-slot are dropped, accidental duplicates
     * keep their first slot only, lists are de-duplicated. Never throws
     * on user data — a section removed by an update must not crash nav.
     */
    fun validated(
        knownIds: Set<String>,
        mainId: String = "main",
        /**
         * Sections eligible for More, in registry order. Any of them
         * not placed in a slot or already in More is appended to
         * More — so a section added by an update (Clock, G11) shows
         * up for existing users instead of hiding until they reset
         * navigation. Hiding stays possible via moreHidden.
         */
        moreEligibleIds: List<String> = emptyList()
    ): NavigationConfig {
        val seen = mutableSetOf<String>()
        val cleanSlots = (slots + List(4) { null }).take(4).map { id ->
            when {
                id == null || id == mainId || id !in knownIds -> null
                !seen.add(id) -> null
                else -> id
            }
        }
        fun cleanList(ids: List<String>): List<String> =
            ids.filter { it != mainId && it in knownIds }.distinct()
        val cleanedMore = cleanList(moreEntries)
        val placed = cleanSlots.filterNotNull().toSet() + cleanedMore
        val appended = moreEligibleIds.filter {
            it != mainId && it in knownIds && it !in placed
        }.distinct()
        return copy(
            slots = cleanSlots,
            moreEntries = cleanedMore + appended,
            moreHidden = moreHidden.filter { it in knownIds }.toSet(),
            sideEntries = cleanList(sideEntries),
            startSectionId = startSectionId.takeIf { it in knownIds } ?: mainId,
            customLabels = customLabels.filterKeys { it in knownIds },
            customIcons = customIcons.filterKeys { it in knownIds }
        )
    }

    /** Slots actually rendered: in MAIN_PLUS_3_MORE the 4th becomes More. */
    fun visibleSlots(): List<String?> =
        if (mode == NavMode.MAIN_PLUS_4) slots else slots.take(3)

    fun visibleMore(): List<String> = moreEntries.filter { it !in moreHidden }

    /**
     * Puts [sectionId] in slot [index] (null empties it, MT5). A section
     * already in another slot moves instead of duplicating.
     */
    fun withSlot(index: Int, sectionId: String?): NavigationConfig {
        require(index in 0..3) { "slot index out of range: $index" }
        val next = slots.mapIndexed { i, current ->
            when {
                i == index -> sectionId
                current != null && current == sectionId -> null
                else -> current
            }
        }
        return copy(slots = next)
    }

    fun withMoreHidden(sectionId: String, hidden: Boolean): NavigationConfig =
        copy(moreHidden = if (hidden) moreHidden + sectionId else moreHidden - sectionId)

    /** Moves an entry inside More/side order; out-of-range is a no-op. */
    fun moveMore(from: Int, to: Int): NavigationConfig =
        copy(moreEntries = moreEntries.moved(from, to))

    fun moveSide(from: Int, to: Int): NavigationConfig =
        copy(sideEntries = sideEntries.moved(from, to))

    fun labelFor(sectionId: String, fallback: String): String =
        customLabels[sectionId]?.takeIf { it.isNotBlank() } ?: fallback

    fun iconKeyFor(sectionId: String, fallback: String): String =
        customIcons[sectionId]?.takeIf { it.isNotBlank() } ?: fallback

    /** Compact single-string form for preferences/backup. */
    fun encode(): String {
        fun list(ids: List<String?>): String = ids.joinToString(",") { it ?: "-" }
        fun map(m: Map<String, String>): String = m.entries.joinToString(",") { (k, v) ->
            k + "=" + Base64.getUrlEncoder().withoutPadding()
                .encodeToString(v.toByteArray(Charsets.UTF_8))
        }
        return listOf(
            "v1",
            mode.name,
            list(slots),
            list(moreEntries),
            list(moreHidden.sorted()),
            list(sideEntries),
            if (sideEnabled) "1" else "0",
            startSectionId,
            lastMainMode.name,
            map(customLabels),
            map(customIcons)
        ).joinToString(";")
    }

    companion object {
        /** Tolerant decode: anything unreadable falls back field by field. */
        fun decode(raw: String?): NavigationConfig {
            if (raw.isNullOrBlank()) return NavigationConfig()
            val parts = raw.split(";")
            fun part(i: Int): String = parts.getOrNull(i).orEmpty()
            fun list(i: Int): List<String> =
                part(i).split(",").filter { it.isNotBlank() && it != "-" }
            fun slots(i: Int): List<String?> =
                part(i).split(",").map { it.takeIf { v -> v.isNotBlank() && v != "-" } }
            fun map(i: Int): Map<String, String> = part(i).split(",")
                .mapNotNull { entry ->
                    val eq = entry.indexOf('=')
                    if (eq <= 0) null else runCatching {
                        entry.substring(0, eq) to String(
                            Base64.getUrlDecoder().decode(entry.substring(eq + 1)),
                            Charsets.UTF_8
                        )
                    }.getOrNull()
                }.toMap()
            return NavigationConfig(
                slots = (slots(2) + List(4) { null }).take(4),
                mode = runCatching { NavMode.valueOf(part(1)) }
                    .getOrDefault(NavMode.MAIN_PLUS_4),
                moreEntries = list(3),
                moreHidden = list(4).toSet(),
                sideEntries = list(5),
                sideEnabled = part(6) != "0",
                startSectionId = part(7).ifBlank { "main" },
                lastMainMode = runCatching { MainMode.valueOf(part(8)) }
                    .getOrDefault(MainMode.DASHBOARD),
                customLabels = map(9),
                customIcons = map(10)
            )
        }
    }
}

private fun List<String>.moved(from: Int, to: Int): List<String> {
    if (from !in indices || to !in indices || from == to) return this
    val next = toMutableList()
    next.add(to, next.removeAt(from))
    return next
}

/** A named, ready-made navigation arrangement (simple editing; full editing stays). */
data class NavPreset(val id: String, val titleEn: String, val titleAr: String, val config: NavigationConfig)

/** What one Back press does in the shell, innermost surface first. */
enum class ShellBackAction { CLOSE_MORE, CLOSE_SIDE, GO_TO_MAIN, CONFIRM_EXIT }

fun shellBackAction(
    moreOpen: Boolean,
    sideOpen: Boolean,
    onMain: Boolean
): ShellBackAction = when {
    moreOpen -> ShellBackAction.CLOSE_MORE
    sideOpen -> ShellBackAction.CLOSE_SIDE
    !onMain -> ShellBackAction.GO_TO_MAIN
    else -> ShellBackAction.CONFIRM_EXIT
}
