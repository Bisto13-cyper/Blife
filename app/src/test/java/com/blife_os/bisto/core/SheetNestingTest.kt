package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Groups inside groups, with no depth limit, and no way to lose a branch.
 */
class SheetNestingTest {

    private val groups = listOf(
        GroupRef(1, "Term 1"),
        GroupRef(2, "Maths", parentId = 1),
        GroupRef(3, "Algebra", parentId = 2),
        GroupRef(4, "Term 2")
    )

    @Test
    fun only_the_groups_at_one_level_are_listed() {
        assertEquals(listOf(1L, 4L), SheetGroups.children(groups, 0).map { it.id })
        assertEquals(listOf(2L), SheetGroups.children(groups, 1).map { it.id })
        assertEquals(listOf(3L), SheetGroups.children(groups, 2).map { it.id })
        assertTrue(SheetGroups.children(groups, 3).isEmpty())
    }

    @Test
    fun the_path_back_to_the_shelf_is_known() {
        assertEquals(listOf("Term 1", "Maths", "Algebra"), SheetGroups.path(groups, 3).map { it.name })
        assertEquals(listOf("Term 2"), SheetGroups.path(groups, 4).map { it.name })
        assertTrue(SheetGroups.path(groups, 99).isEmpty())
    }

    @Test
    fun a_group_cannot_be_put_inside_itself_or_its_own_child() {
        assertFalse(SheetGroups.canMove(groups, 1, 1))
        assertFalse(SheetGroups.canMove(groups, 1, 2))
        assertFalse(SheetGroups.canMove(groups, 1, 3))
        assertTrue(SheetGroups.canMove(groups, 3, 1))
        assertTrue(SheetGroups.canMove(groups, 1, 0))
    }

    @Test
    fun a_subtree_is_the_group_and_everything_inside_it() {
        assertEquals(setOf(1L, 2L, 3L), SheetGroups.subtree(groups, 1))
        assertEquals(setOf(2L, 3L), SheetGroups.subtree(groups, 2))
    }

    @Test
    fun a_level_shows_its_own_sheets_then_its_groups() {
        val sheets = listOf(10L to 0L, 11L to 1L, 12L to 2L)
        val shelf = SheetGroups.level(sheets, groups, 0)
        assertEquals(SheetGroups.NO_GROUP, shelf[0].groupId)
        assertEquals(listOf(10L), shelf[0].sheetIds)
        val term1 = shelf.first { it.groupId == 1L }
        assertEquals(listOf(11L), term1.sheetIds)
        assertEquals(listOf(2L), term1.childGroupIds)
    }

    @Test
    fun a_sheet_whose_group_is_gone_shows_on_the_shelf_instead_of_vanishing() {
        val sheets = listOf(10L to 77L)
        val shelf = SheetGroups.level(sheets, groups, 0)
        assertEquals(listOf(10L), shelf.first { it.groupId == SheetGroups.NO_GROUP }.sheetIds)
    }

    @Test
    fun a_name_is_unique_among_the_groups_beside_it_only() {
        val siblingsOfOne = listOf(2L to "Maths")
        assertEquals(
            GroupNameProblem.DUPLICATE,
            SheetGroups.nameProblemAmong("maths", siblingsOfOne)
        )
        // "Term 2" exists, but it is not a sibling of Maths, so Maths may be renamed to it.
        assertEquals(null, SheetGroups.nameProblemAmong("Term 2", siblingsOfOne))
        assertEquals(GroupNameProblem.EMPTY, SheetGroups.nameProblemAmong("   ", siblingsOfOne))
    }

    @Test
    fun an_empty_level_is_still_a_level() {
        assertTrue(SheetGroups.level(emptyList(), emptyList(), 0).isEmpty())
    }

    @Test
    fun `a level knows its own sheets, not just its child groups`() {
        val groups = listOf(GroupRef(1, "Term 1", SheetGroups.NO_GROUP), GroupRef(2, "Maths", 1))
        val sheets = listOf(10L to 1L, 11L to 1L, 12L to 2L, 13L to SheetGroups.NO_GROUP)
        assertEquals(listOf(10L, 11L), SheetGroups.sheetsHere(sheets, 1L))
        assertEquals(listOf(12L), SheetGroups.sheetsHere(sheets, 2L))
        assertEquals(listOf(13L), SheetGroups.sheetsHere(sheets, SheetGroups.NO_GROUP))
        assertEquals(emptyList<Long>(), SheetGroups.sheetsHere(sheets, 99L))
        // the level itself still answers with the groups inside it
        assertEquals(listOf(2L), SheetGroups.level(sheets, groups, 1L).map { it.groupId })
    }
}
