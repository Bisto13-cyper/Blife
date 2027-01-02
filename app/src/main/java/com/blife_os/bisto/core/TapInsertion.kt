package com.blife_os.bisto.core

/**
 * Where one block sits on the page canvas, in canvas-content pixels (scroll offset already
 * added to the tap, so these are layout coordinates, not viewport ones).
 *
 * [isBlank] is a text block with nothing written in it yet; [isObject] is a block the writer
 * interacts with as an object (image, attachment, table) rather than typing into at a caret.
 */
data class BlockTapBounds(
    val top: Float,
    val bottom: Float,
    val isBlank: Boolean = false,
    val isObject: Boolean = false
)

/** What a tap at a given height on the page should do. */
sealed interface TapInsertion {
    /** The tap landed on a block: its own field/object handles it, nothing is created. */
    data object None : TapInsertion

    /** Focus the existing (blank) block at [index] instead of creating another empty one. */
    data class FocusBlock(val index: Int) : TapInsertion

    /** Create a new empty block at [index] (0 = before the first, size = after the last). */
    data class InsertBlock(val index: Int) : TapInsertion
}

/**
 * Tap-to-write mapping: a tap's Y against the blocks' bounds decides where writing starts.
 *
 * Inside a block is [TapInsertion.None] — the native text field places the caret at the tapped
 * offset, and an image/table/attachment handles its own tap; an overlay must never steal either.
 * Blank space maps to the logical position it sits at: above the first block is the beginning,
 * between two blocks is between them, below the last is the end — never "always append".
 * When the neighbouring block is already blank, it is focused instead of stacking up empties.
 *
 * Bounds must be in page order and non-overlapping, as layout produces them.
 */
object TapInsertionResolver {

    fun resolve(tapY: Float, bounds: List<BlockTapBounds>): TapInsertion {
        if (tapY.isNaN()) return TapInsertion.None
        if (bounds.isEmpty()) return TapInsertion.InsertBlock(0)

        // On a block: native caret placement / object interaction owns this tap.
        for (block in bounds) {
            if (tapY >= block.top && tapY < block.bottom) return TapInsertion.None
        }

        // First block starting below the tap: the tap is in the blank space before it
        // (or above the first block when that index is 0).
        val nextIndex = bounds.indexOfFirst { tapY < it.top }
        if (nextIndex == 0) {
            val first = bounds.first()
            return if (first.isBlank && !first.isObject) {
                TapInsertion.FocusBlock(0)
            } else {
                TapInsertion.InsertBlock(0)
            }
        }
        if (nextIndex == -1) {
            // Below the last block.
            val lastIndex = bounds.lastIndex
            val last = bounds.last()
            return if (last.isBlank && !last.isObject) {
                TapInsertion.FocusBlock(lastIndex)
            } else {
                TapInsertion.InsertBlock(bounds.size)
            }
        }

        // Between blocks nextIndex-1 and nextIndex. Prefer an already-blank neighbour,
        // the nearer one when both are blank, so empties do not accumulate.
        val prevIndex = nextIndex - 1
        val prev = bounds[prevIndex]
        val next = bounds[nextIndex]
        val prevBlank = prev.isBlank && !prev.isObject
        val nextBlank = next.isBlank && !next.isObject
        return when {
            prevBlank && nextBlank ->
                if (next.top - tapY <= tapY - prev.bottom) {
                    TapInsertion.FocusBlock(nextIndex)
                } else {
                    TapInsertion.FocusBlock(prevIndex)
                }
            nextBlank -> TapInsertion.FocusBlock(nextIndex)
            prevBlank -> TapInsertion.FocusBlock(prevIndex)
            else -> TapInsertion.InsertBlock(nextIndex)
        }
    }
}
