package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Phase 3 Smart Color Engine + Table Colors: pure core behaviour. */
class SmartColorsTest {

    // ---------- HSL / adjustments ----------

    @Test
    fun hslRoundTrips() {
        listOf(
            "#FF0000", "#00FF00", "#0000FF", "#1D7A8C", "#F59E0B",
            "#000000", "#FFFFFF", "#808080", "#123456", "#ABCDEF"
        ).forEach { hex ->
            val hsl = BlifeColor.hslOf(hex)!!
            assertEquals(hex, BlifeColor.hexOf(hsl))
        }
        val red = BlifeColor.hslOf("#FF0000")!!
        assertEquals(0f, red.hue, 0.01f)
        assertEquals(1f, red.saturation, 0.01f)
        assertEquals(0.5f, red.lightness, 0.01f)
        assertNull(BlifeColor.hslOf("junk"))
        assertNull(BlifeColor.hslOf(null))
        // NaN inputs clamp instead of producing garbage.
        assertEquals("#000000", BlifeColor.hexOf(BlifeColor.Hsl(Float.NaN, Float.NaN, Float.NaN)))
    }

    @Test
    fun lightenDarkenSaturationAndTintsShades() {
        assertTrue(
            BlifeColor.hslOf(BlifeColor.lighten("#336699", 0.2f))!!.lightness >
                BlifeColor.hslOf("#336699")!!.lightness
        )
        assertTrue(
            BlifeColor.hslOf(BlifeColor.darken("#336699", 0.2f))!!.lightness <
                BlifeColor.hslOf("#336699")!!.lightness
        )
        assertEquals("#FFFFFF", BlifeColor.lighten("#336699", 5f))
        assertEquals("#000000", BlifeColor.darken("#336699", 5f))
        val gray = BlifeColor.adjustSaturation("#FF0000", -1f)!!
        assertEquals(0f, BlifeColor.hslOf(gray)!!.saturation, 0.02f)
        assertNull(BlifeColor.lighten("nope"))
        assertNull(BlifeColor.adjustSaturation("#12345", 0.1f))
        val tints = BlifeColor.tints("#336699", 4)
        assertEquals(4, tints.size)
        assertTrue(tints.zipWithNext().all { (a, b) ->
            BlifeColor.hslOf(a)!!.lightness < BlifeColor.hslOf(b)!!.lightness
        })
        val shades = BlifeColor.shades("#336699", 4)
        assertTrue(shades.zipWithNext().all { (a, b) ->
            BlifeColor.hslOf(a)!!.lightness > BlifeColor.hslOf(b)!!.lightness
        })
        assertTrue(BlifeColor.tints("junk").isEmpty())
        assertTrue(BlifeColor.shades("#336699", 0).isEmpty())
    }

    // ---------- harmony ----------

    @Test
    fun harmonyIsDeterministicAndHueCorrect() {
        val base = "#FF0000"
        BlifeColor.Harmony.entries.forEach { kind ->
            assertEquals(BlifeColor.harmony(base, kind), BlifeColor.harmony(base, kind))
            assertTrue(BlifeColor.harmony(base, kind).all { BlifeColor.isValid(it) })
        }
        fun hue(hex: String) = BlifeColor.hslOf(hex)!!.hue
        val complementary = BlifeColor.harmony(base, BlifeColor.Harmony.COMPLEMENTARY)
        assertEquals(base, complementary.first())
        assertEquals(180f, hue(complementary[1]), 1f)
        val triadic = BlifeColor.harmony(base, BlifeColor.Harmony.TRIADIC)
        assertEquals(listOf(0f, 120f, 240f), triadic.map { hue(it) }.map { it.toInt().toFloat() })
        val tetradic = BlifeColor.harmony(base, BlifeColor.Harmony.TETRADIC)
        assertEquals(4, tetradic.size)
        assertEquals(60f, hue(tetradic[1]), 1f)
        val analogous = BlifeColor.harmony(base, BlifeColor.Harmony.ANALOGOUS)
        assertEquals(330f, hue(analogous[0]), 1f)
        val mono = BlifeColor.harmony("#336699", BlifeColor.Harmony.MONOCHROMATIC)
        assertTrue(mono.all { abs(hue(it) - hue("#336699")) < 2f })
        val shadesTints = BlifeColor.harmony("#336699", BlifeColor.Harmony.SHADES_TINTS)
        assertEquals(5, shadesTints.size)
        assertEquals("#336699", shadesTints[2])
        assertTrue(BlifeColor.harmony("junk", BlifeColor.Harmony.TRIADIC).isEmpty())
    }

