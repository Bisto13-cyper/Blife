package com.blife_os.bisto

import com.blife_os.bisto.core.PetChoice
import com.blife_os.bisto.core.PetSound
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PetSoundTest {

    @Test
    fun `the duck makes a short sound and the bear a longer one`() {
        assertEquals(0, PetSound.samples(PetChoice.NONE).size)
        val duck = PetSound.samples(PetChoice.DUCK)
        val bear = PetSound.samples(PetChoice.BEAR)
        assertEquals(PetSound.SAMPLE_RATE * PetSound.durationMs(PetChoice.DUCK) / 1000, duck.size)
        assertTrue(bear.size > duck.size)
    }

    @Test
    fun `the sound is audible and never clips past the format`() {
        listOf(PetChoice.DUCK, PetChoice.BEAR).forEach { pet ->
            val samples = PetSound.samples(pet)
            val peak = samples.maxOf { kotlin.math.abs(it.toInt()) }
            assertTrue("$pet peak $peak", peak in 8000..32767)
            assertTrue("$pet silent", samples.count { it.toInt() != 0 } > samples.size / 4)
        }
    }

    @Test
    fun `the two pets do not sound the same`() {
        val duck = PetSound.samples(PetChoice.DUCK)
        val bear = PetSound.samples(PetChoice.BEAR)
        assertTrue(duck.take(400) != bear.take(400))
    }
}
