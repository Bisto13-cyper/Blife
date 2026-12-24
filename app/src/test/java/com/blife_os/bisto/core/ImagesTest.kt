package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A picture is a block of its own, and it never breaks the text it is put into.
 */
class ImagesTest {

    @Test
    fun an_image_line_is_read_back_with_its_description_and_its_file() {
        val ref = Images.parse("![a cat](images/1234.jpg)")
        assertNotNull(ref)
        assertEquals("a cat", ref!!.alt)
        assertEquals("images/1234.jpg", ref.target)
    }

    @Test
    fun a_line_that_is_not_an_image_is_not_read_as_one() {
        assertNull(Images.parse("just words"))
        assertNull(Images.parse("![broken]()"))
        assertFalse(Images.isImageLine("text"))
        assertTrue(Images.isImageLine("![x](y.png)"))
    }

    @Test
    fun an_image_becomes_its_own_block_between_two_paragraphs() {
        val text = "one\n\ntwo"
        val edit = Images.insert(text, text.indexOf("two"), "images/a.png", "photo")
        assertTrue(edit.text.contains("![photo](images/a.png)"))
        val blocks = BlockSplit.split(edit.text)
        assertTrue(blocks.any { it.kind == BlockSplit.Kind.IMAGE })
    }

    @Test
    fun a_page_stays_intact_around_an_inserted_image() {
        val text = "one\n\ntwo"
        val edit = Images.insert(text, text.indexOf("two"), "images/a.png")
        assertTrue(edit.text.startsWith("one\n\n"))
        assertTrue(edit.text.endsWith("two"))
    }

    @Test
    fun an_image_inserted_mid_sentence_gets_its_own_line() {
        val edit = Images.insert("hello world", 5, "images/a.png")
        val line = edit.text.split("\n").first { it.contains("![") }
        assertTrue(line.startsWith("!["))
        assertTrue(line.endsWith(")"))
    }

    @Test
    fun the_block_an_image_makes_round_trips_through_the_splitter() {
        val body = Images.block("images/a.png", "photo")
        assertEquals(body, BlockSplit.join(BlockSplit.split(body).map { it.content }))
    }
}
