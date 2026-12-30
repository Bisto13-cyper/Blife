package com.blife_os.bisto.core

/**
 * Reading Mood (Advanced Editor Upgrade Phase 5): a genuinely read-only
 * way to read a page. Every editing surface hides, the document model is
 * never touched, and the only mark a reader can make is a temporary
 * highlight that lives in session state alone — it is never written into
 * the block text, never saved, never part of undo history, and it is
 * cleared the moment reading ends. That is what separates it from the
 * permanent `==highlight==` markup, which is document content.
 *
 * Everything here is pure so the rules are testable without a phone; the
 * Compose layer only feeds selections in and draws the ranges back.
 */

/**
 * Reading Mood settings, one encoded value per section like
 * [EditorAssistSettings] and [InteractionSettings], so Notes and Ideas
 * can differ. The default highlight colour is a stored `#RRGGBB` picked
 * through the shared colour picker.
 */
data class ReadingMoodSettings(
    /** The Reading entry control shows in the editor's top bar. */
    val enabled: Boolean = true,
    /** Temporary highlighting is available while reading. */
    val tempHighlightEnabled: Boolean = true,
    /** Colour a new temporary highlight is drawn in. */
    val defaultHighlightColor: String = DEFAULT_HIGHLIGHT_COLOR
) {
    fun restored(): ReadingMoodSettings = ReadingMoodSettings()

    fun encode(): String = listOf(
        if (enabled) "1" else "0",
        if (tempHighlightEnabled) "1" else "0",
        BlifeColor.normalize(defaultHighlightColor) ?: DEFAULT_HIGHLIGHT_COLOR
    ).joinToString("|")

    companion object {
        const val DEFAULT_HIGHLIGHT_COLOR = "#FFD54F"

        /** Anything unrecognised reads as the default for that field. */
        fun decode(raw: String?): ReadingMoodSettings {
            val parts = raw?.split("|").orEmpty()
            fun flag(index: Int, default: Boolean): Boolean =
                when (parts.getOrNull(index)) {
                    "1" -> true
                    "0" -> false
                    else -> default
                }
            val defaults = ReadingMoodSettings()
            return ReadingMoodSettings(
                enabled = flag(0, defaults.enabled),
                tempHighlightEnabled = flag(1, defaults.tempHighlightEnabled),
                defaultHighlightColor =
                    BlifeColor.normalize(parts.getOrNull(2))
                        ?: defaults.defaultHighlightColor
            )
        }
    }
}

/**
 * One temporary highlight: a range of one block's shown text (the same
 * coordinates the editor selection uses, separator excluded) and the
 * colour it was applied in. Session state only — there is deliberately
 * no codec, because persisting one would make it permanent.
 */
data class TempHighlight(
    val blockId: String,
    val start: Int,
    val end: Int,
    val color: String
) {
    val isEmpty: Boolean get() = end <= start

    fun overlaps(blockId: String, start: Int, end: Int): Boolean =
        this.blockId == blockId && start < this.end && this.start < end
}

/**
 * One temporary highlight on a whole table cell. A cell is not a text
 * range — its words live in the pipe line, and selecting inside a
 * read-only cell field would fight the grid — so the reader marks the
 * cell itself. Same session-only rules as [TempHighlight]: no codec,
 * never saved, cleared on exit. A merged region is marked by its
 * anchor cell, the only cell of the region that is drawn.
 */
data class TempCellHighlight(
    val blockId: String,
    val row: Int,
    val column: Int,
    val color: String
)

/**
 * The temporary-highlight set as pure list operations. Invariants after
 * every operation: ranges are non-empty, inside their block's text, and
 * no two ranges in one block overlap (touching ranges of one colour
 * merge, so the drawing never double-paints).
 */
object TempHighlights {

    fun forBlock(
        highlights: List<TempHighlight>,
        blockId: String
    ): List<TempHighlight> = highlights.filter { it.blockId == blockId }

    /** True when [start, end) of [blockId] touches any highlight. */
    fun overlapsAny(
        highlights: List<TempHighlight>,
        blockId: String,
        start: Int,
        end: Int
    ): Boolean = highlights.any { it.overlaps(blockId, start, end) }

