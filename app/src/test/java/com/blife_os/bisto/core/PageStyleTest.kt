package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The colours of a page, checked with arithmetic instead of a screenshot. */
class PageStyleTest {

    private val lightGround = 0xFFF5F6F8L
    private val darkGround = 0xFF0A0B0DL
    private val amoledGround = 0xFF000000L

    private val accents = listOf(
        0xFFC9D1DCL, // silver
        0xFF7AA2FFL, // blue
        0xFF57C88AL, // green
        0xFFE7B24BL, // amber
        0xFFFF6B6BL, // red
        0xFF2E5AA8L, // navy
        0xFFB60C26L, // crimson
        0xFF006A4EL, // emerald
        0xFFCD9575L  // rose
    )

    @Test
    fun blackOnBlackIsNeverChosen() {
        assertEquals(Contrast.WHITE, Contrast.readable(amoledGround))
        assertEquals(Contrast.BLACK, Contrast.readable(lightGround))
    }

    @Test
    fun aWashNeverMakesThePageUnreadable() {
        // This is the 0.17.0 bug: the wash was painted over an unknown window colour, and the
        // light theme came out grey on grey. The wash is mixed into the ground now, and every
        // accent has to keep the page readable in all three themes.
        for (accent in accents) {
            for ((ground, amount) in listOf(
                lightGround to 0.10f,
                darkGround to 0.18f,
                amoledGround to 0.18f
            )) {
                val top = Contrast.blend(ground, accent, amount)
                val ink = Contrast.readable(top)
                assertTrue(
                    "accent ${accent.toString(16)} on ${ground.toString(16)} reads",
                    Contrast.ratio(ink, top) >= Contrast.BODY
                )
            }
        }
    }

    @Test
    fun blendStaysOpaque() {
        val mixed = Contrast.blend(0xFF0A0B0DL, 0xFFC9D1DCL, 0.5f)
        assertEquals(0xFFL, (mixed shr 24) and 0xFFL)
    }

    @Test
    fun autoInkFollowsTheGround() {
        assertEquals(Contrast.BLACK, TextInk.AUTO.resolve(lightGround))
        assertEquals(Contrast.WHITE, TextInk.AUTO.resolve(amoledGround))
    }

    @Test
    fun aChosenColourIsLiftedUntilItReads() {
        val lifted = TextInk.BLACK.resolve(amoledGround)
        assertTrue(Contrast.ratio(lifted, amoledGround) >= Contrast.BODY)
        // A colour that already reads is left exactly as he chose it.
        assertEquals(0xFFE7B24BL, TextInk.AMBER.resolve(darkGround))
    }

    @Test
    fun everyWordColourCanBeSeenOnEveryGround() {
        for (ink in NoteInk.entries) {
            for (ground in listOf(lightGround, darkGround, amoledGround)) {
                val shown = Contrast.adjust(ink.argb, ground)
                assertTrue(
                    "${ink.key} on ${ground.toString(16)}",
                    Contrast.ratio(shown, ground) >= Contrast.GRAPHIC
                )
            }
        }
    }

    @Test
    fun everyWordColourSurvivesTheMarkup() {
        for (ink in NoteInk.entries) {
            val painted = NoteInkMarkup.paint("hello world", 0, 5, ink)!!
            assertEquals(listOf(ink), NoteInkMarkup.inks(painted.text))
            assertEquals("hello world", NoteInkMarkup.visible(painted.text))
        }
    }
}

/** Undo and redo, without a screen. */
class UndoStackTest {

    private fun snap(text: String) = UndoStack.Snapshot(text, text.length, text.length)

    @Test
    fun undoTakesBackOneBurst() {
        val stack = UndoStack(coalesceMs = 1000L)
        stack.record(snap(""), now = 0L)
        stack.record(snap("a"), now = 100L)
        stack.record(snap("ab"), now = 200L)
        assertTrue(stack.canUndo)
        assertEquals("", stack.undo(snap("abc"))?.text)
        assertFalse(stack.canUndo)
        assertTrue(stack.canRedo)
    }

    @Test
    fun redoPutsItBack() {
        val stack = UndoStack(coalesceMs = 1000L)
        stack.record(snap("one"), now = 0L)
        val undone = stack.undo(snap("one two"))!!
        assertEquals("one", undone.text)
        assertEquals("one two", stack.redo(snap("one"))?.text)
    }

    @Test
    fun aForcedStepIsNeverFoldedIntoTheBurst() {
        val stack = UndoStack(coalesceMs = 1000L)
        stack.record(snap("a"), now = 0L)
        stack.record(snap("ab"), now = 10L, force = true)
        assertEquals("ab", stack.undo(snap("abc"))?.text)
        assertEquals("a", stack.undo(snap("ab"))?.text)
    }

    @Test
    fun aFreshEditDropsTheRedoBranch() {
        val stack = UndoStack(coalesceMs = 1000L)
        stack.record(snap("a"), now = 0L)
        stack.undo(snap("ab"))
        assertTrue(stack.canRedo)
        stack.record(snap("other"), now = 5000L)
        assertFalse(stack.canRedo)
    }

    @Test
    fun theHistoryIsBounded() {
        val stack = UndoStack(limit = 5, coalesceMs = 0L)
        for (i in 0 until 40) stack.record(snap("line $i"), now = i.toLong())
        assertEquals(5, stack.undoDepth)
    }
}

/** The numbering bug he found: 1 2 3 4, back to 1, Return, and the list said 1 2 2 3. */
class RenumberTest {

    @Test
    fun aLineInsertedAtTheTopRenumbersTheRest() {
        val previous = "1.  a\n2.  b\n3.  c\n4.  d"
        val current = "1.  a\n\n2.  b\n3.  c\n4.  d"
        val edit = ListFormat.autoFormat(previous, current, 6)!!
        assertEquals("1.  a\n2.  \n3.  b\n4.  c\n5.  d", edit.text)
        assertEquals(10, edit.selectionStart)
    }

    @Test
    fun romanNumeralsRenumberToo() {
        val previous = "I.  a\nII.  b\nIII.  c"
        val current = "I.  a\n\nII.  b\nIII.  c"
        val edit = ListFormat.autoFormat(previous, current, 6)!!
        assertEquals("I.  a\nII.  \nIII.  b\nIV.  c", edit.text)
    }

    @Test
    fun aListThatStartsAtThreeKeepsCountingFromThree() {
        val previous = "3.  a\n4.  b"
        val current = "3.  a\n\n4.  b"
        val edit = ListFormat.autoFormat(previous, current, 6)!!
        assertEquals("3.  a\n4.  \n5.  b", edit.text)
    }

    @Test
    fun bulletsAreLeftAlone() {
        val previous = "•  a\n•  b"
        val current = "•  a\n\n•  b"
        val edit = ListFormat.autoFormat(previous, current, 5)!!
        assertEquals("•  a\n•  \n•  b", edit.text)
    }

    @Test
    fun renumberLeavesUnrelatedLinesAlone() {
        val text = "1.  a\nplain line\n2.  b"
        assertEquals(null, ListFormat.renumber(text, 0))
    }
}
