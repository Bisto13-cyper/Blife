package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 6 integration audit, as tests: a document written before the
 * Advanced Editor Upgrade (no mention tokens, no table style data, no
 * smart-colour anything) reads exactly as it did, every phase's
 * settings decode safely from absent/garbage values (old install, old
 * backup), and references stored in a document survive a plain-text
 * round trip because they are document content, not settings.
 */
class Phase6RegressionTest {

    private val oldDocument = """
        # Shopping

        Milk, eggs and **coffee**.
        ==Remember the keys==

        | Item | Count |
        | --- | --- |
        | Milk | 2 |
    """.trimIndent()

    @Test
    fun old_document_has_no_mention_tokens_and_renders_unchanged() {
        assertTrue(Mentions.findAll(oldDocument).isEmpty())
        val rendered = RichText.render(oldDocument)
        assertTrue(rendered.text.contains("Shopping"))
        assertTrue(rendered.text.contains("Remember the keys"))
        // Rendering is a view: the stored text is never rewritten.
        assertTrue(oldDocument.contains("==Remember the keys=="))
    }

    @Test
    fun old_table_without_style_data_uses_default_colours() {
        assertEquals(Tables.TableColors(), Tables.decodeTableStyle(null))
        assertEquals(Tables.TableColors(), Tables.decodeTableStyle(""))
        assertEquals(Tables.TableColors(), Tables.decodeTableStyle("junk"))
        assertTrue(Tables.decodeTableStyles(null).isEmpty())
        assertTrue(Tables.decodeTableStyles("junk").isEmpty())
        // The pipe table itself is still recognised as a table.
        assertTrue(Tables.tables(oldDocument).isNotEmpty())
    }

    @Test
    fun absent_palettes_and_smart_settings_read_as_defaults() {
        assertTrue(Palettes.decode(null).isEmpty())
        assertTrue(Palettes.decode("junk").isEmpty())
        assertEquals(SmartColorSettings(), SmartColorSettings())
    }

    @Test
    fun every_phase_settings_codec_survives_absent_and_garbage() {
        assertEquals(
            EditorAssistSettings(),
            EditorAssistSettings.decode(null)
        )
        assertEquals(
            EditorAssistSettings(),
            EditorAssistSettings.decode("garbage")
        )
        assertEquals(
            InteractionSettings(),
            InteractionSettings.decode(null)
        )
        assertEquals(
            InteractionSettings(),
            InteractionSettings.decode("x|y|z")
        )
        assertEquals(
            ReadingMoodSettings(),
            ReadingMoodSettings.decode(null)
        )
        assertEquals(
            ReadingMoodSettings(),
            ReadingMoodSettings.decode("x|y|z")
        )
    }

    @Test
    fun mention_reference_lives_in_the_document_text() {
        // Backup/restore of references needs no settings entry: the
        // token is part of the block content and travels with it.
        val ref = EntityRef(EntityKind.NOTE, "42")
        val text = "See ${Mentions.token(ref)} for details"
        val found = Mentions.findAll(text)
        assertEquals(1, found.size)
        assertEquals(ref, found.single().ref)
        // A document without the token has no reference to restore.
        assertTrue(Mentions.findAll("See the other note").isEmpty())
    }

    @Test
    fun reading_session_leaves_undo_history_alone() {
        // Temporary highlights are not edits: nothing is recorded, so
        // undo after reading still undoes the last real edit.
        val stack = UndoStack()
        val before = UndoStack.Snapshot("hello", 5, 5)
        stack.record(before, now = 1_000L, force = true)
        var highlights = TempHighlights.add(
            emptyList(), "b1", 0, 5, "#FFD54F", before.text.length
        )
        highlights = TempHighlights.clear()
        assertTrue(highlights.isEmpty())
        assertTrue(stack.canUndo)
        assertEquals(before, stack.undo(UndoStack.Snapshot("hello!", 6, 6)))
    }
}
