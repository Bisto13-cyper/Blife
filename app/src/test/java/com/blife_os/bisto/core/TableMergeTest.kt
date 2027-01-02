package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Merged table cells: the span codec in block data, merge/unmerge
 * refusal rules (never steal half of another region), structure
 * changes keeping spans on their cells, covered-cell navigation, and
 * Markdown round-trip through the table-style comment. Old tables
 * (no tableMerge key) parse to no spans and are untouched.
 */
class TableMergeTest {

    @Test
    fun old_table_data_has_no_spans() {
        assertEquals(emptyList<CellSpan>(), TableMerge.parse(""))
        assertEquals(
            emptyList<CellSpan>(),
            TableMerge.parse("tableWidths=120-160,tableBg=#112233")
        )
    }

    @Test
    fun codec_round_trips_and_keeps_other_keys() {
        val spans = listOf(CellSpan(0, 0, 1, 2), CellSpan(2, 1, 2, 1))
        val data = TableMerge.encode("tableWidths=120-160,tableBg=#112233", spans)
        assertTrue(data.contains("tableWidths=120-160"))
        assertTrue(data.contains("tableBg=#112233"))
        assertEquals(spans, TableMerge.parse(data))
        // Unmerging everything removes the key: byte-identical to never merged.
        assertEquals(
            "tableWidths=120-160,tableBg=#112233",
            TableMerge.encode(data, emptyList())
        )
    }

    @Test
    fun malformed_spans_read_as_none_or_are_dropped() {
        assertEquals(emptyList<CellSpan>(), TableMerge.parse("tableMerge=abc"))
        assertEquals(
            listOf(CellSpan(0, 0, 1, 2)),
            TableMerge.parse("tableMerge=0.0.1.2;1.2;x.y.z.w")
        )
    }

    @Test
    fun sanitise_clamps_drops_and_resolves_overlaps() {
        val spans = TableMerge.sanitise(
            listOf(
                CellSpan(0, 0, 1, 5),   // clamped to the table's width
                CellSpan(0, 1, 2, 1),   // overlaps the first: dropped
                CellSpan(9, 0, 1, 2),   // anchor outside: dropped
                CellSpan(1, 0, 1, 1),   // merges nothing: dropped
                CellSpan(1, 2, 0, 2)    // nonsense span: dropped
            ),
            rows = 3, columns = 3
        )
        assertEquals(listOf(CellSpan(0, 0, 1, 3)), spans)
    }

    @Test
    fun merge_right_and_down_grow_the_region() {
        var spans = TableMerge.mergeRight(emptyList(), 0, 0, 3, 3)!!
        assertEquals(listOf(CellSpan(0, 0, 1, 2)), spans)
        // Merging again from a covered cell grows the same region.
        spans = TableMerge.mergeRight(spans, 0, 1, 3, 3)!!
        assertEquals(listOf(CellSpan(0, 0, 1, 3)), spans)
        // No column left to absorb.
        assertNull(TableMerge.mergeRight(spans, 0, 0, 3, 3))

        spans = TableMerge.mergeDown(spans, 0, 2, 3, 3)!!
        assertEquals(listOf(CellSpan(0, 0, 2, 3)), spans)
        assertTrue(TableMerge.isCovered(spans, 1, 1))
        assertFalse(TableMerge.isCovered(spans, 0, 0))
        assertEquals(CellSpan(0, 0, 2, 3), TableMerge.covering(spans, 1, 2))
    }

    @Test
    fun merge_never_steals_half_of_another_region() {
        // A vertical merge in column 1; merging (0,0) right would take
        // (0,1) but not (1,1): refused whole.
        val spans = listOf(CellSpan(0, 1, 2, 1))
        assertNull(TableMerge.mergeRight(spans, 0, 0, 3, 3))
        assertFalse(TableMerge.canMergeRight(spans, 0, 0, 3, 3))
        // Merging down from (0,0) is fine, and then right is still refused.
        val grown = TableMerge.mergeDown(spans, 0, 0, 3, 3)!!
        assertNull(TableMerge.mergeRight(grown, 0, 0, 3, 3))
    }

    @Test
    fun unmerge_splits_the_region_covering_the_cell() {
        val spans = listOf(CellSpan(0, 0, 2, 2), CellSpan(2, 0, 1, 2))
        assertEquals(
            listOf(CellSpan(2, 0, 1, 2)),
            TableMerge.unmerge(spans, 1, 1, 3, 3)
        )
        assertNull(TableMerge.unmerge(spans, 2, 2, 3, 3))
    }

