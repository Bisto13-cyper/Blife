package com.blife_os.bisto.core

import com.blife_os.bisto.core.model.Priority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArabicTextAndFocusTest {

    @Test
    fun alef_shapes_fold_together() {
        val a = ArabicText.normalize("أحمد")
        assertEquals(a, ArabicText.normalize("احمد"))
        assertEquals(a, ArabicText.normalize("إحمد"))
        assertEquals(a, ArabicText.normalize("آحمد"))
    }

    @Test
    fun ta_marbuta_and_alef_maqsura_fold() {
        assertEquals(ArabicText.normalize("مدرسه"), ArabicText.normalize("مدرسة"))
        assertEquals(ArabicText.normalize("مصطفي"), ArabicText.normalize("مصطفى"))
    }

    @Test
    fun diacritics_and_tatweel_are_removed() {
        assertEquals(ArabicText.normalize("كتاب"), ArabicText.normalize("كِتَاب"))
        assertEquals(ArabicText.normalize("مرحبا"), ArabicText.normalize("مرحـــبا"))
    }

    @Test
    fun latin_is_lowercased() {
        assertEquals("blife", ArabicText.normalize("Blife"))
    }

    @Test
    fun variants_are_one_entry_when_nothing_changes() {
        assertEquals(listOf("kotlin"), ArabicText.searchVariants("kotlin"))
        assertEquals(1, ArabicText.searchVariants("Kotlin").size)
    }

    @Test
    fun variants_add_the_folded_form_when_it_differs() {
        val variants = ArabicText.searchVariants("أحمد")
        assertEquals(2, variants.size)
        assertNotEquals(variants[0], variants[1])
        assertTrue(ArabicText.searchVariants("  ").isEmpty())
    }

    @Test
    fun pinned_task_wins_while_open() {
        val items = listOf(
            FocusPick.Candidate(id = 1, priority = Priority.URGENT, done = false, sortOrder = 0),
            FocusPick.Candidate(id = 2, priority = Priority.LOW, done = false, sortOrder = 1)
        )
        assertEquals(2L, FocusPick.pick(items, pinnedId = 2L))
    }

    @Test
    fun a_completed_pin_falls_back_to_priority() {
        val items = listOf(
            FocusPick.Candidate(id = 1, priority = Priority.HIGH, done = false, sortOrder = 2),
            FocusPick.Candidate(id = 2, priority = Priority.LOW, done = true, sortOrder = 0),
            FocusPick.Candidate(id = 3, priority = Priority.HIGH, done = false, sortOrder = 1)
        )
        assertEquals(3L, FocusPick.pick(items, pinnedId = 2L))
    }

    @Test
    fun nothing_open_means_no_focus() {
        val items = listOf(FocusPick.Candidate(id = 1, priority = Priority.HIGH, done = true))
        assertEquals(null, FocusPick.pick(items, pinnedId = null))
        assertEquals(null, FocusPick.pick(emptyList(), pinnedId = 5L))
    }

    @Test
    fun day_text_is_a_pasteable_checklist() {
        val text = DayText.build(
            dateLabel = "Thu 17 Dec",
            lines = listOf(
                DayText.Line("مراجعة", true),
                DayText.Line("جيم", false),
                DayText.Line("call Omar", false)
            )
        )
        assertEquals("Thu 17 Dec  ·  1/3\n[x] مراجعة\n[ ] جيم\n[ ] call Omar", text)
        assertEquals("", DayText.build("Thu 17 Dec", emptyList()))
    }
}