    /**
     * Highlight [start, end) of [blockId] in [color]. The range is
     * clamped to the block's [textLength]; an empty or fully
     * out-of-range selection changes nothing. Whatever was highlighted
     * inside the range before is replaced by the new colour — the parts
     * of older highlights outside the range survive (split, not
     * deleted whole).
     */
    fun add(
        highlights: List<TempHighlight>,
        blockId: String,
        start: Int,
        end: Int,
        color: String,
        textLength: Int
    ): List<TempHighlight> {
        val from = start.coerceIn(0, textLength.coerceAtLeast(0))
        val to = end.coerceIn(from, textLength.coerceAtLeast(0))
        val hex = BlifeColor.normalize(color) ?: return highlights
        if (to <= from) return highlights
        val kept = subtract(highlights, blockId, from, to)
        return mergeTouching(kept + TempHighlight(blockId, from, to, hex))
    }

    /**
     * Remove highlighting from [start, end) of [blockId], splitting a
     * highlight that straddles the range into its surviving parts.
     */
    fun remove(
        highlights: List<TempHighlight>,
        blockId: String,
        start: Int,
        end: Int
    ): List<TempHighlight> {
        if (end <= start) return highlights
        return subtract(highlights, blockId, start, end)
    }

    /** Reading ended: every temporary highlight goes with the session. */
    fun clear(): List<TempHighlight> = emptyList()

    // ---------- table cells ----------


    fun cellHighlightsForBlock(
        highlights: List<TempCellHighlight>,
        blockId: String
    ): List<TempCellHighlight> = highlights.filter { it.blockId == blockId }

    fun isCellHighlighted(
        highlights: List<TempCellHighlight>,
        blockId: String,
        row: Int,
        column: Int
    ): Boolean = highlights.any {
        it.blockId == blockId && it.row == row && it.column == column
    }

    /**
     * Tapping a cell while reading: mark it in [color], or unmark it
     * if it was already marked (in any colour). An invalid colour
     * changes nothing, like [add].
     */
    fun toggleCell(
        highlights: List<TempCellHighlight>,
        blockId: String,
        row: Int,
        column: Int,
        color: String
    ): List<TempCellHighlight> {
        if (isCellHighlighted(highlights, blockId, row, column)) {
            return highlights.filterNot {
                it.blockId == blockId && it.row == row && it.column == column
            }
        }
        val hex = BlifeColor.normalize(color) ?: return highlights
        if (row < 0 || column < 0) return highlights
        return highlights + TempCellHighlight(blockId, row, column, hex)
    }

    /** Reading ended: cell highlights go with the session too. */
    fun clearCells(): List<TempCellHighlight> = emptyList()

    private fun subtract(
        highlights: List<TempHighlight>,
        blockId: String,
        start: Int,
        end: Int
    ): List<TempHighlight> = highlights.flatMap { highlight ->
        if (!highlight.overlaps(blockId, start, end)) {
            listOf(highlight)
        } else {
            listOfNotNull(
                if (highlight.start < start) {
                    highlight.copy(end = start)
                } else {
                    null
                },
                if (highlight.end > end) {
                    highlight.copy(start = end)
                } else {
                    null
                }
            ).filterNot { it.isEmpty }
        }
    }

    /** Touching ranges of one colour in one block become one range. */
    private fun mergeTouching(
        highlights: List<TempHighlight>
    ): List<TempHighlight> {
        val sorted = highlights.filterNot { it.isEmpty }
            .sortedWith(compareBy({ it.blockId }, { it.start }, { it.end }))
        val merged = mutableListOf<TempHighlight>()
        for (highlight in sorted) {
            val last = merged.lastOrNull()
            if (last != null && last.blockId == highlight.blockId &&
                last.color == highlight.color && highlight.start <= last.end
            ) {
                merged[merged.lastIndex] =
                    last.copy(end = maxOf(last.end, highlight.end))
            } else {
                merged += highlight
            }
        }
        return merged
    }
}