    // ---------- contrast analyzer ----------

    @Test
    fun contrastRatiosMatchKnownValues() {
        // WCAG reference values.
        assertEquals(21.0, Contrast.ratio(Contrast.BLACK, Contrast.WHITE), 0.01)
        assertEquals(1.0, Contrast.ratio(Contrast.WHITE, Contrast.WHITE), 0.001)
        val gray767676 = Contrast.analyze(
            "#767676", "#FFFFFF", Contrast.Context.TEXT_ON_BACKGROUND
        )!!
        assertEquals(4.54, gray767676.ratio, 0.02)
        assertEquals(Contrast.Level.GOOD, gray767676.level)
        assertNull(gray767676.suggestion)
        val gray999 = Contrast.analyze(
            "#8A8A8A", "#FFFFFF", Contrast.Context.TEXT_ON_BACKGROUND
        )!!
        assertEquals(Contrast.Level.WARNING, gray999.level)
        val near = Contrast.analyze(
            "#FEFEFE", "#FFFFFF", Contrast.Context.TEXT_ON_BACKGROUND
        )!!
        assertEquals(Contrast.Level.CRITICAL, near.level)
        // Same pair, graphic threshold: 3:1 passes as a border.
        val border = Contrast.analyze(
            "#949494", "#FFFFFF", Contrast.Context.BORDER_ON_BACKGROUND
        )!!
        assertEquals(Contrast.Level.GOOD, border.level)
        assertNull(Contrast.analyze("junk", "#FFFFFF", Contrast.Context.TEXT_ON_BACKGROUND))
        assertNull(Contrast.analyze("#000000", null, Contrast.Context.TEXT_ON_BACKGROUND))
    }

    @Test
    fun suggestionPassesWithMinimalLightnessChange() {
        listOf(
            "#999999" to "#FFFFFF", "#777777" to "#888888",
            "#336699" to "#224466", "#F59E0B" to "#FEF3C7",
            "#EEEEEE" to "#DDDDDD", "#111111" to "#222222"
        ).forEach { (fg, bg) ->
            val analysis = Contrast.analyze(fg, bg, Contrast.Context.TEXT_ON_BACKGROUND)!!
            if (analysis.level == Contrast.Level.GOOD) return@forEach
            val suggestion = analysis.suggestion
            assertNotNull("no suggestion for $fg on $bg", suggestion)
            val rechecked = Contrast.analyze(
                suggestion, bg, Contrast.Context.TEXT_ON_BACKGROUND
            )!!
            assertEquals(
                "suggestion $suggestion for $fg on $bg must pass",
                Contrast.Level.GOOD, rechecked.level
            )
            // Hue is preserved (lightness-only move), within rounding.
            val hueDelta = abs(
                BlifeColor.hslOf(suggestion)!!.hue - BlifeColor.hslOf(fg)!!.hue
            )
            assertTrue(hueDelta < 3f || hueDelta > 357f)
        }
        // Already passing: returned untouched.
        assertEquals("#000000", Contrast.suggest("#000000", "#FFFFFF"))
        assertNull(Contrast.suggest("junk", "#FFFFFF"))
    }

    // ---------- palettes ----------

