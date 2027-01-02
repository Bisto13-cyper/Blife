package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The one promise the block model makes to everything already written: splitting a page and
 * joining it back gives the same page, character for character.
 */
class BlockSplitTest {

    private val pages = listOf(
        "",
        "one line",
        "one line\n",
        "one\n\ntwo",
        "one\n\n\ntwo",
        "\n\nleading blank lines",
        "trailing blank lines\n\n\n",
        "# Heading\n\nparagraph one\nstill paragraph one\n\n- a\n- b\n\n> quote\n\nlast",
        "| a | b |\n| --- | --- |\n| c | d |\n\nafter the table",
        "> [!toggle]+ Physics\n> speed\n\n> [!toggle]- Maths\n> algebra",
        "  \n\n  \n",
        "text with \n\n windows \r\n line endings"
    )

    @Test
    fun every_page_survives_being_split_and_joined() {
        pages.forEach { page ->
            val joined = BlockSplit.join(BlockSplit.split(page).map { it.content })
            assertEquals("page changed: ${page.replace("\n", "\\n")}", page, joined)
        }
    }

    @Test
    fun a_paragraph_and_the_blank_line_after_it_are_one_block() {
        val seeds = BlockSplit.split("one\n\ntwo")
        assertEquals(2, seeds.size)
        assertEquals("one\n\n", seeds[0].content)
        assertEquals("two", seeds[1].content)
    }

    @Test
    fun a_table_stays_in_one_piece() {
        val seeds = BlockSplit.split("| a | b |\n| --- | --- |\n| c | d |\n\nafter")
        assertEquals(2, seeds.size)
        assertEquals(BlockSplit.Kind.TABLE, seeds[0].kind)
        assertTrue(seeds[0].content.startsWith("| a | b |"))
        assertTrue(seeds[0].content.contains("| c | d |"))
    }

    @Test
    fun a_toggle_stays_in_one_piece_with_its_body() {
        val seeds = BlockSplit.split("> [!toggle]+ Physics\n> speed\n\nnext")
        assertEquals(2, seeds.size)
        assertEquals(BlockSplit.Kind.TOGGLE, seeds[0].kind)
        assertTrue(seeds[0].content.contains("> speed"))
    }

    @Test
    fun the_kind_is_read_from_the_first_line_that_says_something() {
        assertEquals(BlockSplit.Kind.HEADING, BlockSplit.kindOf("# Title\n\n"))
        assertEquals(BlockSplit.Kind.LIST, BlockSplit.kindOf("- one\n- two\n\n"))
        assertEquals(BlockSplit.Kind.CHECK, BlockSplit.kindOf("- [ ] done?\n\n"))
        assertEquals(BlockSplit.Kind.QUOTE, BlockSplit.kindOf("> quoted\n\n"))
        // A fenced block is plain text now; its characters are preserved.
        assertEquals(BlockSplit.Kind.TEXT, BlockSplit.kindOf("```\ncode\n```\n\n"))
        assertEquals(BlockSplit.Kind.DIVIDER, BlockSplit.kindOf("\u2500\u2500\u2500\u2500\n\n"))
        assertEquals(BlockSplit.Kind.IMAGE, BlockSplit.kindOf("![photo](file:///x.png)\n\n"))
        assertEquals(BlockSplit.Kind.TEXT, BlockSplit.kindOf("just words\n\n"))
    }

    @Test
    fun an_empty_page_has_no_blocks() {
        assertTrue(BlockSplit.split("").isEmpty())
    }

    @Test
    fun a_page_of_only_blank_lines_keeps_them() {
        val seeds = BlockSplit.split("  \n\n  \n")
        assertEquals("  \n\n  \n", BlockSplit.join(seeds.map { it.content }))
    }
}
