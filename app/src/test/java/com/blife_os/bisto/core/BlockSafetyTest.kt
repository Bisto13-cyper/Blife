package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The promise that a page can never empty itself.
 *
 * These are the rules the repository follows when a page's blocks and its stored text disagree;
 * they are written here as plain checks so the dangerous case is decided once, in one place.
 */
class BlockSafetyTest {

    /** The rule the repository itself applies before writing a page's text back from its blocks. */
    private fun mayReplace(storedText: String, joinedFromBlocks: String): Boolean =
        BlockSafety.mayReplaceText(storedText, joinedFromBlocks)

    @Test
    fun an_empty_block_list_never_overwrites_a_page_that_has_text() {
        assertTrue(!mayReplace("something he wrote", ""))
    }

    @Test
    fun a_page_that_is_genuinely_empty_may_stay_empty() {
        assertTrue(mayReplace("", ""))
    }

    @Test
    fun real_text_may_replace_real_text() {
        assertTrue(mayReplace("old words", "new words"))
    }

    @Test
    fun cutting_a_page_with_nothing_in_it_yields_no_blocks_and_no_change() {
        assertTrue(BlockSplit.split("").isEmpty())
        assertEquals("", BlockSplit.join(BlockSplit.split("").map { it.content }))
    }

    @Test
    fun a_page_of_spaces_is_not_treated_as_empty_text() {
        // Spaces are content: the guard must not silently drop a page someone indented.
        assertTrue(BlockSplit.split("   ").isNotEmpty())
        assertEquals("   ", BlockSplit.join(BlockSplit.split("   ").map { it.content }))
    }
}
