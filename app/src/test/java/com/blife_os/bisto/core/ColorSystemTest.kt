package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The shared colour language (spec §5): one format, one validation, everywhere. */
class ColorSystemTest {

    @Test
    fun normalizeAcceptsHexFormsAndRefusesJunk() {
        assertEquals("#FF8800", BlifeColor.normalize("#ff8800"))
        assertEquals("#FF8800", BlifeColor.normalize("FF8800"))
        assertEquals("#FF8800", BlifeColor.normalize("#F80"))
        assertEquals("#AABBCC", BlifeColor.normalize(" abc "))
        assertNull(BlifeColor.normalize(""))
        assertNull(BlifeColor.normalize(null))
        assertNull(BlifeColor.normalize("#FF88"))
        assertNull(BlifeColor.normalize("#GGGGGG"))
        assertNull(BlifeColor.normalize("#80FF8800"))
        assertNull(BlifeColor.normalize("red"))
    }

    @Test
    fun hexAndRgbStayInSync() {
        assertEquals(Triple(255, 136, 0), BlifeColor.rgb("#FF8800"))
        assertEquals("#FF8800", BlifeColor.hexOf(255, 136, 0))
        assertEquals("#000000", BlifeColor.hexOf(-5, 0, 0))
        assertEquals("#FFFFFF", BlifeColor.hexOf(300, 999, 255))
        assertEquals(0xFFFF8800L, BlifeColor.argb("#FF8800"))
        assertEquals("#FF8800", BlifeColor.hex(0x80FF8800L))
    }

    @Test
    fun channelValidationIsStrict() {
        assertEquals(0, BlifeColor.channel("0"))
        assertEquals(255, BlifeColor.channel(" 255 "))
        assertNull(BlifeColor.channel("256"))
        assertNull(BlifeColor.channel("-1"))
        assertNull(BlifeColor.channel("1.5"))
        assertNull(BlifeColor.channel(""))
        assertNull(BlifeColor.channel("12a"))
    }

    @Test
    fun hsvRoundTrips() {
        listOf("#FF0000", "#00FF00", "#0000FF", "#FF8800", "#123456", "#FFFFFF", "#000000")
            .forEach { hex ->
                val hsv = BlifeColor.hsvOf(hex)!!
                assertEquals(hex, BlifeColor.hexOf(hsv))
            }
        assertEquals(0f, BlifeColor.hsvOf("#FF0000")!!.hue, 0.01f)
        assertEquals(120f, BlifeColor.hsvOf("#00FF00")!!.hue, 0.01f)
    }

    @Test
    fun swatchesAreStructuredHuesShadesAndGrays() {
        val rows = BlifeColor.swatchRows()
        assertEquals(13, rows.size)
        // Grayscale row: white to black, no hue.
        assertEquals("#FFFFFF", rows.first().first())
        assertEquals("#000000", rows.first().last())
        rows.first().forEach { hex ->
            val (r, g, b) = BlifeColor.rgb(hex)!!
            assertTrue(r == g && g == b)
        }
        rows.drop(1).forEach { row ->
            assertEquals(8, row.size)
            row.forEach { assertTrue(BlifeColor.isValid(it)) }
        }
    }

    @Test
    fun recentMovesToFrontDedupesAndBounds() {
        var recent = emptyList<String>()
        recent = BlifeColor.withRecent(recent, "#FF0000")
        recent = BlifeColor.withRecent(recent, "#00FF00")
        recent = BlifeColor.withRecent(recent, "#ff0000")
        assertEquals(listOf("#FF0000", "#00FF00"), recent)
        // Invalid input changes nothing.
        assertEquals(recent, BlifeColor.withRecent(recent, "junk"))
        repeat(40) { i -> recent = BlifeColor.withRecent(recent, BlifeColor.hexOf(i, i, i)) }
        assertEquals(BlifeColor.RECENT_LIMIT, recent.size)
        assertEquals(recent, BlifeColor.decodeRecent(BlifeColor.encodeRecent(recent)))
    }

