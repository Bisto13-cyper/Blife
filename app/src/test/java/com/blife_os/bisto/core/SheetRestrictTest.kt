package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Exams rule he asked for: a mark cannot be higher than what it is out of. */
class SheetRestrictTest {

    @Test
    fun aMarkAboveTheMaximumIsSpotted() {
        assertTrue(SheetMath.overMaximum(1000.0, 100.0))
        assertFalse(SheetMath.overMaximum(100.0, 100.0))
        assertFalse(SheetMath.overMaximum(null, 100.0))
    }

    @Test
    fun restrictingRefusesTheMark() {
        assertNull(SheetMath.acceptMark(1000.0, 100.0, restrict = true))
        assertEquals(100.0, SheetMath.acceptMark(100.0, 100.0, restrict = true))
        assertEquals(0.0, SheetMath.acceptMark(0.0, 100.0, restrict = true))
    }

    @Test
    fun withoutRestrictingABonusMarkIsKept() {
        assertEquals(110.0, SheetMath.acceptMark(110.0, 100.0, restrict = false))
    }

    @Test
    fun anEmptyMaximumCannotRefuseAnything() {
        assertEquals(50.0, SheetMath.acceptMark(50.0, null, restrict = true))
        assertEquals(50.0, SheetMath.acceptMark(50.0, 0.0, restrict = true))
    }
}
