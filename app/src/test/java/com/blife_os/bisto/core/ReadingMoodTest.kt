package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 5 Reading Mood: the settings codec (defaults for anything
 * absent or unrecognised, so old installs and old backups read safely)
 * and the temporary-highlight set — apply, replace, split on remove,
 * merge touching, clamp to the block, and clear with the session.
 * Highlights are ranges over text, never edits to it: applying one
 * cannot change the document string, which is what keeps reading out
 * of undo history and autosave.
 */
class ReadingMoodTest {

    // ---------- settings codec ----------

    @Test
    fun settings_default_when_absent() {
        assertEquals(ReadingMoodSettings(), ReadingMoodSettings.decode(null))
        assertEquals(ReadingMoodSettings(), ReadingMoodSettings.decode(""))
        assertTrue(ReadingMoodSettings().enabled)
        assertTrue(ReadingMoodSettings().tempHighlightEnabled)
        assertEquals(
            ReadingMoodSettings.DEFAULT_HIGHLIGHT_COLOR,
            ReadingMoodSettings().defaultHighlightColor
        )
    }

    @Test
    fun settings_round_trip() {
        val settings = ReadingMoodSettings(
            enabled = false,
            tempHighlightEnabled = false,
            defaultHighlightColor = "#1D7A8C"
        )
        assertEquals(settings, ReadingMoodSettings.decode(settings.encode()))
    }

    @Test
    fun settings_unrecognised_fields_read_as_defaults() {
        val decoded = ReadingMoodSettings.decode("yes|maybe|not-a-colour")
        assertEquals(ReadingMoodSettings(), decoded)
        // A short/old value keeps the fields it does carry.
        val partial = ReadingMoodSettings.decode("0")
        assertFalse(partial.enabled)
        assertTrue(partial.tempHighlightEnabled)
    }

    @Test
    fun settings_colour_is_normalised_on_encode() {
        val settings = ReadingMoodSettings(defaultHighlightColor = "ffd54f")
        assertEquals(
            "#FFD54F",
            ReadingMoodSettings.decode(settings.encode())
                .defaultHighlightColor
        )
        val broken = ReadingMoodSettings(defaultHighlightColor = "junk")
        assertEquals(
            ReadingMoodSettings.DEFAULT_HIGHLIGHT_COLOR,
            ReadingMoodSettings.decode(broken.encode())
                .defaultHighlightColor
        )
    }

    @Test
    fun settings_restored_is_defaults() {
        val settings = ReadingMoodSettings(
            enabled = false,
            tempHighlightEnabled = false,
            defaultHighlightColor = "#000000"
        )
        assertEquals(ReadingMoodSettings(), settings.restored())
    }

    // ---------- temporary highlights ----------

    private fun add(
        highlights: List<TempHighlight>,
        start: Int,
        end: Int,
        color: String = "#FFD54F",
        blockId: String = "b1",
        textLength: Int = 100
    ): List<TempHighlight> =
        TempHighlights.add(highlights, blockId, start, end, color, textLength)

    @Test
    fun highlight_apply_and_read_back_per_block() {
        val highlights = add(emptyList(), 2, 7)
        assertEquals(
            listOf(TempHighlight("b1", 2, 7, "#FFD54F")),
            TempHighlights.forBlock(highlights, "b1")
        )
        assertTrue(TempHighlights.forBlock(highlights, "other").isEmpty())
        assertTrue(TempHighlights.overlapsAny(highlights, "b1", 6, 9))
        assertFalse(TempHighlights.overlapsAny(highlights, "b1", 7, 9))
        assertFalse(TempHighlights.overlapsAny(highlights, "b2", 2, 7))
    }

    @Test
    fun highlight_empty_or_out_of_range_selection_changes_nothing() {
        val highlights = add(emptyList(), 2, 7)
        assertEquals(highlights, add(highlights, 5, 5))
        assertEquals(highlights, add(highlights, 200, 300))
        assertEquals(highlights, add(highlights, 9, 4))
        assertEquals(
            highlights,
            add(highlights, 10, 12, color = "not-a-colour")
        )
    }

    @Test
    fun highlight_range_is_clamped_to_the_block() {
        val highlights = add(emptyList(), -5, 500, textLength = 20)
        assertEquals(
            listOf(TempHighlight("b1", 0, 20, "#FFD54F")),
            highlights
        )
    }