    @Test
    fun savedColorsNameDedupeRenameRemoveAndPersist() {
        var saved = emptyList<BlifeColor.SavedColor>()
        saved = BlifeColor.withSaved(saved, "My Blue", "#2244FF")
        saved = BlifeColor.withSaved(saved, "My Blue", "#FF0000")
        assertEquals(listOf("My Blue", "My Blue 2"), saved.map { it.name })
        // Saving the same colour again renames its entry, never duplicates.
        saved = BlifeColor.withSaved(saved, "Ocean", "#2244ff")
        assertEquals(2, saved.size)
        assertEquals("Ocean", saved.first().name)
        saved = BlifeColor.renamedSaved(saved, "#FF0000", "Ocean")
        assertEquals("Ocean 2", saved[1].name)
        saved = BlifeColor.withoutSaved(saved, "#2244FF")
        assertEquals(listOf("#FF0000"), saved.map { it.hex })
        val roundTrip = BlifeColor.decodeSaved(BlifeColor.encodeSaved(saved))
        assertEquals(saved, roundTrip)
        assertTrue(BlifeColor.decodeSaved("not json").isEmpty())
        assertTrue(BlifeColor.decodeSaved(null).isEmpty())
    }

    @Test
    fun lowContrastWarnsWithoutReplacing() {
        assertTrue(BlifeColor.lowContrast("#FFFF00", "#FFFFFF"))
        assertFalse(BlifeColor.lowContrast("#000000", "#FFFFFF"))
        assertFalse(BlifeColor.lowContrast("junk", "#FFFFFF"))
    }

    @Test
    fun inkValueResolutionKeepsExactColours() {
        val ground = 0xFFFFFFFFL
        // Exact picker colour: drawn as chosen, even when low contrast.
        assertEquals(0xFFFFFF00L, TextInk.resolveValue("#FFFF00", ground))
        // Auto reads on the ground; legacy keys still resolve; junk is auto.
        assertEquals(Contrast.BLACK, TextInk.resolveValue("auto", ground))
        assertEquals(Contrast.BLACK, TextInk.resolveValue("junk", ground))
        assertEquals(Contrast.BLACK, TextInk.resolveValue(null, ground))
        assertEquals("#FF8800", TextInk.hexOfValue("#f80".replace("f80", "FF8800")))
        assertNull(TextInk.hexOfValue("auto"))
        assertNull(TextInk.hexOfValue("r"))
    }

    @Test
    fun hexInkMarkupPaintsReadsAndClears() {
        val painted = NoteInkMarkup.paintHex("hello world", 0, 5, "#2244FF")!!
        assertEquals("[[#2244FF]]hello[[/]] world", painted.text)
        val runs = NoteInkMarkup.runs(painted.text)
        assertEquals(1, runs.size)
        assertEquals("#2244FF", runs[0].hex)
        assertEquals(0xFF2244FFL, runs[0].argb)
        assertEquals("hello world", NoteInkMarkup.visible(painted.text))
        // Painting the same colour again takes it off; another recolours.
        val off = NoteInkMarkup.paintHex(painted.text, runs[0].contentStart, runs[0].contentEnd, "#2244FF")!!
        assertEquals("hello world", off.text)
        val recolored = NoteInkMarkup.paintHex(painted.text, runs[0].contentStart, runs[0].contentEnd, "#FF0000")!!
        assertEquals("[[#FF0000]]hello[[/]] world", recolored.text)
        // Caret colour waits for the next words; clear removes markers only.
        val caret = NoteInkMarkup.paintCaretHex("ab", 1, "#00FF00")
        assertEquals("a[[#00FF00]][[/]]b", caret.text)
        val cleared = NoteInkMarkup.clear(painted.text, 0, painted.text.length)
        assertEquals("hello world", cleared.text)
        // Palette runs still read exactly as before.
        val palette = NoteInkMarkup.runs("[[r]]red[[/]]")
        assertEquals(NoteInk.RED, palette[0].ink)
        assertNull(palette[0].hex)
    }

    @Test
    fun tableColorsRoundTripBesideWidths() {
        val data = Tables.encodeWidths("", listOf(100, 160))
        val colored = Tables.encodeColors(
            data,
            Tables.TableColors(background = "#112233", header = "#445566", text = "junk")
        )
        val colors = Tables.parseColors(colored)
        assertEquals("#112233", colors.background)
        assertEquals("#445566", colors.header)
        assertNull(colors.border)
        assertNull(colors.text)
        // Widths survive a colour change and colours survive a width change.
        assertEquals(listOf(100, 160), Tables.parseWidths(colored, 2))
        val resized = Tables.encodeWidths(colored, listOf(120, 120))
        assertEquals("#112233", Tables.parseColors(resized).background)
        val cleared = Tables.encodeColors(colored, Tables.TableColors())
        assertFalse(Tables.parseColors(cleared).any)
        assertEquals(listOf(100, 160), Tables.parseWidths(cleared, 2))
    }
}
