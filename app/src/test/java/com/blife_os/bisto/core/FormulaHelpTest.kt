package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The slash menu offers the columns and the functions, and puts the one he picks where he typed.
 */
class FormulaHelpTest {

    private val columns = listOf("Maths", "Science")

    @Test
    fun a_bare_slash_offers_every_column_then_every_function() {
        val offered = FormulaHelp.suggestions("", columns)
        assertTrue(offered.contains("{Maths}"))
        assertTrue(offered.contains("{Science}"))
        assertTrue(offered.contains("SUM"))
        assertTrue(offered.contains("PERCENT"))
    }

    @Test
    fun typing_after_the_slash_narrows_the_list() {
        assertEquals(listOf("SUM"), FormulaHelp.suggestions("sum", columns))
        assertEquals(listOf("{Maths}"), FormulaHelp.suggestions("mat", columns))
    }

    @Test
    fun a_pick_replaces_what_was_typed_after_the_slash() {
        val text = "SUM({Maths}) + /su"
        val edit = FormulaHelp.replaceSlash(text, text.length, "SUM")
        assertEquals("SUM({Maths}) + SUM", edit.text)
        assertEquals(edit.text.length, edit.selectionStart)
    }

    @Test
    fun a_pick_on_a_bare_slash_keeps_what_was_before_it() {
        val text = "/ma"
        val edit = FormulaHelp.replaceSlash(text, text.length, "{Maths}")
        assertEquals("{Maths}", edit.text)
    }

    @Test
    fun every_function_the_engine_knows_is_explained_in_the_help() {
        assertEquals(Formula.functions().sorted(), FormulaHelp.entries.map { it.name }.sorted())
        FormulaHelp.entries.forEach { entry ->
            assertTrue(entry.signature.isNotBlank())
            assertTrue(entry.example.isNotBlank())
            assertTrue(entry.about.isNotBlank())
        }
    }

    @Test
    fun the_help_examples_are_themselves_valid_formulas() {
        FormulaHelp.entries.forEach { entry ->
            assertTrue(
                entry.example + " is not valid",
                Formula.check(entry.example, columns) is Formula.Check.Ok
            )
        }
    }
}
