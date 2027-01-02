package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LookTest {

    @Test
    fun `a fresh install opens on the identity default`() {
        assertTrue(Look.BLIFE.isBlife)
        // Nothing stored yet: the app opens on the identity, not on the
        // look it shipped with before it (round 3).
        assertEquals(Look.DEFAULT, Looks.decode(null))
        assertEquals(Look.DEFAULT, Looks.decode(""))
        assertEquals(Look.DEFAULT, Looks.decode("not json at all"))
        assertEquals("Centaurus A", Look.DEFAULT.name)
        // A stored look with no name is read as the original look, never
        // as the identity: an unreadable file must not restyle the app.
        assertEquals(Look.BLIFE, Looks.decode("{\"name\":\"\"}"))
    }

    @Test
    fun `there are nine presets, the identity first, each a whole look`() {
        assertEquals(9, Looks.presets.size)
        assertEquals(Looks.presets.size, Looks.presets.map { it.name }.distinct().size)
        assertEquals("Centaurus A", Looks.presets.first().name)
        assertEquals(Look.DEFAULT, Looks.presets.first())
        assertNotEquals(Looks.presets[0].background, Looks.presets[1].background)
        // The four identities lead; the looks that shipped before them stay.
        assertTrue(
            Looks.presets.map { it.name }.containsAll(
                listOf("Cigar streak", "Hoag night", "Paper light", "Blife")
            )
        )
        // Every preset carries all eight roles, not only the first four.
        Looks.presets.forEach {
            assertTrue(it.name, Looks.argb(it.paper) != null)
            assertTrue(it.name, Looks.argb(it.outline) != null)
            assertTrue(it.name, Looks.argb(it.muted) != null)
            assertTrue(it.name, Looks.argb(it.success) != null)
        }
    }

    @Test
    fun `a look survives being written to a file and read back`() {
        val mine = Looks.presets[2].copy(name = "Mine", corner = 7, shadow = 5, motion = 1)
        val text = Looks.encode(mine)
        assertEquals(mine, Looks.decode(text))
        assertTrue(Looks.isLookFile(text))
    }

    @Test
    fun `a file that is not a look is refused instead of replacing the app`() {
        assertFalse(Looks.isLookFile("{\"kind\":\"blife.looks\"}"))
        assertFalse(Looks.isLookFile("hello"))
        assertFalse(Looks.isLookFile("{\"name\":\"x\",\"corner\":4}"))
    }

    @Test
    fun `rubbish values in a file are clamped or replaced, never trusted`() {
        val text = """{"name":"Odd","dark":true,"background":"#GGGGGG","surface":"#123456",
            |"accent":"#12345","ink":"#ABCDEF","corner":99,"shadow":-4,"motion":42}""".trimMargin()
        val look = Looks.decode(text)
        assertEquals(Look.BLIFE.background, look.background)
        assertEquals(Look.BLIFE.accent, look.accent)
        assertEquals("#123456", look.surface)
        assertEquals(32, look.corner)
        assertEquals(0, look.shadow)
        assertEquals(5, look.motion)
    }

    @Test
    fun `his own looks are kept by name, replaced by name and deleted by name`() {
        val a = Looks.presets[1].copy(name = "A")
        val b = Looks.presets[2].copy(name = "B")
        var saved = Looks.withSaved(emptyList(), a)
        saved = Looks.withSaved(saved, b)
        assertEquals(listOf("A", "B"), saved.map { it.name })
        saved = Looks.withSaved(saved, a.copy(corner = 3))
        assertEquals(2, saved.size)
        assertEquals(3, saved.first { it.name == "A" }.corner)
        assertEquals(listOf("B"), Looks.without(saved, "a").map { it.name })
    }

    @Test
    fun `a saved list survives being written to preferences`() {
        val saved = listOf(Looks.presets[1].copy(name = "One"), Looks.presets[3].copy(name = "Two"))
        assertEquals(saved, Looks.decodeSaved(Looks.encodeSaved(saved)))
        assertEquals(emptyList<Look>(), Looks.decodeSaved("nonsense"))
        assertEquals(emptyList<Look>(), Looks.decodeSaved(null))
    }

    @Test
    fun `a name has to be new and not empty`() {
        assertEquals(LookNameProblem.EMPTY, Looks.nameProblem("  ", emptyList()))
        assertEquals(LookNameProblem.TAKEN, Looks.nameProblem("sand", Looks.presets))
        assertNull(Looks.nameProblem("Evening", Looks.presets))
    }

    @Test
    fun `a copy of a taken name gets a free one`() {
        assertEquals("Sand", Looks.freeName("Sand", listOf(Look.BLIFE)))
        assertEquals("Sand 2", Looks.freeName("Sand", listOf(Looks.presets[4])))
        assertEquals("Sand 3", Looks.freeName("Sand", listOf(Looks.presets[4], Looks.presets[4].copy(name = "Sand 2"))))
    }

    @Test
    fun `a colour is read and written as six hex digits`() {
        assertEquals(0xFF7AA2FFL, Looks.argb("#7AA2FF"))
        assertEquals(0xFF7AA2FFL, Looks.argb("7aa2ff"))
        assertNull(Looks.argb("#12345"))
        assertNull(Looks.argb("blue"))
        assertEquals("#7AA2FF", Looks.hex(0xFF7AA2FFL))
    }

    @Test
    fun `text that cannot be read on its ground is darkened, and a good pair is left alone`() {
        val faint = Look(name = "Faint", background = "#0A0B0D", ink = "#101112")
        assertFalse(Looks.readable(faint))
        val fixed = Looks.withReadableInk(faint)
        assertTrue(Looks.readable(fixed))
        assertNotEquals(faint.ink, fixed.ink)
        assertTrue(Looks.readable(Look.BLIFE))
        assertEquals(Look.BLIFE, Looks.withReadableInk(Look.BLIFE))
    }

    @Test
    fun `cards and captions are lifted off the ground`() {
        val raised = Looks.argb(Looks.raised(Look.BLIFE))
        val ground = Looks.argb(Look.BLIFE.background)
        val surface = Looks.argb(Look.BLIFE.surface)
        assertTrue(raised != null && ground != null && surface != null)
        assertNotEquals(ground, raised)
        assertNotEquals(surface, Looks.argb(Looks.muted(Look.BLIFE)))
    }

    @Test
    fun `movement stops at zero and gets quicker towards five`() {
        assertEquals(0f, Looks.motionScale(Look.BLIFE.copy(motion = 0)))
        assertEquals(1f, Looks.motionScale(Look.BLIFE.copy(motion = 3)))
        assertTrue(Looks.motionScale(Look.BLIFE.copy(motion = 5)) > Looks.motionScale(Look.BLIFE.copy(motion = 4)))
        assertEquals(0f, Looks.shadowAlpha(Look.BLIFE.copy(shadow = 0)))
        assertTrue(Looks.shadowAlpha(Look.BLIFE.copy(shadow = 5)) > 0.3f)
        assertEquals(0, Looks.cornerDp(Look.BLIFE.copy(corner = -3)))
        assertEquals(32, Looks.cornerDp(Look.BLIFE.copy(corner = 90)))
    }
}
