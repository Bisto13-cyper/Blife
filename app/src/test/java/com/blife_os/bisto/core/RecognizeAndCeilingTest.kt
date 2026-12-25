package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tapping a link or a number in a card, and the ceiling on a memorization card. */
class RecognizeAndCeilingTest {

    @Test
    fun `a link is a link and a number is a number`() {
        assertEquals(SegmentKind.LINK, Recognize.kindOf("https://blife.app"))
        assertEquals(SegmentKind.LINK, Recognize.kindOf("www.example.com"))
        assertEquals(SegmentKind.LINK, Recognize.kindOf("example.com/path"))
        assertEquals(SegmentKind.NUMBER, Recognize.kindOf("+201145320667"))
        assertEquals(SegmentKind.NUMBER, Recognize.kindOf("1234"))
        assertEquals(SegmentKind.EMAIL, Recognize.kindOf("him@blife.app"))
        assertEquals(SegmentKind.TEXT, Recognize.kindOf("hello"))
    }

    @Test
    fun `a decimal is neither a number to dial nor a website`() {
        assertEquals(SegmentKind.TEXT, Recognize.kindOf("3.5"))
        assertEquals(SegmentKind.TEXT, Recognize.kindOf("etc."))
    }

    @Test
    fun `the words and the tappable parts keep their order and lose nothing`() {
        val text = "call +201145320667 or see www.blife.app today"
        val segments = Recognize.segments(text)
        assertEquals(text, segments.joinToString("") { it.text })
        val actionable = segments.filter { it.kind != SegmentKind.TEXT }
        assertEquals(2, actionable.size)
        assertEquals("+201145320667", actionable[0].target)
        assertEquals("https://www.blife.app", actionable[1].target)
    }

    @Test
    fun `a number with no scheme is dialled as digits`() {
        val number = Segment(SegmentKind.NUMBER, "+20 (114) 532-0667")
        assertEquals("+201145320667", number.target)
    }

    @Test
    fun `a completed amount above the required one is refused`() {
        assertTrue(Progress.tooMuchDone(20.0, 25.0))
        assertFalse(Progress.tooMuchDone(20.0, 20.0))
        assertFalse(Progress.tooMuchDone(20.0, 19.5))
        assertFalse(Progress.tooMuchDone(0.0, 5.0))
    }

    @Test
    fun `what is stored never goes past the ceiling`() {
        assertEquals(20.0, Progress.clampDone(20.0, 25.0), 0.0001)
        assertEquals(15.0, Progress.clampDone(20.0, 15.0), 0.0001)
        assertEquals(0.0, Progress.clampDone(20.0, -3.0), 0.0001)
        assertEquals(5.0, Progress.clampDone(0.0, 5.0), 0.0001)
    }
}