    @Test
    fun paletteOperations() {
        var palettes = Palettes.create(emptyList(), "Ocean", listOf("#0B3D5C"), 1L)
        palettes = Palettes.create(palettes, "Ocean", listOf("#FF0000", "junk"), 2L)
        assertEquals(2, palettes.size)
        assertEquals("Ocean 2", palettes[1].name)
        assertEquals(listOf("#FF0000"), palettes[1].colors)
        val id = palettes[0].id
        palettes = Palettes.addColor(palettes, id, "#1D7A8C")
        palettes = Palettes.addColor(palettes, id, "#1D7A8C") // duplicate: no-op
        palettes = Palettes.addColor(palettes, id, "junk")
        assertEquals(2, palettes[0].colors.size)
        palettes = Palettes.moveColor(palettes, id, 1, 0)
        assertEquals("#1D7A8C", palettes[0].colors[0])
        palettes = Palettes.editColorAt(palettes, id, 0, "#00FF00")
        assertEquals("#00FF00", palettes[0].colors[0])
        palettes = Palettes.removeColorAt(palettes, id, 0)
        assertEquals(listOf("#0B3D5C"), palettes[0].colors)
        palettes = Palettes.rename(palettes, id, "Sea")
        assertEquals("Sea", palettes[0].name)
        palettes = Palettes.fromHarmony(
            palettes, "#FF0000", BlifeColor.Harmony.TRIADIC, "Tri", 3L
        )
        assertEquals(3, palettes.size)
        assertEquals(3, palettes[2].colors.size)
        palettes = Palettes.delete(palettes, id)
        assertEquals(2, palettes.size)
        assertTrue(palettes.none { it.id == id })
    }

    @Test
    fun paletteCodecRoundTripAndMalformed() {
        val palettes = Palettes.create(
            emptyList(), "Ocean \"deep\"", listOf("#0B3D5C", "#1D7A8C"), 42L
        )
        val encoded = Palettes.encode(palettes)
        assertTrue(encoded.contains("\"version\":1"))
        assertEquals(palettes, Palettes.decode(encoded))
        assertEquals(palettes, Palettes.parse(encoded))
        // Malformed / wrong kind / future version: refused for import,
        // empty (never a crash) for stored decode.
        assertNull(Palettes.parse("{not json"))
        assertNull(Palettes.parse("""{"kind":"other","version":1,"palettes":[]}"""))
        assertNull(
            Palettes.parse("""{"kind":"blife.palettes","version":99,"palettes":[]}""")
        )
        assertTrue(Palettes.decode("{broken").isEmpty())
        assertTrue(Palettes.decode(null).isEmpty())
        // Invalid colours inside a valid file are dropped, palette kept.
        val mixed = Palettes.parse(
            """{"kind":"blife.palettes","version":1,"palettes":[
               {"id":"x","name":"M","colors":["#FF0000","junk","#00FF00"]}]}"""
        )!!
        assertEquals(listOf("#FF0000", "#00FF00"), mixed[0].colors)
    }

    @Test
    fun paletteTextImportExportAndMerge() {
        val palette = Palettes.Palette("p-1", "Ocean", listOf("#0B3D5C", "#1D7A8C"))
        val text = Palettes.exportText(palette)
        val imported = Palettes.importAny(text, 7L)!!
        assertEquals("Ocean", imported[0].name)
        assertEquals(palette.colors, imported[0].colors)
        val inline = Palettes.importAny("#FF0000, #00FF00 #0000FF", 8L)!!
        assertEquals(3, inline[0].colors.size)
        assertNull(Palettes.importAny("no colours here", 9L))
        assertNull(Palettes.importAny("{broken json", 9L))
        // Merge never overwrites: colliding id/name get fresh ones.
        val merged = Palettes.merge(listOf(palette), listOf(palette), 100L)
        assertEquals(2, merged.size)
        assertTrue(merged[0].id != merged[1].id)
        assertEquals("Ocean 2", merged[1].name)
    }

    // ---------- table styles ----------

