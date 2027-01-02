package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The table's colours. The rule that matters is readability: whatever ground is chosen, the words
 * on it have to be readable, and the header has to be a step away from the rows.
 */
class SheetTintTest {

    private val darkTheme = 0xFF101014L
    private val lightTheme = 0xFFFAFAFAL

    @Test
    fun the_default_look_follows_the_app() {
        val skin = SheetTints.skin(null, darkTheme, 0xFFEDEDEDL)
        assertEquals(darkTheme, skin.ground)
        assertEquals(0xFFEDEDEDL, skin.ink)
        assertEquals(false, skin.painted)
    }

    @Test
    fun glossy_black_gets_white_words() {
        val skin = SheetTints.skin("black", lightTheme, 0xFF101014L)
        assertEquals(SheetTints.BLACK_GROUND, skin.ground)
        assertEquals(Contrast.WHITE, skin.ink)
        assertTrue(skin.painted)
    }

    @Test
    fun silver_and_gold_get_dark_words() {
        listOf("silver", "gold").forEach { key ->
            val skin = SheetTints.skin(key, darkTheme, 0xFFFFFFFFL)
            assertEquals(Contrast.BLACK, skin.ink)
            assertTrue("$key header is not apart from its rows", skin.headerGround != skin.ground)
        }
    }

    @Test
    fun his_own_colour_keeps_its_words_readable() {
        val skin = SheetTints.skin("#1E88E5", darkTheme, 0xFF101014L)
        assertEquals(0xFF1E88E5L, skin.ground)
        assertTrue(Contrast.reads(skin.ink, skin.ground, Contrast.BODY))
        val pale = SheetTints.skin("#FFF59D", darkTheme, 0xFFFFFFFFL)
        assertTrue(Contrast.reads(pale.ink, pale.ground, Contrast.BODY))
    }

    @Test
    fun every_look_is_readable_against_its_ground() {
        listOf("auto", "black", "silver", "gold", "#123456", "#ABCDEF", "nonsense").forEach { key ->
            val skin = SheetTints.skin(key, lightTheme, 0xFF101014L)
            assertTrue("$key is unreadable", Contrast.reads(skin.ink, skin.ground, Contrast.BODY))
        }
    }

    @Test
    fun a_colour_is_read_in_both_short_and_long_form_and_anything_else_is_refused() {
        assertEquals(0xFF1E88E5L, SheetTints.parseHex("#1E88E5"))
        assertEquals(0xFF1E88E5L, SheetTints.parseHex("1e88e5"))
        assertEquals(0x801E88E5L, SheetTints.parseHex("#801E88E5"))
        assertNull(SheetTints.parseHex("blue"))
        assertNull(SheetTints.parseHex("#12345"))
        assertNull(SheetTints.parseHex(""))
        assertNull(SheetTints.parseHex(null))
    }

    @Test
    fun an_unknown_value_falls_back_to_the_app_look_instead_of_breaking() {
        assertEquals(SheetTintKind.AUTO, SheetTints.kindOf("something else"))
        assertEquals(SheetTintKind.AUTO, SheetTints.kindOf(null))
        assertEquals(SheetTintKind.GOLD, SheetTints.kindOf("GOLD"))
        assertNotNull(SheetTints.skin("something else", lightTheme, 0xFF101014L))
    }

    @Test
    fun a_colour_comes_back_out_in_the_shape_it_went_in() {
        assertEquals("#1E88E5", SheetTints.toHex(0xFF1E88E5L))
        assertEquals("#1E88E5", SheetTints.toHex(SheetTints.parseHex("#1E88E5")!!))
    }
}
