package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Document groups nest like sheet groups, with hand-chosen order and a search scope. The rules
 * that matter: no move may make a cycle, an orphaned group is shown at the root instead of
 * vanishing, and ordering is position first, then name.
 */
class DocumentGroupsTest {

    // 1 School
    //   2 Physics (position 1)
    //     4 Mechanics
    //   3 Chemistry (position 0)
    // 5 Personal
    // 6 Orphan (parent 99 is gone)
    private val groups = listOf(
        DocGroupRef(1, 0, "School", 0),
        DocGroupRef(2, 1, "Physics", 1),
        DocGroupRef(3, 1, "Chemistry", 0),
        DocGroupRef(4, 2, "Mechanics", 0),
        DocGroupRef(5, 0, "Personal", 1),
        DocGroupRef(6, 99, "Orphan", 2)
    )

    @Test
    fun childrenAreOrderedByPositionThenName() {
        assertEquals(listOf(3L, 2L), DocumentGroups.children(groups, 1).map { it.id })
        val samePosition = listOf(
            DocGroupRef(1, 0, "beta", 0),
            DocGroupRef(2, 0, "Alpha", 0),
            DocGroupRef(3, 0, "alpha", 0)
        )
        assertEquals(listOf(2L, 3L, 1L), DocumentGroups.children(samePosition, 0).map { it.id })
    }

    @Test
    fun anOrphanGroupSitsAtTheRootInsteadOfVanishing() {
        assertEquals(listOf(1L, 5L, 6L), DocumentGroups.children(groups, 0).map { it.id })
        assertEquals(0L, DocumentGroups.effectiveParentId(groups, groups.first { it.id == 6L }))
        assertEquals(listOf(6L), DocumentGroups.path(groups, 6).map { it.id })
    }

    @Test
    fun pathWalksFromTheRootDown() {
        assertEquals(listOf(1L, 2L, 4L), DocumentGroups.path(groups, 4).map { it.id })
        assertTrue(DocumentGroups.path(groups, 42).isEmpty())
    }

    @Test
    fun subtreeAndDescendantsCoverEveryDepth() {
        assertEquals(setOf(1L, 2L, 3L, 4L), DocumentGroups.subtreeIds(groups, 1))
        assertEquals(setOf(2L, 3L, 4L), DocumentGroups.descendants(groups, 1))
        assertEquals(setOf(4L), DocumentGroups.subtreeIds(groups, 4))
        assertTrue(DocumentGroups.descendants(groups, 4).isEmpty())
    }

    @Test
    fun aGroupCannotMoveIntoItselfOrItsOwnDescendants() {
        assertFalse(DocumentGroups.canMove(groups, 1, 1)) // itself
        assertFalse(DocumentGroups.canMove(groups, 1, 2)) // its child
        assertFalse(DocumentGroups.canMove(groups, 1, 4)) // its grandchild
        assertTrue(DocumentGroups.canMove(groups, 2, 5)) // sideways is fine
        assertTrue(DocumentGroups.canMove(groups, 4, 0)) // to the root is fine
        assertFalse(DocumentGroups.canMove(groups, 0, 5)) // the root is not a group
        assertFalse(DocumentGroups.canMove(groups, 42, 5)) // no such group
        assertFalse(DocumentGroups.canMove(groups, 2, 42)) // no such parent
    }

    @Test
    fun scopeIncludesSubgroupsAndRootMeansEverything() {
        assertEquals(setOf(1L, 2L, 3L, 4L), DocumentGroups.scopeIds(groups, 1))
        assertEquals(setOf(0L, 1L, 2L, 3L, 4L, 5L, 6L), DocumentGroups.scopeIds(groups, 0))
    }

    @Test
    fun theFlattenedTreeIsDepthFirstWithDepths() {
        val flat = DocumentGroups.orderedTree(groups)
        assertEquals(
            listOf(1L to 0, 3L to 1, 2L to 1, 4L to 2, 5L to 0, 6L to 0),
            flat.map { it.group.id to it.depth }
        )
    }

    @Test
    fun groupsCaughtInACycleAreStillListed() {
        val cyclic = listOf(
            DocGroupRef(1, 2, "One", 0),
            DocGroupRef(2, 1, "Two", 0),
            DocGroupRef(3, 0, "Root", 0)
        )
        val flat = DocumentGroups.orderedTree(cyclic)
        assertEquals(setOf(1L, 2L, 3L), flat.map { it.group.id }.toSet())
        // And the tree walks terminate.
        assertTrue(DocumentGroups.path(cyclic, 1).size <= 2)
        assertEquals(setOf(1L, 2L), DocumentGroups.subtreeIds(cyclic, 1))
    }

    @Test
    fun namesAreCheckedAgainstSiblingsOnly() {
        val siblings = DocumentGroups.children(groups, 1)
        assertEquals(GroupNameProblem.EMPTY, DocumentGroups.nameProblem("  ", siblings))
        assertEquals(GroupNameProblem.DUPLICATE, DocumentGroups.nameProblem("physics", siblings))
        assertNull(DocumentGroups.nameProblem("Physics", siblings, selfId = 2))
        assertNull(DocumentGroups.nameProblem("Biology", siblings))
        assertEquals(
            GroupNameProblem.TOO_LONG,
            DocumentGroups.nameProblem("x".repeat(41), siblings)
        )
    }

    @Test
    fun theNextPositionAppendsAfterTheLastSibling() {
        assertEquals(0, DocumentGroups.nextPosition(emptyList()))
        assertEquals(2, DocumentGroups.nextPosition(DocumentGroups.children(groups, 1)))
        assertEquals(3, DocumentGroups.nextPosition(DocumentGroups.children(groups, 0)))
    }
}
