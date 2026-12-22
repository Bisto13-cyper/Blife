package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tags on a note or an idea, and the half-row drag in the sheets. */
class TagsTest {

    @Test
    fun tagsAreSplitAndTrimmed() {
        assertEquals(listOf("college", "math"), Tags.parse("college, math"))
        assertEquals(listOf("كلية", "مذاكرة"), Tags.parse("كلية،  مذاكرة"))
        assertEquals(emptyList<String>(), Tags.parse("   "))
    }

    @Test
    fun addingATagKeepsTheOthersAndIgnoresRepeats() {
        assertEquals("a, b", Tags.add("a", "b"))
        assertEquals("a", Tags.add("a", "A"))
        assertEquals("a", Tags.add("a", ""))
    }

    @Test
    fun aTagCanBeTakenOff() {
        assertEquals("b", Tags.remove("a, b", "A"))
        assertEquals("", Tags.remove("a", "a"))
    }

    @Test
    fun aTagIsFoundWhateverItsCase() {
        assertTrue(Tags.has("College, math", "college"))
        assertFalse(Tags.has("college", "math"))
    }

    @Test
    fun aDragMovesAfterHalfARow() {
        assertEquals(0, SheetGrid.steps(20f, 100f))
        assertEquals(1, SheetGrid.steps(50f, 100f))
        assertEquals(2, SheetGrid.steps(120f, 100f))
        assertEquals(-1, SheetGrid.steps(-60f, 100f))
        assertEquals(0, SheetGrid.steps(50f, 0f))
    }
}
