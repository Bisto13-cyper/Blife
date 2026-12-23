package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Groups on the sheet shelf. These tests fix the two promises: a sheet never disappears because
 * its group did, and two groups cannot share a name.
 */
class SheetGroupsTest {

    @Test
    fun ungrouped_sheets_come_first_then_each_group_in_order() {
        val sheets = listOf(1L to 0L, 2L to 9L, 3L to 9L, 4L to 0L)
        val groups = listOf(9L to "Term one")
        val sections = SheetGroups.arrange(sheets, groups)
        assertEquals(2, sections.size)
        assertEquals(listOf(1L, 4L), sections[0].sheetIds)
        assertEquals("Term one", sections[1].title)
        assertEquals(listOf(2L, 3L), sections[1].sheetIds)
    }

    @Test
    fun a_sheet_whose_group_is_gone_shows_up_as_ungrouped_instead_of_vanishing() {
        val sections = SheetGroups.arrange(listOf(1L to 77L), emptyList())
        assertEquals(1, sections.size)
        assertEquals(listOf(1L), sections[0].sheetIds)
        assertEquals(SheetGroups.NO_GROUP, sections[0].groupId)
    }

    @Test
    fun an_empty_group_still_shows_so_a_new_one_is_visible() {
        val sections = SheetGroups.arrange(emptyList(), listOf(5L to "Empty"))
        assertEquals(1, sections.size)
        assertEquals("Empty", sections[0].title)
        assertTrue(sections[0].sheetIds.isEmpty())
    }

    @Test
    fun a_group_name_is_checked_before_it_is_made() {
        val existing = listOf(1L to "Term one")
        assertEquals(GroupNameProblem.EMPTY, SheetGroups.nameProblem("  ", existing))
        assertEquals(GroupNameProblem.TOO_LONG, SheetGroups.nameProblem("x".repeat(41), existing))
        assertEquals(GroupNameProblem.DUPLICATE, SheetGroups.nameProblem("term ONE", existing))
        assertNull(SheetGroups.nameProblem("Term two", existing))
    }

    @Test
    fun a_group_can_keep_its_own_name_when_renamed() {
        val existing = listOf(1L to "Term one")
        assertNull(SheetGroups.nameProblem("Term one", existing, selfId = 1L))
    }
}
