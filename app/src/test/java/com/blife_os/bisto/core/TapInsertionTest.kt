package com.blife_os.bisto.core

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Tap-to-write: where a tap lands on the page decides where writing starts. These pin the
 * mapping so blank space can never regress to "always append at the end", and a tap on text
 * or an object can never create a block instead of placing the caret / touching the object.
 */
class TapInsertionTest {

    // Three written blocks with 20px gaps: [0,100) [120,220) [240,340)
    private val page = listOf(
        BlockTapBounds(top = 0f, bottom = 100f),
        BlockTapBounds(top = 120f, bottom = 220f),
        BlockTapBounds(top = 240f, bottom = 340f)
    )

    @Test
    fun tapInsideTextIsLeftToTheNativeField() {
        assertEquals(TapInsertion.None, TapInsertionResolver.resolve(0f, page))
        assertEquals(TapInsertion.None, TapInsertionResolver.resolve(50f, page))
        assertEquals(TapInsertion.None, TapInsertionResolver.resolve(219f, page))
        assertEquals(TapInsertion.None, TapInsertionResolver.resolve(240f, page))
    }

    @Test
    fun tapOnAnObjectCreatesNothing() {
        val withImage = listOf(
            BlockTapBounds(top = 0f, bottom = 100f),
            BlockTapBounds(top = 120f, bottom = 420f, isObject = true),
            BlockTapBounds(top = 440f, bottom = 540f, isObject = true)
        )
        assertEquals(TapInsertion.None, TapInsertionResolver.resolve(300f, withImage))
        assertEquals(TapInsertion.None, TapInsertionResolver.resolve(500f, withImage))
        // The gap between an object and the next block still inserts between them.
        assertEquals(
            TapInsertion.InsertBlock(2),
            TapInsertionResolver.resolve(430f, withImage)
        )
    }

    @Test
    fun tapAboveFirstBlockInsertsAtTheBeginning() {
        val shifted = page.map { it.copy(top = it.top + 80f, bottom = it.bottom + 80f) }
        assertEquals(TapInsertion.InsertBlock(0), TapInsertionResolver.resolve(10f, shifted))
        assertEquals(TapInsertion.InsertBlock(0), TapInsertionResolver.resolve(79f, shifted))
    }

    @Test
    fun tapBetweenBlocksInsertsBetweenThem() {
        assertEquals(TapInsertion.InsertBlock(1), TapInsertionResolver.resolve(110f, page))
        assertEquals(TapInsertion.InsertBlock(2), TapInsertionResolver.resolve(230f, page))
        // Exactly at a block's bottom edge is the gap below it, not the block.
        assertEquals(TapInsertion.InsertBlock(1), TapInsertionResolver.resolve(100f, page))
    }

    @Test
    fun tapBelowLastBlockInsertsAtTheEnd() {
        assertEquals(TapInsertion.InsertBlock(3), TapInsertionResolver.resolve(340f, page))
        assertEquals(TapInsertion.InsertBlock(3), TapInsertionResolver.resolve(900f, page))
    }

    @Test
    fun emptyPageInsertsTheFirstBlock() {
        assertEquals(
            TapInsertion.InsertBlock(0),
            TapInsertionResolver.resolve(200f, emptyList())
        )
    }

    @Test
    fun blankNeighbourIsFocusedInsteadOfStackingEmpties() {
        // One blank block on an otherwise empty page: anywhere focuses it.
        val blankPage = listOf(BlockTapBounds(top = 20f, bottom = 60f, isBlank = true))
        assertEquals(TapInsertion.FocusBlock(0), TapInsertionResolver.resolve(0f, blankPage))
        assertEquals(TapInsertion.FocusBlock(0), TapInsertionResolver.resolve(500f, blankPage))

        // Blank block between written ones.
        val mixed = listOf(
            BlockTapBounds(top = 0f, bottom = 100f),
            BlockTapBounds(top = 120f, bottom = 160f, isBlank = true),
            BlockTapBounds(top = 180f, bottom = 280f)
        )
        assertEquals(TapInsertion.FocusBlock(1), TapInsertionResolver.resolve(110f, mixed))
        assertEquals(TapInsertion.FocusBlock(1), TapInsertionResolver.resolve(170f, mixed))
        // Below the last written block still appends.
        assertEquals(TapInsertion.InsertBlock(3), TapInsertionResolver.resolve(400f, mixed))
    }

    @Test
    fun nearerBlankNeighbourWinsWhenBothAreBlank() {
        val bothBlank = listOf(
            BlockTapBounds(top = 0f, bottom = 40f, isBlank = true),
            BlockTapBounds(top = 140f, bottom = 180f, isBlank = true)
        )
        assertEquals(TapInsertion.FocusBlock(0), TapInsertionResolver.resolve(60f, bothBlank))
        assertEquals(TapInsertion.FocusBlock(1), TapInsertionResolver.resolve(120f, bothBlank))
    }

    @Test
    fun blankObjectIsNeverFocusedAsText() {
        val objectOnly = listOf(
            BlockTapBounds(top = 0f, bottom = 100f, isBlank = true, isObject = true)
        )
        assertEquals(TapInsertion.InsertBlock(1), TapInsertionResolver.resolve(200f, objectOnly))
    }

    @Test
    fun nonsenseTapDoesNothing() {
        assertEquals(TapInsertion.None, TapInsertionResolver.resolve(Float.NaN, page))
    }
}
