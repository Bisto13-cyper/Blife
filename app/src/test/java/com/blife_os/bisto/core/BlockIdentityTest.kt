package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A whole-page rewrite (undo, toolbar edit) must not regenerate block UUIDs or drop block data:
 * unchanged blocks keep their identity wherever they moved, the edited block keeps the identity
 * of the block that stood in its place, and only a genuinely new block is minted fresh.
 */
class BlockIdentityTest {

    private var minted = 0
    private fun newId(): String = "new-${++minted}"

    private fun existingOf(text: String, data: Map<Int, String> = emptyMap()): List<BlockIdentity.Existing> =
        BlockSplit.split(text).mapIndexed { index, seed ->
            BlockIdentity.Existing("id-$index", seed.kind.name, seed.content, data[index] ?: "")
        }

    @Test
    fun editing_the_middle_block_keeps_its_id_and_data_and_its_neighbours() {
        // The undo scenario: restored text differs from stored blocks in one block only.
        val existing = existingOf("one\n\ntwo\n\nthree", data = mapOf(1 to "kept"))
        val planned = BlockIdentity.plan(existing, "one\n\nTWO edited\n\nthree", ::newId)
        assertEquals(listOf("id-0", "id-1", "id-2"), planned.map { it.id })
        assertEquals(listOf("one\n\n", "TWO edited\n\n", "three"), planned.map { it.content })
        assertEquals("kept", planned[1].data)
        assertTrue(planned.none { it.isNew })
    }

    @Test
    fun inserting_a_block_in_the_middle_keeps_every_other_id() {
        val existing = existingOf("one\n\ntwo\n\nthree")
        val planned = BlockIdentity.plan(existing, "one\n\ninserted\n\ntwo\n\nthree", ::newId)
        assertEquals(listOf("id-0", "new-1", "id-1", "id-2"), planned.map { it.id })
        assertEquals(listOf(false, true, false, false), planned.map { it.isNew })
        assertEquals("", planned[1].data)
    }

    @Test
    fun deleting_a_block_keeps_the_survivors_ids() {
        val existing = existingOf("one\n\ntwo\n\nthree")
        val planned = BlockIdentity.plan(existing, "one\n\nthree", ::newId)
        assertEquals(listOf("id-0", "id-2"), planned.map { it.id })
        assertTrue(planned.none { it.isNew })
    }

    @Test
    fun an_image_block_keeps_its_data_when_the_text_around_it_changes() {
        val existing = existingOf(
            "intro\n\n![](images/cat.png)\n\noutro",
            data = mapOf(1 to "width=50")
        )
        assertEquals("IMAGE", existing[1].kind)
        val planned = BlockIdentity.plan(
            existing,
            "intro rewritten\n\n![](images/cat.png)\n\noutro rewritten",
            ::newId
        )
        assertEquals(listOf("id-0", "id-1", "id-2"), planned.map { it.id })
        assertEquals("IMAGE", planned[1].kind)
        assertEquals("width=50", planned[1].data)
    }

    @Test
    fun empty_text_plans_no_blocks() {
        assertEquals(emptyList<BlockIdentity.Planned>(), BlockIdentity.plan(existingOf("one"), "", ::newId))
        assertEquals(emptyList<BlockIdentity.Planned>(), BlockIdentity.plan(emptyList(), "", ::newId))
    }

    @Test
    fun a_page_with_no_existing_blocks_mints_every_id() {
        val planned = BlockIdentity.plan(emptyList(), "one\n\ntwo", ::newId)
        assertEquals(listOf("new-1", "new-2"), planned.map { it.id })
        assertTrue(planned.all { it.isNew && it.data.isEmpty() })
        assertEquals(listOf("TEXT", "TEXT"), planned.map { it.kind })
    }

    @Test
    fun duplicate_blocks_prefer_their_own_position() {
        val existing = existingOf("same\n\nsame\n\nsame")
        val planned = BlockIdentity.plan(existing, "same\n\nsame\n\nsame", ::newId)
        assertEquals(listOf("id-0", "id-1", "id-2"), planned.map { it.id })
    }

    @Test
    fun a_block_that_changed_kind_does_not_inherit_the_old_kinds_data() {
        // A heading rewritten as plain text at the same position: no same-kind block to inherit
        // from, so it is a new block rather than a heading's data read back as text.
        val existing = existingOf("# Title\n\nbody", data = mapOf(0 to "heading-data"))
        val planned = BlockIdentity.plan(existing, "Title as text\n\nbody", ::newId)
        assertTrue(planned[0].isNew)
        assertEquals("", planned[0].data)
        assertEquals("TEXT", planned[0].kind)
        assertEquals("id-1", planned[1].id)
    }

    @Test
    fun derived_copies_are_the_blocks_and_pages_joined() {
        val blocks = listOf("one\n\n", "two\n\n", "three")
        assertEquals("one\n\ntwo\n\nthree", DocumentDerived.pageText(blocks))
        assertEquals(
            "page one\n--- page ---\npage two",
            DocumentDerived.body(listOf("page one", "page two"))
        )
        assertFalse(DocumentDerived.body(listOf("only")).contains("--- page ---"))
    }
}
