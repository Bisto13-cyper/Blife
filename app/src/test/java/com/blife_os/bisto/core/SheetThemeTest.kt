package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Four colours, every one of them optional, and the app's own colours filling whatever is left out.
 */
class SheetThemeTest {

    private val appGround = 0xFF101014L
    private val appInk = 0xFFEDEDEDL

    @Test
    fun an_empty_theme_draws_the_apps_own_colours() {
        val palette = SheetThemes.resolve(SheetTheme(), appGround, appInk)
        assertEquals(appGround, palette.ground)
        assertEquals(appInk, palette.ink)
        assertFalse(palette.painted)
    }

    @Test
    fun a_chosen_ground_gets_ink_that_can_be_read_on_it() {
        val palette = SheetThemes.resolve(SheetTheme(ground = "#FFFFFF"), appGround, appInk)
        assertTrue(palette.painted)
        assertTrue(Contrast.luminance(palette.ink) < Contrast.luminance(palette.ground))
    }

    @Test
    fun every_slot_can_be_set_on_its_own() {
        val palette = SheetThemes.resolve(
            SheetTheme(header = "#123456", computed = "#654321"),
            appGround,
            appInk
        )
        assertEquals(0xFF123456L, palette.header)
        assertEquals(0xFF654321L, palette.computed)
        assertEquals(appGround, palette.ground)
    }

    @Test
    fun a_theme_survives_being_stored_and_read_back() {
        val theme = SheetTheme(name = "Night", ground = "#000000", ink = "#FFFFFF")
        val back = SheetThemes.decode(SheetThemes.encode(theme))
        assertEquals(theme, back)
    }

    @Test
    fun a_broken_stored_theme_reads_as_empty_rather_than_throwing() {
        assertEquals(SheetTheme(), SheetThemes.decode("nonsense"))
        assertEquals(SheetTheme(), SheetThemes.decode(null))
    }

    @Test
    fun saved_themes_keep_their_order_and_their_names() {
        val a = SheetTheme(name = "Night", ground = "#000000")
        val b = SheetTheme(name = "Paper", ground = "#FFFFFF")
        val stored = SheetThemes.encodeSaved(listOf(a, b))
        assertEquals(listOf("Night", "Paper"), SheetThemes.savedThemes(stored).map { it.name })
    }

    @Test
    fun saving_the_same_name_twice_replaces_it_instead_of_duplicating() {
        val first = SheetTheme(name = "Night", ground = "#000000")
        val second = SheetTheme(name = "night", ground = "#111111")
        val saved = SheetThemes.withSaved(listOf(first), second)
        assertEquals(1, saved.size)
        assertEquals("#111111", saved.first().ground)
    }

    @Test
    fun a_name_is_refused_when_it_is_blank_or_already_taken() {
        val existing = listOf(SheetTheme(name = "Night"))
        assertEquals(GroupNameProblem.EMPTY, SheetThemes.nameProblem("  ", existing))
        assertEquals(GroupNameProblem.DUPLICATE, SheetThemes.nameProblem("night", existing))
        assertEquals(null, SheetThemes.nameProblem("Paper", existing))
    }

    @Test
    fun a_theme_with_nothing_in_it_is_not_saved_as_a_name() {
        assertEquals(emptyList<SheetTheme>(), SheetThemes.savedThemes(SheetThemes.encodeSaved(listOf(SheetTheme()))))
    }
}
