package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Turning a one-string document into real pages, which is what the migration does to every note
 * already on his phone. The only thing allowed to disappear is the page marker itself.
 */
class NotePagesSplitTest {

    private fun marked(vararg pages: String): String =
        pages.joinToString("\n" + NotePages.MARKER + "\n")

    @Test
    fun a_document_with_one_page_becomes_one_page() {
        assertEquals(listOf("hello"), NotePages.split("hello"))
    }

    @Test
    fun three_pages_split_at_their_markers_and_keep_their_words() {
        val text = marked("one", "two", "three")
        assertEquals(listOf("one", "two", "three"), NotePages.split(text))
    }

    @Test
    fun the_marker_line_never_survives_as_text() {
        val pages = NotePages.split(marked("a", "b"))
        assertTrue(pages.none { it.contains(NotePages.MARKER) })
    }

    @Test
    fun an_empty_document_still_gives_one_editable_page() {
        assertEquals(listOf(""), NotePages.split(""))
        assertEquals(listOf(""), NotePages.split(NotePages.MARKER))
    }

    @Test
    fun a_blank_page_between_two_others_is_kept_as_a_blank_page() {
        val pages = NotePages.split(marked("a", "", "c"))
        assertEquals(listOf("a", "", "c"), pages)
    }

    @Test
    fun joining_and_splitting_comes_back_to_the_same_pages() {
        val pages = listOf("first\nline", "", "third with  spaces ")
        assertEquals(pages, NotePages.split(NotePages.join(pages)))
    }

    @Test
    fun every_character_he_wrote_survives_the_split() {
        val original = "alpha beta\n\ngamma — دلتا \uD83D\uDE00"
        val pages = NotePages.split(marked(original, "second"))
        assertEquals(original, pages.first())
    }

    @Test
    fun the_old_page_count_and_the_split_agree() {
        val text = marked("a", "b", "c")
        assertEquals(NotePages.count(text), NotePages.split(text).size)
    }
}
