package com.blife_os.bisto.core

/**
 * Groups of documents (notes and ideas), nested as deep as he likes.
 *
 * This mirrors the sheet shelf's tree logic in [SheetGroups] — a flat list where each group knows
 * its parent — with two additions documents need: an explicit [DocGroupRef.position] so groups can
 * be ordered by hand rather than by creation, and a search scope that can mean "this group and
 * everything under it". A group whose parent no longer exists is treated as sitting at the root
 * rather than vanishing, and no move is ever allowed to make a cycle.
 */

/** A document group as the tree needs it: identity, parent, name, and hand-chosen order. */
data class DocGroupRef(
    val id: Long,
    val parentId: Long,
    val name: String,
    val position: Int = 0
)

/** One group in a flattened tree, with how deep it sits (root groups are depth 0). */
data class DocGroupNode(val group: DocGroupRef, val depth: Int)

object DocumentGroups {

    /** Ungrouped, and the root of the tree. */
    const val NO_GROUP = 0L

    /**
     * Where a group really hangs: its parent when that parent exists, otherwise the root. A group
     * that claims to be its own parent is also put at the root, so bad data cannot hide it.
     */
    fun effectiveParentId(groups: List<DocGroupRef>, group: DocGroupRef): Long {
        if (group.parentId == NO_GROUP || group.parentId == group.id) return NO_GROUP
        return if (groups.any { it.id == group.parentId }) group.parentId else NO_GROUP
    }

    /** The groups directly inside [parentId] (0 = root, orphans included), in display order. */
    fun children(groups: List<DocGroupRef>, parentId: Long): List<DocGroupRef> =
        groups.filter { effectiveParentId(groups, it) == parentId }
            .sortedWith(compareBy({ it.position }, { it.name.lowercase() }, { it.id }))

    /** Every group from the root down to [groupId], so a screen can draw the path back up. */
    fun path(groups: List<DocGroupRef>, groupId: Long): List<DocGroupRef> {
        val byId = groups.associateBy { it.id }
        val walked = mutableListOf<DocGroupRef>()
        val seen = mutableSetOf<Long>()
        var current = byId[groupId]
        while (current != null && seen.add(current.id)) {
            walked.add(0, current)
            val parent = effectiveParentId(groups, current)
            current = if (parent == NO_GROUP) null else byId[parent]
        }
        return walked
    }

    /**
     * [groupId] and everything inside it, at any depth. The root (0) means every group; an
     * unknown id is just itself, so callers filtering by the result match nothing extra.
     */
    fun subtreeIds(groups: List<DocGroupRef>, groupId: Long): Set<Long> {
        if (groupId == NO_GROUP) return groups.map { it.id }.toSet()
        val found = mutableSetOf(groupId)
        var added = true
        while (added) {
            added = false
            groups.forEach { group ->
                if (group.id !in found && effectiveParentId(groups, group) in found) {
                    found += group.id
                    added = true
                }
            }
        }
        return found
    }

    /** Everything inside [groupId] at any depth, not counting the group itself. */
    fun descendants(groups: List<DocGroupRef>, groupId: Long): Set<Long> =
        if (groupId == NO_GROUP) groups.map { it.id }.toSet()
        else subtreeIds(groups, groupId) - groupId

    /**
     * True when group [id] may be put inside [newParentId]. A group cannot go inside itself or
     * inside one of its own descendants — that would cut the branch off the tree and lose it —
     * and both ends of the move have to be real groups (the root always is).
     */
    fun canMove(groups: List<DocGroupRef>, id: Long, newParentId: Long): Boolean {
        if (id == NO_GROUP || groups.none { it.id == id }) return false
        if (newParentId == NO_GROUP) return true
        if (newParentId == id || groups.none { it.id == newParentId }) return false
        return newParentId !in subtreeIds(groups, id)
    }

    /**
     * The group ids a search scoped to [groupId] should match, subgroups included. Scoping to
     * the root (0) means everything, ungrouped documents (group 0) included; scoping to a real
     * group means that group and its whole subtree.
     */
    fun scopeIds(groups: List<DocGroupRef>, groupId: Long): Set<Long> =
        if (groupId == NO_GROUP) groups.map { it.id }.toSet() + NO_GROUP
        else subtreeIds(groups, groupId)

    /**
     * The whole tree flattened depth-first in display order, each group with its depth. Groups
     * caught in a parent cycle (only possible from damaged data) are appended at depth 0 in
     * display order rather than dropped.
     */
    fun orderedTree(groups: List<DocGroupRef>): List<DocGroupNode> {
        val out = mutableListOf<DocGroupNode>()
        val seen = mutableSetOf<Long>()
        fun walk(parentId: Long, depth: Int) {
            children(groups, parentId).forEach { group ->
                if (!seen.add(group.id)) return@forEach
                out += DocGroupNode(group, depth)
                walk(group.id, depth + 1)
            }
        }
        walk(NO_GROUP, 0)
        groups.filter { it.id !in seen }
            .sortedWith(compareBy({ it.position }, { it.name.lowercase() }, { it.id }))
            .forEach { out += DocGroupNode(it, 0) }
        return out
    }

    /** A name is usable among the groups that would sit beside it; same rules as sheet groups. */
    fun nameProblem(name: String, siblings: List<DocGroupRef>, selfId: Long = NO_GROUP): GroupNameProblem? =
        SheetGroups.nameProblemAmong(name, siblings.map { it.id to it.name }, selfId)

    /** The position a new group appended after [siblings] should take. */
    fun nextPosition(siblings: List<DocGroupRef>): Int =
        (siblings.maxOfOrNull { it.position } ?: -1) + 1
}
