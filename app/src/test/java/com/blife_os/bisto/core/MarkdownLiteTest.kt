package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownLiteTest {

    @Test
    fun headings_carry_their_level() {
        val blocks = MarkdownLite.parse("# One\n### Three")
        assertEquals(MarkdownBlock.Heading(1, "One"), blocks[0])
        assertEquals(MarkdownBlock.Heading(3, "Three"), blocks[1])
    }

    @Test
    fun bullets_and_numbers_keep_their_indent() {
        val blocks = MarkdownLite.parse("- one\n  - nested\n1. first\n2. second")
        assertEquals(MarkdownBlock.Bullet("one", 0), blocks[0])
        assertEquals(MarkdownBlock.Bullet("nested", 1), blocks[1])
        assertEquals(MarkdownBlock.Numbered(1, "first", 0), blocks[2])
        assertEquals(MarkdownBlock.Numbered(2, "second", 0), blocks[3])
    }

    @Test
    fun a_fenced_block_reads_as_literal_paragraph_lines() {
        // No code formatting: fences and body are ordinary text, preserved.
        val blocks = MarkdownLite.parse("```kotlin\nval x = 1\nval y = 2\n```")
        assertEquals(
            listOf("```kotlin", "val x = 1", "val y = 2", "```"),
            blocks.filterIsInstance<MarkdownBlock.Paragraph>().map { it.text }
        )
        assertEquals("```kotlin val x = 1 val y = 2 ```",
            MarkdownLite.plainText("```kotlin\nval x = 1\nval y = 2\n```"))
    }

    @Test
    fun quotes_and_rules_are_recognised() {
        val blocks = MarkdownLite.parse("> a thought\n---")
        assertEquals(MarkdownBlock.Quote("a thought"), blocks[0])
        assertEquals(MarkdownBlock.Divider, blocks[1])
    }

    @Test
    fun arabic_lines_are_kept_intact() {
        val blocks = MarkdownLite.parse("## أفكار:\n- مذاكرة\n- تمرين")
        assertEquals(MarkdownBlock.Heading(2, "أفكار:"), blocks[0])
        assertEquals(MarkdownBlock.Bullet("مذاكرة", 0), blocks[1])
        assertEquals(MarkdownBlock.Bullet("تمرين", 0), blocks[2])
    }

    @Test
    fun plain_text_drops_the_furniture() {
        val text = MarkdownLite.plainText("# Title\n\n- one\n- two")
        assertEquals("Title one two", text)
    }

    @Test
    fun an_unfinished_fence_still_renders_as_text() {
        val blocks = MarkdownLite.parse("```\nstill typing")
        assertEquals(
            listOf("```", "still typing"),
            blocks.filterIsInstance<MarkdownBlock.Paragraph>().map { it.text }
        )
    }
}
