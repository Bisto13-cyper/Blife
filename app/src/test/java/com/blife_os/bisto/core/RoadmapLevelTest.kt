package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A level, what it holds, and when a stage is finished - the spec's sections 3 and 5. */
class RoadmapLevelTest {

    private fun required(target: Double, current: Double, confirmed: Boolean = false) =
        ContentLine(kind = ContentKind.REQUIRED, title = "Solve", target = target, current = current, confirmed = confirmed)

    @Test
    fun `reaching the target does not finish a Required line, confirming does`() {
        val atTarget = required(20.0, 20.0)
        assertTrue(Levels.awaitingConfirmation(atTarget))
        assertFalse(Levels.isComplete(atTarget))
        val confirmed = Levels.confirm(atTarget)
        assertTrue(Levels.isComplete(confirmed))
        assertFalse(Levels.awaitingConfirmation(confirmed))
    }

    @Test
    fun `half done is half, and never more than the target`() {
        assertEquals(0.5, Levels.progress(required(20.0, 10.0)), 0.001)
        assertEquals(0.999, Levels.progress(required(20.0, 40.0)), 0.001)
        assertEquals(0.0, Levels.progress(required(0.0, 0.0)), 0.001)
    }

    @Test
    fun `a counter never goes below zero and can be corrected down`() {
        val line = required(20.0, 3.0)
        assertEquals(0.0, Levels.moveCounter(line, -9.0).current, 0.001)
        assertEquals(5.0, Levels.moveCounter(line, 2.0).current, 0.001)
    }

    @Test
    fun `raising the target after finishing re-opens the line`() {
        val done = required(20.0, 20.0, confirmed = true)
        assertTrue(Levels.isComplete(done))
        val raised = Levels.setTarget(done, 30.0)
        assertFalse(Levels.isComplete(raised))
        assertFalse(raised.confirmed)
        assertEquals(30.0, raised.target, 0.001)
    }

    @Test
    fun `a recorded result completes the line whatever the result is`() {
        val line = ContentLine(kind = ContentKind.REQUIRED_RESULT, title = "Exam")
        assertFalse(Levels.isComplete(line))
        assertTrue(Levels.isComplete(Levels.recordResult(line, 12.0)))
        assertTrue(Levels.isComplete(Levels.recordResult(line, 0.0)))
        // changing the result does not undo the fact that it was done
        assertTrue(Levels.isComplete(Levels.recordResult(Levels.recordResult(line, 12.0), 15.0)))
    }

    @Test
    fun `a container holds anything but another container`() {
        assertTrue(Levels.canContain(ContentKind.CONTAINER, ContentKind.TODO))
        assertTrue(Levels.canContain(ContentKind.CONTAINER, ContentKind.SHEET))
        assertFalse(Levels.canContain(ContentKind.CONTAINER, ContentKind.CONTAINER))
        assertFalse(Levels.canContain(ContentKind.SHEET, ContentKind.TODO))
    }

    @Test
    fun `a level adds its lines up by weight and counts a container by its children`() {
        val lines = listOf(
            ContentLine(id = 1, kind = ContentKind.TODO, done = true),
            ContentLine(id = 2, kind = ContentKind.TODO, done = false),
            ContentLine(id = 3, kind = ContentKind.REQUIRED, target = 10.0, current = 5.0),
            ContentLine(id = 4, kind = ContentKind.CONTAINER, title = "Box"),
            ContentLine(id = 5, kind = ContentKind.TODO, done = true, parentId = 4)
        )
        // one done to-do, one not, half of the Required line, and a container that is wholly done:
        // 2.5 of 4 units.
        assertEquals(62.5, Levels.levelPercent(lines)!!, 0.001)
    }

    @Test
    fun `a level with nothing to do has no percentage`() {
        assertNull(Levels.levelPercent(emptyList()))
        assertNull(Levels.levelPercent(listOf(ContentLine(kind = ContentKind.TEXT, title = "intro"))))
    }

    @Test
    fun `a free percentage stops where he leaves it`() {
        val line = ContentLine(kind = ContentKind.TODO, percent = 40.0, done = false)
        assertEquals(0.0, Levels.progress(line), 0.001)
    }
}