    @Test
    fun covered_cell_words_survive_merge_and_unmerge() {
        // The pipe text is never touched by a merge: spans are data only.
        val text = "| a | b |\n| --- | --- |\n| c | d |"
        val table = Tables.tables(text).single()
        assertEquals("b", table.cell(0, 1))
        val spans = TableMerge.mergeRight(emptyList(), 0, 0, 2, 2)!!
        assertTrue(TableMerge.isCovered(spans, 0, 1))
        assertEquals(emptyList<CellSpan>(), TableMerge.unmerge(spans, 0, 0, 2, 2))
        assertEquals("b", Tables.tables(text).single().cell(0, 1))
    }

    @Test
    fun structure_changes_keep_spans_on_their_cells() {
        val spans = listOf(CellSpan(1, 0, 2, 2))
        // Row inserted above: region shifts down.
        assertEquals(
            listOf(CellSpan(2, 0, 2, 2)), TableMerge.afterAddRow(spans, 0)
        )
        // Row inserted inside: region grows.
        assertEquals(
            listOf(CellSpan(1, 0, 3, 2)), TableMerge.afterAddRow(spans, 2)
        )
        // Row inserted below the region: untouched.
        assertEquals(spans, TableMerge.afterAddRow(spans, 3))
        // Covered row deleted: region shrinks; anchor row deleted:
        // the row sliding up becomes the anchor.
        assertEquals(
            listOf(CellSpan(1, 0, 1, 2)), TableMerge.afterRemoveRow(spans, 2)
        )
        assertEquals(
            listOf(CellSpan(1, 0, 1, 2)), TableMerge.afterRemoveRow(spans, 1)
        )
        // Shrunk to one cell: no longer a merge.
        assertEquals(
            emptyList<CellSpan>(),
            TableMerge.afterRemoveRow(listOf(CellSpan(0, 0, 2, 1)), 1)
        )
        // Columns mirror rows.
        assertEquals(
            listOf(CellSpan(1, 1, 2, 2)), TableMerge.afterAddColumn(spans, 0)
        )
        assertEquals(
            listOf(CellSpan(1, 0, 2, 3)), TableMerge.afterAddColumn(spans, 1)
        )
        assertEquals(
            listOf(CellSpan(1, 0, 2, 1)), TableMerge.afterRemoveColumn(spans, 1)
        )
    }

    @Test
    fun next_visible_cell_skips_covered_cells_and_wraps() {
        val spans = listOf(CellSpan(0, 0, 1, 2))
        assertEquals(
            0 to 2,
            TableMerge.nextVisibleCell(spans, 2, 3, 0, 0, forward = true)
        )
        assertEquals(
            1 to 0,
            TableMerge.nextVisibleCell(spans, 2, 3, 0, 2, forward = true)
        )
        assertEquals(
            0 to 0,
            TableMerge.nextVisibleCell(spans, 2, 3, 1, 2, forward = true)
        )
        assertEquals(
            1 to 2,
            TableMerge.nextVisibleCell(spans, 2, 3, 0, 0, forward = false)
        )
    }

    @Test
    fun markdown_round_trips_merges_with_and_without_colours() {
        val page = "| a | b |\n| --- | --- |\n| c | d |"
        val spans = listOf(CellSpan(0, 0, 1, 2))
        val exported = MarkdownFile.export(
            "T", listOf(page),
            tableMerges = listOf(listOf(spans))
        )
        assertTrue(exported.contains("tableMerge=0.0.1.2"))
        assertTrue(exported.contains("| a | b |"))
        val imported = MarkdownFile.import(exported)
        assertEquals(listOf(listOf(spans)), imported.tableMerges)
        assertEquals(page, imported.pages.single().trim())

        val colours = Tables.TableColors(background = "#112233")
        val both = MarkdownFile.export(
            "T", listOf(page),
            tableColors = listOf(listOf(colours)),
            tableMerges = listOf(listOf(spans))
        )
        val back = MarkdownFile.import(both)
        assertEquals("#112233", back.tableColors.single().single().background)
        assertEquals(listOf(listOf(spans)), back.tableMerges)
    }

    @Test
    fun plain_pipe_table_imports_with_no_merges() {
        val imported = MarkdownFile.import("# T\n\n| a | b |\n| --- | --- |\n| c | d |")
        assertEquals(listOf(listOf(emptyList<CellSpan>())), imported.tableMerges)
    }
}
