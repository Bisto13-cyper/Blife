package com.blife_os.bisto.core

/**
 * How the sheet shelf is laid out once sheets can be grouped.
 *
 * Ungrouped sheets come first, then one section per group in the order he made them. A sheet whose
 * group no longer exists shows up as ungrouped rather than vanishing, and a group with nothing in
 * it still shows, so an empty group he just made is visible instead of looking like it failed.
 */
data class SheetSection(
    val groupId: Long,
    val title: String,
    val sheetIds: List<Long>,
    /** Groups that sit inside this one, in the order he made them. */
    val childGroupIds: List<Long> = emptyList()
)

/** A group as the tree needs it: its identity, its name, and where it hangs. */
data class GroupRef(val id: Long, val name: String, val parentId: Long = 0L)

object SheetGroups {

    const val NO_GROUP = 0L

    /** A name is usable when it is not blank and no other group already uses it. */
    fun nameProblem(name: String, existing: List<Pair<Long, String>>, selfId: Long = 0L): GroupNameProblem? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> GroupNameProblem.EMPTY
            trimmed.length > 40 -> GroupNameProblem.TOO_LONG
            existing.any { it.first != selfId && it.second.equals(trimmed, ignoreCase = true) } ->
                GroupNameProblem.DUPLICATE
            else -> null
        }
    }

    /**
     * The shelf: ungrouped sheets in their own order, then every group with the sheets that point
     * at it. A sheet pointing at a group that is gone is treated as ungrouped.
     */
    fun arrange(
        sheets: List<Pair<Long, Long>>,
        groups: List<Pair<Long, String>>
    ): List<SheetSection> {
        val known = groups.map { it.first }.toSet()
        val ungrouped = sheets.filter { it.second == NO_GROUP || it.second !in known }.map { it.first }
        val sections = mutableListOf<SheetSection>()
        if (ungrouped.isNotEmpty()) {
            sections += SheetSection(NO_GROUP, "", ungrouped)
        }
        groups.forEach { (id, name) ->
            sections += SheetSection(id, name, sheets.filter { it.second == id }.map { it.first })
        }
        return sections
    }


    // ---------- nested groups ----------
    //
    // Groups can sit inside other groups, with no depth limit. Everything below is tree work over
    // the flat list the database gives back: a group knows its parent, and the shelf asks one level
    // at a time rather than holding a second copy of the shape.

    /** The groups that sit directly inside [parentId], in their stored order. */
    fun children(groups: List<GroupRef>, parentId: Long): List<GroupRef> =
        groups.filter { it.parentId == parentId }.sortedBy { it.id }

    /** Every group from the shelf down to [groupId], so the screen can draw a path back up. */
    fun path(groups: List<GroupRef>, groupId: Long): List<GroupRef> {
        val byId = groups.associateBy { it.id }
        val walked = mutableListOf<GroupRef>()
        var current = byId[groupId]
        var guard = 0
        while (current != null && guard++ < 100) {
            walked.add(0, current)
            current = byId[current.parentId]
        }
        return walked
    }

    /** [groupId] and everything inside it, at any depth. */
    fun subtree(groups: List<GroupRef>, groupId: Long): Set<Long> {
        val found = mutableSetOf(groupId)
        var added = true
        while (added) {
            added = false
            groups.forEach { group ->
                if (group.parentId in found && group.id !in found) {
                    found += group.id
                    added = true
                }
            }
        }
        return found
    }

    /**
     * True when [groupId] may be put inside [parentId]. A group cannot go inside itself or inside
     * one of its own children: that would cut that branch off the tree and lose it.
     */
    fun canMove(groups: List<GroupRef>, groupId: Long, parentId: Long): Boolean {
        if (groupId == NO_GROUP) return false
        if (parentId == groupId) return false
        if (parentId == NO_GROUP) return true
        return parentId !in subtree(groups, groupId)
    }

    /** A name is usable among the groups that would sit beside it. */
    fun nameProblemAmong(
        name: String,
        siblings: List<Pair<Long, String>>,
        selfId: Long = 0L
    ): GroupNameProblem? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> GroupNameProblem.EMPTY
            trimmed.length > 40 -> GroupNameProblem.TOO_LONG
            siblings.any { it.first != selfId && it.second.equals(trimmed, ignoreCase = true) } ->
                GroupNameProblem.DUPLICATE
            else -> null
        }
    }

    /**
     * One level of the shelf: the sheets that live at this level with no group of their own, then
     * each group inside this level with the sheets that point at it, and the groups nested in it.
     * A sheet pointing at a group that is gone is shown at the shelf rather than vanishing.
     */
    /**
     * The sheets that live directly in [parentId]. `level` answers "what is inside this level" with
     * its child groups, and it deliberately leaves a group's own sheets to this function, because
     * those are the level's contents, not one of its sections.
     */
    fun sheetsHere(sheets: List<Pair<Long, Long>>, parentId: Long): List<Long> =
        sheets.filter { (_, groupId) -> groupId == parentId }.map { it.first }

    fun level(
        sheets: List<Pair<Long, Long>>,
        groups: List<GroupRef>,
        parentId: Long
    ): List<SheetSection> {
        val known = groups.map { it.id }.toSet()
        val here = groups.filter { group ->
            val parent = if (group.parentId in known || group.parentId == NO_GROUP) group.parentId else NO_GROUP
            parent == parentId
        }.sortedBy { it.id }
        // A sheet with no group, or one whose group is gone, belongs to the shelf itself.
        val loose = if (parentId == NO_GROUP) {
            sheets.filter { (_, groupId) -> groupId == NO_GROUP || groupId !in known }.map { it.first }
        } else {
            emptyList()
        }
        val sections = mutableListOf<SheetSection>()
        if (loose.isNotEmpty()) sections += SheetSection(NO_GROUP, "", loose)
        here.forEach { group ->
            sections += SheetSection(
                groupId = group.id,
                title = group.name,
                sheetIds = sheets.filter { it.second == group.id }.map { it.first },
                childGroupIds = groups.filter { it.parentId == group.id }.map { it.id }.sorted()
            )
        }
        return sections
    }

    /** What making or renaming a group produced, so the screen can say it plainly. */
    sealed interface NameResult {
        data class Made(val name: String) : NameResult
        data class Refused(val reason: Refusal) : NameResult
    }

    enum class Refusal { EMPTY, TOO_LONG, DUPLICATE }
}

enum class GroupNameProblem { EMPTY, TOO_LONG, DUPLICATE }
