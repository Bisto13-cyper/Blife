package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RelationTagsTest {

    @Test
    fun `a name is stored without spaces or a leading hash`() {
        assertEquals("Family", RelationTags.clean("  #Family  "))
        assertEquals("", RelationTags.clean("   "))
    }

    @Test
    fun `a name is refused when it is empty or already there`() {
        assertEquals(TagProblem.EMPTY, RelationTags.problem("  ", listOf("Family")))
        assertEquals(TagProblem.DUPLICATE, RelationTags.problem("family", listOf("Family")))
        assertEquals(TagProblem.DUPLICATE, RelationTags.problem("#FAMILY", listOf("Family")))
        assertNull(RelationTags.problem("Work", listOf("Family")))
    }

    @Test
    fun `a colour outside the set falls back to the first one`() {
        assertEquals("#123456", RelationTags.colourOf("#123456"))
        assertEquals(RelationTags.COLOURS.first(), RelationTags.colourOf("not a colour"))
        assertEquals(RelationTags.COLOURS.first(), RelationTags.colourOf(null))
        assertEquals(RelationTags.COLOURS[2], RelationTags.colourOf(RelationTags.COLOURS[2].lowercase()))
    }

    @Test
    fun `a new tag takes a colour nothing else is using`() {
        val used = listOf(RelationTags.COLOURS[0], RelationTags.COLOURS[1])
        assertEquals(RelationTags.COLOURS[2], RelationTags.nextColour(used))
        assertEquals(RelationTags.COLOURS.first(), RelationTags.nextColour(RelationTags.COLOURS))
    }

    @Test
    fun `a card shows the tags on one line`() {
        assertEquals("family · work", RelationTags.label(listOf("family", "work")))
        assertEquals("family", RelationTags.label(listOf("family", "  ")))
        assertEquals("", RelationTags.label(emptyList()))
    }

    @Test
    fun `every offered colour is a real colour and they are all different`() {
        val parsed = RelationTags.COLOURS.map { Looks.argb(it) }
        assertEquals(RelationTags.COLOURS.size, parsed.filterNotNull().size)
        assertEquals(RelationTags.COLOURS.size, parsed.distinct().size)
        assertNotEquals(0, RelationTags.COLOURS.size)
    }
}
