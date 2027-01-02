package com.blife_os.bisto.data.repository

import androidx.room.withTransaction
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.entity.DocumentGroupEntity
import kotlinx.coroutines.flow.Flow

/**
 * The tree rules for note groups and idea groups, in one place so no screen can break them:
 *
 * - A group only ever holds documents and subgroups of its own [DocumentGroupEntity.ownerKind]:
 *   note groups never contain ideas and idea groups never contain notes.
 * - A group can never be moved inside itself or inside one of its own subgroups (no cycles),
 *   and there is no imposed nesting limit.
 * - Deleting a group never deletes documents or subgroups: both move up to the deleted
 *   group's parent (or to the shelf/ungrouped when it had none).
 *
 * Every multi-row change runs in one transaction. Invalid moves (wrong kind, missing parent,
 * a cycle) throw [IllegalArgumentException] and change nothing; a blank name simply creates
 * nothing and returns 0, the way the other repositories treat blank input.
 */
class DocumentGroupRepository(private val db: BlifeDatabase) {

    private val groups = db.documentGroupDao()

    fun observeGroups(ownerKind: String): Flow<List<DocumentGroupEntity>> =
        groups.observeByOwner(ownerKind)

    suspend fun groups(ownerKind: String): List<DocumentGroupEntity> =
        groups.listByOwner(ownerKind)

    suspend fun group(id: Long): DocumentGroupEntity? = groups.byId(id)

    /**
     * Creates a group at the end of its siblings. [parentId] 0 puts it on the shelf itself.
     * Returns the new id, or 0 when [name] is blank.
     */
    suspend fun create(
        ownerKind: String,
        name: String,
        parentId: Long = 0L,
        icon: String = "",
        colour: String = ""
    ): Long {
        val clean = name.trim()
        if (clean.isEmpty()) return 0L
        requireKind(ownerKind)
        return db.withTransaction {
            requireParent(ownerKind, parentId)
            val position = (groups.maxPosition(ownerKind, parentId) ?: -1) + 1
            groups.insert(
                DocumentGroupEntity(
                    ownerKind = ownerKind,
                    parentId = parentId,
                    name = clean,
                    icon = icon,
                    colour = colour,
                    position = position
                )
            )
        }
    }

    /** Renames a group. False when the group is gone or the name is blank. */
    suspend fun rename(id: Long, name: String): Boolean {
        val clean = name.trim()
        if (clean.isEmpty()) return false
        if (groups.byId(id) == null) return false
        groups.rename(id, clean)
        return true
    }

    suspend fun setAppearance(id: Long, icon: String, colour: String): Boolean {
        if (groups.byId(id) == null) return false
        groups.setAppearance(id, icon, colour)
        return true
    }

    /**
     * Moves a group under a new parent (0 = the shelf), at the end of its new siblings.
     * Refuses, by throwing, a parent of the other kind, a missing parent, and any move that
     * would make the group its own ancestor.
     */
    suspend fun reparent(id: Long, newParentId: Long): Boolean = db.withTransaction {
        val group = groups.byId(id) ?: return@withTransaction false
        if (group.parentId == newParentId) return@withTransaction true
        requireParent(group.ownerKind, newParentId)
        require(newParentId != id) { "a group cannot sit inside itself" }
        // Walk up from the new parent: meeting the group on the way means the new parent is
        // one of its own subgroups and the move would close a cycle. The visited set also
        // stops the walk if older data somehow already contains a cycle.
        val byId = groups.listByOwner(group.ownerKind).associateBy { it.id }
        val visited = mutableSetOf<Long>()
        var cursor = newParentId
        while (cursor != 0L && visited.add(cursor)) {
            require(cursor != id) { "a group cannot move inside its own subgroup" }
            cursor = byId[cursor]?.parentId ?: 0L
        }
        val position = (groups.maxPosition(group.ownerKind, newParentId) ?: -1) + 1
        groups.setParent(id, newParentId, position)
        true
    }

    /**
     * Writes sibling order for the groups named, in the order given. Ids that are not groups
     * of this kind under this parent are ignored, so a stale list cannot corrupt the tree.
     */
    suspend fun reorder(ownerKind: String, parentId: Long, orderedIds: List<Long>) {
        requireKind(ownerKind)
        db.withTransaction {
            val siblings = groups.children(ownerKind, parentId).map { it.id }.toSet()
            orderedIds.filter { it in siblings }
                .forEachIndexed { index, id -> groups.setPosition(id, index) }
        }
    }

