package com.blife_os.bisto

import com.blife_os.bisto.core.StepState
import org.junit.Assert.assertEquals
import org.junit.Test

class StepStateTest {

    @Test
    fun `a tap walks through the four states and comes back`() {
        assertEquals(StepState.DONE, StepState.NONE.next())
        assertEquals(StepState.WRONG, StepState.DONE.next())
        assertEquals(StepState.PAUSED, StepState.WRONG.next())
        assertEquals(StepState.NONE, StepState.PAUSED.next())
    }

    @Test
    fun `four taps return to where it started`() {
        var state = StepState.NONE
        repeat(4) { state = state.next() }
        assertEquals(StepState.NONE, state)
    }

    @Test
    fun `an unknown stored value reads as no state instead of crashing`() {
        assertEquals(StepState.NONE, StepState.fromName(null))
        assertEquals(StepState.NONE, StepState.fromName("WHATEVER"))
        assertEquals(StepState.WRONG, StepState.fromName("WRONG"))
    }
}
