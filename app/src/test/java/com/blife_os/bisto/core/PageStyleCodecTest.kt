package com.blife_os.bisto.core

import com.blife_os.bisto.data.prefs.Preferences.PageStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The page style is re-read from the settings store every time a note or idea page setting is
 * touched. An older build wrote the lettering under the same key as the text size, which left a
 * string where a number was expected; reading it crashed the editor. These tests hold that door
 * shut: whatever the store holds, reading a page style must not throw.
 */
class PageStyleCodecTest {

    private val key = "notes_page"
    private val fallback = PageStyle()

    @Test
    fun a_string_sitting_where_the_size_belongs_does_not_throw() {
        // exactly what the older build left behind: lettering ("sans") under the size key
        val stored = mapOf<String, Any?>("${key}_font" to "sans")
        val style = PageStyleCodec.decode(stored, key, fallback)
        assertEquals(fallback.fontSp, style.fontSp, 0.001f)
        assertEquals(fallback.font, style.font)
    }

    @Test
    fun written_values_come_back_unchanged() {
        val stored = mapOf<String, Any?>(
            "${key}_ink" to "r",
            "${key}_size" to 19.5f,
            "${key}_palette" to "r,g,b",
            "${key}_paper" to "ruled",
            "${key}_lettering" to "serif"
        )
        val style = PageStyleCodec.decode(stored, key, fallback)
        assertEquals("r", style.ink)
        assertEquals(19.5f, style.fontSp, 0.001f)
        assertEquals(listOf("r", "g", "b"), style.palette)
        assertEquals("ruled", style.paper)
        assertEquals("serif", style.font)
    }

    @Test
    fun wrong_types_and_junk_fall_back_instead_of_throwing() {
        val stored = mapOf<String, Any?>(
            "${key}_ink" to 42,
            "${key}_size" to listOf("x"),
            "${key}_palette" to "",
            "${key}_paper" to 3.5f,
            "${key}_lettering" to null
        )
        assertEquals(fallback, PageStyleCodec.decode(stored, key, fallback))
    }

    @Test
    fun an_empty_store_gives_the_defaults() {
        assertEquals(fallback, PageStyleCodec.decode(emptyMap<String, Any?>(), key, fallback))
    }

    @Test
    fun a_zero_negative_or_infinite_size_never_wins() {
        listOf<Any?>(0f, -3f, Float.NaN, Float.POSITIVE_INFINITY).forEach { bad ->
            val style = PageStyleCodec.decode(mapOf("${key}_size" to bad), key, fallback)
            assertTrue("size $bad leaked through", style.fontSp > 0f && style.fontSp.isFinite())
        }
    }
}