    /**
     * Files one document into a group (0 = ungrouped), at the end of that group. The group
     * must belong to the document's kind: a note can never land in an idea group.
     */
    suspend fun moveDocument(ownerKind: String, documentId: Long, groupId: Long): Boolean {
        requireKind(ownerKind)
        return db.withTransaction {
            if (groupId != 0L) {
                val group = groups.byId(groupId)
                    ?: throw IllegalArgumentException("group $groupId does not exist")
                require(group.ownerKind == ownerKind) {
                    "a $ownerKind cannot move into a ${group.ownerKind} group"
                }
            }
            when (ownerKind) {
                DocumentGroupEntity.OWNER_IDEA -> {
                    if (db.ideaDao().byId(documentId) == null) return@withTransaction false
                    val position = (db.ideaDao().maxPositionInGroup(groupId) ?: -1) + 1
                    db.ideaDao().setGroup(documentId, groupId, position)
                }
                else -> {
                    if (db.noteDao().byId(documentId) == null) return@withTransaction false
                    val position = (db.noteDao().maxPositionInGroup(groupId) ?: -1) + 1
                    db.noteDao().setGroup(documentId, groupId, position)
                }
            }
            true
        }
    }

    /** Writes document order inside a group, in the order given; foreign ids are ignored. */
    suspend fun reorderDocuments(ownerKind: String, groupId: Long, orderedIds: List<Long>) {
        requireKind(ownerKind)
        db.withTransaction {
            when (ownerKind) {
                DocumentGroupEntity.OWNER_IDEA -> {
                    val inside = db.ideaDao().listInGroup(groupId).map { it.id }.toSet()
                    orderedIds.filter { it in inside }
                        .forEachIndexed { index, id -> db.ideaDao().setPosition(id, index) }
                }
                else -> {
                    val inside = db.noteDao().listInGroup(groupId).map { it.id }.toSet()
                    orderedIds.filter { it in inside }
                        .forEachIndexed { index, id -> db.noteDao().setPosition(id, index) }
                }
            }
        }
    }

    /**
     * Removes a group and nothing else: its subgroups and its documents move up to its parent
     * (documents become ungrouped when it sat on the shelf). One transaction, so a failure
     * halfway cannot strand a document in a group that no longer exists.
     */
    suspend fun delete(id: Long): Boolean = db.withTransaction {
        val group = groups.byId(id) ?: return@withTransaction false
        groups.moveChildren(from = id, to = group.parentId)
        when (group.ownerKind) {
            DocumentGroupEntity.OWNER_IDEA ->
                db.ideaDao().moveAllFromGroup(from = id, to = group.parentId)
            else ->
                db.noteDao().moveAllFromGroup(from = id, to = group.parentId)
        }
        groups.deleteById(id)
        true
    }

    /**
     * The group plus every subgroup under it, for group-scoped search: searching a group
     * should find what is filed in its subgroups too.
     */
    suspend fun groupAndSubgroupIds(ownerKind: String, groupId: Long): List<Long> {
        requireKind(ownerKind)
        if (groupId == 0L) return listOf(0L)
        val childrenOf = groups.listByOwner(ownerKind).groupBy { it.parentId }
        val found = mutableListOf<Long>()
        val stack = mutableListOf(groupId)
        val visited = mutableSetOf<Long>()
        while (stack.isNotEmpty()) {
            val current = stack.removeAt(stack.lastIndex)
            if (!visited.add(current)) continue
            found += current
            childrenOf[current].orEmpty().forEach { stack += it.id }
        }
        return found
    }

    private fun requireKind(ownerKind: String) {
        require(
            ownerKind == DocumentGroupEntity.OWNER_NOTE ||
                ownerKind == DocumentGroupEntity.OWNER_IDEA
        ) { "ownerKind must be note or idea, not $ownerKind" }
    }

    private suspend fun requireParent(ownerKind: String, parentId: Long) {
        if (parentId == 0L) return
        val parent = groups.byId(parentId)
            ?: throw IllegalArgumentException("parent group $parentId does not exist")
        require(parent.ownerKind == ownerKind) {
            "a $ownerKind group cannot sit inside a ${parent.ownerKind} group"
        }
    }
}
