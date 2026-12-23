package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Sheet models: the three shapes the app ships with, and the ones he saves himself. These tests
 * hold the rules that keep the list honest: the built-ins are always there, a saved shape needs a
 * usable name, and the same table cannot be saved twice under two names.
 */
class SheetModelsTest {

    private val builtIns = SheetModels.builtIns("Subject", "Exam", "Score", "Out of", "%")

    @Test
    fun the_three_built_in_shapes_are_always_offered_first() {
        assertEquals(4, builtIns.size)
        assertEquals(listOf("simple", "exames", "weighted", "ber"), builtIns.map { it.key })
        assertTrue(builtIns.all { it.builtIn })
        assertTrue(builtIns.all { it.columns.isNotEmpty() })
    }

    @Test
    fun saved_shapes_come_after_the_built_ins_and_empty_ones_are_dropped() {
        val good = SheetModel(
            key = "saved-1",
            name = "My table",
            type = SheetType.SIMPLE,
            columns = listOf(SheetColumn("A"), SheetColumn("B")),
            bands = SheetMath.defaultBands(),
            id = 1
        )
        val broken = good.copy(key = "saved-2", name = "Broken", columns = emptyList(), id = 2)
        val offered = SheetModels.offered(builtIns, listOf(good, broken))
        assertEquals(5, offered.size)
        assertEquals("My table", offered.last().name)
        assertFalse(offered.any { it.name == "Broken" })
    }

    @Test
    fun a_name_is_checked_before_it_is_saved() {
        val existing = listOf(
            SheetModel("saved-1", "Physics", SheetType.SIMPLE, listOf(SheetColumn("A")), SheetMath.defaultBands(), id = 1)
        )
        assertEquals(ModelNameProblem.EMPTY, SheetModels.nameProblem("   ", existing))
        assertEquals(ModelNameProblem.TOO_LONG, SheetModels.nameProblem("x".repeat(41), existing))
        assertEquals(ModelNameProblem.DUPLICATE, SheetModels.nameProblem("physics", existing))
        assertNull(SheetModels.nameProblem("Chemistry", existing))
    }

    @Test
    fun a_shape_can_keep_its_own_name_when_it_is_checked_against_itself() {
        val existing = listOf(
            SheetModel("saved-1", "Physics", SheetType.SIMPLE, listOf(SheetColumn("A")), SheetMath.defaultBands(), id = 7)
        )
        assertNull(SheetModels.nameProblem("Physics", existing, selfId = 7))
    }

    @Test
    fun the_same_table_under_another_name_is_refused() {
        val a = SheetModel(
            key = "a", name = "One", type = SheetType.EXAMES,
            columns = listOf(SheetColumn("Subject"), SheetColumn("Score", ColumnKind.NUMBER)),
            bands = SheetMath.defaultBands()
        )
        val b = a.copy(key = "b", name = "Two")
        assertTrue(SheetModels.sameShape(a, b))
        val different = b.copy(columns = listOf(SheetColumn("Subject"), SheetColumn("Score", ColumnKind.TEXT)))
        assertFalse(SheetModels.sameShape(a, different))
    }

    @Test
    fun a_shape_that_differs_only_in_its_rules_is_still_a_different_shape() {
        val a = SheetModel("a", "One", SheetType.EXAMES, listOf(SheetColumn("S", ColumnKind.NUMBER)), SheetMath.defaultBands())
        assertFalse(SheetModels.sameShape(a, a.copy(restrictScores = true)))
    }
}
