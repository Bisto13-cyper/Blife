package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Code formatting was removed entirely (owner decision 2026-12-31): no </>
 * tool, no inline-code styling, no fenced blocks, no backtick pairing.
 * Documents written before the removal must open with every character
 * preserved as literal plain text — rendering, splitting, plain text and
 * Markdown export/import never eat the backticks or the words inside them.
 */
class CodeRemovalPreservationTest {

    private val oldDocument =
        "Before `inline code` after\n\n```kotlin\nval x = 1\n```\n\nlast line"

    @Test
    fun old_document_renders_every_character_literally() {
        val rendered = RichText.render(oldDocument)
        assertEquals(oldDocument, rendered.text)
        assertTrue(rendered.lines.all { it.kind == LineKind.TEXT })
        // Offset maps are the identity for literal text: caret-safe.
        for (i in 0..oldDocument.length) {
            assertEquals(i, rendered.origToVisible[i])
            assertEquals(i, rendered.visibleToOrig[i])
        }
    }

    @Test
    fun old_document_splits_and_joins_byte_for_byte() {
        val seeds = BlockSplit.split(oldDocument)
        assertEquals(oldDocument, BlockSplit.join(seeds.map { it.content }))
        assertTrue(seeds.all { it.kind == BlockSplit.Kind.TEXT })
        assertEquals(BlockSplit.Kind.TEXT, BlockSplit.kindOf("```\ncode\n```"))
    }

    @Test
    fun plain_text_and_search_keep_the_words_and_backticks() {
        val plain = MarkdownLite.plainText(oldDocument)
        assertTrue(plain.contains("`inline code`"))
        assertTrue(plain.contains("```kotlin"))
        assertTrue(plain.contains("val x = 1"))
    }

    @Test
    fun markdown_export_import_round_trip_preserves_code_markup() {
        val exported = MarkdownFile.export("Title", listOf(oldDocument))
        val imported = MarkdownFile.import(exported)
        assertEquals(listOf(oldDocument), imported.pages)
    }

    @Test
    fun pdf_rows_keep_backticks_literally() {
        val rows = PdfLayout.assemble("Title", listOf(oldDocument))
        val texts = rows.map { it.text }
        assertTrue(texts.any { it.contains("`inline code`") })
        assertTrue(texts.any { it == "```kotlin" })
        assertTrue(texts.any { it == "val x = 1" })
    }

    @Test
    fun backtick_no_longer_pairs_or_wraps() {
        assertNull(Delimiters.pairFor("`"))
        assertNull(Delimiters.autoClose("note ", 5, "`"))
        assertNull(Delimiters.wrapSelectionWithTyped("a word", 2, 6, "`"))
        assertEquals(false, Delimiters.shouldStepOver("`x`", 2, "`"))
        assertNull(Delimiters.deletePair("``", 1))
    }

    @Test
    fun stored_toolbar_selection_drops_the_code_key() {
        val stored = EditorToolbarModel.decode(
            "bold,code,italic", EditorToolbarModel.notesDefault
        )
        assertEquals(
            listOf(EditorAction.BOLD, EditorAction.ITALIC), stored
        )
        assertNull(EditorToolbarModel.byKey("code"))
    }
}