    @Test
    fun highlight_touching_same_colour_merges() {
        var highlights = add(emptyList(), 0, 5)
        highlights = add(highlights, 5, 9)
        highlights = add(highlights, 20, 25)
        highlights = add(highlights, 9, 20)
        assertEquals(
            listOf(TempHighlight("b1", 0, 25, "#FFD54F")),
            highlights
        )
    }

    @Test
    fun highlight_new_colour_replaces_only_the_overlap() {
        var highlights = add(emptyList(), 0, 30, color = "#FFD54F")
        highlights = add(highlights, 10, 20, color = "#1D7A8C")
        assertEquals(
            listOf(
                TempHighlight("b1", 0, 10, "#FFD54F"),
                TempHighlight("b1", 10, 20, "#1D7A8C"),
                TempHighlight("b1", 20, 30, "#FFD54F")
            ),
            highlights
        )
    }

    @Test
    fun highlight_remove_splits_and_leaves_other_blocks_alone() {
        var highlights = add(emptyList(), 0, 30)
        highlights = add(highlights, 0, 30, blockId = "b2")
        highlights = TempHighlights.remove(highlights, "b1", 10, 20)
        assertEquals(
            listOf(
                TempHighlight("b1", 0, 10, "#FFD54F"),
                TempHighlight("b1", 20, 30, "#FFD54F")
            ),
            TempHighlights.forBlock(highlights, "b1")
        )
        assertEquals(
            listOf(TempHighlight("b2", 0, 30, "#FFD54F")),
            TempHighlights.forBlock(highlights, "b2")
        )
        // Removing where nothing is highlighted, or an empty range,
        // is a no-op.
        assertEquals(
            highlights,
            TempHighlights.remove(highlights, "b1", 10, 20)
        )
        assertEquals(
            highlights,
            TempHighlights.remove(highlights, "b1", 5, 5)
        )
    }

    @Test
    fun highlight_remove_whole_range_clears_that_block() {
        var highlights = add(emptyList(), 2, 7)
        highlights = TempHighlights.remove(highlights, "b1", 0, 100)
        assertTrue(highlights.isEmpty())
    }

    @Test
    fun highlights_clear_with_the_session() {
        val highlights = add(add(emptyList(), 0, 5), 10, 15)
        assertTrue(highlights.isNotEmpty())
        assertTrue(TempHighlights.clear().isEmpty())
    }

    @Test
    fun highlight_never_touches_the_document_text() {
        // The contract reading relies on: highlights are ranges over
        // the shown text, applied and removed without the string (and
        // therefore undo/autosave) ever seeing a change. In
        // particular nothing is wrapped in permanent ==markup==.
        val text = "Read this ==already marked== line."
        var highlights = TempHighlights.add(
            emptyList(), "b1", 0, 4, "#FFD54F", text.length
        )
        highlights = TempHighlights.remove(highlights, "b1", 0, 4)
        assertEquals("Read this ==already marked== line.", text)
        assertTrue(highlights.isEmpty())
    }

    @Test
    fun cell_highlight_toggles_and_is_session_only() {
        var cells = TempHighlights.toggleCell(
            emptyList(), "table-1", 0, 1, "#FFD54F"
        )
        assertTrue(TempHighlights.isCellHighlighted(cells, "table-1", 0, 1))
        assertFalse(TempHighlights.isCellHighlighted(cells, "table-1", 0, 0))
        assertFalse(TempHighlights.isCellHighlighted(cells, "other", 0, 1))
        assertEquals(
            cells, TempHighlights.cellHighlightsForBlock(cells, "table-1")
        )
        assertTrue(
            TempHighlights.cellHighlightsForBlock(cells, "other").isEmpty()
        )
        // Tapping the marked cell unmarks it, whatever the colour.
        cells = TempHighlights.toggleCell(cells, "table-1", 0, 1, "#A5D6A7")
        assertTrue(cells.isEmpty())
        // Invalid colour / position change nothing.
        assertTrue(
            TempHighlights.toggleCell(cells, "table-1", 0, 0, "nope").isEmpty()
        )
        assertTrue(
            TempHighlights.toggleCell(cells, "table-1", -1, 0, "#FFD54F")
                .isEmpty()
        )
        // Exit clears, like text highlights; there is no codec at all.
        cells = TempHighlights.toggleCell(cells, "table-1", 2, 0, "#FFD54F")
        assertTrue(TempHighlights.clearCells().isEmpty())
        assertTrue(cells.isNotEmpty())
    }
}