    @Test
    fun tableStyleCodecOldInvalidAndRoundTrip() {
        // Old data (pre-Phase-3 keys only) parses with legacy meanings.
        val old = Tables.parseColors(
            "tableWidths=120-160,tableBg=#FFFFFF,tableHeader=#EEEEEE," +
                "tableBorder=#999999,tableText=#111111"
        )
        assertEquals("#FFFFFF", old.background)
        assertEquals("#EEEEEE", old.header)
        assertEquals("#111111", old.text)
        assertNull(old.headerText)
        assertNull(old.alternateRow)
        // Invalid values are safe defaults; unknown parts survive encode.
        val invalid = Tables.parseColors(
            "tableBg=junk,tableHeader=#12345,tableStyleV=99,other=keep"
        )
        assertNull(invalid.background)
        assertNull(invalid.header)
        val full = Tables.TableColors(
            background = "#FFFFFF", header = "#1F3864", border = "#B4C2DF",
            text = "#1F2A37", headerText = "#FFFFFF", cellBackground = "#FFFFFF",
            alternateRow = "#EDF1F8", selectedCell = "#D3DEF2"
        )
        val encoded = Tables.encodeColors("tableWidths=120-160,other=keep", full)
        assertTrue(encoded.contains("tableStyleV=1"))
        assertTrue(encoded.contains("tableWidths=120-160"))
        assertTrue(encoded.contains("other=keep"))
        assertEquals(full, Tables.parseColors(encoded))
        // Clearing removes every colour key but keeps the rest of the data.
        assertEquals(
            "tableWidths=120-160,other=keep",
            Tables.encodeColors(encoded, Tables.TableColors())
        )
        // Per-table independence is just data: two encodings don't interfere.
        val a = Tables.encodeColors("", Tables.TableStylePreset.DARK.colors)
        val b = Tables.encodeColors("", Tables.TableStylePreset.SOFT.colors)
        assertTrue(Tables.parseColors(a) != Tables.parseColors(b))
    }

    @Test
    fun tablePresetsAndSavedStyles() {
        Tables.TableStylePreset.entries.forEach { preset ->
            assertTrue(preset.colors.any)
            // Every preset's own text pairs pass their thresholds.
            val issues = Tables.tableContrastIssues(preset.colors, "#000000", "#FFFFFF")
            assertTrue("${preset.name} issues: $issues", issues.isEmpty())
            assertEquals(
                preset.colors,
                Tables.parseColors(Tables.encodeColors("", preset.colors))
            )
        }
        var saved = Tables.withSavedTableStyle(
            emptyList(),
            Tables.SavedTableStyle("Mine", Tables.TableStylePreset.SOFT.colors)
        )
        saved = Tables.withSavedTableStyle(
            saved,
            Tables.SavedTableStyle("mine", Tables.TableStylePreset.DARK.colors)
        )
        assertEquals(1, saved.size) // same name updates
        assertEquals(Tables.TableStylePreset.DARK.colors, saved[0].colors)
        val roundTrip = Tables.decodeTableStyles(Tables.encodeTableStyles(saved))
        assertEquals(saved, roundTrip)
        assertTrue(Tables.decodeTableStyles("{broken").isEmpty())
        assertTrue(Tables.decodeTableStyles(null).isEmpty())
        val style = Tables.TableStylePreset.COLORFUL.colors
        assertEquals(style, Tables.decodeTableStyle(Tables.encodeTableStyle(style)))
        assertEquals(Tables.TableColors(), Tables.decodeTableStyle("junk"))
        assertEquals(Tables.TableColors(), Tables.decodeTableStyle(null))
    }

    @Test
    fun tableContrastIssuesFlagOnlyExplicitWeakPairs() {
        // Unstyled: theme pairs are not second-guessed.
        assertTrue(
            Tables.tableContrastIssues(Tables.TableColors(), "#FEFEFE", "#FFFFFF")
                .isEmpty()
        )
        val weak = Tables.TableColors(
            header = "#FFFFFF", headerText = "#EEEEEE",
            cellBackground = "#FFFFFF", text = "#DDDDDD"
        )
        val issues = Tables.tableContrastIssues(weak, "#000000", "#FFFFFF")
        assertEquals(2, issues.size)
        assertTrue(issues.all { it.level != Contrast.Level.GOOD })
        assertTrue(issues.all { it.suggestion != null })
    }
}
